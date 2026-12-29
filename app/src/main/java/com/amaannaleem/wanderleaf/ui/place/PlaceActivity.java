package com.amaannaleem.wanderleaf.ui.place;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;

import com.amaannaleem.wanderleaf.App;
import com.amaannaleem.wanderleaf.R;
import com.amaannaleem.wanderleaf.data.Categories;
import com.amaannaleem.wanderleaf.data.Cloud;
import com.amaannaleem.wanderleaf.data.Db;
import com.amaannaleem.wanderleaf.data.Doc;
import com.amaannaleem.wanderleaf.data.Media;
import com.amaannaleem.wanderleaf.data.Net;
import com.amaannaleem.wanderleaf.data.Session;
import com.amaannaleem.wanderleaf.data.TravelApi;
import com.amaannaleem.wanderleaf.data.Trips;
import com.amaannaleem.wanderleaf.ui.kit.BaseActivity;
import com.amaannaleem.wanderleaf.ui.kit.Kit;
import com.amaannaleem.wanderleaf.ui.kit.Scenery;
import com.amaannaleem.wanderleaf.ui.kit.ScreenActivity;
import com.amaannaleem.wanderleaf.ui.trip.ItineraryActivity;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.textfield.TextInputEditText;

import org.json.JSONException;
import org.json.JSONObject;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** One place: details, directions, saving, adding to a trip and reviews. */
public class PlaceActivity extends ScreenActivity {
    private Doc place;
    private MapView map;
    private List<TravelApi.Photo> photos;

    public static Doc doc(TravelApi.Spot s) {
        return new Doc("saved").set("pid", s.id).set("name", s.name).set("category", s.category).set("lat", s.lat)
                .set("lng", s.lng).set("detail", s.detail).set("phone", s.phone).set("website", s.website)
                .set("hours", s.hours).set("meters", s.meters).set("wikidata", s.wikidata).set("image", s.image);
    }

    public static void open(BaseActivity a, Doc p) {
        if (!p.has("pid")) p.set("pid", p.id);
        a.open(PlaceActivity.class, "place", p.json.toString());
    }

    /** Average rating and number of reviews written in the app. */
    public static double[] rating(String pid) {
        double sum = 0;
        int n = 0;
        for (Doc r : Db.get(App.context()).kind("review")) {
            if (!r.str("place").equals(pid)) continue;
            sum += r.num("stars");
            n++;
        }
        return new double[]{n == 0 ? 0 : sum / n, n};
    }

    /** Lets the person choose how to travel, then opens directions. */
    public static void navigate(Context c, double lat, double lng, String name) {
        Kit.choose(c, "Directions", new String[]{"Drive", "Bus and train", "Walk", "Open in my map app"}, i -> {
            if (i < 3) {
                web(c, String.format(Locale.US, "https://www.google.com/maps/dir/?api=1&destination=%.6f,%.6f&travelmode=%s", lat, lng,
                        new String[]{"driving", "transit", "walking"}[i]));
                return;
            }
            web(c, String.format(Locale.US, "geo:%.6f,%.6f?q=%.6f,%.6f(%s)", lat, lng, lat, lng, Uri.encode(name)));
        });
    }

    public static void web(Context c, String url) {
        try {
            c.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException e) {
            Kit.toast(c, "No app on this phone can open this");
        }
    }

    @Override
    protected int sceneType() {
        return Scenery.HILLS;
    }

