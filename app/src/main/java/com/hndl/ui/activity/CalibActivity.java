package com.hndl.ui.activity;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.hndl.ui.AppData;
import com.hndl.ui.data.PersistentData;
import static com.hndl.ui.utils.MyUtils.constructSerialData;

/**
 * 每车自标定页 (muse_calib-page-20261218)
 * 架构: 物理模型打底 + 空钩残差面 + 带载增益 + 方向滞回, 分级校验。
 * 结构参数写死(车型参数包), 现场只标定本车个体差异。
 * 三级: 1空钩网格采集 2复核 3带载验收; 采集点即时存SharedPreferences, 断电续采。
 */
public class CalibActivity extends Activity {

    // ===== 结构参数(写死, JTC12) =====
    // 五节臂长 m / 六节臂长 m
    static final float[] BOOM_LEN_5 = {8.8f, 13.79f, 18.78f, 23.78f, 28.77f, 33.76f};
    static final float[] BOOM_LEN_6 = {8.8f, 15.04f, 21.28f, 27.52f, 33.76f, 40.0f};
    // 基本臂重 t, 各节重 t
    static final float BOOM_WEIGHT_T = 4.809f;
    static final float[] SECTION_WEIGHT_T = {1.009f, 0.755f, 0.706f, 0.562f, 0.464f, 0.446f};
    // 五节重心X cm (随臂长)
    static final int[] CG_X_5_CM = {447, 641, 832, 1020, 1206, 1390};
    // 变幅油缸: 缸径21cm 杆径16cm, 大腔/小腔面积 cm2
    static final float CYL_AREA_BIG_CM2 = 346.36f;
    static final float CYL_AREA_SMALL_CM2 = 145.30f;
    // 铰点: B=4.9 C=1.8 D=0.385 E=0.8 F=1.5 P=2.73 (m)
    static final float HINGE_B = 4.9f, HINGE_C = 1.8f, HINGE_D = 0.385f;
    static final float HINGE_E = 0.8f, HINGE_F = 1.5f, HINGE_P = 2.73f;
    static final float HOOK_T = 0.2f;
    // 性能表在控制器 rated_jtc12.h, 屏上只显示不修改

    // ===== 标定网格: 臂长档 x 角度档 =====
    static final float[] GRID_LEN_M = {9f, 15f, 21f, 28f, 34f};
    static final float[] GRID_ANG_DEG = {20f, 35f, 50f, 65f};

    private TextView tvInfo;
    private SharedPreferences sp;
    private int stage = 1; // 1空钩 2复核 3带载

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        sp = getSharedPreferences("calib", MODE_PRIVATE);
        stage = sp.getInt("stage", 1);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(32, 32, 32, 32);

        TextView title = new TextView(this);
        title.setText("每车自标定  阶段" + stage + "/3");
        title.setTextSize(28);
        root.addView(title);

        tvInfo = new TextView(this);
        tvInfo.setTextSize(20);
        root.addView(tvInfo);

        Button btnCollect = new Button(this);
        btnCollect.setText("采集当前点 (停稳后按)");
        btnCollect.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { collectPoint(); }
        });
        root.addView(btnCollect);

        Button btnNext = new Button(this);
        btnNext.setText("本阶段完成, 进入下一阶段");
        btnNext.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (stage < 3) { stage++; sp.edit().putInt("stage", stage).apply(); }
                refresh();
            }
        });
        root.addView(btnNext);

        Button btnReset = new Button(this);
        btnReset.setText("清空重采");
        btnReset.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                sp.edit().clear().apply(); stage = 1; refresh();
            }
        });
        root.addView(btnReset);

        ScrollView sv = new ScrollView(this);
        sv.addView(root);
        setContentView(sv);
        refresh();
    }

    private void collectPoint() {
        // 当前姿态取自实时报文解析结果(AppData), 幅度/高度为屏上真值
        String key = "s" + stage + "_" + System.currentTimeMillis();
        String val = "len=" + PersistentData.l1 + ",ang=" + PersistentData.a
                + ",amp=" + AppData.amplitudeValue + ",h=" + AppData.heightValue
                + ",aw=" + PersistentData.actual_weight + ",mw=" + PersistentData.frontal_weight
                + ",pct=" + PersistentData.moment_percentage
                + ",sec=" + AppData.sectionArm + ",model=" + AppData.modelType;
        sp.edit().putString(key, val).apply(); // 即时保存, 断电不丢
        // 下发控制器: SDO写0x2030, 子索引=阶段, 数据=幅度cm/高度cm
        int ampCm = (int) (AppData.amplitudeValue * 100);
        int hCm = (int) (AppData.heightValue * 100);
        byte[] data = new byte[]{(byte) 0x23, 0x30, 0x20, (byte) stage,
                (byte) ampCm, (byte) (ampCm >> 8), (byte) hCm, (byte) (hCm >> 8)};
        AppData.canSerialManager.sendBytes(constructSerialData((byte) 0x35, 0x600 + AppData.nodeID, data));
        refresh();
    }

    private void refresh() {
        int count = 0;
        for (String k : sp.getAll().keySet()) if (k.startsWith("s" + stage + "_")) count++;
        String guide;
        if (stage == 1) guide = "空钩: 臂长9/15/21/28/34m, 每档角度20/35/50/65度停稳5秒采集, 起幅落幅各一遍";
        else if (stage == 2) guide = "复核: 错开姿态再采一遍, 与一级对照, 偏差>0.1t的格重采";
        else guide = "带载验收: 1t/15m/50度等已知砝码姿态采集, 显示应为砝码+钩0.2t";
        tvInfo.setText(guide + "\n本阶段已采: " + count + " 点"
                + "\n结构参数(写死): 基本臂" + BOOM_WEIGHT_T + "t 钩" + HOOK_T
                + "t 油缸大腔" + CYL_AREA_BIG_CM2 + "cm2 小腔" + CYL_AREA_SMALL_CM2 + "cm2"
                + "\n当前幅度 " + AppData.amplitudeValue + "m 高度 " + AppData.heightValue + "m");
    }
}
