package com.hndl.ui.activity;
import com.hndl.ui.base.BaseActivity;
import com.hndl.ui.utils.MyUtils;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.view.View;
import android.widget.*;
import com.hndl.ui.AppData;
import com.hndl.ui.data.PersistentData;
import static com.hndl.ui.utils.MyUtils.constructSerialData;
/** 自标定采集表: 与JTC12吊载实验表同行序, 每行保存按钮, 存完自动下一行, 断电续采 */
public class CalibActivity extends BaseActivity {
    private String liveLen="",liveAng="",liveP1="",liveP2="",liveAw="",liveMw="",livePct="";
    private static int getInteger(byte b){ return b & 0xFF; }
    @Override public void initView() {}
    @Override public void initData() {}
    @Override public void getCanData_194(byte[] d){ liveLen=MyUtils.getOneDecimal(MyUtils.get16Data(d[2],d[3])*0.01)+""; }
    @Override public void getCanData_1A4(byte[] d){ liveAng=MyUtils.getOneDecimal(MyUtils.get16Data(d[2],d[3])*0.01)+""; }
    @Override public void getCanData_1B4(byte[] d){ liveP1=MyUtils.getOneDecimal((getInteger(d[2])+(getInteger(d[3])<<8))*0.01)+""; liveP2=MyUtils.getOneDecimal((getInteger(d[6])+(getInteger(d[7])<<8))*0.01)+""; }
    @Override public void getCanData_294(byte[] d){ liveMw=MyUtils.getOneDecimal(MyUtils.get16Data(d[0],d[1])*0.01)+""; liveAw=MyUtils.getOneDecimal(MyUtils.get16Data(d[2],d[3])*0.01)+""; livePct=MyUtils.getOneDecimal((getInteger(d[4])+(getInteger(d[5])<<8))*0.01)+""; }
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
    private TextView tvCount;
    private EditText etMeasAmp;
    private final TextView[] rowTv = new TextView[ROWS.length];
    private final Button[] rowBtn = new Button[ROWS.length];
    private final LinearLayout[] rowLayout = new LinearLayout[ROWS.length];
    private final EditText[] rowMeas = new EditText[ROWS.length];
    private int cur = 0;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        sp = getSharedPreferences("calib", MODE_PRIVATE);
        if (sp.getInt("fmt", 0) != 2) { sp.edit().clear().putInt("fmt", 2).apply(); }
        cur = sp.getInt("cur_row", 0);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL); root.setPadding(28,24,28,24);
        root.setBackgroundColor(Color.rgb(16,24,40));
        tvCount = new TextView(this); tvCount.setTextSize(26); tvCount.setTextColor(Color.rgb(255,196,0)); root.addView(tvCount);
        StructDiagramView diagram = new StructDiagramView(this);
        diagram.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 240));
        root.addView(diagram);
        TextView tvStruct = new TextView(this); tvStruct.setTextSize(17); tvStruct.setTextColor(Color.rgb(148,163,184));
        tvStruct.setText("结构参数(可手填, 自动保存):");
        root.addView(tvStruct);
        String[][] structDefs = {{"基本臂重t","4.809"},{"钩重t","0.2"},{"油缸活塞径cm","21"},{"油缸轴径cm","16"},
            {"油缸大腔cm²","346.36"},{"油缸小腔cm²","145.30"},{"油缸重t","0.381"},{"最大压力bar","270"},
            {"A基本臂长m","8.8"},{"B上-下铰X","4.9"},{"C下铰-油缸下铰X","1.8"},{"D上-下铰Y","0.385"},
            {"E下铰-油缸下铰Y","0.8"},{"F回转-下铰X","1.5"},{"G前滑轮Y","0.338"},{"H后滑轮X","0.012"},
            {"I臂端滑轮Y","0.194"},{"K臂端滑轮X","0.427"},{"L前后滑轮Y距","0.812"},{"M前滑轮径","0.29"},
            {"P下铰到地Y","2.73"},{"钢绳kg/m","0.6932"},{"主倍率","6"},{"副倍率","1"}};
        LinearLayout structRow = null;
        for (int si = 0; si < structDefs.length; si++) {
            if (si % 8 == 0) { structRow = new LinearLayout(this); structRow.setOrientation(LinearLayout.HORIZONTAL); root.addView(structRow); }
            final String key = "struct_" + structDefs[si][0];
            TextView lab = new TextView(this); lab.setText(structDefs[si][0]); lab.setTextSize(16); lab.setTextColor(Color.rgb(148,163,184));
            EditText et = new EditText(this); et.setTextSize(18); et.setTextColor(Color.WHITE);
            et.setText(sp.getString(key, structDefs[si][1]));
            et.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
            et.addTextChangedListener(new android.text.TextWatcher() {
                public void afterTextChanged(android.text.Editable e) { sp.edit().putString(key, e.toString()).apply(); }
                public void beforeTextChanged(CharSequence c, int a, int b, int d) {}
                public void onTextChanged(CharSequence c, int a, int b, int d) {}
            });
            LinearLayout cell = new LinearLayout(this); cell.setOrientation(LinearLayout.VERTICAL);
            cell.addView(lab); cell.addView(et);
            cell.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            structRow.addView(cell);
        }
        tvHead = new TextView(this); tvHead.setTextSize(21); tvHead.setTextColor(Color.WHITE); tvHead.setPadding(0,10,0,14); root.addView(tvHead);
        LinearLayout measRow = new LinearLayout(this); measRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView measLab = new TextView(this); measLab.setText("测量幅度(m)手填: "); measLab.setTextSize(20); measLab.setTextColor(Color.WHITE);
        etMeasAmp = new EditText(this); etMeasAmp.setTextSize(22); etMeasAmp.setTextColor(Color.WHITE);
        etMeasAmp.setHint("如 5.5"); etMeasAmp.setHintTextColor(Color.rgb(148,163,184));
        etMeasAmp.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        measRow.addView(measLab); measRow.addView(etMeasAmp); root.addView(measRow);
        LinearLayout ioRow = new LinearLayout(this); ioRow.setOrientation(LinearLayout.HORIZONTAL);
        Button btnExport = new Button(this); btnExport.setText("导出(二维码下载Excel)");
        btnExport.setOnClickListener(v -> exportData());
        Button btnImport = new Button(this); btnImport.setText("导入(选手机上的文件)");
        btnImport.setOnClickListener(v -> {
            android.content.Intent it = new android.content.Intent(android.content.Intent.ACTION_GET_CONTENT);
            it.setType("*/*"); startActivityForResult(it, 77);
        });
        ioRow.addView(btnExport); ioRow.addView(btnImport); root.addView(ioRow);
        TextView cols = new TextView(this); cols.setTextSize(17); cols.setTextColor(Color.rgb(148,163,184)); cols.setPadding(12,8,12,8);
        cols.setText("序号 臂节 臂长 角度 砝码 | 实时: 臂长 角度 P1 P2 实重 计算幅度 | 测量幅度手填 | 操作");
        root.addView(cols);
        LinearLayout rowsBox = new LinearLayout(this); rowsBox.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < ROWS.length; i++) {
            final int idx = i;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL); row.setPadding(16,14,16,14);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0,5,0,5); row.setLayoutParams(lp);
            TextView tv = new TextView(this); tv.setTextSize(20); tv.setTextColor(Color.rgb(226,232,240));
            tv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            Button btn = new Button(this); btn.setText("保存");
            btn.setTextColor(Color.rgb(16,24,40)); btn.setTextSize(18);
            GradientDrawable bg = new GradientDrawable(); bg.setColor(Color.rgb(255,196,0)); bg.setCornerRadius(12); btn.setBackground(bg);
            btn.setOnClickListener(v -> saveRow(idx));
            EditText meas = new EditText(this); meas.setTextSize(19); meas.setTextColor(Color.WHITE);
            meas.setHint("测量幅度"); meas.setHintTextColor(Color.rgb(148,163,184));
            meas.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
            meas.setLayoutParams(new LinearLayout.LayoutParams(190, LinearLayout.LayoutParams.WRAP_CONTENT));
            meas.setText(sp.getString("meas_" + idx, ""));
            rowMeas[i] = meas;
            row.addView(tv); row.addView(meas); row.addView(btn);
            row.setOnClickListener(v -> { cur = idx; sp.edit().putInt("cur_row", cur).apply(); refresh(); });
            rowTv[i] = tv; rowBtn[i] = btn; rowLayout[i] = row;
            rowsBox.addView(row);
        }
        Button btnReset = new Button(this); btnReset.setText("清空重采");
        btnReset.setOnClickListener(v -> { sp.edit().clear().apply(); cur = 0; refresh(); });
        rowsBox.addView(btnReset);
        sv = new ScrollView(this); sv.addView(rowsBox);
        sv.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(sv); setContentView(root);
        refresh();
        final Handler live = new Handler();
        live.post(new Runnable() { @Override public void run() {
            tvHead.setText("实时 臂长"+liveLen+"m 角度"+liveAng+"° P1大腔"+liveP1+"MPa P2小腔"+liveP2+"MPa\n实重"+liveAw+"t 额定"+liveMw+"t 力矩"+livePct+"% 幅度"+AppData.amplitudeValue+"m 高度"+AppData.heightValue+"m 臂节"+(AppData.sectionArm==1?"六节":"五节"));
            if (cur < ROWS.length) rowTv[cur].setText((cur+1)+"   "+(int)ROWS[cur][0]+"节  "+ROWS[cur][1]+"m  "+(int)ROWS[cur][2]+"°  "+ROWS[cur][3]+"t   实时 臂长"+liveLen+" 角度"+liveAng+" P1="+liveP1+" P2="+liveP2+" 实重"+liveAw+"t 幅度"+AppData.amplitudeValue+"m");
            live.postDelayed(this, 500);
        }});
        sv.post(() -> scrollToCur());
    }

    private String buildCsv() {
        StringBuilder sb = new StringBuilder();
        sb.append("\uFEFF序号,臂节,臂长,角度,砝码,采集数据,测量幅度\n");
        for (int i = 0; i < ROWS.length; i++) {
            sb.append(i+1).append(",").append((int)ROWS[i][0]).append(",").append(ROWS[i][1]).append(",")
              .append((int)ROWS[i][2]).append(",").append(ROWS[i][3]).append(",\"")
              .append(sp.getString("row_"+i,"")).append("\",").append(sp.getString("meas_"+i,"")).append("\n");
        }
        for (String k : sp.getAll().keySet()) if (k.startsWith("struct_"))
            sb.append("STRUCT,").append(k).append(",").append(sp.getString(k,"")).append("\n");
        return sb.toString();
    }
    private void exportData() {
        final String csv = buildCsv();
        new Thread(() -> {
            try {
                java.net.ServerSocket ss = new java.net.ServerSocket(18080);
                String ip = "127.0.0.1";
                java.util.Enumeration<java.net.NetworkInterface> en = java.net.NetworkInterface.getNetworkInterfaces();
                while (en.hasMoreElements()) {
                    java.util.Enumeration<java.net.InetAddress> addrs = en.nextElement().getInetAddresses();
                    while (addrs.hasMoreElements()) { java.net.InetAddress a = addrs.nextElement();
                        if (!a.isLoopbackAddress() && a instanceof java.net.Inet4Address) ip = a.getHostAddress(); }
                }
                final String url = "http://" + ip + ":18080/calib.csv";
                runOnUiThread(() -> showQr(url));
                while (true) {
                    java.net.Socket sock = ss.accept();
                    byte[] body = csv.getBytes("UTF-8");
                    java.io.OutputStream out = sock.getOutputStream();
                    out.write(("HTTP/1.1 200 OK\r\nContent-Type: text/csv; charset=utf-8\r\nContent-Disposition: attachment; filename=calib.csv\r\nContent-Length: " + body.length + "\r\n\r\n").getBytes());
                    out.write(body); out.flush(); sock.close();
                }
            } catch (Exception e) { runOnUiThread(() -> tvCount.setText("导出失败: " + e.getMessage())); }
        }).start();
    }
    private void showQr(String url) {
        try {
            com.google.zxing.common.BitMatrix m = new com.google.zxing.qrcode.QRCodeWriter()
                .encode(url, com.google.zxing.BarcodeFormat.QR_CODE, 520, 520);
            android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(520, 520, android.graphics.Bitmap.Config.RGB_565);
            for (int x = 0; x < 520; x++) for (int y = 0; y < 520; y++)
                bmp.setPixel(x, y, m.get(x, y) ? Color.BLACK : Color.WHITE);
            ImageView iv = new ImageView(this); iv.setImageBitmap(bmp);
            new android.app.AlertDialog.Builder(this).setTitle("手机连同一热点扫码下载\n" + url).setView(iv)
                .setPositiveButton("关闭", null).show();
        } catch (Exception e) { tvCount.setText("二维码生成失败 " + url); }
    }
    @Override protected void onActivityResult(int req, int res, android.content.Intent data) {
        super.onActivityResult(req, res, data);
        if (req != 77 || res != RESULT_OK || data == null) return;
        new Thread(() -> {
            try {
                java.io.BufferedReader br = new java.io.BufferedReader(new java.io.InputStreamReader(
                    getContentResolver().openInputStream(data.getData()), "UTF-8"));
                String line; int n = 0;
                while ((line = br.readLine()) != null) {
                    if (line.startsWith("STRUCT,")) {
                        String[] f = line.split(",", 3);
                        if (f.length == 3) sp.edit().putString(f[1], f[2]).apply();
                    } else {
                        String[] f = line.split(",", 7);
                        try { int idx = Integer.parseInt(f[0].trim()) - 1;
                            if (idx >= 0 && idx < ROWS.length && f.length >= 7) {
                                sp.edit().putString("row_"+idx, f[5].replace("\"","")).putString("meas_"+idx, f[6]).apply(); n++;
                            } } catch (Exception ignored) {}
                    }
                }
                final int cnt = n;
                runOnUiThread(() -> { refresh(); tvCount.setText("导入完成 " + cnt + " 行, 重进本页刷新结构参数"); });
            } catch (Exception e) { runOnUiThread(() -> tvCount.setText("导入失败: " + e.getMessage())); }
        }).start();
    }
    private void saveRow(int idx) {
        String val = "臂长"+liveLen+"m 角度"+liveAng+"° P1="+liveP1+" P2="+liveP2+" 实重"+liveAw+"t 额定"+liveMw+"t 力矩"+livePct+"% 计算幅度"+AppData.amplitudeValue+"m 测量幅度"+rowMeas[idx].getText().toString()+"m 高度"+AppData.heightValue+"m";
        sp.edit().putString("meas_" + idx, rowMeas[idx].getText().toString()).putString("row_" + idx, val).putInt("cur_row", idx + 1).apply();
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
        LinearLayout rowsBox = new LinearLayout(this); rowsBox.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < ROWS.length; i++) {
            String saved = sp.getString("row_" + i, null);
            if (saved != null) done++;
            float[] r = ROWS[i];
            rowTv[i].setText((i + 1) + "   " + (int)r[0] + "节  " + r[1] + "m  " + (int)r[2] + "°  " + r[3] + "t   "
                + (saved == null ? (i == cur ? "← 当前行, 摆到姿态停稳后点保存" : "") : "已存 " + saved));
            GradientDrawable card = new GradientDrawable(); card.setCornerRadius(16);
            card.setColor(i == cur ? Color.rgb(51,65,85) : Color.rgb(30,41,59));
            if (i == cur) card.setStroke(3, Color.rgb(255,196,0));
            rowLayout[i].setBackground(card);
            rowBtn[i].setText(saved == null ? "保存" : "修改");
        }
        tvCount.setText("自标定采集表  已存 " + done + "/" + ROWS.length
            + (cur < ROWS.length ? "  当前第" + (cur + 1) + "行" : "  全部录完"));
    }

    static class StructDiagramView extends View {
        StructDiagramView(Context c) { super(c); }
        @Override protected void onDraw(Canvas cv) {
            super.onDraw(cv);
            Paint p = new Paint(); p.setAntiAlias(true); p.setStrokeWidth(5);
            float w = getWidth(), h = getHeight();
            float ox = w*0.30f, oy = h*0.82f;           // 回转中心/地面
            float bx = ox+70, by = oy-120;              // 下铰点
            float tx = w*0.88f, ty = h*0.12f;           // 臂端滑轮
            p.setColor(Color.rgb(148,163,184));
            cv.drawLine(30, oy, w-30, oy, p);           // 地面
            cv.drawLine(ox, oy, ox, oy-70, p);          // 回转台
            p.setColor(Color.rgb(255,196,0));
            cv.drawLine(bx, by, tx, ty, p);             // 主臂
            cv.drawLine(bx, by-18, tx, ty+14, p);
            p.setColor(Color.WHITE);
            cv.drawLine(bx+210, by+70, bx+330, by-150, p); // 变幅油缸
            cv.drawLine(tx, ty, tx, ty+150, p);         // 吊绳
            cv.drawCircle(tx, ty, 16, p);               // 臂端滑轮
            cv.drawCircle(bx, by, 10, p);
            p.setTextSize(30); p.setColor(Color.rgb(255,196,0));
            cv.drawText("P", bx-45, (by+oy)/2, p);
            cv.drawText("F", (ox+bx)/2-10, oy-85, p);
            cv.drawText("B/C/D/E 铰点区", bx+20, by+45, p);
            cv.drawText("变幅油缸", bx+250, by-60, p);
            cv.drawText("A 基本臂", (bx+tx)/2, (by+ty)/2-25, p);
            cv.drawText("G/I/K 臂端滑轮", tx-230, ty-25, p);
            cv.drawText("钩", tx+18, ty+150, p);
            cv.drawText("回转中心", ox-55, oy+38, p);
        }
    }
}
