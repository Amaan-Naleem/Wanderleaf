package com.amaannaleem.wanderleaf.ui.account;

import android.widget.TextView;

import com.amaannaleem.wanderleaf.R;
import com.amaannaleem.wanderleaf.data.Categories;
import com.amaannaleem.wanderleaf.data.Cloud;
import com.amaannaleem.wanderleaf.data.Doc;
import com.amaannaleem.wanderleaf.data.Net;
import com.amaannaleem.wanderleaf.data.Notify;
import com.amaannaleem.wanderleaf.data.Session;
import com.amaannaleem.wanderleaf.data.TravelApi;
import com.amaannaleem.wanderleaf.ui.kit.Kit;
import com.amaannaleem.wanderleaf.ui.kit.Scenery;
import com.amaannaleem.wanderleaf.ui.kit.ScreenActivity;
import com.google.android.material.textfield.TextInputEditText;

import java.util.List;

/** Users, places, categories, reviews, notifications and reports. Firestore rules enforce the admin role on the server. */
public class AdminActivity extends ScreenActivity {
    private static final String[] TABS = {"Overview", "Users", "Places", "Categories", "Reviews", "Notifications", "Reports"};
    private int tab;

    @Override
    protected int sceneType() {
        return Scenery.LAKE;
    }

    private void sync() {
        Cloud.sync(this, (ok, e) -> {
            if (!gone() && e != null) Kit.toast(this, Kit.reason(e));
        });
        refresh();
    }

    @Override
    protected void build() {
        if (!Session.admin()) {
            finish();
            return;
        }
        head("Admin panel", Cloud.ready() ? "" : "Shows only the accounts and data on this phone");
        Kit.gone(fab, true);
        k.chips(TABS, tab, i -> {
            tab = i;
            refresh();
        });
        switch (tab) {
            case 0:
                overview();
                break;
            case 1:
                users();
                break;
            case 2:
                places();
                break;
            case 3:
                categories();
                break;
            case 4:
                reviews();
                break;
            case 5:
                news();
                break;
            default:
                reports();
        }
    }

