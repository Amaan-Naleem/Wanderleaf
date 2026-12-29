package com.amaannaleem.wanderleaf.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Everything is saved on the phone first, so the app works without internet. */
public class Db extends SQLiteOpenHelper {
    private static Db instance;

    public static synchronized Db get(Context c) {
        if (instance == null) instance = new Db(c.getApplicationContext());
        return instance;
    }

    private Db(Context c) {
        super(c, "wanderleaf.db", null, 1);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE docs(id TEXT PRIMARY KEY, kind TEXT NOT NULL, trip TEXT NOT NULL, owner TEXT NOT NULL,"
                + " json TEXT NOT NULL, updated INTEGER NOT NULL, deleted INTEGER NOT NULL, dirty INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX docs_kind ON docs(kind, trip, owner)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int from, int to) {
    }

    /** Saves a change made on this phone. It waits here until it has been synced. */
    public void save(Doc d) {
        d.updated = System.currentTimeMillis();
        write(d, true);
    }

    /** Saves a record that came from the cloud, unless this phone has a newer version. */
    public boolean merge(Doc d) {
        Doc mine = any(d.id);
        if (mine != null && mine.updated >= d.updated) return false;
        write(d, false);
        return true;
    }

    /** Updates who is in a trip without counting as an edit. */
    public void setMembers(Doc trip) {
        ContentValues v = new ContentValues();
        v.put("json", trip.json.toString());
        getWritableDatabase().update("docs", v, "id=?", new String[]{trip.id});
    }

    private void write(Doc d, boolean dirty) {
        ContentValues v = new ContentValues();
        v.put("id", d.id);
        v.put("kind", d.kind);
        v.put("trip", d.tripId);
        v.put("owner", d.owner);
        v.put("json", d.json.toString());
        v.put("updated", d.updated);
        v.put("deleted", d.deleted ? 1 : 0);
        v.put("dirty", dirty ? 1 : 0);
        getWritableDatabase().insertWithOnConflict("docs", null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public void delete(Doc d) {
        d.deleted = true;
        d.json = new JSONObject();
        save(d);
    }

    public void erase(String where, String... args) {
        getWritableDatabase().delete("docs", where, args);
    }

    /** Marks a record as synced, unless it was edited again while it was uploading. */
    public void clean(Doc d) {
        ContentValues v = new ContentValues();
        v.put("dirty", 0);
        getWritableDatabase().update("docs", v, "id=? AND updated=?", new String[]{d.id, String.valueOf(d.updated)});
    }

    public Doc any(String id) {
        List<Doc> l = query("id=?", new String[]{id}, null);
        return l.isEmpty() ? null : l.get(0);
    }

    public Doc find(String id) {
        Doc d = id == null ? null : any(id);
        return d == null || d.deleted ? null : d;
    }

    public List<Doc> kind(String kind) {
        return query("kind=? AND deleted=0", new String[]{kind}, "updated DESC");
    }

    public List<Doc> inTrip(String kind, String trip) {
        return query("kind=? AND trip=? AND deleted=0", new String[]{kind, trip}, "updated ASC");
    }

    public List<Doc> owned(String kind, String owner) {
        return query("kind=? AND owner=? AND deleted=0", new String[]{kind, owner}, "updated DESC");
    }

    public List<Doc> dirty() {
        return query("dirty=1", null, "CASE kind WHEN 'trip' THEN 0 ELSE 1 END, updated ASC");
    }

    public List<Doc> query(String where, String[] args, String order) {
        List<Doc> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().query("docs",
                new String[]{"id", "kind", "trip", "owner", "json", "updated", "deleted"}, where, args, null, null, order)) {
            while (c.moveToNext()) {
                Doc d = new Doc(c.getString(1), c.getString(0));
                d.tripId = c.getString(2);
                d.owner = c.getString(3);
                try {
                    d.json = new JSONObject(c.getString(4));
                } catch (JSONException e) {
                    continue;
                }
                d.updated = c.getLong(5);
                d.deleted = c.getInt(6) == 1;
                out.add(d);
            }
        }
        return out;
    }
}
