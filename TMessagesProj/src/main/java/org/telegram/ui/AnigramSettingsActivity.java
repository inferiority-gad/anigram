package org.telegram.ui;

import android.content.Context;
import android.net.Uri;
import android.content.SharedPreferences;
import android.content.ContentValues;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.text.Editable;
import android.text.TextWatcher;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.EditText;
import android.widget.Toast;
import android.widget.SeekBar;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.AnigramConfig;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.HeaderCell;
import org.telegram.ui.Cells.ShadowSectionCell;
import org.telegram.ui.Cells.TextCell;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.Components.RecyclerListView;

import java.util.ArrayList;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

public class AnigramSettingsActivity extends BaseFragment {
    public static final String PREFS = "anigram_config";
    private static final int HEADER = 0, INFO = 1, NAV = 2, CHECK = 3, HERO = 4, SHADOW = 5, SLIDER = 6, STATUS = 7;
    private static final String PRIVATE_PREFS = "anigram_private";
    private static final String SESSION_TOKEN = "session_token";
    private final String screen;
    private RecyclerListView listView;
    private ListAdapter adapter;

    public AnigramSettingsActivity() { this("main"); }
    public AnigramSettingsActivity(String screen) { this.screen = screen == null ? "main" : screen; }

    public static SharedPreferences preferences(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static boolean defaultValue(String key) {
        return "custom_profile_id_dc".equals(key);
    }

    public static boolean enabled(Context context, String key) {
        return preferences(context).getBoolean(key, defaultValue(key));
    }

    private boolean isOwner() {
        return UserConfig.getInstance(currentAccount).getClientUserId() == AnigramConfig.OWNER_ID;
    }

    private static boolean hasServerSession(Context context) {
        String token = context.getSharedPreferences(PRIVATE_PREFS, Context.MODE_PRIVATE).getString(SESSION_TOKEN, "");
        return token != null && !token.isEmpty();
    }

    @Override
    public View createView(Context context) {
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setAllowOverlayTitle(false);
        actionBar.setTitle(title());
        actionBar.setBackgroundColor(Theme.getColor(Theme.key_actionBarDefault));
        org.telegram.ui.ActionBar.ActionBarMenu menu = actionBar.createMenu();
        if ("main".equals(screen)) menu.addItem(1, R.drawable.msg_info);
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override public void onItemClick(int id) {
                if (id == -1) finishFragment();
                else if (id == 1 && getParentActivity() != null) {
                    new android.app.AlertDialog.Builder(getParentActivity())
                            .setTitle("Anigram v1.0")
                            .setMessage("Anigram for Android\nNext-Gen Client")
                            .setPositiveButton("Закрыть", null).show();
                }
            }
        });

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(isDarkTheme(context) ? 0xFF090A0F : Theme.getColor(Theme.key_windowBackgroundGray));
        if ("main".equals(screen)) {
            EditText search = new EditText(context);
            search.setSingleLine(true);
            search.setTextSize(14);
            search.setHint("Поиск по настройкам Anigram");
            search.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
            search.setHintTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
            search.setPadding(AndroidUtilities.dp(16), 0, AndroidUtilities.dp(16), 0);
            search.setBackground(Theme.createRoundRectDrawable(AndroidUtilities.dp(16), Theme.getColor(Theme.key_windowBackgroundWhite)));
            LinearLayout.LayoutParams searchParams = new LinearLayout.LayoutParams(-1, AndroidUtilities.dp(48));
            searchParams.setMargins(AndroidUtilities.dp(16), AndroidUtilities.dp(8), AndroidUtilities.dp(16), AndroidUtilities.dp(4));
            root.addView(search, searchParams);
            search.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence value, int start, int count, int after) { }
                @Override public void onTextChanged(CharSequence value, int start, int before, int count) {
                    if (adapter != null) adapter.filter(value == null ? "" : value.toString());
                }
                @Override public void afterTextChanged(Editable value) { }
            });
        }
        listView = new RecyclerListView(context);
        listView.setLayoutManager(new LinearLayoutManager(context, RecyclerView.VERTICAL, false));
        adapter = new ListAdapter(context);
        listView.setAdapter(adapter);
        root.addView(listView, new LinearLayout.LayoutParams(-1, 0, 1f));
        listView.setOnItemClickListener((view, position) -> onRowClick(position));
        fragmentView = root;
        return fragmentView;
    }

    private static boolean isDarkTheme(Context context) {
        int color = Theme.getColor(Theme.key_windowBackgroundWhite);
        double brightness = (0.299 * android.graphics.Color.red(color) + 0.587 * android.graphics.Color.green(color) + 0.114 * android.graphics.Color.blue(color)) / 255.0;
        return brightness < 0.5;
    }

    private String title() {
        if ("main".equals(screen)) return "Настройки Anigram";
        switch (screen) {
            case "ghost": return "Ghost Mode";
            case "spy": return "Spy Mode";
            case "custom": return "Кастомизация";
            case "general": return "Основные настройки мода";
            case "admin": return "Owner Panel";
            default: return "Anigram";
        }
    }

    private ArrayList<Row> rows(Context context) {
        ArrayList<Row> rows = new ArrayList<>();
        if ("main".equals(screen)) {
            rows.add(Row.hero());
            rows.add(Row.status(hasServerSession(context)));
            rows.add(Row.nav("Режим Призрака", "Невидимка, отложенное чтение", "ghost", R.drawable.ghost));
            rows.add(Row.nav("Шпион (Spy Mode)", "Сохранение удалёнок и истории правок", "spy", R.drawable.msg_edit));
            rows.add(Row.nav("Кастомизация", "Темы, размытие, внешний вид", "custom", R.drawable.msg_palette));
            rows.add(Row.nav("Основные настройки мода", "Локальный Premium, отключение рекламы", "general", R.drawable.msg_settings));
            rows.add(Row.nav("Поддержка и Другое", "Поддержка проекта, экспорт и сброс", "support", R.drawable.msg_settings));
            if (isOwner()) {
                rows.add(Row.shadow());
                rows.add(Row.header("Управление"));
                rows.add(Row.nav("Owner Panel", "Управление значками и заявками поддержки", "admin", R.drawable.msg_admins));
            }
            rows.add(Row.shadow());
            rows.add(Row.header("Ссылки"));
            rows.add(Row.nav("Официальный канал", "@anigram_official", "link_channel", R.drawable.msg_bot));
            rows.add(Row.nav("Чат сообщества", "@anigramchat", "link_chat", R.drawable.msg_bot));
            rows.add(Row.nav("Канал релизов", "@AnigramReleases", "link_releases", R.drawable.msg_bot));
        } else if ("ghost".equals(screen)) {
            rows.add(Row.header("ПРИВАТНОСТЬ"));
            rows.add(Row.check("Скрывать статус «в сети»", "ghost_no_online", "Останавливает регулярные запросы обновления статуса «в сети». Последний статус может сохраняться на стороне Telegram до истечения серверного тайм-аута; мгновенная невидимость не гарантируется. Telegram может не скрыть уже активный статус мгновенно."));
            rows.add(Row.check("Не отправлять статус «печатает…»", "ghost_no_typing", "Блокирует исходящие запросы typing/uploading, включая секретные чаты."));
            rows.add(Row.check("Не отправлять отметку о прочтении", "ghost_no_read", "Блокирует запросы подтверждения прочтения в обычных чатах; сообщения могут оставаться непрочитанными."));
            rows.add(Row.check("Скрывать просмотр историй", "ghost_no_stories", "Не отправляет Telegram подтверждение просмотра историй. Локальный экран может продолжать показывать историю как непросмотренную."));
            rows.add(Row.info("В секретных чатах подтверждения прочтения сохраняются ради таймеров сообщений. Скрытие просмотров историй блокирует отправку подтверждения на сервер."));
        } else if ("general".equals(screen)) {
            rows.add(Row.header("ОСНОВНЫЕ ФУНКЦИИ"));
            rows.add(Row.check("Локальный Premium", "general_local_premium", "Локальный визуальный статус Premium для собственного профиля Anigram. Не выдаёт настоящую подписку Telegram и не меняет серверные лимиты или права."));
            rows.add(Row.info("Локальный Premium влияет только на оформление собственного профиля там, где клиент использует локальный статус Anigram."));
            rows.add(Row.shadow());
            rows.add(Row.header("РЕКЛАМА"));
            rows.add(Row.check("Скрывать рекламные сообщения", "general_hide_sponsored_messages", "Скрывает официальные Telegram Sponsored Messages в каналах и рекламный блок бота в чате. Не скрывает обычные рекламные публикации, которые администраторы каналов размещают как посты. Для применения закрой и заново открой чат."));
        } else if ("admin".equals(screen)) {
            rows.add(Row.header("УПРАВЛЕНИЕ"));
            rows.add(Row.info("Панель владельца. Все административные запросы дополнительно проверяются сервером."));
        } else if ("spy".equals(screen)) {
            rows.add(Row.header("ЛОКАЛЬНАЯ ИСТОРИЯ"));
            rows.add(Row.check("Сохранять удалённые сообщения", "spy_deleted_messages", "Сохраняет текст обычных сообщений, уже находящихся в локальной базе, перед обработкой удаления."));
            rows.add(Row.info("История хранится локально на этом устройстве. В открытом чате входящее текстовое сообщение, удалённое собеседником, остаётся приглушённым с меткой «удалено». После повторного открытия чата сохранённый текст доступен в истории Spy."));
            rows.add(Row.nav("Открыть историю", "Удалённые сообщения и предыдущие версии · до 200 записей", "spy_history", R.drawable.msg_search));
            rows.add(Row.check("Сохранять историю правок", "spy_edit_history", "Сохраняет предыдущий текст обычных сообщений, если приложение получило новую версию."));
            rows.add(Row.info("Сохраняются только версии сообщений, которые приложение успело получить."));

            rows.add(Row.nav("Управление исключениями", "Добавить ID или выбрать чат", "spy_exceptions", R.drawable.msg_settings));
            rows.add(Row.nav("Экспорт базы данных", "Downloads/anigram_spy.db", "spy_export", R.drawable.msg_settings));
            rows.add(Row.info("Охват секретных чатов, запланированных сообщений и специальных режимов не подтверждён. Сохраняются только доступные приложению текстовые данные; вложения, история чтения и история онлайн не поддерживаются."));
        } else {
            rows.add(Row.header("ПРОФИЛЬ"));
            rows.add(Row.shadow());
            rows.add(Row.header("ВНЕШНИЙ ВИД"));
            rows.add(Row.info("Цвет и видимость метки удаления, а также приглушение сохранённого сообщения настраиваются на экране «Кастомизация». Эти параметры применяются к входящим текстовым сообщениям, которые Spy успел сохранить до удаления."));
            rows.add(Row.info("Индикатор состояния Ghost Mode непосредственно в списке чатов пока не реализован."));
            rows.add(Row.check("Показывать ID и DC в профиле", "custom_profile_id_dc", "Показывает ID аккаунта и дата-центр хранения фотографии профиля; это не местоположение пользователя."));
            rows.add(Row.info("Показывает технические данные текущего профиля."));
            rows.add(Row.info("Параметры интерфейса сохраняются локально."));
        }
        return rows;
    }

    private void onRowClick(int position) {
        Row row = adapter.items.get(position);
        if (row.type == NAV || row.type == STATUS) {
            if ("ghost".equals(row.target)) presentFragment(new GhostModeActivity());
            else if ("spy".equals(row.target)) presentFragment(new SpyModeActivity());
            else if ("custom".equals(row.target)) presentFragment(new CustomizationActivity());
            else if ("general".equals(row.target)) presentFragment(new GeneralModActivity());
            else if ("server".equals(row.target)) presentFragment(new AnigramCustomizationActivity());
            else if ("admin".equals(row.target) && isOwner()) presentFragment(new AnigramAdminActivity());
            else if ("support".equals(row.target)) presentFragment(new AnigramSupportActivity());
            else if ("link_channel".equals(row.target)) MessagesController.getInstance(currentAccount).openByUserName("anigram_official", this, 0);
            else if ("link_chat".equals(row.target)) MessagesController.getInstance(currentAccount).openByUserName("anigramchat", this, 0);
            else if ("link_releases".equals(row.target)) MessagesController.getInstance(currentAccount).openByUserName("AnigramReleases", this, 0);
            else if ("spy_exceptions".equals(row.target)) showSpyExceptions();
            else if ("spy_export".equals(row.target)) exportSpyDatabase();
            else if ("spy_history".equals(row.target)) presentFragment(new AnigramSpyHistoryActivity());
        } else if (row.type == CHECK) {
            SharedPreferences prefs = preferences(getParentActivity());
            boolean next = !prefs.getBoolean(row.key, defaultValue(row.key));
            prefs.edit().putBoolean(row.key, next).apply();
            adapter.notifyItemChanged(position);
        }
    }

    private void showSpyExceptions() {
        Context context = getParentActivity();
        if (context == null) return;
        MessagesStorage.getInstance(currentAccount).getAnigramSpyExceptions((ids, error) -> {
            if (context == null || getParentActivity() != context) return;
            if (error != null) {
                BulletinFactory.of(this).createSimpleBulletin(R.raw.contact_check, "Не удалось загрузить исключения: " + error).show();
                return;
            }
            String[] labels = new String[ids.size()];
            for (int i = 0; i < ids.size(); i++) labels[i] = DialogObject.getName(ids.get(i)) + "  (" + ids.get(i) + ")";
            android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(context).setTitle("Исключения Spy Mode");
            if (labels.length == 0) builder.setMessage("Список исключений пуст.");
            else builder.setItems(labels, (dialog, which) -> new android.app.AlertDialog.Builder(context).setMessage("Убрать этот чат из исключений?").setPositiveButton("Убрать", (d, w) -> setSpyException(ids.get(which), false)).setNegativeButton("Отмена", null).show());
            builder.setPositiveButton("Добавить ID", (dialog, which) -> showAddSpyExceptionById());
            builder.setNegativeButton("Выбрать чат", (dialog, which) -> showSpyChatPicker());
            builder.setNeutralButton("Закрыть", null);
            builder.show();
        });
    }

    private void showAddSpyExceptionById() {
        Context context = getParentActivity();
        if (context == null) return;
        EditText input = new EditText(context);
        input.setSingleLine(true);
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_SIGNED);
        input.setHint("ID пользователя или отрицательный ID группы");
        new android.app.AlertDialog.Builder(context).setTitle("Добавить исключение").setView(input).setPositiveButton("Добавить", (dialog, which) -> {
            try {
                long id = Long.parseLong(input.getText().toString().trim());
                if (id == 0) throw new NumberFormatException();
                setSpyException(id, true);
            } catch (Exception e) {
                Toast.makeText(context, "Нужен корректный ненулевой Telegram ID", Toast.LENGTH_LONG).show();
            }
        }).setNegativeButton("Отмена", null).show();
    }

    private void showSpyChatPicker() {
        Context context = getParentActivity();
        if (context == null) return;
        ArrayList<TLRPC.Dialog> dialogs = MessagesController.getInstance(currentAccount).getAllDialogs();
        ArrayList<TLRPC.Dialog> available = new ArrayList<>();
        ArrayList<String> labels = new ArrayList<>();
        for (TLRPC.Dialog dialog : dialogs) {
            if (dialog == null || dialog.id == 0) continue;
            available.add(dialog);
            labels.add(DialogObject.getName(dialog.id) + "  (" + dialog.id + ")");
        }
        if (available.isEmpty()) {
            Toast.makeText(context, "Список чатов пока пуст", Toast.LENGTH_SHORT).show();
            return;
        }
        new android.app.AlertDialog.Builder(context).setTitle("Выбрать чат").setItems(labels.toArray(new String[0]), (dialog, which) -> setSpyException(available.get(which).id, true)).setNegativeButton("Отмена", null).show();
    }

    private void setSpyException(long dialogId, boolean excluded) {
        Context context = getParentActivity();
        MessagesStorage.getInstance(currentAccount).setAnigramSpyException(dialogId, excluded, saved -> {
            if (context == null || getParentActivity() != context) return;
            if (!saved) {
                BulletinFactory.of(this).createSimpleBulletin(R.raw.contact_check, "Не удалось сохранить исключение Spy Mode").show();
                return;
            }
            Toast.makeText(context, excluded ? "Чат добавлен в исключения" : "Чат удалён из исключений", Toast.LENGTH_SHORT).show();
            showSpyExceptions();
        });
    }

    private void exportSpyDatabase() {
        Context context = getParentActivity();
        if (context == null) return;
        File temp = new File(context.getCacheDir(), "anigram_spy.db");
        MessagesStorage.getInstance(currentAccount).exportAnigramSpyDatabase(temp, (file, error) -> {
            if (context == null || getParentActivity() != context) {
                if (file != null) file.delete();
                return;
            }
            if (error != null || file == null) {
                BulletinFactory.of(this).createSimpleBulletin(R.raw.contact_check, "Не удалось экспортировать базу: " + (error == null ? "ошибка" : error)).show();
                return;
            }
            Uri pendingExportUri = null;
            try {
                if (Build.VERSION.SDK_INT >= 29) {
                    ContentValues values = new ContentValues();
                    values.put(MediaStore.MediaColumns.DISPLAY_NAME, "anigram_spy.db");
                    values.put(MediaStore.MediaColumns.MIME_TYPE, "application/vnd.sqlite3");
                    values.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                    values.put(MediaStore.MediaColumns.IS_PENDING, 1);
                    pendingExportUri = context.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
                    if (pendingExportUri == null) throw new IllegalStateException("Downloads provider не создал файл");
                    try (InputStream in = new FileInputStream(file); OutputStream out = context.getContentResolver().openOutputStream(pendingExportUri, "w")) {
                        if (out == null) throw new IllegalStateException("Не удалось открыть файл Downloads");
                        byte[] buffer = new byte[8192];
                        int read;
                        while ((read = in.read(buffer)) != -1) out.write(buffer, 0, read);
                        out.flush();
                    }
                    ContentValues ready = new ContentValues();
                    ready.put(MediaStore.MediaColumns.IS_PENDING, 0);
                    int published = context.getContentResolver().update(pendingExportUri, ready, null, null);
                    if (published <= 0) throw new IllegalStateException("Не удалось завершить сохранение файла в Downloads");
                    pendingExportUri = null;
                } else {
                    File downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                    if (!downloads.exists() && !downloads.mkdirs()) throw new IllegalStateException("Не удалось создать Downloads");
                    File destination = new File(downloads, "anigram_spy.db");
                    try (InputStream in = new FileInputStream(file); OutputStream out = new FileOutputStream(destination)) {
                        byte[] buffer = new byte[8192];
                        int read;
                        while ((read = in.read(buffer)) != -1) out.write(buffer, 0, read);
                    }
                }
                BulletinFactory.of(this).createSimpleBulletin(R.raw.contact_check, "Экспорт сохранён: Downloads/anigram_spy.db").show();
            } catch (Exception e) {
                if (pendingExportUri != null) {
                    try { context.getContentResolver().delete(pendingExportUri, null, null); } catch (Exception ignored) { }
                }
                BulletinFactory.of(this).createSimpleBulletin(R.raw.contact_check, "Ошибка экспорта: " + e.getMessage()).show();
            } finally {
                file.delete();
            }
        });
    }

    private static class Row {
        int type;
        String title, detail, key, target;
        int icon;
        static Row hero() { Row r = new Row(); r.type = HERO; return r; }
        static Row status(boolean connected) { Row r = new Row(); r.type = STATUS; r.title = connected ? "Подключён к серверу" : "Подключить сервер"; r.detail = connected ? "connected" : "disconnected"; r.target = "server"; return r; }
        static Row header(String t) { Row r = new Row(); r.type = HEADER; r.title = t; return r; }
        static Row shadow() { Row r = new Row(); r.type = SHADOW; return r; }
        static Row info(String t) { Row r = new Row(); r.type = INFO; r.title = t; return r; }
        static Row nav(String t, String d, String target, int icon) { Row r = new Row(); r.type = NAV; r.title = t; r.detail = d; r.target = target; r.icon = icon; return r; }
        static Row check(String t, String key, String d) { Row r = new Row(); r.type = CHECK; r.title = t; r.key = key; r.detail = d; return r; }
        static Row slider(String t, String key) { Row r = new Row(); r.type = SLIDER; r.title = t; r.key = key; return r; }
    }

    private class ListAdapter extends RecyclerListView.SelectionAdapter {
        final Context context;
        final ArrayList<Row> allItems;
        final ArrayList<Row> items;

        ListAdapter(Context context) {
            this.context = context;
            allItems = rows(context);
            items = new ArrayList<>(allItems);
        }

        void filter(String query) {
            items.clear();
            if (TextUtils.isEmpty(query)) {
                items.addAll(allItems);
            } else {
                String needle = query.toLowerCase(java.util.Locale.ROOT);
                for (Row row : allItems) {
                    if (row.type == HERO || row.type == SHADOW) continue;
                    String title = row.title == null ? "" : row.title.toLowerCase(java.util.Locale.ROOT);
                    String detail = row.detail == null ? "" : row.detail.toLowerCase(java.util.Locale.ROOT);
                    if (title.contains(needle) || detail.contains(needle)) items.add(row);
                }
            }
            notifyDataSetChanged();
        }

        @Override public int getItemCount() { return items.size(); }
        @Override public int getItemViewType(int position) { return items.get(position).type; }
        @Override public boolean isEnabled(RecyclerView.ViewHolder holder) {
            return holder.getItemViewType() == NAV || holder.getItemViewType() == CHECK || holder.getItemViewType() == STATUS;
        }

        @Override public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int type) {
            View view;
            if (type == HERO) {
                LinearLayout hero = new LinearLayout(context);
                hero.setGravity(Gravity.CENTER);
                hero.setOrientation(LinearLayout.VERTICAL);
                hero.setPadding(AndroidUtilities.dp(16), AndroidUtilities.dp(24), AndroidUtilities.dp(16), AndroidUtilities.dp(22));

                FrameLayout logoHolder = new FrameLayout(context);
                GradientDrawable logoBg = new GradientDrawable();
                logoBg.setColor(0xFF090A0F);
                logoBg.setCornerRadius(AndroidUtilities.dp(22));
                logoBg.setStroke(AndroidUtilities.dp(2), 0xFF7B5CFF);
                logoHolder.setBackground(logoBg);
                LinearLayout.LayoutParams holderParams = new LinearLayout.LayoutParams(AndroidUtilities.dp(88), AndroidUtilities.dp(88));
                holderParams.bottomMargin = AndroidUtilities.dp(9);
                hero.addView(logoHolder, holderParams);

                ImageView logo = new ImageView(context);
                logo.setImageResource(R.drawable.anigram_logo);
                logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
                logoHolder.addView(logo, new FrameLayout.LayoutParams(AndroidUtilities.dp(76), AndroidUtilities.dp(76), Gravity.CENTER));

                TextView name = new TextView(context);
                name.setText("Anigram");
                name.setTextSize(24);
                name.setTypeface(AndroidUtilities.getTypeface("fonts/rmedium.ttf"));
                name.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
                name.setGravity(Gravity.CENTER);
                name.setMaxLines(1);
                name.setIncludeFontPadding(false);
                hero.addView(name, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

                TextView version = new TextView(context);
                version.setText("v1.0 • Next-Gen Client");
                version.setTextSize(13);
                version.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
                version.setGravity(Gravity.CENTER);
                version.setMaxLines(1);
                version.setIncludeFontPadding(false);
                LinearLayout.LayoutParams versionParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                versionParams.topMargin = AndroidUtilities.dp(4);
                hero.addView(version, versionParams);
                view = hero;
            } else if (type == STATUS) {
                LinearLayout pill = new LinearLayout(context);
                pill.setGravity(Gravity.CENTER);
                pill.setOrientation(LinearLayout.HORIZONTAL);
                pill.setPadding(AndroidUtilities.dp(14), AndroidUtilities.dp(8), AndroidUtilities.dp(14), AndroidUtilities.dp(8));
                View dot = new View(context);
                GradientDrawable dotBg = new GradientDrawable();
                dotBg.setShape(GradientDrawable.OVAL);
                dotBg.setColor(0xFF35C979);
                dot.setBackground(dotBg);
                pill.addView(dot, new LinearLayout.LayoutParams(AndroidUtilities.dp(7), AndroidUtilities.dp(7)));
                TextView label = new TextView(context);
                label.setTextSize(12);
                label.setTextColor(0xFFE3E6F0);
                label.setPadding(AndroidUtilities.dp(8), 0, 0, 0);
                label.setIncludeFontPadding(false);
                pill.addView(label, new LinearLayout.LayoutParams(-2, -2));
                pill.setTag(new Object[]{dot, label});
                view = pill;
            } else if (type == HEADER) {
                view = new HeaderCell(context);
            } else if (type == SHADOW) {
                view = new ShadowSectionCell(context, 8);
            } else if (type == INFO) {
                view = new TextInfoPrivacyCell(context);
            } else if (type == CHECK) {
                view = new TextCheckCell(context);
            } else if (type == SLIDER) {
                LinearLayout box = new LinearLayout(context);
                box.setOrientation(LinearLayout.VERTICAL);
                box.setPadding(AndroidUtilities.dp(20), AndroidUtilities.dp(10), AndroidUtilities.dp(20), AndroidUtilities.dp(10));
                TextView label = new TextView(context);
                label.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
                box.addView(label, new LinearLayout.LayoutParams(-1, -2));
                SeekBar seek = new SeekBar(context);
                box.addView(seek, new LinearLayout.LayoutParams(-1, -2));
                box.setTag(new Object[]{label, seek});
                view = box;
            } else if (type == NAV) {
                LinearLayout item = new LinearLayout(context);
                item.setGravity(Gravity.CENTER_VERTICAL);
                item.setOrientation(LinearLayout.HORIZONTAL);
                item.setPadding(AndroidUtilities.dp(16), AndroidUtilities.dp(12), AndroidUtilities.dp(16), AndroidUtilities.dp(12));
                FrameLayout iconBox = new FrameLayout(context);
                GradientDrawable tile = new GradientDrawable();
                tile.setColor(0xFF221C3A);
                tile.setCornerRadius(AndroidUtilities.dp(11));
                iconBox.setBackground(tile);
                ImageView icon = new ImageView(context);
                icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
                icon.setColorFilter(android.graphics.Color.WHITE);
                iconBox.addView(icon, new FrameLayout.LayoutParams(AndroidUtilities.dp(24), AndroidUtilities.dp(24), Gravity.CENTER));
                item.addView(iconBox, new LinearLayout.LayoutParams(AndroidUtilities.dp(38), AndroidUtilities.dp(38)));
                LinearLayout texts = new LinearLayout(context);
                texts.setOrientation(LinearLayout.VERTICAL);
                texts.setPadding(AndroidUtilities.dp(14), 0, 0, 0);
                TextView title = new TextView(context);
                title.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
                title.setTextSize(16);
                title.setTypeface(AndroidUtilities.getTypeface("fonts/rmedium.ttf"));
                texts.addView(title, new LinearLayout.LayoutParams(-1, -2));
                TextView detail = new TextView(context);
                detail.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
                detail.setTextSize(13);
                texts.addView(detail, new LinearLayout.LayoutParams(-1, -2));
                item.addView(texts, new LinearLayout.LayoutParams(0, -2, 1));
                item.setTag(new Object[]{iconBox, icon, title, detail});
                view = item;
            } else {
                view = new TextCell(context);
            }
            return new RecyclerListView.Holder(view);
        }

        @Override public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
            Row row = items.get(position);
            View view = holder.itemView;
            if (view instanceof HeaderCell) {
                ((HeaderCell) view).setText(row.title);
            } else if (view instanceof TextInfoPrivacyCell) {
                ((TextInfoPrivacyCell) view).setText(row.title);
            } else if (row.type == STATUS && view instanceof LinearLayout) {
                Object[] statusParts = (Object[]) view.getTag();
                TextView label = (TextView) statusParts[1];
                boolean connected = "connected".equals(row.detail);
                label.setText(row.title);
                GradientDrawable dotBg = new GradientDrawable();
                dotBg.setShape(GradientDrawable.OVAL);
                dotBg.setColor(connected ? 0xFF35C979 : 0xFF4C8DFF);
                ((View) statusParts[0]).setBackground(dotBg);
                GradientDrawable pillBg = new GradientDrawable();
                pillBg.setColor(isDarkTheme(context) ? 0xFF141923 : 0xFFF1F3F8);
                pillBg.setCornerRadius(AndroidUtilities.dp(20));
                pillBg.setStroke(AndroidUtilities.dp(1), isDarkTheme(context) ? 0xFF263244 : 0xFFD9DFEA);
                view.setBackground(pillBg);
                RecyclerView.LayoutParams pillParams = new RecyclerView.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                pillParams.setMargins(0, AndroidUtilities.dp(2), 0, AndroidUtilities.dp(12));
                view.setLayoutParams(pillParams);
            } else if (row.type == NAV && view instanceof LinearLayout) {
                Object[] parts = (Object[]) view.getTag();
                FrameLayout iconBox = (FrameLayout) parts[0];
                ImageView icon = (ImageView) parts[1];
                TextView title = (TextView) parts[2];
                TextView detail = (TextView) parts[3];
                title.setText(row.title);
                detail.setText(row.detail == null ? "" : row.detail);
                icon.setImageResource(row.icon);
                int tileColor = "ghost".equals(row.target) ? 0xFF7652D6 : "spy".equals(row.target) ? 0xFF26A69A : "custom".equals(row.target) ? 0xFFE65B9A : "general".equals(row.target) ? 0xFF7B61D1 : "support".equals(row.target) ? 0xFF9B6DFF : "server".equals(row.target) ? 0xFF7652D6 : 0xFF8654E8;
                GradientDrawable tile = new GradientDrawable();
                tile.setColor(tileColor);
                tile.setCornerRadius(AndroidUtilities.dp(12));
                iconBox.setBackground(tile);
                GradientDrawable cardBg = new GradientDrawable();
                cardBg.setColor(isDarkTheme(context) ? 0xFF13151F : 0xFFFFFFFF);
                cardBg.setCornerRadius(AndroidUtilities.dp(16));
                cardBg.setStroke(AndroidUtilities.dp(1), isDarkTheme(context) ? 0xFF2B2545 : 0xFFE5E7EF);
                if ("admin".equals(row.target)) cardBg.setStroke(AndroidUtilities.dp(1), 0xFFB78B35);
                view.setBackground(cardBg);
                RecyclerView.LayoutParams cardParams = new RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                cardParams.setMargins(AndroidUtilities.dp(16), AndroidUtilities.dp(3), AndroidUtilities.dp(16), AndroidUtilities.dp(7));
                view.setLayoutParams(cardParams);
            } else if (view instanceof TextCell) {
                TextCell cell = (TextCell) view;
                if ("server".equals(row.target) || (row.target != null && (row.target.startsWith("link_") || row.target.startsWith("spy_")))) {
                    cell.setTextAndValueAndIcon(row.title, row.detail, row.icon, position != items.size() - 1);
                } else {
                    cell.setTextAndIcon(row.title, row.icon, position != items.size() - 1);
                }
            } else if (view instanceof TextCheckCell) {
                TextCheckCell cell = (TextCheckCell) view;
                cell.setTextAndCheck(row.title, enabled(context, row.key), true);
                cell.setEnabled(true);
                cell.setBackground(Theme.createRoundRectDrawable(AndroidUtilities.dp(16), Theme.getColor(Theme.key_windowBackgroundWhite)));
                RecyclerView.LayoutParams checkParams = new RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                checkParams.setMargins(AndroidUtilities.dp(12), AndroidUtilities.dp(3), AndroidUtilities.dp(12), AndroidUtilities.dp(3));
                view.setLayoutParams(checkParams);
            } else if (row.type == SLIDER && view instanceof LinearLayout) {
                Object[] controls = (Object[]) view.getTag();
                TextView label = (TextView) controls[0];
                SeekBar seek = (SeekBar) controls[1];
                SharedPreferences prefs = preferences(context);
                int progress = prefs.getInt(row.key, 50);
                seek.setMax(100);
                seek.setProgress(progress);
                label.setText(row.title + ": " + (progress == 100 ? "∞" : (300 + progress * 17) + " MB"));
                seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                    @Override public void onProgressChanged(SeekBar bar, int value, boolean fromUser) {
                        label.setText(row.title + ": " + (value == 100 ? "∞" : (300 + value * 17) + " MB"));
                        if (fromUser) prefs.edit().putInt(row.key, value).apply();
                    }
                    @Override public void onStartTrackingTouch(SeekBar bar) { }
                    @Override public void onStopTrackingTouch(SeekBar bar) { }
                });
            }
        }
    }
}