    private void overview() {
        int open = 0;
        for (Doc r : db().kind("report")) if (!"done".equals(r.str("status"))) open++;
        Kit c = k.card();
        count(c, R.drawable.ic_group, "Users", db().kind("user").size(), 1);
        count(c, R.drawable.ic_pin, "Recommended places", db().kind("place").size(), 2);
        count(c, R.drawable.ic_category, "Categories", Categories.all().size(), 3);
        count(c, R.drawable.ic_star, "Reviews", db().kind("review").size(), 4);
        count(c, R.drawable.ic_bug, "Open reports", open, 6);
        // New users in each of the last six months
        k.section("New users");
        Kit g = k.card();
        java.time.YearMonth now = java.time.YearMonth.now();
        int[] n = new int[6];
        int max = 1;
        for (Doc u : db().kind("user")) {
            java.time.YearMonth m = java.time.YearMonth.from(java.time.Instant.ofEpochMilli(u.time("joined")).atZone(java.time.ZoneId.systemDefault()));
            int ago = (int) java.time.temporal.ChronoUnit.MONTHS.between(m, now);
            if (ago >= 0 && ago < 6) max = Math.max(max, ++n[ago]);
        }
        for (int i = 5; i >= 0; i--) {
            Kit row = g.across(6);
            String name = now.minusMonths(i).getMonth().getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH);
            row.share(row.label(name, 14, R.color.ink, R.font.body), 0);
            row.body.addView(row.label("" + n[i], 14, R.color.ink, R.font.body_bold));
            g.bar(n[i] / (float) max, R.color.leaf);
        }
    }

    private void count(Kit c, int icon, String name, int n, int go) {
        TextView v = c.label("" + n, 22, R.color.ink, R.font.display);
        c.item(icon, name, "", v, () -> {
            tab = go;
            refresh();
        });
    }

    private void users() {
        Kit c = k.card();
        for (Doc u : db().kind("user")) {
            boolean me = u.id.equals(Session.uid()), off = u.bool("disabled"), admin = "admin".equals(u.str("role"));
            c.item(R.drawable.ic_person, u.str("name"), u.str("email") + (admin ? "\nAdmin" : "") + (off ? "\nTurned off" : ""), null, () -> {
                if (me) {
                    Kit.toast(this, "You cannot change your own access");
                    return;
                }
                Kit.choose(this, u.str("name"), new String[]{off ? "Turn account on" : "Turn account off", admin ? "Remove admin role" : "Make admin"}, i ->
                        Kit.ask(this, "Change this account?", u.str("name"), "Change", () -> {
                            if (i == 0) u.set("disabled", !off);
                            else u.set("role", admin ? "user" : "admin");
                            db().save(u);
                            sync();
                        }));
            });
        }
    }

    private void places() {
        fab("Add place", R.drawable.ic_add, () -> place(null));
        k.note("Recommended places appear first in colour on the Explore map.");
        List<Doc> all = db().kind("place");
        if (all.isEmpty()) return;
        Kit c = k.card();
        for (Doc p : all) c.item(Categories.icon(p.str("category")), p.str("name"), p.str("category"), null, () -> place(p));
    }

    private void place(Doc old) {
        List<String[]> cats = Categories.all();
        if (cats.isEmpty()) return;
        Kit.sheet(this, old == null ? "Add place" : "Edit place", (s, d) -> {
            Doc p = old == null ? new Doc("place") : old;
            String[] names = new String[cats.size()];
            int[] at = {0};
            for (int i = 0; i < names.length; i++) {
                names[i] = cats.get(i)[0];
                if (names[i].equals(p.str("category"))) at[0] = i;
            }
            s.chips(names, at[0], i -> at[0] = i);
            TextInputEditText name = s.field("Name", p.str("name"));
            TextInputEditText address = s.field("Address or town", p.str("address"));
            TextInputEditText detail = s.area("Why go there?", p.str("detail"));
            TextInputEditText phone = s.field("Phone (optional)", p.str("phone"));
            s.button("Save place", R.drawable.ic_check, () -> {
                if (Kit.val(name).isEmpty() && !Kit.wrong(name, "Enter a name")) return;
                if (Kit.val(address).isEmpty() && !Kit.wrong(address, "Enter an address or town")) return;
                String n = Kit.val(name), a = Kit.val(address);
                Net.run(() -> {
                    double[] x = TravelApi.search(n + ", " + a, false, 0, 0);
                    return x != null ? x : TravelApi.search(a, false, 0, 0);
                }, (x, e) -> {
                    if (gone()) return;
                    if (e != null || x == null) {
                        Kit.wrong(address, e != null ? Kit.reason(e) : "This address was not found on the map");
                        return;
                    }
                    if (old == null) p.owner = Session.uid();
                    db().save(p.set("name", n).set("address", a).set("category", names[at[0]]).set("detail", Kit.val(detail))
                            .set("phone", Kit.val(phone)).set("lat", x[0]).set("lng", x[1]));
                    d.dismiss();
                    sync();
                });
            });
            if (old != null) s.danger("Delete place", R.drawable.ic_delete, () -> {
                db().delete(p);
                d.dismiss();
                sync();
            });
        });
    }

    private void categories() {
        fab("Add category", R.drawable.ic_add, () -> Kit.sheet(this, "Add category", (s, d) -> {
            TextInputEditText name = s.field("Name, such as Beaches", "");
            TextInputEditText tag = s.field("Map tag, such as natural=beach", "", android.text.InputType.TYPE_CLASS_TEXT);
            s.note("Tags are listed on wiki.openstreetmap.org under Map features. Use | for more than one value.");
            s.button("Save category", R.drawable.ic_check, () -> {
                if (Kit.val(name).isEmpty() && !Kit.wrong(name, "Enter a name")) return;
                if (!Kit.val(tag).matches("[a-z_:]+=[a-z_|]+") && !Kit.wrong(tag, "Write it like natural=beach")) return;
                Doc c = new Doc("category");
                c.owner = Session.uid();
                db().save(c.set("name", Kit.val(name)).set("tag", Kit.val(tag)));
                d.dismiss();
                sync();
            });
        }));
        Kit c = k.card();
        for (String[] b : Categories.BASE) {
            c.toggle(Categories.icon(b[0]), b[0], "Built in", !Categories.hidden(b[0]), on -> {
                if (on) {
                    for (Doc d : db().kind("category")) if (d.bool("hidden") && d.str("name").equals(b[0])) db().delete(d);
                } else {
                    Doc d = new Doc("category");
                    d.owner = Session.uid();
                    db().save(d.set("name", b[0]).set("hidden", true));
                }
                Cloud.sync(this, (ok, e) -> { });
            });
        }
        for (Doc d : db().kind("category")) {
            if (d.bool("hidden")) continue;
            c.item(R.drawable.ic_pin, d.str("name"), d.str("tag"), c.iconButton(R.drawable.ic_delete, "Delete " + d.str("name"), R.color.berry, () -> {
                db().delete(d);
                sync();
            }), null);
        }
    }

    private void reviews() {
        List<Doc> all = db().kind("review");
        if (all.isEmpty()) k.note("No reviews yet.");
        for (Doc r : all) {
            Kit c = k.card();
            c.wide(c.label(r.str("name") + "  ·  ★ " + r.integer("stars"), 16, R.color.ink, R.font.body_bold), 0);
            c.note(r.str("by"));
            if (!r.str("text").isEmpty()) c.text(r.str("text"));
            c.danger("Remove review", R.drawable.ic_delete, () -> Kit.ask(this, "Remove this review?", r.str("text"), "Remove", () -> {
                db().delete(r);
                sync();
            }));
        }
    }

    private void news() {
        fab("New message", R.drawable.ic_add, () -> Kit.sheet(this, "Message to all users", (s, d) -> {
            TextInputEditText title = s.field("Title", ""), text = s.area("Message", "");
            s.button("Send", R.drawable.ic_check, () -> {
                if (Kit.val(title).isEmpty() && !Kit.wrong(title, "Enter a title")) return;
                Doc b = new Doc("broadcast");
                b.owner = Session.uid();
                db().save(b.set("title", Kit.val(title)).set("text", Kit.val(text)));
                if (!Cloud.ready()) {
                    for (Doc u : db().kind("user")) {
                        if (u.id.equals(Session.uid())) Notify.show(this, "b_" + b.id, Kit.val(title), Kit.val(text), "news", "");
                    }
                }
                d.dismiss();
                sync();
            });
        }));
        k.note("Phones receive messages at their next sync, within about 15 minutes, or at once while the app is open. For an instant push, use Messaging in the Firebase console.");
        for (Doc b : db().kind("broadcast")) {
            Kit c = k.card();
            c.wide(c.label(b.str("title"), 16, R.color.ink, R.font.body_bold), 0);
            c.text(b.str("text"));
        }
    }

    private void reports() {
        List<Doc> all = db().kind("report");
        if (all.isEmpty()) k.note("No problems reported.");
        for (Doc r : all) {
            boolean done = "done".equals(r.str("status"));
            Kit c = k.card();
            c.wide(c.pill(done ? "Solved" : "Open", done ? R.color.leaf : R.color.sun, done ? R.color.leaf_soft : R.color.sun_soft), 0)
                    .getLayoutParams().width = -2;
            c.text(r.str("text"));
            c.note(r.str("by") + "  ·  " + r.str("phone"));
            c.soft(done ? "Open again" : "Mark as solved", R.drawable.ic_check, () -> {
                db().save(r.set("status", done ? "open" : "done"));
                sync();
            });
        }
    }
}
