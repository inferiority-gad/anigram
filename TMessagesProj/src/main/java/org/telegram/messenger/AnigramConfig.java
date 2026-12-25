package org.telegram.messenger;
import android.content.Context;
public final class AnigramConfig {
    private static final String PREFS="anigram_config";
    private AnigramConfig(){}
    public static boolean isEnabled(String key){
        Context c=ApplicationLoader.applicationContext;
        return c!=null&&c.getSharedPreferences(PREFS,Context.MODE_PRIVATE).getBoolean(key,false);
    }
}