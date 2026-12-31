package com.hndl.ui.widget;

import android.app.Activity;
import com.hndl.ui.server.CanRecorder;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.util.Base64;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.hndl.ui.AppData;
import com.hndl.ui.R;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Vue HMI 首页 1:1 复刻（feature/home-exact-vue）。
 * 单个自定义 View 按 1024x600 设计坐标 Canvas 绘制、等比缩放居中，
 * 布局/字号/圆角/颜色逐项照 crane-hmi-vue（feature/switchable-side-cards）源码数值。
 * 数据层一字不改：显示值只读旧首页控件文本（原 CAN 回调照常写入隐藏的旧 id 控件），
 * 底栏键点击转发旧控件 performClick，不复制业务逻辑。
 */
public class HomeExactView extends View {

    // ---------- 状态 ----------
    private boolean dark = true;
    private int topCard = 0;     // 0载荷信息 1监控显示 2警报状态
    private int bottomCard = 0;  // 0实时状态 1下车信息 2快捷按键
    private int camChannel = 0;
    private final boolean[] quickOn = {false, true, true, true, false, false, false, false, false, false, true, false};
    private int fanLevel = 4;
    private int pressedKey = -1;
    private long pressedAt = 0;
    private int dpadPressed = -1;

    private Activity activity;
    private FrameLayout camContainer;
    private float scale = 1f, scaleY = 1f, offX = 0f, offY = 0f;

    private Bitmap bmpLogo, bmpCrane, bmpVideo, bmpNavHome, bmpNavGongkuang;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rf = new RectF();
    private final Path path = new Path();

