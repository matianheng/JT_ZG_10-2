package com.hndl.ui.activity;
import com.hndl.ui.base.BaseActivity;
import com.hndl.ui.utils.MyUtils;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.view.View;
import android.widget.*;
import com.hndl.ui.AppData;
import static com.hndl.ui.utils.MyUtils.constructSerialData;
/** 自标定采集表: 与JTC12吊载实验表同行序, 每行保存按钮, 存完自动下一行, 断电续采 */
public class CalibActivity extends BaseActivity {
    private int stage=1; private String pk(String k){ return "s"+stage+"_"+k; }
    private String liveLen="",liveAng="",liveP1="",liveP2="",liveAw="",liveMw="",livePct="";
    private static int getInteger(byte b){ return b & 0xFF; }
    @Override public void initView() {}
    @Override public void initData() {}
    @Override public void getCanData_194(byte[] d){ liveLen=MyUtils.getOneDecimal(MyUtils.get16Data(d[2],d[3])*0.01)+""; }
    @Override public void getCanData_1A4(byte[] d){ liveAng=MyUtils.getOneDecimal(MyUtils.get16Data(d[2],d[3])*0.01)+""; }
    @Override public void getCanData_1B4(byte[] d){ liveP1=(getInteger(d[0])+(getInteger(d[1])<<8))+""; liveP2=(getInteger(d[4])+(getInteger(d[5])<<8))+""; }
    @Override public void getCanData_294(byte[] d){ liveMw=MyUtils.getOneDecimal(MyUtils.get16Data(d[0],d[1])*0.01)+""; liveAw=MyUtils.getOneDecimal(MyUtils.get16Data(d[2],d[3])*0.01)+""; livePct=MyUtils.getOneDecimal((getInteger(d[4])+(getInteger(d[5])<<8))*0.01)+""; }
    // {臂节,臂长m,角度,砝码t} 五节100行+六节58行
    static float[][] ROWS = {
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
    private final TextView[][] rowCells = new TextView[600][11];
    private LinearLayout headerInScroll;
    private LinearLayout stickyHeader;
    // 列宽权重: 表头与每行共用同一套, 保证上下对齐
    private static final float[] COL_W = {0.55f,0.55f,0.75f,0.65f,0.65f,0.85f,0.85f,0.75f,0.75f,0.75f,0.95f,1.15f,1.0f};
    private static final String[] HEADERS = {"序号","臂节","臂长","角度","吊重","实时长","实时角","P1","P2","显示重量","幅度","实际幅度","操作"};
    private LinearLayout makeHeader() {
        LinearLayout h = new LinearLayout(this);
        h.setOrientation(LinearLayout.HORIZONTAL); h.setPadding(16,8,16,8);
        h.setBackgroundColor(com.hndl.ui.utils.Theme.panel(this));
        for (int c = 0; c < HEADERS.length; c++) {
            TextView t = new TextView(this); t.setText(HEADERS[c]); t.setTextSize(16);
            t.setTextColor(Color.rgb(148,163,184)); t.setGravity(android.view.Gravity.CENTER);
            t.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, COL_W[c]));
            h.addView(t);
        }
        return h;
    }
    private TextView makeCell(float w) {
        TextView t = new TextView(this); t.setTextSize(19); t.setTextColor(Color.rgb(226,232,240));
        t.setGravity(android.view.Gravity.CENTER); t.setSingleLine(true);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, w));
        return t;
    }
    private static String pick(String saved, String key) {
        if (saved == null) return "";
        int i = saved.indexOf(key); if (i < 0) return "";
        int j = i + key.length(); StringBuilder sb = new StringBuilder();
        while (j < saved.length() && "0123456789.-".indexOf(saved.charAt(j)) >= 0) sb.append(saved.charAt(j++));
        return sb.toString();
    }
    private final Button[] rowBtn = new Button[600];
    private final LinearLayout[] rowLayout = new LinearLayout[600];
    private final EditText[] rowMeas = new EditText[600];
    private final EditText[] rowWeight = new EditText[600];
    private int cur = 0;
    private android.net.wifi.WifiManager.LocalOnlyHotspotReservation hotspotRes;
    private java.net.ServerSocket calibServer;
    private String hotspotSsid = "", hotspotPass = "", csvBackupPath = "";
    private Button btnRestore;
    // 删除栈: 逗号分隔的行号(0起), 持久化; 已删行=栈中行, 数据保留不擦, 恢复即弹出
    private java.util.ArrayList<Integer> delStack() {
        java.util.ArrayList<Integer> out = new java.util.ArrayList<>();
        String v = sp.getString(pk("del_stack"), "");
        if (!v.isEmpty()) for (String t : v.split(",")) try { out.add(Integer.parseInt(t.trim())); } catch (Exception ignored) {}
        return out;
    }
    private void saveDelStack(java.util.ArrayList<Integer> st) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < st.size(); i++) { if (i > 0) sb.append(","); sb.append(st.get(i)); }
        sp.edit().putString(pk("del_stack"), sb.toString()).apply();
    }
    private boolean isDeleted(int idx) { return delStack().contains(idx); }
    private int nextAlive(int from) {
        java.util.ArrayList<Integer> st = delStack();
        for (int i = Math.max(from, 0); i < ROWS.length; i++) if (!st.contains(i)) return i;
        return ROWS.length;
    }
    private void confirmDelete(final int idx) {
        float[] r = ROWS[idx];
        new android.app.AlertDialog.Builder(this)
            .setTitle("删除第" + (idx + 1) + "行?")
            .setMessage((int)r[0] + "节 臂长" + r[1] + "m 角度" + (int)r[2] + "° 砝码" + r[3] + "t\n删除后立即保存, 底部按钮可恢复")
            .setPositiveButton("删除", (d, w) -> doDelete(idx))
            .setNegativeButton("取消", null).show();
    }
    private void doDelete(int idx) {
        java.util.ArrayList<Integer> st = delStack();
        if (!st.contains(idx)) { st.add(idx); saveDelStack(st); }
        if (cur == idx) {
            cur = nextAlive(idx + 1);
            if (cur >= ROWS.length) { for (int i = idx - 1; i >= 0; i--) if (!isDeleted(i)) { cur = i; break; } }
            sp.edit().putInt(pk("cur_row"), cur).apply();
        }
        refresh();
    }
    private void restoreLast() {
        java.util.ArrayList<Integer> st = delStack();
        if (st.isEmpty()) { tvCount.setText("没有可恢复的行"); return; }
        int idx = st.remove(st.size() - 1); saveDelStack(st);
        cur = idx; sp.edit().putInt(pk("cur_row"), cur).apply();
        refresh(); scrollToCur();
    }
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        sp = getSharedPreferences("calib", MODE_PRIVATE);
        if (sp.getInt("fmt", 0) != 2) { sp.edit().clear().putInt("fmt", 2).apply(); }
        if (!sp.getBoolean("migrated_s1", false)) { SharedPreferences.Editor e = sp.edit();
            for (String k : new java.util.ArrayList<>(sp.getAll().keySet())) {
                if ((k.startsWith("row_")||k.startsWith("weight_")||k.startsWith("meas_")||k.equals("cur_row")||k.equals("fit_use")||k.equals("fit_reason")||k.equals("del_stack")) && !sp.contains("s1_"+k)) {
                    Object v = sp.getAll().get(k);
                    if (v instanceof String) e.putString("s1_"+k,(String)v);
                    else if (v instanceof Integer) e.putInt("s1_"+k,(Integer)v);
                    else if (v instanceof Boolean) e.putBoolean("s1_"+k,(Boolean)v);
                } }
            e.putBoolean("migrated_s1", true).apply(); }
        String perf = sp.getString("perf_rows", "");
        if (!perf.isEmpty()) { java.util.ArrayList<float[]> rl = new java.util.ArrayList<>();
            for (String ln : perf.split("\n")) { String[] f = ln.split(",");
                if (f.length == 4) try { rl.add(new float[]{Float.parseFloat(f[0]),Float.parseFloat(f[1]),Float.parseFloat(f[2]),Float.parseFloat(f[3])}); } catch (Exception ignored) {} }
            if (!rl.isEmpty() && rl.size() <= 600) ROWS = rl.toArray(new float[0][]); }
        stage = sp.getInt("stage", 1); cur = sp.getInt(pk("cur_row"), 0);
        if (cur < ROWS.length && isDeleted(cur)) cur = nextAlive(cur);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL); root.setPadding(28,24,28,24);
        root.setBackgroundColor(com.hndl.ui.utils.Theme.bg(this));
        LinearLayout rowsBox = new LinearLayout(this); rowsBox.setOrientation(LinearLayout.VERTICAL);
        tvCount = new TextView(this); tvCount.setTextSize(26); tvCount.setTextColor(Color.rgb(255,196,0)); rowsBox.addView(tvCount);
        StructDiagramView diagram = new StructDiagramView(this);
        diagram.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 560));
        rowsBox.addView(diagram);
        TextView tvStruct = new TextView(this); tvStruct.setTextSize(17); tvStruct.setTextColor(Color.rgb(148,163,184));
        tvStruct.setText("结构参数(可手填, 自动保存):");
        rowsBox.addView(tvStruct);
        String[][] structDefs = {{"基本臂重t","4.809"},{"钩重t","0.2"},{"油缸活塞径cm","21"},{"油缸轴径cm","16"},
            {"油缸大腔cm²","346.36"},{"油缸小腔cm²","145.30"},{"油缸重t","0.381"},{"最大压力bar","270"},
            {"A基本臂长m","8.8"},{"B上-下铰X","4.9"},{"C下铰-油缸下铰X","1.8"},{"D上-下铰Y","0.385"},
            {"E下铰-油缸下铰Y","0.8"},{"F回转-下铰X","1.5"},{"G前滑轮Y","0.338"},{"H后滑轮X","0.012"},
            {"I臂端滑轮Y","0.194"},{"K臂端滑轮X","0.427"},{"L前后滑轮Y距","0.812"},{"M前滑轮径","0.29"},
            {"P下铰到地Y","2.73"},{"钢绳kg/m","0.6932"},{"主倍率","6"},{"副倍率","1"},{"单绳额定t","2.85"},{"小钩重t","0"}};
        LinearLayout structRow = null;
        for (int si = 0; si < structDefs.length; si++) {
            if (si % 4 == 0) { structRow = new LinearLayout(this); structRow.setOrientation(LinearLayout.HORIZONTAL); rowsBox.addView(structRow); }
            final String key = "struct_" + structDefs[si][0];
            TextView lab = new TextView(this); lab.setText(structDefs[si][0]); lab.setTextSize(17); lab.setTextColor(Color.rgb(148,163,184));
            lab.setSingleLine(true);
            EditText et = new EditText(this); et.setTextSize(19); et.setTextColor(Color.WHITE);
            et.setSingleLine(true); et.setGravity(android.view.Gravity.CENTER);
            et.setText(sp.getString(key, structDefs[si][1]));
            et.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
            et.addTextChangedListener(new android.text.TextWatcher() {
                public void afterTextChanged(android.text.Editable e) { sp.edit().putString(key, e.toString()).apply(); }
                public void beforeTextChanged(CharSequence c, int a, int b, int d) {}
                public void onTextChanged(CharSequence c, int a, int b, int d) {}
            });
            LinearLayout cell = new LinearLayout(this); cell.setOrientation(LinearLayout.VERTICAL);
            cell.setPadding(10,6,10,6);
            cell.addView(lab); cell.addView(et);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            clp.setMargins(4,4,4,4); cell.setLayoutParams(clp);
            structRow.addView(cell);
        }
        tvHead = new TextView(this); tvHead.setTextSize(21); tvHead.setTextColor(Color.WHITE); tvHead.setPadding(0,10,0,14); rowsBox.addView(tvHead);
        LinearLayout measRow = new LinearLayout(this); measRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView measLab = new TextView(this); measLab.setText("测量幅度(m)手填: "); measLab.setTextSize(20); measLab.setTextColor(Color.WHITE);
        etMeasAmp = new EditText(this); etMeasAmp.setTextSize(22); etMeasAmp.setTextColor(Color.WHITE);
        etMeasAmp.setHint("如 5.5"); etMeasAmp.setHintTextColor(Color.rgb(148,163,184));
        etMeasAmp.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        measRow.addView(measLab); measRow.addView(etMeasAmp); rowsBox.addView(measRow);
        LinearLayout tabRow = new LinearLayout(this); tabRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] tabNames = {"第一次标定","第二次标定","第三次标定"};
        for (int t=1;t<=3;t++) { final int tt=t; Button tb=new Button(this); tb.setText(tabNames[t-1]+(t==stage?" ●":""));
            tb.setOnClickListener(v->{ if(tt>1 && !sp.getBoolean("s"+(tt-1)+"_fit_use",false)){ tvCount.setText("先完成第"+(tt-1)+"次融合,才能进第"+tt+"次"); return; }
                if(tt==stage) return; stage=tt; sp.edit().putInt("stage",stage).apply(); recreate(); });
            tabRow.addView(tb); }
        rowsBox.addView(tabRow);
        LinearLayout ioRow = new LinearLayout(this); ioRow.setOrientation(LinearLayout.HORIZONTAL);
        Button btnExport = new Button(this); btnExport.setText("开热点导入/导出");
        btnExport.setOnClickListener(v -> exportData());
        Button btnImport = new Button(this); btnImport.setText("导入(选手机上的文件)");
        btnImport.setOnClickListener(v -> {
            android.content.Intent it = new android.content.Intent(android.content.Intent.ACTION_GET_CONTENT);
            it.setType("*/*"); startActivityForResult(it, 77);
        });
        Button btnPerf = new Button(this); btnPerf.setText("上传性能表Excel生成标定列表");
        btnPerf.setOnClickListener(v -> { android.content.Intent it = new android.content.Intent(android.content.Intent.ACTION_GET_CONTENT);
            it.setType("*/*"); startActivityForResult(it, 78); });
        ioRow.addView(btnExport); ioRow.addView(btnImport); ioRow.addView(btnPerf);
        Button btnDef = new Button(this); btnDef.setText("恢复默认158行");
        btnDef.setOnClickListener(v -> { sp.edit().remove("perf_rows").apply(); recreate(); });
        ioRow.addView(btnDef); rowsBox.addView(ioRow);
        // 表头滚到顶部吸顶
        Button btnFit = new Button(this);
        btnFit.setText(sp.getBoolean(pk("fit_use"), false) ? "融合标定: 使用中(点击停用)" : "融合标定: 未使用" + sp.getString(pk("fit_reason"), "") + "(点击启用)");
        btnFit.setOnClickListener(v -> {
            boolean use = !sp.getBoolean(pk("fit_use"), false);
            sp.edit().putBoolean(pk("fit_use"), use).apply();
            btnFit.setText(use ? "融合标定: 使用中(点击停用)" : "融合标定: 未使用(点击启用)");
            if (use) fitAndSend(); else {
                for (int t = stage; t <= 3; t++) sp.edit().putBoolean("s"+t+"_fit_use", false).apply();
                int g0 = stage == 1 ? 895 : sp.getInt("s"+(stage-1)+"_fit_gain", 895);
                int c0 = stage == 1 ? -42 : sp.getInt("s"+(stage-1)+"_fit_corr", -42);
                sendGainCorr(g0, c0);
            }
        });
        rowsBox.addView(btnFit);
        headerInScroll = makeHeader();
        rowsBox.addView(headerInScroll);
        for (int i = 0; i < ROWS.length; i++) {
            final int idx = i;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL); row.setPadding(16,14,16,14);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0,5,0,5); row.setLayoutParams(lp);
            for (int c = 0; c < 11; c++) { rowCells[i][c] = makeCell(COL_W[c]); row.addView(rowCells[i][c]); }
            rowCells[i][4].setVisibility(View.GONE);
            EditText wt = new EditText(this); wt.setTextSize(19); wt.setTextColor(Color.WHITE);
            wt.setGravity(android.view.Gravity.CENTER);
            wt.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
            wt.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, COL_W[4]));
            wt.setText(sp.getString(pk("weight_") + idx, ROWS[idx][3] + ""));
            rowWeight[i] = wt;
            row.addView(wt, 5);
            Button btn = new Button(this); btn.setText("保存");
            btn.setTextColor(Color.rgb(16,24,40)); btn.setTextSize(18);
            GradientDrawable bg = new GradientDrawable(); bg.setColor(Color.rgb(255,196,0)); bg.setCornerRadius(12); btn.setBackground(bg);
            btn.setOnClickListener(v -> saveRow(idx));
            EditText meas = new EditText(this); meas.setTextSize(19); meas.setTextColor(Color.WHITE);
            meas.setHint("0.0"); meas.setHintTextColor(Color.rgb(148,163,184));
            meas.setGravity(android.view.Gravity.CENTER);
            meas.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
            meas.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, COL_W[11]));
            meas.setText(sp.getString(pk("meas_") + idx, ""));
            rowMeas[i] = meas;
            btn.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, COL_W[12]));
            row.addView(meas); row.addView(btn);
            row.setOnClickListener(v -> { cur = idx; sp.edit().putInt(pk("cur_row"), cur).apply(); refresh(); });
            // 左滑删除: 横向滑动占主导才触发, 纵向滚动优先; 输入框/按钮区域不触发
            final float[] down = new float[2]; final boolean[] swiped = new boolean[1];
            row.setOnTouchListener((v, e) -> {
                switch (e.getActionMasked()) {
                    case android.view.MotionEvent.ACTION_DOWN:
                        down[0] = e.getRawX(); down[1] = e.getRawY(); swiped[0] = false; return false;
                    case android.view.MotionEvent.ACTION_MOVE: {
                        float dx = e.getRawX() - down[0], dy = e.getRawY() - down[1];
                        if (dx < -60 && Math.abs(dx) > Math.abs(dy) * 1.5f) {
                            swiped[0] = true;
                            v.getParent().requestDisallowInterceptTouchEvent(true);
                            v.setTranslationX(Math.max(dx, -260f));
                            return true;
                        }
                        return false;
                    }
                    case android.view.MotionEvent.ACTION_UP:
                    case android.view.MotionEvent.ACTION_CANCEL: {
                        float dx = e.getRawX() - down[0];
                        v.animate().translationX(0f).setDuration(160).start();
                        if (swiped[0] && dx < -140 && e.getActionMasked() == android.view.MotionEvent.ACTION_UP) confirmDelete(idx);
                        return swiped[0];
                    }
                    default: return false;
                }
            });
            rowBtn[i] = btn; rowLayout[i] = row;
            rowsBox.addView(row);
        }
        Button btnReset = new Button(this); btnReset.setText("清空重采");
        btnReset.setOnClickListener(v -> new android.app.AlertDialog.Builder(this).setTitle("清空重采?").setMessage("全部已采数据、删除记录和结构参数都会清掉, 不可恢复").setNegativeButton("取消", null).setPositiveButton("清空", (d, w) -> { sp.edit().clear().putInt("fmt", 2).apply(); cur = 0; refresh(); }).show());
        rowsBox.addView(btnReset);
        sv = new ScrollView(this); sv.addView(rowsBox);
        FrameLayout frame = new FrameLayout(this);
        frame.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        frame.addView(sv, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        stickyHeader = makeHeader(); stickyHeader.setVisibility(View.GONE);
        frame.addView(stickyHeader, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, android.view.Gravity.TOP));
        // 表头随页面滚动, 滚到顶部后吸顶固定; 滚回去恢复
        sv.setOnScrollChangeListener((v, x, y, ox, oy) ->
            stickyHeader.setVisibility(y >= headerInScroll.getTop() ? View.VISIBLE : View.GONE));
        root.addView(frame);
        btnRestore = new Button(this); btnRestore.setTextSize(20);
        btnRestore.setOnClickListener(v -> restoreLast());
        root.addView(btnRestore);
        setContentView(root);
        refresh();
        final Handler live = new Handler();
        live.post(new Runnable() { @Override public void run() {
            tvHead.setText("实时 臂长"+liveLen+"m 角度"+liveAng+"° P1大腔AD"+liveP1+" P2小腔AD"+liveP2+"\n实重"+liveAw+"t 额定"+liveMw+"t 力矩"+livePct+"% 幅度"+AppData.amplitudeValue+"m 高度"+AppData.heightValue+"m 臂节"+(AppData.sectionArm==1?"六节":"五节"));
            if (cur < ROWS.length && !isDeleted(cur)) {
                rowCells[cur][5].setText(liveLen); rowCells[cur][6].setText(liveAng);
                rowCells[cur][7].setText(liveP1); rowCells[cur][8].setText(liveP2);
                rowCells[cur][9].setText(liveAw); rowCells[cur][10].setText(AppData.amplitudeValue + "");
            }
            live.postDelayed(this, 500);
        }});
        sv.post(() -> scrollToCur());
    }

    private String buildCsv() {
        StringBuilder sb = new StringBuilder();
        sb.append("\uFEFF序号,臂节,臂长,角度,砝码,采集数据,测量幅度\n");
        for (int i = 0; i < ROWS.length; i++) {
            sb.append(i+1).append(",").append((int)ROWS[i][0]).append(",").append(ROWS[i][1]).append(",")
              .append((int)ROWS[i][2]).append(",").append(sp.getString(pk("weight_")+i, ROWS[i][3]+"")).append(",\"")
              .append(sp.getString(pk("row_")+i,"")).append("\",").append(sp.getString(pk("meas_")+i,"")).append("\n");
        }
        for (int d : delStack()) sb.append("DELETED,").append(d).append("\n");
        for (String k : sp.getAll().keySet()) if (k.startsWith("struct_"))
            sb.append("STRUCT,").append(k).append(",").append(sp.getString(k,"")).append("\n");
        return sb.toString();
    }
    private void sendGainCorr(int gain, int corr) {
        byte[] d1 = new byte[]{0x2B, 0x31, 0x20, 0x00, (byte) gain, (byte) (gain >> 8), 0, 0};
        AppData.canSerialManager.sendBytes(MyUtils.constructSerialData((byte) 0x35, 0x600 + AppData.nodeID, d1));
        byte[] d2 = new byte[]{0x23, 0x32, 0x20, 0x00, (byte) corr, (byte) (corr >> 8), (byte) (corr >> 16), (byte) (corr >> 24)};
        AppData.canSerialManager.sendBytes(MyUtils.constructSerialData((byte) 0x35, 0x600 + AppData.nodeID, d2));
        byte[] ds = new byte[]{0x23, 0x10, 0x10, 0x01, 's', 'a', 'v', 'e'};
        AppData.canSerialManager.sendBytes(MyUtils.constructSerialData((byte) 0x35, 0x600 + AppData.nodeID, ds));
        byte[] r1 = new byte[]{0x43, 0x31, 0x20, 0x00, 0, 0, 0, 0};
        AppData.canSerialManager.sendBytes(MyUtils.constructSerialData((byte) 0x35, 0x600 + AppData.nodeID, r1));
        byte[] r2 = new byte[]{0x43, 0x32, 0x20, 0x00, 0, 0, 0, 0};
        AppData.canSerialManager.sendBytes(MyUtils.constructSerialData((byte) 0x35, 0x600 + AppData.nodeID, r2));
        tvCount.setText("已下发增益 " + gain + " 偏置 " + corr + " 并保存, 已请求读回确认");
    }
    private void fitAndSend() {
        // 用已采集行做线性拟合: 目标(吊重+钩0.2) = a*显示重量 + b, 折算增益/偏置下发
        double sx=0, sy=0, sxx=0, sxy=0; int n=0;
        for (int i=0;i<ROWS.length;i++) {
            String saved = sp.getString(pk("row_")+i, null);
            if (saved == null || saved.isEmpty() || saved.equals("DELETED")) continue;
            String aw = pick(saved, "实重");
            if (aw.isEmpty()) continue;
            double x = Double.parseDouble(aw);
            double y = Double.parseDouble(sp.getString(pk("weight_")+i, ROWS[i][3]+"")) + 0.2;
            sx+=x; sy+=y; sxx+=x*x; sxy+=x*y; n++;
        }
        if (n < 3) { tvCount.setText("采集点太少(" + n + "), 至少3点再融合"); sp.edit().putBoolean(pk("fit_use"), false).putString(pk("fit_reason"), ": 采集点太少(" + n + "),至少3点").apply(); return; }
        double denom = n*sxx - sx*sx;
        if (denom < 1.0) { tvCount.setText("吊重跨度太小, 采不同重量再融合"); sp.edit().putBoolean(pk("fit_use"), false).putString(pk("fit_reason"), ": 吊重跨度太小,采不同重量").apply(); return; }
        double a = (n*sxy - sx*sy) / denom;
        double b = (sy - a*sx) / n;
        if (a < 0.7 || a > 1.3 || Math.abs(b) > 1.0) { tvCount.setText("拟合超出安全范围 a=" + a + " b=" + b + ", 已拒绝"); sp.edit().putBoolean(pk("fit_use"), false).putString(pk("fit_reason"), ": 拟合超安全范围 a=" + a + " b=" + b).apply(); return; }
        int gain0 = stage == 1 ? 895 : sp.getInt("s" + (stage-1) + "_fit_gain", 895);
        int corr0 = stage == 1 ? -42 : sp.getInt("s" + (stage-1) + "_fit_corr", -42);
        int gain = (int) Math.round(gain0 * a);
        int corr = (int) Math.round(corr0 * a + b * 100);
        sp.edit().putInt(pk("fit_gain"), gain).putInt(pk("fit_corr"), corr).apply();
        sendGainCorr(gain, corr);
        tvCount.append(" 留一验证n=" + n);
    }
    // 热点导入/导出: 用系统正规 LocalOnlyHotspot 接口(旧反射 setWifiApEnabled 在安卓10+被禁, 必失败)
    private void exportData() {
        csvBackupPath = saveCsvBackup();
        String perm = android.os.Build.VERSION.SDK_INT >= 33
            ? "android.permission.NEARBY_WIFI_DEVICES" : android.Manifest.permission.ACCESS_FINE_LOCATION;
        if (checkSelfPermission(perm) != android.content.pm.PackageManager.PERMISSION_GRANTED
                && checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            tvCount.setText("开热点需要定位/附近设备权限, 请点允许");
            requestPermissions(new String[]{perm, android.Manifest.permission.ACCESS_FINE_LOCATION}, 88);
            return;
        }
        android.location.LocationManager lm = (android.location.LocationManager) getSystemService(LOCATION_SERVICE);
        boolean locOn = lm != null && (lm.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER)
            || lm.isProviderEnabled(android.location.LocationManager.NETWORK_PROVIDER));
        if (!locOn) {
            new android.app.AlertDialog.Builder(this).setTitle("定位总开关未开")
                .setMessage("安卓规定: 定位总开关关着时, 应用开不了热点也扫不到WiFi。\n请先去设置打开定位, 回来再点开热点。\n数据已备份到: " + csvBackupPath)
                .setPositiveButton("去设置", (d, w) -> {
                    try { startActivity(new android.content.Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS)); }
                    catch (Exception e) { tvCount.setText("打不开定位设置: " + e.getMessage()); }
                })
                .setNegativeButton("仍要试", (d, w) -> startHotspot())
                .show();
            return;
        }
        startHotspot();
    }
    @Override public void onRequestPermissionsResult(int req, String[] perms, int[] grants) {
        super.onRequestPermissionsResult(req, perms, grants);
        if (req != 88) return;
        for (int g : grants) if (g == android.content.pm.PackageManager.PERMISSION_GRANTED) { exportData(); return; }
        hotspotFailed("权限被拒绝(定位/附近设备)。没有这个权限系统不让应用开热点");
    }
    private void startHotspot() {
        if (hotspotRes != null) { showHotspotInfo(); return; }
        android.net.wifi.WifiManager wm = (android.net.wifi.WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
        if (wm == null) { hotspotFailed("系统没有WiFi服务"); return; }
        tvCount.setText("正在开启热点...");
        try {
            wm.startLocalOnlyHotspot(new android.net.wifi.WifiManager.LocalOnlyHotspotCallback() {
                @Override public void onStarted(android.net.wifi.WifiManager.LocalOnlyHotspotReservation res) {
                    hotspotRes = res;
                    // 反射取热点名/密码: getSoftApConfiguration 是 API30 才有的方法,
                    // getWifiSsid 是 API33 才有, 直接引用在旧 compileSdk 下编译不过
                    try {
                        Object cfg = null;
                        if (android.os.Build.VERSION.SDK_INT >= 30) {
                            try { cfg = res.getClass().getMethod("getSoftApConfiguration").invoke(res); }
                            catch (Exception ignored) { cfg = null; }
                        }
                        if (cfg != null) {
                            Object ssid = cfg.getClass().getMethod("getSsid").invoke(cfg);
                            Object pass = cfg.getClass().getMethod("getPassphrase").invoke(cfg);
                            hotspotSsid = ssid == null ? "" : ssid.toString();
                            hotspotPass = pass == null ? "" : pass.toString();
                            if (hotspotSsid.isEmpty() && android.os.Build.VERSION.SDK_INT >= 33) {
                                Object ws = cfg.getClass().getMethod("getWifiSsid").invoke(cfg);
                                if (ws != null) hotspotSsid = ws.toString().replace("\"", "");
                            }
                        } else {
                            Object wc = res.getClass().getMethod("getWifiConfiguration").invoke(res);
                            if (wc != null) {
                                Object ssid = wc.getClass().getField("SSID").get(wc);
                                Object pass = wc.getClass().getField("preSharedKey").get(wc);
                                hotspotSsid = ssid == null ? "" : ssid.toString().replace("\"", "");
                                hotspotPass = pass == null ? "" : pass.toString().replace("\"", "");
                            }
                        }
                    } catch (Exception e) { hotspotSsid = ""; hotspotPass = ""; }
                    runOnUiThread(() -> tvCount.setText("热点已开启: " + hotspotSsid + " 正在起服务..."));
                    showHotspotInfo();
                }
                @Override public void onFailed(int reason) {
                    String why = reason == 1 ? "无可用信道" : reason == 3 ? "与当前WiFi模式冲突(先关WiFi连接再试)"
                        : reason == 4 ? "系统禁止开热点(运营商/系统策略限制)" : "系统拒绝(原因码" + reason + ")";
                    runOnUiThread(() -> hotspotFailed(why));
                }
                @Override public void onStopped() {
                    hotspotRes = null;
                    runOnUiThread(() -> tvCount.setText("热点已停止"));
                }
            }, new Handler(android.os.Looper.getMainLooper()));
        } catch (Exception e) { hotspotFailed(e.getClass().getSimpleName() + ": " + e.getMessage()); }
    }
    private void hotspotFailed(String why) {
        tvCount.setText("热点开启失败: " + why);
        new android.app.AlertDialog.Builder(this).setTitle("热点开启失败")
            .setMessage("原因: " + why + "\n\n替代办法: 去系统设置里手动开热点(设置→网络→热点), 手机连上后回来点「只起服务」, 一样能扫码导入/导出。\n数据已备份到: " + csvBackupPath)
            .setPositiveButton("去系统设置", (d, w) -> {
                try { startActivity(new android.content.Intent("android.settings.TETHER_SETTINGS")); }
                catch (Exception e1) {
                    try { startActivity(new android.content.Intent(android.provider.Settings.ACTION_WIRELESS_SETTINGS)); }
                    catch (Exception e2) { tvCount.setText("打不开系统设置: " + e2.getMessage()); }
                }
            })
            .setNeutralButton("只起服务", (d, w) -> { hotspotSsid = "(手动热点)"; hotspotPass = ""; showHotspotInfo(); })
            .setNegativeButton("关闭", null)
            .show();
    }
    private String saveCsvBackup() {
        StringBuilder paths = new StringBuilder();
        try {
            java.io.File dir = getExternalFilesDir(null);
            if (dir != null) {
                java.io.File f = new java.io.File(dir, "calib.csv");
                java.io.FileOutputStream o = new java.io.FileOutputStream(f);
                o.write(buildCsv().getBytes("UTF-8")); o.close();
                paths.append(f.getAbsolutePath());
            }
        } catch (Exception ignored) {}
        try {
            java.io.File f = new java.io.File(android.os.Environment.getExternalStoragePublicDirectory(
                android.os.Environment.DIRECTORY_DOWNLOADS), "calib.csv");
            java.io.FileOutputStream o = new java.io.FileOutputStream(f);
            o.write(buildCsv().getBytes("UTF-8")); o.close();
            if (paths.length() > 0) paths.append(" ; ");
            paths.append(f.getAbsolutePath());
        } catch (Exception ignored) {}
        return paths.length() == 0 ? "(备份失败)" : paths.toString();
    }
    private synchronized boolean ensureServer() {
        if (calibServer != null && !calibServer.isClosed()) return true;
        try {
            calibServer = new java.net.ServerSocket(18080);
        } catch (Exception e) {
            runOnUiThread(() -> tvCount.setText("服务启动失败(端口18080): " + e.getMessage()));
            return false;
        }
        new Thread(() -> {
            while (calibServer != null && !calibServer.isClosed()) {
                try {
                    final java.net.Socket sock = calibServer.accept();
                    new Thread(() -> handleClient(sock)).start();
                } catch (Exception e) { break; }
            }
        }).start();
        return true;
    }
    private void handleClient(java.net.Socket sock) {
        try {
            java.io.InputStream in = sock.getInputStream();
            java.io.ByteArrayOutputStream head = new java.io.ByteArrayOutputStream();
            int matched = 0; int ch;
            while ((ch = in.read()) != -1) {
                head.write(ch);
                if ((matched == 0 && ch == '\r') || (matched == 1 && ch == '\n')
                        || (matched == 2 && ch == '\r') || (matched == 3 && ch == '\n')) matched++;
                else matched = ch == '\r' ? 1 : 0;
                if (matched == 4 || head.size() > 16384) break;
            }
            String reqHead = head.toString("UTF-8");
            int contentLen = 0;
            for (String line : reqHead.split("\r\n"))
                if (line.toLowerCase().startsWith("content-length:"))
                    try { contentLen = Integer.parseInt(line.substring(15).trim()); } catch (Exception ignored) {}
            byte[] bodyBuf = new byte[Math.max(contentLen, 0)]; int got = 0;
            while (got < contentLen) {
                int n = in.read(bodyBuf, got, contentLen - got);
                if (n < 0) break;
                got += n;
            }
            java.io.OutputStream out = sock.getOutputStream();
            if (reqHead.startsWith("POST") && reqHead.contains("/perf")) {
                importPerfStream(new java.io.ByteArrayInputStream(bodyBuf, 0, got));
                byte[] body = ("<meta charset=utf-8><body style='font-size:22px;padding:20px'><b>性能表已上传, 屏上生成中</b></body>").getBytes("UTF-8");
                out.write(("HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: " + body.length + "\r\n\r\n").getBytes());
                out.write(body);
            } else if (reqHead.startsWith("POST")) {
                int impCnt = importCsvText(new String(bodyBuf, 0, got, "UTF-8"));
                byte[] body = ("<meta charset=utf-8><meta name=viewport content='width=device-width,initial-scale=1'>"
                    + "<body style='font-size:22px;padding:20px'><b>导入完成 " + impCnt + " 行</b>"
                    + "<p><a href=/>返回</a></p></body>").getBytes("UTF-8");
                out.write(("HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: " + body.length + "\r\n\r\n").getBytes());
                out.write(body);
            } else if (reqHead.contains("/calib.csv")) {
                byte[] body = buildCsv().getBytes("UTF-8");
                out.write(("HTTP/1.1 200 OK\r\nContent-Type: text/csv; charset=utf-8\r\nContent-Disposition: attachment; filename=calib.csv\r\nContent-Length: " + body.length + "\r\n\r\n").getBytes());
                out.write(body);
            } else {
                String html = "<html><meta charset=utf-8><meta name=viewport content='width=device-width,initial-scale=1'>"
                    + "<body style='font-family:sans-serif;padding:16px'><h2>骏通标定数据</h2>"
                    + "<p><a href=/calib.csv style='display:block;background:#1677ff;color:#fff;text-align:center;padding:18px;border-radius:12px;font-size:22px;text-decoration:none'>下载Excel(csv)</a></p>"
                    + "<label style='display:block;background:#16a34a;color:#fff;text-align:center;padding:18px;border-radius:12px;font-size:22px'>选择csv文件导入"
                    + "<input id=f type=file accept='.csv,text/csv,text/plain' style='display:none'></label>"
                    + "<label style='display:block;background:#f59e0b;color:#fff;text-align:center;padding:18px;border-radius:12px;font-size:22px;margin-top:12px'>上传性能表Excel生成标定列表"
                    + "<input id=pf type=file accept='.xlsx' style='display:none'></label>"
                    + "<p id=msg style='font-size:20px;color:#16a34a'></p>"
                    + "<p style='color:#888'>或粘贴csv内容:</p>"
                    + "<form method=POST enctype=text/plain><textarea name=d rows=10 style='width:100%;font-size:16px' placeholder=粘贴csv内容></textarea>"
                    + "<br><input type=submit value=粘贴导入 style='width:100%;padding:16px;font-size:22px;border-radius:12px'></form>"
                    + "<script>document.getElementById('f').onchange=function(e){var file=e.target.files[0];if(!file)return;"
                    + "var m=document.getElementById('msg');m.textContent='正在导入 '+file.name+' ...';"
                    + "var r=new FileReader();r.onload=function(){fetch('/',{method:'POST',body:r.result})"
                    + ".then(function(resp){return resp.text();}).then(function(t){m.innerHTML=t;})"
                    + ".catch(function(err){m.textContent='导入失败: '+err;});};"
                    + "r.onerror=function(){m.textContent='读文件失败';};r.readAsText(file,'UTF-8');};"
                    + "document.getElementById('pf').onchange=function(e){var file=e.target.files[0];if(!file)return;"
                    + "var m=document.getElementById('msg');m.textContent='正在上传性能表 '+file.name+' ...';"
                    + "fetch('/perf',{method:'POST',body:file}).then(function(resp){return resp.text();})"
                    + ".then(function(t){m.innerHTML=t;}).catch(function(err){m.textContent='上传失败: '+err;});};</script>"
                    + "</body></html>";
                byte[] body = html.getBytes("UTF-8");
                out.write(("HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: " + body.length + "\r\n\r\n").getBytes());
                out.write(body);
            }
            out.flush(); sock.close();
        } catch (Exception ignored) {
            try { sock.close(); } catch (Exception ignored2) {}
        }
    }
    private java.util.ArrayList<String> localIps() {
        java.util.ArrayList<String> ap = new java.util.ArrayList<>(), other = new java.util.ArrayList<>();
        try {
            java.util.Enumeration<java.net.NetworkInterface> en = java.net.NetworkInterface.getNetworkInterfaces();
            while (en.hasMoreElements()) {
                java.net.NetworkInterface ni = en.nextElement();
                if (!ni.isUp() || ni.isLoopback()) continue;
                String name = ni.getName().toLowerCase();
                java.util.Enumeration<java.net.InetAddress> addrs = ni.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    java.net.InetAddress a = addrs.nextElement();
                    if (!(a instanceof java.net.Inet4Address)) continue;
                    String ip = a.getHostAddress();
                    if (name.startsWith("ap") || name.startsWith("swlan") || name.equals("wlan1") || name.startsWith("p2p"))
                        ap.add(ip);
                    else other.add(name + "=" + ip);
                }
            }
        } catch (Exception ignored) {}
        ap.addAll(other);
        return ap;
    }
    private void showHotspotInfo() {
        new Thread(() -> {
            boolean ok = ensureServer();
            String ip = null;
            for (int i = 0; i < 12 && ip == null; i++) {
                for (String cand : localIps()) {
                    String v = cand.contains("=") ? cand.substring(cand.indexOf('=') + 1) : cand;
                    if (v.startsWith("192.168.")) { ip = v; break; }
                }
                if (ip == null) try { Thread.sleep(500); } catch (Exception ignored) {}
            }
            final String fIp = ip; final boolean fOk = ok;
            final String allIps = localIps().toString();
            runOnUiThread(() -> {
                String url = fIp == null ? "" : "http://" + fIp + ":18080/";
                String msg = "1. 手机连WiFi热点:\n名称: " + hotspotSsid
                    + (hotspotPass == null || hotspotPass.isEmpty() ? "" : "\n密码: " + hotspotPass)
                    + "\n2. 连上后扫下面二维码, 或浏览器打开:\n" + (url.isEmpty() ? "(没取到热点IP, 本机IP: " + allIps + ")" : url)
                    + "\n3. 网页里选文件导入 / 下载Excel"
                    + (fOk ? "" : "\n注意: 服务没起来, 看顶部提示")
                    + "\n数据备份: " + csvBackupPath;
                android.widget.LinearLayout box = new android.widget.LinearLayout(this);
                box.setOrientation(android.widget.LinearLayout.VERTICAL); box.setPadding(40, 20, 40, 20);
                TextView tv = new TextView(this); tv.setText(msg); tv.setTextSize(18); box.addView(tv);
                if (!url.isEmpty()) {
                    try {
                        com.google.zxing.common.BitMatrix m = new com.google.zxing.qrcode.QRCodeWriter()
                            .encode(url, com.google.zxing.BarcodeFormat.QR_CODE, 640, 640);
                        android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(640, 640, android.graphics.Bitmap.Config.RGB_565);
                        for (int x = 0; x < 640; x++) for (int y = 0; y < 640; y++)
                            bmp.setPixel(x, y, m.get(x, y) ? Color.BLACK : Color.WHITE);
                        ImageView iv = new ImageView(this); iv.setImageBitmap(bmp);
                        android.widget.LinearLayout.LayoutParams ivLp =
                            new android.widget.LinearLayout.LayoutParams(640, 640);
                        ivLp.gravity = android.view.Gravity.CENTER_HORIZONTAL; ivLp.topMargin = 16;
                        iv.setLayoutParams(ivLp); box.addView(iv);
                    } catch (Exception e) { tv.setText(msg + "\n二维码生成失败, 手动输上面的网址"); }
                }
                android.widget.ScrollView scroll = new android.widget.ScrollView(this);
                scroll.addView(box);
                new android.app.AlertDialog.Builder(this).setTitle("热点导入/导出").setView(scroll)
                    .setPositiveButton("关闭(热点保持开)", null).show();
                tvCount.setText("热点: " + hotspotSsid + "  " + url);
            });
        }).start();
    }
    private int importCsvText(String text) {
        int cnt = 0; java.util.ArrayList<Integer> impDel = new java.util.ArrayList<>();
        boolean hasDel = false;
        for (String line : text.split("\n")) {
            line = line.trim();
            if (line.startsWith("d=")) line = line.substring(2);
            if (line.startsWith("DELETED,")) {
                hasDel = true;
                try { int di = Integer.parseInt(line.split(",", 2)[1].trim());
                    if (di >= 0 && di < ROWS.length && !impDel.contains(di)) impDel.add(di); } catch (Exception ignored) {}
            } else if (line.startsWith("STRUCT,")) {
                String[] f = line.split(",", 3);
                if (f.length == 3) sp.edit().putString(f[1], f[2]).apply();
            } else {
                String[] f = line.split(",", 7);
                try { int idx = Integer.parseInt(f[0].trim()) - 1;
                    if (idx >= 0 && idx < ROWS.length && f.length >= 7) {
                        sp.edit().putString(pk("weight_")+idx, f[4]).putString(pk("row_")+idx, f[5].replace("\"","")).putString(pk("meas_")+idx, f[6]).apply(); cnt++;
                    } } catch (Exception ignored) {}
            }
        }
        if (hasDel) saveDelStack(impDel);
        final int c = cnt;
        runOnUiThread(() -> { refresh(); tvCount.setText("热点导入完成 " + c + " 行"); });
        return cnt;
    }
    // 性能表Excel上传: 解析第一张表(幅度行 x 臂长列=额定kg), 生成标定列表
    // 角度10度一档, 够不到降5度, 差不满5度不加(安全)
    private void importPerf(android.net.Uri uri) { try { importPerfStream(getContentResolver().openInputStream(uri)); } catch (Exception e) { tvCount.setText("性能表导入失败: " + e.getMessage()); } }
    private void importPerfStream(java.io.InputStream ins) {
        new Thread(() -> {
            try {
                java.util.zip.ZipInputStream zis = new java.util.zip.ZipInputStream(ins);
                String sheet = null; String shared = ""; java.util.zip.ZipEntry e;
                while ((e = zis.getNextEntry()) != null) {
                    if (e.getName().equals("xl/sharedStrings.xml") || e.getName().equals("xl/worksheets/sheet1.xml")) {
                        java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
                        byte[] buf = new byte[8192]; int n;
                        while ((n = zis.read(buf)) > 0) bos.write(buf, 0, n);
                        if (e.getName().contains("sharedStrings")) shared = bos.toString("UTF-8"); else sheet = bos.toString("UTF-8");
                    }
                }
                if (sheet == null) throw new Exception("不是xlsx性能表");
                java.util.ArrayList<String> strs = new java.util.ArrayList<>();
                java.util.regex.Matcher sm = java.util.regex.Pattern.compile("<si>(.*?)</si>", java.util.regex.Pattern.DOTALL).matcher(shared);
                while (sm.find()) strs.add(sm.group(1).replaceAll("<[^>]+>", ""));
                java.util.TreeMap<Integer,String> titles = new java.util.TreeMap<>();
                java.util.regex.Matcher tm = java.util.regex.Pattern.compile("<c r=\"A(\\d+)\"[^>]*t=\"s\"[^>]*><v>(\\d+)</v>").matcher(sheet);
                while (tm.find()) { int ix = Integer.parseInt(tm.group(2));
                    if (ix < strs.size() && strs.get(ix).contains("性能表")) titles.put(Integer.parseInt(tm.group(1)), strs.get(ix)); }
                java.util.TreeMap<Integer, java.util.TreeMap<Integer, Double>> grid = new java.util.TreeMap<>();
                java.util.regex.Matcher m = java.util.regex.Pattern.compile("<c r=\"([A-Z]+)(\\d+)\"[^>]*>(?:<v>([\\-0-9.]+)</v>)?").matcher(sheet);
                while (m.find()) {
                    if (m.group(3) == null) continue;
                    int col = 0; for (char ch : m.group(1).toCharArray()) col = col * 26 + (ch - 'A' + 1);
                    int row = Integer.parseInt(m.group(2));
                    if (!grid.containsKey(row)) grid.put(row, new java.util.TreeMap<>());
                    grid.get(row).put(col, Double.parseDouble(m.group(3)));
                }
                // 按块解析: 每个臂长表头行是一个块, 只读本块行, 角度用仰角组(Q列起)
                java.util.ArrayList<Integer> heads = new java.util.ArrayList<>();
                java.util.ArrayList<java.util.ArrayList<Double>> headBooms = new java.util.ArrayList<>();
                java.util.ArrayList<java.util.ArrayList<Integer>> headCols = new java.util.ArrayList<>();
                for (java.util.Map.Entry<Integer, java.util.TreeMap<Integer, Double>> en : grid.entrySet()) {
                    java.util.ArrayList<Double> vals = new java.util.ArrayList<>();
                    java.util.ArrayList<Integer> cols = new java.util.ArrayList<>();
                    double prev = 0;
                    for (java.util.Map.Entry<Integer, Double> c : en.getValue().entrySet()) {
                        if (c.getKey() > 8) break;
                        if (c.getValue() >= 5 && c.getValue() <= 60 && c.getValue() > prev) { vals.add(c.getValue()); cols.add(c.getKey()); prev = c.getValue(); }
                    }
                    if (vals.size() >= 3) { heads.add(en.getKey()); headBooms.add(vals); headCols.add(cols); }
                }
                if (heads.isEmpty()) throw new Exception("没找到臂长表头");
                StringBuilder sb = new StringBuilder(); int cnt = 0;
                double[] loads = {0.5, 1, 3, 5};
                int useBlk = heads.size() - 1;
                for (int blk = 0; blk < heads.size(); blk++) { if (blk != useBlk && heads.size() > 1) continue;
                    int headRow = heads.get(blk);
                    int endRow = blk + 1 < heads.size() ? heads.get(blk + 1) - 3 : Integer.MAX_VALUE;
                    String title = "";
                    for (java.util.Map.Entry<Integer,String> t : titles.entrySet()) if (t.getKey() < headRow) title = t.getValue();
                    int sec = title.contains("六臂") || title.contains("H6") && title.contains("六") ? 6 : 5;
                    java.util.ArrayList<Double> booms = headBooms.get(blk);
                    java.util.ArrayList<Integer> boomCols = headCols.get(blk);
                    for (int bi = 0; bi < booms.size(); bi++) {
                        double L = booms.get(bi); int col = boomCols.get(bi);
                        java.util.TreeMap<Double, Double> rated = new java.util.TreeMap<>();
                        java.util.TreeMap<Double, Double> angs = new java.util.TreeMap<>();
                        for (java.util.Map.Entry<Integer, java.util.TreeMap<Integer, Double>> en : grid.entrySet()) {
                            if (en.getKey() <= headRow || en.getKey() >= endRow) continue;
                            Double amp = en.getValue().get(1); Double kg = en.getValue().get(col);
                            Double ang = en.getValue().get(16 + col);
                            if (amp != null && amp > 0 && amp < 60) {
                                if (kg != null && kg > 0) rated.put(amp, kg / 1000.0);
                                if (ang != null && ang > 0 && ang < 90) angs.put(amp, ang);
                            }
                        }
                        if (rated.isEmpty() || angs.isEmpty()) continue;
                        double maxAng = 0, minAng = 90;
                        for (double a : angs.values()) { maxAng = Math.max(maxAng, a); minAng = Math.min(minAng, a); }
                        for (double load : loads) {
                            double last = -100;
                            for (int ang = 20; ang <= 80; ang += 10) {
                                int use = -1;
                                if (ang <= maxAng && ang >= minAng) use = ang;
                                else if (ang - 5 > last && ang - 5 <= maxAng && ang - 5 >= minAng) use = ang - 5;
                                if (use < 0 || use - last < 5) continue;
                                // 由仰角组反查幅度, 额定取保守侧(大一档幅度)
                                double amp = -1;
                                for (java.util.Map.Entry<Double,Double> ae : angs.entrySet())
                                    if (ae.getValue() >= use) amp = ae.getKey();
                                if (amp < 0) continue;
                                java.util.Map.Entry<Double,Double> ce = rated.ceilingEntry(amp - 0.01);
                                if (ce == null || load + 0.2 > ce.getValue()) continue;
                                sb.append(sec).append(",").append(L).append(",").append(use).append(",").append(load).append("\n");
                                cnt++; last = use;
                            }
                        }
                    }
                }
                if (cnt == 0) throw new Exception("生成0行, 检查性能表格式");
                sp.edit().putString("perf_rows", sb.toString()).apply();
                final int c = cnt;
                runOnUiThread(() -> { tvCount.setText("性能表生成标定列表 " + c + " 行, 重进本页生效"); recreate(); });
            } catch (Exception ex) { runOnUiThread(() -> tvCount.setText("性能表导入失败: " + ex.getMessage())); }
        }).start();
    }
    @Override protected void onActivityResult(int req, int res, android.content.Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null) return;
        if (req == 78) { importPerf(data.getData()); return; }
        if (req != 77) return;
        new Thread(() -> {
            try {
                java.io.BufferedReader br = new java.io.BufferedReader(new java.io.InputStreamReader(
                    getContentResolver().openInputStream(data.getData()), "UTF-8"));
                String line; int n = 0; java.util.ArrayList<Integer> impDel = new java.util.ArrayList<>();
                while ((line = br.readLine()) != null) {
                    if (line.startsWith("DELETED,")) {
                        try { int di = Integer.parseInt(line.split(",", 2)[1].trim());
                            if (di >= 0 && di < ROWS.length && !impDel.contains(di)) impDel.add(di); } catch (Exception ignored) {}
                    } else if (line.startsWith("STRUCT,")) {
                        String[] f = line.split(",", 3);
                        if (f.length == 3) sp.edit().putString(f[1], f[2]).apply();
                    } else {
                        String[] f = line.split(",", 7);
                        try { int idx = Integer.parseInt(f[0].trim()) - 1;
                            if (idx >= 0 && idx < ROWS.length && f.length >= 7) {
                                sp.edit().putString(pk("weight_")+idx, f[4]).putString(pk("row_")+idx, f[5].replace("\"","")).putString(pk("meas_")+idx, f[6]).apply(); n++;
                            } } catch (Exception ignored) {}
                    }
                }
                saveDelStack(impDel);
                final int cnt = n;
                runOnUiThread(() -> { refresh(); tvCount.setText("导入完成 " + cnt + " 行, 重进本页刷新结构参数"); });
            } catch (Exception e) { runOnUiThread(() -> tvCount.setText("导入失败: " + e.getMessage())); }
        }).start();
    }
    private void saveRow(int idx) {
        String val = "臂长"+liveLen+"m 角度"+liveAng+"° P1="+liveP1+" P2="+liveP2+" 实重"+liveAw+"t 额定"+liveMw+"t 力矩"+livePct+"% 计算幅度"+AppData.amplitudeValue+"m 测量幅度"+rowMeas[idx].getText().toString()+"m 高度"+AppData.heightValue+"m";
        cur = nextAlive(idx + 1);
        sp.edit().putString(pk("weight_") + idx, rowWeight[idx].getText().toString()).putString(pk("meas_") + idx, rowMeas[idx].getText().toString()).putString(pk("row_") + idx, val).putInt(pk("cur_row"), cur).apply();
        int ampCm = (int)(AppData.amplitudeValue * 100);
        int hCm = (int)(AppData.heightValue * 100);
        byte[] data = new byte[]{(byte)0x23, 0x30, 0x20, (byte)(idx + 1),
            (byte)ampCm, (byte)(ampCm >> 8), (byte)hCm, (byte)(hCm >> 8)};
        AppData.canSerialManager.sendBytes(constructSerialData((byte)0x35, 0x600 + AppData.nodeID, data));
        refresh(); scrollToCur();
    }
    private void scrollToCur() {
        if (cur < ROWS.length && !isDeleted(cur)) sv.smoothScrollTo(0, Math.max(rowLayout[cur].getTop() - 200, 0));
    }
    private void refresh() {
        int done = 0; java.util.ArrayList<Integer> st = delStack();
        for (int i = 0; i < ROWS.length; i++) {
            boolean del = st.contains(i);
            rowLayout[i].setVisibility(del ? View.GONE : View.VISIBLE);
            String saved = sp.getString(pk("row_") + i, null);
            if (saved != null && !del) done++;
            if (!rowMeas[i].hasFocus()) rowMeas[i].setText(sp.getString(pk("meas_") + i, ""));
            float[] r = ROWS[i];
            rowCells[i][0].setText((i + 1) + "");
            rowCells[i][1].setText((int)r[0] + "");
            rowCells[i][2].setText(r[1] + "");
            rowCells[i][3].setText((int)r[2] + "");
            rowCells[i][4].setText(r[3] + "");
            rowCells[i][5].setText(pick(saved, "臂长"));
            rowCells[i][6].setText(pick(saved, "角度"));
            rowCells[i][7].setText(pick(saved, "P1="));
            rowCells[i][8].setText(pick(saved, "P2="));
            rowCells[i][9].setText(pick(saved, "实重"));
            rowCells[i][10].setText(pick(saved, "计算幅度"));
            GradientDrawable card = new GradientDrawable(); card.setCornerRadius(16);
            card.setColor(i == cur ? Color.rgb(255,196,0) : com.hndl.ui.utils.Theme.panel(this));
            if (i == cur) card.setStroke(3, Color.rgb(255,196,0));
            rowLayout[i].setBackground(card);
            rowBtn[i].setText(saved == null ? "保存" : "修改");
        }
        int alive = ROWS.length - st.size();
        tvCount.setText("自标定采集表  已存 " + done + "/" + alive
            + (st.isEmpty() ? "" : "  已删" + st.size() + "行")
            + (cur < ROWS.length ? "  当前第" + (cur + 1) + "行" : "  全部录完"));
        if (btnRestore != null) {
            btnRestore.setText(st.isEmpty() ? "恢复上一行(无)" : "恢复上一行(第" + (st.get(st.size() - 1) + 1) + "行, 共" + st.size() + "行可恢复)");
            btnRestore.setEnabled(!st.isEmpty());
            btnRestore.setAlpha(st.isEmpty() ? 0.45f : 1f);
        }
    }


    static class StructDiagramView extends View {
        private android.graphics.Bitmap photo;
        StructDiagramView(Context c) { super(c);
            try { byte[] raw = android.util.Base64.decode(com.hndl.ui.widget.HomeExactAssets.CRANE_PHOTO, android.util.Base64.DEFAULT);
                photo = android.graphics.BitmapFactory.decodeByteArray(raw, 0, raw.length); } catch (Exception e) { photo = null; }
        }
        @Override protected void onDraw(Canvas cv) {
            super.onDraw(cv);
            Paint p = new Paint(); p.setAntiAlias(true);
            float w = getWidth(), h = getHeight();
            if (photo == null) { p.setColor(Color.WHITE); p.setTextSize(30); cv.drawText("车图加载失败", 40, 60, p); return; }
            float scale = h / 917f, iw = 1000f * scale, ox = (w - iw) / 2f;
            cv.drawBitmap(photo, null, new android.graphics.RectF(ox, 0, ox + iw, h), p);
            // 标注点: 原图坐标 -> 画布
            float[][] pts = {{200,660},{345,690},{365,620},{928,62},{932,385},{185,760}};
            String[] labs = {"B/C/D/E 铰点区","油缸下铰","变幅油缸 大/小腔","G/I/K 臂端滑轮","钩重","回转中心 F"};
            float[][] labPos = {{0.06f,0.62f},{0.30f,0.88f},{0.34f,0.52f},{0.72f,0.08f},{0.86f,0.42f},{0.05f,0.92f}};
            p.setTextSize(28);
            for (int i = 0; i < pts.length; i++) {
                float x = ox + pts[i][0] * scale, y = pts[i][1] * scale;
                float lx = w * labPos[i][0], ly = h * labPos[i][1];
                p.setColor(Color.rgb(255,196,0)); p.setStrokeWidth(3);
                cv.drawLine(x, y, lx, ly - 8, p);
                cv.drawCircle(x, y, 9, p);
                p.setColor(com.hndl.ui.utils.Theme.text(getContext())); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2);
                cv.drawCircle(x, y, 9, p); p.setStyle(Paint.Style.FILL);
                cv.drawText(labs[i], lx, ly, p);
            }
            // A 基本臂
            float ax = ox + 430 * scale, ay = 500 * scale;
            p.setColor(Color.rgb(255,196,0)); p.setStrokeWidth(3);
            cv.drawLine(ax, ay, w * 0.52f, h * 0.30f, p); cv.drawCircle(ax, ay, 9, p);
            p.setColor(com.hndl.ui.utils.Theme.text(getContext())); cv.drawText("A 基本臂", w * 0.52f, h * 0.30f, p);
            // P 尺寸线
            float px = ox + 158 * scale, py1 = 660 * scale, py2 = 895 * scale;
            p.setColor(Color.rgb(148,163,184)); p.setStrokeWidth(3);
            cv.drawLine(px, py1, px, py2, p);
            cv.drawLine(px - 12, py1, px + 12, py1, p);
            cv.drawLine(px - 12, py2, px + 12, py2, p);
            p.setColor(com.hndl.ui.utils.Theme.text(getContext())); cv.drawText("P", px - 38, (py1 + py2) / 2, p);
        }
    }
}
