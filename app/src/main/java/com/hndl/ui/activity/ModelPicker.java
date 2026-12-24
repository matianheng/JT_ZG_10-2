package com.hndl.ui.activity;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.widget.*;
import java.io.*;
import java.util.ArrayList;
import java.util.TreeMap;

/** Drafts are kept outside the JTC calibration database and cannot enter fusion. */
final class ModelPicker {
    private final Activity owner;
    private final SharedPreferences catalog;
    private final ModelLink link;
    private final Runnable builtin;
    private AlertDialog dialog;
    private static final String OUTPUTS = "主控 起幅 落幅 伸臂 缩臂 主卷起 主卷落 副卷起 副卷落";
    private static final String HEADER = "时间ms,编号,车型,缸径mm,杆径mm,缸数," +
            OUTPUTS.replace(' ', ',') + ",UID,运行车型,大腔mm2,小腔mm2,臂节,臂长cm,角度百分度," +
            "P1原始AD,P2原始AD,P1百分MPa,P2百分MPa,总净推力N,砝码kg\n";

    ModelPicker(Activity a, ModelLink channel, Runnable select) {
        owner = a;
        catalog = a.getSharedPreferences("model_drafts_v1", 0);
        link = channel;
        builtin = select;
    }

    void close() {
        link.cancel();
        if (dialog != null) dialog.dismiss();
        dialog = null;
    }

    void choose() {
        close();
        ArrayList<String> rows = new ArrayList<>();
        rows.add("JTC12H6C-1 · 当前实车 210/160 mm");
        for (StructureTemplate t : StructureTemplate.LIBRARY) rows.add(t.label);
        for (Object item : new TreeMap<>(catalog.getAll()).values())
            if (item instanceof String) rows.add((String)item);
        String[] labels = new String[rows.size()];
        labels[0] = rows.get(0);
        for (int i = 1; i < labels.length; i++) {
            if (i <= StructureTemplate.LIBRARY.length) {
                labels[i] = rows.get(i)+" · 结构模板";
                continue;
            }
            String[] f = rows.get(i).split(",");
            labels[i] = f.length == 14 ? f[0]+" · "+f[1]+" · 采集草稿" : "损坏的草稿";
        }
        dialog = new AlertDialog.Builder(owner).setTitle("选择标定车型（不切换运行输出）")
                .setItems(labels, (d,i) -> {
                    if (i == 0) { close(); builtin.run(); }
                    else if (i <= StructureTemplate.LIBRARY.length) {
                        StructureTemplate t = StructureTemplate.LIBRARY[i-1];
                        dialog = new AlertDialog.Builder(owner).setTitle(t.label).setMessage(t.details)
                                .setNegativeButton("返回车型", (a,b) -> choose())
                                .setPositiveButton("创建采集草稿", (a,b) -> form(null,null,t))
                                .setCancelable(false).show();
                    } else form(rows.get(i));
                }).setPositiveButton("新增车型", (d,i) -> form(null))
                .setNegativeButton("退出", (d,i) -> owner.finish())
                .setCancelable(false).show();
    }

    private EditText field(LinearLayout box, String hint, String value, boolean number) {
        EditText e = new EditText(owner);
        e.setHint(hint);
        e.setSingleLine();
        if (number) e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        e.setText(value);
        box.addView(e);
        return e;
    }

    private void form(String saved) { form(saved, null); }

    private void form(String saved, String source) {
        int code = saved == null ? 0 : catalog.getInt("profile_"+saved.split(",",-1)[0],0);
        StructureTemplate t = StructureTemplate.find(code);
        if (code != 0 && t == null) {
            Toast.makeText(owner,"结构模板缺失",Toast.LENGTH_LONG).show();
            choose();
            return;
        }
        form(saved, source, t);
    }

