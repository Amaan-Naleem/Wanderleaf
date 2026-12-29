package com.amaannaleem.wanderleaf.data;

import android.content.Context;

import com.google.android.gms.tasks.Tasks;
import com.google.firebase.FirebaseApp;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.SetOptions;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Firebase accounts and sync. Nothing here runs until app/google-services.json is added. */
public final class Cloud {
    public interface Live {
        void changed(List<Doc> people);
    }

    private static final Map<String, String> SHARED = new HashMap<>();
    private static boolean ready;
    private static final List<ListenerRegistration> LIVE = new ArrayList<>();
    private static Runnable onChange = () -> { };
    private static String openChat = "";

    static {
        SHARED.put("review", "reviews");
        SHARED.put("place", "places");
        SHARED.put("category", "categories");
        SHARED.put("broadcast", "broadcasts");
        SHARED.put("report", "reports");
    }

    private Cloud() {
    }

    public static void init(Context c) {
        ready = !FirebaseApp.getApps(c).isEmpty();
        if (ready) {
            FirebaseUser u = FirebaseAuth.getInstance().getCurrentUser();
            if (u == null || !u.getUid().equals(Session.uid())) Session.end();
        }
    }

    public static boolean ready() {
        return ready;
    }

    /** Without internet Firestore waits forever, so every step gives up after 30 seconds and is tried again later. */
    private static <T> T await(com.google.android.gms.tasks.Task<T> task) throws Exception {
        return Tasks.await(task, 30, java.util.concurrent.TimeUnit.SECONDS);
    }

    private static FirebaseFirestore fs() {
        return FirebaseFirestore.getInstance();
    }

    // ---- Accounts (call from Net.run) ----

    public static void signUp(Context c, String name, String email, String password) throws Exception {
        FirebaseUser u = await(FirebaseAuth.getInstance().createUserWithEmailAndPassword(email.trim(), password)).getUser();
        enter(c, u, name.trim());
    }

    public static void login(Context c, String email, String password) throws Exception {
        enter(c, await(FirebaseAuth.getInstance().signInWithEmailAndPassword(email.trim(), password)).getUser(), "");
    }

    public static void google(Context c, String idToken) throws Exception {
        AuthCredential k = GoogleAuthProvider.getCredential(idToken, null);
        enter(c, await(FirebaseAuth.getInstance().signInWithCredential(k)).getUser(), "");
    }

    public static void resetPassword(String email) throws Exception {
        await(FirebaseAuth.getInstance().sendPasswordResetEmail(email.trim()));
    }

    private static void enter(Context c, FirebaseUser u, String name) throws Exception {
        DocumentReference ref = fs().collection("users").document(u.getUid());
        DocumentSnapshot s = await(ref.get());
        if (!s.exists()) {
            String shown = !name.isEmpty() ? name : u.getDisplayName() == null ? "Traveller" : u.getDisplayName();
            Doc d = new Doc("user", u.getUid());
            d.owner = d.id;
            d.updated = System.currentTimeMillis();
            d.set("name", shown).set("email", u.getEmail()).set("joined", d.updated);
            await(ref.set(fields(d)));
            s = await(ref.get());
        }
        if (Boolean.TRUE.equals(s.getBoolean("disabled"))) {
            FirebaseAuth.getInstance().signOut();
            throw new Exception("This account has been turned off by an admin");
        }
        Db.get(c).erase("id=?", u.getUid());
        Db.get(c).merge(read("user", s));
        Session.start(u.getUid());
    }

    public static void signOut() {
        if (ready) FirebaseAuth.getInstance().signOut();
    }

    /** Removes the person's cloud data first, then the account itself. */
    public static void deleteAccount(Context c) throws Exception {
        FirebaseUser u = FirebaseAuth.getInstance().getCurrentUser();
        if (u == null) throw new Exception("Please log in again first");
        long signedIn = u.getMetadata() == null ? 0 : u.getMetadata().getLastSignInTimestamp();
        if (System.currentTimeMillis() - signedIn > 4 * 60_000L) {
            throw new Exception("For safety, log out, log in again, then delete the account");
        }
        String uid = u.getUid();
        for (Doc t : Trips.mine()) {
            DocumentReference trip = fs().collection("trips").document(t.id);
            if (t.owner.equals(uid)) {
                deleteAll(trip.collection("items").limit(500));
                deleteAll(trip.collection("photos").limit(20));
                await(trip.delete());
                if (!t.str("code").isEmpty()) await(fs().collection("invites").document(t.str("code")).delete());
            } else {
                leave(c, t);
            }
        }
        deleteAll(fs().collection("reviews").whereEqualTo("owner", uid).limit(500));
        DocumentReference me = fs().collection("users").document(uid);
        deleteAll(me.collection("items").limit(500));
        await(me.delete());
        await(u.delete());
    }

