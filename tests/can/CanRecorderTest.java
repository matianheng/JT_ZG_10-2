package com.hndl.ui.server;

import java.io.File;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static com.hndl.ui.server.CanRecorder.Phase.IDLE;
import static com.hndl.ui.server.CanRecorder.Phase.RECORDING;

/** Host test, run with -ea and a fresh output directory. No device or CAN ports. */
public final class CanRecorderTest {
    private static byte digit(int n) { return (byte) Character.forDigit(n & 15, 16); }

    private static byte[] packet(int cmd, int bus, int rawId, int dlc, int bytes) {
        byte[] p = new byte[17 + bytes * 2];
        p[0] = 2;
        p[1] = (byte) cmd;
        p[2] = digit(p.length - 7);
        p[3] = digit((p.length - 7) >> 4);
        p[4] = digit(bus);
        p[5] = digit(dlc);
        for (int i = 0; i < 8; i++) p[i + 6] = digit(rawId >>> (i * 4));
        for (int i = 0; i < bytes; i++) {
            p[14 + i * 2] = digit(i);
            p[15 + i * 2] = digit(15 - i);
        }
        p[p.length - 3] = 3;
        int sum = 0;
        for (int i = 1; i < p.length - 3; i++) sum += p[i];
        p[p.length - 2] = digit(sum);
        p[p.length - 1] = digit(sum >> 4);
        return p;
    }

    private static byte[] trace(int bus, int tag, int flags) {
        byte[] p = packet(0x36, bus, 0x7a4, 8, 8);
        int[] bytes = {tag,flags,24,209,12,24,209,12};
        for (int i = 0; i < 8; i++) {
            p[14+2*i] = digit(bytes[i]);
            p[15+2*i] = digit(bytes[i] >> 4);
        }
        int sum = 0;
        for (int i = 1; i < 30; i++) sum += p[i];
        p[31] = digit(sum);
        p[32] = digit(sum >> 4);
        return p;
    }

    private static void await(CanRecorder r, CanRecorder.Phase expected) throws Exception {
        long until = System.nanoTime() + 10_000_000_000L;
        while (r.phase() != expected && System.nanoTime() < until) Thread.sleep(5);
        assert r.phase() == expected : r.status();
    }

    private static List<String> rows(File dir) throws Exception {
        File[] files = dir.listFiles();
        assert files != null && files.length == 1 && files[0].getName().endsWith(".asc");
        return Files.readAllLines(files[0].toPath());
    }