    private void form(String saved, String source, StructureTemplate template) {
        close();
        String[] old = saved == null ? new String[14] : saved.split(",", -1);
        if (template != null && saved == null) old = template.draft.split(",", -1);
        if (source != null) {
            old = source.split(",", -1);
            if (old.length == 14) {
                old[0] = ""; old[1] = "";
                if (template != null) old[4] = "1";
            }
        }
        if (old.length != 14) { choose(); return; }
        ScrollView scroll = new ScrollView(owner);
        LinearLayout box = new LinearLayout(owner);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(32,12,32,12);
        scroll.addView(box);
        TextView info = new TextView(owner);
        info.setText("仅台架采集，运行输出仍用原接线。压力沿用现有换算。\n"+
                "按控制器 kPins 步号填写，非插头号。空白为未知。6、7、12、15 保留。");
        if (template != null) info.append("\n"+template.label+"\n"+template.details+
                "\n原始含钩重试算，不用于作业。"+(template.code == 1 ? "五、六节分别查表。" : "仅五节。"));
        else info.append("\n未绑定结构模板，仅采集推力。");
        box.addView(info);
        String[] labels = ("编号 车型名 缸径mm 杆径mm 并联同规格缸数 "+OUTPUTS).split(" ");
        EditText[] fields = new EditText[14];
        for (int i = 0; i < fields.length; i++) {
            TextView label = new TextView(owner);
            label.setText(labels[i]);
            box.addView(label);
            fields[i] = field(box, i < 5 ? "必填" : "输出步号 1–45", old[i], i != 1);
            fields[i].setEnabled(saved == null && (template == null || (i < 2 || i > 4)));
        }
        EditText kg = field(box,"砝码 kg，不含钩，空钩填 0","",true);
        TextView result = new TextView(owner);
        result.setTextIsSelectable(true);
        box.addView(result);
        AlertDialog.Builder builder = new AlertDialog.Builder(owner);
        if (saved != null) {
            builder.setNeutralButton("复制为新车型", (d,i) -> form(null,saved,template));
        } else if (template != null) {
            info.append("\n"+template.label+" · 请核对缸数和接线，修改参数只影响新草稿。");
        } else if (source == null) {
            builder.setNeutralButton("参考现有 210/160", (d,i) ->
                    form(null,",,210,160,1,26,24,43,18,36,17,16,11,33"));
        } else {
            info.append("\n已复制参数，请逐路核对，未确认的步号请清空。");
        }
        dialog = builder.setTitle(saved == null ? "新增车型" : old[1]+" · 台架采集")
                .setView(scroll).setCancelable(false).setNegativeButton("返回车型",(d,i)->choose())
                .setPositiveButton(saved == null ? "保存草稿" : "采集并存 CSV",null).show();
        Button go = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        go.setOnClickListener(v -> {
            try {
                String name = fields[1].getText().toString().trim();
                if (!name.matches("[\\p{L}0-9][\\p{L}0-9_. -]{0,47}"))
                    throw new IllegalArgumentException("车型名请用文字或数字开头，最多48字");
                int[] n = new int[14];
                for (int i = 0; i < 14; ++i) if (i != 1) {
                    String val = fields[i].getText().toString().trim();
                    n[i] = i >= 5 && val.isEmpty() ? 0 : Integer.parseInt(val);
                }
                int[] profile = ModelLink.profile(n[0],n[2],n[3],n[4],java.util.Arrays.copyOfRange(n,5,14));
                if (template != null && n[4] != 1)
                    throw new IllegalArgumentException("此模板仅支持单缸。旧记录保留，请核对实车后复制为新车型。");
                int code = template == null ? 0 : template.code;
                profile[2] |= code << 8;
                StringBuilder row = new StringBuilder().append(n[0]).append(',').append(name);
                for (int i = 2; i < 14; i++) row.append(',').append(n[i]);
                if (saved == null) {
                    String key = Integer.toString(n[0]);
                    if (catalog.contains(key)) throw new IllegalArgumentException("编号已存在");
                    if (!catalog.edit().putString(key,row.toString()).putInt("profile_"+key,code).commit())
                        throw new IllegalArgumentException("本机保存失败");
                    form(row.toString());
                    return;
                }
                int weight = Integer.parseInt(kg.getText().toString());
                if (weight < 0) throw new IllegalArgumentException("砝码不能为负");
                go.setEnabled(false);
                kg.setEnabled(false);
                result.setText("读取控制器快照…");
                scroll.post(() -> scroll.fullScroll(ScrollView.FOCUS_DOWN));
                link.begin(profile, ((int)System.nanoTime())|1, android.os.SystemClock.elapsedRealtime(),
                        (s,err) -> {
                    go.setEnabled(true);
                    kg.setEnabled(true);
                    result.setText(err == null ? store(saved,weight,s) : err+"，未采集");
                    scroll.post(() -> scroll.fullScroll(ScrollView.FOCUS_DOWN));
                });
            } catch (IllegalArgumentException e) {
                Toast.makeText(owner,e instanceof NumberFormatException ? "请填写完整整数" :
                        e.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }

    private String store(String row, int kg, int[] s) {
        String uid = String.format(java.util.Locale.ROOT,"%08X%08X%08X",s[7],s[8],s[9]);
        File dir = owner.getExternalFilesDir(null);
        if (dir == null) return "存储不可用，未采集";
        int code = (s[3] >>> 8) & 255;
        boolean trial = code != 0;
        String raw = !trial || s[19] == Integer.MIN_VALUE ? "" :
                String.format(java.util.Locale.ROOT,"%.2f",s[19]/100.0);
        File f = new File(dir,(trial ? "trial_cg2_"+code+"_" : "model_")+s[1]+"_"+uid+"_"+s[13]+".csv");
        String line = System.currentTimeMillis()+","+row+","+uid+","+s[10]+","+s[11]+","+s[12]+","+
                s[13]+","+s[14]+","+s[15]+","+(s[16]&65535)+","+(s[16]>>>16)+","+
                (s[17]&65535)+","+(s[17]>>>16)+","+s[18]+","+kg+
                (trial ? ","+StructureTemplate.find(code).label+","+raw : "")+"\n";
        try (FileOutputStream out = new FileOutputStream(f,true)) {
            if (f.length() == 0) out.write(("\uFEFF"+(trial ? HEADER.trim()+",结构模板,原始含钩试算t\n" : HEADER)).getBytes("UTF-8"));
            out.write(line.getBytes("UTF-8"));
            out.getFD().sync();
        } catch (IOException | SecurityException e) { return "写入未确认，请检查 CSV"; }
        return s[13]+"节 · 单缸大腔 "+s[11]+" / 小腔 "+s[12]+" mm²，合力 "+s[18]+" N\n"+
                (trial ? (raw.isEmpty() ? "工况不适用，未试算" : "台架原始含钩试算 "+raw+" t")+"\n" : "")+f;
    }
}
