package com.hndl.ui.activity;

import java.io.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Locale;

/** Run with -ea against motion_ctrl/tests/calibration_bridge.c. No Android or hardware needed. */
public final class CalibrationIntegration implements CalibrationLink.Listener {
    private final BufferedReader input;
    private final PrintWriter output;
    private final CalibrationLink link;
    private final Process process;
    private byte[] pending;
    private String error;
    private CalibrationLink.Header header;
    private int[] snapshot;
    private long time;
    private int count;
    private int token = 0x22334455;
    private boolean sendOk = true;
    private int arm = 5;

    private CalibrationIntegration(String bridge) throws IOException {
        process = new ProcessBuilder(bridge).redirectError(ProcessBuilder.Redirect.INHERIT).start();
        input = new BufferedReader(new InputStreamReader(process.getInputStream(), "US-ASCII"));
        output = new PrintWriter(new OutputStreamWriter(process.getOutputStream(), "US-ASCII"), true);
        link = new CalibrationLink(d -> {
            assert pending == null;
            if (sendOk) pending = d;
            return sendOk;
        });
    }

    @Override public void done(CalibrationLink.Header h, int[] p) { header = h; snapshot = p; }
    @Override public void failed(String why) { error = why; }
    private String command(String s) throws IOException {
        output.println(s);
        String r = input.readLine();
        if (r == null) throw new EOFException(s);
        return r;
    }

    private static String hex(byte[] data) {
        StringBuilder b = new StringBuilder();
        for (byte d : data) b.append(String.format(Locale.ROOT, "%02x", d & 255));
        return b.toString();
    }
    private byte[] exchange() throws IOException {
        assert pending != null;
        String r = command(hex(pending));
        assert r.length() == 16 : r;
        byte[] d = new byte[8];
        for (int i = 0; i < 8; i++) d[i] = (byte)Integer.parseInt(r.substring(i*2, i*2+2), 16);
        pending = null;
        count++;
        return d;
    }
    private void receive(byte[] d) {
        link.section(arm == 5 ? 5 : 3, time += 10);
        link.receive(d, time);
    }

    private void begin(boolean sample, CalibrationLink.Header old, int pair) {
        snapshot = null; header = null; error = null;
        link.section(arm == 5 ? 5 : 3, time);
        link.begin(arm, sample, old, pair, token += 2, time, this);
    }
    private void pump() throws IOException {
        int n = 0;
        while (pending != null) {
            receive(exchange());
            if (++n > 40) throw new AssertionError("request loop");
        }
        assert !link.busy();
    }

    private CalibrationLink.Header read() throws IOException {
        begin(false, null, 0);
        pump();
        assert error == null && header != null : error;
        return header;
    }
    private void pose(int a, String data) throws IOException {
        arm = a;
        String status = command("POSE " + a + " " + data);
        assert status.startsWith("POSE 1 ") : status;
        link.section(arm == 5 ? 5 : 3, time);
    }
    private void save(CalibrationLink.Header before, int pair) throws IOException {
        begin(false, before, pair);
        pump();
        assert error == null && header.saved(pair) : error;
    }

    // Synthetic ADC fixtures. True K/C are 905/-27 and 925/-29, respectively.
    // The 5-section last point and 6-section second point follow lowering (+35).
    private static final String[][] POSES = {
        {"880 4000 250 290", "880 4000 259 210", "880 5000 256 124", "880 4000 302 124"},
        {"880 4830 235 210", "1504 4005 279 161", "1504 5000 291 238", "1504 6005 317 247"}
    };
    private static final int[] PAYLOAD = {0, 50, 100, 300};

    private static void rejected(Runnable task) {
        try { task.run(); throw new AssertionError("accepted invalid input"); }
        catch (IllegalArgumentException expected) { /* expected */ }
    }

