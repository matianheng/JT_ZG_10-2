package com.hndl.ui.server;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

/** One session per screen process. No disk I/O or formatting on the UART threads. */
public final class CanRecorder {
    public enum Phase { IDLE, STARTING, RECORDING, SAVING }
    private final LongSupplier clock;
    private final long limit, reserve;
    private final ArrayBlockingQueue<Packet> queue;
    private volatile Phase phase = Phase.IDLE;
    private volatile String result = "尚未开始采集";
    private volatile long startNs, rx, tx, invalid, dropped;

    public CanRecorder(LongSupplier clock) {
        this(clock, 4096, 64L << 20, 128L << 20);
    }

    CanRecorder(LongSupplier clock, int capacity, long limit, long reserve) {
        this.clock = clock;
        this.limit = limit;
        this.reserve = reserve;
        queue = new ArrayBlockingQueue<>(capacity);
    }

    public Phase phase() { return phase; }
    public long received() { return rx; }

    public String status() {
        switch (phase) {
            case STARTING: return "正在创建文件…";
            case RECORDING: return "采集中  " + (clock.getAsLong() - startNs) / 1_000_000_000L
                    + " 秒" + counts() + (rx == 0 ? "\n尚未收到有效 CAN 帧" : "");
            case SAVING: return "正在保存，请勿断电" + counts();
            default: return result;
        }
    }

    private String counts() {
        return "\n接收 " + rx + "    发送 " + tx + "    丢帧 " + dropped + "    异常包 " + invalid;
    }

    public synchronized boolean start(File dir) {
        if (phase != Phase.IDLE) return false;
        rx = tx = invalid = dropped = 0;
        phase = Phase.STARTING;
        new Thread(() -> record(dir), "can-asc-writer").start();
        return true;
    }

    public synchronized void stop() {
        if (phase == Phase.RECORDING || phase == Phase.STARTING) phase = Phase.SAVING;
    }

    private static final class Trace {
        final long time;
        final int arm;
        final String label;
        Trace(long time, int arm, String label) {
            this.time = time;
            this.arm = arm;
            this.label = label;
        }
    }
    private volatile Trace trace;

    public String adcLabel(int arm) {
        Trace t = trace;
        if (t == null) return "本机ADC 等待诊断帧";
        long age = clock.getAsLong() - t.time;
        if (age < 0 || age >= 500_000_000L) return "本机ADC 已过期";
        if (arm <= 0 || arm != t.arm) return "本机ADC 等待臂节同步";
        return t.label;
    }

    // B-candidate / B+D-lever diagnostic parallel values in spare frame
    // 0x2C8, alternating (flag 0xB1 / 0xD1, each about every 200ms).
    // Display/record only; never feeds protection, alarm or calibration.
    private volatile Trace diagB;
    private volatile Trace diagD;

    public String diagBLabel(int arm) {
        return diagLabel(diagB, arm, "B候选诊断");
    }

    public String diagDLabel(int arm) {
        return diagLabel(diagD, arm, "B+D力臂诊断");
    }

    private String diagLabel(Trace t, int arm, String name) {
        if (t == null) return name + " 等待诊断帧";
        long age = clock.getAsLong() - t.time;
        if (age < 0 || age >= 500_000_000L) return name + " 已过期";
        if (arm <= 0 || arm != t.arm) return name + " 等待臂节同步";
        return t.label;
    }

    private static String adcPair(int[] t, int i) {
        return (t[i] | ((t[i + 1] & 15) << 8)) + "/" +
                ((t[i + 1] >> 4) | (t[i + 2] << 4));
    }

    // First half of the split diagnostic (0x1C8 bytes 0-3), awaiting 0x2B8.
    private int[] traceHead;
    private long traceHeadTime;

    private void traceDone(int[] t) {
        int tag = t[0], flags = t[1];
        if (tag != 0xd5 && tag != 0xd6 && tag != 0xd0) return;
        String label = "本机ADC P1/P2  当次 " + adcPair(t, 2);
        if ((flags & 96) != 0) label += "  采样异常" +
                ((flags & 32) != 0 ? " P1" : "") + ((flags & 64) != 0 ? " P2" : "");
        else if ((flags & 128) == 0) label += "  均值准备中";
        else label += "  16次均值 " + adcPair(t, 5);
        trace = new Trace(clock.getAsLong(), tag & 15, label);
    }

