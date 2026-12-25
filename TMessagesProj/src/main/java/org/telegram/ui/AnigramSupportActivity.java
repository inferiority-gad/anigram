package org.telegram.ui;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.HeaderCell;
import org.telegram.ui.Cells.TextCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.EditTextBoldCursor;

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
    private EditTextBoldCursor amountInput;
    private EditTextBoldCursor transactionInput;
    private TextView statusView;
    private BottomSheet paymentSheet;
    private static final String WALLET_ADDRESS = "UQDWHzn2ykt8z0BE0kMydxj89ttf1wJfIIyEqUcZYDmegfwK";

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
        root.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundGray));
        HeaderCell h = new HeaderCell(context);
        h.setText("ПОДДЕРЖКА ANIGRAM");
        root.addView(h, match());
        LinearLayout tonRow = new LinearLayout(context);
        tonRow.setGravity(Gravity.CENTER_VERTICAL);
        tonRow.setPadding(AndroidUtilities.dp(16), AndroidUtilities.dp(8), AndroidUtilities.dp(16), AndroidUtilities.dp(8));
        FrameLayout tonTile = new FrameLayout(context);
        android.graphics.drawable.GradientDrawable tonTileBg = new android.graphics.drawable.GradientDrawable();
        tonTileBg.setColor(0xFF0098EA);
        tonTileBg.setCornerRadius(AndroidUtilities.dp(12));
        tonTile.setBackground(tonTileBg);
        android.widget.ImageView tonIcon = new android.widget.ImageView(context);
        tonIcon.setImageResource(R.drawable.anigram_ton_icon);
        tonIcon.setScaleType(android.widget.ImageView.ScaleType.CENTER_INSIDE);
        tonTile.addView(tonIcon, new FrameLayout.LayoutParams(AndroidUtilities.dp(32), AndroidUtilities.dp(32), Gravity.CENTER));
        tonRow.addView(tonTile, new LinearLayout.LayoutParams(AndroidUtilities.dp(48), AndroidUtilities.dp(48)));
        TextView tonTitle = new TextView(context);
        tonTitle.setText("Tonkeeper");
        tonTitle.setTextSize(16);
        tonTitle.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        LinearLayout.LayoutParams tonTitleParams = new LinearLayout.LayoutParams(-1, -2);
        tonTitleParams.leftMargin = AndroidUtilities.dp(14);
        tonRow.addView(tonTitle, tonTitleParams);
        root.addView(tonRow, match());
        tonRow.setBackground(Theme.createSelectorDrawable(Theme.getColor(Theme.key_listSelector), 0));
        tonRow.setOnClickListener(v -> showPaymentSheet(context));
        TextInfoPrivacyCell info = new TextInfoPrivacyCell(context);
        info.setText("Поддержите разработку Anigram. После перевода отправьте хэш транзакции на проверку.");
        root.addView(info, match());
        statusView = new TextView(context);
        statusView.setText("Заявка на supporter рассматривается после подтверждения платежа.");
        statusView.setTextSize(13);
        statusView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
        statusView.setPadding(AndroidUtilities.dp(16), AndroidUtilities.dp(8), AndroidUtilities.dp(16), AndroidUtilities.dp(8));
        root.addView(statusView, match());

        HeaderCell sh = new HeaderCell(context);
        sh.setText("НАСТРОЙКИ");
        root.addView(sh, match());
        TextCell export = new TextCell(context);
        export.setTextAndIcon("Экспортировать настройки", R.drawable.msg_share, true);
        root.addView(export, match());
        export.setOnClickListener(v -> exportSettings(context));
        TextCell reset = new TextCell(context);
        reset.setTextAndIcon("Сбросить настройки", R.drawable.msg_delete, true);
        root.addView(reset, match());
        reset.setOnClickListener(v -> new android.app.AlertDialog.Builder(context)
                .setTitle("Сбросить настройки?")
                .setMessage("Все локальные переключатели будут сброшены.")
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сбросить", (dialog, which) -> {
                    context.getSharedPreferences("anigram_config", Context.MODE_PRIVATE).edit().clear().apply();
                    Toast.makeText(context, "Настройки сброшены", Toast.LENGTH_SHORT).show();
                }).show());
        TextCell delete = new TextCell(context);
        delete.setTextAndIcon("Удалить аккаунт", R.drawable.msg_delete, false);
        root.addView(delete, match());
        delete.setOnClickListener(v -> presentFragment(new PrivacySettingsActivity()));
        fragmentView = root;
        return fragmentView;
    }

    private void showPaymentSheet(Context context) {
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(AndroidUtilities.dp(20), AndroidUtilities.dp(8), AndroidUtilities.dp(20), AndroidUtilities.dp(24));

        TextView description = new TextView(context);
        description.setText("Выберите сумму перевода в TON. После оплаты отправьте хэш транзакции для проверки.");
        description.setTextSize(14);
        description.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
        description.setPadding(0, 0, 0, AndroidUtilities.dp(14));
        content.addView(description, match());

        LinearLayout presets = new LinearLayout(context);
        presets.setOrientation(LinearLayout.HORIZONTAL);
        presets.setGravity(Gravity.CENTER);
        presets.setPadding(0, 0, 0, AndroidUtilities.dp(12));
        String[] values = {"1", "3", "5"};
        for (String value : values) {
            TextView chip = new TextView(context);
            chip.setText(value + " TON");
            chip.setTextSize(14);
            chip.setGravity(Gravity.CENTER);
            chip.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
            chip.setBackground(Theme.createSimpleSelectorRoundRectDrawable(AndroidUtilities.dp(10),
                    Theme.getColor(Theme.key_windowBackgroundGray), Theme.getColor(Theme.key_listSelector)));
            chip.setPadding(AndroidUtilities.dp(18), AndroidUtilities.dp(12), AndroidUtilities.dp(18), AndroidUtilities.dp(12));
            LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(0, AndroidUtilities.dp(44), 1);
            chipParams.setMargins(AndroidUtilities.dp(4), 0, AndroidUtilities.dp(4), 0);
            presets.addView(chip, chipParams);
            chip.setOnClickListener(v -> amountInput.setText(value));
        }
        content.addView(presets, match());

        amountInput = new EditTextBoldCursor(context);
        amountInput.setSingleLine(true);
        amountInput.setTextSize(16);
        amountInput.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        amountInput.setHintTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteHintText));
        amountInput.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        amountInput.setHint("Своя сумма в TON");
        amountInput.setPadding(AndroidUtilities.dp(12), AndroidUtilities.dp(12), AndroidUtilities.dp(12), AndroidUtilities.dp(12));
        amountInput.setBackground(Theme.createRoundRectDrawable(AndroidUtilities.dp(10), Theme.getColor(Theme.key_windowBackgroundGray)));
        content.addView(amountInput, new LinearLayout.LayoutParams(-1, AndroidUtilities.dp(52)));

        TextView openWallet = actionButton(context, "Открыть в Tonkeeper");
        LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(-1, AndroidUtilities.dp(48));
        actionParams.topMargin = AndroidUtilities.dp(14);
        content.addView(openWallet, actionParams);
        openWallet.setOnClickListener(v -> openTonkeeper(context));

        TextView txTitle = new TextView(context);
        txTitle.setText("Хэш транзакции");
        txTitle.setTextSize(14);
        txTitle.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        txTitle.setPadding(0, AndroidUtilities.dp(18), 0, AndroidUtilities.dp(6));
        content.addView(txTitle, match());

        transactionInput = new EditTextBoldCursor(context);
        transactionInput.setSingleLine(true);
        transactionInput.setTextSize(15);
        transactionInput.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        transactionInput.setHintTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteHintText));
        transactionInput.setHint("Вставьте хэш транзакции");
        transactionInput.setPadding(AndroidUtilities.dp(12), AndroidUtilities.dp(12), AndroidUtilities.dp(12), AndroidUtilities.dp(12));
        transactionInput.setBackground(Theme.createRoundRectDrawable(AndroidUtilities.dp(10), Theme.getColor(Theme.key_windowBackgroundGray)));
        content.addView(transactionInput, new LinearLayout.LayoutParams(-1, AndroidUtilities.dp(52)));

        TextView submit = actionButton(context, "Отправить на проверку");
        LinearLayout.LayoutParams submitParams = new LinearLayout.LayoutParams(-1, AndroidUtilities.dp(48));
        submitParams.topMargin = AndroidUtilities.dp(12);
        content.addView(submit, submitParams);
        submit.setOnClickListener(v -> submitPayment(context));

        paymentSheet = new BottomSheet.Builder(context, true, null)
                .setTitle("Поддержать Anigram")
                .setCustomView(content)
                .create();
        paymentSheet.show();
    }

    private TextView actionButton(Context context, String title) {
        TextView button = new TextView(context);
        button.setText(title);
        button.setTextSize(15);
        button.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
        button.setGravity(Gravity.CENTER);
        button.setTextColor(Theme.getColor(Theme.key_featuredStickers_buttonText));
        button.setBackground(Theme.createSimpleSelectorRoundRectDrawable(AndroidUtilities.dp(10),
                Theme.getColor(Theme.key_featuredStickers_addButton), Theme.getColor(Theme.key_featuredStickers_addButton) & 0xDDFFFFFF));
        return button;
    }

    private void openTonkeeper(Context context) {
        try {
            BigDecimal amount = new BigDecimal(amountInput.getText().toString().trim().replace(',', '.'));
            if (amount.compareTo(BigDecimal.ZERO) <= 0 || amount.scale() > 9) throw new NumberFormatException();
            String nano = amount.movePointRight(9).setScale(0, RoundingMode.UNNECESSARY).toPlainString();
            String telegramId = String.valueOf(UserConfig.getInstance(currentAccount).getClientUserId());
            Uri payment = new Uri.Builder().scheme("ton").authority("transfer").appendPath(WALLET_ADDRESS)
                    .appendQueryParameter("amount", nano)
                    .appendQueryParameter("text", "anigram_" + telegramId).build();
            Intent intent = new Intent(Intent.ACTION_VIEW, payment);
            if (intent.resolveActivity(context.getPackageManager()) == null) {
                BulletinFactory.of(this).createSimpleBulletin(R.raw.contact_check, "Не найден TON-кошелёк для открытия ссылки").show();
                return;
            }
            context.startActivity(intent);
        } catch (NumberFormatException e) {
            amountInput.setError("Укажите корректную сумму TON (до 9 знаков после запятой)");
        } catch (ActivityNotFoundException e) {
            BulletinFactory.of(this).createSimpleBulletin(R.raw.contact_check, "Tonkeeper или другой TON-кошелёк не установлен").show();
        } catch (Exception e) {
            BulletinFactory.of(this).createSimpleBulletin(R.raw.contact_check, "Не удалось открыть TON-кошелёк").show();
        }
    }

    private void submitPayment(Context context) {
        String hash = transactionInput.getText().toString().trim();
        String amountText = amountInput.getText().toString().trim();
        if (hash.isEmpty()) {
            transactionInput.setError("Введите хэш транзакции");
            return;
        }
        try {
            BigDecimal amount = new BigDecimal(amountText.replace(',', '.'));
            if (amount.compareTo(BigDecimal.ZERO) <= 0 || amount.scale() > 9) throw new NumberFormatException();
            long nano = amount.movePointRight(9).setScale(0, RoundingMode.UNNECESSARY).longValueExact();
            if (nano <= 0) throw new NumberFormatException();
            JSONObject body = new JSONObject();
            body.put("currency", "TON");
            body.put("amount_nano", nano);
            body.put("transaction_hash", hash);
            body.put("user_id", UserConfig.getInstance(currentAccount).getClientUserId());
            NETWORK.execute(() -> {
                try {
                    request("/support/submit", "POST", body, session(context));
                    AndroidUtilities.runOnUIThread(() -> {
                        if (statusView != null) statusView.setText("Платёж отправлен на проверку. Значок supporter появится после подтверждения.");
                        BulletinFactory.of(this).createSimpleBulletin(R.raw.contact_check, "Заявка отправлена на проверку").show();
                    });
                } catch (Exception e) {
                    AndroidUtilities.runOnUIThread(() -> BulletinFactory.of(this).createSimpleBulletin(R.raw.contact_check, "Ошибка отправки: " + e.getMessage()).show());
                }
            });
        } catch (Exception e) {
            amountInput.setError("Укажите корректную сумму TON");
        }
    }

    private void exportSettings(Context context) {
        SharedPreferences prefs = context.getSharedPreferences("anigram_config", Context.MODE_PRIVATE);
        StringBuilder data = new StringBuilder("Anigram settings\n");
        for (String key : prefs.getAll().keySet()) data.append(key).append("=").append(String.valueOf(prefs.getAll().get(key))).append("\n");
        Intent share = new Intent(Intent.ACTION_SEND);
        share.setType("text/plain");
        share.putExtra(Intent.EXTRA_SUBJECT, "Anigram settings");
        share.putExtra(Intent.EXTRA_TEXT, data.toString());
        context.startActivity(Intent.createChooser(share, "Экспорт настроек"));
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
            try (OutputStream out = c.getOutputStream()) {
                out.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }
        }
        int code = c.getResponseCode();
        InputStream in = code >= 200 && code < 400 ? c.getInputStream() : c.getErrorStream();
        StringBuilder result = new StringBuilder();
        if (in != null) try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) result.append(line);
        }
        c.disconnect();
        JSONObject json = new JSONObject(result.length() == 0 ? "{}" : result.toString());
        if (code < 200 || code >= 300) throw new Exception(json.optString("error", "HTTP " + code));
        return json;
    }

    private LinearLayout.LayoutParams match() {
        return new LinearLayout.LayoutParams(-1, -2);
    }
}
