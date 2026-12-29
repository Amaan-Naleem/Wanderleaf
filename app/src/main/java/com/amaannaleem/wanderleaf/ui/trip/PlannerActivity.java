package com.amaannaleem.wanderleaf.ui.trip;

import static com.amaannaleem.wanderleaf.ui.kit.I18n.t;

import android.widget.LinearLayout;

import com.amaannaleem.wanderleaf.R;
import com.amaannaleem.wanderleaf.data.Cloud;
import com.amaannaleem.wanderleaf.data.Doc;
import com.amaannaleem.wanderleaf.data.Net;
import com.amaannaleem.wanderleaf.data.Prefs;
import com.amaannaleem.wanderleaf.data.Session;
import com.amaannaleem.wanderleaf.data.TravelApi;
import com.amaannaleem.wanderleaf.data.Trips;
import com.amaannaleem.wanderleaf.data.Vault;
import com.amaannaleem.wanderleaf.ui.kit.Kit;
import com.amaannaleem.wanderleaf.ui.kit.Scenery;
import com.amaannaleem.wanderleaf.ui.kit.ScreenActivity;
import com.google.android.material.textfield.TextInputEditText;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/** Suggests a plan. With a Gemini key it is written by AI, without one it is built from places on the map. */
public class PlannerActivity extends ScreenActivity {
    private static final String[] STYLES = {"Nature", "Culture", "Food", "Relaxed", "Adventure"};
    private int style;
    private Doc trip;

    @Override
    protected boolean once() {
        return true;
    }

    @Override
    protected int sceneType() {
        return Scenery.MOUNTAINS;
    }

    @Override
    protected void build() {
        trip = doc("trip");
        if (trip == null) {
            finish();
            return;
        }
        head("Trip planner", trip.str("name"));
        String key = Vault.open(Prefs.get("gemini", ""));
        boolean ai = !key.isEmpty();
        k.text(ai ? "AI writes a plan for each day. You check it before anything is added."
                : "Builds a plan from real attractions and restaurants near your destination.");
        k.section("Travel style");
        k.chips(STYLES, style, i -> style = i);
        TextInputEditText wish = ai ? k.area("Anything special? (optional)", "") : null;
        Kit result = new Kit(new LinearLayout(this));
        result.body.setOrientation(LinearLayout.VERTICAL);
        k.button("Create plan", R.drawable.ic_spark, () -> {
            result.clear().loading("Looking for good places...");
            String extra = wish == null ? "" : Kit.val(wish);
            int days = Trips.days(trip);
            Net.run(() -> ai ? TravelApi.aiPlan(key, prompt(days, extra)) : nearby(days), (plan, e) -> {
                if (gone()) return;
                result.clear();
                if (e != null) result.error(Kit.reason(e), () -> result.clear());
                else preview(result, plan);
            });
        });
        if (!ai) k.note("Want plans written by AI? Add a Gemini API key in Settings.");
        k.wide(result.body, 6);
    }

    private String prompt(int days, String extra) {
        return "Plan a " + days + "-day trip to " + trip.str("place") + " starting " + trip.str("start") + ". Style: "
                + STYLES[style] + ". " + (extra.isEmpty() ? "" : "Wishes: " + extra + ". ")
                + "Use only real places. Give 3 to 5 stops a day in a sensible travel order. Answer with a JSON array of objects "
                + "with these keys: day (number from 1), time (HH:MM), title, place (name that a map search finds), "
                + "type (one of Sightseeing, Food, Hotel, Transport, Activity, Shopping), note (one short tip).";
    }

