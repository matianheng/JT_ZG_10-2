package com.hndl.ui.activity;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.hndl.ui.AppData;
import com.hndl.ui.base.BaseActivity;

import static com.hndl.ui.utils.MyUtils.constructSerialData;

/**
 * 传感器标定页（2026-12-29 新增）：拉线两点 + 角度两点。
 * 当前AD取自控制器PDO回显原始值：0x194 bytes0-1=拉线raw，0x1A4 bytes0-1=角度raw。
 * 保存时算斜率截距，SDO 0x20D7:01..04 下发，:05 提交（值=车型码），控制器存Flash。
 * 拉线: len_cm = len_k*raw/10000 + len_c；角度: ang_cdeg = ang_k*raw/1000 + ang_c。
 */
public class SensorCalActivity extends BaseActivity {
    private volatile int liveLenRaw = -1, liveAngRaw = -1;
    private volatile long lenAt, angAt;
    private TextView tvLenRaw, tvAngRaw, tvResult;
    private EditText etBasicAd, etFullAd, etBasicLen, etFullLen;
    private EditText etZeroAd, etHighAd, etHighDeg;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private int pendingSub = 0;
    private int[] pendingVals;
    private long pendingAt;
    private int readSub = 0;
    private int[] readVals = new int[5];
    private long readAt;
    private TextView tvEcho;

    @Override public void initView() {}
    @Override public void initData() {}

    private static int u16(byte[] d, int o) {
        return (d[o] & 255) | ((d[o + 1] & 255) << 8);
    }

    @Override public void getCanData_194(byte[] d) {
        if (d != null && d.length == 8) { liveLenRaw = u16(d, 0); lenAt = SystemClock.elapsedRealtime(); }
    }

    @Override public void getCanData_1A4(byte[] d) {
        if (d != null && d.length == 8) { liveAngRaw = u16(d, 0); angAt = SystemClock.elapsedRealtime(); }
    }

    @Override public void getCanData_584(byte[] d) {
        if (d == null || d.length != 8 || d[1] != (byte) 0xd7 || d[2] != 0x20) return;
        final int cmd = d[0] & 255, sub = d[3] & 255;
        final int val = (d[4] & 255) | ((d[5] & 255) << 8) | ((d[6] & 255) << 16) | (d[7] << 24);
        ui.post(new Runnable() {
            @Override public void run() {
                if (readSub != 0 && sub == readSub) {
                    if (cmd == 0x80) { readSub = 0; echo("控制器回读失败(固件需含20D7读)"); return; }
                    readVals[sub - 1] = val;
                    if (sub < 5) { sendRead(sub + 1); } else { readSub = 0; showEcho(); }
                    return;
                }
                if (sub != pendingSub) return;
                if (cmd == 0x80) {
                    pendingSub = 0;
                    long code = (d[4] & 255L) | ((d[5] & 255L) << 8) |
                            ((d[6] & 255L) << 16) | ((d[7] & 255L) << 24);
                    result(String.format("控制器拒绝保存 sub=%d abort=0x%08X", sub, code), true);
                    return;
                }
                if (sub < 5) { sendSub(sub + 1); }
                else { pendingSub = 0; result("已保存到控制器Flash，断电不丢", false); startRead(); }
            }
        });
    }

