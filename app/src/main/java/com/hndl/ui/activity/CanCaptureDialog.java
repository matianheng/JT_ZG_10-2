package com.hndl.ui.activity;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.format.Formatter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.FragmentActivity;
import androidx.fragment.app.FragmentManager;

import com.hndl.ui.AppData;
import com.hndl.ui.server.CanRecorder;
import com.hndl.ui.utils.Theme;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.Collections;

/** Controls the app-wide recorder without replacing the current screen's CAN listener. */
public final class CanCaptureDialog extends DialogFragment {
    private static final String TAG = "can-capture";
    private final CanRecorder recorder = AppData.canSerialManager.recorder;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private TextView status;
    private AlertDialog menu;
    private CanRecorder.Phase shown;
    private String exporting;
    private File directory;

    static void open(FragmentActivity owner) {
        FragmentManager fm = owner.getSupportFragmentManager();
        if (!fm.isStateSaved() && fm.findFragmentByTag(TAG) == null) {
            new CanCaptureDialog().showNow(fm, TAG);
        }
    }

    @Override public Dialog onCreateDialog(Bundle saved) {
        Context context = requireContext();
        directory = new File(context.getNoBackupFilesDir(), "can-logs");
        if (saved != null) exporting = saved.getString("exporting");
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (context.getResources().getDisplayMetrics().density * 16);
        box.setPadding(pad, pad, pad, pad);
        box.setBackgroundColor(Theme.panel(context));
        status = new TextView(context);
        status.setTextSize(17);
        status.setTextColor(Theme.text(context));
        box.addView(status);
        TextView tip = new TextView(context);
        tip.setPadding(0, pad / 2, 0, 0);
        tip.setTextColor(Theme.dim(context));
        tip.setTextSize(14);
        tip.setText("切换页面继续采集，断电前请停止并等待保存。\n"
                + "记录接收帧和已入队的发送帧，约 64 MiB 自动停止。\n"
                + "报文可能包含密码或标定参数，请谨慎导出。");
        box.addView(tip);
        ScrollView scroll = new ScrollView(context);
        scroll.addView(box);
        return new AlertDialog.Builder(context).setTitle("CAN 报文采集  ·  ASC")
                .setView(scroll).setPositiveButton("开始采集", null)
                .setNeutralButton("记录与导出", null).setNegativeButton("关闭", null).create();
    }

    @Override public void onStart() {
        super.onStart();
        AlertDialog dialog = (AlertDialog) requireDialog();
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> history());
        shown = null;
        refresh.run();
    }

    private final Runnable refresh = new Runnable() {
        @Override public void run() {
            AlertDialog dialog = (AlertDialog) getDialog();
            if (dialog == null) return;
            CanRecorder.Phase phase = recorder.phase();
            Button toggle = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            if (shown != phase && !toggle.isPressed()) {
                shown = phase;
                boolean idle = phase == CanRecorder.Phase.IDLE;
                toggle.setEnabled(idle || phase == CanRecorder.Phase.RECORDING);
                toggle.setText(idle ? "开始采集" : phase == CanRecorder.Phase.SAVING ? "保存中" : "停止并保存");
                toggle.setOnClickListener(v -> {
                    // If auto-stop occurred during a tap, Stop must not start another file.
                    if (idle) recorder.start(directory); else recorder.stop();
                    ui.removeCallbacks(this);
                    run();
                });
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(idle);
                dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setText(idle ? "关闭" : "返回");
            }
            String text = recorder.status();
            if (!text.contentEquals(status.getText())) status.setText(text);
            ui.postDelayed(this, 500);
        }
    };

    @Override public void onStop() {
        ui.removeCallbacks(refresh);
        super.onStop();
    }

    @Override public void onDestroyView() {
        if (menu != null) menu.dismiss();
        super.onDestroyView();
    }

    @Override public void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("exporting", exporting);
    }

    private void history() {
        Context context = requireContext().getApplicationContext();
        new Thread(() -> {
            File[] files = directory.listFiles((dir, name) ->
                    name.startsWith("CAN_") && (name.endsWith(".asc") || name.endsWith(".asc.part")));
            if (files == null || files.length == 0) {
                toast(context, "暂无采集记录");
                return;
            }
            Arrays.sort(files, Collections.reverseOrder());
            String[] labels = new String[files.length];
            for (int i = 0; i < files.length; i++) {
                File file = files[i];
                labels[i] = nameForExport(file) + "   " + Formatter.formatShortFileSize(context, file.length());
            }
            ui.post(() -> {
                if (!isResumed() || recorder.phase() != CanRecorder.Phase.IDLE) return;
                menu = new AlertDialog.Builder(requireContext()).setTitle("选择报文记录")
                        .setItems(labels, (dialog, i) -> select(files[i])).setNegativeButton("取消", null).show();
            });
        }, "can-history").start();
    }

    private static String nameForExport(File file) {
        return file.getName().replace(".asc.part", "_partial.asc");
    }

    private void select(File file) {
        boolean partial = file.getName().endsWith(".part");
        menu = new AlertDialog.Builder(requireContext())
                .setTitle(nameForExport(file) + (partial ? "\n中断记录，可能不完整" : ""))
                .setItems(new String[]{"热点导出到手机", "导出到文件夹或 U 盘", "删除屏内记录…"}, (d, item) -> {
                    if (item == 0) PhoneExportDialog.open(requireActivity(), file.getName());
                    else if (item == 1) chooseDestination(file);
                    else confirmDelete(file);
                }).setNegativeButton("取消", null).show();
    }

    private void confirmDelete(File file) {
        menu = new AlertDialog.Builder(requireContext()).setTitle("删除这份屏内记录？")
                .setMessage(nameForExport(file) + "\n删除后无法恢复。")
                .setNegativeButton("取消", null)
                .setPositiveButton("确认删除", (d, w) -> {
                    if (recorder.phase() == CanRecorder.Phase.IDLE) {
                        toast(requireContext(), file.delete() ? "已删除" : "删除失败");
                    }
                }).show();
    }

    private void chooseDestination(File file) {
        exporting = file.getName();
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("application/octet-stream").putExtra(Intent.EXTRA_TITLE, nameForExport(file));
        try {
            save.launch(intent);
        } catch (ActivityNotFoundException | SecurityException e) {
            exporting = null;
            toast(requireContext(), "系统无法选择保存位置，记录仍保留在屏内");
        }
    }

    private final ActivityResultLauncher<Intent> save = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                String source = exporting;
                exporting = null;
                if (result.getResultCode() != Activity.RESULT_OK) return;
                Context context = requireContext().getApplicationContext();
                Uri uri = result.getData() == null ? null : result.getData().getData();
                if (source == null || uri == null || !"content".equals(uri.getScheme())) {
                    toast(context, "导出失败，未获得保存位置");
                    return;
                }
                File file = new File(directory, source);
                new Thread(() -> copy(context, file, uri), "can-export").start();
            });

    private static void copy(Context context, File file, Uri uri) {
        try (FileInputStream in = new FileInputStream(file);
             OutputStream out = context.getContentResolver().openOutputStream(uri, "wt")) {
            if (out == null) throw new IOException("无法打开文件");
            byte[] buf = new byte[32768];
            int n;
            while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
        } catch (IOException | RuntimeException e) {
            toast(context, "导出失败，屏内原件已保留 · " + e.getMessage());
            return;
        }
        toast(context, "报文已导出");
    }

    private static void toast(Context context, String text) {
        new Handler(Looper.getMainLooper()).post(() -> Toast.makeText(context, text, Toast.LENGTH_LONG).show());
    }
}
