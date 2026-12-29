package com.hndl.ui.activity;

import java.util.Arrays;
import java.util.Locale;
import java.util.zip.CRC32;

/** DL1824 commissioning channel. All calls run on one event loop, one request outstanding. */
final class CalibrationLink {
    static final int PROFILE = 0x4a540203;
    static final int DEFAULT_PAIR = 895 | (-42 << 16);
    private static final long FRAME_MS = 800, SESSION_MS = 4800, ARM_MS = 700;
    private static final int READ = 0x43, WRITE = 0x23;
    interface Transport { boolean send(byte[] frame); }
    interface Reference {
        void received(Header header, int[] point, int flags);
    }
    interface Listener {
        void done(Header header, int[] point);
        void failed(String reason);
    }

    static final class Header {
        final int arm, duty, revision, active, stored, storedDuty, defaults;
        private final int[] fields;
        Header(int arm, int[] h) {
            if ((arm != 5 && arm != 6) || h.length != 11 || h[0] != PROFILE ||
                    (h[1] | h[2] | h[3]) == 0 || (h[1] & h[2] & h[3]) == -1 ||
                    !validDuty(h[5]) || h[6] < 0 || h[6] >= 2048 ||
                    !validPair(h[7]) || h[10] != DEFAULT_PAIR ||
                    (h[6] == 0 ? h[8] != 0 || h[9] != 0 : !validPair(h[8]) || !validDuty(h[9])) ||
                    h[7] != (h[9] == h[5] ? h[8] : h[10]))
                throw new IllegalArgumentException("控制器标定版本或读回值无效");
            this.arm = arm;
            fields = h.clone();
            duty = h[5]; revision = h[6]; active = h[7]; stored = h[8];
            storedDuty = h[9]; defaults = h[10];
        }
        String scope() {
            return arm + "_" + fields[0] + "_" + fields[1] + "_" + fields[2] + "_" +
                    fields[3] + "_" + fields[4] + "_" + duty;
        }
        String key() { return scope() + "_" + revision + "_" + active; }
        boolean same(Header other) {
            return other != null && arm == other.arm && Arrays.equals(fields, other.fields);
        }
        boolean saved(int pair) { return storedDuty == duty && active == pair && stored == pair; }
        String describe() {
            String saved = stored == 0 ? "未保存，运行内置值" :
                    storedDuty != duty ? "存档工况 0x" + Integer.toHexString(storedDuty) +
                            " 不匹配，运行内置值" : "运行值与存档一致";
            return arm + "节 · 工况 0x" + Integer.toHexString(duty) + " · 版本 " + revision +
                    " · " + pairText(active) + " · " + saved;
        }
    }

    private final Transport io;
    private Listener listener;
    private Reference reference;
    private int referenceFlags;
    private String rejection;
    private final CRC32 crc = new CRC32();
    private final int[] headerWords = new int[11], point = new int[6];
    private int arm, index, nonce, sub, echo, candidate;
    private long lastArm, start, sent;
    // Recent PDOs supply diagnostic hints only. The firmware decides whether to latch.
    private long forceAt = -1, alarmAt = -1;
    private int alarmBits, pressureBits;
    private boolean forced;
    private boolean capture, verify, commitSent;
    private Header expected, header;

    CalibrationLink(Transport io) { this.io = io; }
    static int gain(int pair) { return pair & 0xffff; }
    static int offset(int pair) { return pair >> 16; }
    static String pairText(int p) {
        return String.format(Locale.ROOT, "K %d‰  偏置 %+.2f t", gain(p), offset(p) / 100.0);
    }
    static boolean validPair(int p) {
        return gain(p) >= 700 && gain(p) <= 1050 && offset(p) >= -100 && offset(p) <= 30;
    }
    private static boolean validDuty(int d) {
        int lines = (d >>> 3) & 31;
        return (d & 0xffff0007) == 0 && lines >= 1 && lines <= 6;
    }
    static void word(CRC32 crc, int v) {
        for (int n = 0; n < 32; n += 8) crc.update(v >>> n);
    }
    int currentArm(long now) { return now >= lastArm && now - lastArm <= ARM_MS ? arm : 0; }
    boolean busy() { return listener != null; }

