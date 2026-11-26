package com.r70.launcher;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Favourites, key bindings and background mode. Stored as plain strings. */
final class Prefs {
    static final String BG_DARK = "dark";
    static final String BG_WALLPAPER = "wallpaper";

    /** Keys that can be bound, in display order. */
    static final String[] KEYS = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "*", "0", "#"};

    private final SharedPreferences sp;

    Prefs(Context c) {
        sp = c.getSharedPreferences("launcher", Context.MODE_PRIVATE);
        if (!sp.contains("favorites")) {
            setFavorites(Arrays.asList(
                    "pkg:com.android.dialer",
                    "pkg:com.android.contacts",
                    "pkg:com.android.mms",
                    "pkg:com.whatsapp",
                    "pkg:com.android.chrome"));
        }
        // v2: call recordings belong in the dialer, not on the home screen.
        if (!sp.getBoolean("migr_no_recordings", false)) {
            List<String> f = favorites();
            f.remove(Apps.RECORDINGS);
            setFavorites(f);
            sp.edit().putBoolean("migr_no_recordings", true).apply();
        }
    }

    List<String> favorites() {
        String raw = sp.getString("favorites", "");
        List<String> out = new ArrayList<>();
        for (String s : raw.split("\n")) if (!s.isEmpty()) out.add(s);
        return out;
    }

    void setFavorites(List<String> list) {
        sp.edit().putString("favorites", String.join("\n", list)).apply();
    }

    String binding(String key) {
        return sp.getString("key_" + key, null);
    }

    void setBinding(String key, String target) {
        if (target == null) sp.edit().remove("key_" + key).apply();
        else sp.edit().putString("key_" + key, target).apply();
    }

    String background() {
        return sp.getString("bg", BG_DARK);
    }

    void setBackground(String mode) {
        sp.edit().putString("bg", mode).apply();
    }
}
