package com.amaannaleem.wanderleaf.ui;

import static com.amaannaleem.wanderleaf.ui.kit.I18n.t;

import android.Manifest;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.amaannaleem.wanderleaf.R;
import com.amaannaleem.wanderleaf.data.Categories;
import com.amaannaleem.wanderleaf.data.Db;
import com.amaannaleem.wanderleaf.data.Doc;
import com.amaannaleem.wanderleaf.data.Net;
import com.amaannaleem.wanderleaf.data.TravelApi;
import com.amaannaleem.wanderleaf.data.Trips;
import com.amaannaleem.wanderleaf.data.Where;
import com.amaannaleem.wanderleaf.ui.kit.BaseActivity;
import com.amaannaleem.wanderleaf.ui.kit.Kit;
import com.amaannaleem.wanderleaf.ui.place.Maps;
import com.amaannaleem.wanderleaf.ui.place.PlaceActivity;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.textfield.TextInputEditText;

import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The map with real places around you, or around any town. */
public class ExploreTab extends Fragment {
    private static final int[] RADIUS = {1000, 3000, 5000, 10000, 25000};
    private static final String[] RADIUS_NAMES = {"1 km", "3 km", "5 km", "10 km", "25 km"};
    private Kit k, top;
    private MapView map;
    private TextView where;
    private int category, radius = 1, job, stars;
    private boolean byName, contact;
    private double lat, lng;
    private boolean located, here;
    private List<Doc> found = new ArrayList<>();
    private List<TravelApi.Spot> sights = new ArrayList<>();
    private String sightsAt = "";
    private final Set<String> shown = new HashSet<>();