    private static class Hit {
        final RectF r; final int action; final int arg;
        Hit(float l, float t, float rr, float b, int a, int g) { r = new RectF(l, t, rr, b); action = a; arg = g; }
    }
    private final List<Hit> hits = new ArrayList<>();
    private static final int A_THEME = 1, A_TOP_PREV = 2, A_TOP_NEXT = 3, A_TOP_DOT = 4,
            A_BOT_PREV = 5, A_BOT_NEXT = 6, A_BOT_DOT = 7, A_CAM_TAB = 8, A_QUICK = 9,
            A_FAN = 10, A_KEY = 11, A_DPAD = 12, A_BANNER = 13;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            invalidate();
            handler.postDelayed(this, 150);
        }
    };

    public HomeExactView(Context c) { super(c); init(); }
    public HomeExactView(Context c, AttributeSet a) { super(c, a); init(); }
    public HomeExactView(Context c, AttributeSet a, int s) { super(c, a, s); init(); }

    private void init() {
        setFocusable(true);
        tp.setTypeface(Typeface.DEFAULT);
    }

    public static HomeExactView init(Activity act) {
        HomeExactView v = act.findViewById(R.id.home_exact_view);
        if (v != null) {
            v.activity = act;
            v.camContainer = act.findViewById(R.id.container1_0);
        }
        return v;
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        handler.removeCallbacks(ticker);
        handler.post(ticker);
    }

    @Override protected void onDetachedFromWindow() {
        handler.removeCallbacks(ticker);
        super.onDetachedFromWindow();
    }

    // ---------- 主题色（theme.css 原值） ----------
    private int bg() { return dark ? 0xFF020C1E : 0xFFEEF3F8; }
    private int bgGrad1() { return dark ? 0xFF06264F : 0xFFFFFFFF; }
    private int bgGrad2() { return dark ? 0xFF020A18 : 0xFFDDE7F1; }
    private int panelBg() { return dark ? 0xB8062042 : 0xEBFFFFFF; }
    private int panelBorder() { return dark ? 0x212684FF : 0x4796B4D7; }
    private int text() { return dark ? 0xFFEAF4FF : 0xFF1A2433; }
    private int textDim() { return dark ? 0xFF9DB9D9 : 0xFF5A6B80; }
    private int accent() { return dark ? 0xFF22B8FF : 0xFF1F6FEB; }
    private int accentStrong() { return dark ? 0xFF0F7DFF : 0xFF1F6FEB; }
    private int value() { return dark ? 0xFFFFFFFF : 0xFF12233A; }
    private int divider() { return dark ? 0x175AA0FF : 0x59BECDE1; }
    private int chipBg() { return dark ? 0xD9082852 : 0xFFE9F1FA; }
    private int btnText() { return dark ? 0xFFEAF4FF : 0xFF1A2C47; }
    private int btnBorder() { return dark ? 0x2E2684FF : 0x66A9C6E8; }
    private int track() { return dark ? 0xFF123A6B : 0xFFD5E2F0; }

    // ---------- 数据快照（只读旧控件文本，原回调照常写） ----------
    private static class Data {
        float loadPercent, weight, rated, radius, height, boomLength, angle;
        float engineRpm, oilPressure, coolantTemp, fuelLevel, counterweight;
        float reeving = 2;
        String legState = "", workArm = "", faultText = "";
        boolean faultVisible, danger, busFailure, muted, invalidLoad;
        int alarmCount;
        boolean hasCounterweight;
    }

    private String tvText(int id) {
        if (activity == null) return "";
        View v = activity.findViewById(id);
        if (v instanceof TextView) {
            CharSequence t = ((TextView) v).getText();
            return t == null ? "" : t.toString();
        }
        return "";
    }

    private static float parseNum(String s, float def) {
        if (s == null) return def;
        StringBuilder sb = new StringBuilder();
        boolean dot = false, digit = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '0' && c <= '9') { sb.append(c); digit = true; }
            else if (c == '.' && !dot && digit) { sb.append(c); dot = true; }
            else if (c == '-' && !digit && sb.length() == 0) { sb.append(c); }
            else if (digit) break;
        }
        if (!digit) return def;
        try { return Float.parseFloat(sb.toString()); } catch (Exception e) { return def; }
    }

    private Data readData() {
        Data d = new Data();
        d.loadPercent = parseNum(tvText(R.id.tv_moment_percentage), 0);
        d.weight = parseNum(tvText(R.id.tv_actual_weight), 0);
        d.rated = parseNum(tvText(R.id.tv_frontal_weight), 0);
        d.invalidLoad = d.rated <= 0;
        d.radius = parseNum(tvText(R.id.tv_amplitude), 0);
        d.height = parseNum(tvText(R.id.tv_height), 0);
        d.boomLength = parseNum(tvText(R.id.tv_length), 0);
        d.angle = parseNum(tvText(R.id.tv_angle), 0);
        ANGLE_MAX = AppData.sectionArm == 1 ? 80f : 75f;
        ANGLE_MIN = 0f;
        RADIUS_MAX = (float) (d.boomLength * Math.cos(Math.toRadians(ANGLE_MIN)));
        RADIUS_MIN = (float) (d.boomLength * Math.cos(Math.toRadians(ANGLE_MAX)));
        d.engineRpm = parseNum(tvText(R.id.tv_engine_speed), 0);
        d.oilPressure = parseNum(tvText(R.id.tv_oil_pressure), 0);
        d.coolantTemp = parseNum(tvText(R.id.tv_cooling_water_temperature), 0);
        d.fuelLevel = parseNum(tvText(R.id.tv_fuel_volume), 0);
        String cw = tvText(R.id.tv_counterweight);
        d.hasCounterweight = cw.trim().length() > 0;
        d.counterweight = parseNum(cw, 27.0f);
        d.reeving = parseNum(tvText(R.id.tv_magnification), 2);
        d.legState = tvText(R.id.tv_leg_state);
        d.workArm = tvText(R.id.tv_work_arm);
        d.faultText = tvText(R.id.tv_fault_alarm);
        if (activity != null) {
            View ll = activity.findViewById(R.id.ll_fault_alarm);
            d.faultVisible = ll != null && ll.getVisibility() == View.VISIBLE && d.faultText.trim().length() > 0;
        }
        try {
            d.danger = AppData.isOverload || AppData.isFaultAlarm || d.loadPercent >= 100;
            d.busFailure = AppData.isBusFailure;
            d.muted = AppData.getInstance().voiceState != 0;
            d.alarmCount = AppData.mAlarmingList == null ? 0 : AppData.mAlarmingList.size();
        } catch (Exception ignored) { }
        if (d.invalidLoad) {
            d.danger = true;
            if (!d.faultVisible) {
                d.faultText = "额定或力矩数据无效，请停止作业";
                d.faultVisible = true;
            }
        }
        return d;
    }

    // Vue store 限值默认值（安卓数据层无对应变量，占位）
    // 限值按实际臂长计算: 最大幅度=臂长cos(最小角), 最小幅度=臂长cos(最大角)
    private float RADIUS_MAX = 18f, RADIUS_MIN = 3.5f, ANGLE_MAX = 75f, ANGLE_MIN = 20f;
    // Vue 演示值占位（安卓无数据源）
    private static final float WIND_SPEED = 2.6f, TEMPERATURE = 28.6f, WIND_LEVEL = 0.5f;
    private static final float SECTION2 = 6.24f, CW_SHIFT = 800f;

    private Bitmap decode(String b64) {
        try {
            byte[] bytes = Base64.decode(b64, Base64.DEFAULT);
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
        } catch (Exception e) { return null; }
    }

    private void ensureBitmaps() {
        if (bmpLogo == null) bmpLogo = decode(HomeExactAssets.LOGO);
        if (bmpCrane == null) bmpCrane = decode(HomeExactAssets.CRANE_PHOTO);
        if (bmpVideo == null) bmpVideo = decode(HomeExactAssets.VIDEO_THUMB);
        if (bmpNavHome == null) bmpNavHome = decode(HomeExactAssets.NAV_HOME);
        if (bmpNavGongkuang == null) bmpNavGongkuang = decode(HomeExactAssets.NAV_GONGKUANG);
    }

    // ---------- 绘制基础 ----------
    private void fillRect(Canvas c, float l, float t, float r, float b, int color) {
        p.setStyle(Paint.Style.FILL); p.setShader(null); p.setColor(color);
        c.drawRect(l, t, r, b, p);
    }

    private void roundRect(Canvas c, float l, float t, float r, float b, float rad, int color) {
        p.setStyle(Paint.Style.FILL); p.setShader(null); p.setColor(color);
        rf.set(l, t, r, b);
        c.drawRoundRect(rf, rad, rad, p);
    }

    private void strokeRoundRect(Canvas c, float l, float t, float r, float b, float rad, int color, float w) {
        p.setStyle(Paint.Style.STROKE); p.setShader(null); p.setColor(color); p.setStrokeWidth(w);
        rf.set(l, t, r, b);
        c.drawRoundRect(rf, rad, rad, p);
    }

    private void panel(Canvas c, float l, float t, float r, float b) {
        roundRect(c, l, t, r, b, 10, panelBg());
        // 上缘极淡高光
        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(0, t, 0, t + (b - t) * 0.42f,
                dark ? 0x0BFFFFFF : 0x0BFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        rf.set(l, t, r, b);
        c.drawRoundRect(rf, 10, 10, p);
        p.setShader(null);
        strokeRoundRect(c, l + 0.5f, t + 0.5f, r - 0.5f, b - 0.5f, 10, panelBorder(), 1);
    }

    private float textW(String s, float size, boolean bold) {
        tp.setTextSize(size);
        tp.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        return tp.measureText(s);
    }

    private void text(Canvas c, String s, float x, float y, float size, int color, boolean bold, Paint.Align align) {
        tp.setTextSize(size);
        tp.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        tp.setColor(color);
        tp.setTextAlign(align);
        tp.setStyle(Paint.Style.FILL);
        c.drawText(s, x, y, tp);
    }

    private void textHalo(Canvas c, String s, float x, float y, float size, int color, boolean bold,
                          Paint.Align align, int halo, float haloW) {
        tp.setTextSize(size);
        tp.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        tp.setTextAlign(align);
        tp.setStyle(Paint.Style.STROKE);
        tp.setStrokeWidth(haloW);
        tp.setStrokeJoin(Paint.Join.ROUND);
        tp.setColor(halo);
        c.drawText(s, x, y, tp);
        tp.setStyle(Paint.Style.FILL);
        tp.setColor(color);
        c.drawText(s, x, y, tp);
    }

    private static String f1(float v) { return String.format(Locale.US, "%.1f", v); }
    private static String f2(float v) { return String.format(Locale.US, "%.2f", v); }

    // ---------- 图标（Canvas 线条贴近 lucide 形态，24 网格） ----------
    private void icon(Canvas c, String name, float cx, float cy, float size, int color) {
        float u = size / 24f;
        p.setStyle(Paint.Style.STROKE);
        p.setShader(null);
        p.setColor(color);
        p.setStrokeWidth(2f * u);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        c.save();
        c.translate(cx - size / 2f, cy - size / 2f);
        c.scale(u, u);
        path.reset();
        if (name.equals("chevUp")) { path.moveTo(6, 15); path.lineTo(12, 9); path.lineTo(18, 15); }
        else if (name.equals("chevDown")) { path.moveTo(6, 9); path.lineTo(12, 15); path.lineTo(18, 9); }
        else if (name.equals("chevLeft")) { path.moveTo(15, 6); path.lineTo(9, 12); path.lineTo(15, 18); }
        else if (name.equals("chevRight")) { path.moveTo(9, 6); path.lineTo(15, 12); path.lineTo(9, 18); }
        else if (name.equals("arrowLR")) {
            path.moveTo(4, 12); path.lineTo(20, 12);
            path.moveTo(8, 7); path.lineTo(4, 12); path.lineTo(8, 17);
            path.moveTo(16, 7); path.lineTo(20, 12); path.lineTo(16, 17);
        } else if (name.equals("arrowUpLine")) {
            path.moveTo(5, 4); path.lineTo(19, 4);
            path.moveTo(12, 20); path.lineTo(12, 8);
            path.moveTo(7, 13); path.lineTo(12, 8); path.lineTo(17, 13);
        } else if (name.equals("arrowDownLine")) {
            path.moveTo(5, 20); path.lineTo(19, 20);
            path.moveTo(12, 4); path.lineTo(12, 16);
            path.moveTo(7, 11); path.lineTo(12, 16); path.lineTo(17, 11);
        } else if (name.equals("sun")) {
            c.drawCircle(12, 12, 4, p);
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI / 4;
                c.drawLine(12 + (float) Math.cos(a) * 7, 12 + (float) Math.sin(a) * 7,
                        12 + (float) Math.cos(a) * 9.5f, 12 + (float) Math.sin(a) * 9.5f, p);
            }
        } else if (name.equals("moon")) {
            path.moveTo(20, 14); path.cubicTo(16, 19, 8, 19, 5.5f, 14);
            path.cubicTo(3.5f, 9.5f, 6, 4.5f, 11, 3.5f);
            path.cubicTo(9.5f, 8, 13, 12.5f, 20, 14);
        } else if (name.equals("warn")) {
            path.moveTo(12, 4); path.lineTo(21.5f, 19.5f); path.lineTo(2.5f, 19.5f); path.close();
            c.drawPath(path, p);
            path.reset(); path.moveTo(12, 10); path.lineTo(12, 14.5f);
            c.drawPath(path, p);
            p.setStyle(Paint.Style.FILL); c.drawCircle(12, 17, 1.1f, p);
            c.restore(); return;
        } else if (name.equals("octagon")) {
            for (int i = 0; i < 8; i++) {
                double a = Math.PI / 8 + i * Math.PI / 4;
                float x = 12 + (float) Math.cos(a) * 9, y = 12 + (float) Math.sin(a) * 9;
                if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
            }
            path.close();
            c.drawPath(path, p);
            path.reset();
            path.moveTo(9, 9); path.lineTo(15, 15);
            path.moveTo(15, 9); path.lineTo(9, 15);
        } else if (name.equals("wifi")) {
            rf.set(3, 3, 21, 21); c.drawArc(rf, 225, 90, false, p);
            rf.set(6.5f, 6.5f, 17.5f, 17.5f); c.drawArc(rf, 225, 90, false, p);
            p.setStyle(Paint.Style.FILL); c.drawCircle(12, 18, 1.4f, p);
            c.restore(); return;
        } else if (name.equals("weight")) {
            c.drawCircle(12, 6, 2.6f, p);
            path.moveTo(12, 8.6f); path.lineTo(12, 11);
            path.moveTo(7.5f, 11); path.lineTo(16.5f, 11); path.lineTo(18.5f, 19);
            path.quadTo(18.8f, 21, 16.8f, 21); path.lineTo(7.2f, 21);
            path.quadTo(5.2f, 21, 5.5f, 19); path.close();
            path.moveTo(9, 16); path.lineTo(15, 16);
        } else if (name.equals("moveV")) {
            path.moveTo(12, 4); path.lineTo(12, 20);
            path.moveTo(7, 8); path.lineTo(12, 4); path.lineTo(17, 8);
            path.moveTo(7, 16); path.lineTo(12, 20); path.lineTo(17, 16);
        } else if (name.equals("moveH")) {
            path.moveTo(4, 12); path.lineTo(20, 12);
            path.moveTo(8, 7); path.lineTo(4, 12); path.lineTo(8, 17);
            path.moveTo(16, 7); path.lineTo(20, 12); path.lineTo(16, 17);
        } else if (name.equals("triangle")) {
            path.moveTo(12, 5); path.lineTo(20, 19); path.lineTo(4, 19); path.close();
        } else if (name.equals("rotate")) {
            rf.set(5, 5, 19, 19); c.drawArc(rf, -60, 300, false, p);
            path.moveTo(19, 4); path.lineTo(19.5f, 9); path.lineTo(14.5f, 8);
        } else if (name.equals("anchor")) {
            c.drawCircle(12, 5.5f, 2.5f, p);
            path.moveTo(12, 8); path.lineTo(12, 20);
            path.moveTo(6, 12); path.lineTo(18, 12);
            path.moveTo(4.5f, 15); path.cubicTo(5, 19.5f, 8.5f, 21, 12, 21);
            path.cubicTo(15.5f, 21, 19, 19.5f, 19.5f, 15);
            path.moveTo(4.5f, 15); path.lineTo(3, 12.5f);
            path.moveTo(19.5f, 15); path.lineTo(21, 12.5f);
        } else if (name.equals("layers")) {
            path.moveTo(12, 4); path.lineTo(21, 9); path.lineTo(12, 14); path.lineTo(3, 9); path.close();
            path.moveTo(3.5f, 13.5f); path.lineTo(12, 18); path.lineTo(20.5f, 13.5f);
        } else if (name.equals("construction")) {
            path.moveTo(4, 20); path.lineTo(20, 20);
            path.moveTo(7, 20); path.lineTo(10, 9); path.lineTo(13, 20);
            path.moveTo(10, 9); path.lineTo(19, 12); path.lineTo(19, 16);
            path.moveTo(8.4f, 14.5f); path.lineTo(11.6f, 14.5f);
        } else if (name.equals("radio")) {
            c.drawCircle(12, 12, 1.6f, p);
            rf.set(6, 6, 18, 18); c.drawArc(rf, 135, 90, false, p); c.drawArc(rf, -45, 90, false, p);
            rf.set(3, 3, 21, 21); c.drawArc(rf, 135, 90, false, p); c.drawArc(rf, -45, 90, false, p);
            c.restore(); return;
        } else if (name.equals("cog")) {
            c.drawCircle(12, 12, 3.2f, p);
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI / 4;
                c.drawLine(12 + (float) Math.cos(a) * 6, 12 + (float) Math.sin(a) * 6,
                        12 + (float) Math.cos(a) * 9, 12 + (float) Math.sin(a) * 9, p);
            }
            c.restore(); return;
        } else if (name.equals("shield")) {
            path.moveTo(12, 3); path.lineTo(19, 5.5f); path.lineTo(19, 12);
            path.cubicTo(19, 17, 15.5f, 19.8f, 12, 21);
            path.cubicTo(8.5f, 19.8f, 5, 17, 5, 12);
            path.lineTo(5, 5.5f); path.close();
            path.moveTo(12, 8); path.lineTo(12, 13);
            c.drawPath(path, p);
            p.setStyle(Paint.Style.FILL); c.drawCircle(12, 16, 1.1f, p);
            c.restore(); return;
        } else if (name.equals("bot")) {
            rf.set(5, 9, 19, 20); c.drawRoundRect(rf, 2, 2, p);
            path.moveTo(12, 9); path.lineTo(12, 5);
            c.drawPath(path, p);
            p.setStyle(Paint.Style.FILL);
            c.drawCircle(12, 4, 1.3f, p); c.drawCircle(9.5f, 14, 1.2f, p); c.drawCircle(14.5f, 14, 1.2f, p);
            c.restore(); return;
        } else if (name.equals("droplet")) {
            path.moveTo(12, 3.5f);
            path.cubicTo(12, 3.5f, 6, 10.5f, 6, 14.5f);
            path.cubicTo(6, 18, 8.7f, 20.5f, 12, 20.5f);
            path.cubicTo(15.3f, 20.5f, 18, 18, 18, 14.5f);
            path.cubicTo(18, 10.5f, 12, 3.5f, 12, 3.5f);
        } else if (name.equals("thermo")) {
            path.moveTo(10, 4); path.quadTo(10, 2.5f, 12, 2.5f); path.quadTo(14, 2.5f, 14, 4);
            path.lineTo(14, 14.5f);
            path.cubicTo(16, 16, 17, 17.8f, 17, 19);
            path.cubicTo(17, 21.5f, 14.8f, 23, 12, 23);
            path.cubicTo(9.2f, 23, 7, 21.5f, 7, 19);
            path.cubicTo(7, 17.8f, 8, 16, 10, 14.5f);
            path.close();
        } else if (name.equals("fuel")) {
            rf.set(5, 4, 15, 20); c.drawRoundRect(rf, 1.5f, 1.5f, p);
            rf.set(7.5f, 6.5f, 12.5f, 11); c.drawRect(rf, p);
            path.moveTo(15, 9); path.lineTo(18, 11); path.lineTo(18, 17);
            path.quadTo(18, 19, 20, 19);
        } else if (name.equals("battery")) {
            rf.set(3, 8, 19, 16); c.drawRoundRect(rf, 2, 2, p);
            path.moveTo(21.5f, 11); path.lineTo(21.5f, 13);
            c.drawPath(path, p);
            p.setStyle(Paint.Style.FILL);
            rf.set(5, 10, 12, 14); c.drawRect(rf, p);
            c.restore(); return;
        } else if (name.equals("compass")) {
            c.drawCircle(12, 12, 9, p);
            path.moveTo(15.5f, 8.5f); path.lineTo(13.5f, 13.5f); path.lineTo(8.5f, 15.5f); path.lineTo(10.5f, 10.5f); path.close();
        } else if (name.equals("gauge")) {
            rf.set(4, 5, 20, 21); c.drawArc(rf, 180, 180, false, p);
            path.moveTo(12, 17); path.lineTo(16, 10);
            c.drawPath(path, p);
            p.setStyle(Paint.Style.FILL); c.drawCircle(12, 17, 1.4f, p);
            c.restore(); return;
        } else if (name.equals("wind")) {
            path.moveTo(3, 8); path.lineTo(14, 8); path.cubicTo(17, 8, 17, 4.5f, 14.5f, 4.5f);
            path.moveTo(3, 12.5f); path.lineTo(18, 12.5f); path.cubicTo(21, 12.5f, 21, 16.5f, 18.5f, 16.5f);
            path.moveTo(3, 17); path.lineTo(11, 17);
        } else if (name.equals("video")) {
            rf.set(3, 7, 15, 17); c.drawRoundRect(rf, 2, 2, p);
            path.moveTo(15, 10.5f); path.lineTo(21, 7.5f); path.lineTo(21, 16.5f); path.lineTo(15, 13.5f);
        } else if (name.equals("videoOff")) {
            rf.set(3, 7, 15, 17); c.drawRoundRect(rf, 2, 2, p);
            path.moveTo(15, 10.5f); path.lineTo(21, 7.5f); path.lineTo(21, 16.5f); path.lineTo(15, 13.5f);
            path.moveTo(4, 4); path.lineTo(20, 20);
        } else if (name.equals("bulb")) {
            path.moveTo(9.5f, 18); path.lineTo(14.5f, 18);
            path.moveTo(10.5f, 21); path.lineTo(13.5f, 21);
            rf.set(6, 3, 18, 15); c.drawArc(rf, 40, 280, false, p);
            path.moveTo(9.8f, 13.5f); path.lineTo(9.8f, 18);
            path.moveTo(14.2f, 13.5f); path.lineTo(14.2f, 18);
        } else if (name.equals("leaf")) {
            path.moveTo(5, 19); path.cubicTo(5, 10, 10, 5, 20, 4);
            path.cubicTo(20, 14, 15, 19, 6, 19);
            path.moveTo(5, 19); path.cubicTo(8, 14, 12, 10, 17, 7);
        } else if (name.equals("snow")) {
            for (int i = 0; i < 3; i++) {
                double a = i * Math.PI / 3;
                c.drawLine(12 - (float) Math.cos(a) * 8, 12 - (float) Math.sin(a) * 8,
                        12 + (float) Math.cos(a) * 8, 12 + (float) Math.sin(a) * 8, p);
            }
            c.restore(); return;
        } else if (name.equals("fan")) {
            c.drawCircle(12, 12, 1.8f, p);
            for (int i = 0; i < 3; i++) {
                double a = i * 2 * Math.PI / 3 - Math.PI / 2;
                float x = 12 + (float) Math.cos(a) * 6.5f, y = 12 + (float) Math.sin(a) * 6.5f;
                c.drawCircle(x, y, 3.4f, p);
            }
            c.restore(); return;
        } else if (name.equals("info")) {
            c.drawCircle(12, 12, 9, p);
            path.moveTo(12, 11); path.lineTo(12, 16.5f);
            c.drawPath(path, p);
            p.setStyle(Paint.Style.FILL); c.drawCircle(12, 7.8f, 1.2f, p);
            c.restore(); return;
        } else if (name.equals("brickwall")) {
            rf.set(3, 5, 21, 19); c.drawRect(rf, p);
            path.moveTo(3, 9.7f); path.lineTo(21, 9.7f);
            path.moveTo(3, 14.3f); path.lineTo(21, 14.3f);
            path.moveTo(9, 5); path.lineTo(9, 9.7f);
            path.moveTo(15, 9.7f); path.lineTo(15, 14.3f);
            path.moveTo(9, 14.3f); path.lineTo(9, 19);
            path.moveTo(15, 14.3f); path.lineTo(15, 19);
        } else if (name.equals("settings")) {
            c.drawCircle(12, 12, 3.2f, p);
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI / 4;
                c.drawLine(12 + (float) Math.cos(a) * 6.5f, 12 + (float) Math.sin(a) * 6.5f,
                        12 + (float) Math.cos(a) * 9.5f, 12 + (float) Math.sin(a) * 9.5f, p);
            }
            c.restore(); return;
        } else if (name.equals("volume")) {
            path.moveTo(4, 10); path.lineTo(8, 10); path.lineTo(14, 5); path.lineTo(14, 19);
            path.lineTo(8, 14); path.lineTo(4, 14); path.close();
            rf.set(14, 8, 21, 16); c.drawArc(rf, -55, 110, false, p);
        } else if (name.equals("volumeX")) {
            path.moveTo(4, 10); path.lineTo(8, 10); path.lineTo(14, 5); path.lineTo(14, 19);
            path.lineTo(8, 14); path.lineTo(4, 14); path.close();
            path.moveTo(16.5f, 9.5f); path.lineTo(21, 14.5f);
            path.moveTo(21, 9.5f); path.lineTo(16.5f, 14.5f);
        } else if (name.equals("power")) {
            rf.set(6, 6, 18, 19); c.drawArc(rf, -50, 260, false, p);
            path.moveTo(12, 3.5f); path.lineTo(12, 11);
        } else if (name.equals("milestone")) {
            path.moveTo(6, 21); path.lineTo(6, 4);
            path.moveTo(6, 5); path.lineTo(17, 5); path.lineTo(14.5f, 8.5f); path.lineTo(17, 12); path.lineTo(6, 12);
        } else if (name.equals("batteryCharge")) {
            rf.set(3, 8, 19, 16); c.drawRoundRect(rf, 2, 2, p);
            path.moveTo(21.5f, 11); path.lineTo(21.5f, 13);
            path.moveTo(11.5f, 9.5f); path.lineTo(9.5f, 12.5f); path.lineTo(12, 12.5f); path.lineTo(10.5f, 15);
        } else {
            c.drawCircle(12, 12, 8, p);
        }
        c.drawPath(path, p);
        c.restore();
    }

    // ---------- 主绘制 ----------
    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        ensureBitmaps();
        float w = getWidth(), h = getHeight();
        scale = w / 1024f; scaleY = h / 600f;
        offX = 0f; offY = 0f;
        fillRect(canvas, 0, 0, w, h, 0xFF010409);
        canvas.save();
        canvas.scale(w / 1024f, h / 600f);
        canvas.clipRect(0, 0, 1024, 600);
        hits.clear();
        Data d = readData();
        drawBackground(canvas);
        drawTopBar(canvas, d);
        // 主区：layout padding 9/10/8，grid 4fr/2fr gap10
        float mainY = 59, mainH = 465;
        float craneX = 10, craneW = 662.7f;
        float sideX = 682.7f, sideW = 331.3f;
        float topH = 211.6f, botY = mainY + topH + 10, botH = 243.4f;
        drawCraneArea(canvas, d, craneX, mainY, craneW, mainH);
        if (topCard != 0) drawLoadBarsOverlay(canvas, d, craneX, mainY);
        drawTopCard(canvas, d, sideX, mainY, sideW, topH);
        drawBottomCard(canvas, d, sideX, botY, sideW, botH);
        drawKeyBar(canvas, d);
        drawAlarmBanner(canvas, d, mainY);
        if (d.danger) drawAlarmFrame(canvas);
        canvas.restore();
        updateCamContainer(sideX, mainY, sideW, topH);
    }

    private void drawBackground(Canvas c) {
        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(0, 0, 0, 600,
                new int[]{bgGrad1(), bg(), bgGrad2()},
                new float[]{0f, 0.34f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, 1024, 600, p);
        p.setShader(new RadialGradient(1024 * 0.55f, 600 * 0.30f, 720,
                dark ? 0xFF06264F : 0xFFFFFFFF, 0x00000000, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, 1024, 600, p);
        p.setShader(null);
    }

    private int limitStateColor(int state) {
        return state == 2 ? 0xFFEF4444 : state == 1 ? 0xFFF59E0B : text();
    }

    private void drawTopBar(Canvas c, Data d) {
        // logo 原车标 h36
        CanRecorder recorder = AppData.canSerialManager.recorder;
        CanRecorder.Phase phase = recorder.phase();
        if (phase != CanRecorder.Phase.IDLE) {
            long rx = recorder.received();
            String label = phase == CanRecorder.Phase.SAVING ? "保存中" :
                    phase == CanRecorder.Phase.STARTING ? "准备中" : "采集中";
            roundRect(c, 11, 6, 140, 44, 7, rx == 0 ? 0xFF8B4406 : 0xFF075C75);
            text(c, "CAN  " + label, 75, 23, 15, 0xFFFFFFFF, true, Paint.Align.CENTER);
            text(c, "接收 " + rx + " 帧", 75, 38, 11, 0xFFFFFFFF, false, Paint.Align.CENTER);
        } else if (bmpLogo != null) {
            float lw = 36f * bmpLogo.getWidth() / bmpLogo.getHeight();
            rf.set(11, 7, 11 + lw, 43);
            p.setStyle(Paint.Style.FILL); p.setShader(null);
            if (dark) p.setAlpha(255);
            c.drawBitmap(bmpLogo, null, rf, p);
        }
        float remaining = RADIUS_MAX - d.radius;
        int stRemaining = remaining <= 0 ? 2 : remaining <= 2 ? 1 : 0;
        int stWallMax = 0; // 虚拟墙未开启不报警
        int stWallMin = 0;
        int stAngMax = d.angle > ANGLE_MAX ? 2 : d.angle >= ANGLE_MAX - 3 ? 1 : 0;
        int stAngMin = d.angle < ANGLE_MIN ? 2 : d.angle <= ANGLE_MIN + 3 ? 1 : 0;
        String[][] lims = {
                {"arrowLR", f1(remaining) + "m", "剩余幅度"},
                {"arrowUpLine", f1(RADIUS_MAX) + "m", "虚拟墙上限"},
                {"arrowDownLine", f1(RADIUS_MIN) + "m", "虚拟墙下限"},
                {"angleMax", "75°", "最大角度"},
                {"angleMin", "20°", "最小角度"},
        };
        int[] states = {stRemaining, stWallMax, stWallMin, stAngMax, stAngMin};
        // 先测总宽再居中（flex space-between 近似居中组）
        float[] widths = new float[5];
        float total = 0;
        for (int i = 0; i < 5; i++) {
            float iconW = i < 3 ? 23 : 35;
            float tw = Math.max(textW(lims[i][1], 19, true), textW(lims[i][2], 9, false));
            widths[i] = 10 + iconW + 6 + tw;
            total += widths[i] + (i < 4 ? 7 : 0);
        }
        float x = Math.max(150, (1024 - total) / 2f - 20);
        long now = System.currentTimeMillis();
        for (int i = 0; i < 5; i++) {
            int st = states[i];
            if (st == 1) roundRect(c, x, 6, x + widths[i], 44, 7, 0x21F59E0B);
            if (st == 2) roundRect(c, x, 6, x + widths[i], 44, 7, (now / 350) % 2 == 0 ? 0x61EF4444 : 0x2EEF4444);
            int col = limitStateColor(st);
            float iconCx = x + 5 + (i < 3 ? 11.5f : 17.5f);
            if (i < 3) {
                icon(c, lims[i][0], iconCx, 25, 23, col);
            } else {
                // 角度限值小图：基线+斜线+MAX/MIN
                p.setStyle(Paint.Style.STROKE); p.setShader(null); p.setColor(col);
                p.setStrokeWidth(1.7f); p.setStrokeCap(Paint.Cap.ROUND);
                float bx = x + 5, by = 25 - 11;
                c.drawLine(bx + 2, by + 19, bx + 33, by + 19, p);
                c.drawLine(bx + 2, by + 19, bx + 24, by + 4.5f, p);
                text(c, i == 3 ? "MAX" : "MIN", bx + 18, by + 16.5f, 7, col, true, Paint.Align.LEFT);
            }
            float tx = x + 5 + (i < 3 ? 23 : 35) + 6;
            int valCol = st == 0 ? value() : col;
            int labCol = st == 0 ? textDim() : col;
            text(c, lims[i][1], tx, 27, 19, valCol, true, Paint.Align.LEFT);
            text(c, lims[i][2], tx, 39, 9, labCol, false, Paint.Align.LEFT);
            x += widths[i];
            if (i < 4) {
                fillRect(c, x + 3, 11.5f, x + 4, 38.5f, divider());
                x += 7;
            }
        }
        // 时钟 + 主题按钮
        String clock = new SimpleDateFormat("yyyy-MM-dd  HH:mm", Locale.US).format(new Date());
        float clockW = textW(clock, 18, true);
        float btnW = 62;
        float btnX = 1024 - 11 - btnW;
        text(c, clock, btnX - 10 - clockW, 31, 18, accent(), true, Paint.Align.LEFT);
        roundRect(c, btnX, 11, btnX + btnW, 39, 14, chipBg());
        strokeRoundRect(c, btnX + 0.5f, 11.5f, btnX + btnW - 0.5f, 38.5f, 14, panelBorder(), 1);
        icon(c, dark ? "sun" : "moon", btnX + 16, 25, 14, text());
        text(c, dark ? "白天" : "夜间", btnX + 27, 29.5f, 11, text(), true, Paint.Align.LEFT);
        hits.add(new Hit(btnX, 8, btnX + btnW, 42, A_THEME, 0));
        fillRect(c, 0, 49.5f, 1024, 50.5f, dark ? 0x1F2684FF : 0x66C3D4E8);
    }

    // 车辆区：2D1 SVG viewBox 0 -150 2060 1720 meet 映射
    private float svgScale, svgOffX, svgOffY;
    private float sx(float v) { return svgOffX + (v + 170) * svgScale; }
    private float sy(float v) { return svgOffY + (v + 150) * svgScale; }

    private void drawCraneArea(Canvas c, Data d, float x, float y, float w, float h) {
        c.save();
        path.reset();
        rf.set(x, y, x + w, y + h);
        path.addRoundRect(rf, 10, 10, Path.Direction.CW);
        c.clipPath(path);
        p.setStyle(Paint.Style.FILL);
        p.setShader(new RadialGradient(x + w * 0.5f, y + h * 1.18f, w * 1.1f,
                dark ? 0x1C176EE6 : 0x121F6FEB, 0x00000000, Shader.TileMode.CLAMP));
        c.drawRect(x, y, x + w, y + h, p);
        p.setShader(new RadialGradient(x + w * 0.5f, y, w * 0.9f,
                dark ? 0x291E64C8 : 0x141F6FEB, 0x00000000, Shader.TileMode.CLAMP));
        c.drawRect(x, y, x + w, y + h, p);
        p.setShader(null);

        svgScale = Math.min(w / 2060f, h / 1720f);
        svgOffX = x + (w - 2060f * svgScale) / 2f;
        svgOffY = y + (h - 1720f * svgScale) / 2f;
        float s = svgScale;
        int dimCol = dark ? 0xFF5EA2FF : 0xFF2563EB;
        int dashCol = dark ? 0xFF7D9CC4 : 0xFF64748B;
        int tDim = dark ? 0xFFE9F2FD : 0xFF1E293B;
        int tLab = dark ? 0xFFA9C6E8 : 0xFF64748B;
        int halo = dark ? 0xE0030A18 : 0xE0FFFFFF;

        if (bmpCrane != null) {
            rf.set(sx(0), sy(0), sx(1536), sy(1408));
            p.setStyle(Paint.Style.FILL); p.setShader(null); p.setAlpha(255);
            c.drawBitmap(bmpCrane, null, rf, p);
        }
        // 地面线+剖面线
        line(c, sx(-140), sy(1392), sx(1688), sy(1392), 0x9994A3B8, 2.4f * s, false);
        for (int gx = 60; gx <= 1830; gx += 46) {
            line(c, sx(gx - 170), sy(1392), sx(gx - 186), sy(1408), 0x9994A3B8, 2.4f * s, false);
        }
        // 臂长标注
        line(c, sx(390), sy(995), sx(288), sy(880), dashCol, 2.2f * s, true);
        line(c, sx(1418), sy(48), sx(1333), sy(-46), dashCol, 2.2f * s, true);
        dimLine(c, sx(288), sy(880), sx(1333), sy(-46), dimCol, 2.8f * s);
        c.save();
        c.rotate(-41.54f, sx(784), sy(387));
        textHalo(c, f1(d.boomLength) + " m", sx(784), sy(387), 85 * s, tDim, true, Paint.Align.CENTER, halo, 5 * s);
        c.restore();
        // 角度弧
        line(c, sx(390), sy(995), sx(715), sy(995), dashCol, 2.2f * s, true);
        p.setStyle(Paint.Style.STROKE); p.setShader(null); p.setColor(dimCol); p.setStrokeWidth(2.8f * s);
        rf.set(sx(390), sy(760), sx(860), sy(1230));
        c.drawArc(rf, 0, -42.5f, false, p);
        line(c, sx(615), sy(950), sx(743), sy(975), dashCol, 2.2f * s, false);
        textHalo(c, f1(d.angle) + "°", sx(807), sy(987), 74 * s, dark ? 0xFF63A5FF : 0xFF2563EB, true, Paint.Align.CENTER, halo, 6 * s);
        // 二节臂虚线标注
        line(c, sx(390), sy(995), sx(456), sy(1069), dashCol, 2.2f * s, true);
        line(c, sx(955), sy(492), sx(1021), sy(566), dashCol, 2.2f * s, true);
        line(c, sx(456), sy(1069), sx(1021), sy(566), dashCol, 2.2f * s, true);
        c.save();
        c.rotate(-41.54f, sx(925), sy(685));
        textHalo(c, "-- m", sx(925), sy(685), 85 * s, tDim, true, Paint.Align.CENTER, halo, 5 * s);
        c.restore();
        // 吊重标签
        int pctState = d.invalidLoad || d.loadPercent >= 100 ? 2 : d.loadPercent >= 90 ? 1 : 0;
        line(c, sx(1424), sy(604), sx(1424), sy(634), dashCol, 2.2f * s, true);
        float tagX = sx(1174), tagY = sy(642), tagW = 500 * s, tagH = 176 * s;
        p.setStyle(Paint.Style.STROKE); p.setShader(null); p.setColor(0xFF64748B); p.setStrokeWidth(7 * s);
        c.drawCircle(sx(1424), sy(628), 17 * s, p);
        roundRect(c, tagX, tagY, tagX + tagW, tagY + tagH, 14 * s, 0xFFFFFFFF);
        strokeRoundRect(c, tagX, tagY, tagX + tagW, tagY + tagH, 14 * s,
                pctState == 2 ? 0xFFEF4444 : pctState == 1 ? 0xFFF59E0B : 0xFF94A3B8, 3.2f * s);
        text(c, "当前载重", sx(1210), sy(710), 36 * s, 0xFF64748B, true, Paint.Align.LEFT);
        text(c, d.invalidLoad ? "--" : f1(d.weight) + " t", sx(1646), sy(722), 87 * s,
                pctState == 2 ? 0xFFDC2626 : pctState == 1 ? 0xFFD97706 : 0xFF1E293B, true, Paint.Align.RIGHT);
        line(c, sx(1202), sy(746), sx(1646), sy(746), 0xB394A3B8, 2.4f * s, false);
        text(c, "额定载重", sx(1210), sy(798), 36 * s, 0xFF64748B, true, Paint.Align.LEFT);
        text(c, d.invalidLoad ? "无效" : f1(d.rated) + " t", sx(1646), sy(804), 72 * s, 0xFF1E293B, true, Paint.Align.RIGHT);
        // 配重+后移
        line(c, sx(38), sy(1110), sx(300), sy(1075), dashCol, 2.2f * s, false);
        float cwX = sx(-322), cwY = sy(1006);
        textHalo(c, "配重", cwX, cwY + 60 * s, 36 * s, tLab, true, Paint.Align.LEFT, halo, 5 * s);
        textHalo(c, f1(d.counterweight), cwX + 120 * s, cwY + 68 * s, 72 * s, tDim, true, Paint.Align.LEFT, halo, 5 * s);
        textHalo(c, "t", cwX + 276 * s, cwY + 68 * s, 45 * s, tDim, true, Paint.Align.LEFT, halo, 5 * s);
        textHalo(c, "后移", cwX, cwY + 132 * s, 36 * s, tLab, true, Paint.Align.LEFT, halo, 5 * s);
        textHalo(c, "--", cwX + 120 * s, cwY + 136 * s, 72 * s, tDim, true, Paint.Align.LEFT, halo, 5 * s);
        textHalo(c, "mm", cwX + 276 * s, cwY + 136 * s, 45 * s, tDim, true, Paint.Align.LEFT, halo, 5 * s);
        p.setStyle(Paint.Style.FILL); p.setShader(null); p.setColor(0xFF94A3B8);
        c.drawCircle(cwX + 14 * s, cwY + 180 * s, 13 * s, p);
        p.setStyle(Paint.Style.STROKE); p.setColor(0xFF16A34A); p.setStrokeWidth(3 * s);
        c.drawCircle(cwX + 14 * s, cwY + 180 * s, 13 * s, p);
        textHalo(c, "后移关", cwX + 40 * s, cwY + 193 * s, 36 * s, tDim, true, Paint.Align.LEFT, halo, 5 * s);
        // 高度标注
        line(c, sx(1418), sy(48), sx(1757), sy(48), dashCol, 2.2f * s, true);
        line(c, sx(1424), sy(1392), sx(1757), sy(1392), dashCol, 2.2f * s, true);
        dimLine(c, sx(1712), sy(48), sx(1712), sy(1392), dimCol, 2.8f * s);
        textHalo(c, "高度", sx(1744), sy(700), 25 * s, tLab, true, Paint.Align.LEFT, halo, 5 * s);
        textHalo(c, f1(d.height) + " m", sx(1724), sy(754), 68 * s, tDim, true, Paint.Align.LEFT, halo, 5 * s);
        // 幅度标注
        line(c, sx(1424), sy(824), sx(1424), sy(1478), dashCol, 2.2f * s, true);
        line(c, sx(335), sy(1338), sx(335), sy(1478), dashCol, 2.2f * s, true);
        dimLine(c, sx(335), sy(1470), sx(1424), sy(1470), dimCol, 2.8f * s);
        textHalo(c, "幅度", sx(764), sy(1448), 25 * s, tLab, true, Paint.Align.LEFT, halo, 5 * s);
        textHalo(c, f1(d.radius) + " m", sx(836), sy(1452), 61 * s, tDim, true, Paint.Align.LEFT, halo, 5 * s);
        c.restore();
    }

    private void line(Canvas c, float x1, float y1, float x2, float y2, int color, float w, boolean dashed) {
        p.setStyle(Paint.Style.STROKE); p.setShader(null); p.setColor(color);
        p.setStrokeWidth(Math.max(0.6f, w)); p.setStrokeCap(Paint.Cap.BUTT);
        if (dashed) {
            p.setPathEffect(new android.graphics.DashPathEffect(new float[]{9 * svgScale, 7 * svgScale}, 0));
        } else {
            p.setPathEffect(null);
        }
        c.drawLine(x1, y1, x2, y2, p);
        p.setPathEffect(null);
    }

    private void dimLine(Canvas c, float x1, float y1, float x2, float y2, int color, float w) {
        line(c, x1, y1, x2, y2, color, w, false);
        arrowHead(c, x2, y2, Math.atan2(y2 - y1, x2 - x1), color);
        arrowHead(c, x1, y1, Math.atan2(y1 - y2, x1 - x2), color);
    }

    private void arrowHead(Canvas c, float x, float y, double ang, int color) {
        float len = 17 * svgScale, wid = 6.5f * svgScale;
        float bx = x - (float) Math.cos(ang) * len, by = y - (float) Math.sin(ang) * len;
        float px = (float) Math.cos(ang + Math.PI / 2) * wid, py = (float) Math.sin(ang + Math.PI / 2) * wid;
        path.reset();
        path.moveTo(x, y);
        path.lineTo(bx + px, by + py);
        path.lineTo(bx - px, by - py);
        path.close();
        p.setStyle(Paint.Style.FILL); p.setShader(null); p.setColor(color);
        c.drawPath(path, p);
    }

    private void drawLoadBarsOverlay(Canvas c, Data d, float craneX, float mainY) {
        float x = craneX + 10, y = mainY + 16;
        drawSegRow(c, x, y, "载荷率", d.loadPercent, 100f, d.invalidLoad ? 3 : pctLevel(d.loadPercent), d.invalidLoad ? "无效" : f1(d.loadPercent).replace(".0", "") + "%", true);
        float ratio = (d.radius - RADIUS_MIN) / (RADIUS_MAX - RADIUS_MIN);
        int lvl = d.radius > RADIUS_MAX || d.radius < RADIUS_MIN ? 3
                : (RADIUS_MAX - d.radius <= 2 || d.radius <= RADIUS_MIN + 1) ? 2 : 0;
        drawSegRow(c, x, y + 36, "幅度", ratio * 100f, 100f, lvl, f1(d.radius) + "m", false);
    }

    private int pctLevel(float pct) {
        return pct >= 100 ? 3 : pct >= 90 ? 2 : pct >= 75 ? 1 : 0;
    }

    private int levelColor(int lvl) {
        return lvl == 3 ? 0xFFEF4444 : lvl == 2 ? 0xFFF59E0B : lvl == 1 ? 0xFF84CC16 : 0xFF22C55E;
    }

    private void drawSegRow(Canvas c, float x, float y, String label, float val, float max, int lvl, String valText, boolean warnZone) {
        textHalo(c, label, x, y + 17, 11, text(), true, Paint.Align.LEFT, 0x59000000, 2);
        float pillX = x + 42;
        float cellsW = 24 * 6 + 23 * 2;
        float valW = textW(valText, 18, true);
        float pillW = 10 + cellsW + 6 + valW + 10;
        roundRect(c, pillX, y, pillX + pillW, y + 26, 13, 0x8C0A121E);
        int filled = Math.round(Math.max(0, Math.min(1, val / max)) * 24);
        for (int i = 0; i < 24; i++) {
            float cx = pillX + 10 + i * 8;
            boolean warn = warnZone && i >= 21;
            float ch = warn ? 16 : 10;
            float cy = y + 13 - ch / 2f;
            int col;
            if (i < filled) col = warn ? 0xFFEF4444 : levelColor(lvl);
            else col = warn ? 0x59EF4444 : 0x47FFFFFF;
            roundRect(c, cx, cy, cx + 6, cy + ch, 2, col);
        }
        int vc = lvl == 3 ? 0xFFF87171 : lvl == 2 ? 0xFFFBBF24 : 0xFFFFFFFF;
        text(c, valText, pillX + 10 + cellsW + 6, y + 19, 18, vc, true, Paint.Align.LEFT);
    }

    // ---------- 右侧双卡 ----------
    private void cardHead(Canvas c, float x, float y, float w, String title, int cur, boolean top) {
        text(c, title, x + 13, y + 23, 16, text(), true, Paint.Align.LEFT);
        float ctlW = 24 + 3 + (3 * 7 + 2 * 5 + 6) + 3 + 24;
        float cx = x + w - 10 - ctlW;
        icon(c, top ? "chevUp" : "chevLeft", cx + 12, y + 17, 15, textDim());
        hits.add(new Hit(cx, y + 4, cx + 24, y + 30, top ? A_TOP_PREV : A_BOT_PREV, 0));
        float dotX = cx + 27 + 3;
        for (int i = 0; i < 3; i++) {
            p.setStyle(Paint.Style.FILL); p.setShader(null);
            if (i == cur) { p.setColor(accent()); p.setAlpha(255); }
            else { p.setColor(textDim()); p.setAlpha(89); }
            c.drawCircle(dotX + i * 12 + 3.5f, y + 17, 3.5f, p);
            p.setAlpha(255);
            hits.add(new Hit(dotX + i * 12 - 2, y + 4, dotX + i * 12 + 10, y + 30, top ? A_TOP_DOT : A_BOT_DOT, i));
        }
        float nx = cx + 27 + 37 + 3;
        icon(c, top ? "chevDown" : "chevRight", nx + 12, y + 17, 15, textDim());
        hits.add(new Hit(nx, y + 4, nx + 24, y + 30, top ? A_TOP_NEXT : A_BOT_NEXT, 0));
    }

    private void drawTopCard(Canvas c, Data d, float x, float y, float w, float h) {
        panel(c, x, y, x + w, y + h);
        String[] titles = {"载荷信息", "监控显示", "警报状态"};
        cardHead(c, x, y, w, titles[topCard], topCard, true);
        float bodyY = y + 30, bodyH = h - 30;
        if (topCard == 0) drawLoadInfo(c, d, x, bodyY, w, bodyH);
        else if (topCard == 1) drawMonitor(c, d, x, bodyY, w, bodyH);
        else drawAlarmGrid(c, d, x, bodyY, w, bodyH);
    }

    private void drawBottomCard(Canvas c, Data d, float x, float y, float w, float h) {
        panel(c, x, y, x + w, y + h);
        String[] titles = {"实时状态", "下车信息", "快捷按键"};
        cardHead(c, x, y, w, titles[bottomCard], bottomCard, false);
        float bodyY = y + 30, bodyH = h - 30;
        if (bottomCard == 0) drawStatus(c, d, x, bodyY, w, bodyH);
        else if (bottomCard == 1) drawChassis(c, d, x, bodyY, w, bodyH);
        else drawQuickKeys(c, x, bodyY, w, bodyH);
    }

    private void gauge(Canvas c, float cx, float cy, float r, float frac, int progColor,
                       int[][] zones, String title, String detail, float detailSize) {
        // 轨道（分区）: zones = {endFrac*1000, color}
        p.setStyle(Paint.Style.STROKE); p.setShader(null);
        p.setStrokeWidth(10); p.setStrokeCap(Paint.Cap.ROUND);
        rf.set(cx - r, cy - r, cx + r, cy + r);
        float prev = 0;
        for (int[] z : zones) {
            float end = z[0] / 1000f;
            p.setColor(z[1]);
            c.drawArc(rf, 150 + prev * 240, (end - prev) * 240, false, p);
            prev = end;
        }
        // 进度
        float f = Math.max(0, Math.min(1, frac));
        if (f > 0.001f) {
            p.setColor(progColor);
            c.drawArc(rf, 150, f * 240, false, p);
        }
        text(c, title, cx, cy - 0.32f * r + 4, 11, dark ? 0xFF8FB4DD : 0xFF5B6B7F, true, Paint.Align.CENTER);
        text(c, detail, cx, cy + 0.08f * r + detailSize * 0.36f, detailSize, value(), true, Paint.Align.CENTER);
    }

    private void drawLoadInfo(Canvas c, Data d, float x, float y, float w, float h) {
        // load-main: 两环 86x81 gap32 居中；env 条在下
        float envH = 52;
        float ringY = y + (h - envH - 81) / 2f;
        float totalW = 86 * 2 + 32;
        float ringX = x + (w - totalW) / 2f;
        int ringColor = d.invalidLoad || d.loadPercent >= 100 ? 0xFFEF4444 : d.loadPercent >= 90 ? 0xFFF59E0B : 0xFF22C55E;
        gauge(c, ringX + 43, ringY + 81 * 0.52f, 40.5f, d.loadPercent / 100f, ringColor,
                new int[][]{{1000, track()}}, "载荷率",
                d.invalidLoad ? "无效" : (d.loadPercent == Math.floor(d.loadPercent) ? String.valueOf((int) d.loadPercent) : f1(d.loadPercent)) + "%", 19);
        float domain = RADIUS_MAX + 2;
        int rState = (d.radius > RADIUS_MAX || d.radius < RADIUS_MIN) ? 2
                : (RADIUS_MAX - d.radius <= 2 || d.radius <= RADIUS_MIN + 1) ? 1 : 0;
        int rColor = rState == 2 ? 0xFFEF4444 : rState == 1 ? 0xFFF59E0B : 0xFF22C55E;
        float gx = ringX + 86 + 32;
        gauge(c, gx + 43, ringY + 81 * 0.52f, 40.5f, d.radius / domain, rColor,
                new int[][]{
                        {(int) (RADIUS_MIN / domain * 1000), 0x73F59E0B},
                        {(int) ((RADIUS_MAX - 2) / domain * 1000), 0x7322C55E},
                        {(int) (RADIUS_MAX / domain * 1000), 0x73F59E0B},
                        {1000, 0x8CEF4444}},
                "幅度", f1(d.radius) + "m", 21);
        text(c, "下限 " + f1(RADIUS_MIN), gx - 8, ringY + 81, 10, textDim(), false, Paint.Align.LEFT);
        text(c, "上限 " + f1(RADIUS_MAX), gx + 86 + 8, ringY + 81, 10, textDim(), false, Paint.Align.RIGHT);
        // env
        float envY = y + h - envH - 8;
        roundRect(c, x + 10, envY, x + w - 10, envY + envH, 8, chipBg());
        strokeRoundRect(c, x + 10.5f, envY + 0.5f, x + w - 10.5f, envY + envH - 0.5f, 8, divider(), 1);
        p.setStyle(Paint.Style.FILL); p.setShader(null); p.setColor(0x1F22B8FF);
        c.drawCircle(x + 10 + 10 + 15, envY + envH / 2f, 15, p);
        icon(c, "wind", x + 35, envY + envH / 2f, 23, accent());
        text(c, "风速", x + 58, envY + 20, 11, textDim(), false, Paint.Align.LEFT);
        text(c, "-- m/s", x + 58, envY + 43, 19, value(), true, Paint.Align.LEFT);
        float rx = x + w - 20;
        icon(c, "thermo", rx - 118, envY + 15, 13, accent());
        text(c, "温度", rx - 108, envY + 19, 11, textDim(), false, Paint.Align.LEFT);
        text(c, "--°C", rx, envY + 21, 15, value(), true, Paint.Align.RIGHT);
        icon(c, "warn", rx - 118, envY + 36, 13, 0xFFF5B800);
        text(c, "风级", rx - 108, envY + 40, 11, textDim(), false, Paint.Align.LEFT);
        text(c, f1(WIND_LEVEL) + " 级", rx, envY + 42, 15, value(), true, Paint.Align.RIGHT);
    }

    private void drawMonitor(Canvas c, Data d, float x, float y, float w, float h) {
        float padX = 10;
        float viewX = x + padX, viewY = y + 2, viewW = w - padX * 2;
        float tabsH = 24;
        float viewH = h - 2 - 8 - 6 - tabsH;
        roundRect(c, viewX, viewY, viewX + viewW, viewY + viewH, 8, 0xFF050B14);
        String[] chans = {"卷扬摄像头", "后视摄像头", "右侧摄像头"};
        boolean online = camChannel < 2;
        c.save();
        path.reset(); rf.set(viewX, viewY, viewX + viewW, viewY + viewH);
        path.addRoundRect(rf, 8, 8, Path.Direction.CW);
        c.clipPath(path);
        if (online && bmpVideo != null) {
            // object-fit cover
            float imgRatio = (float) bmpVideo.getWidth() / bmpVideo.getHeight();
            float viewRatio = viewW / viewH;
            float dw, dh;
            if (viewRatio > imgRatio) { dw = viewW; dh = viewW / imgRatio; }
            else { dh = viewH; dw = viewH * imgRatio; }
            rf.set(viewX + (viewW - dw) / 2, viewY + (viewH - dh) / 2,
                    viewX + (viewW + dw) / 2, viewY + (viewH + dh) / 2);
            p.setStyle(Paint.Style.FILL); p.setShader(null); p.setAlpha(255);
            c.drawBitmap(bmpVideo, null, rf, p);
        } else if (!online) {
            icon(c, "videoOff", viewX + viewW / 2, viewY + viewH / 2 - 14, 30, 0xFF7D93B2);
            text(c, "信号中断", viewX + viewW / 2, viewY + viewH / 2 + 22, 13, 0xFF7D93B2, true, Paint.Align.CENTER);
        }
        c.restore();
        strokeRoundRect(c, viewX + 0.5f, viewY + 0.5f, viewX + viewW - 0.5f, viewY + viewH - 0.5f, 8, divider(), 1);
        // 标签 + REC（真实 AHD 画面覆盖在标签条下方区域，见 updateCamContainer）
        float tagW = 24 + textW(chans[camChannel], 11, true);
        roundRect(c, viewX + 6, viewY + 6, viewX + 6 + tagW, viewY + 26, 6, 0xA8040C18);
        icon(c, "video", viewX + 16, viewY + 16, 12, 0xFFEAF4FF);
        text(c, chans[camChannel], viewX + 25, viewY + 20, 11, 0xFFEAF4FF, true, Paint.Align.LEFT);
        if (online) {
            String clock = new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date());
            String rec = "REC " + clock;
            float recW = 22 + textW(rec, 11, true);
            roundRect(c, viewX + viewW - 6 - recW, viewY + 6, viewX + viewW - 6, viewY + 26, 6, 0xA8040C18);
            p.setStyle(Paint.Style.FILL); p.setShader(null); p.setColor(0xFFEF4444);
            p.setAlpha((System.currentTimeMillis() / 600) % 2 == 0 ? 255 : 40);
            c.drawCircle(viewX + viewW - 6 - recW + 11, viewY + 16, 3.5f, p);
            p.setAlpha(255);
            text(c, rec, viewX + viewW - 6 - recW + 19, viewY + 20, 11, 0xFFEAF4FF, true, Paint.Align.LEFT);
        }
        // 通道标签
        float tabY = viewY + viewH + 6;
        float tabW = (viewW - 12) / 3f;
        for (int i = 0; i < 3; i++) {
            float tx = viewX + i * (tabW + 6);
            boolean act = i == camChannel;
            roundRect(c, tx, tabY, tx + tabW, tabY + tabsH, 7, act ? accentStrong() : chipBg());
            if (!act) strokeRoundRect(c, tx + 0.5f, tabY + 0.5f, tx + tabW - 0.5f, tabY + tabsH - 0.5f, 7, divider(), 1);
            float tw = textW(chans[i], 11, true);
            float startX = tx + (tabW - tw - 11) / 2f;
            p.setStyle(Paint.Style.FILL); p.setShader(null);
            p.setColor(i < 2 ? 0xFF22C55E : 0xFFEF4444);
            if (i == 2) p.setAlpha(140);
            c.drawCircle(startX + 3, tabY + tabsH / 2f, 3, p);
            p.setAlpha(255);
            text(c, chans[i], startX + 11, tabY + 16, 11, act ? 0xFFFFFFFF : textDim(), true, Paint.Align.LEFT);
            hits.add(new Hit(tx, tabY, tx + tabW, tabY + tabsH, A_CAM_TAB, i));
        }
    }

    private void drawAlarmGrid(Canvas c, Data d, float x, float y, float w, float h) {
        boolean anyWarn = d.loadPercent >= 90 || RADIUS_MAX - d.radius <= 2 || d.radius <= RADIUS_MIN + 1;
        boolean anyAlarm = d.danger;
        int legState = legStateCode(d);
        String[] labels = {"通讯", "警告", "停止", "超载", "主钩过卷", "副钩过卷",
                "幅度限位", "高度限位", "角度限位", "回转限位", "伸缩限位", "支腿",
                "配重", "臂架", "遥控", "CVT", "力限器", "自动",
                "机油压力", "水温", "燃油", "电量", "倾角", "风速"};
        String[] icons = {"wifi", "warn", "octagon", "weight", "arrowUpLine", "arrowUpLine",
                "arrowLR", "moveV", "triangle", "rotate", "moveH", "anchor",
                "layers", "construction", "radio", "cog", "shield", "bot",
                "droplet", "thermo", "fuel", "battery", "compass", "gauge"};
        // state: 0 off 1 ok 2 warn 3 alarm
        int[] st = new int[24];
        st[0] = d.busFailure ? 3 : 1;
        st[1] = anyAlarm ? 3 : anyWarn ? 2 : 0;
        st[2] = anyAlarm ? 3 : 0;
        st[3] = d.loadPercent >= 100 ? 3 : d.loadPercent >= 90 ? 2 : 0;
        st[6] = (d.radius > RADIUS_MAX || d.radius < RADIUS_MIN) ? 3
                : (RADIUS_MAX - d.radius <= 2 || d.radius <= RADIUS_MIN + 1) ? 2 : 0;
        st[8] = (d.angle >= ANGLE_MAX || d.angle <= ANGLE_MIN) ? 3
                : (d.angle >= ANGLE_MAX - 5 || d.angle <= ANGLE_MIN + 5) ? 2 : 0;
        st[11] = legState == 0 ? 3 : legState == 1 ? 2 : 1;
        st[13] = 1; st[15] = 1;
        st[16] = d.danger ? 3 : 1;
        st[18] = d.oilPressure > 0 && d.oilPressure < 0.2 ? 3 : d.oilPressure > 0 && d.oilPressure < 0.28 ? 2 : 0;
        st[19] = d.coolantTemp >= 98 ? 3 : d.coolantTemp >= 92 ? 2 : 0;
        st[20] = d.fuelLevel > 0 && d.fuelLevel <= 10 ? 3 : d.fuelLevel > 0 && d.fuelLevel <= 20 ? 2 : 0;
        float gx = x + 10, gy = y + 2, gw = w - 20, gh = h - 10;
        float cellW = (gw - 25) / 6f, cellH = (gh - 15) / 4f;
        long now = System.currentTimeMillis();
        for (int i = 0; i < 24; i++) {
            float cx = gx + (i % 6) * (cellW + 5);
            float cy = gy + (i / 6) * (cellH + 5);
            int bgc, border, fg;
            if (st[i] == 1) { bgc = 0x2122C55E; border = 0x7322C55E; fg = 0xFF4ADE80; }
            else if (st[i] == 2) { bgc = 0x29F59E0B; border = 0x8CF59E0B; fg = 0xFFFBBF24; }
            else if (st[i] == 3) {
                bgc = (now / 375) % 2 == 0 ? 0xE0DC2626 : 0x73DC2626;
                border = 0xCCEF4444; fg = 0xFFFFFFFF;
            } else { bgc = chipBg(); border = divider(); fg = textDim(); }
            roundRect(c, cx, cy, cx + cellW, cy + cellH, 7, bgc);
            strokeRoundRect(c, cx + 0.5f, cy + 0.5f, cx + cellW - 0.5f, cy + cellH - 0.5f, 7, border, 1);
            icon(c, icons[i], cx + cellW / 2, cy + cellH / 2 - 7, 19, fg);
            text(c, labels[i], cx + cellW / 2, cy + cellH / 2 + 15, 9, fg, true, Paint.Align.CENTER);
        }
    }

    private int legStateCode(Data d) {
        // 2全伸 1半伸 0未伸（按旧控件文本与字符串资源比对）
        if (activity != null) {
            try {
                if (d.legState.equals(activity.getString(R.string.full_extension))) return 2;
                if (d.legState.equals(activity.getString(R.string.half_extension))) return 1;
                if (d.legState.equals(activity.getString(R.string.unextended))) return 0;
            } catch (Exception ignored) { }
        }
        return 2;
    }

    private void statusIcon(Canvas c, int idx, float x, float y, float size) {
        int[][] grads = {
                {0xFF38BDF8, 0xFF2563EB}, {0xFFA78BFA, 0xFF7C3AED}, {0xFF2DD4BF, 0xFF0D9488},
                {0xFFFBBF24, 0xFFF97316}, {0xFFFB7185, 0xFFE11D48}, {0xFF34D399, 0xFF059669}};
        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(x, y, x + size, y + size, grads[idx][0], grads[idx][1], Shader.TileMode.CLAMP));
        rf.set(x, y, x + size, y + size);
        c.drawRoundRect(rf, 10, 10, p);
        p.setShader(null);
        // 48 网格白线象形图，缩放 0.82
        float u = size * 0.82f / 48f;
        float ox = x + size * 0.09f, oy = y + size * 0.09f;
        p.setStyle(Paint.Style.STROKE); p.setColor(0xFFFFFFFF);
        p.setStrokeWidth(3.1f * u); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
        c.save(); c.translate(ox, oy); c.scale(u, u);
        path.reset();
        if (idx == 0) {
            path.moveTo(11, 8); path.lineTo(11, 38);
            path.moveTo(8, 38); path.lineTo(40, 38);
            path.moveTo(13, 17); path.lineTo(35, 17);
            path.moveTo(13, 17); path.lineTo(19, 13);
            path.moveTo(13, 17); path.lineTo(19, 21);
            path.moveTo(35, 17); path.lineTo(29, 13);
            path.moveTo(35, 17); path.lineTo(29, 21);
            c.drawPath(path, p);
            p.setPathEffect(new android.graphics.DashPathEffect(new float[]{3.5f, 3.5f}, 0));
            c.drawLine(35, 20, 35, 35, p);
            p.setPathEffect(null);
        } else if (idx == 1) {
            path.moveTo(17, 9); path.lineTo(17, 38);
            path.moveTo(17, 9); path.lineTo(13, 15);
            path.moveTo(17, 9); path.lineTo(21, 15);
            path.moveTo(17, 38); path.lineTo(13, 32);
            path.moveTo(17, 38); path.lineTo(21, 32);
            path.moveTo(31, 9); path.lineTo(31, 38);
            path.moveTo(7, 38); path.lineTo(41, 38);
            c.drawPath(path, p);
        } else if (idx == 2) {
            path.moveTo(10, 38); path.lineTo(38, 10);
            path.moveTo(6, 32); path.lineTo(12, 38);
            path.moveTo(13, 27); path.lineTo(17, 31);
            path.moveTo(36, 8); path.lineTo(42, 14);
            path.moveTo(31, 13); path.lineTo(35, 17);
            path.moveTo(10, 31); path.lineTo(10, 38); path.lineTo(17, 38);
            c.drawPath(path, p);
        } else if (idx == 3) {
            path.moveTo(7, 37); path.lineTo(41, 37);
            path.moveTo(11, 37); path.lineTo(35, 13);
            c.drawPath(path, p);
            rf.set(11, 21, 43, 53);
            c.drawArc(rf, 0, -57, false, p);
            p.setStyle(Paint.Style.FILL);
            c.drawCircle(11, 37, 1.6f, p);
        } else if (idx == 4) {
            c.drawCircle(24, 10, 4.4f, p);
            path.moveTo(24, 14.5f); path.lineTo(24, 19);
            path.moveTo(16, 19); path.lineTo(32, 19); path.lineTo(35.5f, 36.5f);
            path.quadTo(35.8f, 40.7f, 32.1f, 40.7f); path.lineTo(15.9f, 40.7f);
            path.quadTo(12.2f, 40.7f, 12.5f, 36.5f); path.close();
            path.moveTo(18.5f, 30); path.lineTo(29.5f, 30);
            c.drawPath(path, p);
        } else {
            p.setStrokeWidth(7);
            c.drawLine(7, 41, 25, 23, p);
            p.setStrokeWidth(4);
            c.drawLine(23, 25, 41, 7, p);
            p.setStrokeWidth(3.1f);
            c.drawLine(20, 20, 28, 28, p);
        }
        c.restore();
    }

    private void drawStatus(Canvas c, Data d, float x, float y, float w, float h) {
        String[] labels = {"幅度", "高度", "长度", "角度", "重量", "二节臂"};
        String[] vals = {f1(d.radius), f1(d.height), f1(d.boomLength), f1(d.angle), d.invalidLoad ? "--" : f1(d.weight), "--"};
        String[] units = {"m", "m", "m", "°", "t", "m"};
        float gx = x + 11, gy = y + 6, gw = w - 22, gh = h - 11;
        float cellW = (gw - 5) / 2f, cellH = (gh - 10) / 3f;
        for (int i = 0; i < 6; i++) {
            float cx = gx + (i % 2) * (cellW + 5);
            float cy = gy + (i / 2) * (cellH + 5);
            roundRect(c, cx, cy, cx + cellW, cy + cellH, 8, chipBg());
            strokeRoundRect(c, cx + 0.5f, cy + 0.5f, cx + cellW - 0.5f, cy + cellH - 0.5f, 8, divider(), 1);
            statusIcon(c, i, cx + 9, cy + (cellH - 35) / 2f, 35);
            float tx = cx + 9 + 35 + 8;
            text(c, vals[i], tx, cy + cellH / 2f + 2, 22, value(), true, Paint.Align.LEFT);
            float vw = textW(vals[i], 22, true);
            text(c, units[i], tx + vw + 2, cy + cellH / 2f + 2, 14, value(), true, Paint.Align.LEFT);
            text(c, labels[i], tx, cy + cellH / 2f + 16, 10, textDim(), false, Paint.Align.LEFT);
        }
    }

    private void drawChassis(Canvas c, Data d, float x, float y, float w, float h) {
        String[] labels = {"发动机转速", "机油压力", "发动机水温", "燃油液位", "车速", "气压", "电压", "总里程"};
        String[] icons = {"gauge", "droplet", "thermo", "fuel", "gauge", "wind", "batteryCharge", "milestone"};
        String[] vals = {
                String.valueOf((int) d.engineRpm), f2(d.oilPressure),
                String.valueOf((int) d.coolantTemp), String.valueOf((int) d.fuelLevel),
                "0", "0.82", "27.6", "12846"};
        String[] units = {"rpm", "MPa", "°C", "%", "km/h", "MPa", "V", "km"};
        int[] states = new int[8];
        states[1] = d.oilPressure > 0 && d.oilPressure < 0.2 ? 2 : d.oilPressure > 0 && d.oilPressure < 0.28 ? 1 : 0;
        states[2] = d.coolantTemp >= 98 ? 2 : d.coolantTemp >= 92 ? 1 : 0;
        states[3] = d.fuelLevel > 0 && d.fuelLevel <= 10 ? 2 : d.fuelLevel > 0 && d.fuelLevel <= 20 ? 1 : 0;
        float gx = x + 11, gy = y + 2, gw = w - 22;
        float stripH = 28;
        float gridH = h - 10 - 6 - stripH;
        float cellW = (gw - 6) / 2f, cellH = (gridH - 18) / 4f;
        for (int i = 0; i < 8; i++) {
            float cx = gx + (i % 2) * (cellW + 6);
            float cy = gy + (i / 2) * (cellH + 6);
            roundRect(c, cx, cy, cx + cellW, cy + cellH, 8, chipBg());
            icon(c, icons[i], cx + 19, cy + cellH / 2f, 21, accent());
            float tx = cx + 38;
            int vc = states[i] == 2 ? 0xFFEF4444 : states[i] == 1 ? 0xFFF59E0B : value();
            text(c, vals[i], tx, cy + cellH / 2f + 1, 19, vc, true, Paint.Align.LEFT);
            float vw = textW(vals[i], 19, true);
            text(c, units[i], tx + vw + 2, cy + cellH / 2f + 1, 12, vc, true, Paint.Align.LEFT);
            text(c, labels[i], tx, cy + cellH / 2f + 14, 9, textDim(), false, Paint.Align.LEFT);
        }
        float sy = gy + gridH + 6;
        roundRect(c, gx, sy, gx + gw, sy + stripH, 8, chipBg());
        strokeRoundRect(c, gx + 0.5f, sy + 0.5f, gx + gw - 0.5f, sy + stripH - 0.5f, 8, divider(), 1);
        icon(c, "power", gx + 17, sy + stripH / 2f, 13, 0xFF22C55E);
        text(c, "取力器", gx + 27, sy + 18, 11, textDim(), false, Paint.Align.LEFT);
        text(c, "已接合", gx + 62, sy + 19, 15, 0xFF22C55E, true, Paint.Align.LEFT);
        text(c, "驻车制动", gx + 128, sy + 18, 11, textDim(), false, Paint.Align.LEFT);
        text(c, "已拉起", gx + 172, sy + 19, 15, 0xFF22C55E, true, Paint.Align.LEFT);
        text(c, "档位", gx + gw - 48, sy + 18, 11, textDim(), false, Paint.Align.LEFT);
        text(c, "N", gx + gw - 22, sy + 19, 15, value(), true, Paint.Align.LEFT);
    }

    private void drawQuickKeys(Canvas c, float x, float y, float w, float h) {
        String[] labels = {"大灯", "示宽灯", "工作灯", "ECO", "雨刮", "喷水",
                "后雨刮", "除霜", "亮度", "空调", "风机", "强制"};
        String[] icons = {"bulb", "position", "worklight", "leaf", "wiper", "washer",
                "rearwiper", "defrost", "sun", "snow", "fan", "shield"};
        float gx = x + 11, gy = y + 2, gw = w - 22;
        float fanH = 34;
        float gridH = h - 10 - 6 - fanH;
        float cellW = (gw - 18) / 4f, cellH = (gridH - 12) / 3f;
        for (int i = 0; i < 12; i++) {
            float cx = gx + (i % 4) * (cellW + 6);
            float cy = gy + (i / 4) * (cellH + 6);
            boolean on = quickOn[i];
            int bgc = chipBg(), border = divider(), fg = textDim();
            if (on && i == 11) { bgc = 0x29EF4444; border = 0x99EF4444; fg = 0xFFF87171; }
            else if (on && i == 3) { bgc = 0x24F97316; border = 0x8CF97316; fg = 0xFFFB923C; }
            else if (on) { bgc = 0x2422C55E; border = 0x8C22C55E; fg = 0xFF4ADE80; }
            roundRect(c, cx, cy, cx + cellW, cy + cellH, 8, bgc);
            strokeRoundRect(c, cx + 0.5f, cy + 0.5f, cx + cellW - 0.5f, cy + cellH - 0.5f, 8, border, 1);
            quickIcon(c, icons[i], cx + cellW / 2, cy + cellH / 2 - 8, fg);
            text(c, labels[i], cx + cellW / 2, cy + cellH / 2 + 17, 10, fg, true, Paint.Align.CENTER);
            hits.add(new Hit(cx, cy, cx + cellW, cy + cellH, A_QUICK, i));
        }
        float fy = gy + gridH + 6;
        roundRect(c, gx, fy, gx + gw, fy + fanH, 8, chipBg());
        strokeRoundRect(c, gx + 0.5f, fy + 0.5f, gx + gw - 0.5f, fy + fanH - 0.5f, 8, divider(), 1);
        // - 按钮
        strokeRoundRect(c, gx + 8.5f, fy + 5.5f, gx + 38.5f, fy + 28.5f, 6, divider(), 1);
        text(c, "−", gx + 23, fy + 22, 16, text(), true, Paint.Align.CENTER);
        hits.add(new Hit(gx + 8, fy + 5, gx + 38, fy + 29, A_FAN, -1));
        text(c, "风量", gx + 46, fy + 21, 11, textDim(), true, Paint.Align.LEFT);
        float segX = gx + 82, segW = gw - 82 - 62;
        float[] heights = {0.35f, 0.44f, 0.53f, 0.62f, 0.71f, 0.80f, 0.90f, 1.0f};
        float sw = (segW - 21) / 8f;
        for (int i = 0; i < 8; i++) {
            float sh = 16 * heights[i];
            float sx2 = segX + i * (sw + 3);
            p.setStyle(Paint.Style.FILL); p.setShader(null);
            if (i < fanLevel) { p.setColor(accent()); p.setAlpha(255); }
            else { p.setColor(textDim()); p.setAlpha(64); }
            rf.set(sx2, fy + fanH / 2f + 8 - sh, sx2 + sw, fy + fanH / 2f + 8);
            c.drawRoundRect(rf, 2, 2, p);
            p.setAlpha(255);
        }
        text(c, String.valueOf(fanLevel), gx + gw - 52, fy + 22, 14, value(), true, Paint.Align.CENTER);
        strokeRoundRect(c, gx + gw - 38.5f, fy + 5.5f, gx + gw - 8.5f, fy + 28.5f, 6, divider(), 1);
        text(c, "+", gx + gw - 23, fy + 22, 16, text(), true, Paint.Align.CENTER);
        hits.add(new Hit(gx + gw - 38, fy + 5, gx + gw - 8, fy + 29, A_FAN, 1));
    }

    private void quickIcon(Canvas c, String name, float cx, float cy, int color) {
        if (name.equals("position") || name.equals("worklight") || name.equals("wiper")
                || name.equals("washer") || name.equals("rearwiper") || name.equals("defrost")) {
            // Vue 内联 SVG 象形图（24x21 网格）
            float u = 21f / 21f;
            p.setStyle(Paint.Style.STROKE); p.setShader(null); p.setColor(color);
            p.setStrokeWidth(1.8f); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
            c.save(); c.translate(cx - 12, cy - 10.5f); c.scale(u, u);
            path.reset();
            if (name.equals("position")) {
                path.moveTo(7, 4); path.lineTo(7, 17);
                path.moveTo(7, 4); path.cubicTo(10, 4, 12, 7, 12, 10.5f); path.cubicTo(12, 14, 10, 17, 7, 17);
                path.moveTo(17, 4); path.lineTo(17, 17);
                path.moveTo(17, 4); path.cubicTo(14, 4, 12, 7, 12, 10.5f); path.cubicTo(12, 14, 14, 17, 17, 17);
                path.moveTo(1.5f, 7); path.lineTo(4.5f, 7);
                path.moveTo(1.5f, 10.5f); path.lineTo(4.5f, 10.5f);
                path.moveTo(1.5f, 14); path.lineTo(4.5f, 14);
                path.moveTo(19.5f, 7); path.lineTo(22.5f, 7);
                path.moveTo(19.5f, 10.5f); path.lineTo(22.5f, 10.5f);
                path.moveTo(19.5f, 14); path.lineTo(22.5f, 14);
            } else if (name.equals("worklight")) {
                path.moveTo(12, 1.5f); path.lineTo(22, 10.5f); path.lineTo(12, 19.5f); path.lineTo(2, 10.5f); path.close();
                path.moveTo(12, 5); path.lineTo(12, 16);
                path.moveTo(9, 8); path.lineTo(12, 5); path.lineTo(15, 8);
                path.moveTo(9, 13); path.lineTo(12, 16); path.lineTo(15, 13);
            } else if (name.equals("wiper")) {
                rf.set(-2, -3, 26, 25); c.drawArc(rf, 200, 140, false, p);
                path.moveTo(3, 5); path.lineTo(10.5f, 16);
                path.moveTo(21, 5); path.lineTo(13.5f, 16);
                path.moveTo(12, 16.5f); path.lineTo(17, 6);
            } else if (name.equals("washer")) {
                rf.set(0, -3, 24, 21); c.drawArc(rf, 200, 140, false, p);
                path.moveTo(4, 9); path.lineTo(10.5f, 17);
                path.moveTo(20, 9); path.lineTo(13.5f, 17);
                path.moveTo(12, 17); path.lineTo(16, 10);
                c.drawPath(path, p);
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(6, 3.5f, 1.2f, p); c.drawCircle(10, 2.5f, 1.2f, p);
                c.drawCircle(14, 2.5f, 1.2f, p); c.drawCircle(18, 3.5f, 1.2f, p);
                c.restore(); return;
            } else if (name.equals("rearwiper")) {
                rf.set(3, 4, 21, 16); c.drawRoundRect(rf, 2, 2, p);
                path.moveTo(8, 16); path.lineTo(15, 6);
            } else {
                path.moveTo(4, 17); path.cubicTo(6, 10, 18, 10, 20, 17); path.close();
                path.moveTo(8.5f, 13.5f); path.cubicTo(7.5f, 12, 9.5f, 11, 8.5f, 9.5f);
                path.moveTo(12, 13.5f); path.cubicTo(11, 12, 13, 11, 12, 9.5f);
                path.moveTo(15.5f, 13.5f); path.cubicTo(14.5f, 12, 16.5f, 11, 15.5f, 9.5f);
            }
            c.drawPath(path, p);
            c.restore();
        } else {
            icon(c, name, cx, cy, 21, color);
        }
    }

    // ---------- 底栏键条 ----------
    private void drawKeyBar(Canvas c, Data d) {
        float y = 532 + 5, h = 52;
        float totalW = 1004 - 4;
        float keyW = (totalW - 102 - 60) / 10f;
        float x = 12;
        int leg = legStateCode(d);
        for (int i = 0; i < 10; i++) {
            float kx;
            if (i < 5) kx = x + i * (keyW + 6);
            else kx = x + 5 * (keyW + 6) + 102 + 6 + (i - 5) * (keyW + 6) - 6;
            boolean active = i == 0;
            boolean pressed = pressedKey == i && System.currentTimeMillis() - pressedAt < 320;
            boolean dim = (i == 5 && leg == 0) || (i == 9 && d.muted);
            c.save();
            if (pressed) c.translate(0, 2);
            if (dim) p.setAlpha(128);
            p.setStyle(Paint.Style.FILL);
            if (active || pressed) {
                p.setShader(new LinearGradient(0, y, 0, y + h, 0xFF1A86FF, 0xFF0B5ED7, Shader.TileMode.CLAMP));
            } else if (dark) {
                p.setShader(new LinearGradient(0, y, 0, y + h, 0xE60A3469, 0xE6051C3A, Shader.TileMode.CLAMP));
            } else {
                p.setShader(new LinearGradient(0, y, 0, y + h, 0xFFFFFFFF, 0xFFE9F1FA, Shader.TileMode.CLAMP));
            }
            rf.set(kx, y, kx + keyW, y + h);
            c.drawRoundRect(rf, 9, 9, p);
            p.setShader(null);
            p.setAlpha(255);
            int fg = (active || pressed) ? 0xFFFFFFFF : btnText();
            text(c, String.valueOf((i + 1) % 10), kx + 6, y + 11, 8, (active || pressed) ? 0xB3FFFFFF : textDim(), true, Paint.Align.LEFT);
            float icx = kx + keyW / 2f, icy = y + h / 2f;
            if (i == 0 && bmpNavHome != null) drawNavImg(c, bmpNavHome, icx, icy, active || pressed);
            else if (i == 1 && bmpNavGongkuang != null) drawNavImg(c, bmpNavGongkuang, icx, icy, active || pressed);
            else if (i == 2) icon(c, "info", icx, icy, 23, fg);
            else if (i == 3) drawSectionKey(c, icx, icy, fg);
            else if (i == 4) icon(c, "settings", icx, icy, 23, fg);
            else if (i == 5) drawOutriggerKey(c, icx, icy, leg, fg);
            else if (i == 6) drawHookKey(c, icx, icy, d, fg);
            else if (i == 7) {
                drawReevingKey(c, icx, icy, fg);
                text(c, "×" + (int) d.reeving, kx + keyW - 6, y + h - 5, 9,
                        (active || pressed) ? 0xFFFFFFFF : accent(), true, Paint.Align.RIGHT);
            } else if (i == 8) icon(c, "video", icx, icy, 23, fg);
            else if (i == 9) icon(c, d.muted ? "volumeX" : "volume", icx, icy, 23, fg);
            if (i == 5) {
                int dots = leg == 2 ? 2 : leg == 1 ? 1 : 0;
                for (int n = 0; n < 2; n++) {
                    p.setStyle(Paint.Style.FILL); p.setShader(null);
                    p.setColor(n < dots ? accent() : textDim());
                    p.setAlpha(n < dots ? 255 : 89);
                    c.drawCircle(icx - 3.5f + n * 7, y + h - 7, 2, p);
                    p.setAlpha(255);
                }
            }
            c.restore();
            hits.add(new Hit(kx, y - 8, kx + keyW, y + h + 11, A_KEY, i)); // 点击区上下放大, 防触摸坐标偏差点不中
        }
        // 中间方向键
        float dpadCx = x + 5 * (keyW + 6) + 51;
        float dpadCy = y + h / 2f;
        String[] arrows = {"chevUp", "chevDown", "chevLeft", "chevRight"};
        float[][] apos = {{0, -19}, {0, 19}, {-19, 0}, {19, 0}};
        for (int i = 0; i < 4; i++) {
            boolean pr = dpadPressed == i && System.currentTimeMillis() - pressedAt < 320;
            if (pr) roundRect(c, dpadCx + apos[i][0] - 8.5f, dpadCy + apos[i][1] - 8, dpadCx + apos[i][0] + 8.5f, dpadCy + apos[i][1] + 8, 5, accentStrong());
            icon(c, arrows[i], dpadCx + apos[i][0], dpadCy + apos[i][1], 13, pr ? 0xFFFFFFFF : textDim());
            hits.add(new Hit(dpadCx + apos[i][0] - 12, dpadCy + apos[i][1] - 12,
                    dpadCx + apos[i][0] + 12, dpadCy + apos[i][1] + 12, A_DPAD, i));
        }
        boolean okPr = dpadPressed == 4 && System.currentTimeMillis() - pressedAt < 320;
        p.setStyle(Paint.Style.FILL); p.setShader(null);
        p.setColor(okPr ? accentStrong() : chipBg());
        c.drawCircle(dpadCx, dpadCy, 13, p);
        p.setStyle(Paint.Style.STROKE); p.setColor(btnBorder()); p.setStrokeWidth(1);
        c.drawCircle(dpadCx, dpadCy, 13, p);
        text(c, "确定", dpadCx, dpadCy + 3, 8, okPr ? 0xFFFFFFFF : text(), true, Paint.Align.CENTER);
        hits.add(new Hit(dpadCx - 13, dpadCy - 13, dpadCx + 13, dpadCy + 13, A_DPAD, 4));
    }

    private void drawNavImg(Canvas c, Bitmap bmp, float cx, float cy, boolean active) {
        rf.set(cx - 11.5f, cy - 11.5f, cx + 11.5f, cy + 11.5f);
        p.setStyle(Paint.Style.FILL); p.setShader(null);
        p.setAlpha(235);
        if (!dark && !active) {
            // 白主题图标反色近黑蓝（--icon-filter 近似）
            p.setColorFilter(new android.graphics.PorterDuffColorFilter(0xFF1A2C47, android.graphics.PorterDuff.Mode.SRC_IN));
        }
        c.drawBitmap(bmp, null, rf, p);
        p.setColorFilter(null);
        p.setAlpha(255);
    }

    private void drawOutriggerKey(Canvas c, float cx, float cy, int leg, int fg) {
        // 48x36 网格
        c.save(); c.translate(cx - 16, cy - 12); c.scale(32f / 48f, 24f / 36f);
        p.setStyle(Paint.Style.STROKE); p.setShader(null); p.setColor(fg);
        p.setStrokeWidth(2.3f); p.setStrokeCap(Paint.Cap.ROUND);
        rf.set(9, 9, 39, 15); c.drawRoundRect(rf, 2, 2, p);
        c.drawCircle(16, 23, 3.4f, p);
        c.drawCircle(32, 23, 3.4f, p);
        path.reset();
        if (leg == 2) {
            path.moveTo(4, 12); path.lineTo(44, 12);
            path.moveTo(5, 12); path.lineTo(5, 28); path.moveTo(2, 28); path.lineTo(8, 28);
            path.moveTo(43, 12); path.lineTo(43, 28); path.moveTo(40, 28); path.lineTo(46, 28);
        } else if (leg == 1) {
            path.moveTo(10, 12); path.lineTo(38, 12);
            path.moveTo(11, 12); path.lineTo(11, 27); path.moveTo(8, 27); path.lineTo(14, 27);
            path.moveTo(37, 12); path.lineTo(37, 27); path.moveTo(34, 27); path.lineTo(40, 27);
        } else {
            path.moveTo(15, 15); path.lineTo(15, 20);
            path.moveTo(33, 15); path.lineTo(33, 20);
        }
        c.drawPath(path, p);
        c.restore();
    }

    private void drawHookKey(Canvas c, float cx, float cy, Data d, int fg) {
        // 大小钩: 大钩粗大带滑轮组, 小钩细小单钩, 一眼分清
        boolean jib = d.workArm.contains("°");
        p.setStyle(Paint.Style.STROKE); p.setShader(null); p.setColor(fg); p.setStrokeCap(Paint.Cap.ROUND);
        if (jib) {
            p.setStrokeWidth(2.5f);
            c.drawLine(cx, cy - 16, cx, cy - 4, p);
            c.drawArc(new android.graphics.RectF(cx - 6, cy - 4, cx + 6, cy + 10), 0, 270, false, p);
        } else {
            p.setStrokeWidth(5f);
            c.drawRect(cx - 9, cy - 16, cx + 9, cy - 6, p);
            c.drawLine(cx, cy - 6, cx, cy + 2, p);
            c.drawArc(new android.graphics.RectF(cx - 10, cy + 2, cx + 10, cy + 18), 0, 270, false, p);
        }
    }

    private void drawSectionKey(Canvas c, float cx, float cy, int fg) {
        // 大数字一眼分清五/六节, 数字下斜臂
        text(c, AppData.sectionArm == 1 ? "6" : AppData.sectionArm == 2 ? "?" : "5", cx, cy + 2, 30, fg, true, Paint.Align.CENTER);
        p.setStyle(Paint.Style.STROKE); p.setShader(null); p.setColor(fg); p.setStrokeWidth(4f); p.setStrokeCap(Paint.Cap.ROUND);
        c.drawLine(cx - 16, cy + 14, cx + 16, cy + 6, p);
    }
    private void drawReevingKey(Canvas c, float cx, float cy, int fg) {
        // 倍率: 上滑轮 + 多股钢绳 + 下钩
        p.setStyle(Paint.Style.STROKE); p.setShader(null); p.setColor(fg); p.setStrokeWidth(3f); p.setStrokeCap(Paint.Cap.ROUND);
        c.drawCircle(cx, cy - 12, 7, p);
        for (int k = -2; k <= 2; k++) c.drawLine(cx + k * 6, cy - 6, cx + k * 6, cy + 8, p);
        c.drawLine(cx - 14, cy + 8, cx + 14, cy + 8, p);
        c.drawArc(new android.graphics.RectF(cx - 6, cy + 8, cx + 6, cy + 18), 0, 180, false, p);
    }

    private void drawAlarmBanner(Canvas c, Data d, float mainY) {
        if (!d.faultVisible) return;
        float bw = Math.min(704, 1024 * 0.92f);
        float bx = (1024 - bw) / 2f, by = mainY + 5;
        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(0, by, 0, by + 38, 0xF0BE1818, 0xEBA01212, Shader.TileMode.CLAMP));
        rf.set(bx, by, bx + bw, by + 38);
        c.drawRoundRect(rf, 9, 9, p);
        p.setShader(null);
        strokeRoundRect(c, bx + 0.5f, by + 0.5f, bx + bw - 0.5f, by + 37.5f, 9, 0xE6FF7878, 1);
        if ((System.currentTimeMillis() / 500) % 2 == 0) {
            icon(c, "octagon", bx + 24, by + 19, 20, 0xFFFFE4E4);
        }
        String txt = d.faultText;
        float maxW = bw - 28 - 34 - (d.alarmCount > 1 ? 52 : 0);
        while (txt.length() > 1 && textW(txt, 14, true) > maxW) txt = txt.substring(0, txt.length() - 1);
        text(c, txt, bx + 42, by + 24, 14, 0xFFFFE4E4, true, Paint.Align.LEFT);
        if (d.alarmCount > 1) {
            String more = "+" + (d.alarmCount - 1) + " 条";
            float mw = textW(more, 10, true) + 12;
            roundRect(c, bx + bw - 14 - mw, by + 10, bx + bw - 14, by + 28, 9, 0xEBFFFFFF);
            text(c, more, bx + bw - 14 - mw / 2f, by + 23, 10, 0xFFB91C1C, true, Paint.Align.CENTER);
        }
        hits.add(new Hit(bx, by, bx + bw, by + 38, A_BANNER, 0));
    }

    private void drawAlarmFrame(Canvas c) {
        double phase = (System.currentTimeMillis() % 1500) / 1500.0;
        float alpha = 0.25f + 0.75f * (float) (0.5 - 0.5 * Math.cos(phase * 2 * Math.PI));
        p.setStyle(Paint.Style.STROKE); p.setShader(null);
        p.setColor(0xFFEF4444);
        p.setAlpha((int) (alpha * 242));
        p.setStrokeWidth(3);
        c.drawRect(1.5f, 1.5f, 1022.5f, 598.5f, p);
        p.setStrokeWidth(18);
        p.setAlpha((int) (alpha * 70));
        c.drawRect(9, 9, 1015, 591, p);
        p.setStrokeWidth(48);
        p.setAlpha((int) (alpha * 36));
        c.drawRect(24, 24, 1000, 576, p);
        p.setAlpha(255);
    }

    // 真实 AHD 画面容器定位到监控卡画面区（标签条下方），其余时间隐藏
    private void updateCamContainer(float sideX, float mainY, float sideW, float topH) {
        if (camContainer == null) return;
        if (camChannel >= 2) {
            if (camContainer.getVisibility() != View.GONE) camContainer.setVisibility(View.GONE);
            return;
        }
        float bodyY = mainY + 30, bodyH = topH - 30;
        float viewX = sideX + 10, viewY = bodyY + 2 + 28;
        float viewW = sideW - 20, viewH = bodyH - 2 - 8 - 6 - 24 - 28;
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                Math.round(viewW * scale), Math.round(viewH * scaleY));
        lp.leftMargin = Math.round(offX + viewX * scale);
        lp.topMargin = Math.round(offY + viewY * scaleY);
        camContainer.setLayoutParams(lp);
        if (camContainer.getVisibility() != View.VISIBLE) camContainer.setVisibility(View.VISIBLE);
    }

    // ---------- 交互 ----------
    private void clickLegacy(int id) {
        if (activity == null) return;
        // 直达MainActivity.onClick, 不走隐藏(GONE)控件的performClick
        if (activity instanceof com.hndl.ui.activity.MainActivity) {
            ((com.hndl.ui.activity.MainActivity) activity).handleHomeKey(id);
            return;
        }
        View v = activity.findViewById(id);
        if (v != null) v.performClick();
    }

    private void doKeyAction(int i) {
        pressedKey = i;
        pressedAt = System.currentTimeMillis();
        switch (i) {
            case 0: break; // 首页（当前页）
            case 1: clickLegacy(R.id.ll_state); break;        // 工况 -> 状态查询
            case 2: clickLegacy(R.id.ll_quick_view); break;   // 信息查看 -> 快捷查看
            case 3: clickLegacy(R.id.ll_section_arm); break;  // 虚拟墙 -> 臂节（安卓无虚拟墙页，暂挂此入口）
            case 4: clickLegacy(R.id.ll_set_up); break;       // 设置
            case 5: clickLegacy(R.id.ll_leg_state); break;    // 支腿
            case 6: clickLegacy(R.id.ll_work_arm); break;     // 钩/臂
            case 7: clickLegacy(R.id.ll_magnification); break;// 倍率
            case 8: topCard = 1; break;                       // 监控 -> 上卡监控显示
            case 9: clickLegacy(R.id.ll_voice); break;        // 静音
        }
        invalidate();
    }

    private void cycleTop(int step) { topCard = (topCard + step + 3) % 3; invalidate(); }
    private void cycleBottom(int step) { bottomCard = (bottomCard + step + 3) % 3; invalidate(); }

    public boolean onKeyDown(int keyCode) {
        pressedAt = System.currentTimeMillis();
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_UP: dpadPressed = 0; cycleTop(-1); return true;
            case KeyEvent.KEYCODE_DPAD_DOWN: dpadPressed = 1; cycleTop(1); return true;
            case KeyEvent.KEYCODE_DPAD_LEFT: dpadPressed = 2; cycleBottom(-1); return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT: dpadPressed = 3; cycleBottom(1); return true;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER: dpadPressed = 4; invalidate(); return true;
            case KeyEvent.KEYCODE_1: doKeyAction(0); return true;
            case KeyEvent.KEYCODE_2: doKeyAction(1); return true;
            case KeyEvent.KEYCODE_3: doKeyAction(2); return true;
            case KeyEvent.KEYCODE_4: doKeyAction(3); return true;
            case KeyEvent.KEYCODE_5: doKeyAction(4); return true;
            case KeyEvent.KEYCODE_6: doKeyAction(5); return true;
            case KeyEvent.KEYCODE_7: doKeyAction(6); return true;
            case KeyEvent.KEYCODE_8: doKeyAction(7); return true;
            case KeyEvent.KEYCODE_9: doKeyAction(8); return true;
            case KeyEvent.KEYCODE_0: doKeyAction(9); return true;
            case KeyEvent.KEYCODE_F1: doKeyAction(0); return true;
            case KeyEvent.KEYCODE_F2: doKeyAction(1); return true;
            case KeyEvent.KEYCODE_F3: doKeyAction(2); return true;
            case KeyEvent.KEYCODE_F4: doKeyAction(3); return true;
            case KeyEvent.KEYCODE_F5: doKeyAction(4); return true;
            case KeyEvent.KEYCODE_F6: doKeyAction(5); return true;
            case KeyEvent.KEYCODE_F7: doKeyAction(6); return true;
            case KeyEvent.KEYCODE_F8: doKeyAction(7); return true;
            case KeyEvent.KEYCODE_F9: doKeyAction(8); return true;
            case KeyEvent.KEYCODE_F10: doKeyAction(9); return true;
            default: return false;
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() != MotionEvent.ACTION_DOWN) return true;
        float dx = (e.getX() - offX) / scale;
        float dy = (e.getY() - offY) / scaleY;
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit hit = hits.get(i);
            if (hit.r.contains(dx, dy)) {
                pressedAt = System.currentTimeMillis();
                switch (hit.action) {
                    case A_THEME: dark = !dark; com.hndl.ui.utils.Theme.setDark(getContext(), dark); break;
                    case A_TOP_PREV: cycleTop(-1); break;
                    case A_TOP_NEXT: cycleTop(1); break;
                    case A_TOP_DOT: topCard = hit.arg; break;
                    case A_BOT_PREV: cycleBottom(-1); break;
                    case A_BOT_NEXT: cycleBottom(1); break;
                    case A_BOT_DOT: bottomCard = hit.arg; break;
                    case A_CAM_TAB: camChannel = hit.arg; break;
                    case A_QUICK: quickOn[hit.arg] = !quickOn[hit.arg]; break;
                    case A_FAN:
                        fanLevel = Math.max(0, Math.min(8, fanLevel + hit.arg));
                        quickOn[10] = fanLevel > 0;
                        break;
                    case A_KEY: doKeyAction(hit.arg); break;
                    case A_DPAD:
                        dpadPressed = hit.arg;
                        if (hit.arg == 0) cycleTop(-1);
                        else if (hit.arg == 1) cycleTop(1);
                        else if (hit.arg == 2) cycleBottom(-1);
                        else if (hit.arg == 3) cycleBottom(1);
                        break;
                    case A_BANNER: clickLegacy(R.id.ll_fault_alarm); break;
                }
                invalidate();
                return true;
            }
        }
        return true;
    }
}
