package com.amaannaleem.wanderleaf.ui.trip;

import android.widget.CheckBox;
import android.widget.TextView;

import com.amaannaleem.wanderleaf.R;
import com.amaannaleem.wanderleaf.data.Cloud;
import com.amaannaleem.wanderleaf.data.Doc;
import com.amaannaleem.wanderleaf.data.Net;
import com.amaannaleem.wanderleaf.data.Notify;
import com.amaannaleem.wanderleaf.data.Session;
import com.amaannaleem.wanderleaf.data.TravelApi;
import com.amaannaleem.wanderleaf.data.Trips;
import com.amaannaleem.wanderleaf.ui.kit.Kit;
import com.amaannaleem.wanderleaf.ui.kit.RingView;
import com.amaannaleem.wanderleaf.ui.kit.Scenery;
import com.amaannaleem.wanderleaf.ui.kit.ScreenActivity;
import com.amaannaleem.wanderleaf.ui.tools.CurrencyActivity;
import com.google.android.material.textfield.TextInputEditText;

import org.json.JSONArray;

import java.time.LocalDate;
import java.util.List;

/** Budget, spending and splitting the bills. */
public class ExpensesActivity extends ScreenActivity {
    private static final String[] CATS = {"Food", "Stay", "Transport", "Activities", "Shopping", "Other"};
    private static final int[] ICONS = {R.drawable.ic_food, R.drawable.ic_hotel, R.drawable.ic_bus, R.drawable.ic_activity,
            R.drawable.ic_shopping, R.drawable.ic_bill};
    private static final int[] COLORS = {0xFFD97B2B, 0xFF1F7A54, 0xFF2F86A8, 0xFF8FB339, 0xFFB5566B, 0xFF7D8F86};
    private Doc trip;

    @Override
    protected int sceneType() {
        return Scenery.DESERT;
    }

    private static int cat(String name) {
        for (int i = 0; i < CATS.length; i++) if (CATS[i].equals(name)) return i;
        return CATS.length - 1;
    }

    @Override
    protected void build() {
        trip = doc("trip");
        if (trip == null) {
            finish();
            return;
        }
        head("Budget", trip.str("name"));
        fab("Add expense", R.drawable.ic_add, () -> edit(null));
        String cur = trip.str("currency");
        List<Doc> all = db().inTrip("expense", trip.id);
        all.sort((a, b) -> b.str("date").compareTo(a.str("date")));
        double budget = trip.num("budget"), spent = 0;
        double[] by = new double[CATS.length];
        for (Doc e : all) {
            spent += e.num("amount");
            by[cat(e.str("category"))] += e.num("amount");
        }
        double whole = Math.max(Math.max(budget, spent), 0.01);
        float[] parts = new float[CATS.length];
        for (int i = 0; i < parts.length; i++) parts[i] = (float) (by[i] / whole);
        RingView ring = new RingView(this);
        k.add(ring, -1, 230, 6);
        boolean over = budget > 0 && spent > budget;
        ring.show(parts, COLORS, Trips.money(budget > 0 ? Math.abs(budget - spent) : spent, cur),
                com.amaannaleem.wanderleaf.ui.kit.I18n.t(budget <= 0 ? "spent" : over ? "over budget" : "left"));
        Kit two = k.across(4);
        two.share(centre(Trips.money(spent, cur), "Spent"), 0);
        two.share(centre(budget > 0 ? Trips.money(budget, cur) : "–", "Budget"), 0);
        if (budget <= 0) k.soft("Set a budget", R.drawable.ic_wallet, () -> open(TripEditActivity.class, "trip", trip.id));

        if (all.isEmpty()) {
            k.empty(Scenery.DESERT, "No spending yet", "Add the first expense and see where the money goes.", null, null);
            return;
        }
        k.section("Categories");
        Kit cats = k.card();
        for (int i = 0; i < CATS.length; i++) {
            if (by[i] <= 0) continue;
            TextView v = cats.label(Trips.money(by[i], cur), 15, R.color.ink, R.font.body_bold);
            cats.item(ICONS[i], CATS[i], Math.round(by[i] / spent * 100) + "%", v, null);
        }

        List<Object[]> owed = Trips.settle(all);
        if (!owed.isEmpty()) {
            k.section("Settle up");
            Kit s = k.card(R.color.leaf_soft, null);
            for (Object[] o : owed) {
                s.item(R.drawable.ic_split, o[0] + " → " + o[1], "",
                        s.label(Trips.money((double) o[2], cur), 15, R.color.ink, R.font.body_bold), null);
            }
        }
        k.section("All expenses");
        Kit list = k.card();
        for (Doc e : all) {
            list.item(ICONS[cat(e.str("category"))], e.str("title"),
                    Trips.nice(Trips.date(e.str("date"))) + "  ·  " + e.str("payer"),
                    list.label(Trips.money(e.num("amount"), cur), 15, R.color.ink, R.font.body_bold), () -> edit(e));
        }
        k.soft("Currency converter", R.drawable.ic_currency, () -> open(CurrencyActivity.class));
    }

