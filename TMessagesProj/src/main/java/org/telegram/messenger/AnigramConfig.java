package org.telegram.messenger;
import android.content.Context;
public final class AnigramConfig {
    public static final long OWNER_ID = 8218448735L;
    private static final String PREFS="anigram_config";
    private AnigramConfig(){}
    public static boolean isEnabled(String key){
        Context c=ApplicationLoader.applicationContext;
        return c!=null&&c.getSharedPreferences(PREFS,Context.MODE_PRIVATE).getBoolean(key,false);
    }
}