    private CalibrationLink.Header calibrate(int mode) throws IOException {
        String[] poses = POSES[mode - 5];
        ArrayList<CalibrationFit.Sample> rows = new ArrayList<>();
        for (int i = 0; i < poses.length; i++) {
            pose(mode, poses[i]);
            begin(true, null, 0);
            pump();
            assert error == null && snapshot != null && header.arm == mode : error;
            assert header.defaults == (895 | (-42 << 16)) && header.active == header.defaults;
            int[] wrongAd = snapshot.clone();
            wrongAd[2] ^= 1;
            rejected(() -> new CalibrationFit.Sample(header, wrongAd, 0, 20, 0));
            wrongAd[2] ^= 0x10001;
            rejected(() -> new CalibrationFit.Sample(header, wrongAd, 0, 20, 0));
            CalibrationFit.Sample point = new CalibrationFit.Sample(header, snapshot, PAYLOAD[i], 20, 0);
            int fixture = mode == 5 ? (905 | (-27 << 16)) : (925 | (-29 << 16));
            assert point.predict(fixture) == point.target() : "residual/direction applied incorrectly";
            String row = "1_" + i;
            String record = point.encode(row);
            assert CalibrationFit.Sample.decode(header, row, record).display().equals(point.display());
            assert CalibrationFit.Sample.decode(header, row + "x", record) == null;
            rejected(() -> CalibrationFit.Sample.decode(header, row, record + "0"));
            rows.add(point);
        }
        rejected(() -> CalibrationFit.fit(header, rows, 30));
        rejected(() -> CalibrationFit.fit(header, rows.subList(0,3), 20));
        rejected(() -> CalibrationFit.fit(header, Arrays.asList(rows.get(1), rows.get(2),
                rows.get(3),rows.get(2)), 20));
        CalibrationFit.Result result = CalibrationFit.fit(header, rows, 20);
        CalibrationLink.Header before = header;
        assert result.after < result.before && result.heldOut < result.before;
        pose(mode, poses[0]);
        save(before, result.pair);
        assert header.revision > before.revision;
        CalibrationLink.Header after = header;
        int writes = Integer.parseInt(command("WRITES"));
        save(after, result.pair);
        assert Integer.parseInt(command("WRITES")) == writes;
        begin(false, before, before.active);
        pump();
        assert error != null && header == null;
        command("BOOT");
        for (int i = 0; i < poses.length; i++) {
            pose(mode, poses[i]);
            begin(true, null, 0);
            pump();
            assert after.same(header) && snapshot != null : error;
            assert rows.get(i).predict(result.pair) == (snapshot[3] >> 16);
        }
        rejected(() -> CalibrationFit.fit(header, rows, 20));
        System.out.println("Synthetic " + after.describe() + "\n" + result.summary());
        return after;
    }

    private void rejectOldSixFixture() throws IOException {
        // The 8.80 m row has no coverage at this radius. 15.00 must
        // not acquire a synthetic rating from the adjacent 15.04 m row.
        String initial = command("WRITES");
        pose(6, "1500 4000 292 210");
        begin(true, null, 0);
        pump();
        assert snapshot == null && error.contains("0x08000023") : error;
        assert initial.equals(command("WRITES"));
        // Previously acceptable with the old low-pressure term. Under the new
        // directional model these labels fail held-out validation. Never write them.
        String[] data = {"880 4830 234 170", "1504 4000 292 210",
                "1504 5000 292 210", "1504 6000 322 209"};
        ArrayList<CalibrationFit.Sample> rows = new ArrayList<>();
        String writes = command("WRITES");
        for (int i = 0; i < data.length; ++i) {
            pose(6, data[i]);
            begin(true, null, 0);
            pump();
            assert snapshot != null && error == null;
            rows.add(new CalibrationFit.Sample(header, snapshot, PAYLOAD[i], 20, 0));
        }
        rejected(() -> CalibrationFit.fit(header, rows, 20));
        assert command("WRITES").equals(writes);
        System.out.println("old six-section synthetic labels rejected without writing: PASS");
    }

