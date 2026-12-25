package org.telegram.ui;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AnigramSupportActivity extends BaseFragment {
    private static final String API = "https://rfgujzhganoqsuruxgoi.supabase.co/functions/v1/anigram-api";
    private static final String API_KEY = "sb_publishable_J3KT0uxuVi7-VV0GgmNjFw_wKKY1_GC";
    private static final ExecutorService NETWORK = Executors.newSingleThreadExecutor();
    private EditText amountInput, transactionInput;
    private TextView statusView;
    private String walletAddress = "";

    @Override
    public View createView(Context context) {
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setAllowOverlayTitle(true);
        actionBar.setTitle("Поддержка и Другое");
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override public void onItemClick(int id) { if (id == -1) finishFragment(); }
        });

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(AndroidUtilities.dp(20), AndroidUtilities.dp(24), AndroidUtilities.dp(20), AndroidUtilities.dp(28));
        root.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundGray));

        TextView intro = text(context, "Поддержите разработку Anigram и получите уникальный значок!", 18, true);
        intro.setGravity(Gravity.CENTER);
        root.addView(intro, match());

        TextView section = text(context, "ПОДДЕРЖКА (ANIGRAM)", 13, true);
        section.setPadding(0, AndroidUtilities.dp(28), 0, AndroidUtilities.dp(8));
        root.addView(section, match());

        amountInput = new EditText(context);
        amountInput.setSingleLine(true);
        amountInput.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        amountInput.setHint("Сумма в TON");
        root.addView(amountInput, match());

        Button tonkeeper = new Button(context);
        tonkeeper.setText("◈  Tonkeeper");
        root.addView(tonkeeper, match());
        tonkeeper.setOnClickListener(v -> openTonkeeper(context));

        transactionInput = new EditText(context);
        transactionInput.setSingleLine(true);
        transactionInput.setHint("Хэш транзакции после оплаты");
        transactionInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        root.addView(transactionInput, match());

        Button submit = new Button(context);
        submit.setText("Отправить платёж на проверку");
        root.addView(submit, match());
        submit.setOnClickListener(v -> submitPayment(context));

        statusView = text(context, "Загрузка реквизитов…", 13, false);
        root.addView(statusView, match());

        TextView settings = text(context, "НАСТРОЙКИ", 13, true);
        settings.setPadding(0, AndroidUtilities.dp(26), 0, AndroidUtilities.dp(8));
        root.addView(settings, match());

        Button export = new Button(context);
        export.setText("Экспортировать настройки");
        root.addView(export, match());
        export.setOnClickListener(v -> exportSettings(context));

        Button reset = new Button(context);
        reset.setText("Сбросить настройки Anigram");
        root.addView(reset, match());
        reset.setOnClickListener(v -> new android.app.AlertDialog.Builder(context)
                .setTitle("Сбросить настройки?")
                .setMessage("Все локальные переключатели Anigram будут возвращены к значениям по умолчанию.")
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сбросить", (d, w) -> {
                    context.getSharedPreferences("anigram_config", Context.MODE_PRIVATE).edit().clear().apply();
                    Toast.makeText(context, "Настройки сброшены", Toast.LENGTH_SHORT).show();
                }).show());

        fragmentView = root;
        loadWallet(context);
        return fragmentView;
    }

    private void loadWallet(Context context) {
        NETWORK.execute(() -> {
            try {
                JSONObject config = request("/support/config", "GET", null, session(context));
                walletAddress = config.getString("wallet");
                AndroidUtilities.runOnUIThread(() -> statusView.setText("Кошелёк поддержки загружен. Значок supporter выдаётся после проверки транзакции."));
            } catch (Exception e) {
                AndroidUtilities.runOnUIThread(() -> statusView.setText("TON-поддержка пока не настроена на сервере."));
            }
        });
    }

    private void openTonkeeper(Context context) {
        if (walletAddress.isEmpty()) {
            Toast.makeText(context, "Реквизиты поддержки пока не настроены.", Toast.LENGTH_LONG).show();
            return;
        }
        try {
            BigDecimal amount = new BigDecimal(amountInput.getText().toString().trim());
            if (amount.compareTo(BigDecimal.ZERO) <= 0 || amount.scale() > 9) throw new NumberFormatException();
            String nano = amount.movePointRight(9).setScale(0, RoundingMode.DOWN).toPlainString();
            String telegramId = String.valueOf(UserConfig.getInstance(currentAccount).getClientUserId());
            Uri payment = new Uri.Builder().scheme("ton").authority("transfer").appendPath(walletAddress)
                    .appendQueryParameter("amount", nano)
                    .appendQueryParameter("text", "Anigram supporter " + telegramId).build();
            context.startActivity(new Intent(Intent.ACTION_VIEW, payment));
        } catch (NumberFormatException e) {
            amountInput.setError("Введи корректную сумму TON (до 9 знаков после запятой)");
        } catch (Exception e) {
            Toast.makeText(context, "Не удалось открыть Tonkeeper.", Toast.LENGTH_LONG).show();
        }
    }

    private void submitPayment(Context context) {
        String hash = transactionInput.getText().toString().trim();
        String amountText = amountInput.getText().toString().trim();
        if (hash.isEmpty()) { transactionInput.setError("Введи хэш транзакции"); return; }
        try {
            BigDecimal amount = new BigDecimal(amountText);
            long nano = amount.movePointRight(9).setScale(0, RoundingMode.DOWN).longValueExact();
            if (nano <= 0) throw new NumberFormatException();
            JSONObject body = new JSONObject();
            body.put("currency", "TON");
            body.put("amount_nano", nano);
            body.put("transaction_hash", hash);
            NETWORK.execute(() -> {
                try {
                    request("/support/submit", "POST", body, session(context));
                    AndroidUtilities.runOnUIThread(() -> {
                        statusView.setText("Платёж отправлен на проверку. Значок supporter появится после подтверждения.");
                        Toast.makeText(context, "Платёж отправлен на проверку", Toast.LENGTH_LONG).show();
                    });
                } catch (Exception e) {
                    AndroidUtilities.runOnUIThread(() -> Toast.makeText(context, e.getMessage(), Toast.LENGTH_LONG).show());
                }
            });
        } catch (Exception e) {
            amountInput.setError("Введи корректную сумму TON");
        }
    }

    private void exportSettings(Context context) {
        SharedPreferences prefs = context.getSharedPreferences("anigram_config", Context.MODE_PRIVATE);
        StringBuilder data = new StringBuilder("Anigram settings\n");
        for (String key : prefs.getAll().keySet()) data.append(key).append("=").append(String.valueOf(prefs.getAll().get(key))).append("\n");
        android.content.Intent share = new android.content.Intent(android.content.Intent.ACTION_SEND);
        share.setType("text/plain");
        share.putExtra(android.content.Intent.EXTRA_SUBJECT, "Anigram settings");
        share.putExtra(android.content.Intent.EXTRA_TEXT, data.toString());
        context.startActivity(android.content.Intent.createChooser(share, "Экспорт настроек"));
    }

    private String session(Context context) {
        return context.getSharedPreferences("anigram_private", Context.MODE_PRIVATE).getString("session_token", "");
    }

    private JSONObject request(String path, String method, JSONObject body, String token) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(API + path).openConnection();
        c.setRequestMethod(method);
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        c.setRequestProperty("apikey", API_KEY);
        c.setRequestProperty("Accept", "application/json");
        if (token != null && !token.isEmpty()) c.setRequestProperty("Authorization", "Bearer " + token);
        if (body != null) {
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            try (OutputStream out = c.getOutputStream()) { out.write(body.toString().getBytes(StandardCharsets.UTF_8)); }
        }
        int code = c.getResponseCode();
        InputStream in = code >= 200 && code < 400 ? c.getInputStream() : c.getErrorStream();
        StringBuilder result = new StringBuilder();
        if (in != null) try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line; while ((line = reader.readLine()) != null) result.append(line);
        }
        c.disconnect();
        JSONObject json = new JSONObject(result.length() == 0 ? "{}" : result.toString());
        if (code < 200 || code >= 300) throw new Exception(json.optString("error", "HTTP " + code));
        return json;
    }

    private TextView text(Context c, String value, int size, boolean bold) {
        TextView t = new TextView(c);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        if (bold) t.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
        return t;
    }

    private LinearLayout.LayoutParams match() { return new LinearLayout.LayoutParams(-1, -2); }
}
