package org.telegram.ui;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ScrollView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;

import java.text.DateFormat;
import java.util.Date;

public class AnigramSpyHistoryActivity extends BaseFragment {
    private LinearLayout content;

    @Override
    public View createView(Context context) {
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setAllowOverlayTitle(true);
        actionBar.setTitle("История Spy Mode");
        actionBar.setBackgroundColor(Theme.getColor(Theme.key_actionBarDefault));
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override public void onItemClick(int id) {
                if (id == -1) finishFragment();
            }
        });

        content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(AndroidUtilities.dp(16), AndroidUtilities.dp(12), AndroidUtilities.dp(16), AndroidUtilities.dp(24));
        content.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundGray));
        ScrollView scrollView = new ScrollView(context);
        scrollView.setFillViewport(true);
        scrollView.addView(content, new ScrollView.LayoutParams(-1, -2));
        TextView loading = new TextView(context);
        loading.setText("Загрузка локальной истории…");
        loading.setTextSize(14);
        loading.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
        content.addView(loading, new LinearLayout.LayoutParams(-1, AndroidUtilities.dp(48)));
        fragmentView = scrollView;
        return fragmentView;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (content != null) {
            loadHistory();
        }
    }

    private void loadHistory() {
        MessagesStorage.getInstance(currentAccount).getAnigramSpyHistory((items, error) -> {
            if (content == null || getParentActivity() == null) return;
            content.removeAllViews();
            if (error != null || items.isEmpty()) {
                TextView empty = new TextView(getParentActivity());
                empty.setText(error != null ? "Не удалось загрузить историю: " + error : "История пока пуста. Новые события будут сохраняться после включения соответствующих параметров Spy Mode.");
                empty.setTextSize(14);
                empty.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
                empty.setPadding(0, AndroidUtilities.dp(12), 0, AndroidUtilities.dp(12));
                content.addView(empty, new LinearLayout.LayoutParams(-1, -2));
                return;
            }
            DateFormat format = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT);
            for (MessagesStorage.AnigramSpyHistoryItem item : items) {
                LinearLayout card = new LinearLayout(getParentActivity());
                card.setOrientation(LinearLayout.VERTICAL);
                card.setPadding(AndroidUtilities.dp(14), AndroidUtilities.dp(12), AndroidUtilities.dp(14), AndroidUtilities.dp(12));
                card.setBackground(Theme.createRoundRectDrawable(AndroidUtilities.dp(14), Theme.getColor(Theme.key_windowBackgroundWhite)));
                TextView title = new TextView(getParentActivity());
                title.setText((item.edited ? "Предыдущая версия" : "Удалённое сообщение") + " · " + DialogObject.getName(item.dialogId));
                title.setTextSize(13);
                title.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
                title.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
                card.addView(title, new LinearLayout.LayoutParams(-1, -2));
                TextView body = new TextView(getParentActivity());
                body.setText(item.text == null || item.text.isEmpty() ? "（без текста）" : item.text);
                body.setTextSize(14);
                body.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
                body.setTextIsSelectable(true);
                LinearLayout.LayoutParams bodyParams = new LinearLayout.LayoutParams(-1, -2);
                bodyParams.topMargin = AndroidUtilities.dp(6);
                card.addView(body, bodyParams);
                TextView meta = new TextView(getParentActivity());
                String dateLabel = item.date > 0 ? format.format(new Date(item.date * 1000L)) : "дата неизвестна";
                meta.setText("ID сообщения: " + item.messageId + " · " + dateLabel);
                meta.setTextSize(11);
                meta.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
                LinearLayout.LayoutParams metaParams = new LinearLayout.LayoutParams(-1, -2);
                metaParams.topMargin = AndroidUtilities.dp(8);
                card.addView(meta, metaParams);

                TextView copy = new TextView(getParentActivity());
                copy.setText("Копировать текст");
                copy.setTextSize(13);
                copy.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
                copy.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlueText));
                copy.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
                copy.setPadding(0, AndroidUtilities.dp(10), 0, 0);
                if (item.text == null || item.text.isEmpty()) {
                    copy.setVisibility(View.GONE);
                } else {
                    copy.setOnClickListener(v -> {
                        AndroidUtilities.addToClipboard(item.text);
                        Toast.makeText(getParentActivity(), "Текст скопирован", Toast.LENGTH_SHORT).show();
                    });
                }
                card.addView(copy, new LinearLayout.LayoutParams(-1, -2));

                LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(-1, -2);
                cardParams.bottomMargin = AndroidUtilities.dp(8);
                content.addView(card, cardParams);
            }
        });
    }
}