    void receive(byte[] data) {
        offer(data, 0x36);
        // CAN2. The gateway whitelists IDs, so 0x7A4 never reaches the
        // screen (verified on vehicle 2026-12-31): the 8 diagnostic bytes
        // ride in spare bytes 0-3 of 0x1C8 (head) and 0x2B8 (tail).
        // 0x7A4 is still accepted for bench direct-CAN use.
        if (data == null || data.length != 33 || data[1] != 0x36 ||
                hex(data[4]) != 1 || hex(data[5]) != 8 ||
                pair(data, 10) != 0 || pair(data, 12) != 0 ||
                !format(data, 0, null)) return;
        int idLo = pair(data, 6), idHi = pair(data, 8);
        if (idLo == 0xa4 && idHi == 7) {
            int[] t = new int[8];
            for (int i = 0; i < 8; i++) t[i] = pair(data, 14 + 2 * i);
            traceDone(t);
        } else if (idLo == 0xc8 && idHi == 1) {
            int[] head = new int[8];
            for (int i = 0; i < 4; i++) head[i] = pair(data, 14 + 2 * i);
            traceHead = head;
            traceHeadTime = clock.getAsLong();
        } else if (idLo == 0xc8 && idHi == 2) {
            int[] b = new int[8];
            for (int i = 0; i < 8; i++) b[i] = pair(data, 14 + 2 * i);
            int bw = (short) (b[0] | (b[1] << 8));
            int p2 = b[2] | (b[3] << 8);
            if (b[4] == 0xd1 || b[4] == 0xd0) {
                String label = b[4] == 0xd1
                        ? String.format(Locale.US,
                                "B+D力臂诊断 重量%.2ft  P2候选%.2fMPa（不进保护）",
                                bw / 100.0, p2 / 100.0)
                        : "B+D力臂诊断 无效";
                diagD = new Trace(clock.getAsLong(), b[5], label);
            } else {
                String label = b[4] == 0xb1
                        ? String.format(Locale.US,
                                "B候选诊断 重量%.2ft  P2候选%.2fMPa（不进保护）",
                                bw / 100.0, p2 / 100.0)
                        : "B候选诊断 无效";
                diagB = new Trace(clock.getAsLong(), b[5], label);
            }
        } else if (idLo == 0xb8 && idHi == 2) {
            int[] head = traceHead;
            if (head == null) return;
            long age = clock.getAsLong() - traceHeadTime;
            if (age < 0 || age >= 500_000_000L) return;
            for (int i = 0; i < 4; i++) head[4 + i] = pair(data, 14 + 2 * i);
            traceHead = null;
            traceDone(head);
        }
    }

    void sent(byte[] data, int queuedBytes) {
        // enqueue_once returns zero on queue-full. A 0x35 response is not another Tx.
        if (data != null && queuedBytes == data.length) offer(data, 0x35);
    }

    private void offer(byte[] data, int cmd) {
        if (phase != Phase.RECORDING || data == null || data.length < 2 || data[1] != cmd) return;
        // Serialize timestamp + enqueue against stop, never await capacity.
        synchronized (this) {
            if (phase != Phase.RECORDING) return;
            if (data.length < 17 || data.length > 33) {
                invalid++;
            } else if (!queue.offer(new Packet((clock.getAsLong() - startNs) / 1000, data.clone()))) {
                dropped++;
            }
        }
    }

    private static final class Packet {
        final long micros;
        final byte[] data;
        Packet(long micros, byte[] data) { this.micros = micros; this.data = data; }
    }

