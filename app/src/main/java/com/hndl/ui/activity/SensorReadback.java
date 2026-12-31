package com.hndl.ui.activity;

import java.util.Arrays;
import java.util.Locale;

/** Read-only diagnostic. All methods run on the UI thread. */
final class SensorReadback {
    interface Sender { boolean send(byte[] frame); }
    private final Sender sender;
    private final int[] values = new int[10];
    private int[] first;
    private int step = -1;
    private long sentAt;
    private boolean extended;
    private String message = "";

    SensorReadback(Sender sender) { this.sender = sender; }
    boolean busy() { return step >= 0; }
    String status() { return message; }
    private void finish(String text) {
        step = -1;
        first = null;
        message = text;
    }
    void stop() { finish("已停止回读"); }

    void start(long now) {
        if (busy()) return;
        message = "正在核对车型及两次回读…";
        first = null;
        Arrays.fill(values, 0);
        request(0, now);
    }

    private boolean model() { return step == 0 || step == 11; }

    private void request(int next, long now) {
        step = next;
        sentAt = now;
        byte[] frame = {0x43, (byte)(model() ? 0x22 : 0xd7), 0x20,
                (byte)(model() ? 1 : step), 0, 0, 0, 0};
        if (!sender.send(frame)) finish("回读发送失败，请检查通讯");
    }

    void tick(long now) {
        if (busy() && now - sentAt >= 3000) finish("回读超时，数据未确认");
    }

    void receive(byte[] d, long now) {
        tick(now);
        if (!busy() || d == null || d.length != 8 || now < sentAt || d[2] != 0x20 ||
                (d[1] & 255) != (model() ? 0x22 : 0xd7) ||
                (d[3] & 255) != (model() ? 1 : step)) return;
        int value = (d[4]&255) | (d[5]&255)<<8 | (d[6]&255)<<16 | d[7]<<24;
        if ((d[0]&255) == 0x80) {
            // Muse 9f2b695 supplies active coefficients only. No storage guarantee.
            if (step == 6 && value == 0x06020000) complete(false, now);
            else finish(String.format(Locale.ROOT, "回读被拒绝 0x%08X，数据未确认", value));
            return;
        }
        if (model()) {
            if (d[0] != 0x60) return;
            if (value != 32) { finish("车型不符，仅支持 JTC12H6C-1（32）"); return; }
            if (step == 0) request(1, now);
            else finish(describe());
            return;
        }
        if (d[0] != 0x43) return; // 0x60 can be a delayed write acknowledgement.
        values[step - 1] = value;
        if (step == 10) complete(true, now);
        else request(step + 1, now);
    }

    private void complete(boolean hasArchive, long now) {
        if (first == null) {
            first = values.clone();
            extended = hasArchive;
            Arrays.fill(values, 0);
            request(1, now);
        } else if (extended != hasArchive || !Arrays.equals(values, first)) {
            finish("两次回读不一致，数据未确认");
        } else request(11, now);
    }

    private boolean valid(int offset) {
        return values[offset] >= 5000 && values[offset] <= 30000 &&
                values[offset+2] >= 500 && values[offset+2] <= 6000 &&
                values[offset+1] == (short)values[offset+1] &&
                values[offset+3] == (short)values[offset+3];
    }

    private String describe() {
        if (!valid(0) || (values[4] != 0 && values[4] != 32))
            return "运行系数异常或车型不符，数据未确认";
        String current = "车型 32 · 运行系数  " + pair(values, 0);
        if (!extended) return current + "\n此固件无独立存档回读，Flash 未核实";
        if (values[9] == 0 && (values[5]|values[6]|values[7]|values[8]) == 0)
            return current + "\n未找到车型 32 的传感器存档";
        if (values[9] != 32 || !valid(5)) return "存档车型或系数异常，数据未确认";
        boolean equal = true;
        for (int i = 0; i < 4; i++) equal &= values[i] == values[i+5];
        return current + "\n传感器存档  " + pair(values, 5) +
                (equal ? "\n两组系数一致，未验证断电保持" : "\n运行值与存档不一致，禁止用于标定");
    }

    static String pair(int[] v, int i) {
        return "拉线 K/C " + v[i] + "/" + v[i+1] + "   角度 K/C " + v[i+2] + "/" + v[i+3];
    }

    static int[] preview(int base, int full, int zero, int high, double degrees) {
        if (base <= 0 || base > 4095 || full <= 0 || full > 4095 || full - base < 100 || zero <= 0 ||
                zero > 4095 || high <= 0 || high > 4095 || high - zero < 20 || !(degrees > 0 && degrees <= 85))
            throw new IllegalArgumentException();
        int k = (int)Math.round(3120.0 * 10000 / (full - base));
        int a = (int)Math.round(degrees * 100000 / (high - zero));
        if (k < 5000 || k > 30000 || a < 500 || a > 6000)
            throw new IllegalArgumentException();
        return new int[]{k, 880 - k * base / 10000, a, -(a * zero / 1000)};
    }
}
