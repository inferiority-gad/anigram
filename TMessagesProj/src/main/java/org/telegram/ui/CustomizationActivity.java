package org.telegram.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.text.SpannableStringBuilder;
import android.text.Spanned;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.AnigramConfig;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.HeaderCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;

public class CustomizationActivity extends BaseFragment {
    private static final String COLOR_KEY = "custom_deleted_label_color";
    private static final int DEFAULT_COLOR = 0xFFB58CFF;
    private static final int[] COLORS = {
            0xFFB58CFF, 0xFFFF6B9D, 0xFF58C7FA, 0xFF62D6A4, 0xFFFFC857, 0xFFFFFFFF
    };
    private View previewCard;
    private TextView markerPreview;

    @Override
    public View createView(Context context) {
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setAllowOverlayTitle(true);
        actionBar.setTitle("Кастомизация");
        actionBar.setBackgroundColor(Theme.getColor(Theme.key_actionBarDefault));
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override public void onItemClick(int id) {
                if (id == -1) finishFragment();
            }
        });

        ScrollView scroll = new ScrollView(context);
        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(AndroidUtilities.dp(16), AndroidUtilities.dp(8), AndroidUtilities.dp(16), AndroidUtilities.dp(24));
        root.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundGray));
        scroll.addView(root, new ScrollView.LayoutParams(-1, -2));

        HeaderCell previewHeader = new HeaderCell(context);
        previewHeader.setText("ПРЕДПРОСМОТР МЕТКИ УДАЛЕНИЯ");
        root.addView(previewHeader, match());
        previewCard = new LinearLayout(context);
        ((LinearLayout) previewCard).setOrientation(LinearLayout.VERTICAL);
        previewCard.setPadding(AndroidUtilities.dp(14), AndroidUtilities.dp(12), AndroidUtilities.dp(14), AndroidUtilities.dp(12));
        GradientDrawable bubble = new GradientDrawable();
        bubble.setColor(Theme.getColor(Theme.key_windowBackgroundWhite));
        bubble.setCornerRadius(AndroidUtilities.dp(16));
        previewCard.setBackground(bubble);
        TextView message = new TextView(context);
        message.setText("Это пример удалённого сообщения");
        message.setTextSize(15);
        message.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        ((LinearLayout) previewCard).addView(message, match());
        markerPreview = new TextView(context);
        markerPreview.setText("сообщение удалено · 12:45:36");
        markerPreview.setTextSize(12);
        ((LinearLayout) previewCard).addView(markerPreview, match());
        LinearLayout.LayoutParams previewParams = match();
        previewParams.setMargins(0, AndroidUtilities.dp(8), 0, AndroidUtilities.dp(14));
        root.addView(previewCard, previewParams);

        HeaderCell colorHeader = new HeaderCell(context);
        colorHeader.setText("ЦВЕТ МЕТКИ УДАЛЕНИЯ");
        root.addView(colorHeader, match());
        LinearLayout colors = new LinearLayout(context);
        colors.setOrientation(LinearLayout.HORIZONTAL);
        colors.setGravity(Gravity.CENTER_VERTICAL);
        int selectedColor = AnigramConfig.getInt(COLOR_KEY, DEFAULT_COLOR);
        for (int color : COLORS) {
            FrameLayout swatch = new FrameLayout(context);
            swatch.setPadding(AndroidUtilities.dp(5), AndroidUtilities.dp(5), AndroidUtilities.dp(5), AndroidUtilities.dp(5));
            GradientDrawable ring = new GradientDrawable();
            ring.setShape(GradientDrawable.OVAL);
            ring.setColor(Theme.getColor(Theme.key_windowBackgroundWhite));
            ring.setStroke(AndroidUtilities.dp(color == selectedColor ? 3 : 1),
                    color == selectedColor ? 0xFF8654E8 : 0x55888888);
            swatch.setBackground(ring);
            View dot = new View(context);
            GradientDrawable dotBackground = new GradientDrawable();
            dotBackground.setShape(GradientDrawable.OVAL);
            dotBackground.setColor(color);
            dot.setBackground(dotBackground);
            swatch.addView(dot, new FrameLayout.LayoutParams(AndroidUtilities.dp(28), AndroidUtilities.dp(28), Gravity.CENTER));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(AndroidUtilities.dp(44), AndroidUtilities.dp(44));
            lp.setMargins(0, 0, AndroidUtilities.dp(10), AndroidUtilities.dp(12));
            colors.addView(swatch, lp);
            swatch.setContentDescription(String.format("#%08X%s", color, color == selectedColor ? ", выбран" : ""));
            swatch.setOnClickListener(v -> {
                AnigramConfig.setInt(COLOR_KEY, color);
                for (int i = 0; i < colors.getChildCount(); i++) {
                    View child = colors.getChildAt(i);
                    if (child instanceof FrameLayout && child.getBackground() instanceof GradientDrawable) {
                        ((GradientDrawable) child.getBackground()).setStroke(AndroidUtilities.dp(COLORS[i] == color ? 3 : 1),
                                COLORS[i] == color ? 0xFF8654E8 : 0x55888888);
                        child.setContentDescription(String.format("#%08X%s", COLORS[i], COLORS[i] == color ? ", выбран" : ""));
                    }
                }
                updatePreview();
            });
        }
        HorizontalScrollView colorScroll = new HorizontalScrollView(context);
        colorScroll.setHorizontalScrollBarEnabled(false);
        colorScroll.setFillViewport(false);
        colorScroll.addView(colors, new HorizontalScrollView.LayoutParams(-2, -2));
        root.addView(colorScroll, match());

        HeaderCell settingsHeader = new HeaderCell(context);
        settingsHeader.setText("ОФОРМЛЕНИЕ ЧАТОВ И ПРОФИЛЯ");
        root.addView(settingsHeader, match());
        addSwitch(root, context, "Показывать метку удаления в чатах", "custom_deleted_marker", true);
        addSwitch(root, context, "Полупрозрачные удалённые сообщения", "custom_deleted_translucent", false);
        addSwitch(root, context, "Показывать ID и дата-центр фото в профиле", "custom_profile_id_dc", true);

        TextInfoPrivacyCell info = new TextInfoPrivacyCell(context);
        info.setText("Цвет, видимость метки и полупрозрачность применяются к сообщениям, которые Spy Mode успел сохранить и пометить как удалённые. Если сообщение не попало в локальную базу до удаления, восстановить его нельзя. ID и DC показывают технические данные вашего профиля.");
        root.addView(info, match());
        updatePreview();
        fragmentView = scroll;
        return fragmentView;
    }

    private void addSwitch(LinearLayout parent, Context context, String title, String key, boolean defaultValue) {
        Switch toggle = new Switch(context);
        toggle.setText(title);
        toggle.setTextSize(14);
        toggle.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        int[][] states = new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}};
        toggle.setThumbTintList(new ColorStateList(states, new int[]{0xFF8654E8, 0xFF9E9E9E}));
        toggle.setTrackTintList(new ColorStateList(states, new int[]{0x668654E8, 0x669E9E9E}));
        toggle.setPadding(AndroidUtilities.dp(4), AndroidUtilities.dp(10), AndroidUtilities.dp(4), AndroidUtilities.dp(10));
        toggle.setChecked(AnigramConfig.getBoolean(key, defaultValue));
        toggle.setOnCheckedChangeListener((button, checked) -> {
            AnigramConfig.setBoolean(key, checked);
            updatePreview();
        });
        parent.addView(toggle, match());
    }

    private void updatePreview() {
        if (markerPreview == null || previewCard == null) return;
        int color = AnigramConfig.getInt(COLOR_KEY, DEFAULT_COLOR);
        String markerText = "сообщение удалено";
        SpannableStringBuilder label = new SpannableStringBuilder(markerText);
        label.setSpan(new android.text.style.ForegroundColorSpan(color), 0, markerText.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        label.append(" · 12:45:36");
        markerPreview.setText(label);
        markerPreview.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
        markerPreview.setVisibility(AnigramConfig.getBoolean("custom_deleted_marker", true) ? View.VISIBLE : View.GONE);
        previewCard.setAlpha(AnigramConfig.getBoolean("custom_deleted_translucent", false) ? 0.65f : 1f);
    }

    private LinearLayout.LayoutParams match() {
        return new LinearLayout.LayoutParams(-1, -2);
    }
}
