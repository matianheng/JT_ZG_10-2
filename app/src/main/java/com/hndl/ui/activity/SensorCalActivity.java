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

/** JTC12H6C-1 sensor diagnostics. Never send a coefficient write. */
public class SensorCalActivity extends BaseActivity {
    private volatile int liveLenRaw = -1, liveAngRaw = -1;
    private volatile long lenAt, angAt;
    private TextView tvLenRaw, tvAngRaw, tvResult;
    private EditText etBasicAd, etFullAd;
    private EditText etZeroAd, etHighAd, etHighDeg;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private volatile int generation;
    private volatile boolean active;
    private final SensorReadback reader = new SensorReadback(frame ->
            AppData.canSerialManager.sendBytes(
                    constructSerialData((byte)0x35, 0x600 + AppData.nodeID, frame)));
    private TextView tvEcho;

    @Override public void initView() {}
    @Override public void initData() {}

    private static int u16(byte[] d, int o) {
        return (d[o] & 255) | ((d[o + 1] & 255) << 8);
    }

    @Override protected boolean acceptsCanFrame(int id, int dlc, boolean extended) {
        int group = id - AppData.nodeID;
        if (group == 0x190 || group == 0x1a0 || group == 0x580)
            return !extended && dlc == 8;
        return super.acceptsCanFrame(id, dlc, extended);
    }

    @Override public void getCanData_194(byte[] d) { receive(d, 1); }
    @Override public void getCanData_1A4(byte[] d) { receive(d, 2); }
    @Override public void getCanData_584(byte[] d) { receive(d, 3); }

    private void receive(byte[] d, int type) {
        int session = generation;
        if (!active || d == null || d.length != 8) return;
        long at = SystemClock.elapsedRealtime();
        byte[] frame = d.clone();
        ui.post(() -> {
            if (!active || session != generation) return;
            if (type == 1) { liveLenRaw = u16(frame, 0); lenAt = at; }
            else if (type == 2) { liveAngRaw = u16(frame, 0); angAt = at; }
            else reader.receive(frame, at);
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

        root.addView(label("传感器标定 · 车型 32 · 只读诊断，不写入控制器"));
        tvLenRaw = label("当前拉线AD：--");
        tvAngRaw = label("当前角度AD：--");
        root.addView(row(tvLenRaw, tvAngRaw));

        root.addView(label("拉线两点（仅作试算）"));
        etBasicAd = input("基本臂AD", "");
        root.addView(row(label("基本臂"), etBasicAd, label("8.8 m"),
                button("录当前AD", new View.OnClickListener() {
                    @Override public void onClick(View v) { fill(etBasicAd, liveLenRaw, lenAt); }
                })));
        etFullAd = input("全伸AD", "");
        root.addView(row(label("全伸"), etFullAd, label("40.0 m"),
                button("录当前AD", new View.OnClickListener() {
                    @Override public void onClick(View v) { fill(etFullAd, liveLenRaw, lenAt); }
                })));

        root.addView(label("角度两点（输入独立角度仪读数）"));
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

        root.addView(button("本地试算（不下发）", new View.OnClickListener() {
            @Override public void onClick(View v) { preview(); }
        }));
        tvResult = label("");
        root.addView(tvResult);
        tvEcho = label("控制器当前标定：读取中…");
        root.addView(tvEcho);
        root.addView(button("回读控制器标定", new View.OnClickListener() {
            @Override public void onClick(View v) { reader.start(SystemClock.elapsedRealtime()); }
        }));

        ScrollView sv = new ScrollView(this);
        sv.addView(root);
        setContentView(sv);
    }

    private static boolean fresh(int raw, long at, long now) {
        return raw > 0 && raw <= 4095 && at > 0 && now >= at && now - at < 1000;
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!active) return;
            long now = SystemClock.elapsedRealtime();
            tvLenRaw.setText("当前拉线AD  " + (fresh(liveLenRaw, lenAt, now) ? liveLenRaw : "--") + "    ");
            tvAngRaw.setText("当前角度AD  " + (fresh(liveAngRaw, angAt, now) ? liveAngRaw : "--"));
            reader.tick(now);
            if (!reader.status().contentEquals(tvEcho.getText())) tvEcho.setText(reader.status());
            ui.postDelayed(this, 200);
        }
    };

    @Override protected void onResume() {
        super.onResume();
        active = true;
        reader.start(SystemClock.elapsedRealtime());
        ui.post(tick);
    }

    @Override protected void onPause() {
        active = false;
        generation++;
        ui.removeCallbacksAndMessages(null);
        reader.stop();
        lenAt = angAt = 0;
        super.onPause();
    }

    private void fill(EditText e, int raw, long at) {
        if (!fresh(raw, at, SystemClock.elapsedRealtime())) {
            Toast.makeText(this, "无新鲜有效的传感器数据", Toast.LENGTH_SHORT).show();
            return;
        }
        e.setText(Integer.toString(raw));
    }

    private static int ad(EditText field) {
        return Integer.parseInt(field.getText().toString().trim());
    }

    private void preview() {
        try {
            int[] values = SensorReadback.preview(ad(etBasicAd), ad(etFullAd),
                    ad(etZeroAd), ad(etHighAd), Double.parseDouble(etHighDeg.getText().toString().trim()));
            tvResult.setText("试算值（未保存）  " + SensorReadback.pair(values, 0));
        } catch (IllegalArgumentException invalid) {
            tvResult.setText("请检查 AD 范围、两点顺序、间距和实测角度");
        }
    }
}