    private static void deleteAll(Query q) throws Exception {
        while (true) {
            List<DocumentSnapshot> l = await(q.get()).getDocuments();
            for (DocumentSnapshot s : l) await(s.getReference().delete());
            if (l.isEmpty()) return;
        }
    }

    // ---- Invites ----

    public static String join(Context c, String code) throws Exception {
        String uid = Session.uid();
        DocumentSnapshot s = await(fs().collection("invites").document(code).get());
        if (!s.exists()) throw new Exception("No trip uses this invite code");
        String trip = s.getString("tripId");
        Map<String, Object> m = new HashMap<>();
        m.put("members", FieldValue.arrayUnion(uid));
        m.put("syncedAt", FieldValue.serverTimestamp());
        await(fs().collection("trips").document(trip).update(m));
        Doc t = new Doc("trip", trip);
        Trips.addMember(t, uid, Session.name());
        syncNow(c);
        return trip;
    }

    public static void leave(Context c, Doc trip) throws Exception {
        Db db = Db.get(c);
        Doc me = db.find("m_" + trip.id + "_" + Session.uid());
        if (me != null) {
            db.delete(me);
            push(me);
        }
        Map<String, Object> m = new HashMap<>();
        m.put("members", FieldValue.arrayRemove(Session.uid()));
        m.put("syncedAt", FieldValue.serverTimestamp());
        await(fs().collection("trips").document(trip.id).update(m));
        db.erase("trip=? OR id=?", trip.id, trip.id);
    }

    // ---- Sync ----

    public static void sync(Context c, Net.Done<Boolean> done) {
        if (!ready || !Session.signedIn()) {
            done.run(false, null);
            return;
        }
        Context app = c.getApplicationContext();
        Net.sync(() -> {
            syncNow(app);
            return true;
        }, done);
    }

    public static synchronized void syncNow(Context c) throws Exception {
        String uid = Session.uid();
        if (uid.isEmpty()) return;
        Db db = Db.get(c);
        Exception failed = null;
        for (Doc d : db.dirty()) {
            try {
                push(d);
                db.clean(d);
            } catch (Exception e) {
                failed = e; // keep going, one refused record must not block the rest
            }
        }

        DocumentSnapshot me = await(fs().collection("users").document(uid).get());
        if (Boolean.TRUE.equals(me.getBoolean("disabled"))) {
            signOut();
            Session.end();
            return;
        }
        if (me.exists()) db.merge(read("user", me));
        boolean admin = "admin".equals(me.getString("role"));

        List<String> tripIds = new ArrayList<>();
        for (DocumentSnapshot s : await(fs().collection("trips").whereArrayContains("members", uid).get()).getDocuments()) {
            Doc t = read("trip", s);
            Doc mine = db.any(t.id);
            if (!db.merge(t) && mine != null && !mine.deleted) {
                mine.set("members", new JSONArray(t.strings("members")));
                db.setMembers(mine);
            }
            if (!t.deleted) tripIds.add(t.id);
        }
        for (String id : tripIds) pull(c, fs().collection("trips").document(id).collection("items"), null);
        pull(c, fs().collection("users").document(uid).collection("items"), null);
        for (Map.Entry<String, String> k : SHARED.entrySet()) {
            if (k.getKey().equals("report") && !admin) continue;
            pull(c, fs().collection(k.getValue()), k.getKey());
        }
        if (admin) {
            for (DocumentSnapshot s : await(fs().collection("users").get()).getDocuments()) {
                Doc u = read("user", s);
                db.merge(u);
            }
        }
        for (String id : tripIds) {
            Doc t = db.find(id);
            if (t == null) continue;
            try {
                photos(c, t);
            } catch (Exception e) {
                failed = e;
            }
        }
        Prefs.put("sync_last", System.currentTimeMillis());
        Reminders.scheduleAll(c);
        if (failed != null) throw failed;
    }

