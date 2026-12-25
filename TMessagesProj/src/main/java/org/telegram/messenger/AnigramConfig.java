package org.telegram.messenger;
import android.content.Context;
public final class AnigramConfig {
    public static final long OWNER_ID = 8218448735L;
    private static final String PREFS="anigram_config";
    private AnigramConfig(){}
    public static boolean isEnabled(String key) {
        return getBoolean(key, false);
    }
    public static boolean getBoolean(String key, boolean fallback) {
        Context c = ApplicationLoader.applicationContext;
        return c != null && c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(key, fallback);
    }
    public static void setBoolean(String key, boolean value) {
        Context c = ApplicationLoader.applicationContext;
        if (c != null) c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(key, value).apply();
    }
    public static int getInt(String key, int fallback) {
        Context c = ApplicationLoader.applicationContext;
        return c == null ? fallback : c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(key, fallback);
    }
    public static void setInt(String key, int value) {
        Context c = ApplicationLoader.applicationContext;
        if (c != null) c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(key, value).apply();
    }
    public static void setString(String key, String value) {
        Context c = ApplicationLoader.applicationContext;
        if (c != null) c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(key, value).apply();
    }
    public static String getString(String key, String fallback) {
        Context c = ApplicationLoader.applicationContext;
        return c == null ? fallback : c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(key, fallback);
    }
    public static void clearString(String key) {
        Context c = ApplicationLoader.applicationContext;
        if (c != null) c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(key).apply();
    }
}