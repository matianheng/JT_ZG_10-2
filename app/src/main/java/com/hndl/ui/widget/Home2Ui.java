package com.hndl.ui.widget;

import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import com.hndl.ui.AppData;
import com.hndl.ui.R;

/**
 * 首页改版（feature/home-redesign）UI 驱动：只管界面层，不碰报文/数据。
 * 1) 右侧双卡切换：上卡 载荷信息/监控显示/警报图标（↑↓ 或点箭头），
 *    下卡 实时状态/下车信息/快捷按键（←→ 或点箭头）；
 * 2) 黑白双主题切换（按布局 tag 批量换色，默认暗色）；
 * 3) 危险报警全屏红框：读 AppData.isOverload / isFaultAlarm 显示/隐藏；
 * 4) 快捷按键与底栏新增键转发到原按键的 performClick，业务逻辑零复制。
 * 数据刷新仍由 MainActivity 原有 CAN 回调写各 TextView，本类不写任何数据控件。
 */
public class Home2Ui {

    private final Activity activity;
    private final View[] topPages;
    private final View[] bottomPages;
    private final TextView topTitle;
    private final TextView topDots;
    private final TextView bottomTitle;
    private final TextView bottomDots;
    private final TextView btnTheme;
    private final View alarmFrame;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private static final String[] TOP_TITLES = {"载荷信息", "监控显示", "警报图标"};
    private static final String[] BOTTOM_TITLES = {"实时状态", "下车信息", "快捷按键"};
    private int topIndex = 0;
    private int bottomIndex = 0;
    private boolean lightTheme = false;

    private Home2Ui(Activity activity) {
        this.activity = activity;
        topPages = new View[]{
                activity.findViewById(R.id.page_top_load),
                activity.findViewById(R.id.page_top_monitor),
                activity.findViewById(R.id.page_top_alarm)};
        bottomPages = new View[]{
                activity.findViewById(R.id.page_bottom_status),
                activity.findViewById(R.id.page_bottom_chassis),
                activity.findViewById(R.id.page_bottom_quick)};
        topTitle = activity.findViewById(R.id.card_top_title);
        topDots = activity.findViewById(R.id.card_top_dots);
        bottomTitle = activity.findViewById(R.id.card_bottom_title);
        bottomDots = activity.findViewById(R.id.card_bottom_dots);
        btnTheme = activity.findViewById(R.id.btn_theme);
        alarmFrame = activity.findViewById(R.id.home2_alarm_frame);
    }

    /** MainActivity.initView() 之后调用一次即可。 */
    public static Home2Ui init(Activity activity) {
        Home2Ui ui = new Home2Ui(activity);
        ui.bind();
        return ui;
    }

    private void bind() {
        activity.findViewById(R.id.card_top_prev).setOnClickListener(v -> switchTop(-1));
        activity.findViewById(R.id.card_top_next).setOnClickListener(v -> switchTop(1));
        activity.findViewById(R.id.card_bottom_prev).setOnClickListener(v -> switchBottom(-1));
        activity.findViewById(R.id.card_bottom_next).setOnClickListener(v -> switchBottom(1));
        btnTheme.setOnClickListener(v -> toggleTheme());

        // 快捷按键：转发到底栏原按键，复用原 onClick 业务逻辑
        forward(R.id.qk_leg, R.id.ll_leg_state);
        forward(R.id.qk_section, R.id.ll_section_arm);
        forward(R.id.qk_work_arm, R.id.ll_work_arm);
        forward(R.id.qk_magnification, R.id.ll_magnification);
        forward(R.id.qk_quick_view, R.id.ll_quick_view);
        forward(R.id.qk_voice, R.id.ll_voice);
        forward(R.id.qk_state, R.id.ll_state);
        forward(R.id.qk_set_up, R.id.ll_set_up);
        forward(R.id.qk_fault, R.id.ll_fault_alarm);
        // 底栏新增键：监控转发到摄像头画面点击（进 AhdMonitorActivity）；主页为当前页，无动作
        forward(R.id.key_monitor, R.id.container1_0);

        showPage(topPages, topIndex, topTitle, topDots, TOP_TITLES);
        showPage(bottomPages, bottomIndex, bottomTitle, bottomDots, BOTTOM_TITLES);
        handler.post(alarmFrameTask);
    }

    private void forward(int fromId, int toId) {
        View from = activity.findViewById(fromId);
        final View to = activity.findViewById(toId);
        if (from != null && to != null) {
            from.setOnClickListener(v -> to.performClick());
        }
    }