    @Override
    protected void build() {
        try {
            place = new Doc("saved");
            place.json = new JSONObject(getIntent().getStringExtra("place"));
        } catch (JSONException | NullPointerException e) {
            finish();
            return;
        }
        String pid = place.str("pid");
        double lat = place.num("lat"), lng = place.num("lng");
        title.setText(place.str("name"));
        double[] stars = rating(pid);
        sub.setText(com.amaannaleem.wanderleaf.ui.kit.I18n.t(place.str("category"))
                + (stars[1] > 0 ? String.format(Locale.US, "  ·  ★ %.1f (%d)", stars[0], (int) stars[1]) : ""));

        Doc saved = null;
        for (Doc s : db().owned("saved", Session.uid())) if (s.str("pid").equals(pid)) saved = s;
        Doc mine = saved;
        Kit row = k.across(4);
        row.share(row.plainButton("Directions", R.drawable.ic_route, R.color.leaf, R.color.on_leaf,
                () -> navigate(this, lat, lng, place.str("name"))), 10);
        row.share(row.plainButton(mine == null ? "Save" : "Saved", mine == null ? R.drawable.ic_bookmark_off : R.drawable.ic_bookmark,
                R.color.leaf_soft, R.color.ink, () -> {
                    if (mine != null) {
                        db().delete(mine);
                    } else {
                        Doc s = new Doc("saved");
                        s.owner = Session.uid();
                        for (String f : new String[]{"pid", "name", "category", "lat", "lng", "detail", "phone", "website", "hours", "wikidata", "image"}) {
                            if (place.has(f)) s.set(f, place.json.opt(f));
                        }
                        db().save(s);
                    }
                    Cloud.sync(this, (ok, e) -> { });
                    refresh();
                }), 0);
        k.soft("Add to a trip", R.drawable.ic_add, this::addToTrip);
        LinearLayout pictures = new LinearLayout(this);
        pictures.setOrientation(LinearLayout.VERTICAL);
        k.wide(pictures, 0);
        photos(pictures);

        if (map == null) {
            map = Maps.create(this);
            map.getController().setZoom(16.0);
            map.getController().setCenter(new GeoPoint(lat, lng));
            Maps.pin(map, lat, lng, place.str("name"), Categories.icon(place.str("category")), R.color.leaf, null);
            // The page scrolls, so this small map stays still.
            map.setMultiTouchControls(false);
            map.setOnTouchListener((v, e) -> true);
        }
        if (map.getParent() != null) ((android.view.ViewGroup) map.getParent()).removeView(map);
        MaterialCardView m = k.cardView(R.color.surface);
        m.addView(map, new FrameLayout.LayoutParams(-1, k.dp(190)));
        k.wide(m, 16);
        k.note("© OpenStreetMap");

        Kit c = k.card();
        boolean any = false;
        String phone = place.str("phone"), site = place.str("website");
        if (!place.str("detail").isEmpty()) {
            c.item(R.drawable.ic_pin, place.str("detail"), "", null, null);
            any = true;
        }
        if (!place.str("hours").isEmpty()) {
            c.item(R.drawable.ic_clock, "Opening hours", place.str("hours"), null, null);
            any = true;
        }
        if (!phone.isEmpty()) {
            c.item(R.drawable.ic_phone, phone, "Call", null, () -> {
                try {
                    startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(phone.split(";")[0].trim()))));
                } catch (ActivityNotFoundException e) {
                    Kit.toast(this, "This device cannot make calls");
                }
            });
            any = true;
        }
        if (site.startsWith("http://") || site.startsWith("https://")) {
            c.item(R.drawable.ic_language, "Website", site, null, () -> web(this, site));
            any = true;
        }
        if (!any) c.note("The map has no more details about this place yet.");

        k.section("Reviews", "Write a review", () -> review(pid));
        int n = 0;
        for (Doc r : db().kind("review")) {
            if (!r.str("place").equals(pid)) continue;
            n++;
            Kit q = k.card();
            Kit line = q.across(0);
            line.share(line.label(r.str("by"), 15.5f, R.color.ink, R.font.body_bold), 0);
            line.body.addView(stars(r.integer("stars")));
            if (!r.str("text").isEmpty()) q.text(r.str("text"));
            if (r.owner.equals(Session.uid())) q.soft("Edit", R.drawable.ic_edit, () -> review(pid));
        }
        if (n == 0) k.note("No reviews yet. Share the first one.");
    }

    private void photos(LinearLayout box) {
        if (photos != null) {
            draw(box);
            return;
        }
        String cat = place.str("category");
        boolean around = cat.equals("Attractions") || cat.equals("Mountains");
        if (!around && place.str("wikidata").isEmpty() && place.str("image").isEmpty()) return;
        Net.run(() -> TravelApi.photos(place.str("wikidata"), place.str("image"), place.num("lat"), place.num("lng"), around), (r, e) -> {
            if (gone() || e != null) return;
            photos = r;
            // The screen may have been rebuilt while the photos were loading.
            if (box.getParent() != null) draw(box);
            else refresh();
        });
    }

    private void draw(LinearLayout box) {
        if (photos.isEmpty()) return;
        Kit b = new Kit(box).clear();
        b.section("Photos");
        Kit row = b.sideways(10);
        for (TravelApi.Photo p : photos) {
            MaterialCardView m = row.cardView(R.color.surface);
            LinearLayout in = new LinearLayout(this);
            in.setOrientation(LinearLayout.VERTICAL);
            ImageView v = new ImageView(this);
            v.setScaleType(ImageView.ScaleType.CENTER_CROP);
            v.setBackgroundResource(R.color.surface_soft);
            v.setContentDescription(place.str("name"));
            Media.web(v, p.url);
            in.addView(v, new LinearLayout.LayoutParams(k.dp(250), k.dp(170)));
            android.widget.TextView credit = k.label((p.nearby ? com.amaannaleem.wanderleaf.ui.kit.I18n.t("Taken nearby") + "\n" : "") + p.credit,
                    12, R.color.ink_soft, R.font.body);
            credit.setPadding(k.dp(12), k.dp(8), k.dp(12), k.dp(10));
            in.addView(credit, new LinearLayout.LayoutParams(k.dp(250), -2));
            m.addView(in);
            Kit.tap(m, () -> web(this, p.page));
            row.add(m, 250, -2, 12);
        }
        b.note("Photos: Wikimedia Commons");
    }

    private LinearLayout stars(int n) {
        LinearLayout l = new LinearLayout(this);
        for (int i = 1; i <= 5; i++) l.addView(k.icon(R.drawable.ic_star, i <= n ? R.color.sun : R.color.line, 18));
        l.setContentDescription(n + " of 5 stars");
        return l;
    }

    private void review(String pid) {
        Doc mine = db().find("rev_" + Session.uid() + "_" + pid);
        Kit.sheet(this, "Your review", (s, d) -> {
            int[] n = {mine == null ? 5 : mine.integer("stars")};
            Kit row = s.across(8);
            row.body.setGravity(Gravity.CENTER);
            ImageView[] v = new ImageView[5];
            for (int i = 0; i < 5; i++) {
                int at = i + 1;
                v[i] = s.iconButton(R.drawable.ic_star, at + " stars", at <= n[0] ? R.color.sun : R.color.line, () -> {
                    n[0] = at;
                    for (int j = 0; j < 5; j++) {
                        v[j].setImageTintList(android.content.res.ColorStateList.valueOf(s.color(j < at ? R.color.sun : R.color.line)));
                    }
                });
                row.add(v[i], 52, 52, 0);
            }
            TextInputEditText text = s.area("What was it like? (optional)", mine == null ? "" : mine.str("text"));
            s.button("Save review", R.drawable.ic_check, () -> {
                Doc r = mine == null ? new Doc("review", "rev_" + Session.uid() + "_" + pid) : mine;
                r.owner = Session.uid();
                db().save(r.set("place", pid).set("name", place.str("name")).set("stars", n[0]).set("text", Kit.val(text))
                        .set("by", Session.name()));
                Cloud.sync(this, (ok, e) -> { });
                d.dismiss();
                refresh();
            });
            if (mine != null) s.danger("Delete review", R.drawable.ic_delete, () -> {
                db().delete(mine);
                Cloud.sync(this, (ok, e) -> { });
                d.dismiss();
                refresh();
            });
        });
    }

    private void addToTrip() {
        List<Doc> trips = new ArrayList<>();
        for (Doc x : Trips.mine()) if (Trips.when(x) >= 0) trips.add(x);
        if (trips.isEmpty()) {
            Kit.toast(this, "Create a trip first");
            return;
        }
        String[] names = new String[trips.size()];
        for (int i = 0; i < names.length; i++) names[i] = trips.get(i).str("name");
        Kit.choose(this, "Choose a trip", names, i -> {
            Doc trip = trips.get(i);
            String[] days = new String[Trips.days(trip)];
            for (int j = 0; j < days.length; j++) days[j] = Trips.nice(Trips.start(trip).plusDays(j));
            Kit.choose(this, "Choose a day", days, day -> {
                Doc s = new Doc("stop");
                s.tripId = trip.id;
                s.owner = Session.uid();
                String cat = place.str("category");
                String type = cat.equals("Hotels") ? "Hotel" : cat.equals("Food") ? "Food" : cat.equals("Fuel") ? "Transport" : "Sightseeing";
                db().save(s.set("type", type).set("title", place.str("name")).set("place", place.str("detail")).set("time", "12:00")
                        .set("lat", place.num("lat")).set("lng", place.num("lng")).set("day", day).set("remind", -1)
                        .set("order", ItineraryActivity.order(trip, day, "12:00")).set("added", LocalDate.now().toString()));
                Cloud.sync(this, (ok, e) -> { });
                open(ItineraryActivity.class, "trip", trip.id, "day", "" + day);
            });
        });
    }

    @Override
    protected void onDestroy() {
        if (map != null) map.onDetach();
        super.onDestroy();
    }
}