    private static void pull(Context c, CollectionReference ref, String kind) throws Exception {
        String key = "sync_" + ref.getPath();
        long since = Prefs.num(key);
        long newest = since;
        Db db = Db.get(c);
        Query q = ref.whereGreaterThan("syncedAt", new Timestamp(new Date(since)));
        for (DocumentSnapshot s : await(q.get()).getDocuments()) {
            Doc d = read(kind == null ? s.getString("kind") : kind, s);
            boolean fresh = db.any(d.id) == null;
            boolean changed = db.merge(d);
            Timestamp t = s.getTimestamp("syncedAt");
            if (t != null) newest = Math.max(newest, t.toDate().getTime());
            if (changed && fresh && since > 0 && !d.deleted) arrived(c, d);
        }
        Prefs.put(key, newest);
    }

    /** Tells the person about something new from someone else. */
    private static void arrived(Context c, Doc d) {
        Db db = Db.get(c);
        Doc trip = db.find(d.tripId);
        boolean mine = d.owner.equals(Session.uid());
        if (d.kind.equals("broadcast")) {
            Notify.show(c, "b_" + d.id, d.str("title"), d.str("text"), "news", "");
        } else if (d.kind.equals("member") && !mine) {
            Notify.show(c, "j_" + d.id, d.str("name") + " joined your trip", trip == null ? "" : trip.str("name"), "invite", d.tripId);
        } else if (d.kind.equals("chat") && !mine && trip != null && !openChat.equals(d.tripId)) {
            // One notification for each trip, always with the newest message.
            Notify.show(c, "c_" + d.tripId, trip.str("name"), d.str("by") + ": " + d.str("text"), "chat", d.tripId);
        }
    }

    /** While the app is open, changes by friends arrive at once instead of at the next sync. */
    public static void startLive(Context context) {
        stopLive();
        if (!ready || !Session.signedIn()) return;
        Context c = context.getApplicationContext();
        for (Doc t : Trips.mine()) {
            if (Trips.when(t) >= 0) follow(c, fs().collection("trips").document(t.id).collection("items"), null);
        }
        follow(c, fs().collection("broadcasts"), "broadcast");
    }

    public static void stopLive() {
        for (ListenerRegistration r : LIVE) r.remove();
        LIVE.clear();
    }

    private static void follow(Context c, CollectionReference ref, String kind) {
        long since = Prefs.num("sync_" + ref.getPath());
        LIVE.add(ref.whereGreaterThan("syncedAt", new Timestamp(new Date(since))).addSnapshotListener((snap, error) -> {
            if (snap == null) return;
            boolean any = false;
            Db db = Db.get(c);
            for (DocumentSnapshot s : snap.getDocuments()) {
                try {
                    Doc d = read(kind == null ? s.getString("kind") : kind, s);
                    boolean fresh = db.any(d.id) == null;
                    if (!db.merge(d)) continue;
                    any = true;
                    if (fresh && since > 0 && !d.deleted) arrived(c, d);
                } catch (Exception ignored) {
                    // a damaged record is skipped
                }
            }
            if (any) onChange.run();
        }));
    }

    /** The open chat is refreshed directly, so it needs no notification. Pass "" when it closes. */
    public static void chatOpen(String tripId, Runnable changed) {
        openChat = tripId;
        onChange = changed;
    }

    /** Sends one record at once, without a full sync. If it fails, the next sync sends it. */
    public static void send(Context context, Doc d, Net.Done<Boolean> done) {
        if (!ready) return;
        Context c = context.getApplicationContext();
        Net.run(() -> {
            push(d);
            Db.get(c).clean(d);
            return true;
        }, done);
    }

    // ---- Photos in memories ----

    private static DocumentReference photo(Doc memory) {
        return fs().collection("trips").document(memory.tripId).collection("photos").document(memory.id);
    }

    /** Sends my new photos to the trip, and gets the ones friends added. */
    private static void photos(Context c, Doc trip) throws Exception {
        int got = 0;
        for (Doc m : Db.get(c).inTrip("memory", trip.id)) {
            if (m.str("file").isEmpty()) continue;
            java.io.File f = Media.file(c, m.str("file"));
            String sent = "sync_photo_" + m.id;
            if (f.exists() && m.owner.equals(Session.uid()) && !Prefs.on(sent, false)) {
                byte[] data = Media.small(f);
                if (data != null) {
                    Map<String, Object> p = new HashMap<>();
                    p.put("owner", m.owner);
                    p.put("data", com.google.firebase.firestore.Blob.fromBytes(data));
                    await(photo(m).set(p));
                }
                Prefs.put(sent, true);
            } else if (!f.exists() && got < 30) {
                com.google.firebase.firestore.Blob b = await(photo(m).get()).getBlob("data");
                if (b == null) continue;
                got++;
                try (java.io.FileOutputStream out = new java.io.FileOutputStream(f)) {
                    out.write(b.toBytes());
                }
            }
        }
    }

