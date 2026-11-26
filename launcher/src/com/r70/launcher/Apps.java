package com.r70.launcher;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.widget.Toast;

import java.text.Collator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Launchable apps plus the built-in "Call recordings" entry.
 * A target string is one of:
 *   pkg:&lt;package&gt;      - the package's launcher activity
 *   cmp:&lt;pkg/cls&gt;      - an exact activity
 *   internal:recordings
 */
final class Apps {
    static final String RECORDINGS = "internal:recordings";

    static final class Entry {
        final String target;
        final String label;
        final String t9;       // label translated to keypad digits, words separated by space
        final char section;    // first letter for the alphabet strip
        private Drawable icon;
        private final ComponentName cn;

        Entry(String target, String label, ComponentName cn) {
            this.target = target;
            this.label = label;
            this.cn = cn;
            this.t9 = toT9(label);
            char f = label.isEmpty() ? '#' : Character.toUpperCase(label.charAt(0));
            this.section = Character.isLetter(f) ? (f == 'Ё' ? 'Е' : f) : '#';
        }

        Drawable icon(Context c) {
            if (icon == null) {
                if (cn == null) icon = c.getDrawable(R.drawable.ic_recordings);
                else {
                    try {
                        icon = c.getPackageManager().getActivityIcon(cn);
                    } catch (PackageManager.NameNotFoundException e) {
                        icon = c.getPackageManager().getDefaultActivityIcon();
                    }
                }
            }
            return icon;
        }
    }

    private static List<Entry> cache;
    private static final Map<String, Entry> byTarget = new HashMap<>();

    private Apps() {}

    static synchronized void invalidate() {
        cache = null;
        byTarget.clear();
    }

    /** All entries sorted alphabetically (Russian collation, Latin after Cyrillic as on the phone). */
    static synchronized List<Entry> all(Context c) {
        if (cache != null) return cache;
        PackageManager pm = c.getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> ris = pm.queryIntentActivities(main, 0);
        List<Entry> list = new ArrayList<>();
        for (ResolveInfo ri : ris) {
            if (ri.activityInfo.packageName.equals(c.getPackageName())
                    && !ri.activityInfo.name.endsWith(".MenuActivity")) continue;
            ComponentName cn = new ComponentName(ri.activityInfo.packageName, ri.activityInfo.name);
            String label = String.valueOf(ri.loadLabel(pm)).trim();
            Entry e = new Entry("cmp:" + cn.flattenToString(), label, cn);
            list.add(e);
            byTarget.put(e.target, e);
            byTarget.putIfAbsent("pkg:" + cn.getPackageName(), e);
        }
        Entry rec = new Entry(RECORDINGS, "Записи звонков", null);
        list.add(rec);
        byTarget.put(RECORDINGS, rec);

        final Collator col = Collator.getInstance(new Locale("ru", "RU"));
        col.setStrength(Collator.PRIMARY);
        list.sort((a, b) -> col.compare(a.label, b.label));
        cache = list;
        return list;
    }

    /** Resolves a stored target to an entry, or null if the app is gone / disabled. */
    static Entry find(Context c, String target) {
        if (target == null) return null;
        all(c);
        synchronized (Apps.class) {
            return byTarget.get(target);
        }
    }

    static void launch(Activity a, String target) {
        Entry e = find(a, target);
        if (e == null) {
            Toast.makeText(a, "Приложение не найдено", Toast.LENGTH_SHORT).show();
            return;
        }
        if (RECORDINGS.equals(e.target)) {
            a.startActivity(new Intent(a, RecordingsActivity.class));
            Ui.noAnim(a);
            return;
        }
        Intent i = Intent.makeMainActivity(e.cn)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        try {
            a.startActivity(i);
            Ui.noAnim(a);
        } catch (ActivityNotFoundException | SecurityException ex) {
            Toast.makeText(a, "Не удалось открыть", Toast.LENGTH_SHORT).show();
        }
    }

    static ComponentName component(Context c, String target) {
        Entry e = find(c, target);
        return e == null ? null : e.cn;
    }

    // ---- T9 -------------------------------------------------------------------------------
    // Layout printed on the r70 keypad: 2 АБВГ ABC, 3 ДЕЖЗ DEF, 4 ИЙКЛ GHI, 5 МНОП JKL,
    // 6 РСТУ MNO, 7 ФХЦЧ PQRS, 8 ШЩЪЫ TUV, 9 ЬЭЮЯ WXYZ.
    private static final String[] T9 = {
            "", "", "абвгabc", "деёжзdef", "ийклghi", "мнопjkl", "рстуmno", "фхцчpqrs", "шщъыtuv", "ьэюяwxyz"};

    static char digitFor(char ch) {
        char l = Character.toLowerCase(ch);
        if (l >= '0' && l <= '9') return l;
        for (int d = 2; d <= 9; d++) if (T9[d].indexOf(l) >= 0) return (char) ('0' + d);
        return ' ';
    }

    static String toT9(String s) {
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) b.append(digitFor(s.charAt(i)));
        return b.toString();
    }

    /** True if the T9 query matches the start of the label or of any word in it. */
    static boolean matches(Entry e, String query) {
        if (query.isEmpty()) return true;
        String t = e.t9;
        int from = 0;
        while (from < t.length()) {
            if (t.startsWith(query, from)) return true;
            int sp = t.indexOf(' ', from);
            if (sp < 0) break;
            from = sp + 1;
        }
        return false;
    }
}
