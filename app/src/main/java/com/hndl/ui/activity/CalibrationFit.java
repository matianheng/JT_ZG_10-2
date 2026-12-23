package com.hndl.ui.activity;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.zip.CRC32;

/** Fixed-point observations only. Never parse rounded PDO display strings for a fit. */
final class CalibrationFit {
    private CalibrationFit() {}

    static int hundredths(String text, int min, int max) {
        String input = text == null ? "" : text.trim();
        if (!input.matches("[0-9]{1,3}(\\.[0-9]{1,2})?"))
            throw new IllegalArgumentException("数字格式无效，最多保留两位小数");
        int value = new BigDecimal(input).movePointRight(2).intValueExact();
        if (value < min || value > max) throw new IllegalArgumentException("数值超出标定范围");
        return value;
    }
    static String decimal(int value) { return BigDecimal.valueOf(value, 2).toPlainString(); }

    static int factoryAd(int pressure) {
        return 576 + pressure * 576 / 1000; // 0.01 MPa, same truncation as 0x1B8
    }

    static boolean supported(int arm, int length, int angle) {
        return length >= 870 && angle > 0 && (arm == 5 ? length <= 3380 && angle <= 7500 :
                arm == 6 && length <= 2128 && angle <= 8000);
    }

    static final class Sample {
        final String key;
        final int raw, adjusted, payload, hook, measured, length, angle, rated, fixed;
        private final int[] words;

        Sample(CalibrationLink.Header h, int[] data, int payload, int hook, int measured) {
            if (data == null || data.length != 6) throw new IllegalArgumentException("缺少控制器快照");
            key = h.key();
            words = data.clone();
            this.payload = payload;
            this.hook = hook;
            this.measured = measured;
            length = data[0] & 65535;
            angle = data[0] >>> 16;
            raw = (short)data[3];
            adjusted = data[3] >> 16;
            rated = data[4] & 65535;
            int pct = data[4] >>> 16;
            if (!supported(h.arm, length, angle) || (data[1] & 65535) == 0 || (data[1] & 65535) >= 4000 ||
                    (angle < 500 && (data[1] & 65535) < 300) || (data[1] >>> 16) >= 640 ||
                    (data[2] & 65535) != factoryAd(data[1] & 65535) ||
                    (data[2] >>> 16) != factoryAd(data[1] >>> 16) ||
                    (data[5] & 65535) == 0 || (data[5] >>> 16) == 0 ||
                    rated <= 0 || pct >= 9000 || pct != Math.max(0, adjusted) * 10000 / rated ||
                    payload < 0 || payload > 1200 || hook <= 0 || hook > 100 ||
                    measured < 0 || measured > 6000 || payload + hook >= rated ||
                    (h.arm == 6 && (payload + hook > 520 || adjusted > 520)))
                throw new IllegalArgumentException("采样超出臂节、压力、重量或额定范围");
            // Preserve the legacy grid, arm residual and settled direction compensation exactly once.
            fixed = adjusted - linear(raw, h.active);
        }

        int target() { return payload + hook; }
        int predict(int pair) { return linear(raw, pair) + fixed; }
        String display() {
            return "臂长" + decimal(length) + "m 角度" + decimal(angle) + "° P1=" + (words[2] & 65535) +
                    " P2=" + (words[2] >>> 16) + " 实重" + decimal(adjusted) + "t 额定" +
                    decimal(rated) + "t 力矩" + decimal(words[4] >>> 16) + "% 计算幅度" +
                    decimal(words[5] & 65535) + "m 测量幅度" + decimal(measured) + "m 高度" +
                    decimal(words[5] >>> 16) + "m 原重" + decimal(raw) + "t 大腔" +
                    decimal(words[1] & 65535) + "MPa 小腔" + decimal(words[1] >>> 16) +
                    "MPa 钩重" + decimal(hook) + "t";
        }

        // A structured local record is bound to the exact plan, stage, controller and arm.
        // CSV imports are display-only. They must never generate this record.
        String encode(String row) {
            StringBuilder sb = new StringBuilder(key).append('|').append(row);
            for (int w : words) sb.append('|').append(w);
            sb.append('|').append(payload).append('|').append(hook).append('|').append(measured);
            CRC32 crc = new CRC32();
            crc.update(sb.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return sb.append('|').append(crc.getValue()).toString();
        }

        static Sample decode(CalibrationLink.Header h, String row, String record) {
            if (record == null || !record.startsWith(h.key() + "|" + row + "|")) return null;
            String[] s = record.split("\\|", -1);
            if (s.length != 12) throw new IllegalArgumentException("采样记录不完整");
            int[] data = new int[6];
            for (int i = 0; i < 6; ++i) data[i] = Integer.parseInt(s[i + 2]);
            Sample sample = new Sample(h, data, Integer.parseInt(s[8]), Integer.parseInt(s[9]),
                    Integer.parseInt(s[10]));
            if (!sample.encode(row).equals(record)) throw new IllegalArgumentException("采样记录校验失败");
            return sample;
        }
    }

