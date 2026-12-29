package com.amaannaleem.wanderleaf.data;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** One saved record (a trip, a stop, an expense...). Its fields live in a JSON object. */
public class Doc {
    public String id;
    public final String kind;
    public String tripId = "";
    public String owner = "";
    public long updated;
    public boolean deleted;
    public JSONObject json = new JSONObject();

    public Doc(String kind) {
        this(kind, UUID.randomUUID().toString().replace("-", ""));
    }

    public Doc(String kind, String id) {
        this.kind = kind;
        this.id = id;
    }

    public Doc set(String key, Object value) {
        try {
            json.put(key, value);
        } catch (JSONException e) {
            throw new IllegalArgumentException(e);
        }
        return this;
    }

    public String str(String key) {
        return json.optString(key, "");
    }

    public double num(String key) {
        return json.optDouble(key, 0);
    }

    public int integer(String key) {
        return json.optInt(key, 0);
    }

    public long time(String key) {
        return json.optLong(key, 0);
    }

    public boolean bool(String key) {
        return json.optBoolean(key, false);
    }

    public boolean has(String key) {
        return json.has(key) && !json.isNull(key);
    }

    public List<String> strings(String key) {
        List<String> out = new ArrayList<>();
        JSONArray a = json.optJSONArray(key);
        for (int i = 0; a != null && i < a.length(); i++) out.add(a.optString(i));
        return out;
    }
}
