package com.hndl.ui.activity;
import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.view.View;
import android.widget.*;
import com.hndl.ui.AppData;
import com.hndl.ui.data.PersistentData;
import static com.hndl.ui.utils.MyUtils.constructSerialData;
/** 自标定采集表: 与JTC12吊载实验表同行序, 每行保存按钮, 存完自动下一行, 断电续采 */
public class CalibActivity extends Activity {
    // {臂节,臂长m,角度,砝码t} 五节100行+六节58行
    static final float[][] ROWS = {
{5,8.8f,40,0.5f},
{5,8.8f,50,0.5f},
{5,8.8f,60,0.5f},
{5,13.8f,40,0.5f},
{5,13.8f,50,0.5f},
{5,13.8f,60,0.5f},
{5,13.8f,70,0.5f},
{5,18.8f,40,0.5f},
{5,18.8f,50,0.5f},
{5,18.8f,60,0.5f},
{5,18.8f,70,0.5f},
{5,23.8f,45,0.5f},
{5,23.8f,55,0.5f},
{5,23.8f,65,0.5f},
{5,23.8f,75,0.5f},
{5,28.8f,45,0.5f},
{5,28.8f,55,0.5f},
{5,28.8f,65,0.5f},
{5,28.8f,75,0.5f},
{5,33.8f,45,0.5f},
{5,33.8f,55,0.5f},
{5,33.8f,65,0.5f},
{5,33.8f,75,0.5f},
{5,8.8f,40,1},
{5,8.8f,50,1},
{5,8.8f,60,1},
{5,13.8f,40,1},
{5,13.8f,50,1},
{5,13.8f,60,1},
{5,13.8f,70,1},
{5,18.8f,40,1},
{5,18.8f,50,1},
{5,18.8f,60,1},
{5,18.8f,70,1},
{5,23.8f,45,1},
{5,23.8f,55,1},
{5,23.8f,65,1},
{5,23.8f,75,1},
{5,28.8f,45,1},
{5,28.8f,55,1},
{5,28.8f,65,1},
{5,28.8f,75,1},
{5,33.8f,45,1},
{5,33.8f,55,1},
{5,33.8f,65,1},
{5,33.8f,75,1},
{5,8.8f,40,3},
{5,8.8f,50,3},
{5,8.8f,60,3},
{5,13.8f,40,3},
{5,13.8f,50,3},
{5,13.8f,60,3},
{5,13.8f,70,3},
{5,18.8f,40,3},
{5,18.8f,50,3},
{5,18.8f,60,3},
{5,18.8f,70,3},
{5,23.8f,55,3},
{5,23.8f,65,3},
{5,23.8f,75,3},
{5,28.8f,65,3},
{5,28.8f,75,3},
{5,33.8f,70,3},
{5,33.8f,75,3},
{5,8.8f,40,5},
{5,8.8f,50,5},
{5,8.8f,60,5},
{5,13.8f,40,5},
{5,13.8f,50,5},
{5,13.8f,60,5},
{5,13.8f,70,5},
{5,18.8f,55,5},
{5,18.8f,60,5},
{5,18.8f,70,5},
{5,23.8f,65,5},
{5,23.8f,75,5},
{5,28.8f,70,5},
{5,28.8f,75,5},
{5,33.8f,72,5},
{5,33.8f,75,5},
{5,8.8f,40,8},
{5,8.8f,50,8},
{5,8.8f,60,8},
{5,13.8f,55,8},
{5,13.8f,60,8},
{5,13.8f,70,8},
{5,18.8f,65,8},
{5,18.8f,70,8},
{5,23.8f,70,8},
{5,23.8f,75,8},
{5,28.8f,76,8},
{5,8.8f,40,10},
{5,8.8f,50,10},
{5,8.8f,60,10},
{5,13.8f,65,10},
{5,13.8f,70,10},
{5,18.8f,72,10},
{5,18.8f,74,10},
{5,8.8f,50,12},
{5,8.8f,55,12},
{6,15,40,0.5f},
{6,15,50,0.5f},
{6,15,60,0.5f},
{6,15,70,0.5f},
{6,21.3f,40,0.5f},
{6,21.3f,50,0.5f},
{6,21.3f,60,0.5f},
{6,21.3f,70,0.5f},
{6,27.5f,45,0.5f},
{6,27.5f,55,0.5f},
{6,27.5f,65,0.5f},
{6,27.5f,75,0.5f},
{6,33.8f,50,0.5f},
{6,33.8f,55,0.5f},
{6,33.8f,65,0.5f},
{6,33.8f,75,0.5f},
{6,40,50,0.5f},
{6,40,55,0.5f},
{6,40,65,0.5f},
{6,40,75,0.5f},
{6,15,40,1},
{6,15,50,1},
{6,15,60,1},
{6,15,70,1},
{6,21.3f,40,1},
{6,21.3f,50,1},
{6,21.3f,60,1},
{6,21.3f,70,1},
{6,27.5f,45,1},
{6,27.5f,55,1},
{6,27.5f,65,1},
{6,27.5f,75,1},
{6,33.8f,55,1},
{6,33.8f,65,1},
{6,33.8f,75,1},
{6,40,60,1},
{6,40,65,1},
{6,40,75,1},
{6,15,40,3},
{6,15,50,3},
{6,15,60,3},
{6,15,70,3},
{6,21.3f,55,3},
{6,21.3f,60,3},
{6,21.3f,70,3},
{6,27.5f,65,3},
{6,27.5f,75,3},
{6,33.8f,70,3},
{6,33.8f,75,3},
{6,40,75,3},
{6,15,50,5},
{6,15,60,5},
{6,15,70,5},
{6,21.3f,65,5},
{6,21.3f,70,5},
{6,27.5f,70,5},
{6,27.5f,75,5},
{6,33.8f,75,5}
    };
    private SharedPreferences sp;
    private ScrollView sv;
    private TextView tvHead;
    private final TextView[] rowTv = new TextView[ROWS.length];
    private final Button[] rowBtn = new Button[ROWS.length];
    private final LinearLayout[] rowLayout = new LinearLayout[ROWS.length];
    private int cur = 0;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        sp = getSharedPreferences("calib", MODE_PRIVATE);
        cur = sp.getInt("cur_row", 0);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL); root.setPadding(24,24,24,24);
        tvHead = new TextView(this); tvHead.setTextSize(24); root.addView(tvHead);
        TextView cols = new TextView(this); cols.setTextSize(18);
        cols.setText("序号  臂节  臂长  角度  砝码   实测(臂长/角度/实重/幅度)        操作");
        root.addView(cols);
        for (int i = 0; i < ROWS.length; i++) {
            final int idx = i;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL); row.setPadding(8,10,8,10);
            TextView tv = new TextView(this); tv.setTextSize(20);
            tv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            Button btn = new Button(this); btn.setText("保存");
            btn.setOnClickListener(v -> saveRow(idx));
            row.addView(tv); row.addView(btn);
            rowTv[i] = tv; rowBtn[i] = btn; rowLayout[i] = row;
            root.addView(row);
        }
        Button btnReset = new Button(this); btnReset.setText("清空重采");
        btnReset.setOnClickListener(v -> { sp.edit().clear().apply(); cur = 0; refresh(); });
        root.addView(btnReset);
        sv = new ScrollView(this); sv.addView(root); setContentView(sv);
        refresh();
        final Handler live = new Handler();
        live.post(new Runnable() { @Override public void run() {
            tvHead.setText("实时 臂长" + PersistentData.l1 + "m 角度" + PersistentData.a + "°"
                + " P1大腔" + PersistentData.p1 + " P2小腔" + PersistentData.p2
                + "\n实重" + PersistentData.actual_weight + "t 额定" + PersistentData.frontal_weight
                + "t 力矩" + PersistentData.moment_percentage + "% 幅度" + AppData.amplitudeValue
                + "m 高度" + AppData.heightValue + "m 臂节" + AppData.sectionArm);
            live.postDelayed(this, 500);
        }});
        sv.post(() -> scrollToCur());
    }
    private void saveRow(int idx) {
        String val = "len=" + PersistentData.l1 + ",ang=" + PersistentData.a
            + ",p1=" + PersistentData.p1 + ",p2=" + PersistentData.p2
            + ",amp=" + AppData.amplitudeValue + ",h=" + AppData.heightValue
            + ",aw=" + PersistentData.actual_weight + ",mw=" + PersistentData.frontal_weight
            + ",pct=" + PersistentData.moment_percentage
            + ",sec=" + AppData.sectionArm + ",model=" + AppData.modelType;
        sp.edit().putString("row_" + idx, val).putInt("cur_row", idx + 1).apply();
        int ampCm = (int)(AppData.amplitudeValue * 100);
        int hCm = (int)(AppData.heightValue * 100);
        byte[] data = new byte[]{(byte)0x23, 0x30, 0x20, (byte)(idx + 1),
            (byte)ampCm, (byte)(ampCm >> 8), (byte)hCm, (byte)(hCm >> 8)};
        AppData.canSerialManager.sendBytes(constructSerialData((byte)0x35, 0x600 + AppData.nodeID, data));
        cur = idx + 1;
        refresh(); scrollToCur();
    }
    private void scrollToCur() {
        if (cur < ROWS.length) sv.smoothScrollTo(0, rowLayout[cur].getTop() - 200);
    }
    private void refresh() {
        int done = 0;
        for (int i = 0; i < ROWS.length; i++) {
            String saved = sp.getString("row_" + i, null);
            if (saved != null) done++;
            float[] r = ROWS[i];
            rowTv[i].setText((i + 1) + "   " + (int)r[0] + "节  " + r[1] + "m  " + (int)r[2] + "°  " + r[3] + "t   "
                + (saved == null ? (i == cur ? "← 当前行, 摆到姿态停稳后点保存" : "") : "已存 " + saved));
            rowLayout[i].setBackgroundColor(i == cur ? Color.rgb(255, 243, 180) : Color.TRANSPARENT);
            rowBtn[i].setText(saved == null ? "保存" : "重存");
        }
        tvHead.setText("自标定采集表  已存 " + done + "/" + ROWS.length
            + (cur < ROWS.length ? "  当前第" + (cur + 1) + "行" : "  全部录完"));
    }
}
