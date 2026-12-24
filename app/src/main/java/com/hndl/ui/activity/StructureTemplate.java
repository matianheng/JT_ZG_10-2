package com.hndl.ui.activity;

/** 2026-12-24 照片转录。只用于创建台架草稿，不能代替厂家额定表或单车标定。 */
final class StructureTemplate {
    private static final String ROPE12 = "单绳 2.85 t，钢绳 0.6932 kg/m，主6副1，270 bar";
    private static final String H6B = "主臂 8.8 m / 4.756 t，CG 4.46/-0.1 m\n"+
            "六节 40 m → CG 15.41 m，五节 33.76 m → CG 14.8 m\n"+
            "节重(t) 基本1.003 一0.732 二0.692 三0.565 四0.453 五0.449\n"+
            "A8.8 B4.9 C1.8 D0.385 E0.8 F1.5 G0.338 H0 I0.994 K0.427 L0.75 M0.29\n"+
            "沿用12H6接线模板。杆径与现有160 mm配置不同，请核实。";
    private static final String H5C = "主臂 8.9 m / 4.446 t，CG 4.555/0.105 m\n"+
            "臂长→CG(m) 14.12→6.494，19.34→8.485，24.56→10.398，29.78→12.305，35→14.176\n"+
            "节重(t) 原表基本4.446 一1.01 二0.753 三0.687 四0.499 五0.498，基本项与总重相同，待核\n"+
            "A8.9 B4.9 C1.8 D0.385 E0.8 F1.5 G0.275 H0 I0.222 K0.433 L0.751 M0.29 P2.36 "+
            "T/U0.613 V/W0.33 Y/Z0.009\n副臂栏空白，接线未确认。";

    private static final String ROPE10 = "主单绳 2.06 t，副单绳 2.5 t，钢绳 0.4957 kg/m，主6副1，270 bar";
    private static final String H5B10 = "主臂 8.7 m / 3.762 t，CG 4.367/0.13 m，34 m → CG 12.271 m\n"+
            "节重(t) 一0.887 二0.651 三0.589 四0.42 五0.382\n"+
            "A8.7 B4.61 C1.7 D0.35 E-0.75 F1.4 G0.31 H0 I0.224 K0.38 L0.71 M0.112 P2.172\n"+
            "接线未确认。重心X按端点插值，油缸下铰Y暂按−0.75 m，未计D和重心Y偏移。";

    static final StructureTemplate[] LIBRARY = {
        new StructureTemplate(1,"JTC12H6B",210,170,"0.3953",ROPE12,H6B,"26,24,43,18,36,17,16,11,33"),
        new StructureTemplate(2,"JTC12H5C-1 简化缸",200,160,"0.38",ROPE12,H5C,",,,,,,,,"),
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
        details = "照片转录 2026-12-24 · 仅供采集\n"+rope+"\n油缸重 "+mass+" t\n"+body;
        // 留空单车编号及并联缸数，由现场确认。未知输出留空。
        draft = ","+name+","+bore+","+rod+",,"+pins;
    }
}