    private android.view.View centre(String big, String small) {
        android.widget.LinearLayout l = new android.widget.LinearLayout(this);
        l.setOrientation(android.widget.LinearLayout.VERTICAL);
        l.setGravity(android.view.Gravity.CENTER);
        l.addView(k.label(big, 18, R.color.ink, R.font.body_bold));
        l.addView(k.label(small, 13, R.color.ink_soft, R.font.body));
        return l;
    }

    private void edit(Doc old) {
        List<String> people = Trips.people(trip);
        Kit.sheet(this, old == null ? "Add expense" : "Edit expense", (s, d) -> {
            boolean fresh = old == null;
            Doc e = fresh ? new Doc("expense") : old;
            String cur = trip.str("currency");
            int[] cat = {fresh ? 0 : cat(e.str("category"))};
            String[] paid = {fresh ? people.contains(Session.name()) ? Session.name() : people.get(0) : e.str("payer")};
            String[] unit = {cur};
            LocalDate[] day = {fresh ? LocalDate.now() : Trips.date(e.str("date"))};
            TextInputEditText amount = s.number("Amount", fresh ? "" : TripEditActivity.plain(e.num("amount")));
            TextInputEditText title = s.field("What for", e.str("title"));
            s.chips(CATS, cat[0], i -> cat[0] = i);
            TextView[] v = new TextView[3];
            Kit row = s.across(2);
            v[0] = row.chooser("Paid in", cur, R.drawable.ic_currency, x -> Kit.choose(this, "Paid in", CurrencyActivity.CODES, i -> {
                unit[0] = CurrencyActivity.CODES[i];
                v[0].setText(unit[0]);
            }));
            v[1] = row.chooser("Date", Trips.nice(day[0]), R.drawable.ic_calendar, x -> Kit.date(this, day[0], null, n -> {
                day[0] = n;
                v[1].setText(Trips.nice(n));
            }));
            if (!people.contains(paid[0])) people.add(paid[0]);
            CheckBox[] boxes = new CheckBox[people.size()];
            if (people.size() > 1) {
                v[2] = s.chooser("Paid by", paid[0], R.drawable.ic_person, x ->
                        Kit.choose(this, "Paid by", people.toArray(new String[0]), i -> {
                            paid[0] = people.get(i);
                            v[2].setText(paid[0]);
                        }));
                s.wide(s.label("Split between", 15, R.color.ink, R.font.body_bold), 16);
                List<String> split = e.strings("split");
                for (int i = 0; i < boxes.length; i++) {
                    boxes[i] = new CheckBox(this);
                    boxes[i].setText(people.get(i));
                    boxes[i].setTextSize(15.5f);
                    boxes[i].setTextColor(s.color(R.color.ink));
                    boxes[i].setMinHeight(s.dp(48));
                    boxes[i].setChecked(fresh || split.contains(people.get(i)));
                    s.wide(boxes[i], 0);
                }
            }
            s.button(fresh ? "Add expense" : "Save changes", R.drawable.ic_check, () -> {
                double a = Kit.amount(amount);
                if (a <= 0 && !Kit.wrong(amount, "Enter an amount")) return;
                JSONArray split = new JSONArray();
                for (int i = 0; i < boxes.length; i++) if (boxes[i] == null || boxes[i].isChecked()) split.put(people.get(i));
                if (split.length() == 0) {
                    Kit.toast(this, "Choose at least one person to split with");
                    return;
                }
                String name = Kit.val(title).isEmpty() ? CATS[cat[0]] : Kit.val(title);
                e.tripId = trip.id;
                if (fresh) e.owner = Session.uid();
                e.set("title", name).set("category", CATS[cat[0]]).set("payer", paid[0]).set("date", day[0].toString()).set("split", split);
                if (unit[0].equals(cur)) {
                    save(e, a);
                    d.dismiss();
                    return;
                }
                Net.run(() -> TravelApi.rates(unit[0]).getDouble(cur), (rate, x) -> {
                    if (gone()) return;
                    if (x != null) {
                        Kit.wrong(amount, Kit.reason(x));
                        return;
                    }
                    e.set("original", Trips.money(a, unit[0]));
                    save(e, Math.round(a * rate * 100) / 100.0);
                    d.dismiss();
                });
            });
            if (!fresh) s.danger("Delete expense", R.drawable.ic_delete, () -> {
                d.dismiss();
                db().delete(e);
                refresh();
                Cloud.sync(this, (ok, x) -> { });
            });
        });
    }

    private void save(Doc e, double amount) {
        double before = Trips.spent(trip), budget = trip.num("budget");
        db().save(e.set("amount", amount));
        double after = Trips.spent(trip);
        String cur = trip.str("currency");
        if (budget > 0 && before <= budget && after > budget) {
            Notify.show(this, "over_" + trip.id, "Over budget: " + trip.str("name"),
                    "You are " + Trips.money(after - budget, cur) + " over the budget.", "budget", trip.id);
        } else if (budget > 0 && before < budget * 0.8 && after >= budget * 0.8 && after <= budget) {
            Notify.show(this, "near_" + trip.id, "Budget check: " + trip.str("name"),
                    Trips.money(budget - after, cur) + " left of " + Trips.money(budget, cur) + ".", "budget", trip.id);
        }
        refresh();
        Cloud.sync(this, (ok, x) -> { });
    }
}
