package com.r70.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Launcher menu. One activity, three screens (MODE extra):
 *   main       - list of sections
 *   favorites  - edit the home list (order, add, remove)
 *   keys       - long-press bindings for 0-9 * #
 */
public class MenuActivity extends Activity {
    private static final String MODE = "mode";
    private static final int REQ_ADD_FAV = 1;
    private static final int REQ_BIND = 2;

    private String mode;
    private Prefs prefs;
    private ListView list;
    private final List<Item> items = new ArrayList<>();
    private String pendingKey;

    /** One row in any of the screens. */
    private static final class Item {
        final String title, sub, target;
        final Runnable action;
        Item(String title, String sub, String target, Runnable action) {
            this.title = title; this.sub = sub; this.target = target; this.action = action;
        }
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        mode = getIntent().getStringExtra(MODE);
        if (mode == null) mode = "main";
        if (b != null) pendingKey = b.getString("pendingKey");

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        String title = mode.equals("favorites") ? "Главный экран"
                : mode.equals("keys") ? "Быстрый запуск" : "Меню";
        root.addView(Ui.header(this, title));

        list = new ListView(this);
        list.setDivider(null);
        list.setSelector(Ui.pill(this));
        list.setVerticalScrollBarEnabled(false);
        list.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), 0);
        list.setAdapter(new Adapter());
        list.setOnItemClickListener((p, v, pos, id) -> { Runnable r = items.get(pos).action; if (r != null) r.run(); });
        list.setOnItemLongClickListener((p, v, pos, id) -> { secondary(pos); return true; });
        root.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        String left = mode.equals("favorites") ? "Опции" : mode.equals("keys") ? "Снять" : null;
        root.addView(Ui.softKeys(this, left, "Выбрать", "Назад"));
        setContentView(root);
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("pendingKey", pendingKey);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        int sel = Math.max(0, list.getSelectedItemPosition());
        build();
        ((BaseAdapter) list.getAdapter()).notifyDataSetChanged();
        list.setSelection(Math.min(sel, Math.max(0, items.size() - 1)));
        list.requestFocus();
    }

    private void build() {
        items.clear();
        switch (mode) {
            case "favorites": buildFavorites(); break;
            case "keys": buildKeys(); break;
            default: buildMain();
        }
    }

    private void buildMain() {
        items.add(new Item("Главный экран", "Какие приложения в списке и в каком порядке", null,
                () -> open("favorites")));
        items.add(new Item("Быстрый запуск", "Долгое нажатие клавиши открывает приложение", null,
                () -> open("keys")));
        boolean wp = Prefs.BG_WALLPAPER.equals(prefs.background());
        items.add(new Item("Фон", wp ? "Обои системы" : "Тёмный", null, () -> {
            prefs.setBackground(wp ? Prefs.BG_DARK : Prefs.BG_WALLPAPER);
            refresh();
        }));
        items.add(new Item("Все приложения", "Также: джойстик вправо на главном экране", null,
                () -> startActivity(new Intent(this, AppsActivity.class))));
        items.add(new Item("Настройки телефона", null, null,
                () -> startActivity(new Intent(Settings.ACTION_SETTINGS))));
        items.add(new Item("Лаунчер по умолчанию", "Выбрать главный экран системы", null,
                () -> startActivity(new Intent(Settings.ACTION_HOME_SETTINGS))));
    }

    private void buildFavorites() {
        for (String t : prefs.favorites()) {
            Apps.Entry e = Apps.find(this, t);
            items.add(new Item(e != null ? e.label : t, e == null ? "не найдено" : null, t,
                    null));
        }
        for (int i = 0; i < items.size(); i++) {
            final int pos = i;
            Item it = items.get(i);
            items.set(i, new Item(it.title, it.sub, it.target, () -> secondary(pos)));
        }
        items.add(new Item("+ Добавить приложение", null, null, () -> pick(REQ_ADD_FAV, "Добавить")));
    }

    private void buildKeys() {
        for (final String k : Prefs.KEYS) {
            String t = prefs.binding(k);
            Apps.Entry e = Apps.find(this, t);
            String sub = t == null ? "не назначено" : e == null ? "приложение удалено" : e.label;
            items.add(new Item("Клавиша " + k, sub, t, () -> {
                pendingKey = k;
                pick(REQ_BIND, "Клавиша " + k);
            }));
        }
    }

    /** Menu key / long press: options for the selected row. */
    private void secondary(int pos) {
        if (pos < 0 || pos >= items.size()) return;
        if (mode.equals("keys")) {
            String k = Prefs.KEYS[pos];
            if (prefs.binding(k) != null) {
                prefs.setBinding(k, null);
                Toast.makeText(this, "Клавиша " + k + " освобождена", Toast.LENGTH_SHORT).show();
                refresh();
            }
            return;
        }
        if (!mode.equals("favorites")) return;
        final List<String> favs = prefs.favorites();
        if (pos >= favs.size()) return;
        String[] ops = {"Выше", "Ниже", "Убрать"};
        new AlertDialog.Builder(this)
                .setTitle(items.get(pos).title)
                .setItems(ops, (d, w) -> {
                    int to = pos;
                    if (w == 0 && pos > 0) { Collections.swap(favs, pos, pos - 1); to = pos - 1; }
                    else if (w == 1 && pos < favs.size() - 1) { Collections.swap(favs, pos, pos + 1); to = pos + 1; }
                    else if (w == 2) favs.remove(pos);
                    prefs.setFavorites(favs);
                    build();
                    ((BaseAdapter) list.getAdapter()).notifyDataSetChanged();
                    list.setSelection(Math.min(to, items.size() - 1));
                })
                .show();
    }

    private void open(String m) {
        startActivity(new Intent(this, MenuActivity.class).putExtra(MODE, m));
        Ui.noAnim(this);
    }

    private void pick(int req, String title) {
        startActivityForResult(new Intent(this, AppsActivity.class)
                .putExtra(AppsActivity.EXTRA_PICK, true)
                .putExtra(AppsActivity.EXTRA_TITLE, title), req);
        Ui.noAnim(this);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null) return;
        String t = data.getStringExtra(AppsActivity.RESULT_TARGET);
        if (t == null) return;
        if (req == REQ_ADD_FAV) {
            List<String> f = prefs.favorites();
            if (!f.contains(t)) f.add(t);
            prefs.setFavorites(f);
        } else if (req == REQ_BIND && pendingKey != null) {
            prefs.setBinding(pendingKey, t);
            pendingKey = null;
        }
    }

    /** Called from the app list: "assign to key…" for a given app. */
    static void pickKeyFor(Activity a, Apps.Entry e) {
        final Prefs p = new Prefs(a);
        String[] labels = new String[Prefs.KEYS.length];
        for (int i = 0; i < labels.length; i++) {
            Apps.Entry cur = Apps.find(a, p.binding(Prefs.KEYS[i]));
            labels[i] = Prefs.KEYS[i] + (cur != null ? "  ·  " + cur.label : "");
        }
        new AlertDialog.Builder(a)
                .setTitle("Клавиша для «" + e.label + "»")
                .setItems(labels, (d, w) -> {
                    p.setBinding(Prefs.KEYS[w], e.target);
                    Toast.makeText(a, "Удержание " + Prefs.KEYS[w] + " → " + e.label, Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            secondary(list.getSelectedItemPosition());
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            finish();
            Ui.noAnim(this);
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    private final class Adapter extends BaseAdapter {
        @Override public int getCount() { return items.size(); }
        @Override public Object getItem(int p) { return items.get(p); }
        @Override public long getItemId(int p) { return p; }

        @Override
        public View getView(int pos, View v, ViewGroup parent) {
            if (v == null) {
                v = Ui.row(MenuActivity.this, true, true);
                v.setFocusable(false);
                v.setClickable(false);
                v.setBackground(null);
            }
            Item it = items.get(pos);
            ImageView icon = v.findViewById(Ui.R_ICON);
            Apps.Entry e = it.target != null ? Apps.find(MenuActivity.this, it.target) : null;
            icon.setVisibility(e != null ? View.VISIBLE : View.GONE);
            if (e != null) icon.setImageDrawable(e.icon(MenuActivity.this));
            ((TextView) v.findViewById(Ui.R_TITLE)).setText(it.title);
            TextView sub = v.findViewById(Ui.R_SUB);
            sub.setText(it.sub == null ? "" : it.sub);
            sub.setVisibility(it.sub == null ? View.GONE : View.VISIBLE);
            return v;
        }
    }
}