    void section(int state, long now) {
        int next = state == 5 ? 5 : state == 3 ? 6 : 0;
        if (busy() && (currentArm(now) != next || next == 0)) fail("臂节改变或信号中断");
        if (currentArm(now) != next || next == 0) forceAt = alarmAt = -1;
        arm = next;
        lastArm = now;
    }

    void io(int state, int flags, long now) {
        section(state, now);
        forced = (flags & 2) != 0;
        forceAt = now;
    }

    void alarm(int faults, int pressures, long now) {
        if (currentArm(now) == 0) return;
        alarmBits = faults;
        pressureBits = pressures;
        alarmAt = now;
    }

    void stop() {
        forceAt = alarmAt = -1;
        arm = 0;
        if (busy()) fail("已离开标定页");
    }

    void tick(long now) {
        if (!busy()) return;
        if (currentArm(now) == 0) fail("臂节信号过期");
        else if (now - sent > FRAME_MS || now - start > SESSION_MS)
            fail("控制器响应超时，请检查连接和固件版本");
    }

    void begin(int requestedArm, boolean sample, Header before, int pair,
               int token, long now, Listener callback) {
        begin(requestedArm, sample, before, pair, token, now, callback, null);
    }

    void begin(int requestedArm, boolean sample, Header before, int pair,
               int token, long now, Listener callback, Reference emptyHook) {
        if (busy()) { callback.failed("正在通信，请稍候"); return; }
        if (requestedArm == 0 || currentArm(now) != requestedArm) {
            callback.failed("实际到位臂节未确认或与所选行不符"); return;
        }
        if ((emptyHook != null && !sample) || token == 0 || (before == null ? pair != 0 :
                sample || before.arm != arm || !validPair(pair))) {
            callback.failed("标定请求无效"); return;
        }
        index = 0x20d0 + arm;
        listener = callback;
        reference = emptyHook;
        referenceFlags = 0;
        rejection = null;
        expected = before;
        candidate = pair;
        capture = sample;
        verify = commitSent = false;
        open(token, now);
    }

    private void open(int token, long now) {
        nonce = token;
        start = now;
        crc.reset();
        word(crc, nonce);
        word(crc, index);
        request(WRITE, 0, nonce, now);
    }

    private void request(int cmd, int part, int value, long now) {
        sent = now;
        sub = part;
        echo = value;
        byte[] frame = {(byte)cmd, (byte)index, (byte)(index >> 8), (byte)part,
                (byte)value, (byte)(value >> 8), (byte)(value >> 16), (byte)(value >> 24)};
        boolean ok;
        try { ok = io.send(frame); } catch (RuntimeException ex) { ok = false; }
        if (!ok) fail("发送失败，请检查串口和 CAN");
    }

