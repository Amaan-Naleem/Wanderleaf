package com.amaannaleem.wanderleaf.ui.kit;

import android.content.Context;

import com.amaannaleem.wanderleaf.data.Net;
import com.amaannaleem.wanderleaf.data.Prefs;

import org.json.JSONObject;

import java.nio.charset.StandardCharsets;

/** Looks up a phrase in assets/lang. Anything that is not translated yet stays in English. */
public final class I18n {
    public static final String[] NAMES = {"English", "සිංහල", "தமிழ்"};
    private static final String[] CODES = {"en", "si", "ta"};
    private static JSONObject words = new JSONObject();

    private I18n() {
    }

    public static void load(Context c) {
        words = new JSONObject();
        String code = Prefs.get("lang", "en");
        if (code.equals("en")) return;
        try {
            words = new JSONObject(new String(Net.bytes(c.getAssets().open("lang/" + code + ".json")), StandardCharsets.UTF_8));
        } catch (Exception e) {
            words = new JSONObject();
        }
    }

    public static String t(String english) {
        if (english == null) return "";
        String exact = words.optString(english, null);
        if (exact != null || words.length() == 0) return exact == null ? english : exact;
        // "In 5 days" is stored as "In # days", with the numbers put back in the same order.
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("[0-9]+").matcher(english);
        String pattern = words.optString(m.replaceAll("#"), null);
        if (pattern == null) return english;
        m.reset();
        StringBuilder out = new StringBuilder();
        for (char ch : pattern.toCharArray()) {
            if (ch == '#' && m.find()) out.append(m.group());
            else out.append(ch);
        }
        return out.toString();
    }

    public static String current() {
        for (int i = 0; i < CODES.length; i++) if (CODES[i].equals(Prefs.get("lang", "en"))) return NAMES[i];
        return NAMES[0];
    }

    public static void choose(Context c, int index) {
        Prefs.put("lang", CODES[index]);
        load(c);
    }
}
