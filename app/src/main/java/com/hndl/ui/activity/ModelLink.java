package com.hndl.ui.activity;

import java.util.zip.CRC32;

/** 0x20D4 is diagnostic only. No activation or Flash commands. */
final class ModelLink {
    interface Result { void finish(int[] sample, String error); }
    private final CalibrationLink.Transport io;
    private int[] w;
    private Result listener;
    private long start;
    private int step;

    ModelLink(CalibrationLink.Transport io) { this.io = io; }

    static int[] profile(int id, int bore, int rod, int count, int[] pins) {
        if (id < 101 || id > 999999 || rod < 1 || bore <= rod || bore > 500 ||
                count < 1 || count > 4 || pins.length != 9)
            throw new IllegalArgumentException("编号101–999999，0＜杆径＜缸径≤500 mm，缸数1–4");
        int[] p = {id, bore | rod << 16, count, 0, 0, 0};
        long used = 0;
        for (int i = 0; i < pins.length; i++) {
            int n = pins[i];
            if (n == 0) continue;
            if (n < 1 || n > 45 || n == 6 || n == 7 || n == 12 || n == 15 ||
                    (used & (1L << n)) != 0)
                throw new IllegalArgumentException("输出步号重复、越界或占用保留脚");
            used |= 1L << n;
            p[3+i/4] |= n << (8*(i%4));
        }
        return p;
    }

    void begin(int[] profile, int nonce, long now, Result result) {
        if (listener != null || profile.length != 6 || nonce == 0) throw new IllegalStateException();
        w = new int[(profile[2] >>> 8) == 0 ? 20 : 21];
        w[0] = nonce;
        System.arraycopy(profile, 0, w, 1, 6);
        // The on-disk template IDs stay stable. Require segmented CG on the two
        // updated curves so older firmware cannot populate their new CSV files.
        int code = w[3] >>> 8;
        if (code == 1 || code == 4) w[3] |= 1 << 16;
        listener = result;
        start = now;
        step = 0;
        send();
    }

    private void send() {
        int v = step < 7 ? w[step] : 0;
        byte[] frame = {(byte)(step < 7 ? 0x23 : 0x43), (byte)0xd4, 32, (byte)step,
                (byte)v, (byte)(v>>>8), (byte)(v>>>16), (byte)(v>>>24)};
        boolean sent;
        try { sent = io.send(frame); } catch (RuntimeException ex) { sent = false; }
        if (!sent) end("发送失败");
    }

    void tick(long now) {
        if (listener != null && now-start >= 4500) end("车型读取超时");
    }
    void cancel() { listener = null; }
    private void end(String why) {
        Result r = listener;
        listener = null;
        r.finish(why == null ? w.clone() : null, why);
    }

    void receive(byte[] d, long now) {
        tick(now);
        if (listener == null || d.length != 8 || d[1] != (byte)0xd4 ||
                d[2] != 32 || d[3] != step) return;
        int v = (d[4]&255) | (d[5]&255)<<8 | (d[6]&255)<<16 | d[7]<<24;
        if (d[0] == (byte)0x80) {
            String hint = v == 0x06090030 && (w[3] & (1 << 16)) != 0 ?
                    "，请核对分段重心固件和模板参数" : "";
            end("控制器拒绝 0x"+Integer.toHexString(v)+hint);
            return;
        }
        if (d[0] != 0x60 || (step < 7 && v != w[step])) { end("车型应答不符"); return; }
        w[step++] = v;
        if (step < w.length) { send(); return; }
        CRC32 crc = new CRC32();
        for (int i = 0; i < w.length-1; i++) CalibrationLink.word(crc, w[i]);
        if ((int)crc.getValue() != v || (w[7]|w[8]|w[9]) == 0 ||
                (w[7]&w[8]&w[9]) == -1 || (w[13] != 5 && w[13] != 6))
            end("车型快照校验失败");
        else end(null);
    }
}
