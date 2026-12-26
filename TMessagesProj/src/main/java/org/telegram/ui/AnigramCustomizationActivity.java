package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AnigramCustomizationActivity extends BaseFragment {
    private static final String API_BASE = "https://rfgujzhganoqsuruxgoi.supabase.co/functions/v1/anigram-api";
    private static final String SUPABASE_PUBLISHABLE_KEY = "sb_publishable_J3KT0uxuVi7-VV0GgmNjFw_wKKY1_GC";
    private static final String PREFS = "anigram_private";
    private static final String SESSION_TOKEN = "session_token";
    private static final ExecutorService NETWORK = Executors.newSingleThreadExecutor();

    private TextView statusView;
    private Button connectButton;

    @Override
    public View createView(Context context) {
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setAllowOverlayTitle(true);
        actionBar.setTitle("Подключение Anigram");
        actionBar.setBackgroundColor(Theme.getColor(Theme.key_actionBarDefault));
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override public void onItemClick(int id) {
                if (id == -1) finishFragment();
            }
        });

        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        layout.setPadding(dp(24), dp(44), dp(24), dp(24));
        layout.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundGray));

        ImageView logo = new ImageView(context);
        logo.setImageResource(R.drawable.anigram_logo);
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        layout.addView(logo, new LinearLayout.LayoutParams(dp(64), dp(64)));

        TextView title = new TextView(context);
        title.setText("Anigram");
        title.setTextSize(24);
        title.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
        title.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(-1, -2);
        titleParams.topMargin = dp(14);
        layout.addView(title, titleParams);

        statusView = new TextView(context);
        statusView.setText("Проверяем подключение…");
        statusView.setTextSize(14);
        statusView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
        statusView.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(-1, -2);
        statusParams.topMargin = dp(12);
        statusParams.bottomMargin = dp(22);
        layout.addView(statusView, statusParams);

        connectButton = new Button(context);
        connectButton.setText("Авторизоваться через бота Anigram");
        layout.addView(connectButton, new LinearLayout.LayoutParams(-1, -2));
        connectButton.setOnClickListener(v -> startServerLogin(context));

        fragmentView = layout;
        checkStoredSession(context);
        return fragmentView;
    }

    private void checkStoredSession(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String token = prefs.getString(SESSION_TOKEN, "");
        if (token == null || token.isEmpty()) {
            updateConnectionUi(false, "Не подключён");
            return;
        }
        updateStatus("Проверяем сохранённую сессию…");
        NETWORK.execute(() -> {
            try {
                apiRequest("/profile/me", "GET", null, token);
                AndroidUtilities.runOnUIThread(() -> updateConnectionUi(true, "Подключён"));
            } catch (Exception e) {
                prefs.edit().remove(SESSION_TOKEN).apply();
                AndroidUtilities.runOnUIThread(() -> updateConnectionUi(false, "Не подключён"));
            }
        });
    }

    private void startServerLogin(Context context) {
        if (connectButton != null && !connectButton.isEnabled()) return;
        if (connectButton != null) connectButton.setEnabled(false);
        updateStatus("Создаём одноразовый запрос входа…");

        NETWORK.execute(() -> {
            try {
                JSONObject challenge = apiRequest("/auth/challenge", "POST", null);
                String code = challenge.getString("code");
                String botLink = challenge.getString("bot_link");
                Uri httpsBotLink = Uri.parse(botLink);
                String botUsername = httpsBotLink.getLastPathSegment();
                String startPayload = httpsBotLink.getQueryParameter("start");
                if (botUsername == null || botUsername.isEmpty() || startPayload == null || startPayload.isEmpty()) {
                    throw new Exception("Сервер вернул некорректную ссылку на бота.");
                }

                Uri telegramLink = new Uri.Builder()
                        .scheme("tg")
                        .authority("resolve")
                        .appendQueryParameter("domain", botUsername)
                        .appendQueryParameter("start", startPayload)
                        .build();

                AndroidUtilities.runOnUIThread(() -> {
                    try {
                        context.startActivity(new Intent(Intent.ACTION_VIEW, telegramLink));
                    } catch (Exception noTelegramApp) {
                        try {
                            context.startActivity(new Intent(Intent.ACTION_VIEW, httpsBotLink));
                        } catch (Exception e) {
                            updateConnectionUi(false, "Не удалось открыть бота");
                        }
                    }
                    updateStatus("Открой бота Anigram и нажми Start. Ожидаем подтверждение…");
                });

                SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
                for (int i = 0; i < 150 && !isFinished; i++) {
                    Thread.sleep(2000);
                    JSONObject poll = apiRequest("/auth/poll?code=" + code, "GET", null);
                    if (poll.optBoolean("ok") && poll.has("token")) {
                        String token = poll.getString("token");
                        JSONObject account = apiRequest("/profile/me", "GET", null, token);
                        String telegramId = account.getJSONObject("profile").getString("telegram_id");
                        prefs.edit().putString(SESSION_TOKEN, token).apply();
                        AndroidUtilities.runOnUIThread(() -> {
                            updateConnectionUi(true, "Подключён · Telegram ID " + telegramId);
                            Toast.makeText(context, "Аккаунт Anigram подключён", Toast.LENGTH_LONG).show();
                        });
                        return;
                    }
                }
                if (!isFinished) {
                    AndroidUtilities.runOnUIThread(() -> updateConnectionUi(false, "Время входа истекло"));
                }
            } catch (Exception e) {
                String message = e.getMessage() == null ? "Ошибка соединения с сервером" : e.getMessage();
                AndroidUtilities.runOnUIThread(() -> {
                    updateConnectionUi(false, "Не подключён");
                    if (getParentActivity() != null) {
                        new android.app.AlertDialog.Builder(getParentActivity())
                                .setTitle("Не удалось подключить Anigram")
                                .setMessage(message)
                                .setPositiveButton("Понятно", null)
                                .show();
                    }
                });
            }
        });
    }

    private void updateStatus(String value) {
        AndroidUtilities.runOnUIThread(() -> {
            if (statusView != null) statusView.setText(value);
        });
    }

    private void updateConnectionUi(boolean connected, String status) {
        if (statusView != null) statusView.setText(status);
        if (connectButton != null) {
            connectButton.setEnabled(!connected);
            connectButton.setText(connected ? "Аккаунт подключён" : "Авторизоваться через бота Anigram");
        }
    }

    private JSONObject apiRequest(String path, String method, JSONObject body) throws Exception {
        return apiRequest(path, method, body, null);
    }

    private JSONObject apiRequest(String path, String method, JSONObject body, String sessionToken) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(API_BASE + path).openConnection();
        connection.setRequestMethod(method);
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(20000);
        connection.setUseCaches(false);
        connection.setRequestProperty("apikey", SUPABASE_PUBLISHABLE_KEY);
        connection.setRequestProperty("Accept", "application/json");
        if (sessionToken != null) connection.setRequestProperty("Authorization", "Bearer " + sessionToken);
        if (body != null) {
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            try (OutputStream output = connection.getOutputStream()) {
                output.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }
        }
        int status = connection.getResponseCode();
        InputStream stream = status >= 200 && status < 400 ? connection.getInputStream() : connection.getErrorStream();
        StringBuilder response = new StringBuilder();
        if (stream != null) {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) response.append(line);
            }
        }
        connection.disconnect();
        JSONObject result = new JSONObject(response.length() == 0 ? "{}" : response.toString());
        if (status == 202) return result;
        if (status < 200 || status >= 300) throw new Exception(result.optString("error", "HTTP " + status));
        return result;
    }
}
