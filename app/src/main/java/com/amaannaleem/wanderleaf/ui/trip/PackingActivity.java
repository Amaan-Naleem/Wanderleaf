package com.amaannaleem.wanderleaf.ui.trip;

import android.widget.CheckBox;

import com.amaannaleem.wanderleaf.R;
import com.amaannaleem.wanderleaf.data.Cloud;
import com.amaannaleem.wanderleaf.data.Doc;
import com.amaannaleem.wanderleaf.data.Session;
import com.amaannaleem.wanderleaf.ui.kit.Kit;
import com.amaannaleem.wanderleaf.ui.kit.Scenery;
import com.amaannaleem.wanderleaf.ui.kit.ScreenActivity;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.List;

public class PackingActivity extends ScreenActivity {
    private static final String[] BASE = {"Passport or ID", "Tickets", "Phone charger", "Power bank", "Cash and cards",
            "Medicines", "Toothbrush and toothpaste", "Clothes", "Underwear and socks", "Water bottle"};
    private static final String[][] LAND = {
            {"Warm jacket", "Hiking boots", "Gloves"}, {"Insect repellent", "Rain jacket", "Torch"},
            {"Swimwear", "Sunscreen", "Beach towel"}, {"Light jacket", "Swimwear", "Binoculars"},
            {"Rain jacket", "Walking shoes", "Light sweater"}, {"Sunscreen", "Hat", "Scarf"}};
    private Doc trip;

    @Override
    protected int sceneType() {
        return Scenery.FOREST;
    }

    @Override
    protected void build() {
        trip = doc("trip");
        if (trip == null) {
            finish();
            return;
        }
        List<Doc> all = db().inTrip("packing", trip.id);
        int done = 0;
        for (Doc p : all) if (p.bool("done")) done++;
        head("Packing list", trip.str("name"));
        fab("Add item", R.drawable.ic_add, this::add);
        if (all.isEmpty()) {
            k.empty(Scenery.FOREST, "An empty bag", "Start with a list made for this kind of trip, then add your own things.",
                    "Use suggested list", () -> {
                        List<String> names = new ArrayList<>(java.util.Arrays.asList(BASE));
                        names.addAll(java.util.Arrays.asList(LAND[Math.floorMod(trip.integer("scene"), LAND.length)]));
                        for (String n : names) put(n);
                        refresh();
                        Cloud.sync(this, (ok, e) -> { });
                    });
            return;
        }
        k.title(done == all.size() ? "All packed!" : done + " of " + all.size() + " packed");
        k.bar(done / (float) all.size(), R.color.leaf);
        Kit c = k.card();
        for (Doc p : all) {
            Kit row = c.across(0);
            CheckBox b = new CheckBox(this);
            b.setText(com.amaannaleem.wanderleaf.ui.kit.I18n.t(p.str("name")));
            b.setTextSize(16);
            b.setMinHeight(k.dp(52));
            b.setTextColor(k.color(p.bool("done") ? R.color.ink_soft : R.color.ink));
            b.setChecked(p.bool("done"));
            b.setOnCheckedChangeListener((v, on) -> {
                db().save(p.set("done", on));
                b.postDelayed(this::refresh, 180);
            });
            row.share(b, 0);
            row.body.addView(row.iconButton(R.drawable.ic_close, "Remove", R.color.ink_soft, () -> {
                db().delete(p);
                refresh();
            }));
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        Cloud.sync(this, (ok, e) -> { });
    }

    private void put(String name) {
        Doc p = new Doc("packing");
        p.tripId = trip.id;
        p.owner = Session.uid();
        db().save(p.set("name", name).set("done", false));
    }

    private void add() {
        Kit.sheet(this, "Add item", (s, d) -> {
            TextInputEditText n = s.field("Item", "");
            s.button("Add", R.drawable.ic_add, () -> {
                if (Kit.val(n).isEmpty() && !Kit.wrong(n, "Enter an item")) return;
                put(Kit.val(n));
                d.dismiss();
                refresh();
            });
        });
    }
}
