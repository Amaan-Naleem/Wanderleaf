package com.amaannaleem.wanderleaf.data;

import android.content.Context;

import com.amaannaleem.wanderleaf.App;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Rules about trips: dates, budgets and who owes whom. */
public final class Trips {
    public static final String[] TRIP_KINDS = {"stop", "expense", "packing", "memory", "member", "live", "chat", "document"};

    private Trips() {
    }

    private static Db db() {
        return Db.get(App.context());
    }

    public static List<Doc> mine() {
        List<Doc> out = new ArrayList<>();
        for (Doc t : db().kind("trip")) if (t.strings("members").contains(Session.uid())) out.add(t);
        out.sort((a, b) -> a.str("start").compareTo(b.str("start")));
        return out;
    }

    public static Doc create() {
        Doc t = new Doc("trip");
        t.owner = Session.uid();
        t.set("members", new org.json.JSONArray().put(Session.uid()));
        t.set("code", newCode());
        return t;
    }

    static String newCode() {
        String letters = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
        java.security.SecureRandom r = new java.security.SecureRandom();
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < 10; i++) s.append(letters.charAt(r.nextInt(letters.length())));
        return s.toString();
    }

    public static Doc addMember(Doc trip, String uid, String name) {
        Doc m = new Doc("member", uid.isEmpty() ? new Doc("x").id : "m_" + trip.id + "_" + uid);
        m.tripId = trip.id;
        m.owner = Session.uid();
        m.set("name", name).set("uid", uid);
        db().save(m);
        return m;
    }

    public static LocalDate start(Doc t) {
        return date(t.str("start"));
    }

    public static LocalDate end(Doc t) {
        return date(t.str("end"));
    }

    public static LocalDate date(String s) {
        try {
            return LocalDate.parse(s);
        } catch (Exception e) {
            return LocalDate.now();
        }
    }

    public static int days(Doc t) {
        return (int) ChronoUnit.DAYS.between(start(t), end(t)) + 1;
    }

    /** -1 for a past trip, 0 for one happening now, 1 for an upcoming one. */
    public static int when(Doc t) {
        LocalDate now = LocalDate.now();
        return now.isAfter(end(t)) ? -1 : now.isBefore(start(t)) ? 1 : 0;
    }

    public static String status(Doc t) {
        LocalDate now = LocalDate.now();
        if (when(t) < 0) return "Finished";
        if (when(t) == 0) return "Day " + (ChronoUnit.DAYS.between(start(t), now) + 1) + " of " + days(t);
        long d = ChronoUnit.DAYS.between(now, start(t));
        return d == 1 ? "Starts tomorrow" : "In " + d + " days";
    }

    public static String range(Doc t) {
        DateTimeFormatter f = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH);
        return f.format(start(t)) + " – " + DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH).format(end(t));
    }

    public static String nice(LocalDate d) {
        return DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH).format(d);
    }

    public static String money(double amount, String currency) {
        String symbol = "LKR".equals(currency) ? "Rs " : currency + " ";
        boolean whole = Math.abs(amount - Math.rint(amount)) < 0.005;
        return (amount < 0 ? "-" : "") + symbol + String.format(Locale.US, whole ? "%,.0f" : "%,.2f", Math.abs(amount));
    }

    public static double spent(Doc t) {
        double s = 0;
        for (Doc e : db().inTrip("expense", t.id)) s += e.num("amount");
        return s;
    }

    public static List<String> people(Doc t) {
        List<String> out = new ArrayList<>();
        for (Doc m : db().inTrip("member", t.id)) if (!out.contains(m.str("name"))) out.add(m.str("name"));
        if (out.isEmpty()) out.add(Session.name());
        return out;
    }

    /** Works out the fewest simple payments that settle the trip. Each line is {from, to, amount}. */
    public static List<Object[]> settle(List<Doc> expenses) {
        Map<String, Double> balance = new LinkedHashMap<>();
        for (Doc e : expenses) {
            List<String> split = e.strings("split");
            if (split.isEmpty()) continue;
            balance.merge(e.str("payer"), e.num("amount"), Double::sum);
            for (String p : split) balance.merge(p, -e.num("amount") / split.size(), Double::sum);
        }
        List<Object[]> out = new ArrayList<>();
        while (true) {
            String debtor = null, creditor = null;
            for (String p : balance.keySet()) {
                if (debtor == null || balance.get(p) < balance.get(debtor)) debtor = p;
                if (creditor == null || balance.get(p) > balance.get(creditor)) creditor = p;
            }
            if (debtor == null || balance.get(creditor) < 0.01 || balance.get(debtor) > -0.01) return out;
            double pay = Math.min(balance.get(creditor), -balance.get(debtor));
            balance.merge(debtor, pay, Double::sum);
            balance.merge(creditor, -pay, Double::sum);
            out.add(new Object[]{debtor, creditor, pay});
        }
    }

    /** Deletes the trip with everything in it, private files included. */
    public static void delete(Context c, Doc trip) {
        for (String kind : TRIP_KINDS) {
            for (Doc d : db().inTrip(kind, trip.id)) {
                Reminders.cancel(c, d.id);
                if (!d.str("file").isEmpty()) Media.file(c, d.str("file")).delete();
                if (kind.equals("document")) db().erase("id=?", d.id);
                else db().delete(d);
            }
        }
        Reminders.cancel(c, trip.id);
        if (!trip.str("cover").isEmpty()) Media.file(c, trip.str("cover")).delete();
        db().delete(trip);
    }
}