    private JSONArray nearby(int days) throws Exception {
        if (!trip.has("lat")) throw new Exception("First open Edit trip and tap \"Find on the map\" for the destination.");
        double lat = trip.num("lat"), lng = trip.num("lng");
        String[] tags = {
                "natural=peak|beach|waterfall|cave_entrance|spring", "tourism=museum|gallery|artwork|attraction",
                "tourism=attraction|viewpoint", "leisure=park|garden|nature_reserve", "tourism=viewpoint|camp_site|attraction"};
        List<TravelApi.Spot> see = new ArrayList<>(TravelApi.nearby("Attraction", tags[style], lat, lng, 25000));
        if (see.size() < days * 2) see.addAll(TravelApi.nearby("Attraction", "tourism=attraction|viewpoint|museum|zoo", lat, lng, 25000));
        List<TravelApi.Spot> eat = TravelApi.nearby("Food", "amenity=restaurant|cafe", lat, lng, 6000);
        List<TravelApi.Spot> unique = new ArrayList<>();
        for (TravelApi.Spot s : see) {
            boolean known = false;
            for (TravelApi.Spot u : unique) known |= u.id.equals(s.id) || u.name.equals(s.name);
            if (!known) unique.add(s);
        }
        if (unique.isEmpty()) throw new Exception("No attractions were found on the map near this destination.");
        String[] times = {"09:00", "11:00", "13:00", "15:30"};
        JSONArray out = new JSONArray();
        int a = 0, f = 0;
        for (int d = 1; d <= days; d++) {
            for (int i = 0; i < 4; i++) {
                boolean food = i == 2;
                if (food ? f >= eat.size() : a >= unique.size()) continue;
                TravelApi.Spot s = food ? eat.get(f++) : unique.get(a++);
                out.put(new JSONObject().put("day", d).put("time", times[i]).put("title", food ? "Lunch at " + s.name : s.name)
                        .put("place", s.name).put("type", food ? "Food" : "Sightseeing")
                        .put("note", TravelApi.distance(s.meters) + " from the centre").put("lat", s.lat).put("lng", s.lng));
            }
        }
        return out;
    }

    private void preview(Kit r, JSONArray plan) {
        int last = 0;
        Kit card = null;
        List<JSONObject> good = new ArrayList<>();
        for (int i = 0; i < plan.length(); i++) {
            JSONObject o = plan.optJSONObject(i);
            if (o == null || o.optString("title").isEmpty()) continue;
            int d = o.optInt("day", 1);
            if (d < 1 || d > Trips.days(trip)) continue;
            String time = o.optString("time");
            try {
                time = LocalTime.parse(time).toString();
            } catch (Exception e) {
                time = "09:00";
            }
            good.add(o);
            if (d != last || card == null) {
                r.section(t("Day") + " " + d);
                card = r.card();
                last = d;
            }
            card.item(ItineraryActivity.icon(o.optString("type")), o.optString("title"),
                    time + "  ·  " + o.optString("note"), null, null);
        }
        if (good.isEmpty()) {
            r.error("The plan came back empty.", () -> r.clear());
            return;
        }
        r.note("Check opening hours before you go.");
        r.button("Add to itinerary", R.drawable.ic_check, () -> {
            for (JSONObject o : good) {
                Doc s = new Doc("stop");
                s.tripId = trip.id;
                s.owner = Session.uid();
                String type = o.optString("type"), time = "09:00";
                try {
                    time = LocalTime.parse(o.optString("time")).toString();
                } catch (Exception ignored) {
                    // keeps the default time
                }
                int d = o.optInt("day", 1) - 1;
                s.set("type", java.util.Arrays.asList(ItineraryActivity.TYPES).contains(type) ? type : "Sightseeing")
                        .set("title", o.optString("title")).set("place", o.optString("place")).set("time", time).set("day", d)
                        .set("note", o.optString("note")).set("remind", -1).set("order", ItineraryActivity.order(trip, d, time));
                if (o.has("lat")) s.set("lat", o.optDouble("lat")).set("lng", o.optDouble("lng"));
                db().save(s);
            }
            Cloud.sync(this, (ok, e) -> { });
            open(ItineraryActivity.class, "trip", trip.id, "day", "0");
            finish();
        });
        r.reveal();
    }
}