    static void push(Doc d) throws Exception {
        String uid = Session.uid();
        if (d.kind.equals("document") || d.kind.equals("note")) return; // private to this phone
        if (d.kind.equals("user")) {
            DocumentReference r = fs().collection("users").document(d.id);
            if (d.id.equals(uid)) {
                await(r.set(fields(d), SetOptions.merge()));
            } else {
                Map<String, Object> m = new HashMap<>();
                m.put("disabled", d.bool("disabled"));
                m.put("role", d.str("role"));
                m.put("updated", d.updated);
                await(r.update(m));
            }
            return;
        }
        Map<String, Object> f = fields(d);
        if (d.kind.equals("trip")) {
            f.put("members", FieldValue.arrayUnion(uid));
            await(fs().collection("trips").document(d.id).set(f, SetOptions.merge()));
            if (!d.deleted && d.owner.equals(uid) && !Prefs.on("sync_code_" + d.id, false)) {
                Map<String, Object> m = new HashMap<>();
                m.put("tripId", d.id);
                m.put("owner", uid);
                await(fs().collection("invites").document(d.str("code")).set(m));
                Prefs.put("sync_code_" + d.id, true);
            }
        } else if (!d.tripId.isEmpty()) {
            if (d.kind.equals("memory") && d.deleted) await(photo(d).delete());
            await(fs().collection("trips").document(d.tripId).collection("items").document(d.id).set(f));
        } else if (SHARED.containsKey(d.kind)) {
            await(fs().collection(SHARED.get(d.kind)).document(d.id).set(f));
        } else {
            await(fs().collection("users").document(uid).collection("items").document(d.id).set(f));
        }
    }

    private static Map<String, Object> fields(Doc d) {
        Map<String, Object> m = new HashMap<>();
        JSONObject copy;
        try {
            copy = new JSONObject(d.json.toString());
        } catch (Exception e) {
            copy = new JSONObject();
        }
        copy.remove("members");
        copy.remove("role");
        copy.remove("disabled");
        copy.remove("password");
        m.put("json", copy.toString());
        m.put("kind", d.kind);
        m.put("owner", d.owner);
        m.put("tripId", d.tripId);
        m.put("updated", d.updated);
        m.put("deleted", d.deleted);
        m.put("syncedAt", FieldValue.serverTimestamp());
        return m;
    }

    private static Doc read(String kind, DocumentSnapshot s) throws Exception {
        Doc d = new Doc(kind, s.getId());
        String j = s.getString("json");
        d.json = new JSONObject(j == null ? "{}" : j);
        d.owner = s.getString("owner") == null ? "" : s.getString("owner");
        d.tripId = s.getString("tripId") == null ? "" : s.getString("tripId");
        d.updated = s.getLong("updated") == null ? 0 : s.getLong("updated");
        d.deleted = Boolean.TRUE.equals(s.getBoolean("deleted"));
        if (kind.equals("trip")) d.set("members", new JSONArray((List<?>) s.get("members")));
        if (kind.equals("user")) {
            d.set("role", s.getString("role") == null ? "user" : s.getString("role"));
            d.set("disabled", Boolean.TRUE.equals(s.getBoolean("disabled")));
        }
        return d;
    }

    /** Follows the people who share their live location in a trip. Run the result to stop. */
    public static Runnable watchLive(String tripId, Live live) {
        if (!ready) return () -> { };
        ListenerRegistration r = fs().collection("trips").document(tripId).collection("items")
                .whereEqualTo("kind", "live").addSnapshotListener((snap, error) -> {
                    if (snap == null) return;
                    List<Doc> out = new ArrayList<>();
                    for (DocumentSnapshot s : snap.getDocuments()) {
                        try {
                            Doc d = read("live", s);
                            if (!d.deleted && d.time("until") > System.currentTimeMillis()) out.add(d);
                        } catch (Exception ignored) {
                            // a damaged record is skipped
                        }
                    }
                    live.changed(out);
                });
        return r::remove;
    }
}