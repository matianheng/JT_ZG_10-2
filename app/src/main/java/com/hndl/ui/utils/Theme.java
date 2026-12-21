package com.hndl.ui.utils;
import android.content.Context;
public class Theme {
    public static boolean dark(Context c){ return c.getSharedPreferences("theme",0).getBoolean("dark",true); }
    public static void setDark(Context c,boolean d){ c.getSharedPreferences("theme",0).edit().putBoolean("dark",d).apply(); }
    public static int bg(Context c){ return dark(c)?0xFF020C1E:0xFFEEF3F8; }
    public static int panel(Context c){ return dark(c)?0xFF062042:0xFFFFFFFF; }
    public static int text(Context c){ return dark(c)?0xFFEAF4FF:0xFF1A2433; }
    public static int dim(Context c){ return dark(c)?0xFF9DB9D9:0xFF5A6B80; }
    public static int accent(Context c){ return dark(c)?0xFF22B8FF:0xFF1F6FEB; }
}