    private static int linear(int raw, int pair) {
        return raw * CalibrationLink.gain(pair) / 1000 + CalibrationLink.offset(pair);
    }

    static final class Result {
        final int pair, count;
        final double before, after, heldOut;
        final int maxBefore, maxAfter;
        Result(int pair, int count, long oldSum, long newSum, long validation, int maxBefore, int maxAfter) {
            this.pair = pair;
            this.count = count;
            this.maxBefore = maxBefore;
            this.maxAfter = maxAfter;
            before = Math.sqrt((double)oldSum / count) / 100;
            after = Math.sqrt((double)newSum / count) / 100;
            heldOut = Math.sqrt((double)validation / count) / 100;
        }
        String summary() {
            return String.format(Locale.ROOT,
                    "%d 点，均方根误差 %.3f → %.3f t，分砝码留出 %.3f t\n最大绝对误差 %.2f → %.2f t",
                    count, before, after, heldOut, maxBefore / 100.0, maxAfter / 100.0);
        }
    }

    private static int regression(List<Sample> samples, int omit) {
        long sx = 0, sy = 0, sxx = 0, sxy = 0;
        int n = 0;
        for (Sample p : samples) {
            if (p.payload == omit) continue;
            long x = p.raw, y = p.target() - p.fixed;
            sx += x; sy += y; sxx += x*x; sxy += x*y; ++n;
        }
        long den = n * sxx - sx * sx;
        if (n < 2 || den <= 0) throw new IllegalArgumentException("修正前重量跨度不足");
        long gain = Math.round(1000.0 * (n * sxy - sx * sy) / den);
        if (gain < 700 || gain > 1050) throw new IllegalArgumentException("拟合增益越界，检查样本");
        // Re-estimate the intercept with exactly the controller's signed integer division.
        long residual = 0;
        for (Sample p : samples) if (p.payload != omit)
            residual += p.target() - p.fixed - p.raw * gain / 1000;
        long corr = Math.round((double)residual / n);
        if (corr < -100 || corr > 30) throw new IllegalArgumentException("拟合偏置越界，检查样本");
        return (int)gain | ((int)corr << 16);
    }

    static Result fit(CalibrationLink.Header h, List<Sample> samples, int hook) {
        if (samples.size() < 4 || samples.size() > 600)
            throw new IllegalArgumentException("本轮同臂节有效点 " + samples.size() + " 个，至少需要 4 个");
        HashSet<Integer> masses = new HashSet<>();
        HashSet<String> distinct = new HashSet<>();
        for (Sample p : samples) {
            if (!p.key.equals(h.key()) || p.hook != hook)
                throw new IllegalArgumentException("控制器、臂节、参数版本或钩重不一致");
            masses.add(p.payload);
            distinct.add(p.payload + "_" + p.length + "_" + p.angle);
        }
        if (masses.size() < 3 || !masses.contains(0) || distinct.size() < 4)
            throw new IllegalArgumentException("需要空钩和至少两档不同砝码，共 4 个不同工况点");
        int pair = regression(samples, -1);
        long before = 0, after = 0, validation = 0;
        int maxBefore = 0, maxAfter = 0, underBefore = 0, underAfter = 0;
        // Leave out every row of one mass together; no same-load leakage into its test set.
        for (int mass : masses) {
            int trial = regression(samples, mass);
            for (Sample p : samples) if (p.payload == mass) {
                int estimate = p.predict(pair);
                if (estimate < 0 || estimate >= p.rated || (h.arm == 6 && estimate > 520))
                    throw new IllegalArgumentException(decimal(p.length) + " m / " + decimal(p.angle) +
                            "° 拟合后 " + decimal(estimate) + " t，超出有效范围，保留原值");
                long a = p.adjusted - p.target(), b = estimate - p.target();
                long test = p.predict(trial) - p.target();
                before += a*a; after += b*b; validation += test*test;
                maxBefore = Math.max(maxBefore, Math.abs((int)a));
                maxAfter = Math.max(maxAfter, Math.abs((int)b));
                underBefore = Math.max(underBefore, -(int)a);
                underAfter = Math.max(underAfter, -(int)b);
            }
        }
        Result result = new Result(pair, samples.size(), before, after, validation, maxBefore, maxAfter);
        if (pair == h.active || after >= before || validation >= before ||
                maxAfter > maxBefore || underAfter > underBefore)
            throw new IllegalArgumentException("未通过留出、最大误差或低估检查，保留原值\n" + result.summary());
        return result;
    }
}
