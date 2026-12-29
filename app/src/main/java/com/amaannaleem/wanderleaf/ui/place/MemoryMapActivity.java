package com.amaannaleem.wanderleaf.ui.place;

import static com.amaannaleem.wanderleaf.ui.kit.I18n.t;

import android.Manifest;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.location.Location;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.amaannaleem.wanderleaf.R;
import com.amaannaleem.wanderleaf.data.Cloud;
import com.amaannaleem.wanderleaf.data.Db;
import com.amaannaleem.wanderleaf.data.Doc;
import com.amaannaleem.wanderleaf.data.Media;
import com.amaannaleem.wanderleaf.data.Net;
import com.amaannaleem.wanderleaf.data.Session;
import com.amaannaleem.wanderleaf.data.TravelApi;
import com.amaannaleem.wanderleaf.data.Trips;
import com.amaannaleem.wanderleaf.data.Where;
import com.amaannaleem.wanderleaf.ui.kit.BaseActivity;
import com.amaannaleem.wanderleaf.ui.kit.Kit;
import com.amaannaleem.wanderleaf.ui.trip.TripEditActivity;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.textfield.TextInputEditText;

import org.osmdroid.api.IGeoPoint;
import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Photos and journal pages pinned to the places they are about. */
public class MemoryMapActivity extends BaseActivity {
    private MapView map;
    private Kit panel;
    private ImageView cross;
    private String only = ""; // the trip on show, or empty for all trips
    private boolean choosing, fit = true;
    private Doc placing; // the saved memory that is getting a place, or null for a new one
    private int job;
    private final List<Uri> picked = new ArrayList<>();
    private TextView pickedText;

    private final ActivityResultLauncher<String> photos =
            registerForActivityResult(new ActivityResultContracts.GetMultipleContents(), uris -> {
                if (uris == null || uris.isEmpty() || pickedText == null) return;
                picked.clear();
                picked.addAll(uris);
                pickedText.setText(t(uris.size() == 1 ? "1 photo" : uris.size() + " photos"));
            });

