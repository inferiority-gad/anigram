package org.telegram.ui;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.ContentValues;
import android.net.Uri;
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
    private static final int HEADER = 0, INFO = 1, NAV = 2, CHECK = 3, HERO = 4, SHADOW = 5, SLIDER = 6;
    private static final String PRIVATE_PREFS = "anigram_private";
    private static final String SESSION_TOKEN = "session_token";
    private static final int REQUEST_PROFILE_BACKGROUND = 7624;
    private static final String PROFILE_CUSTOM_PREFS = "anigram_profile_customization";
    private static final String PROFILE_BACKGROUND_URI = "profile_background_uri";
    private final String screen;
    private RecyclerListView listView;
    private ListAdapter adapter;

    public AnigramSettingsActivity() { this("main"); }
    public AnigramSettingsActivity(String screen) { this.screen = screen == null ? "main" : screen; }

    public static SharedPreferences preferences(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static boolean enabled(Context context, String key) {
        return preferences(context).getBoolean(key, false);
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
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override public void onItemClick(int id) { if (id == -1) finishFragment(); }
        });

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundGray));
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

    private String title() {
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
            rows.add(Row.header("Категории"));
            rows.add(Row.nav("Режим Призрака", "Ghost Mode · приватность", "ghost", R.drawable.ghost));
            rows.add(Row.nav("Шпион", "Spy Mode · локальная история", "spy", R.drawable.msg_edit));
            rows.add(Row.nav("Кастомизация", "Внешний вид Anigram", "custom", R.drawable.msg_palette));
            rows.add(Row.nav("Основные настройки мода", "Реклама, Premium и звонки", "general", R.drawable.msg_settings));
            rows.add(Row.nav("Поддержка и Другое", "Поддержать Anigram и настройки", "support", R.drawable.msg_settings));
            rows.add(Row.shadow());
            rows.add(Row.header("Сервис"));
            rows.add(Row.nav("Сервер Anigram", hasServerSession(context) ? "Подключён" : "Подключить", "server", R.drawable.msg_bot));
            if (isOwner()) {
                rows.add(Row.shadow());
                rows.add(Row.header("Управление"));
                rows.add(Row.nav("Owner Panel", "Только владелец", "admin", R.drawable.msg_admins));
            }
            rows.add(Row.shadow());
            rows.add(Row.header("Ссылки"));
            rows.add(Row.nav("Канал", "@anigram_official", "link_channel", R.drawable.msg_bot));
            rows.add(Row.nav("Чат", "@anigramchat", "link_chat", R.drawable.msg_bot));
            rows.add(Row.nav("Релизы", "@AnigramReleases", "link_releases", R.drawable.msg_bot));
        } else if ("ghost".equals(screen)) {
            rows.add(Row.header("ПРИВАТНОСТЬ"));
            rows.add(Row.check("Не отправлять статус «в сети»", "ghost_no_online", "Отключает автоматические запросы обновления статуса присутствия из клиента."));
            rows.add(Row.check("Не отправлять статус «печатает…»", "ghost_no_typing", "Блокирует исходящие запросы typing/uploading для обычных чатов."));
            rows.add(Row.check("Не отправлять отметку о прочтении", "ghost_no_read", "Блокирует запросы подтверждения прочтения; сообщения могут оставаться непрочитанными."));
            rows.add(Row.info("Скрытие просмотра историй без отметки пока не реализовано. Фактическое отображение статуса зависит также от настроек приватности Telegram."));
        } else if ("general".equals(screen)) {
            rows.add(Row.header("ОСНОВНЫЕ НАСТРОЙКИ"));
            rows.add(Row.check("Локальный Telegram Premium", "general_local_premium", "Локально включает Premium-интерфейс только в этом клиенте. Серверный статус аккаунта не меняется."));
            rows.add(Row.info("Локальный Premium меняет только оформление клиента; серверные функции Telegram не активируются."));
            rows.add(Row.check("Отключить рекламу", "general_disable_ads", "Скрывает рекламные сообщения, загружаемые клиентом."));
            rows.add(Row.info("Скрываются только рекламные сообщения, которые клиент распознаёт как рекламу."));
            rows.add(Row.info("Локальный Premium не предоставляет серверные преимущества Telegram и не меняет подписку аккаунта."));
        } else if ("admin".equals(screen)) {
            rows.add(Row.header("УПРАВЛЕНИЕ"));
            rows.add(Row.info("Панель владельца. Все административные запросы дополнительно проверяются сервером."));
        } else if ("spy".equals(screen)) {
            rows.add(Row.header("ЛОКАЛЬНАЯ ИСТОРИЯ"));
            rows.add(Row.check("Сохранять удалённые сообщения", "spy_deleted_messages", "Сохранять локальную копию до обработки удаления."));
            rows.add(Row.info("История доступна только локально на этом устройстве."));
            rows.add(Row.nav("Открыть историю", "Удалённые сообщения и предыдущие версии · до 200 записей", "spy_history", R.drawable.msg_search));
            rows.add(Row.check("Сохранять историю правок", "spy_edit_history", "Сохранять предыдущий текст изменённых сообщений."));
            rows.add(Row.info("Сохраняются только версии сообщений, которые приложение успело получить."));

            rows.add(Row.nav("Управление исключениями", "Добавить ID или выбрать чат", "spy_exceptions", R.drawable.msg_settings));
            rows.add(Row.nav("Экспорт базы данных", "Downloads/anigram_spy.db", "spy_export", R.drawable.msg_settings));
            rows.add(Row.info("Сохраняются только события и версии сообщений, которые приложение успело получить. Вложения, история чтения и история онлайн пока не поддерживаются."));
        } else {
            rows.add(Row.header("ПРОФИЛЬ"));
            String savedBackground = context.getSharedPreferences(PROFILE_CUSTOM_PREFS, Context.MODE_PRIVATE).getString(PROFILE_BACKGROUND_URI, null);
            rows.add(Row.nav("Свой фон профиля", savedBackground == null ? "Выбрать изображение из галереи" : "Собственное изображение установлено", "profile_bg_pick", R.drawable.msg_palette));
            rows.add(Row.nav("Вернуть фон сакуры", "Сбросить собственное изображение", "profile_bg_reset", R.drawable.msg_settings));
            rows.add(Row.info("Фон применяется только к вашему профилю и хранится локально на этом устройстве."));
            rows.add(Row.shadow());
            rows.add(Row.header("ВНЕШНИЙ ВИД"));
            rows.add(Row.info("ПРЕДПРОСМОТР: сообщение удалено · 12:45"));
            rows.add(Row.check("Показывать маркер удалённого сообщения", "custom_deleted_marker", "Отображение локального маркера после подключения Spy Mode."));
            rows.add(Row.info("Маркер отображается, когда для чата доступна локальная история удалений."));
            rows.add(Row.check("Полупрозрачные удалёнки", "custom_deleted_translucent", "Снижает непрозрачность удалённых сообщений."));
            rows.add(Row.info("Эффект применяется только к сообщениям, помеченным локальной историей."));
            rows.add(Row.check("Статус призрака в списке диалогов", "custom_ghost_icon", "Быстрая кнопка Ghost Mode в шапке чатов."));
            rows.add(Row.info("Показывает индикатор состояния в интерфейсе, не меняя сетевое поведение."));
            rows.add(Row.check("Показывать ID и DC в профиле", "custom_profile_id_dc", "Настройка отображения ID и дата-центра профиля."));
            rows.add(Row.info("Показывает технические данные текущего профиля."));
            rows.add(Row.info("Параметры интерфейса сохраняются локально."));
        }
        return rows;
    }

    private void onRowClick(int position) {
        Row row = adapter.items.get(position);
        if (row.type == NAV) {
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
            else if ("profile_bg_pick".equals(row.target)) chooseProfileBackground();
            else if ("profile_bg_reset".equals(row.target)) resetProfileBackground();
        } else if (row.type == CHECK) {
            SharedPreferences prefs = preferences(getParentActivity());
            boolean next = !prefs.getBoolean(row.key, false);
            prefs.edit().putBoolean(row.key, next).apply();
            if ("ghost_mode_enabled".equals(row.key)) {
                preferences(getParentActivity()).edit().putBoolean("ghost_expanded", true).apply();
                adapter.items.clear();
                adapter.items.addAll(rows(getParentActivity()));
                adapter.notifyDataSetChanged();
            } else {
                adapter.notifyItemChanged(position);
            }
        }
    }


    private void chooseProfileBackground() {
        Context context = getParentActivity();
        if (context == null) return;
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try {
            startActivityForResult(intent, REQUEST_PROFILE_BACKGROUND);
        } catch (Exception e) {
            Toast.makeText(context, "Не удалось открыть галерею", Toast.LENGTH_LONG).show();
        }
    }

    private void resetProfileBackground() {
        Context context = getParentActivity();
        if (context == null) return;
        context.getSharedPreferences(PROFILE_CUSTOM_PREFS, Context.MODE_PRIVATE).edit().remove(PROFILE_BACKGROUND_URI).apply();
        if (adapter != null) {
            adapter.allItems.clear();
            adapter.allItems.addAll(rows(context));
            adapter.filter("");
        }
        Toast.makeText(context, "Установлен фон сакуры", Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onActivityResultFragment(int requestCode, int resultCode, Intent data) {
        super.onActivityResultFragment(requestCode, resultCode, data);
        if (requestCode != REQUEST_PROFILE_BACKGROUND || resultCode != android.app.Activity.RESULT_OK || data == null || data.getData() == null) return;
        Context context = getParentActivity();
        if (context == null) return;
        Uri uri = data.getData();
        try {
            context.getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            context.getSharedPreferences(PROFILE_CUSTOM_PREFS, Context.MODE_PRIVATE).edit().putString(PROFILE_BACKGROUND_URI, uri.toString()).apply();
            if (adapter != null) {
                adapter.allItems.clear();
                adapter.allItems.addAll(rows(context));
                adapter.filter("");
            }
            Toast.makeText(context, "Фон профиля сохранён", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(context, "Не удалось сохранить доступ к изображению", Toast.LENGTH_LONG).show();
        }
    }

    private void showSpyExceptions() {
        Context context = getParentActivity();
        if (context == null) return;
        MessagesStorage.getInstance(currentAccount).getAnigramSpyExceptions(ids -> {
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
        MessagesStorage.getInstance(currentAccount).setAnigramSpyException(dialogId, excluded, () -> {
            if (context != null) Toast.makeText(context, excluded ? "Чат добавлен в исключения" : "Чат удалён из исключений", Toast.LENGTH_SHORT).show();
        });
    }

    private void exportSpyDatabase() {
        Context context = getParentActivity();
        if (context == null) return;
        File temp = new File(context.getCacheDir(), "anigram_spy.db");
        MessagesStorage.getInstance(currentAccount).exportAnigramSpyDatabase(temp, (file, error) -> {
            if (error != null || file == null) {
                BulletinFactory.of(this).createSimpleBulletin(R.raw.contact_check, "Не удалось экспортировать базу: " + (error == null ? "ошибка" : error)).show();
                return;
            }
            try {
                if (Build.VERSION.SDK_INT >= 29) {
                    ContentValues values = new ContentValues();
                    values.put(MediaStore.MediaColumns.DISPLAY_NAME, "anigram_spy.db");
                    values.put(MediaStore.MediaColumns.MIME_TYPE, "application/vnd.sqlite3");
                    values.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                    values.put(MediaStore.MediaColumns.IS_PENDING, 1);
                    Uri uri = context.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
                    if (uri == null) throw new IllegalStateException("Downloads provider не создал файл");
                    try (InputStream in = new FileInputStream(file); OutputStream out = context.getContentResolver().openOutputStream(uri, "w")) {
                        if (out == null) throw new IllegalStateException("Не удалось открыть файл Downloads");
                        byte[] buffer = new byte[8192];
                        int read;
                        while ((read = in.read(buffer)) != -1) out.write(buffer, 0, read);
                        out.flush();
                    }
                    ContentValues ready = new ContentValues();
                    ready.put(MediaStore.MediaColumns.IS_PENDING, 0);
                    context.getContentResolver().update(uri, ready, null, null);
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
            return holder.getItemViewType() == NAV || holder.getItemViewType() == CHECK;
        }

        @Override public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int type) {
            View view;
            if (type == HERO) {
                LinearLayout hero = new LinearLayout(context);
                hero.setGravity(Gravity.CENTER);
                hero.setOrientation(LinearLayout.VERTICAL);
                hero.setPadding(AndroidUtilities.dp(16), AndroidUtilities.dp(24), AndroidUtilities.dp(16), AndroidUtilities.dp(22));

                FrameLayout logoHolder = new FrameLayout(context);
                logoHolder.setBackground(Theme.createRoundRectDrawable(AndroidUtilities.dp(20), Theme.getColor(Theme.key_windowBackgroundWhite)));
                LinearLayout.LayoutParams holderParams = new LinearLayout.LayoutParams(AndroidUtilities.dp(72), AndroidUtilities.dp(72));
                holderParams.bottomMargin = AndroidUtilities.dp(9);
                hero.addView(logoHolder, holderParams);

                ImageView logo = new ImageView(context);
                logo.setImageResource(R.drawable.anigram_logo);
                logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
                logoHolder.addView(logo, new FrameLayout.LayoutParams(AndroidUtilities.dp(60), AndroidUtilities.dp(60), Gravity.CENTER));

                TextView name = new TextView(context);
                name.setText("Anigram");
                name.setTextSize(22);
                name.setTypeface(AndroidUtilities.getTypeface("fonts/rmedium.ttf"));
                name.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
                name.setGravity(Gravity.CENTER);
                name.setMaxLines(1);
                name.setIncludeFontPadding(false);
                hero.addView(name, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

                TextView version = new TextView(context);
                version.setText("Anigram for Android • v1.0");
                version.setTextSize(13);
                version.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
                version.setGravity(Gravity.CENTER);
                version.setMaxLines(1);
                version.setIncludeFontPadding(false);
                LinearLayout.LayoutParams versionParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                versionParams.topMargin = AndroidUtilities.dp(4);
                hero.addView(version, versionParams);
                view = hero;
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
                item.setPadding(AndroidUtilities.dp(18), AndroidUtilities.dp(10), AndroidUtilities.dp(18), AndroidUtilities.dp(10));
                FrameLayout iconBox = new FrameLayout(context);
                GradientDrawable tile = new GradientDrawable();
                tile.setColor(0xFF8654E8);
                tile.setCornerRadius(AndroidUtilities.dp(12));
                iconBox.setBackground(tile);
                ImageView icon = new ImageView(context);
                icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
                icon.setColorFilter(android.graphics.Color.WHITE);
                iconBox.addView(icon, new FrameLayout.LayoutParams(AndroidUtilities.dp(24), AndroidUtilities.dp(24), Gravity.CENTER));
                item.addView(iconBox, new LinearLayout.LayoutParams(AndroidUtilities.dp(42), AndroidUtilities.dp(42)));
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
            } else if (row.type == NAV && view instanceof LinearLayout) {
                Object[] parts = (Object[]) view.getTag();
                FrameLayout iconBox = (FrameLayout) parts[0];
                ImageView icon = (ImageView) parts[1];
                TextView title = (TextView) parts[2];
                TextView detail = (TextView) parts[3];
                title.setText(row.title);
                detail.setText(row.detail == null ? "" : row.detail);
                icon.setImageResource(row.icon);
                int tileColor = "ghost".equals(row.target) ? 0xFF7652D6 : "spy".equals(row.target) ? 0xFF26A69A : "custom".equals(row.target) ? 0xFFE65B9A : "general".equals(row.target) ? 0xFF7B61D1 : "support".equals(row.target) ? 0xFF0098EA : "server".equals(row.target) ? 0xFF3978D8 : 0xFF8654E8;
                GradientDrawable tile = new GradientDrawable();
                tile.setColor(tileColor);
                tile.setCornerRadius(AndroidUtilities.dp(12));
                iconBox.setBackground(tile);
                view.setBackground(Theme.createRoundRectDrawable(AndroidUtilities.dp(18), Theme.getColor(Theme.key_windowBackgroundWhite)));
                RecyclerView.LayoutParams cardParams = new RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                cardParams.setMargins(AndroidUtilities.dp(12), AndroidUtilities.dp(4), AndroidUtilities.dp(12), AndroidUtilities.dp(4));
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