    public static void main(String[] args) throws Exception {
        File root = new File(args[0]);
        AtomicLong time = new AtomicLong();
        CanRecorder diag = new CanRecorder(time::get);
        diag.receive(trace(0, 0xd6, 143));
        assert diag.adcLabel(6).contains("等待诊断");
        diag.receive(trace(1, 0xd5, 0));
        assert diag.adcLabel(5).contains("准备中");
        diag.receive(trace(1, 0xd5, 64));
        assert diag.adcLabel(5).endsWith("异常 P2");
        assert diag.adcLabel(6).contains("同步");
        File capture = new File(root, "adc");
        assert diag.start(capture);
        await(diag, RECORDING);
        diag.receive(trace(1, 0xd6, 143));
        assert diag.adcLabel(6).contains("当次 280/205  16次均值 280/205");
        diag.stop();
        await(diag, IDLE);
        assert rows(capture).get(4).endsWith("7A4  Rx   d 8 D6 8F 18 D1 0C 18 D1 0C");
        time.set(500_000_000L);
        byte[] broken = trace(1, 0xd6, 143);
        broken[31] ^= 1;
        diag.receive(broken);
        assert diag.adcLabel(6).contains("过期");
        File first = new File(root, "sample");
        AtomicLong nanos = new AtomicLong();
        CanRecorder r = new CanRecorder(nanos::get);
        byte[] rx = packet(0x36, 0, 0x198, 8, 8);
        byte[] tx = packet(0x35, 1, 0x608, 2, 2);
        r.receive(rx);
        assert r.start(first);
        await(r, RECORDING);
        assert !r.start(first);
        nanos.set(1234567000);
        r.receive(rx);
        r.receive(rx);
        rx[14] = 'Z'; // snapshot must not change
        r.receive(rx);
        r.receive(tx); // 0x35 acknowledgement, not Rx
        r.receive(packet(0x30, 0, 0, 1, 1));
        r.sent(tx, -1);
        r.sent(tx, 0);
        r.sent(tx, tx.length - 1);
        nanos.set(2000001000);
        r.sent(tx, tx.length);
        r.receive(packet(0x36, 1, 0x98ff0001, 3, 8));
        r.receive(packet(0x36, 0, 0x7ff, 0, 0));
        r.receive(packet(0x36, 0, 0x800, 8, 8));
        r.receive(packet(0x36, 0, 0xa0000000, 8, 8));
        r.receive(packet(0x36, 2, 0, 8, 8));
        r.receive(packet(0x36, 0, 0, 9, 8));
        r.receive(packet(0x36, 0, 0, 6, 2));
        r.receive(new byte[]{2, 0x36});
        rx[14] = '1'; // bad checksum
        r.receive(rx);
        r.stop();
        r.receive(packet(0x36, 0, 0x588, 8, 8));
        await(r, IDLE);
        List<String> lines = rows(first);
        assert lines.size() == 10 : lines;
        assert lines.get(4).trim().equals("1.234567 1  198  Rx   d 8 F0 E1 D2 C3 B4 A5 96 87");
        assert lines.get(5).equals(lines.get(4));
        assert lines.get(6).trim().equals("2.000001 2  608  Tx   d 2 F0 E1");
        assert lines.get(7).trim().equals("2.000001 2  18FF0001x  Rx   d 3 F0 E1 D2");
        assert lines.get(8).trim().endsWith("7FF  Rx   d 0");
        assert lines.get(9).equals("// Rx=4 Tx=1 dropped=0 invalid=8") : lines;
        assert r.start(new File(root, "empty"));
        r.stop();
        await(r, IDLE);
        assert r.received() == 0 && r.status().contains("未采到");
        assert r.start(first.listFiles()[0]); // not a directory
        await(r, IDLE);
        assert r.status().contains("失败");
        CanRecorder noSpace = new CanRecorder(System::nanoTime, 1, 100, Long.MAX_VALUE);
        assert noSpace.start(root);
        await(noSpace, IDLE);
        assert noSpace.status().contains("空间不足");

        CanRecorder tiny = new CanRecorder(System::nanoTime, 1, 1, 0);
        assert tiny.start(new File(root, "limit"));
        await(tiny, RECORDING);
        tiny.receive(packet(0x36, 0, 0x1f8, 8, 8));
        await(tiny, IDLE);
        assert tiny.status().contains("上限") && tiny.received() == 1;

        File normal = new File(root, "normal");
        byte[] weight = packet(0x36, 1, 0x1f8, 8, 8);
        assert r.start(normal);
        await(r, RECORDING);
        for (int i = 0; i < 3000; i++) r.receive(weight);
        r.stop();
        await(r, IDLE);
        assert rows(normal).get(3004).equals("// Rx=3000 Tx=0 dropped=0 invalid=0");

        File stress = new File(root, "stress");
        CanRecorder burst = new CanRecorder(System::nanoTime, 8, Long.MAX_VALUE, 0);
        assert burst.start(stress);
        await(burst, RECORDING);
        byte[] p = packet(0x36, 0, 0x588, 8, 8);
        Thread sender = new Thread(() -> { for (int i = 0; i < 10000; i++) burst.sent(tx, tx.length); });
        sender.start();
        for (int i = 0; i < 10000; i++) burst.receive(p);
        sender.join();
        burst.stop();
        await(burst, IDLE);
        lines = rows(stress);
        long previous = -1;
        for (int i = 4; i < lines.size() - 1; i++) {
            String line = lines.get(i).trim();
            long t = Long.parseLong(line.substring(0, line.indexOf(' ')).replace(".", ""));
            assert t >= previous;
            previous = t;
        }
        int saved = lines.size() - 5;
        String summary = lines.get(lines.size() - 1);
        assert summary.endsWith(" dropped=" + (20000 - saved) + " invalid=0") : summary;
        System.out.println("PASS: ASC format, lifecycle, errors, concurrent stop/drain. Burst " + summary);
    }
}
