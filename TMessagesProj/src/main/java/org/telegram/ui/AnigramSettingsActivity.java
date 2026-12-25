package org.telegram.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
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
    private static final int HEADER = 0, INFO = 1, NAV = 2, CHECK = 3;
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
            default: return "Anigram";
        }
    }

    private ArrayList<Row> rows() {
        ArrayList<Row> rows = new ArrayList<>();
        if ("main".equals(screen)) {
            rows.add(Row.header("НАСТРОЙКИ ANIGRAM"));
            rows.add(Row.nav("Ghost Mode", "Управление сетевой активностью", "ghost"));
            rows.add(Row.nav("Spy Mode", "Локальное сохранение удалений и правок", "spy"));
            rows.add(Row.nav("Кастомизация", "Маркеры и значки интерфейса", "custom"));
            rows.add(Row.info("Настройки сохраняются локально на устройстве. Некоторые функции требуют подключения обработчиков и локального хранилища."));
        } else if ("ghost".equals(screen)) {
            rows.add(Row.header("ПРИВАТНОСТЬ"));
            rows.add(Row.check("Не читать сообщения", "ghost_no_read", "Блокирует отправку запросов отметки прочтения."));
            rows.add(Row.check("Не читать истории", "ghost_no_stories", "Не отправляет подтверждение просмотра историй."));
            rows.add(Row.check("Не отправлять онлайн", "ghost_no_online", "Ограничивает отправку статуса online."));
            rows.add(Row.check("Не отправлять печатает", "ghost_no_typing", "Не отправляет действия набора текста."));
            rows.add(Row.check("Читать при действиях", "ghost_read_on_action", "Разрешать отметку прочтения при отправке собственного сообщения."));
            rows.add(Row.info("Это локальные переключатели. Работа каждого пункта зависит от сетевого обработчика приложения и ограничений Telegram."));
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
        } else if (row.type == CHECK) {
            SharedPreferences prefs = preferences(getParentActivity());
            boolean next = !prefs.getBoolean(row.key, false);
            prefs.edit().putBoolean(row.key, next).apply();
            adapter.notifyItemChanged(position);
        }
    }

    private static class Row {
        int type; String title, detail, key, target;
        static Row header(String t) { Row r=new Row(); r.type=HEADER; r.title=t; return r; }
        static Row info(String t) { Row r=new Row(); r.type=INFO; r.title=t; return r; }
        static Row nav(String t,String d,String target) { Row r=new Row(); r.type=NAV; r.title=t; r.detail=d; r.target=target; return r; }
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
            if (type==HEADER) view=new HeaderCell(context);
            else if (type==INFO) view=new TextInfoPrivacyCell(context);
            else if (type==CHECK) view=new TextCheckCell(context);
            else view=new TextCell(context);
            return new RecyclerListView.Holder(view);
        }
        @Override public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
            Row row=items.get(position); View view=holder.itemView;
            if (view instanceof HeaderCell) ((HeaderCell)view).setText(row.title);
            else if (view instanceof TextInfoPrivacyCell) ((TextInfoPrivacyCell)view).setText(row.title);
            else if (view instanceof TextCell) ((TextCell)view).setTextAndValue(row.title, "›", position!=items.size()-1);
            else if (view instanceof TextCheckCell) {
                TextCheckCell cell=(TextCheckCell)view;
                cell.setTextAndCheck(row.title, enabled(context,row.key), true);
                cell.setEnabled(true);
            }
        }
    }
}