    private void record(File dir) {
        String message;
        try {
            if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("无法创建采集目录");
            if (dir.getUsableSpace() <= reserve) throw new IOException("剩余空间不足");
            Date now = new Date();
            String base = "CAN_" + new SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(now);
            File partial = new File(dir, base + ".asc.part");
            File complete = new File(dir, base + ".asc");
            if (complete.exists() || !partial.createNewFile()) throw new IOException("文件已存在，请重试");
            String reason;
            try (FileOutputStream stream = new FileOutputStream(partial);
                 BufferedWriter out = new BufferedWriter(new OutputStreamWriter(stream, StandardCharsets.US_ASCII), 32768)) {
                String date = new SimpleDateFormat("EEE MMM dd hh:mm:ss.SSS a yyyy", Locale.US).format(now);
                out.write("date " + date + "\r\nbase hex  timestamps absolute\r\nno internal events logged\r\n");
                out.write("// Screen clock. Tx = queued at UART, not bus acknowledgement.\r\n");
                out.flush();
                synchronized (this) {
                    startNs = clock.getAsLong();
                    if (phase == Phase.STARTING) phase = Phase.RECORDING;
                }
                reason = drain(dir, out);
                out.write("// Rx=" + rx + " Tx=" + tx + " dropped=" + dropped + " invalid=" + invalid + "\r\n");
                out.flush();
                stream.getFD().sync();
            }
            if (rx + tx == 0) {
                if (!partial.delete()) throw new IOException("空文件清理失败");
                message = "未采到有效报文，没有生成记录";
            } else {
                if (!partial.renameTo(complete)) throw new IOException("文件未能归档");
                message = reason + "已保存 " + complete.getName() + (rx == 0 ? "\n仅有发送帧" : "");
            }
        } catch (IOException | RuntimeException e) {
            message = "采集失败，文件可能不完整 · " + e.getMessage();
        } finally {
            stop();
        }
        queue.clear();
        result = message + counts();
        phase = Phase.IDLE;
    }

    private String drain(File dir, BufferedWriter out) throws IOException {
        StringBuilder row = new StringBuilder(80);
        long bytes = 0, nextFlush = startNs + 1_000_000_000L;
        String reason = "";
        while (phase == Phase.RECORDING || !queue.isEmpty()) {
            Packet packet;
            try {
                packet = queue.poll(200, TimeUnit.MILLISECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("采集线程被中断", e);
            }
            if (packet != null) {
                row.setLength(0);
                if (!format(packet.data, packet.micros, row)) {
                    synchronized (this) { invalid++; }
                } else {
                    out.write(row.toString());
                    bytes += row.length();
                    if (packet.data[1] == 0x36) rx++; else tx++;
                    if (bytes >= limit && phase == Phase.RECORDING) {
                        stop();
                        reason = "已到单次容量上限，";
                    }
                }
            }
            long now = clock.getAsLong();
            if (now >= nextFlush) {
                out.flush();
                nextFlush = now + 1_000_000_000L;
                if (phase == Phase.RECORDING && dir.getUsableSpace() <= reserve) {
                    stop();
                    reason = "剩余空间不足，";
                }
            }
        }
        return reason;
    }

    // Same low-nibble-first format as MyUtils.constructSerialData and msg_protocol.c.
    // Accept both DLC-sized packets and fixed 8-byte padded packets.
    static boolean format(byte[] p, long micros, StringBuilder row) {
        int end = p.length - 3;
        if (p.length < 17 || p.length > 33 || p[0] != 2 || p[end] != 3 ||
                (p[1] != 0x35 && p[1] != 0x36)) return false;
        int checksum = p[1];
        for (int i = 2; i < end; i++) {
            if (hex(p[i]) < 0) return false;
            checksum += p[i];
        }
        if (pair(p, 2) != end - 4 || pair(p, end + 1) != (checksum & 255)) return false;
        int channel = hex(p[4]), dlc = hex(p[5]);
        if (channel > 1 || dlc > 8 || (end != 30 && end != 14 + 2 * dlc)) return false;
        int raw = 0;
        for (int i = 13; i >= 6; i--) raw = (raw << 4) | hex(p[i]);
        boolean extended = raw < 0;
        int id = raw & 0x7fffffff;
        if (id > (extended ? 0x1fffffff : 0x7ff)) return false;

        if (row == null) return true; // validation only
        row.append("   ").append(micros / 1_000_000).append('.');
        long us = micros % 1_000_000;
        for (int d = 100000; d >= 1; d /= 10) row.append((char) ('0' + us / d % 10));
        row.append(' ').append(channel + 1).append("  ").append(Integer.toHexString(id).toUpperCase(Locale.US));
        if (extended) row.append('x');
        row.append(p[1] == 0x36 ? "  Rx   d " : "  Tx   d ").append(dlc);
        for (int i = 14; i < 14 + 2 * dlc; i += 2) {
            row.append(' ').append(HEX.charAt(hex(p[i + 1]))).append(HEX.charAt(hex(p[i])));
        }
        row.append("\r\n");
        return true;
    }

    private static final String HEX = "0123456789ABCDEF";
    private static int hex(byte c) { return Character.digit((char) c, 16); }
    private static int pair(byte[] p, int i) { return hex(p[i]) | (hex(p[i + 1]) << 4); }
}
