package com.amaannaleem.wanderleaf.data;

import android.content.Context;
import android.content.SharedPreferences;

public final class Prefs {
    private static SharedPreferences p;

    private Prefs() {
    }

    public static void init(Context c) {
        p = c.getSharedPreferences("wanderleaf", Context.MODE_PRIVATE);
    }

    public static String get(String key, String fallback) {
        return p.getString(key, fallback);
    }

    public static void put(String key, String value) {
        p.edit().putString(key, value).apply();
    }

    public static boolean on(String key, boolean fallback) {
        return p.getBoolean(key, fallback);
    }

    public static void put(String key, boolean value) {
        p.edit().putBoolean(key, value).apply();
    }

    public static long num(String key) {
        return p.getLong(key, 0);
    }

    public static void put(String key, long value) {
        p.edit().putLong(key, value).apply();
    }

    public static void remove(String key) {
        p.edit().remove(key).apply();
    }

    /** Forgets every key that starts with the prefix. */
    public static void removeAll(String prefix) {
        SharedPreferences.Editor e = p.edit();
        for (String k : p.getAll().keySet()) if (k.startsWith(prefix)) e.remove(k);
        e.apply();
    }
}