    private final ActivityResultLauncher<String[]> permission =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), r -> {
                if (Where.allowed(requireContext())) locate();
                else noLocation();
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater in, @Nullable ViewGroup p, @Nullable Bundle b) {
        View v = in.inflate(R.layout.tab_explore, p, false);
        map = Maps.create(requireContext());
        ((FrameLayout) v.findViewById(R.id.map)).addView(map, Kit.fill());
        TextView credit = new TextView(requireContext());
        credit.setText("© OpenStreetMap");
        credit.setTextSize(11);
        credit.setTextColor(requireContext().getColor(R.color.ink));
        credit.setBackgroundColor(0x66FFFFFF & requireContext().getColor(R.color.surface));
        k = new Kit((LinearLayout) v.findViewById(R.id.body));
        FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END);
        cp.setMargins(0, 0, k.dp(8), k.dp(304));
        ((FrameLayout) v.findViewById(R.id.map)).addView(credit, cp);
        top = new Kit((LinearLayout) v.findViewById(R.id.top));
        BaseActivity.bars(v, (t, bottom) -> top.body.setPadding(k.dp(16), t + k.dp(8), k.dp(16), 0));
        header();
        if (Where.allowed(requireContext())) {
            v.post(this::locate); // after the screen is ready, or a quick answer would be lost
        } else {
            k.note("Allow location to see what is around you, or search for a town.");
            k.button("Use my location", R.drawable.ic_my_location, this::askLocation);
        }
        return v;
    }

    private void askLocation() {
        permission.launch(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION});
    }

    private void header() {
        top.clear();
        MaterialCardView m = top.cardView(R.color.surface);
        m.setCardElevation(k.dp(3));
        LinearLayout row = new LinearLayout(requireContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(k.dp(14), k.dp(4), k.dp(4), k.dp(4));
        row.addView(k.icon(R.drawable.ic_search, R.color.ink_soft, 22));
        where = k.label("Search a town", 15.5f, R.color.ink, R.font.body);
        where.setPadding(k.dp(12), 0, 0, 0);
        row.addView(Kit.oneLine(where), new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(k.iconButton(R.drawable.ic_my_location, "My location", R.color.leaf, () -> {
            if (Where.allowed(requireContext())) locate();
            else askLocation();
        }));
        row.addView(k.iconButton(R.drawable.ic_filter, "Filters", R.color.leaf, this::filters));
        m.addView(row);
        Kit.tap(m, this::town);
        top.wide(m, 0);
        List<String[]> all = Categories.all();
        String[] names = new String[all.size()];
        for (int i = 0; i < names.length; i++) names[i] = all.get(i)[0];
        category = Math.max(0, Math.min(category, names.length - 1));
        top.chips(names, category, i -> {
            category = i;
            load();
        });
    }

    private void locate() {
        k.clear().loading("Finding where you are...");
        Where.now(requireContext(), l -> {
            if (!isAdded() || getView() == null) return;
            if (l == null) {
                noLocation();
                return;
            }
            here = true;
            where.setText(t("Near you"));
            move(l.getLatitude(), l.getLongitude());
        });
    }

    /** Without a position, the next trip's destination is a good place to start. */
    private void noLocation() {
        for (Doc x : Trips.mine()) {
            if (Trips.when(x) >= 0 && x.has("lat")) {
                here = false;
                where.setText(x.str("place"));
                move(x.num("lat"), x.num("lng"));
                return;
            }
        }
        k.clear().note("Your location is not available. Search for a town to see its places.");
        k.button("Search a town", R.drawable.ic_search, this::town);
    }

    private void move(double a, double b) {
        lat = a;
        lng = b;
        located = true;
        map.getController().animateTo(new GeoPoint(lat, lng));
        load();
    }

    private void town() {
        Kit.sheet(requireContext(), "Search a town", (s, d) -> {
            TextInputEditText q = s.field("Town or city", "");
            Kit list = new Kit(new LinearLayout(s.c));
            list.body.setOrientation(LinearLayout.VERTICAL);
            s.button("Search", R.drawable.ic_search, () -> {
                if (Kit.val(q).length() < 2 && !Kit.wrong(q, "Enter a town")) return;
                list.clear().loading("Searching...");
                String text = Kit.val(q);
                Net.run(() -> TravelApi.cities(text), (r, e) -> {
                    list.clear();
                    if (e != null) {
                        list.note(Kit.reason(e));
                        return;
                    }
                    if (r.isEmpty()) list.note("No town with this name was found.");
                    for (TravelApi.City c : r) {
                        list.item(R.drawable.ic_pin, c.name, c.label(), null, () -> {
                            d.dismiss();
                            here = false;
                            where.setText(c.label());
                            move(c.lat, c.lng);
                        });
                    }
                });
            });
            s.wide(list.body, 8);
        });
    }

    private void filters() {
        Kit.sheet(requireContext(), "Filters", (s, d) -> {
            int[] r = {radius}, o = {byName ? 1 : 0}, n = {stars};
            boolean[] c = {contact};
            s.section("Distance");
            s.chips(RADIUS_NAMES, r[0], i -> r[0] = i);
            s.section("Sort by");
            s.chips(new String[]{"Nearest", "Name"}, o[0], i -> o[0] = i);
            s.section("Traveller rating");
            s.chips(new String[]{"Any", "3+ stars", "4+ stars"}, n[0], i -> n[0] = i);
            s.toggle(R.drawable.ic_phone, "With phone or website", "", c[0], on -> c[0] = on);
            s.button("Show places", R.drawable.ic_check, () -> {
                boolean reload = r[0] != radius;
                radius = r[0];
                byName = o[0] == 1;
                stars = n[0];
                contact = c[0];
                d.dismiss();
                if (reload) load();
                else show();
            });
        });
    }

    private void load() {
        if (!located) return;
        List<String[]> all = Categories.all();
        if (all.isEmpty()) return;
        String[] cat = all.get(Math.min(category, all.size() - 1));
        int mine = ++job;
        double a = lat, b = lng;
        k.clear().loading("Looking around...");
        Net.run(() -> TravelApi.nearby(cat[0], cat[1], a, b, RADIUS[radius]), (r, e) -> {
            if (!isAdded() || getView() == null || mine != job) return;
            found = new ArrayList<>();
            for (Doc p : Db.get(requireContext()).kind("place")) {
                double m = TravelApi.meters(a, b, p.num("lat"), p.num("lng"));
                if (p.str("category").equals(cat[0]) && m <= RADIUS[radius]) found.add(p.set("pid", p.id).set("meters", m).set("pick", true));
            }
            if (e != null && found.isEmpty()) {
                k.clear().error(Kit.reason(e), this::load);
                return;
            }
            if (r != null) for (TravelApi.Spot s : r) found.add(PlaceActivity.doc(s));
            show();
            loadSights(a, b);
        });
    }

    /** Attractions and mountains stay on the map, whichever category is chosen. */
    private void loadSights(double a, double b) {
        String at = a + "," + b;
        if (at.equals(sightsAt)) return;
        sightsAt = at;
        sights = new ArrayList<>();
        Net.run(() -> TravelApi.sights(a, b), (r, e) -> {
            if (!isAdded() || getView() == null || !at.equals(sightsAt)) return;
            if (e != null) {
                sightsAt = ""; // tried again with the next search
                return;
            }
            sights = r;
            Maps.sights(map, (BaseActivity) requireActivity(), sights, shown);
        });
    }

    private void show() {
        k.clear();
        List<Doc> list = new ArrayList<>();
        for (Doc p : found) {
            if (contact && p.str("phone").isEmpty() && p.str("website").isEmpty()) continue;
            if (stars > 0 && PlaceActivity.rating(p.str("pid"))[0] < stars + 2) continue;
            list.add(p);
        }
        list.sort((x, y) -> byName ? x.str("name").compareToIgnoreCase(y.str("name")) : Double.compare(x.num("meters"), y.num("meters")));
        map.getOverlays().clear();
        shown.clear();
        for (Doc p : list) shown.add(p.str("pid"));
        if (here) Maps.pin(map, lat, lng, t("You are here"), R.drawable.ic_person, R.color.water, null);
        TextView n = k.wide(k.label("", 20, R.color.ink, R.font.display), 6);
        n.setText(list.size() + " " + t(list.size() == 1 ? "place" : "places"));
        if (list.isEmpty()) {
            k.note("Nothing here with these filters. Try a larger distance or another category.");
            k.soft("Change filters", R.drawable.ic_filter, this::filters);
        }
        for (Doc p : list) {
            int icon = Categories.icon(p.str("category"));
            Runnable go = () -> PlaceActivity.open((BaseActivity) requireActivity(), p);
            Maps.pin(map, p.num("lat"), p.num("lng"), p.str("name"), icon, p.bool("pick") ? R.color.sun : R.color.leaf, go);
            double[] r = PlaceActivity.rating(p.str("pid"));
            k.item(icon, p.str("name"), TravelApi.distance(p.num("meters"))
                    + (r[1] > 0 ? "  ·  ★ " + String.format(java.util.Locale.US, "%.1f", r[0]) : "")
                    + (p.str("detail").isEmpty() ? "" : "  ·  " + p.str("detail")), null, go);
        }
        Maps.sights(map, (BaseActivity) requireActivity(), sights, shown);
        map.invalidate();
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        if (map == null) return;
        if (hidden) {
            map.onPause();
        } else {
            map.onResume();
            header();
            if (here) where.setText(t("Near you"));
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (map != null) map.onResume();
    }

    @Override
    public void onPause() {
        super.onPause();
        if (map != null) map.onPause();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        map.onDetach();
        map = null;
    }
}