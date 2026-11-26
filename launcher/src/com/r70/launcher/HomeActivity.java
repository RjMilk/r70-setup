package com.r70.launcher;

import android.Manifest;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.provider.CallLog;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.format.DateFormat;
import android.text.style.ForegroundColorSpan;
import android.util.TypedValue;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class HomeActivity extends Activity {
    private Prefs prefs;
    private LinearLayout root;
    private TextView clock;
    private TextView date;
    private LinearLayout favList;
    private int focusIndex = 0;
    private boolean longPressFired;

    private final BroadcastReceiver ticker = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { updateClock(); }
    };
    private final BroadcastReceiver pkgChanged = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { Apps.invalidate(); buildFavorites(); }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12), 0);

        clock = new TextView(this);
        clock.setTextSize(TypedValue.COMPLEX_UNIT_SP, 64);
        clock.setTypeface(Typeface.create("sans-serif-black", Typeface.NORMAL));
        clock.setIncludeFontPadding(false);
        clock.setLetterSpacing(0.02f);
        clock.setPadding(Ui.dp(this, 6), Ui.dp(this, 10), 0, 0);
        root.addView(clock);

        date = new TextView(this);
        date.setTextColor(Ui.TEXT_2);
        date.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        date.setPadding(Ui.dp(this, 8), Ui.dp(this, 2), 0, Ui.dp(this, 12));
        root.addView(date);

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFocusable(false);
        favList = new LinearLayout(this);
        favList.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(favList);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        root.addView(Ui.softKeys(this, "Меню", "Открыть", "Контакты"));
        setContentView(root);

        IntentFilter pf = new IntentFilter();
        pf.addAction(Intent.ACTION_PACKAGE_ADDED);
        pf.addAction(Intent.ACTION_PACKAGE_REMOVED);
        pf.addAction(Intent.ACTION_PACKAGE_CHANGED);
        pf.addDataScheme("package");
        registerReceiver(pkgChanged, pf);
    }

    @Override
    protected void onResume() {
        super.onResume();
        applyBackground();
        IntentFilter f = new IntentFilter(Intent.ACTION_TIME_TICK);
        f.addAction(Intent.ACTION_TIME_CHANGED);
        f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        registerReceiver(ticker, f);
        updateClock();
        buildFavorites();
    }

    @Override
    protected void onPause() {
        super.onPause();
        try { unregisterReceiver(ticker); } catch (IllegalArgumentException ignored) {}
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        try { unregisterReceiver(pkgChanged); } catch (IllegalArgumentException ignored) {}
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        // Home pressed while already home: jump back to the first item.
        focusIndex = 0;
        focusRow();
    }

    private void applyBackground() {
        boolean wp = Prefs.BG_WALLPAPER.equals(prefs.background());
        if (wp) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER);
            getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0x66000000));
            getWindow().setStatusBarColor(Color.TRANSPARENT);
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER);
            getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Ui.BG));
            getWindow().setStatusBarColor(Ui.BG);
        }
    }

    // ---- clock -----------------------------------------------------------------------------

    private void updateClock() {
        Date now = new Date();
        String hhmm = new SimpleDateFormat(DateFormat.is24HourFormat(this) ? "HHmm" : "hhmm",
                Locale.getDefault()).format(now);
        SpannableStringBuilder s = new SpannableStringBuilder(hhmm);
        for (int i = 0; i < hhmm.length(); i++) {
            s.setSpan(new ForegroundColorSpan(i % 2 == 0 ? Ui.MINT : Ui.CREAM), i, i + 1,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        clock.setText(s);

        String d = new SimpleDateFormat("EE, d MMMM", new Locale("ru")).format(now);
        d = Character.toUpperCase(d.charAt(0)) + d.substring(1);
        int missed = missedCalls();
        if (missed > 0) d += " · " + missed + " " + plural(missed, "пропущенный", "пропущенных", "пропущенных");
        date.setText(d);
    }

    private int missedCalls() {
        if (checkSelfPermission(Manifest.permission.READ_CALL_LOG) != PackageManager.PERMISSION_GRANTED) return 0;
        try (Cursor c = getContentResolver().query(CallLog.Calls.CONTENT_URI, new String[]{CallLog.Calls._ID},
                CallLog.Calls.TYPE + "=? AND " + CallLog.Calls.NEW + "=1",
                new String[]{String.valueOf(CallLog.Calls.MISSED_TYPE)}, null)) {
            return c == null ? 0 : c.getCount();
        } catch (RuntimeException e) {
            return 0;
        }
    }

    static String plural(int n, String one, String few, String many) {
        int m10 = n % 10, m100 = n % 100;
        if (m10 == 1 && m100 != 11) return one;
        if (m10 >= 2 && m10 <= 4 && (m100 < 12 || m100 > 14)) return few;
        return many;
    }

    // ---- favourites ------------------------------------------------------------------------

    private void buildFavorites() {
        favList.removeAllViews();
        List<String> favs = prefs.favorites();
        for (final String target : favs) {
            Apps.Entry e = Apps.find(this, target);
            if (e == null) continue;
            LinearLayout row = Ui.row(this, true, false);
            ((ImageView) row.findViewById(Ui.R_ICON)).setImageDrawable(e.icon(this));
            ((TextView) row.findViewById(Ui.R_TITLE)).setText(e.label);
            final int idx = favList.getChildCount();
            row.setOnClickListener(v -> Apps.launch(this, target));
            row.setOnFocusChangeListener((v, has) -> { if (has) focusIndex = idx; });
            favList.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        if (favList.getChildCount() == 0) {
            TextView empty = new TextView(this);
            empty.setText("Нажми «Меню», чтобы добавить приложения");
            empty.setTextColor(Ui.TEXT_3);
            empty.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), 0, 0);
            favList.addView(empty);
        }
        focusRow();
    }

    private void focusRow() {
        int n = favList.getChildCount();
        if (n == 0) return;
        View v = favList.getChildAt(Math.max(0, Math.min(focusIndex, n - 1)));
        if (v.isFocusable()) v.requestFocus();
    }

    // ---- keys ------------------------------------------------------------------------------

    private static String keyChar(int keyCode) {
        if (keyCode >= KeyEvent.KEYCODE_0 && keyCode <= KeyEvent.KEYCODE_9)
            return String.valueOf((char) ('0' + keyCode - KeyEvent.KEYCODE_0));
        if (keyCode == KeyEvent.KEYCODE_STAR) return "*";
        if (keyCode == KeyEvent.KEYCODE_POUND) return "#";
        return null;
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyChar(keyCode) != null) {
            if (event.getRepeatCount() == 0) {
                longPressFired = false;
                event.startTracking();
            }
            return true;
        }
        switch (keyCode) {
            case KeyEvent.KEYCODE_MENU:
                startActivity(new Intent(this, MenuActivity.class));
                Ui.noAnim(this);
                return true;
            case KeyEvent.KEYCODE_BACK:
                // Right soft key: contacts, like on classic keypad phones.
                if (event.getRepeatCount() == 0) Apps.launch(this, "pkg:com.android.contacts");
                return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                openAllApps();
                return true;
            case KeyEvent.KEYCODE_DPAD_LEFT:
                expandNotifications();
                return true;
            case KeyEvent.KEYCODE_CALL:
                openCallLog();
                return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public boolean onKeyLongPress(int keyCode, KeyEvent event) {
        String k = keyChar(keyCode);
        if (k != null) {
            longPressFired = true;
            String target = prefs.binding(k);
            if (target != null && Apps.find(this, target) != null) {
                Apps.launch(this, target);
            } else {
                Toast.makeText(this, "Клавиша " + k + " не назначена: Меню → Быстрый запуск",
                        Toast.LENGTH_SHORT).show();
            }
            return true;
        }
        return super.onKeyLongPress(keyCode, event);
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        String k = keyChar(keyCode);
        if (k != null) {
            if (!longPressFired && !event.isCanceled()) dial(k);
            longPressFired = false;
            return true;
        }
        return super.onKeyUp(keyCode, event);
    }

    @Override
    public void onBackPressed() {
        // Home never closes.
    }

    private void dial(String digit) {
        Intent i = new Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", digit, null));
        try {
            startActivity(i);
            Ui.noAnim(this);
        } catch (RuntimeException e) {
            Toast.makeText(this, "Нет приложения для звонков", Toast.LENGTH_SHORT).show();
        }
    }

    private void openCallLog() {
        Intent i = new Intent(Intent.ACTION_VIEW, CallLog.Calls.CONTENT_URI);
        try {
            startActivity(i);
        } catch (RuntimeException e) {
            Apps.launch(this, "pkg:com.android.dialer");
        }
        Ui.noAnim(this);
    }

    private void openAllApps() {
        startActivity(new Intent(this, AppsActivity.class));
        Ui.noAnim(this);
    }

    @SuppressWarnings({"WrongConstant", "JavaReflectionMemberAccess"})
    private void expandNotifications() {
        try {
            Object sb = getSystemService("statusbar");
            sb.getClass().getMethod("expandNotificationsPanel").invoke(sb);
        } catch (Exception ignored) {
        }
    }
}
