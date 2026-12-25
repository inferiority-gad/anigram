package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;

public class AnigramCustomizationActivity extends BaseFragment {

    private static final String TON_WALLET = "UQDWHzn2ykt8z0BE0kMydxj89ttf1wJfIIyEqUcZYDmegfwK";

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

        addSection(context, layout, "2. Anigram Profile",
                "Профиль, обложка, статусы и значки",
                "Профиль и обложка пока используют стандартную систему Telegram. Для собственной обложки и синхронизации статусов нужен сервер.",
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