    private void errors() throws IOException {
        pose(5, POSES[0][0]);
        assert command("2317100000000000").startsWith("80"); // no pushrod driver
        assert command("2317100001000000").startsWith("80");
        assert command("2331200001020304").startsWith("80");
        assert command("2332200001020304").startsWith("80");
        assert command("2310100173617665").startsWith("80");
        assert command("231110006c6f6164").startsWith("80");
        assert command("231110016c6f6164").startsWith("60");
        pose(5, POSES[0][0]);
        assert command("2328200101000000").equals("8028200102000106");
        assert command("4f28200100000000").equals("6028200100000000");
        assert read().arm == 5;
        assert command("23d6200001020304").startsWith("80");
        sendOk = false;
        begin(false, null, 0);
        assert error != null && !link.busy();
        sendOk = true;
        begin(false, null, 0);
        byte[] first = exchange();
        link.receive(new byte[7], time);
        link.receive(new byte[8], time);
        assert link.busy() && pending == null;
        first[4] ^= 1;
        receive(first);
        assert error != null && !link.busy();
        begin(false, null, 0);
        receive(exchange());
        byte[] wrong = exchange();
        wrong[5] ^= 1;
        receive(wrong);
        pump();
        assert error != null && header == null;
        begin(false, null, 0);
        exchange();
        link.tick(time += 1000);
        assert error != null && !link.busy();
        begin(false, null, 0);
        exchange();
        link.section(1, time);
        assert !link.busy() && error != null;
        begin(false, null, 0);
        exchange();
        link.stop();
        assert !link.busy() && error != null;
        command("WAIT 400");
        begin(true, null, 0);
        pump();
        assert error != null && snapshot == null;
        command("FAULT");
        begin(true, null, 0);
        pump();
        assert error != null && snapshot == null;
        for (String s : new String[]{"NaN","1.001","1e2","-1","∞","","9999","1,00","."})
            rejected(() -> CalibrationFit.hundredths(s,0,1200));
        assert CalibrationFit.hundredths(" 0.2 ",1,100) == 20;
        assert CalibrationFit.supported(6,2128,8000) && !CalibrationFit.supported(6,2129,8000);
        assert !CalibrationFit.supported(5,3380,7501) && !CalibrationFit.supported(0,880,4800);
        int base = 895 | (-42 << 16);
        int[] h = {CalibrationLink.PROFILE, 1, 2, 3, 4, 24, 0, base, 0, 0, base};
        assert new CalibrationLink.Header(5, h).active == base;
        h[0] = 0x4a540201;
        rejected(() -> new CalibrationLink.Header(5, h));
        h[0] = 0x4a540202;
        rejected(() -> new CalibrationLink.Header(5, h));
        h[0] = CalibrationLink.PROFILE;
        h[7] = h[10] = 867 | (-44 << 16);
        rejected(() -> new CalibrationLink.Header(5, h));
        h[7] = h[10] = base;
        for (int bad : new int[] {0, 25, 56, 248, 0x10018}) {
            h[5] = bad;
            rejected(() -> new CalibrationLink.Header(6, h));
        }
        for (int pressure = 0; pressure <= 4000; ++pressure)
            assert CalibrationFit.factoryAd(pressure) == 576 + pressure * 72 / 125;
        System.out.println("invalid values, wrong arm, old writes/profile, AD, CRC, timeout, exit, stale sample: PASS");
    }

    private void verifyRecovery(CalibrationLink.Header five, CalibrationLink.Header six) throws IOException {
        pose(5, POSES[0][0]);
        assert read().same(five);
        int before = Integer.parseInt(command("WRITES"));
        assert command("2310200120000000").startsWith("60"); // same boom, different duty
        pose(5, POSES[0][0]);
        CalibrationLink.Header otherDuty = read();
        assert otherDuty.active == five.defaults && otherDuty.stored == five.active;
        assert otherDuty.storedDuty == 24 && otherDuty.duty == 32;
        begin(false, five, five.defaults);
        pump();
        assert error != null && header == null && Integer.parseInt(command("WRITES")) == before;
        assert command("2310200118000000").startsWith("60");
        pose(5, POSES[0][0]);
        assert read().same(five);
        begin(false, five, five.defaults);
        while ((pending[3] & 255) != 0x21) receive(exchange());
        exchange(); // successful controller commit, lost acknowledgement
        link.tick(time += 1000);
        assert error.contains("未确认") && header == null;
        command("BOOT");
        pose(5, POSES[0][0]);
        assert read().saved(five.defaults);
        pose(6, POSES[1][0]);
        assert read().same(six);
        begin(false, six, six.defaults);
        while ((pending[3] & 255) != 0x21) receive(exchange());
        receive(exchange());
        byte[] ack = exchange();
        receive(ack);
        byte[] modifiedRead = exchange();
        modifiedRead[4] ^= 1;
        receive(modifiedRead);
        pump();
        assert error.contains("未确认") && header == null;
        assert read().saved(six.defaults);
        command("FAIL");
        begin(false, header, six.active);
        pump();
        assert error != null && header == null;
        command("BOOT");
        pose(6, POSES[1][0]);
        assert read().saved(six.defaults);
        command("CORRUPT");
        begin(false, null, 0);
        pump();
        assert error != null && header == null;
        System.out.println("drop commit ACK, tampered post-read, rollback, write failure, corrupt flash: PASS");
    }

