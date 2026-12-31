package com.hndl.ui.activity;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.util.Arrays;
import java.util.Locale;

/** Run with -ea and the host calibration_bridge binary. No serial device. */
public final class SensorReadbackTest {
    private byte[] request;
    private final SensorReadback reader = new SensorReadback(frame -> {
        assert request == null && frame[0] == 0x43;
        request = frame;
        return true;
    });

    private static String command(PrintWriter out, BufferedReader in, String text) throws Exception {
        out.println(text);
        return in.readLine();
    }

    private void exercise(PrintWriter out, BufferedReader in, int scenario, String expected) throws Exception {
        long now = 1;
        String count = command(out, in, "WRITES");
        reader.start(now);
        int reads = 0;
        while (request != null) {
            assert ++reads <= 22;
            StringBuilder hex = new StringBuilder();
            for (byte v : request) hex.append(String.format(Locale.ROOT, "%02x", v & 255));
            String wire = command(out, in, hex.toString());
            byte[] d = new byte[8];
            for (int i = 0; i < 8; i++) d[i] = (byte)Integer.parseInt(wire.substring(i*2, i*2+2), 16);
            request = null;
            if (reads == 2) {
                byte[] ack = d.clone();
                ack[0] = 0x60;
                reader.receive(ack, ++now);
                assert reader.busy() && request == null;
                if (scenario == 1) now += 3000;
                if (scenario == 2) reader.stop();
            }
            if (scenario == 3 && reads == 12) d[4] ^= 1;
            if (scenario == 4 && reads == 22) d[4] = 34;
            if (scenario == 5 && d[3] == 6) d = new byte[]{(byte)0x80,(byte)0xd7,32,6,0,0,2,6};
            if (scenario == 6 && reads == 3) d = new byte[]{(byte)0x80,(byte)0xd7,32,2,0,0,6,6};
            if (scenario == 7 && d[3] == 10) d[4] = 32;
            reader.receive(d, ++now);
        }
        assert !reader.busy() && reader.status().contains(expected) : reader.status();
        assert count.equals(command(out, in, "WRITES"));
    }

    public static void main(String[] args) throws Exception {
        Process c = new ProcessBuilder(args[0]).redirectError(ProcessBuilder.Redirect.INHERIT).start();
        try (BufferedReader in = new BufferedReader(new InputStreamReader(c.getInputStream(), "US-ASCII"));
             PrintWriter out = new PrintWriter(c.getOutputStream(), true)) {
            String[] expected = {"12445/-384", "超时", "已停止", "两次回读不一致",
                    "车型不符", "Flash 未核实", "0x06060000", "存档车型或系数异常"};
            for (int i = 0; i < expected.length; i++) new SensorReadbackTest().exercise(out, in, i, expected[i]);
        }
        assert c.waitFor() == 0;
        int[] v = SensorReadback.preview(992, 3516, 405, 3696, 80.25);
        assert Arrays.equals(v, new int[]{12361, -346, 2438, -987}) : Arrays.toString(v);
        for (double bad : new double[]{0, 86, Double.NaN, Double.POSITIVE_INFINITY}) {
            try { SensorReadback.preview(992,3516,405,3696,bad); throw new AssertionError(); }
            catch (IllegalArgumentException expected) { /* rejected */ }
        }
        try { SensorReadback.preview(992,Integer.MIN_VALUE,405,3696,80.25); throw new AssertionError(); }
        catch (IllegalArgumentException expected) { /* rejected */ }
        System.out.println("SensorReadback Java/C, stale ACK, abort, mismatch, timeout, no writes: PASS");
    }
}
