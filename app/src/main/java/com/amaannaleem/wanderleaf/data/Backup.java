package com.amaannaleem.wanderleaf.data;

import android.content.Context;
import android.net.Uri;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

/** One backup file with the trips and everything in them. Travel documents are left out on purpose. */
public final class Backup {
    private static final List<String> KINDS = Arrays.asList("trip", "stop", "expense", "packing", "memory", "member", "saved", "contact");

    private Backup() {
    }

    public static int write(Context c, Uri to) throws Exception {
        Db db = Db.get(c);
        JSONArray a = new JSONArray();
        for (Doc t : Trips.mine()) {
            a.put(pack(t));
            for (String k : KINDS) for (Doc d : db.inTrip(k, t.id)) a.put(pack(d));
        }
        for (String k : new String[]{"saved", "contact"}) for (Doc d : db.owned(k, Session.uid())) a.put(pack(d));
        try (OutputStream out = c.getContentResolver().openOutputStream(to)) {
            if (out == null) throw new IOException("The file could not be written");
            out.write(new JSONObject().put("app", "wanderleaf").put("version", 1).put("docs", a).toString()
                    .getBytes(StandardCharsets.UTF_8));
        }
        return a.length();
    }

    private static JSONObject pack(Doc d) throws Exception {
        return new JSONObject().put("id", d.id).put("kind", d.kind).put("trip", d.tripId).put("json", d.json);
    }

    /** Restored records belong to the person who restores them. Records already on the phone are kept as they are. */
    public static int read(Context c, Uri from) throws Exception {
        JSONObject o = new JSONObject(new String(Media.read(c, from), StandardCharsets.UTF_8));
        if (!"wanderleaf".equals(o.optString("app"))) throw new Exception("This is not a Wanderleaf backup");
        JSONArray a = o.getJSONArray("docs");
        Db db = Db.get(c);
        int n = 0;
        java.util.Map<String, String> ids = new java.util.HashMap<>();
        // Trips deleted or owned under another account come back as fresh copies.
        for (int i = 0; i < a.length(); i++) {
            JSONObject r = a.getJSONObject(i);
            if (!r.getString("kind").equals("trip")) continue;
            Doc mine = db.any(r.getString("id"));
            boolean kept = mine != null && !mine.deleted && mine.strings("members").contains(Session.uid());
            ids.put(r.getString("id"), kept ? r.getString("id") : new Doc("trip").id);
        }
        for (int i = 0; i < a.length(); i++) {
            JSONObject r = a.getJSONObject(i);
            String kind = r.getString("kind"), oldTrip = r.optString("trip");
            if (!KINDS.contains(kind)) continue;
            String trip = kind.equals("trip") ? r.getString("id") : oldTrip;
            if (!trip.isEmpty() && !ids.containsKey(trip)) continue;
            boolean copied = !trip.isEmpty() && !ids.get(trip).equals(trip);
            String id = kind.equals("trip") ? ids.get(trip) : copied ? new Doc(kind).id : r.getString("id");
            Doc now = db.any(id);
            if (now != null && !now.deleted) continue;
            Doc d = new Doc(kind, id);
            d.owner = Session.uid();
            d.tripId = kind.equals("trip") || oldTrip.isEmpty() ? "" : ids.get(oldTrip);
            d.json = r.getJSONObject("json");
            if (kind.equals("trip")) {
                d.set("members", new JSONArray().put(Session.uid()));
                d.set("code", Trips.newCode());
            }
            if (kind.equals("member")) d.set("uid", "");
            db.save(d);
            n++;
        }
        return n;
    }
}