    private void models() throws IOException {
        command("BOOT");
        command("POSE 6 880 4830 235 210");
        ModelLink model = new ModelLink(d -> { pending = d; return true; });
        int[] pins = {26,24,43,18,36,17,16,11,33};
        for (int test = 0; test < 7; test++) {
            int[] p = ModelLink.profile(101, test == 0 ? 210 : 200, 160, 2, pins);
            if (test == 2) p[3] = 6;
            if (test == 3) p[3] = 257;
            if (test == 4) p[1] = 160 | 160<<16;
            snapshot = null;
            error = null;
            model.begin(p, ++token, time, (data, why) -> { snapshot = data; error = why; });
            if (test == 6) { pending = null; model.tick(time+4500); }
            while (pending != null) {
                byte[] reply = exchange();
                if (test == 5 && reply[3] == 18) reply[4] ^= 1;
                model.receive(reply, time += 10);
            }
            if (test >= 2) { assert snapshot == null && error != null; continue; }
            assert snapshot != null : error;
            int[] s = snapshot;
            assert s[10] == 32 && s[13] == 6 && s[14] == 880 && s[15] == 4830;
            assert s[11] == (test == 0 ? 34636 : 31416);
            assert s[12] == (test == 0 ? 14530 : 11310);
            assert s[18] == ((s[17]&65535)*s[11] - (s[17]>>>16)*s[12])*2/100;
        }
        // New template protocol, alternating with legacy drafts. No coefficient writes.
        String before = command("WRITES");
        int[] weights = new int[4];
        int[] codes = {0,1,2,3,0,5,2,1,1,1,1,1,1,1,1,2,3};
        for (int k = 1; k < codes.length; ++k) {
            int code = codes[k];
            int section = k == 6 || k == 7 ? 6 : 5;
            int len = k == 7 ? 4000 : k == 8 ? 3377 : 1500;
            command("POSE "+section+" "+len+" 6000 "+(k >= 14 ? 350 : 235)+" 210");
            int[] p = ModelLink.profile(200, code == 2 ? 200 : 210,
                    code == 1 && k != 9 ? 170 : 160, 1, pins);
            p[2] |= code << 8;
            snapshot = null;
            error = null;
            model.begin(p,++token,time,(data,why) -> { snapshot=data; error=why; });
            while (pending != null) {
                byte[] d = exchange();
                if (k == 10 && d[3] == 19) d[4] ^= 1;
                model.receive(d,time+=10);
            }
            if (k == 5 || k == 9 || k == 10) {
                assert snapshot == null && error != null;
                continue;
            }
            assert snapshot != null : error;
            if (k == 4) { assert snapshot.length == 20; continue; }
            assert snapshot.length == 21;
            int raw = snapshot[19];
            if (k == 6 || k == 8) { assert raw == Integer.MIN_VALUE; continue; }
            assert raw != Integer.MIN_VALUE;
            if (k <= 3 || k >= 14) weights[code] = raw;
            if (k >= 11 && k <= 13) assert raw == weights[1];
            // Independent floating-point check of signed gross load, including hinge projection.
            double cg = code == 1 ? (section == 6 ? 15.41 : 6.58+1.21*(8.69-6.58)/4.99)
                                  : 6.494+0.88*(8.485-6.494)/5.22;
            double x = 2.45, y = 4.9*Math.sin(Math.PI/3);
            double lever = (x*0.8+y*1.8)/Math.hypot(x-1.8,y+0.8);
            double gross = (snapshot[18]*lever/9800 - (code == 1 ? 4.756 : 4.446)*cg*0.5)/(len*0.005);
            assert Math.abs(gross - raw/100.0) < 0.05 : gross+" vs "+raw;
        }
        assert weights[1] != weights[2] && weights[2] != weights[3] : Arrays.toString(weights);
        for (int code = 1; code <= 4; code++) {
            StructureTemplate t = StructureTemplate.find(code);
            assert "1".equals(t.draft.split(",",-1)[4]);
        }
        assert StructureTemplate.find(2).label.startsWith("JTC12H5C-1A ");
        assert StructureTemplate.find(3).label.startsWith("JTC12H5C-1 ");
        assert StructureTemplate.find(1).details.contains("M0.79");
        assert StructureTemplate.find(1).details.contains("0.4469");
        int[] h6b = ModelLink.profile(202,210,170,1,pins);
        h6b[2] |= 1 << 8;
        int firstFive = 0;
        for (int arm : new int[]{5,6,5}) {
            command("POSE "+arm+" 3376 6000 350 210");
            snapshot = null;
            model.begin(h6b,++token,time,(data,why) -> { snapshot=data; error=why; });
            while (pending != null) model.receive(exchange(),time+=10);
            assert snapshot != null && snapshot[3] == 0x10101 && snapshot[13] == arm : error;
            assert snapshot[11] == 34636 && snapshot[12] == 11938;
            if (arm == 5) {
                if (firstFive != 0) assert snapshot[19] == firstFive;
                firstFive = snapshot[19];
            } else {
                double delta = 4.756*(14.8-13.38)/33.76;
                assert Math.abs((snapshot[19]-firstFive)/100.0-delta) < 0.02;
            }
        }
        h6b[2] = (1 << 8) | 2;
        model.begin(h6b,++token,time,(data,why) -> { snapshot=data; error=why; });
        while (pending != null) model.receive(exchange(),time+=10);
        assert snapshot == null && error != null;
        System.out.println("H6B 33.76m 5/6/5, template revisions, single-cylinder check: PASS");
        StructureTemplate ten = StructureTemplate.find(4);
        String[] fields = ten.draft.split(",",-1);
        assert fields.length == 14 && fields[1].equals("JTC10H5B");
        for (int i = 5; i < 14; i++) assert fields[i].isEmpty();
        assert ten.details.contains("0.4957") && !ten.details.contains("2.85");
        for (int len : new int[]{869,870,1376,1882,2135,2388,2894,3400,3401,1500}) {
            int section = len == 1500 ? 6 : 5;
            command("POSE "+section+" "+len+" 6000 350 210");
            int[] p = ModelLink.profile(201,Integer.parseInt(fields[2]),Integer.parseInt(fields[3]),1,new int[9]);
            p[2] |= ten.code << 8;
            snapshot = null;
            model.begin(p,++token,time,(data,why) -> { snapshot=data; error=why; });
            while (pending != null) model.receive(exchange(),time+=10);
            assert snapshot != null : error;
            assert snapshot[3] == 0x10401;
            assert snapshot[11] == 25447 && snapshot[12] == 7775;
            if (section != 5 || len < 870 || len > 3400) {
                assert snapshot[19] == Integer.MIN_VALUE;
                continue;
            }
            double x = 4.61*0.5, y = 4.61*Math.sin(Math.PI/3);
            double lever = (x*0.75+y*1.7)/Math.hypot(x-1.7,y+0.75);
            double cg = len == 870 ? 4.367 : len == 1376 ? 5.928 : len == 3400 ? 12.271 :
                    7.514+(len-1882)*(10.685-7.514)/1012;
            double gross = (snapshot[18]*lever/9800 - 3.762*cg*0.5)/(len*0.005);
            assert Math.abs(gross-snapshot[19]/100.0) < 0.05 : gross+" vs "+snapshot[19];
        }
        System.out.println("JTC10H5B template, areas, signed hinge, interpolation and domain: PASS");
        assert before.equals(command("WRITES"));
        System.out.println("template weights (synthetic 0.01t), legacy, domain, CRC: "+Arrays.toString(weights));
        System.out.println("model snapshots, geometry, pins, CRC, timeout: PASS");
    }

