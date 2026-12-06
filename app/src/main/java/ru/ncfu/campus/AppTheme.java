package ru.ncfu.campus;
import android.app.Activity;import android.content.*;import android.content.res.Configuration;import android.graphics.Color;
/** Persistent app-wide appearance preferences independent of account/session data. */
public final class AppTheme {
 public static final int SYSTEM=0,LIGHT=1,DARK=2,AMOLED=3,CUSTOM=4;private static final String PREF="appearance";
 private AppTheme(){}
 public static int mode(Context c){return c.getSharedPreferences(PREF,0).getInt("mode",SYSTEM);}public static void mode(Context c,int v){c.getSharedPreferences(PREF,0).edit().putInt("mode",v).apply();}
 public static int accent(Context c){return c.getSharedPreferences(PREF,0).getInt("accent",0);}public static void accent(Context c,int v){c.getSharedPreferences(PREF,0).edit().putInt("accent",v).apply();}
 public static int customColor(Context c){return c.getSharedPreferences(PREF,0).getInt("custom_color",Color.rgb(194,55,112));}public static void customColor(Context c,int color){c.getSharedPreferences(PREF,0).edit().putInt("custom_color",color).apply();}
 public static boolean contrast(Context c){return c.getSharedPreferences(PREF,0).getBoolean("contrast",false);}public static void contrast(Context c,boolean v){c.getSharedPreferences(PREF,0).edit().putBoolean("contrast",v).apply();}
 public static boolean dark(Context c){int m=mode(c);return m==DARK||m==AMOLED||(m==SYSTEM&&(c.getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES);}
 public static boolean amoled(Context c){return mode(c)==AMOLED;}
 public static int primary(Context c,boolean dark){switch(accent(c)){case 1:return dark?Color.rgb(103,221,156):Color.rgb(24,128,75);case 2:return dark?Color.rgb(214,174,255):Color.rgb(113,65,164);case 3:return dark?Color.rgb(255,167,151):Color.rgb(190,68,49);case CUSTOM:int value=customColor(c);return dark?mix(value,Color.WHITE,.34f):value;default:return dark?Color.rgb(153,196,255):Color.rgb(30,83,151);}}
 private static int mix(int from,int to,float amount){return Color.rgb((int)(Color.red(from)+(Color.red(to)-Color.red(from))*amount),(int)(Color.green(from)+(Color.green(to)-Color.green(from))*amount),(int)(Color.blue(from)+(Color.blue(to)-Color.blue(from))*amount));}
 public static String modeName(Context c){String[] a={"Как в системе","Светлая","Тёмная","Чёрная AMOLED"};return a[mode(c)];}public static String accentName(Context c){String[] a={"Синий","Изумрудный","Фиолетовый","Коралловый","Своя палитра"};int value=accent(c);return a[Math.max(0,Math.min(value,a.length-1))];}
 public static void apply(Activity a){a.setTheme(dark(a)?R.style.Theme_NcfuCampus_Dark:R.style.Theme_NcfuCampus);}
}
