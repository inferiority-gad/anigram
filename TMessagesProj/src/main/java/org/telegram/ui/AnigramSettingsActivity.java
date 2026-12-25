package org.telegram.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;
import android.view.ViewGroup;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.FrameLayout;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.BuildVars;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.HeaderCell;
import org.telegram.ui.Cells.TextCell;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.Components.RecyclerListView;

import java.util.ArrayList;

public class AnigramSettingsActivity extends BaseFragment {
    public static final String PREFS = "anigram_config";
    private static final int HEADER = 0, INFO = 1, NAV = 2, CHECK = 3, HERO = 4;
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

    @Override
    public View createView(Context context) {
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setAllowOverlayTitle(true);
        actionBar.setTitle(title());
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override public void onItemClick(int id) { if (id == -1) finishFragment(); }
        });
        FrameLayout root = new FrameLayout(context);
        root.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundGray));
        listView = new RecyclerListView(context);
        listView.setLayoutManager(new LinearLayoutManager(context, RecyclerView.VERTICAL, false));
        adapter = new ListAdapter(context);
        listView.setAdapter(adapter);
        root.addView(listView, new FrameLayout.LayoutParams(-1, -1));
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

    private ArrayList<Row> rows() {
        ArrayList<Row> rows = new ArrayList<>();
        if ("main".equals(screen)) {
            rows.add(Row.hero());
            rows.add(Row.header("КАТЕГОРИИ"));
            rows.add(Row.nav("Режим Призрака", "Ghost Mode · приватность", "ghost", R.drawable.ghost));
            rows.add(Row.nav("Шпион", "Spy Mode · локальная история", "spy", R.drawable.msg_edit));
            rows.add(Row.nav("Кастомизация", "Внешний вид Anigram", "custom", R.drawable.msg_palette));
            rows.add(Row.nav("Основные настройки мода", "Реклама, Premium и звонки", "general", R.drawable.msg_settings));
            rows.add(Row.nav("Подключить сервер Anigram", "Вход через официального бота", "server", R.drawable.msg_bot));
            rows.add(Row.nav("Owner Panel", "Статистика и управление поддержкой", "admin", R.drawable.msg_admins));
            rows.add(Row.info("Локальные настройки хранятся на устройстве. Серверные действия требуют действующей авторизации и прав владельца."));
        } else if ("ghost".equals(screen)) {
            rows.add(Row.header("ПРИВАТНОСТЬ"));
            rows.add(Row.check("Не читать сообщения", "ghost_no_read", "Блокирует отправку запросов отметки прочтения."));
            rows.add(Row.check("Не читать истории", "ghost_no_stories", "Не отправляет подтверждение просмотра историй."));
            rows.add(Row.check("Не отправлять онлайн", "ghost_no_online", "Ограничивает отправку статуса online."));
            rows.add(Row.check("Не отправлять печатает", "ghost_no_typing", "Не отправляет действия набора текста."));
            rows.add(Row.check("Читать при действиях", "ghost_read_on_action", "Разрешать отметку прочтения при отправке собственного сообщения."));
            rows.add(Row.info("Это локальные переключатели. Работа каждого пункта зависит от сетевого обработчика приложения и ограничений Telegram."));
        } else if ("general".equals(screen)) {
            rows.add(Row.header("ОСНОВНЫЕ НАСТРОЙКИ"));
            rows.add(Row.check("Локальный Telegram Premium", "general_local_premium", "Локально включает Premium-интерфейс только в этом клиенте. Серверный статус аккаунта не меняется."));
            rows.add(Row.check("Отключить рекламу", "general_disable_ads", "Скрывает рекламные сообщения, загружаемые клиентом."));
            rows.add(Row.info("Локальный Premium не предоставляет серверные преимущества Telegram и не меняет подписку аккаунта."));
        } else if ("admin".equals(screen)) {
            rows.add(Row.header("OWNER PANEL"));
            rows.add(Row.info("Панель управления требует серверной проверки роли OWNER. Тестовая видимость пункта меню не предоставляет административные права."));
            rows.add(Row.info("Статистика, просмотр TON-платежей, подтверждение и выдача значков пока не подключены к этому экрану."));
        } else if ("spy".equals(screen)) {
            rows.add(Row.header("ЛОКАЛЬНАЯ ИСТОРИЯ"));
            rows.add(Row.check("Сохранять удалённые сообщения", "spy_deleted_messages", "Сохранять локальную копию до обработки удаления."));
            rows.add(Row.check("Сохранять историю правок", "spy_edit_history", "Сохранять предыдущий текст изменённых сообщений."));
            rows.add(Row.info("Переключатели сохраняются сейчас. Запись и просмотр истории в SQLite подключаются отдельным этапом."));
        } else {
            rows.add(Row.header("ВНЕШНИЙ ВИД"));
            rows.add(Row.check("Показывать маркер удалённого сообщения", "custom_deleted_marker", "Отображение локального маркера после подключения Spy Mode."));
            rows.add(Row.check("Показывать значок Ghost Mode", "custom_ghost_icon", "Быстрый индикатор состояния приватности."));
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
            else if ("admin".equals(row.target)) presentFragment(new AnigramAdminActivity());
        } else if (row.type == CHECK) {
            SharedPreferences prefs = preferences(getParentActivity());
            boolean next = !prefs.getBoolean(row.key, false);
            prefs.edit().putBoolean(row.key, next).apply();
            adapter.notifyItemChanged(position);
        }
    }

    private static class Row {
        int type; String title, detail, key, target; int icon;
        static Row hero() { Row r=new Row(); r.type=HERO; return r; }
        static Row header(String t) { Row r=new Row(); r.type=HEADER; r.title=t; return r; }
        static Row info(String t) { Row r=new Row(); r.type=INFO; r.title=t; return r; }
        static Row nav(String t,String d,String target,int icon) { Row r=new Row(); r.type=NAV; r.title=t; r.detail=d; r.target=target; r.icon=icon; return r; }
        static Row check(String t,String key,String d) { Row r=new Row(); r.type=CHECK; r.title=t; r.key=key; r.detail=d; return r; }
    }

    private class ListAdapter extends RecyclerListView.SelectionAdapter {
        final Context context; final ArrayList<Row> items;
        ListAdapter(Context context) { this.context=context; items=rows(); }
        @Override public int getItemCount() { return items.size(); }
        @Override public int getItemViewType(int position) { return items.get(position).type; }
        @Override public boolean isEnabled(RecyclerView.ViewHolder holder) { return holder.getItemViewType()==NAV || holder.getItemViewType()==CHECK; }
        @Override public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int type) {
            View view;
            if (type==HERO) {
                LinearLayout hero = new LinearLayout(context); hero.setGravity(Gravity.CENTER); hero.setOrientation(LinearLayout.VERTICAL); hero.setPadding(AndroidUtilities.dp(16), AndroidUtilities.dp(26), AndroidUtilities.dp(16), AndroidUtilities.dp(22));
                ImageView logo = new ImageView(context); logo.setImageResource(R.drawable.anigram_logo); logo.setScaleType(ImageView.ScaleType.FIT_CENTER); hero.addView(logo, new LinearLayout.LayoutParams(AndroidUtilities.dp(76), AndroidUtilities.dp(76)));
                TextView name = new TextView(context); name.setText("Anigram"); name.setTextSize(23); name.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD); name.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText)); name.setGravity(Gravity.CENTER); hero.addView(name);
                TextView version = new TextView(context); version.setText("Android · " + BuildVars.BUILD_VERSION_STRING); version.setTextSize(12); version.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText)); version.setGravity(Gravity.CENTER); hero.addView(version); view=hero;
            } else if (type==HEADER) view=new HeaderCell(context);
            else if (type==INFO) view=new TextInfoPrivacyCell(context);
            else if (type==CHECK) view=new TextCheckCell(context);
            else view=new TextCell(context);
            return new RecyclerListView.Holder(view);
        }
        @Override public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
            Row row=items.get(position); View view=holder.itemView;
            if (view instanceof HeaderCell) ((HeaderCell)view).setText(row.title);
            else if (view instanceof TextInfoPrivacyCell) ((TextInfoPrivacyCell)view).setText(row.title);
            else if (view instanceof TextCell) ((TextCell)view).setTextAndIcon(row.title, row.icon, position!=items.size()-1);
            else if (view instanceof TextCheckCell) {
                TextCheckCell cell=(TextCheckCell)view;
                cell.setTextAndCheck(row.title, enabled(context,row.key), true);
                cell.setEnabled(true);
            }
        }
    }
}