    private int referenceFlags;
    private int[] diagnostic;

    private void emptyRow() {
        referenceFlags = 0;
        diagnostic = snapshot = null;
        error = null;
        header = null;
        link.section(arm == 5 ? 5 : 3, time);
        link.begin(arm, true, null, 0, token += 2, time, this, (h, data, flags) -> {
            assert h.arm == arm && !link.busy() && flags != 0;
            new CalibrationFit.Sample(h, data, 0, 20, 0);
            referenceFlags = flags;
            diagnostic = data;
        });
    }

    private void emptyReferences() throws IOException {
        command("BOOT");
        String writes = command("WRITES");
        for (int mode : new int[]{5, 6}) {
            String point = mode == 5 ? "1379 4041 276 191" : "880 4830 235 210";
            pose(mode, point);
            emptyRow();
            pump();
            assert error == null && snapshot != null && diagnostic == null : error;
            int[] valid = snapshot;
            if (mode == 5) assert valid[2] == (849 | 588 << 16);
            command("FORCE 1");
            begin(true, null, 0); // No diagnostic path on an ordinary load row.
            pump();
            assert error.contains("0x08000023") && snapshot == null;
            emptyRow();
            pump();
            assert error == null && snapshot == null && header == null && (referenceFlags & 1) != 0;
            assert Arrays.equals(valid, diagnostic);
            emptyRow();
            while (pending[3] != 0x1f) receive(exchange());
            byte[] crc = exchange();
            crc[4] ^= 1;
            receive(crc);
            assert error.contains("校验失败") && snapshot == null && diagnostic == null;
            emptyRow();
            while (pending[3] != 0x18) receive(exchange());
            byte[] legacy = exchange();
            legacy[0] = (byte)0x80;
            legacy[4] = 0x21; legacy[5] = legacy[6] = 0; legacy[7] = 8;
            receive(legacy);
            assert error.contains("0x08000023") && diagnostic == null && snapshot == null;
            command("FORCE 0");
            command("JITTER");
            emptyRow();
            pump();
            assert error == null && snapshot == null && (referenceFlags & 4) != 0 : error;
            command("FAULT");
            emptyRow();
            pump();
            assert error != null && diagnostic == null && snapshot == null;
            pose(mode, point);
            emptyRow();
            pump();
            assert error == null && snapshot != null && diagnostic == null : error;
        }
        assert writes.equals(command("WRITES"));
        command("BOOT");
        System.out.println("empty hook 5/6: stable, force, jitter, CRC, legacy, fault, recovery, no writes: PASS");
    }