    void receive(byte[] d, long now) {
        tick(now);
        if (!busy() || d == null || d.length != 8 || (d[1] & 255) != (index & 255) ||
                (d[2] & 255) != (index >> 8) || (d[3] & 255) != sub) return;
        int value = (d[4] & 255) | ((d[5] & 255) << 8) | ((d[6] & 255) << 16) | (d[7] << 24);
        if ((d[0] & 255) == 0x80) {
            if (sub == 0x10 && value == 0x08000023 && reference != null) {
                // Only an explicit empty-hook row can ask for this read-only continuation.
                rejection = reason(value, now);
                request(READ, 0x18, nonce, now);
            } else if (sub == 0x18 && value == 0x08000021 && rejection != null) {
                fail(rejection + "。无参考快照，请检查工况和控制器版本");
            } else fail(reason(value, now));
            return;
        }
        if (d[0] != 0x60) { fail("应答命令错误"); return; }
        if (sub >= 0x18 && sub <= 0x1f) {
            if (reference == null || rejection == null) { fail("参考采集会话无效"); return; }
            if (sub == 0x1f) {
                if (value != (int)crc.getValue()) { fail("空钩参考校验失败"); return; }
                Reference cb = reference;
                reference = null;
                listener = null;
                cb.received(header, point.clone(), referenceFlags);
                return;
            }
            if (sub == 0x18) {
                if (value < 1 || value > 7) { fail("空钩参考状态无效"); return; }
                referenceFlags = value;
            } else point[sub - 0x19] = value;
            word(crc, value);
            request(READ, sub + 1, nonce, now);
            return;
        }
        if (sub == 0 || sub == 0x10 || sub == 0x20 || sub == 0x21) {
            if (value != echo) { fail("控制器回显与请求不一致"); return; }
            if (sub == 0) request(READ, 1, nonce, now);
            else if (sub == 0x10) request(READ, 0x11, nonce, now);
            else if (sub == 0x20) {
                word(crc, candidate);
                commitSent = true;
                request(WRITE, 0x21, (int)crc.getValue(), now);
            } else {
                verify = true; // Never accept a commit echo as evidence of persistence.
                open(nonce == -1 ? 1 : nonce + 1, now);
            }
        } else if (sub == 12 || sub == 0x17) {
            if (value != (int)crc.getValue()) { fail("标定数据校验失败"); return; }
            if (sub == 0x17) { finish(point.clone()); return; }
            try { header = new Header(arm, headerWords); }
            catch (IllegalArgumentException e) { fail(e.getMessage()); return; }
            if (verify) {
                if (!expected.scope().equals(header.scope()) || header.defaults != expected.defaults ||
                        header.revision <= expected.revision || !header.saved(candidate)) {
                    fail("保存后版本、运行值或存档不一致"); return;
                }
                finish(null);
            } else if (expected != null) {
                if (!expected.same(header)) { fail("控制器或参数已变化，请重新融合"); return; }
                if (header.saved(candidate)) { finish(null); return; }
                request(WRITE, 0x20, candidate, now);
            } else if (capture) request(WRITE, 0x10, nonce, now);
            else finish(null);
        } else {
            if (sub < 12) headerWords[sub - 1] = value;
            else point[sub - 0x11] = value;
            word(crc, value);
            request(READ, sub + 1, nonce, now);
        }
    }

    private String sampleHint(long now) {
        boolean recent = alarmAt >= 0 && now >= alarmAt && now - alarmAt <= 300;
        StringBuilder flags = new StringBuilder();
        if ((forceAt >= 0 && now >= forceAt && now - forceAt <= 300 && forced)
                || (recent && (alarmBits & 128) != 0)) flags.append("强制解除打开 ");
        if (recent && (alarmBits & 4) != 0) flags.append("过卷 ");
        if (recent && (alarmBits & 1) != 0) flags.append("超载 ");
        if (recent && (pressureBits & 3) != 0) flags.append("P1大腔异常 ");
        if (recent && (pressureBits & 12) != 0) flags.append("P2小腔异常 ");
        if (flags.length() > 0) return "控制器拒绝 · 最近报文显示 " + flags + "请停机排查";
        return "控制器拒绝 · 检查强制解除、过卷、传感器、额定和预警，采样需连续稳定 0.8 秒";
    }

    private String reason(int code, long now) {
        String s;
        switch (code) {
            case 0x08000021: s = "会话失效，请重新读回"; break;
            case 0x08000022: s = "臂节、车型或工况不支持"; break;
            case 0x08000023: s = sampleHint(now); break;
            case 0x06060000: s = "控制器存储或校验异常"; break;
            case 0x05040005: s = "存储已满，保留原参数"; break;
            case 0x06090030: s = "增益或偏置超出范围"; break;
            case 0x06020000: s = "固件不支持分臂标定"; break;
            default: s = "控制器拒绝请求";
        }
        return s + String.format(Locale.ROOT, " (0x%08X)", code);
    }

    private void fail(String message) {
        Listener cb = listener;
        reference = null;
        listener = null;
        if (cb != null) cb.failed(message + (commitSent ? "。保存未确认，请重新读回" : ""));
    }

    private void finish(int[] snapshot) {
        Listener cb = listener;
        reference = null;
        listener = null;
        cb.done(header, snapshot);
    }
}
