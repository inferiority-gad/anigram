package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;

public class AnigramCustomizationActivity extends BaseFragment {

    private static final String TON_WALLET = "UQDWHzn2ykt8z0BE0kMydxj89ttf1wJfIIyEqUcZYDmegfwK";
    private static final String API_BASE = "https://rfgujzhganoqsuruxgoi.supabase.co/functions/v1/anigram-api";
    private static final String SUPABASE_PUBLISHABLE_KEY = "sb_publishable_J3KT0uxuVi7-VV0GgmNjFw_wKKY1_GC";
    private static final String PREFS = "anigram_private";
    private static final String SESSION_TOKEN = "session_token";
    private static final ExecutorService NETWORK = Executors.newSingleThreadExecutor();

    @Override
    public View createView(Context context) {
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setAllowOverlayTitle(true);
        actionBar.setTitle("Anigram");
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                }
            }
        });

        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundGray));
        fragmentView = layout;

        addText(context, layout, "ANIGRAM", 22, true, dp(22), dp(22), dp(8), dp(4));
        addText(context, layout,
                "Пять основных направлений проекта. Рабочие локальные настройки отмечены отдельно; функции, которым нужен сервер, не выдаются за готовые.",
                14, false, dp(22), dp(0), dp(18), dp(18));

        addSection(context, layout, "1. Оформление Anigram",
                "Темы и внешний вид чатов", "Открыть настройки тем", () ->
                        presentFragment(new ThemeActivity(ThemeActivity.THEME_TYPE_BASIC)));

        addSection(context, layout, "Подключить сервер Anigram",
                "Безопасный вход через Telegram-бота",
                "Создаст одноразовый код и откроет официального бота Anigram. После подтверждения сервер выдаст сессию. Токен хранится только в данных приложения.",
                () -> startServerLogin(context));

        addSection(context, layout, "2. Anigram Profile",
                "Профиль, обложка, статусы и значки",
                "Серверная база готова. После настройки Telegram-бота и подключения аккаунта включим синхронизацию профиля и статусов.",
                null);

        addSection(context, layout, "3. Ghost Mode",
                "Приватность и контроль активности",
                "Пока не активирован. Нельзя честно обещать скрытие прочтения или присутствия только переключателем в приложении: такие возможности зависят от серверных правил Telegram.",
                null);

        addSection(context, layout, "4. Anigram Support",
                "Поддержка проекта через TON",
                "Кошелёк поддержки: " + TON_WALLET + "\nНажми, чтобы скопировать адрес. Автоматическая выдача Supporter появится после серверной проверки платежей.",
                () -> {
                    ClipboardManager clipboard = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
                    if (clipboard != null) {
                        clipboard.setPrimaryClip(ClipData.newPlainText("Anigram TON wallet", TON_WALLET));
                        Toast.makeText(context, "TON-адрес скопирован", Toast.LENGTH_SHORT).show();
                    }
                });

        addSection(context, layout, "5. Панель владельца",
                "Управление статусами, поддержкой и пользователями",
                "Панель пока закрыта до подключения серверной авторизации. Не будем защищать её одним скрытым пунктом или ID внутри APK — это небезопасно.",
                null);

        return fragmentView;
    }

    private void addSection(Context context, LinearLayout parent, String title,
                            String subtitle, String details, Runnable action) {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(15), dp(18), dp(15));
        card.setBackground(Theme.createRoundRectDrawable(dp(12),
                Theme.getColor(Theme.key_windowBackgroundWhite)));
        card.setClickable(action != null);
        card.setFocusable(action != null);
        if (action != null) {
            card.setBackground(Theme.createSelectorDrawable(Theme.getColor(Theme.key_listSelector)));
            card.setOnClickListener(v -> action.run());
        } else {
            card.setOnClickListener(v -> showDetails(context, title, details));
        }

        TextView heading = new TextView(context);
        heading.setText(title);
        heading.setTextSize(16);
        heading.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
        heading.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        card.addView(heading, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        TextView description = new TextView(context);
        description.setText(subtitle);
        description.setTextSize(13);
        description.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteHintText));
        description.setPadding(0, dp(5), 0, 0);
        card.addView(description, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        TextView status = new TextView(context);
        status.setText(action != null ? "Открыть настройки  ›" : "Подробнее · требуется разработка");
        status.setTextSize(12);
        status.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlueText));
        status.setPadding(0, dp(9), 0, 0);
        card.addView(status, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.setMargins(dp(16), 0, dp(16), dp(9));
        parent.addView(card, params);
    }


    private void startServerLogin(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String savedToken = prefs.getString(SESSION_TOKEN, null);
        if (savedToken != null && !savedToken.isEmpty()) {
            new android.app.AlertDialog.Builder(context)
                    .setTitle("Anigram")
                    .setMessage("Сессия Anigram уже сохранена на этом устройстве. Для повторного подключения создай новую сессию после её завершения.")
                    .setPositiveButton("Понятно", null)
                    .show();
            return;
        }

        Toast.makeText(context, "Создаём безопасный вход…", Toast.LENGTH_SHORT).show();
        NETWORK.execute(() -> {
            try {
                JSONObject challenge = apiRequest("/auth/challenge", "POST", null);
                String code = challenge.getString("code");
                String botLink = challenge.getString("bot_link");
                AndroidUtilities.runOnUIThread(() -> {
                    try {
                        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(botLink));
                        context.startActivity(intent);
                        Toast.makeText(context, "Нажми Start в боте Anigram. Ожидаем подтверждение…", Toast.LENGTH_LONG).show();
                    } catch (Exception e) {
                        Toast.makeText(context, "Не удалось открыть Telegram-бота", Toast.LENGTH_LONG).show();
                    }
                });

                for (int i = 0; i < 150; i++) {
                    Thread.sleep(2000);
                    JSONObject poll = apiRequest("/auth/poll?code=" + code, "GET", null);
                    if (poll.optBoolean("ok") && poll.has("token")) {
                        String token = poll.getString("token");
                        JSONObject account = apiRequest("/profile/me", "GET", null, token);
                        String telegramId = account.getJSONObject("profile").getString("telegram_id");
                        prefs.edit().putString(SESSION_TOKEN, token).apply();
                        AndroidUtilities.runOnUIThread(() ->
                                Toast.makeText(context, "Anigram подключён · Telegram ID " + telegramId, Toast.LENGTH_LONG).show());
                        return;
                    }
                }
                AndroidUtilities.runOnUIThread(() ->
                        Toast.makeText(context, "Время входа истекло. Попробуй ещё раз.", Toast.LENGTH_LONG).show());
            } catch (Exception e) {
                String message = e.getMessage() == null ? "Ошибка соединения с сервером" : e.getMessage();
                AndroidUtilities.runOnUIThread(() ->
                        new android.app.AlertDialog.Builder(context)
                                .setTitle("Не удалось подключить Anigram")
                                .setMessage(message)
                                .setPositiveButton("Понятно", null)
                                .show());
            }
        });
    }

    private JSONObject apiRequest(String path, String method, JSONObject body) throws Exception {
        return apiRequest(path, method, body, null);
    }

    private JSONObject apiRequest(String path, String method, JSONObject body, String sessionToken) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(API_BASE + path).openConnection();
        connection.setRequestMethod(method);
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(20000);
        connection.setRequestProperty("apikey", SUPABASE_PUBLISHABLE_KEY);
        connection.setRequestProperty("Accept", "application/json");
        if (sessionToken != null) connection.setRequestProperty("Authorization", "Bearer " + sessionToken);
        if (body != null) {
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            byte[] bytes = body.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
            connection.getOutputStream().write(bytes);
        }
        int status = connection.getResponseCode();
        InputStream stream = status >= 200 && status < 400 ? connection.getInputStream() : connection.getErrorStream();
        StringBuilder response = new StringBuilder();
        if (stream != null) {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, java.nio.charset.StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) response.append(line);
            }
        }
        connection.disconnect();
        JSONObject result = new JSONObject(response.toString().isEmpty() ? "{}" : response.toString());
        if (status == 202) return result;
        if (status < 200 || status >= 300) {
            throw new Exception(result.optString("error", "HTTP " + status));
        }
        return result;
    }

    private void showDetails(Context context, String title, String details) {
        new android.app.AlertDialog.Builder(context)
                .setTitle(title)
                .setMessage(details)
                .setPositiveButton("Понятно", null)
                .show();
    }

    private void addText(Context context, LinearLayout parent, String value, int size,
                         boolean bold, int left, int top, int right, int bottom) {
        TextView text = new TextView(context);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        if (bold) {
            text.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
        }
        text.setGravity(Gravity.START);
        text.setPadding(left, top, right, bottom);
        parent.addView(text, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    }
}