    private static String reject(CalibrationLink channel, int arm, long time) {
        String[] result = {null};
        channel.begin(arm, true, null, 0, 1, time, new CalibrationLink.Listener() {
            public void done(CalibrationLink.Header h, int[] p) { throw new AssertionError("unexpected success"); }
            public void failed(String s) { result[0] = s; }
        });
        channel.receive(new byte[]{(byte)0x80, (byte)(0xd0 + arm), 32, 0, 35, 0, 0, 8}, time);
        assert result[0].contains("0x08000023") && !channel.busy();
        return result[0];
    }

    private static void diagnosticHints() {
        CalibrationLink channel = new CalibrationLink(frame -> true);
        channel.io(5, 2, 1000);
        assert reject(channel, 5, 1010).contains("强制解除打开");
        channel.io(5, 4, 1020); // The overload-release input is a different signal.
        assert !reject(channel, 5, 1021).contains("强制解除打开");
        channel.alarm(0x85, 5, 1030);
        String all = reject(channel, 5, 1040);
        for (String flag : new String[]{"强制解除打开", "过卷", "超载", "P1大腔异常", "P2小腔异常"})
            assert all.contains(flag);
        assert reject(channel, 5, 1331).contains("0.8 秒");
        channel.alarm(128, 0, 1340);
        channel.io(3, 0, 1350);
        assert !reject(channel, 6, 1360).contains("强制解除打开");
        channel.alarm(4, 1, 1370);
        channel.stop();
        channel.io(3, 0, 1380);
        assert reject(channel, 6, 1390).contains("0.8 秒");
        System.out.println("sample rejection PDO hints, freshness, arm change, stop: PASS");
    }

    public static void main(String[] args) throws Exception {
        diagnosticHints();
        CalibrationIntegration t = new CalibrationIntegration(args[0]);
        try {
            t.emptyReferences();
            t.models();
            t.errors();
            t.rejectOldSixFixture();
            CalibrationLink.Header five = t.calibrate(5), six = t.calibrate(6);
            t.verifyRecovery(five, six);
            System.out.println("Java <-> C request/reply pairs: " + t.count);
        } finally {
            t.output.close();
            t.input.close();
            if (t.process.waitFor() != 0) throw new AssertionError("bridge exited abnormally");
        }
    }
}
