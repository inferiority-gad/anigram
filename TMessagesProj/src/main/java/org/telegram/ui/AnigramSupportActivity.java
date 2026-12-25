package org.telegram.ui;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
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
import org.telegram.ui.Cells.HeaderCell;
import org.telegram.ui.Cells.TextCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;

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
    private static final String WALLET_ADDRESS = "UQDWHzn2ykt8z0BE0kMydxj89ttf1wJfIIyEqUcZYDmegfwK";

    @Override
    public View createView(Context context) {
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setAllowOverlayTitle(true);
        actionBar.setTitle("Поддержка и Другое");
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override public void onItemClick(int id) { if (id == -1) finishFragment(); }
        });

        LinearLayout root=new LinearLayout(context); root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundGray));
        HeaderCell h=new HeaderCell(context); h.setText("ПОДДЕРЖКА ANIGRAM"); root.addView(h,match());
        TextCell ton=new TextCell(context); ton.setTextAndIcon("Tonkeeper",R.drawable.anigram_ton_icon,true); root.addView(ton,match()); ton.setOnClickListener(v->showPaymentDialog(context));
        TextInfoPrivacyCell info=new TextInfoPrivacyCell(context); info.setText("Поддержите разработку Anigram и получите уникальный значок supporter в профиль!\nTON-кошелёк: "+WALLET_ADDRESS+"\nПосле оплаты отправь хэш транзакции на проверку."); root.addView(info,match());
        statusView=new TextView(context); statusView.setText("Значок supporter выдаётся после подтверждения платежа."); statusView.setTextSize(13); statusView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText)); statusView.setPadding(AndroidUtilities.dp(16),AndroidUtilities.dp(8),AndroidUtilities.dp(16),AndroidUtilities.dp(8)); root.addView(statusView,match());
        HeaderCell sh=new HeaderCell(context); sh.setText("НАСТРОЙКИ"); root.addView(sh,match());
        TextCell export=new TextCell(context); export.setTextAndIcon("Экспортировать настройки",R.drawable.msg_share,true); root.addView(export,match()); export.setOnClickListener(v->exportSettings(context));
        TextCell reset=new TextCell(context); reset.setTextAndIcon("Сбросить настройки",R.drawable.msg_delete,true); root.addView(reset,match()); reset.setOnClickListener(v->new android.app.AlertDialog.Builder(context).setTitle("Сбросить настройки?").setMessage("Все локальные переключатели будут сброшены.").setNegativeButton("Отмена",null).setPositiveButton("Сбросить",(dialog,which)->{context.getSharedPreferences("anigram_config",Context.MODE_PRIVATE).edit().clear().apply();Toast.makeText(context,"Настройки сброшены",Toast.LENGTH_SHORT).show();}).show());
        TextCell delete=new TextCell(context); delete.setTextAndIcon("Удалить аккаунт",R.drawable.msg_delete,false); root.addView(delete,match()); delete.setOnClickListener(v -> presentFragment(new PrivacySettingsActivity()));
        fragmentView = root;
        return fragmentView;
    }

    private void showPaymentDialog(Context context) {
        String[] choices = {"1 TON", "3 TON", "5 TON", "Своя сумма"};
        new android.app.AlertDialog.Builder(context).setTitle("Поддержать Anigram")
                .setItems(choices, (dialog, which) -> {
                    String preset = which == 0 ? "1" : which == 1 ? "3" : which == 2 ? "5" : "";
                    showPaymentForm(context, preset);
                }).setNegativeButton("Закрыть", null).show();
    }

    private void showPaymentForm(Context context, String preset) {
        LinearLayout form = new LinearLayout(context);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(AndroidUtilities.dp(20), AndroidUtilities.dp(8), AndroidUtilities.dp(20), 0);
        amountInput = new EditText(context);
        amountInput.setSingleLine(true);
        amountInput.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        amountInput.setHint("Сумма в TON");
        amountInput.setText(preset);
        form.addView(amountInput, match());
        transactionInput = new EditText(context);
        transactionInput.setSingleLine(true);
        transactionInput.setHint("Хэш транзакции");
        form.addView(transactionInput, match());
        new android.app.AlertDialog.Builder(context).setTitle("Платёж TON").setView(form)
                .setPositiveButton("Открыть в Tonkeeper", (d, w) -> openTonkeeper(context))
                .setNeutralButton("Отправить хэш", (d, w) -> submitPayment(context))
                .setNegativeButton("Отмена", null).show();
    }

    private void openTonkeeper(Context context) {
        if (WALLET_ADDRESS.isEmpty()) {
            Toast.makeText(context, "Реквизиты поддержки пока не настроены.", Toast.LENGTH_LONG).show();
            return;
        }
        try {
            BigDecimal amount = new BigDecimal(amountInput.getText().toString().trim().replace(',', '.'));
            if (amount.compareTo(BigDecimal.ZERO) <= 0 || amount.scale() > 9) throw new NumberFormatException();
            String nano = amount.movePointRight(9).setScale(0, RoundingMode.DOWN).toPlainString();
            String telegramId = String.valueOf(UserConfig.getInstance(currentAccount).getClientUserId());
            Uri payment = new Uri.Builder().scheme("ton").authority("transfer").appendPath(WALLET_ADDRESS)
                    .appendQueryParameter("amount", nano)
                    .appendQueryParameter("text", "anigram_" + telegramId).build();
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
            BigDecimal amount = new BigDecimal(amountText.replace(',', '.'));
            if (amount.compareTo(BigDecimal.ZERO) <= 0 || amount.scale() > 9) throw new NumberFormatException();
            long nano = amount.movePointRight(9).setScale(0, RoundingMode.UNNECESSARY).longValueExact();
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