    private final ActivityResultLauncher<String[]> permission =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), r -> {
                if (Where.allowed(this)) locate();
                else Kit.toast(this, "Allow location in your phone's settings, or search for the place.");
            });

    private final OnBackPressedCallback cancelFirst = new OnBackPressedCallback(false) {
        @Override
        public void handleOnBackPressed() {
            cancel();
        }
    };

    @Override
    protected void onCreate(@Nullable Bundle b) {
        super.onCreate(b);
        Doc trip = doc("trip");
        if (trip != null) only = trip.id;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(getColor(R.color.bg));
        FrameLayout top = new FrameLayout(this);
        map = Maps.create(this);
        top.addView(map, Kit.fill());
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackgroundResource(R.drawable.sheet);
        panel = new Kit(l);
        cross = new ImageView(this);
        cross.setImageDrawable(bubble(null, R.drawable.ic_pin, 1));
        cross.setTranslationY(-panel.dp(33)); // the tip of the pin sits on the centre of the map
        cross.setVisibility(View.GONE);
        top.addView(cross, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        ImageView back = panel.iconButton(R.drawable.ic_back, "Back", R.color.ink, () -> {
            if (choosing) cancel();
            else finish();
        });
        back.setBackgroundResource(R.drawable.round_glass);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(panel.dp(48), panel.dp(48));
        p.setMarginStart(panel.dp(16));
        top.addView(back, p);
        root.addView(top, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout.LayoutParams under = new LinearLayout.LayoutParams(-1, -2);
        under.topMargin = -panel.dp(28);
        root.addView(l, under);
        setContentView(root);
        bars(root, (above, bottom) -> {
            back.setTranslationY(above + panel.dp(8));
            l.setPadding(panel.dp(20), panel.dp(16), panel.dp(20), bottom + panel.dp(14));
        });
        getOnBackPressedDispatcher().addCallback(this, cancelFirst);
        Doc m = doc("place");
        if (m == null) return;
        if (m.has("lat")) {
            center(m.num("lat"), m.num("lng"), 16);
            fit = false;
        } else {
            choose(m);
        }
    }

    /** My trips, newest first. */
    private static List<Doc> trips() {
        List<Doc> out = Trips.mine();
        Collections.reverse(out);
        return out;
    }

    private void center(double lat, double lng, double zoom) {
        map.getController().setZoom(zoom);
        map.getController().setCenter(new GeoPoint(lat, lng));
    }

    private boolean hasPhoto(Doc m) {
        return !m.str("file").isEmpty() && Media.file(this, m.str("file")).exists();
    }

    // ---- The map ----

    private void show() {
        choosing = false;
        placing = null;
        cancelFirst.setEnabled(false);
        cross.setVisibility(View.GONE);
        int mine = ++job;
        map.getOverlays().clear();
        panel.clear();

        List<Doc> trips = trips(), loose = new ArrayList<>();
        Map<String, List<Doc>> spots = new LinkedHashMap<>(); // memories at the same place share one pin
        int count = 0, selected = 0;
        String[] names = new String[trips.size() + 1];
        names[0] = "All trips";
        for (int i = 0; i < trips.size(); i++) {
            Doc x = trips.get(i);
            names[i + 1] = x.str("name");
            if (x.id.equals(only)) selected = i + 1;
            if (!only.isEmpty() && !x.id.equals(only)) continue;
            for (Doc m : db().inTrip("memory", x.id)) {
                if (m.has("lat")) {
                    String at = String.format(Locale.US, "%.4f,%.4f", m.num("lat"), m.num("lng"));
                    spots.computeIfAbsent(at, z -> new ArrayList<>()).add(m);
                    count++;
                } else if (m.str("file").isEmpty() || hasPhoto(m)) {
                    loose.add(m);
                }
            }
        }

        panel.wide(panel.label(count == 0 ? "No memories on the map yet" : count == 1 ? "1 memory" : count + " memories",
                20, R.color.ink, R.font.display), 0);
        if (trips.isEmpty()) {
            panel.note("Plan a trip first, then pin what you saw on the way.");
            panel.button("Plan a trip", R.drawable.ic_add, () -> open(TripEditActivity.class));
        } else {
            if (count == 0) panel.note("Pin photos and notes to the places you visited.");
            if (trips.size() > 1) panel.chips(names, selected, i -> {
                only = i == 0 ? "" : trips.get(i - 1).id;
                fit = true;
                show();
            });
            panel.button("Add a memory", R.drawable.ic_add, () -> choose(null));
            if (!loose.isEmpty()) {
                panel.soft("Not on the map yet: " + loose.size(), R.drawable.ic_pin, () -> loose(loose));
            }
        }
        credit();

        List<GeoPoint> points = new ArrayList<>();
        for (List<Doc> spot : spots.values()) {
            points.add(new GeoPoint(spot.get(0).num("lat"), spot.get(0).num("lng")));
            pin(spot, mine);
        }
        if (fit) fit(points, trips);
        fit = false;
        map.invalidate();
    }

    private void fit(List<GeoPoint> points, List<Doc> trips) {
        if (points.size() == 1) {
            center(points.get(0).getLatitude(), points.get(0).getLongitude(), 15);
            return;
        }
        if (points.size() > 1) {
            map.post(() -> {
                map.zoomToBoundingBox(BoundingBox.fromGeoPoints(points), false, Math.min(panel.dp(70), map.getHeight() / 5));
                if (map.getZoomLevelDouble() > 16) map.getController().setZoom(16.0);
            });
            return;
        }
        for (Doc x : trips) {
            if (!x.has("lat") || (!only.isEmpty() && !x.id.equals(only))) continue;
            center(x.num("lat"), x.num("lng"), 12);
            return;
        }
        Location here = Where.last(this);
        if (here != null) center(here.getLatitude(), here.getLongitude(), 12);
        else center(7.87, 80.77, 7.5); // Sri Lanka
    }

    private void pin(List<Doc> spot, int mine) {
        Doc cover = null;
        for (Doc m : spot) if (hasPhoto(m)) cover = m;
        Marker p = new Marker(map);
        p.setPosition(new GeoPoint(spot.get(0).num("lat"), spot.get(0).num("lng")));
        p.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        p.setIcon(bubble(null, cover == null ? R.drawable.ic_journal : R.drawable.ic_photo, spot.size()));
        p.setOnMarkerClickListener((x, v) -> {
            look(spot);
            return true;
        });
        map.getOverlays().add(p);
        if (cover == null) return;
        java.io.File file = Media.file(this, cover.str("file"));
        int size = panel.dp(52);
        Net.run(() -> Media.load(file, size), (b, e) -> {
            if (b == null || mine != job || isDestroyed()) return;
            p.setIcon(bubble(b, 0, spot.size()));
            map.invalidate();
        });
    }

    /** A round pin with a photo or an icon in it, and a number when it holds more than one memory. */
    private Drawable bubble(@Nullable Bitmap photo, int icon, int count) {
        float u = getResources().getDisplayMetrics().density;
        Bitmap b = Bitmap.createBitmap(Math.round(60 * u), Math.round(70 * u), Bitmap.Config.ARGB_8888);
        Canvas k = new Canvas(b);
        k.scale(u, u);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(getColor(R.color.surface));
        Path tail = new Path();
        tail.moveTo(17, 50);
        tail.lineTo(30, 68);
        tail.lineTo(43, 50);
        tail.close();
        k.drawPath(tail, p);
        k.drawCircle(30, 30, 27, p);
        if (photo != null) {
            float s = 47f / Math.min(photo.getWidth(), photo.getHeight());
            Matrix m = new Matrix();
            m.setScale(s, s);
            m.postTranslate(30 - photo.getWidth() * s / 2, 30 - photo.getHeight() * s / 2);
            BitmapShader fill = new BitmapShader(photo, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            fill.setLocalMatrix(m);
            Paint q = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            q.setShader(fill);
            k.drawCircle(30, 30, 23.5f, q);
        } else {
            p.setColor(getColor(R.color.leaf));
            k.drawCircle(30, 30, 23.5f, p);
            Drawable d = ContextCompat.getDrawable(this, icon);
            if (d != null) {
                d = d.mutate();
                d.setTint(getColor(R.color.on_leaf));
                d.setBounds(18, 18, 42, 42);
                d.draw(k);
            }
        }
        if (count > 1) {
            p.setColor(getColor(R.color.berry));
            k.drawCircle(49, 11, 10.5f, p);
            p.setColor(getColor(R.color.on_leaf));
            p.setTextSize(12);
            p.setFakeBoldText(true);
            p.setTextAlign(Paint.Align.CENTER);
            k.drawText(count > 9 ? "9+" : String.valueOf(count), 49, 15.2f, p);
        }
        return new BitmapDrawable(getResources(), b);
    }

    private void credit() {
        panel.wide(panel.label("© OpenStreetMap", 11, R.color.ink_soft, R.font.body), 8).setGravity(Gravity.END);
    }

    // ---- Looking at memories ----

    private void look(List<Doc> spot) {
        Kit.sheet(this, spot.size() == 1 ? "1 memory" : spot.size() + " memories", (s, d) -> {
            for (Doc m : spot) {
                if (hasPhoto(m)) {
                    MaterialCardView frame = s.cardView(R.color.surface_soft);
                    ImageView big = new ImageView(this);
                    big.setAdjustViewBounds(true);
                    big.setContentDescription("Photo from " + Trips.nice(Trips.date(m.str("date"))));
                    Media.show(big, m.str("file"), 1000);
                    frame.addView(big, new FrameLayout.LayoutParams(-1, -2));
                    s.wide(frame, 14);
                }
                Kit row = s.across(8);
                row.share(row.label(Trips.nice(Trips.date(m.str("date"))) + "  ·  " + m.str("by"), 13, R.color.leaf, R.font.body_bold), 8);
                row.body.addView(row.iconButton(R.drawable.ic_more, "More", R.color.ink_soft, () -> more(m, d::dismiss)));
                if (!m.str("title").isEmpty()) s.wide(s.label(m.str("title"), 20, R.color.ink, R.font.display), 0);
                if (!m.str("text").isEmpty()) s.text(m.str("text"));
            }
            Doc at = spot.get(0);
            s.soft("Directions", R.drawable.ic_route, () ->
                    PlaceActivity.navigate(this, at.num("lat"), at.num("lng"), at.str("title")));
        });
    }

    private void more(Doc m, Runnable close) {
        Kit.choose(this, "Memory", new String[]{"Edit", "Move pin", "Take off the map", "Delete"}, i -> {
            if (i == 3) {
                Kit.ask(this, "Delete this memory?", "It is deleted for everyone in this trip. This cannot be undone.", "Delete", () -> {
                    close.run();
                    if (!m.str("file").isEmpty()) Media.file(this, m.str("file")).delete();
                    db().delete(m);
                    Cloud.sync(this, (ok, e) -> { });
                    show();
                });
                return;
            }
            close.run();
            if (i == 0) form(m, 0, 0);
            if (i == 1) choose(m);
            if (i == 2) {
                m.json.remove("lat");
                m.json.remove("lng");
                save(m);
                show();
            }
        });
    }

    private void loose(List<Doc> all) {
        Kit.sheet(this, "Choose a memory", (s, d) -> {
            for (Doc m : all) {
                boolean photo = !m.str("file").isEmpty();
                ImageView small = null;
                if (photo) {
                    small = new ImageView(this);
                    small.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    small.setLayoutParams(new LinearLayout.LayoutParams(s.dp(64), s.dp(52)));
                    Media.show(small, m.str("file"), 160);
                }
                String name = !m.str("title").isEmpty() ? m.str("title") : photo ? "Photo" : m.str("text");
                if (name.length() > 60) name = name.substring(0, 60) + "...";
                s.item(photo ? R.drawable.ic_photo : R.drawable.ic_journal, name, Trips.nice(Trips.date(m.str("date"))), small, () -> {
                    d.dismiss();
                    choose(m);
                });
            }
        });
    }

    private void save(Doc m) {
        db().save(m);
        Cloud.sync(this, (ok, e) -> { });
    }

    // ---- Choosing the place ----

    private void choose(@Nullable Doc m) {
        placing = m;
        choosing = true;
        job++;
        cancelFirst.setEnabled(true);
        cross.setVisibility(View.VISIBLE);
        map.getOverlays().clear();
        Doc trip = m == null ? null : db().find(m.tripId);
        if (m != null && m.has("lat")) center(m.num("lat"), m.num("lng"), 16);
        else if (trip != null && trip.has("lat")) center(trip.num("lat"), trip.num("lng"), 13);
        else if (fit) fit(new ArrayList<>(), trips());
        map.invalidate();

        panel.clear();
        panel.wide(panel.label("Where was this?", 20, R.color.ink, R.font.display), 0);
        panel.note("Move the map until the pin is on the right spot.");
        Kit row = panel.across(12);
        row.share(row.plainButton("My location", R.drawable.ic_my_location, R.color.leaf_soft, R.color.ink, () -> {
            if (Where.allowed(this)) locate();
            else permission.launch(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION});
        }), 10);
        row.share(row.plainButton("Search", R.drawable.ic_search, R.color.leaf_soft, R.color.ink, this::search), 0);
        panel.button("Pin it here", R.drawable.ic_pin, () -> {
            IGeoPoint at = map.getMapCenter();
            if (placing == null) {
                form(null, at.getLatitude(), at.getLongitude());
                return;
            }
            // Read it again, in case a friend edited it in the meantime.
            Doc now = db().find(placing.id);
            if (now != null) save(now.set("lat", at.getLatitude()).set("lng", at.getLongitude()));
            fit = false;
            show();
        });
        credit();
    }

    private void cancel() {
        boolean direct = placing != null && !placing.has("lat") && placing.id.equals(getIntent().getStringExtra("place"));
        if (direct) finish();
        else show();
    }

    private void locate() {
        Kit.toast(this, "Finding where you are...");
        Where.now(this, l -> {
            if (isDestroyed() || !choosing) return;
            if (l == null) Kit.toast(this, "Your location was not found. Go near a window or outside and try again.");
            else center(l.getLatitude(), l.getLongitude(), 17);
        });
    }

    private void search() {
        Kit.sheet(this, "Search for the place", (s, d) -> {
            TextInputEditText name = s.field("Place name", "");
            s.button("Search", R.drawable.ic_search, () -> {
                String text = Kit.val(name);
                if (text.length() < 2) {
                    Kit.wrong(name, "Enter the name of a place");
                    return;
                }
                Net.run(() -> TravelApi.search(text, false, 0, 0), (at, e) -> {
                    if (isDestroyed() || !d.isShowing()) return;
                    if (at == null) {
                        Kit.wrong(name, e != null ? Kit.reason(e) : "No place with this name was found");
                        return;
                    }
                    d.dismiss();
                    center(at[0], at[1], 16);
                });
            });
        });
    }

    // ---- Adding and editing ----

    private void form(@Nullable Doc old, double lat, double lng) {
        picked.clear();
        pickedText = null;
        List<Doc> trips = trips();
        if (trips.isEmpty()) return;
        Kit.sheet(this, old == null ? "New memory" : "Edit memory", (s, d) -> {
            int[] at = {0};
            LocalDate[] date = {old == null ? null : Trips.date(old.str("date"))};
            TextView[] tripText = new TextView[1], dateText = new TextView[1];
            if (old == null) {
                for (int i = trips.size() - 1; i >= 0; i--) if (Trips.when(trips.get(i)) <= 0) at[0] = i;
                for (int i = 0; i < trips.size(); i++) if (trips.get(i).id.equals(only)) at[0] = i;
                date[0] = day(trips.get(at[0]));
                String[] names = new String[trips.size()];
                for (int i = 0; i < names.length; i++) names[i] = trips.get(i).str("name");
                tripText[0] = s.chooser("Trip", names[at[0]], R.drawable.ic_trips, v -> Kit.choose(this, "Trip", names, i -> {
                    at[0] = i;
                    date[0] = day(trips.get(i));
                    tripText[0].setText(names[i]);
                    dateText[0].setText(Trips.nice(date[0]));
                }));
                pickedText = s.chooser("Photos", "Choose photos", R.drawable.ic_photo, v -> photos.launch("image/*"));
            }
            dateText[0] = s.chooser("Date", Trips.nice(date[0]), R.drawable.ic_calendar, v -> Kit.date(this, date[0], null, x -> {
                date[0] = x;
                dateText[0].setText(Trips.nice(x));
            }));
            TextInputEditText title = s.field("Title (optional)", old == null ? "" : old.str("title"));
            TextInputEditText text = s.area("What do you want to remember?", old == null ? "" : old.str("text"));
            s.note(Cloud.ready() ? "Everyone in this trip can see this memory and its place after the next sync."
                    : "Memories stay on this phone.");
            MaterialButton[] save = new MaterialButton[1];
            save[0] = s.button("Save", R.drawable.ic_check, () -> {
                boolean photo = old == null ? !picked.isEmpty() : !old.str("file").isEmpty();
                if (!photo && Kit.val(text).isEmpty()) {
                    Kit.wrong(text, old == null ? "Add a photo or write something first" : "Write something first");
                    return;
                }
                if (old != null) {
                    save(old.set("title", Kit.val(title)).set("text", Kit.val(text)).set("date", date[0].toString()));
                    d.dismiss();
                    show();
                    return;
                }
                save[0].setEnabled(false);
                add(trips.get(at[0]).id, Kit.val(title), Kit.val(text), date[0], lat, lng, e -> {
                    if (isDestroyed()) return;
                    if (!e.isEmpty()) {
                        save[0].setEnabled(true);
                        Kit.wrong(text, e);
                        return;
                    }
                    d.dismiss();
                    if (!trips.get(at[0]).id.equals(only)) only = "";
                    fit = false;
                    show();
                });
            });
        });
    }

    /** The day a new memory most likely happened: today, or the last day of a finished trip. */
    private static LocalDate day(Doc trip) {
        return Trips.when(trip) < 0 ? Trips.end(trip) : LocalDate.now();
    }

    /** Saves one memory for each photo, all at the same place. The words go with the first one. */
    private void add(String trip, String title, String text, LocalDate date, double lat, double lng, Kit.Say done) {
        Context app = getApplicationContext();
        List<Uri> from = new ArrayList<>(picked);
        Net.run(() -> {
            List<String> names = new ArrayList<>();
            for (Uri u : from) names.add(Media.importPhoto(app, u));
            return names;
        }, (names, e) -> {
            if (e != null) {
                done.text(Kit.reason(e));
                return;
            }
            if (names.isEmpty()) names.add("");
            for (int i = 0; i < names.size(); i++) {
                Doc m = new Doc("memory").set("date", date.toString()).set("by", Session.name()).set("lat", lat).set("lng", lng);
                m.tripId = trip;
                m.owner = Session.uid();
                if (!names.get(i).isEmpty()) m.set("file", names.get(i));
                if (i == 0) m.set("title", title).set("text", text);
                Db.get(app).save(m);
            }
            Cloud.sync(app, (ok, x) -> { });
            done.text("");
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        map.onResume();
        if (!choosing) show();
    }

    @Override
    protected void onPause() {
        super.onPause();
        map.onPause();
    }

    @Override
    protected void onDestroy() {
        map.onDetach();
        super.onDestroy();
    }
}