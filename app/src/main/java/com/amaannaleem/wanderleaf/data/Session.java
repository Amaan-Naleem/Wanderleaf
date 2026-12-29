package com.amaannaleem.wanderleaf.data;

import android.content.Context;

import com.amaannaleem.wanderleaf.App;

import java.util.Locale;

/** The signed-in person. Accounts live in Firebase when it is set up, and on this phone when it is not. */
public final class Session {
    private Session() {
    }

    public static String uid() {
        return Prefs.get("uid", "");
    }

    public static boolean signedIn() {
        return !uid().isEmpty() && user() != null;
    }

    public static Doc user() {
        return Db.get(App.context()).find(uid());
    }

    public static String name() {
        Doc u = user();
        return u == null || u.str("name").isEmpty() ? "Traveller" : u.str("name");
    }

    public static boolean admin() {
        Doc u = user();
        return u != null && "admin".equals(u.str("role"));
    }

    public static String currency() {
        return Prefs.get("currency", "LKR");
    }

    /** Runs off the main thread because hashing is slow on purpose. */
    public static Doc localSignUp(Context c, String name, String email, String password) throws Exception {
        String mail = email.trim().toLowerCase(Locale.ROOT);
        Db db = Db.get(c);
        for (Doc u : db.kind("user")) {
            if (u.str("email").equals(mail)) throw new Exception("An account with this email already exists");
        }
        Doc u = new Doc("user");
        // On one phone, the first account looks after that phone's app, so it gets the admin panel.
        u.set("role", db.kind("user").isEmpty() ? "admin" : "user");
        u.owner = u.id;
        u.set("name", name.trim()).set("email", mail).set("password", Vault.hash(password))
                .set("joined", System.currentTimeMillis());
        db.save(u);
        return u;
    }

    public static Doc localLogin(Context c, String email, String password) throws Exception {
        String mail = email.trim().toLowerCase(Locale.ROOT);
        for (Doc u : Db.get(c).kind("user")) {
            if (u.str("email").equals(mail) && Vault.matches(password, u.str("password"))) {
                if (u.bool("disabled")) throw new Exception("This account has been turned off by an admin");
                return u;
            }
        }
        throw new Exception("The email or password is wrong");
    }

    public static void start(String uid) {
        Prefs.put("uid", uid);
    }

    public static void end() {
        Prefs.remove("uid");
        Prefs.removeAll("sync_");
    }
}