    private TextView label(String s) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(20);
        return t;
    }

    private EditText input(String hint, String def) {
        EditText e = new EditText(this);
        e.setHint(hint); e.setText(def); e.setTextSize(20);
        e.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        return e;
    }

    private Button button(String s, View.OnClickListener c) {
        Button b = new Button(this);
        b.setText(s); b.setTextSize(20); b.setOnClickListener(c);
        return b;
    }

    private LinearLayout row(View... vs) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        for (View v : vs) l.addView(v);
        return l;
    }

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(24, 24, 24, 24);

        root.addView(label("传感器标定（拉线两点 + 角度两点）"));
        tvLenRaw = label("当前拉线AD：--");
        tvAngRaw = label("当前角度AD：--");
        root.addView(row(tvLenRaw, tvAngRaw));

        root.addView(label("拉线标定：基本臂缩到位录AD，全伸录AD"));
        etBasicAd = input("基本臂AD", "");
        etBasicLen = input("基本臂长m", "8.8");
        root.addView(row(label("基本臂"), etBasicAd, etBasicLen,
                button("录当前AD", new View.OnClickListener() {
                    @Override public void onClick(View v) { fill(etBasicAd, liveLenRaw, lenAt); }
                })));
        etFullAd = input("全伸AD", "");
        etFullLen = input("全伸臂长m", "40.0");
        root.addView(row(label("全伸"), etFullAd, etFullLen,
                button("录当前AD", new View.OnClickListener() {
                    @Override public void onClick(View v) { fill(etFullAd, liveLenRaw, lenAt); }
                })));

        root.addView(label("角度标定：臂水平0°录AD，高角度录AD并填角度仪读数"));
        etZeroAd = input("水平0°AD", "");
        root.addView(row(label("水平0°"), etZeroAd,
                button("录当前AD", new View.OnClickListener() {
                    @Override public void onClick(View v) { fill(etZeroAd, liveAngRaw, angAt); }
                })));
        etHighAd = input("高角度AD", "");
        etHighDeg = input("实际角度°", "");
        root.addView(row(label("高角度"), etHighAd, etHighDeg,
                button("录当前AD", new View.OnClickListener() {
                    @Override public void onClick(View v) { fill(etHighAd, liveAngRaw, angAt); }
                })));

        root.addView(button("保存并下发控制器", new View.OnClickListener() {
            @Override public void onClick(View v) { save(); }
        }));
        tvResult = label("");
        root.addView(tvResult);
        tvEcho = label("控制器当前标定：读取中…");
        root.addView(tvEcho);
        root.addView(button("回读控制器标定", new View.OnClickListener() {
            @Override public void onClick(View v) { startRead(); }
        }));

        ScrollView sv = new ScrollView(this);
        sv.addView(root);
        setContentView(sv);
        startRead();

        ui.postDelayed(new Runnable() {
            @Override public void run() {
                long now = SystemClock.elapsedRealtime();
                tvLenRaw.setText("当前拉线AD：" + (liveLenRaw >= 0 && now - lenAt < 2000 ? liveLenRaw : "--"));
                tvAngRaw.setText("当前角度AD：" + (liveAngRaw >= 0 && now - angAt < 2000 ? liveAngRaw : "--"));
                if (readSub != 0 && now - readAt > 3000) {
                    readSub = 0;
                    echo("控制器回读无响应(固件需含20D7读)，请刷最新控制器");
                }
                if (pendingSub != 0 && now - pendingAt > 3000) {
                    pendingSub = 0;
                    result("控制器无响应，请检查连接和固件版本", true);
                }
                ui.postDelayed(this, 500);
            }
        }, 500);
    }

    private void echo(String s) { if (tvEcho != null) tvEcho.setText(s); }

    private void startRead() { if (pendingSub == 0) sendRead(1); }

    private void sendRead(int sub) {
        readSub = sub;
        readAt = SystemClock.elapsedRealtime();
        byte[] frame = {0x43, (byte) 0xd7, 0x20, (byte) sub, 0, 0, 0, 0};
        boolean ok = AppData.canSerialManager.sendBytes(
                constructSerialData((byte) 0x35, 0x600 + AppData.nodeID, frame));
        if (!ok) { readSub = 0; echo("回读发送失败，请检查串口和CAN"); }
    }

    private void showEcho() {
        int lenK = readVals[0], lenC = readVals[1], angK = readVals[2], angC = readVals[3], veh = readVals[4];
        if (lenK <= 0 || angK <= 0) { echo("控制器当前标定：系数异常 len_k=" + lenK + " ang_k=" + angK); return; }
        long basicAd = Math.round((880.0 - lenC) * 10000.0 / lenK);
        long fullAd = Math.round((4000.0 - lenC) * 10000.0 / lenK);
        long zeroAd = Math.round(-angC * 1000.0 / angK);
        etBasicAd.setText(Long.toString(basicAd));
        etFullAd.setText(Long.toString(fullAd));
        etZeroAd.setText(Long.toString(zeroAd));
        echo("控制器当前标定" + (veh == 0 ? "(未存Flash,车型表默认)" : "(已存Flash 车型" + veh + ")")
                + "：基本AD≈" + basicAd + " 全伸AD≈" + fullAd + " 水平AD≈" + zeroAd
                + " len_k=" + lenK + " len_c=" + lenC + " ang_k=" + angK + " ang_c=" + angC);
    }

    private void fill(EditText e, int raw, long at) {
        if (raw < 0 || SystemClock.elapsedRealtime() - at > 2000) {
            Toast.makeText(this, "无传感器数据", Toast.LENGTH_SHORT).show();
            return;
        }
        e.setText(Integer.toString(raw));
    }

    private void result(String s, boolean err) {
        tvResult.setText(s);
        tvResult.setTextColor(err ? 0xffa22b0e : 0xff16466e);
    }

    private static double num(EditText e) {
        return Double.parseDouble(e.getText().toString().trim());
    }

    private void save() {
        try {
            double basicAd = num(etBasicAd), fullAd = num(etFullAd);
            double basicCm = num(etBasicLen) * 100.0, fullCm = num(etFullLen) * 100.0;
            double zeroAd = num(etZeroAd), highAd = num(etHighAd), highCdeg = num(etHighDeg) * 100.0;
            if (fullAd - basicAd < 100 || highAd - zeroAd < 20 || fullCm <= basicCm || highCdeg <= 0) {
                result("两点距离太小或数值不对，请检查", true);
                return;
            }
            int lenK = (int) Math.round((fullCm - basicCm) * 10000.0 / (fullAd - basicAd));
            int lenC = (int) Math.round(basicCm - lenK * basicAd / 10000.0);
            int angK = (int) Math.round(highCdeg * 1000.0 / (highAd - zeroAd));
            int angC = (int) Math.round(-angK * zeroAd / 1000.0);
            if (lenK < 5000 || lenK > 30000 || angK < 500 || angK > 6000) {
                result("算出系数超出合理范围，未下发", true);
                return;
            }
            pendingVals = new int[]{lenK, lenC, angK, angC, 0 /*车型由控制器当前车型决定*/};
            result("下发中 len_k=" + lenK + " len_c=" + lenC + " ang_k=" + angK + " ang_c=" + angC, false);
            sendSub(1);
        } catch (Exception ex) {
            result("输入不完整，请填全再保存", true);
        }
    }

    private void sendSub(int sub) {
        pendingSub = sub;
        pendingAt = SystemClock.elapsedRealtime();
        int v = pendingVals[sub - 1];
        byte[] frame = {0x23, (byte) 0xd7, 0x20, (byte) sub,
                (byte) v, (byte) (v >> 8), (byte) (v >> 16), (byte) (v >> 24)};
        boolean ok = AppData.canSerialManager.sendBytes(
                constructSerialData((byte) 0x35, 0x600 + AppData.nodeID, frame));
        if (!ok) { pendingSub = 0; result("发送失败，请检查串口和CAN", true); }
    }
}
