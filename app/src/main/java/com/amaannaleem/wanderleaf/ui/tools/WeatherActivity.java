package com.amaannaleem.wanderleaf.ui.tools;

import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.amaannaleem.wanderleaf.R;
import com.amaannaleem.wanderleaf.data.Doc;
import com.amaannaleem.wanderleaf.data.Net;
import com.amaannaleem.wanderleaf.data.Prefs;
import com.amaannaleem.wanderleaf.data.TravelApi;
import com.amaannaleem.wanderleaf.data.Trips;
import com.amaannaleem.wanderleaf.ui.kit.Kit;
import com.amaannaleem.wanderleaf.ui.kit.Scenery;
import com.amaannaleem.wanderleaf.ui.kit.ScreenActivity;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.textfield.TextInputEditText;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.LocalDate;
import java.util.List;

public class WeatherActivity extends ScreenActivity {
    private String place = "";
    private double lat, lng;

    @Override
    protected boolean once() {
        return true;
    }

    @Override
    protected int sceneType() {
        return Scenery.LAKE;
    }

    @Override
    protected void build() {
        Doc t = doc("trip");
        if (t == null || !t.has("lat")) {
            t = null;
            for (Doc x : Trips.mine()) if (t == null && Trips.when(x) >= 0 && x.has("lat")) t = x;
        }
        head("Weather", "");
        if (t != null) {
            show(t.str("place"), t.num("lat"), t.num("lng"));
        } else if (!Prefs.get("weather_place", "").isEmpty()) {
            String[] p = Prefs.get("weather_place", "").split("\\|");
            show(p[0], Double.parseDouble(p[1]), Double.parseDouble(p[2]));
        } else {
            search();
        }
    }

    private void search() {
        k.clear().title("Which place?");
        TextInputEditText q = k.field("Town or city", "");
        Kit list = new Kit(new LinearLayout(this));
        list.body.setOrientation(LinearLayout.VERTICAL);
        k.button("Search", R.drawable.ic_search, () -> {
            if (Kit.val(q).length() < 2 && !Kit.wrong(q, "Enter a town")) return;
            String text = Kit.val(q);
            list.clear().loading("Searching...");
            Net.run(() -> TravelApi.cities(text), (r, e) -> {
                if (gone()) return;
                list.clear();
                if (e != null || r.isEmpty()) {
                    list.note(e != null ? Kit.reason(e) : "No town with this name was found.");
                    return;
                }
                for (TravelApi.City c : r) {
                    list.item(R.drawable.ic_pin, c.name, c.label(), null, () -> {
                        Prefs.put("weather_place", c.name.replace("|", " ") + "|" + c.lat + "|" + c.lng);
                        show(c.name, c.lat, c.lng);
                    });
                }
            });
        });
        k.wide(list.body, 8);
    }

    private void show(String name, double a, double b) {
        place = name;
        lat = a;
        lng = b;
        sub.setText(name);
        Kit.gone(sub, false);
        String key = "wx_" + Math.round(a * 100) + "_" + Math.round(b * 100);
        k.clear().loading("Reading the sky...");
        Net.run(() -> TravelApi.weather(a, b), (w, e) -> {
            if (gone()) return;
            boolean old = false;
            try {
                if (e != null) {
                    String saved = Prefs.get(key, "");
                    if (saved.isEmpty()) {
                        k.clear().error(Kit.reason(e), () -> show(place, lat, lng));
                        k.soft("Another place", R.drawable.ic_search, this::search);
                        return;
                    }
                    w = new JSONObject(saved);
                    old = true;
                } else {
                    Prefs.put(key, w.toString());
                }
                draw(w, old);
            } catch (Exception x) {
                k.clear().error("The forecast could not be read.", () -> show(place, lat, lng));
            }
        });
    }

    private void draw(JSONObject w, boolean old) throws Exception {
        k.clear();
        JSONObject now = w.getJSONObject("current");
        int code = now.getInt("weather_code");
        if (old) k.wide(k.pill("Offline: showing the last saved forecast", R.color.sun, R.color.sun_soft), 4);
        Kit top = k.across(6);
        TextView deg = top.label(Math.round(now.getDouble("temperature_2m")) + "°", 72, R.color.ink, R.font.display);
        top.share(deg, 0);
        top.body.addView(top.badge(icon(code), R.color.water, R.color.water_soft, 84));
        k.title(words(code));
        MaterialCardView m = k.cardView(R.color.surface);
        LinearLayout r = new LinearLayout(this);
        r.setPadding(0, k.dp(16), 0, k.dp(16));
        m.addView(r);
        Kit row = new Kit(r);
        row.share(stat(Math.round(now.getDouble("apparent_temperature")) + "°", "Feels like"), 0);
        row.share(stat(Math.round(now.getDouble("relative_humidity_2m")) + "%", "Humidity"), 0);
        row.share(stat(Math.round(now.getDouble("wind_speed_10m")) + " km/h", "Wind"), 0);
        k.wide(m, 14);

        k.section("Next 7 days");
        JSONObject d = w.getJSONObject("daily");
        JSONArray day = d.getJSONArray("time"), hi = d.getJSONArray("temperature_2m_max"), lo = d.getJSONArray("temperature_2m_min"),
                rain = d.getJSONArray("precipitation_probability_max"), codes = d.getJSONArray("weather_code");
        Kit c = k.card();
        for (int i = 0; i < day.length(); i++) {
            c.item(icon(codes.optInt(i)), i == 0 ? "Today" : Trips.nice(LocalDate.parse(day.getString(i))),
                    com.amaannaleem.wanderleaf.ui.kit.I18n.t(words(codes.optInt(i))) + "  ·  " + rain.optInt(i) + "% "
                            + com.amaannaleem.wanderleaf.ui.kit.I18n.t("rain"),
                    c.label(Math.round(hi.getDouble(i)) + "° / " + Math.round(lo.getDouble(i)) + "°", 15, R.color.ink, R.font.body_bold), null);
        }
        k.soft("Another place", R.drawable.ic_search, this::search);
        k.note("Forecast: Open-Meteo.com");
        k.reveal();
    }

    private LinearLayout stat(String big, String small) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER);
        l.addView(k.label(big, 18, R.color.ink, R.font.body_bold));
        l.addView(k.label(small, 13, R.color.ink_soft, R.font.body));
        return l;
    }

    static int icon(int c) {
        if (c <= 1) return R.drawable.ic_weather;
        if (c <= 48) return R.drawable.ic_cloud;
        if (c >= 95) return R.drawable.ic_storm;
        return (c >= 71 && c <= 77) || c == 85 || c == 86 ? R.drawable.ic_snow : R.drawable.ic_rain;
    }

    static String words(int c) {
        if (c == 0) return "Clear sky";
        if (c <= 2) return "Partly cloudy";
        if (c == 3) return "Cloudy";
        if (c <= 48) return "Fog";
        if (c <= 57) return "Drizzle";
        if (c <= 67) return "Rain";
        if (c <= 77) return "Snow";
        if (c <= 82) return "Rain showers";
        if (c <= 86) return "Snow showers";
        return "Thunderstorm";
    }
}
