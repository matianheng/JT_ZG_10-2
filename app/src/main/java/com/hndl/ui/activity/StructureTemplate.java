package com.hndl.ui.activity;

/** 2026-12-24 照片转录。只用于创建台架草稿，不能代替厂家额定表或单车标定。 */
final class StructureTemplate {
    private static final String ROPE12 = "主副单绳 2.85 t，钢绳 0.6932 kg/m，主6副1，270 bar";
    private static final String H6B = "全缩 8.8 m，整臂按 4.756 t，重心 X/Y 4.46/−0.1 m\n"+
            "五节臂长→重心X(m) 13.79→6.58，18.78→8.69，23.78→10.79，28.77→12.9，33.76→14.8\n"+
            "六节臂长→重心X(m) 15.04→6.7，21.28→8.93，27.52→11.16，33.76→13.38，40→15.41\n"+
            "节重(t) 基本1.003 一0.732 二0.692 三0.565 四0.453 五0.4469，合计与整臂差0.8641 t\n"+
            "A8.8 B4.9 C1.8 D0.385 E0.8 F1.5 G0.338 H0 I0.994 K0.427 L0.75 M0.79 P空白 "+
            "T/U0.613 V/W0.33 Y/Z0.008（T/U及Y/Z待核）\n"+
            "沿用12H6接线模板。杆径170 mm，区别于实验车160 mm。";
    private static final String H5C = "全缩 8.9 m，整臂按首行 4.446 t，重心 X/Y 4.555/0.105 m\n"+
            "臂长→重心X(m) 14.12→6.494，19.34→8.485，24.56→10.398，29.78→12.305，35→14.176\n"+
            "重心Y(m) 0.105、0.105、0.106、0.107、0.107、0.107\n"+
            "节重(t) 原表基本4.446 一1.01 二0.753 三0.687 四0.499 五0.498，基本项与总重相同，待核\n"+
            "A8.9 B4.9 C1.8 D0.385 E0.8 F1.5 G0.275 H0 I0.222 K0.433 L0.751 M0.29 P2.36 "+
            "T/U0.613 V/W0.33 Y/Z0.009\n借用JTC12H5主臂参数，副臂栏空白，接线未确认。";

    private static final String ROPE10 = "主单绳 2.06 t，副单绳 2.5 t（主副待核，不用于限载），钢绳 0.4957 kg/m，主6副1，270 bar";
    private static final String H5B10 = "全缩 8.7 m，整臂 3.762 t，重心 X/Y 4.367/0.13 m\n"+
            "臂长→重心X(m) 13.76→5.928，18.82→7.514，28.94→10.685，34→12.271\n"+
            "23.88 m 的 9.099 存疑，暂用18.82与28.94两点插值。\n"+
            "节重(t) 一0.887 二0.651 三0.589 四0.42 五0.382，基本臂3.761疑为总重\n"+
            "A8.7 B4.61 C1.7 D0.35 E-0.75 F1.4 G0.31 H0 I0.224 K0.38（待核）L0.71 M0.112 P2.172 "+
            "T/U-0.588 V/W0.285 Y/Z0.019\n"+
            "缺第5、6页，节数、尺寸代号与接线待核，油缸下铰Y暂按−0.75 m。";

    static final StructureTemplate[] LIBRARY = {
        new StructureTemplate(1,"JTC12H6B",210,170,"0.3953",ROPE12,H6B,"26,24,43,18,36,17,16,11,33"),
        new StructureTemplate(2,"JTC12H5C-1A 简化缸",200,160,"0.38",ROPE12,H5C,",,,,,,,,"),
        new StructureTemplate(3,"JTC12H5C-1 正常缸",210,160,"0.381",ROPE12,H5C,",,,,,,,,"),
        new StructureTemplate(4,"JTC10H5B",180,150,"0.355",ROPE10,H5B10,",,,,,,,,")
    };

    final String label, details, draft;
    final int code;
    static StructureTemplate find(int code) {
        for (StructureTemplate t : LIBRARY) if (t.code == code) return t;
        return null;
    }
    private StructureTemplate(int code, String name, int bore, int rod, String mass, String rope, String body, String pins) {
        this.code = code;
        label = name+" · "+bore+"/"+rod+" mm";
        details = "结构汇总 2026-12-24 · 台架试算\n"+rope+"\n单缸，油缸重 "+mass+" t\n"+body+
                "\n按整臂重心X分段插值，未计D和重心Y偏移，不另加分节重量。";
        // 保留模板编号以兼容历史草稿。三份第2页均为一支变幅缸。
        draft = ","+name+","+bore+","+rod+",1,"+pins;
    }
}
