package com.hndl.ui.activity;

import android.Manifest;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.wifi.WifiConfiguration;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.widget.*;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.FragmentActivity;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.hndl.ui.server.PhoneExportServer;

import java.io.File;
import java.io.IOException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** A temporary download session. Never starts the legacy upload/import listener. */
public final class PhoneExportDialog extends DialogFragment {
    private final Handler ui = new Handler(Looper.getMainLooper());
    // Never cancel a pending server/hotspot callback: it must close a late resource.
    private final Handler timer = new Handler(Looper.getMainLooper());
    private WifiManager.LocalOnlyHotspotReservation hotspot;
    private PhoneExportServer server;
    private LinearLayout box;
    private int session;
    private boolean requesting;
    private final ActivityResultLauncher<String[]> permissions = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                if (!requesting || !isAdded()) return;
                requesting = false;
                if (permitted()) startHotspot();
                else options("权限未获准。可以先让屏幕连接手机热点，再选第二项。");
            });

    static void open(FragmentActivity owner, String file) {
        if (owner.getSupportFragmentManager().isStateSaved() ||
                owner.getSupportFragmentManager().findFragmentByTag("phone-export") != null) return;
        PhoneExportDialog dlg = new PhoneExportDialog();
        Bundle args = new Bundle();
        args.putString("file", file);
        dlg.setArguments(args);
        dlg.show(owner.getSupportFragmentManager(), "phone-export");
    }

    @Override public Dialog onCreateDialog(Bundle state) {
        ScrollView scroll = new ScrollView(requireContext());
        box = new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(24, 8, 24, 8);
        scroll.addView(box);
        options("");
        return new AlertDialog.Builder(requireContext()).setTitle("导出到手机 · 只读")
                .setView(scroll).setNegativeButton("关闭分享", null).create();
    }

    private void text(String value) {
        TextView t = new TextView(requireContext());
        t.setTextSize(16);
        t.setText(value);
        t.setTextIsSelectable(true);
        box.addView(t);
    }

    private void button(String label, Runnable action) {
        Button b = new Button(requireContext());
        b.setText(label);
        b.setAllCaps(false);
        b.setOnClickListener(v -> action.run());
        box.addView(b);
    }

    private void stopSharing() {
        ++session;
        requesting = false;
        timer.removeCallbacksAndMessages(null);
        if (server != null) { server.close(); server = null; }
        if (hotspot != null) { hotspot.close(); hotspot = null; }
    }

    @Override public void onStop() {
        stopSharing();
        super.onStop();
    }

    @Override public void onStart() {
        super.onStart();
        if (!requesting && server == null && hotspot == null) options("");
    }

    @Override public void onDismiss(android.content.DialogInterface dialog) {
        stopSharing();
        super.onDismiss(dialog);
    }

    private void options(String warning) {
        stopSharing();
        box.removeAllViews();
        if (!warning.isEmpty()) text(warning);
        String file = requireArguments().getString("file");
        String content = file != null ? file : "已保存的全部 CAN 报文（不含中断记录）";
        if (requireActivity() instanceof CalibActivity)
            content = "第 " + ((CalibActivity)requireActivity()).exportStage() + " 轮采集列表 CSV 和 " + content;
        text("将分享" + content + "。报文可能含密码，请只用可信热点。关闭窗口或 5 分钟后停止分享。");
        button("屏幕开热点 · 显示名称和密码", this::ask);
        button("屏幕已连接手机热点或同一 Wi-Fi", () -> connect(null, null, 0));
    }

    private String permission() {
        return Build.VERSION.SDK_INT >= 33 ? "android.permission.NEARBY_WIFI_DEVICES" :
                Manifest.permission.ACCESS_FINE_LOCATION;
    }

    private boolean permitted() {
        return requireContext().checkSelfPermission(permission()) == PackageManager.PERMISSION_GRANTED;
    }

    private void ask() {
        if (permitted()) { startHotspot(); return; }
        requesting = true;
        permissions.launch(Build.VERSION.SDK_INT >= 33 ? new String[]{permission()} :
                new String[]{Manifest.permission.ACCESS_COARSE_LOCATION, permission()});
    }

    @SuppressWarnings("deprecation")
    private void startHotspot() {
        if (hotspot != null) return;
        int id = ++session;
        box.removeAllViews();
        text("正在开启屏幕热点…");
        WifiManager wifi = (WifiManager)requireContext().getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        if (wifi == null) { options("系统没有 Wi-Fi 服务"); return; }
        timer.postDelayed(() -> { if (id == session && hotspot == null) options("开启超时，请改用手机热点"); }, 15000);
        try {
            wifi.startLocalOnlyHotspot(new WifiManager.LocalOnlyHotspotCallback() {
                @Override public void onStarted(WifiManager.LocalOnlyHotspotReservation r) {
                    if (id != session || !isAdded()) { r.close(); return; }
                    hotspot = r;
                    String name = null, pass = null;
                    // The vendor framework on our compile classpath predates SoftApConfiguration.
                    if (Build.VERSION.SDK_INT >= 30) try {
                        Object config = r.getClass().getMethod("getSoftApConfiguration").invoke(r);
                        if (config != null) {
                            name = (String)config.getClass().getMethod("getSsid").invoke(config);
                            pass = (String)config.getClass().getMethod("getPassphrase").invoke(config);
                        }
                    } catch (ReflectiveOperationException | RuntimeException ignored) { /* legacy below */ }
                    if (name == null || pass == null) try {
                        WifiConfiguration c = r.getWifiConfiguration();
                        if (c != null) { name = unquote(c.SSID); pass = unquote(c.preSharedKey); }
                    } catch (RuntimeException ignored) { /* report missing credentials below */ }
                    if (name == null || pass == null || name.isEmpty() || pass.isEmpty()) {
                        options("系统未提供完整的热点名称和密码，请改用手机热点");
                        return;
                    }
                    connect(name, pass, 0);
                }
                @Override public void onFailed(int reason) {
                    if (id == session) options("屏幕开热点失败（" + reason + "），请检查定位和 Wi-Fi 或改用手机热点");
                }
                @Override public void onStopped() {
                    if (id == session) options("热点已停止，下载地址已关闭");
                }
            }, ui);
        } catch (RuntimeException e) {
            options("屏幕无法开热点，请检查权限、定位开关或改用手机热点");
        }
    }

    private static String unquote(String s) {
        return s != null && s.length() >= 2 && s.startsWith("\"") && s.endsWith("\"")
                ? s.substring(1, s.length() - 1) : s;
    }

    private static Map<String, InetAddress> addresses() throws IOException {
        Map<String, InetAddress> result = new LinkedHashMap<>();
        for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
            String iface = ni.getName();
            if (!(iface.startsWith("ap") || iface.startsWith("swlan") || iface.startsWith("wlan")
                    || iface.startsWith("softap") || iface.startsWith("wifi") || iface.startsWith("br_"))) continue;
            for (InetAddress a : Collections.list(ni.getInetAddresses())) {
                if (a instanceof Inet4Address && a.isSiteLocalAddress())
                    result.put(iface + " · " + a.getHostAddress(), a);
            }
        }
        return result;
    }

    private void connect(String name, String pass, int retry) {
        int id = session;
        box.removeAllViews();
        text("正在获取屏幕 Wi-Fi 地址…");
        new Thread(() -> {
            try {
                Map<String, InetAddress> ips = addresses();
                ui.post(() -> {
                    if (session != id) return;
                    if (ips.isEmpty() && name != null && retry < 10) {
                        timer.postDelayed(() -> connect(name, pass, retry + 1), 500);
                    } else if (ips.isEmpty()) {
                        options("未获取 Wi-Fi 地址。请先让屏幕连接手机热点，再点第二项。");
                    } else if (ips.size() == 1) {
                        share(ips.values().iterator().next(), name, pass);
                    } else {
                        box.removeAllViews();
                        text(name == null ? "选择与手机相连的 Wi-Fi 地址" : "选择热点地址，优先选 ap 或 swlan");
                        for (Map.Entry<String, InetAddress> item : ips.entrySet())
                            button(item.getKey(), () -> share(item.getValue(), name, pass));
                    }
                });
            } catch (IOException | RuntimeException e) {
                ui.post(() -> { if (session == id) options("无法获取本机网络地址"); });
            }
        }, "phone-network").start();
    }

    private void share(InetAddress ip, String name, String pass) {
        int id = session;
        CalibActivity page = requireActivity() instanceof CalibActivity ? (CalibActivity)requireActivity() : null;
        int stage = page == null ? 0 : page.exportStage();
        String csv = page == null ? null : page.buildCsv();
        String file = requireArguments().getString("file");
        File dir = new File(requireContext().getNoBackupFilesDir(), "can-logs");
        box.removeAllViews();
        text("正在生成下载地址…");
        new Thread(() -> {
            try {
                PhoneExportServer opened = new PhoneExportServer(ip, dir, file, stage, csv);
                ui.post(() -> {
                    if (session != id) { opened.close(); return; }
                    server = opened;
                    box.removeAllViews();
                    LinearLayout row = new LinearLayout(requireContext());
                    box.addView(row);
                    if (name != null) {
                        qr(row, "WIFI:T:WPA;S:" + escape(name) + ";P:" + escape(pass) + ";;", "① 连接热点");
                    }
                    qr(row, opened.url(), "② 下载文件");
                    text("下载口令  " + PhoneExportServer.PIN + "    ·    5 分钟内有效");
                    text(name == null ? "请保持手机和屏幕在同一网络" :
                            "热点名称  " + name + "\n热点密码  " + pass);
                    text("手机浏览器打开，提示无互联网时保持连接\n" + opened.url());
                    timer.postDelayed(() -> options("分享已到期，原件仍在屏内"), 300000);
                });
            } catch (IOException | RuntimeException e) {
                ui.post(() -> { if (session == id) options("无法启动下载 · " + e.getMessage()); });
            }
        }, "phone-start").start();
    }

    private static String escape(String s) {
        return s.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,")
                .replace(":", "\\:").replace("\"", "\\\"");
    }

    private void qr(LinearLayout parent, String data, String label) {
        try {
            int size = Math.min(184, getResources().getDisplayMetrics().widthPixels / 4);
            BitMatrix matrix = new QRCodeWriter().encode(data, BarcodeFormat.QR_CODE, size, size);
            int[] pixels = new int[size * size];
            for (int i = 0; i < pixels.length; i++)
                pixels[i] = matrix.get(i % size, i / size) ? Color.BLACK : Color.WHITE;
            TextView t = new TextView(requireContext());
            t.setText(label);
            t.setGravity(Gravity.CENTER);
            t.setCompoundDrawablesWithIntrinsicBounds(null, new android.graphics.drawable.BitmapDrawable(
                    getResources(), Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)), null, null);
            parent.addView(t, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        } catch (Exception ignored) { /* Credentials and URL are also displayed as text. */ }
    }
}
