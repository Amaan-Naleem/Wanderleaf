package com.amaannaleem.wanderleaf.ui.place;

import static com.amaannaleem.wanderleaf.ui.kit.I18n.t;

import android.graphics.Paint;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.amaannaleem.wanderleaf.R;
import com.amaannaleem.wanderleaf.data.Cloud;
import com.amaannaleem.wanderleaf.data.Doc;
import com.amaannaleem.wanderleaf.data.Net;
import com.amaannaleem.wanderleaf.data.Session;
import com.amaannaleem.wanderleaf.data.TravelApi;
import com.amaannaleem.wanderleaf.ui.kit.BaseActivity;
import com.amaannaleem.wanderleaf.ui.kit.Kit;
import com.amaannaleem.wanderleaf.ui.trip.ItineraryActivity;

import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Polyline;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** All stops of a trip on one map, with the route between them and friends who share their location. */
public class TripMapActivity extends BaseActivity {
    private Doc trip;
    private MapView map;
    private Kit panel;
    private int day = -1, job;
    private Runnable stopLive = () -> { };
    private List<TravelApi.Spot> sights = new ArrayList<>();
    private String sightsAt = "";
    private final List<Marker> friends = new ArrayList<>();

    @Override
    protected void onCreate(@Nullable Bundle b) {
        super.onCreate(b);
        trip = doc("trip");
        if (trip == null) {
            finish();
            return;
        }
        FrameLayout root = new FrameLayout(this);
        map = Maps.create(this);
        root.addView(map, Kit.fill());
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackgroundResource(R.drawable.sheet);
        root.addView(l, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        panel = new Kit(l);
        android.widget.ImageView back = panel.iconButton(R.drawable.ic_back, "Back", R.color.ink, this::finish);
        back.setBackgroundResource(R.drawable.round_glass);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(panel.dp(48), panel.dp(48));
        p.setMarginStart(panel.dp(16));
        root.addView(back, p);
        setContentView(root);
        bars(root, (top, bottom) -> {
            back.setTranslationY(top + panel.dp(8));
            l.setPadding(panel.dp(20), panel.dp(14), panel.dp(20), bottom + panel.dp(18));
        });
        if (trip.has("lat")) map.getController().setCenter(new GeoPoint(trip.num("lat"), trip.num("lng")));
        show();
    }

    private void show() {
        panel.clear();
        int mine = ++job;
        map.getOverlays().clear();
        friends.clear();
        int days = com.amaannaleem.wanderleaf.data.Trips.days(trip);
        String[] names = new String[days + 1];
        names[0] = "All days";
        for (int i = 1; i <= days; i++) names[i] = t("Day") + " " + i;
        List<Doc> stops = new ArrayList<>();
        int missing = 0;
        for (Doc s : db().inTrip("stop", trip.id)) {
            if (day >= 0 && s.integer("day") != day) continue;
            if (s.has("lat")) stops.add(s);
            else missing++;
        }
        stops.sort((a, b) -> a.integer("day") != b.integer("day") ? a.integer("day") - b.integer("day")
                : Double.compare(a.num("order"), b.num("order")));
        TextView line = panel.wide(panel.label("", 20, R.color.ink, R.font.display), 0);
        line.setText(stops.isEmpty() ? t("No stops on the map yet") : stops.size() + " " + t(stops.size() == 1 ? "stop" : "stops"));
        TextView info = panel.note(stops.isEmpty() ? "Add a place to your stops and they appear here." : "");
        if (missing > 0 && !stops.isEmpty()) info.setText(missing + " " + t("without a known place"));
        Kit.gone(info, info.getText().length() == 0);
        panel.chips(names, day + 1, i -> {
            day = i - 1;
            show();
        });

        List<GeoPoint> points = new ArrayList<>();
        for (Doc s : stops) {
            points.add(new GeoPoint(s.num("lat"), s.num("lng")));
            Maps.pin(map, s.num("lat"), s.num("lng"), s.str("title"), ItineraryActivity.icon(s.str("type")), R.color.leaf,
                    () -> Kit.sheet(this, s.str("title"), (k, d) -> {
                        k.note(t("Day") + " " + (s.integer("day") + 1) + "  ·  " + s.str("time")
                                + (s.str("place").isEmpty() ? "" : "\n" + s.str("place")));
                        k.button("Directions", R.drawable.ic_route, () ->
                                PlaceActivity.navigate(this, s.num("lat"), s.num("lng"), s.str("title")));
                    }));
        }
        if (points.size() == 1) {
            map.getController().setZoom(15.0);
            map.getController().setCenter(points.get(0));
        } else if (points.size() > 1) {
            map.post(() -> map.zoomToBoundingBox(BoundingBox.fromGeoPoints(points), true, panel.dp(90)));
            if (day >= 0) route(stops, info, mine);
        }
        TextView credit = panel.wide(panel.label("© OpenStreetMap", 11, R.color.ink_soft, R.font.body), 8);
        credit.setGravity(Gravity.END);
        if (!stops.isEmpty()) sights(stops.get(0).num("lat"), stops.get(0).num("lng"));
        else if (trip.has("lat")) sights(trip.num("lat"), trip.num("lng"));
        map.invalidate();
        stopLive.run();
        stopLive = Cloud.watchLive(trip.id, this::live);
    }

    /** Shows attractions and mountains near the first stop, or near the destination when there are no stops. */
    private void sights(double a, double b) {
        String at = a + "," + b;
        if (at.equals(sightsAt)) {
            Maps.sights(map, this, sights, Collections.emptySet());
            return;
        }
        sightsAt = at;
        sights = new ArrayList<>();
        Net.run(() -> TravelApi.sights(a, b), (r, e) -> {
            if (isDestroyed() || !at.equals(sightsAt)) return;
            if (e != null) {
                sightsAt = "";
                return;
            }
            sights = r;
            Maps.sights(map, this, sights, Collections.emptySet());
        });
    }

    private void route(List<Doc> stops, TextView info, int mine) {
        Net.run(() -> {
            TravelApi.Route all = new TravelApi.Route();
            for (int i = 0; i + 1 < stops.size(); i++) {
                TravelApi.Route r = TravelApi.route(stops.get(i).num("lat"), stops.get(i).num("lng"),
                        stops.get(i + 1).num("lat"), stops.get(i + 1).num("lng"));
                all.meters += r.meters;
                all.seconds += r.seconds;
                all.points.addAll(r.points);
            }
            return all;
        }, (r, e) -> {
            if (mine != job || isDestroyed() || e != null) return;
            List<GeoPoint> p = new ArrayList<>();
            for (double[] x : r.points) p.add(new GeoPoint(x[0], x[1]));
            Polyline line = new Polyline(map);
            line.setPoints(p);
            Paint paint = line.getOutlinePaint();
            paint.setColor(getColor(R.color.sun));
            paint.setStrokeWidth(panel.dp(5));
            paint.setStrokeCap(Paint.Cap.ROUND);
            map.getOverlays().add(0, line);
            map.invalidate();
            long min = Math.round(r.seconds / 60);
            info.setText(TravelApi.distance(r.meters) + "  ·  " + (min >= 60 ? min / 60 + " h " + min % 60 : min) + " min " + t("by road"));
            info.setVisibility(android.view.View.VISIBLE);
        });
    }

    private void live(List<Doc> people) {
        if (isDestroyed()) return;
        for (Marker m : friends) map.getOverlays().remove(m);
        friends.clear();
        for (Doc p : people) {
            boolean me = p.owner.equals(Session.uid());
            friends.add(Maps.pin(map, p.num("lat"), p.num("lng"), me ? t("You") : p.str("name"), R.drawable.ic_person,
                    R.color.water, null));
        }
        map.invalidate();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (map != null) map.onResume();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (map != null) map.onPause();
    }

    @Override
    protected void onDestroy() {
        stopLive.run();
        if (map != null) map.onDetach();
        super.onDestroy();
    }
}