    /** 物理方向键切卡：↑↓ 切上卡，←→ 切下卡。MainActivity.onKeyDown 转发到这里。 */
    public boolean onKeyDown(int keyCode) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_UP:
                switchTop(-1);
                return true;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                switchTop(1);
                return true;
            case KeyEvent.KEYCODE_DPAD_LEFT:
                switchBottom(-1);
                return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                switchBottom(1);
                return true;
            default:
                return false;
        }
    }

    private void switchTop(int delta) {
        topIndex = (topIndex + delta + topPages.length) % topPages.length;
        showPage(topPages, topIndex, topTitle, topDots, TOP_TITLES);
    }

    private void switchBottom(int delta) {
        bottomIndex = (bottomIndex + delta + bottomPages.length) % bottomPages.length;
        showPage(bottomPages, bottomIndex, bottomTitle, bottomDots, BOTTOM_TITLES);
    }

    private void showPage(View[] pages, int index, TextView title, TextView dots, String[] titles) {
        for (int i = 0; i < pages.length; i++) {
            if (pages[i] != null) {
                pages[i].setVisibility(i == index ? View.VISIBLE : View.GONE);
            }
        }
        if (title != null) {
            title.setText(titles[index]);
        }
        if (dots != null) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < pages.length; i++) {
                if (i > 0) sb.append(' ');
                sb.append(i == index ? '●' : '○');
            }
            dots.setText(sb.toString());
        }
    }

    // 危险报警红框：只读 AppData 状态位，不写数据
    private final Runnable alarmFrameTask = new Runnable() {
        @Override
        public void run() {
            if (alarmFrame != null) {
                boolean danger = AppData.isOverload || AppData.isFaultAlarm;
                alarmFrame.setVisibility(danger ? View.VISIBLE : View.GONE);
            }
            handler.postDelayed(this, 500);
        }
    };

    // ===== 黑白双主题：按布局 tag 批量换色（配色取自 Vue theme.css） =====
    private void toggleTheme() {
        lightTheme = !lightTheme;
        btnTheme.setText(lightTheme ? "夜间" : "白天");
        View root = activity.findViewById(R.id.home2_root);
        if (root != null) {
            applyTheme(root);
        }
    }

    private void applyTheme(View view) {
        Object tag = view.getTag();
        if (tag instanceof String) {
            switch ((String) tag) {
                case "h2bg":
                    view.setBackground(gradient(
                            lightTheme ? 0xFFFFFFFF : 0xFF06264F,
                            lightTheme ? 0xFFDDE7F1 : 0xFF020A18, 0));
                    break;
                case "h2panel":
                    view.setBackground(rounded(
                            lightTheme ? 0xEBFFFFFF : 0xB807203F,
                            lightTheme ? 0x4796B4D7 : 0x212684FF, 10));
                    break;
                case "h2chip":
                    view.setBackground(rounded(
                            lightTheme ? 0xFFE9F1FA : 0xD9082852,
                            lightTheme ? 0x66A9C6E8 : 0x1F2684FF, 8));
                    break;
                case "h2btn":
                    view.setBackground(gradient(
                            lightTheme ? 0xFFFFFFFF : 0xE60A3469,
                            lightTheme ? 0xFFE9F1FA : 0xE6051C3A, 10));
                    break;
                case "h2text":
                    if (view instanceof TextView) {
                        ((TextView) view).setTextColor(lightTheme ? 0xFF1A2433 : 0xFFEAF4FF);
                    }
                    break;
                case "h2dim":
                    if (view instanceof TextView) {
                        ((TextView) view).setTextColor(lightTheme ? 0xFF5A6B80 : 0xFF9DB9D9);
                    }
                    break;
                case "h2value":
                    if (view instanceof TextView) {
                        ((TextView) view).setTextColor(lightTheme ? 0xFF12233A : 0xFFFFFFFF);
                    }
                    break;
                case "h2accent":
                    if (view instanceof TextView) {
                        ((TextView) view).setTextColor(lightTheme ? 0xFF1F6FEB : 0xFF22B8FF);
                    }
                    break;
                default:
                    break;
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                applyTheme(group.getChildAt(i));
            }
        }
    }

    private GradientDrawable rounded(int fill, int stroke, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(fill);
        d.setCornerRadius(dp(radiusDp));
        d.setStroke(Math.max(1, dp(1)), stroke);
        return d;
    }

    private GradientDrawable gradient(int start, int end, int radiusDp) {
        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM, new int[]{start, end});
        d.setShape(GradientDrawable.RECTANGLE);
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    private int dp(int value) {
        float density = activity.getResources().getDisplayMetrics().density;
        return Math.round(value * density);
    }
}
