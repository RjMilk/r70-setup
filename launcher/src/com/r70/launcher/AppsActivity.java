package com.r70.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * All apps A-Z. Digits filter by T9, joystick left/right jumps between letters,
 * the alphabet strip on the right can be tapped or dragged.
 * With EXTRA_PICK it works as an app picker and returns the chosen target.
 */
public class AppsActivity extends Activity {
    static final String EXTRA_PICK = "pick";
    static final String EXTRA_TITLE = "title";
    static final String RESULT_TARGET = "target";

    private boolean pick;
    private String query = "";
    private final List<Apps.Entry> shown = new ArrayList<>();
    private ListView list;
    private TextView queryView;
    private LinearLayout strip;
    private Adapter adapter;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        pick = getIntent().getBooleanExtra(EXTRA_PICK, false);
        String title = getIntent().getStringExtra(EXTRA_TITLE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Ui.header(this, title != null ? title : "Приложения"),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        queryView = new TextView(this);
        queryView.setTextColor(Ui.MINT);
        queryView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        queryView.setTypeface(Typeface.MONOSPACE);
        queryView.setPadding(0, 0, Ui.dp(this, 16), 0);
        head.addView(queryView);
        root.addView(head);

        FrameLayout body = new FrameLayout(this);
        list = new ListView(this);
        list.setDivider(null);
        list.setSelector(Ui.pill(this));
        list.setVerticalScrollBarEnabled(false);
        list.setItemsCanFocus(false);
        list.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 26), 0);
        list.setClipToPadding(false);
        adapter = new Adapter();
        list.setAdapter(adapter);
        list.setOnItemClickListener((p, v, pos, id) -> choose(shown.get(pos)));
        list.setOnItemLongClickListener((p, v, pos, id) -> { options(shown.get(pos)); return true; });
        body.addView(list);

        strip = new LinearLayout(this);
        strip.setOrientation(LinearLayout.VERTICAL);
        strip.setGravity(Gravity.CENTER_HORIZONTAL);
        strip.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(Ui.dp(this, 24),
                ViewGroup.LayoutParams.MATCH_PARENT, Gravity.END);
        body.addView(strip, slp);
        strip.setOnTouchListener(this::onStripTouch);

        root.addView(body, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(Ui.softKeys(this, pick ? null : "Опции", pick ? "Выбрать" : "Открыть", "Назад"));
        setContentView(root);
        refresh();
    }

    private void refresh() {
        shown.clear();
        for (Apps.Entry e : Apps.all(this)) if (Apps.matches(e, query)) shown.add(e);
        adapter.notifyDataSetChanged();
        queryView.setText(query);
        buildStrip();
        list.setSelection(0);
        list.requestFocus();
    }

    private void buildStrip() {
        strip.removeAllViews();
        char prev = 0;
        for (Apps.Entry e : shown) {
            if (e.section == prev) continue;
            prev = e.section;
            TextView t = new TextView(this);
            t.setText(String.valueOf(e.section));
            t.setTextColor(Ui.TEXT_3);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            t.setGravity(Gravity.CENTER);
            strip.addView(t, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        }
    }

    private boolean onStripTouch(View v, MotionEvent ev) {
        int n = strip.getChildCount();
        if (n == 0) return false;
        int i = (int) (ev.getY() / Math.max(1, v.getHeight()) * n);
        i = Math.max(0, Math.min(n - 1, i));
        char letter = ((TextView) strip.getChildAt(i)).getText().charAt(0);
        for (int p = 0; p < shown.size(); p++) {
            if (shown.get(p).section == letter) { list.setSelection(p); break; }
        }
        return true;
    }

    /** Jump to the first item of the previous (-1) or next (+1) letter. */
    private void jumpSection(int dir) {
        int pos = Math.max(0, list.getSelectedItemPosition());
        if (shown.isEmpty()) return;
        char cur = shown.get(pos).section;
        if (dir > 0) {
            for (int p = pos + 1; p < shown.size(); p++)
                if (shown.get(p).section != cur) { list.setSelection(p); return; }
        } else {
            int p = pos - 1;
            while (p >= 0 && shown.get(p).section == cur) p--;   // start of current group's predecessor
            if (p < 0) { list.setSelection(0); return; }
            char prev = shown.get(p).section;
            while (p > 0 && shown.get(p - 1).section == prev) p--;
            list.setSelection(p);
        }
    }

    private void choose(Apps.Entry e) {
        if (pick) {
            setResult(RESULT_OK, new Intent().putExtra(RESULT_TARGET, e.target));
            finish();
            Ui.noAnim(this);
        } else {
            Apps.launch(this, e.target);
        }
    }

    private Apps.Entry selected() {
        int p = list.getSelectedItemPosition();
        return p >= 0 && p < shown.size() ? shown.get(p) : null;
    }

    private void options(Apps.Entry e) {
        if (pick || e == null) return;
        final Prefs prefs = new Prefs(this);
        final boolean isFav = prefs.favorites().contains(e.target);
        String[] items = {
                isFav ? "Убрать с главного экрана" : "Добавить на главный экран",
                "Назначить клавише…",
                "О приложении"};
        new AlertDialog.Builder(this)
                .setTitle(e.label)
                .setItems(items, (d, which) -> {
                    if (which == 0) {
                        List<String> f = prefs.favorites();
                        if (isFav) f.remove(e.target); else f.add(e.target);
                        prefs.setFavorites(f);
                        Toast.makeText(this, isFav ? "Убрано" : "Добавлено", Toast.LENGTH_SHORT).show();
                    } else if (which == 1) {
                        MenuActivity.pickKeyFor(this, e);
                    } else if (which == 2) {
                        android.content.ComponentName cn = Apps.component(this, e.target);
                        if (cn != null) startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", cn.getPackageName(), null)));
                    }
                })
                .show();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode >= KeyEvent.KEYCODE_0 && keyCode <= KeyEvent.KEYCODE_9) {
            query += (char) ('0' + keyCode - KeyEvent.KEYCODE_0);
            refresh();
            return true;
        }
        switch (keyCode) {
            case KeyEvent.KEYCODE_BACK:
                if (!query.isEmpty()) {
                    query = query.substring(0, query.length() - 1);
                    refresh();
                } else {
                    finish();
                    Ui.noAnim(this);
                }
                return true;
            case KeyEvent.KEYCODE_STAR:
                query = "";
                refresh();
                return true;
            case KeyEvent.KEYCODE_MENU:
                options(selected());
                return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                jumpSection(+1);
                return true;
            case KeyEvent.KEYCODE_DPAD_LEFT:
                jumpSection(-1);
                return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    private final class Adapter extends BaseAdapter {
        @Override public int getCount() { return shown.size(); }
        @Override public Object getItem(int p) { return shown.get(p); }
        @Override public long getItemId(int p) { return p; }

        @Override
        public View getView(int pos, View v, ViewGroup parent) {
            if (v == null) {
                v = Ui.row(AppsActivity.this, true, false);
                // ListView handles focus itself; rows must not steal it.
                v.setFocusable(false);
                v.setClickable(false);
                v.setBackground(null);
            }
            Apps.Entry e = shown.get(pos);
            ((ImageView) v.findViewById(Ui.R_ICON)).setImageDrawable(e.icon(AppsActivity.this));
            ((TextView) v.findViewById(Ui.R_TITLE)).setText(e.label);
            return v;
        }
    }
}
