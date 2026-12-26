package org.telegram.messenger;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ImageSpan;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class AnigramBadgeController {
    private static final String API = "https://rfgujzhganoqsuruxgoi.supabase.co/functions/v1/anigram-api";
    private static final String API_KEY = "sb_publishable_J3KT0uxuVi7-VV0GgmNjFw_wKKY1_GC";
    private static final ExecutorService NETWORK = Executors.newSingleThreadExecutor();
    private static final ConcurrentHashMap<Long, String> CACHE = new ConcurrentHashMap<>();
    private static final Set<Long> LOADING = ConcurrentHashMap.newKeySet();
    private static final ConcurrentHashMap<Long, String> BUILTIN = new ConcurrentHashMap<>();
    private static final String[] OFFICIAL_USERNAMES = {"anigram_official", "AnigramReleases", "anigramchat"};

    private AnigramBadgeController() { }

    private static boolean isOfficialUsername(String username) {
        if (username == null || username.isEmpty()) return false;
        for (String official : OFFICIAL_USERNAMES) {
            if (official.equalsIgnoreCase(username)) return true;
        }
        return false;
    }

    private static String builtInBadge(long peerId) {
        if (peerId == AnigramConfig.OWNER_ID) return "developer";
        String cached = BUILTIN.get(peerId);
        if (cached != null) return cached;
        try {
            TLObject peer = MessagesController.getInstance(UserConfig.selectedAccount).getUserOrChat(peerId);
            String username = null;
            if (peer instanceof TLRPC.User) {
                username = ((TLRPC.User) peer).username;
            } else if (peer instanceof TLRPC.Chat) {
                username = ((TLRPC.Chat) peer).username;
            }
            if (isOfficialUsername(username)) {
                BUILTIN.put(peerId, "official");
                return "official";
            }
        } catch (Exception ignored) { }
        return null;
    }

    private static final java.util.concurrent.CopyOnWriteArrayList<Runnable> BADGE_REFRESH_LISTENERS = new java.util.concurrent.CopyOnWriteArrayList<>();
    private static final java.util.concurrent.atomic.AtomicInteger OFFICIAL_LOOKUPS_LEFT = new java.util.concurrent.atomic.AtomicInteger(3);
    private static volatile boolean officialLookupsStarted;
    private static volatile boolean officialLookupsDone;

    private static void resolveOfficialUsernames(Runnable changed) {
        if (officialLookupsDone) return;
        if (changed != null) BADGE_REFRESH_LISTENERS.addIfAbsent(changed);
        synchronized (AnigramBadgeController.class) {
            if (officialLookupsStarted || officialLookupsDone) return;
            officialLookupsStarted = true;
        }
        MessagesController controller = MessagesController.getInstance(UserConfig.selectedAccount);
        for (String username : OFFICIAL_USERNAMES) {
            try {
                controller.getUserNameResolver().resolve(username, peerId -> {
                    if (peerId != null) {
                        BUILTIN.put(peerId, "official");
                        for (Runnable refresh : BADGE_REFRESH_LISTENERS) {
                            AndroidUtilities.runOnUIThread(refresh);
                        }
                    }
                    if (OFFICIAL_LOOKUPS_LEFT.decrementAndGet() == 0) {
                        officialLookupsDone = true;
                        BADGE_REFRESH_LISTENERS.clear();
                    }
                });
            } catch (Exception ignored) {
                if (OFFICIAL_LOOKUPS_LEFT.decrementAndGet() == 0) {
                    officialLookupsDone = true;
                    BADGE_REFRESH_LISTENERS.clear();
                }
            }
        }
    }

    public static void clearCachedBadge(Context context, long peerId) {
        if (peerId == 0 || context == null) return;
        CACHE.remove(peerId);
        LOADING.remove(peerId);
        context.getSharedPreferences("anigram_badges", Context.MODE_PRIVATE).edit().remove(String.valueOf(peerId)).apply();
        load(context.getApplicationContext(), peerId, null);
    }

    public static String getBadgeCode(Context context, long peerId) {
        if (peerId == 0) return null;
        String builtin = builtInBadge(peerId);
        if (builtin != null) return builtin;
        String code = CACHE.get(peerId);
        if (code == null && context != null) code = context.getSharedPreferences("anigram_badges", Context.MODE_PRIVATE).getString(String.valueOf(peerId), null);
        if (code == null) load(context == null ? null : context.getApplicationContext(), peerId, null);
        return code;
    }

    public static CharSequence decorate(Context context, long peerId, CharSequence name, Runnable changed) {
        if (peerId == 0 || name == null) return name;
        resolveOfficialUsernames(changed);
        String builtin = builtInBadge(peerId);
        String code = builtin != null ? builtin : CACHE.get(peerId);
        if (code == null && context != null) {
            code = context.getSharedPreferences("anigram_badges", Context.MODE_PRIVATE).getString(String.valueOf(peerId), null);
            if (code != null) CACHE.put(peerId, code);
        }
        if (builtin != null && context != null) context.getSharedPreferences("anigram_badges", Context.MODE_PRIVATE).edit().putString(String.valueOf(peerId), builtin).apply();

        boolean localPremium = peerId == UserConfig.getInstance(UserConfig.selectedAccount).getClientUserId()
                && AnigramConfig.isEnabled("general_local_premium");
        CharSequence result = name;
        if (!"none".equals(code) && code == null) {
            load(context == null ? null : context.getApplicationContext(), peerId, changed);
        } else if (code != null && !"none".equals(code)) {
            try {
                int role = badgeRole(code);
                if (role >= 0) result = appendBadge(result, role);
            } catch (Exception ignored) { }
        }
        if (localPremium) result = appendBadge(result, org.telegram.ui.Components.AnigramBadgeDrawable.LOCAL_PREMIUM);
        return result;
    }

    private static CharSequence appendBadge(CharSequence name, int role) {
        try {
            Drawable icon = new org.telegram.ui.Components.AnigramBadgeDrawable(role, AndroidUtilities.dp(18));
            icon = icon.mutate();
            int size = AndroidUtilities.dp(18);
            icon.setBounds(0, 0, size, size);
            SpannableStringBuilder out = new SpannableStringBuilder(name);
            int start = out.length();
            out.append(" \uFFFC");
            out.setSpan(new ImageSpan(icon, ImageSpan.ALIGN_BASELINE), start + 1, start + 2, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            return out;
        } catch (Exception ignored) {
            return name;
        }
    }

    private static int badgePriority(String code) {
        if ("developer".equals(code)) return 7;
        if ("official".equals(code)) return 6;
        if ("founder".equals(code)) return 5;
        if ("verified".equals(code)) return 4;
        if ("tester".equals(code)) return 3;
        if ("early_supporter".equals(code)) return 2;
        if ("supporter".equals(code)) return 1;
        return 0;
    }

    private static int badgeRole(String code) {
        if ("developer".equals(code)) return org.telegram.ui.Components.AnigramBadgeDrawable.DEVELOPER;
        if ("official".equals(code)) return org.telegram.ui.Components.AnigramBadgeDrawable.OFFICIAL;
        if ("tester".equals(code)) return org.telegram.ui.Components.AnigramBadgeDrawable.TESTER;
        if ("supporter".equals(code)) return org.telegram.ui.Components.AnigramBadgeDrawable.SUPPORTER;
        if ("verified".equals(code)) return org.telegram.ui.Components.AnigramBadgeDrawable.VERIFIED;
        if ("founder".equals(code)) return org.telegram.ui.Components.AnigramBadgeDrawable.FOUNDER;
        if ("early_supporter".equals(code)) return org.telegram.ui.Components.AnigramBadgeDrawable.EARLY_SUPPORTER;
        return -1;
    }

    private static void load(Context context, long peerId, Runnable changed) {
        if (context == null || !LOADING.add(peerId)) return;
        String token = context.getSharedPreferences("anigram_private", Context.MODE_PRIVATE).getString("session_token", "");
        if (token == null || token.isEmpty()) { LOADING.remove(peerId); return; }
        NETWORK.execute(() -> {
            String selected = null;
            boolean lookupSucceeded = false;
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(API + "/badges/lookup?peer_ids=" + peerId).openConnection();
                c.setConnectTimeout(10000);
                c.setReadTimeout(12000);
                c.setRequestProperty("apikey", API_KEY);
                c.setRequestProperty("Authorization", "Bearer " + token);
                int status = c.getResponseCode();
                InputStream in = status >= 200 && status < 300 ? c.getInputStream() : c.getErrorStream();
                StringBuilder body = new StringBuilder();
                if (in != null) try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                    String line; while ((line = reader.readLine()) != null) body.append(line);
                }
                c.disconnect();
                if (status >= 200 && status < 300) {
                    lookupSucceeded = true;
                    JSONArray badges = new JSONObject(body.toString()).optJSONArray("badges");
                    if (badges != null) for (int i = 0; i < badges.length(); i++) {
                        JSONObject item = badges.optJSONObject(i);
                        if (item != null && String.valueOf(peerId).equals(item.optString("peer_id"))) {
                            String candidate = item.optString("badge_code");
                            if (badgePriority(candidate) > badgePriority(selected)) selected = candidate;
                        }
                    }
                }
            } catch (Exception ignored) {
            } finally {
                if (lookupSucceeded) {
                    if (selected == null) selected = "none";
                    CACHE.put(peerId, selected);
                    context.getSharedPreferences("anigram_badges", Context.MODE_PRIVATE).edit().putString(String.valueOf(peerId), selected).apply();
                    AndroidUtilities.runOnUIThread(() -> { if (changed != null) changed.run(); });
                }
                LOADING.remove(peerId);
            }
        });
    }
}
