package com.amaannaleem.wanderleaf.data;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Free services that need no API key. Call these from Net.run, never from the main thread. */
public final class TravelApi {
    public static class Spot {
        public String id, name, category, detail = "", phone = "", website = "", hours = "", wikidata = "", image = "";
        public double lat, lng;
        public double meters;
    }

    public static class City {
        public String name, region, country, countryCode;
        public double lat, lng;

        public String label() {
            return name + (region.isEmpty() ? "" : ", " + region) + (country.isEmpty() ? "" : ", " + country);
        }
    }

    public static class Route {
        public List<double[]> points = new ArrayList<>();
        public double meters, seconds;
    }

    private TravelApi() {
    }

    public static List<City> cities(String text) throws Exception {
        JSONObject o = new JSONObject(Net.get("https://geocoding-api.open-meteo.com/v1/search?count=8&language=en&format=json&name="
                + Net.enc(text)));
        List<City> out = new ArrayList<>();
        JSONArray a = o.optJSONArray("results");
        for (int i = 0; a != null && i < a.length(); i++) {
            JSONObject r = a.getJSONObject(i);
            City c = new City();
            c.name = r.optString("name");
            c.region = r.optString("admin1");
            c.country = r.optString("country");
            c.countryCode = r.optString("country_code");
            c.lat = r.getDouble("latitude");
            c.lng = r.getDouble("longitude");
            out.add(c);
        }
        return out;
    }

    /** Finds one named place, preferring results near the given point. Returns {lat, lng} or null. */
    public static double[] search(String text, boolean near, double lat, double lng) throws Exception {
        String url = "https://nominatim.openstreetmap.org/search?format=json&limit=1&q=" + Net.enc(text);
        if (near) url += String.format(Locale.US, "&bounded=1&viewbox=%.3f,%.3f,%.3f,%.3f", lng - 1.5, lat + 1.5, lng + 1.5, lat - 1.5);
        JSONArray a = new JSONArray(Net.get(url));
        return a.length() == 0 ? null : new double[]{a.getJSONObject(0).getDouble("lat"), a.getJSONObject(0).getDouble("lon")};
    }

    public static JSONObject weather(double lat, double lng) throws Exception {
        return new JSONObject(Net.get(String.format(Locale.US, "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f"
                + "&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m,is_day"
                + "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max"
                + "&forecast_days=7&timezone=auto", lat, lng)));
    }

    /** Exchange rates for one unit of the base currency. */
    public static JSONObject rates(String base) throws Exception {
        String key = "rates_" + base;
        String saved = Prefs.get(key, "");
        boolean fresh = System.currentTimeMillis() - Prefs.num(key + "_at") < 6 * 3600_000L;
        if (!saved.isEmpty() && fresh) return new JSONObject(saved);
        try {
            JSONObject o = new JSONObject(Net.get("https://open.er-api.com/v6/latest/" + base));
            Prefs.put(key, o.getJSONObject("rates").toString());
            Prefs.put(key + "_at", System.currentTimeMillis());
            return o.getJSONObject("rates");
        } catch (Exception e) {
            if (!saved.isEmpty()) return new JSONObject(saved);
            throw e;
        }
    }

    public static Route route(double lat1, double lng1, double lat2, double lng2) throws Exception {
        JSONObject o = new JSONObject(Net.get(String.format(Locale.US,
                "https://router.project-osrm.org/route/v1/driving/%.6f,%.6f;%.6f,%.6f?overview=full&geometries=geojson",
                lng1, lat1, lng2, lat2)));
        JSONObject r = o.getJSONArray("routes").getJSONObject(0);
        Route out = new Route();
        out.meters = r.getDouble("distance");
        out.seconds = r.getDouble("duration");
        JSONArray p = r.getJSONObject("geometry").getJSONArray("coordinates");
        for (int i = 0; i < p.length(); i++) {
            out.points.add(new double[]{p.getJSONArray(i).getDouble(1), p.getJSONArray(i).getDouble(0)});
        }
        return out;
    }

    /** Rounds a position to about 500 m, so a short walk can use the saved answer. */
    private static double near(double x) {
        return Math.round(x * 200) / 200.0;
    }

    /** Asks for places. Answers are kept for a week, and a second server helps when the first is busy. */
    private static JSONArray overpass(String q) throws Exception {
        java.io.File saved = new java.io.File(com.amaannaleem.wanderleaf.App.context().getCacheDir(),
                "places_" + Integer.toHexString(q.hashCode()) + ".json");
        if (saved.exists() && System.currentTimeMillis() - saved.lastModified() < 7 * 86_400_000L) return elements(read(saved));
        Exception problem = null;
        for (String server : new String[]{"https://overpass-api.de/api/interpreter", "https://overpass.private.coffee/api/interpreter"}) {
            try {
                String answer = Net.post(server, "data=" + Net.enc(q), 15_000);
                JSONArray a = elements(answer);
                try (java.io.FileOutputStream out = new java.io.FileOutputStream(saved)) {
                    out.write(answer.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                }
                return a;
            } catch (Exception e) {
                problem = e;
            }
        }
        if (saved.exists()) return elements(read(saved)); // an old answer is better than none
        throw problem;
    }

    private static String read(java.io.File f) throws Exception {
        return new String(Net.bytes(new java.io.FileInputStream(f)), java.nio.charset.StandardCharsets.UTF_8);
    }

    private static JSONArray elements(String answer) throws Exception {
        JSONObject o = new JSONObject(answer);
        if (o.optString("remark").contains("error")) throw new java.io.IOException("The places service is busy. Please try again.");
        return o.getJSONArray("elements");
    }

    /** Real places around a point. The tag looks like tourism=hotel|hostel. */
    public static List<Spot> nearby(String category, String tag, double lat, double lng, int radius) throws Exception {
        String[] kv = tag.split("=", 2);
        if (kv.length < 2) throw new IllegalArgumentException("The category needs a map tag such as tourism=hotel");
        String safeKey = kv[0].replaceAll("[^a-z_:]", "");
        String safeValue = kv[1].replaceAll("[^a-z_|]", "");
        String q = String.format(Locale.US, "[out:json][timeout:12];nwr[\"%s\"~\"^(%s)$\"][\"name\"](around:%d,%.6f,%.6f);out center 80;",
                safeKey, safeValue, radius, near(lat), near(lng));
        JSONArray a = overpass(q);
        List<Spot> out = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) {
            Spot s = spot(a.getJSONObject(i), category, safeKey, lat, lng);
            if (s != null) out.add(s);
        }
        out.sort((x, y) -> Double.compare(x.meters, y.meters));
        return out;
    }

    private static Spot spot(JSONObject e, String category, String key, double lat, double lng) throws Exception {
        JSONObject at = e.has("center") ? e.getJSONObject("center") : e;
        JSONObject t = e.getJSONObject("tags");
        if (!at.has("lat")) return null;
        Spot s = new Spot();
        s.id = "osm_" + e.getString("type") + e.getLong("id");
        s.name = t.optString("name:en", t.optString("name"));
        s.category = category;
        s.lat = at.getDouble("lat");
        s.lng = at.getDouble("lon");
        s.phone = t.optString("phone", t.optString("contact:phone"));
        s.website = t.optString("website", t.optString("contact:website"));
        s.hours = t.optString("opening_hours");
        s.wikidata = t.optString("wikidata");
        s.image = t.optString("wikimedia_commons");
        String street = t.optString("addr:street");
        String what = t.optString("cuisine", t.optString(key)).replace('_', ' ').replace(";", ", ");
        s.detail = street.isEmpty() ? what : what + " · " + street;
        s.meters = meters(lat, lng, s.lat, s.lng);
        return s;
    }

    /** Attractions within 10 km and mountains within 25 km, in one request. */
    public static List<Spot> sights(double lat, double lng) throws Exception {
        String q = String.format(Locale.US, "[out:json][timeout:12];"
                + "nwr[\"tourism\"~\"^(attraction|museum|viewpoint|zoo|gallery|theme_park)$\"][\"name\"](around:10000,%.6f,%.6f);out center 60;"
                + "nwr[\"natural\"~\"^(peak|volcano)$\"][\"name\"](around:25000,%.6f,%.6f);out center 60;", near(lat), near(lng), near(lat), near(lng));
        JSONArray a = overpass(q);
        List<Spot> out = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) {
            JSONObject e = a.getJSONObject(i);
            String natural = e.getJSONObject("tags").optString("natural");
            boolean mountain = natural.equals("peak") || natural.equals("volcano");
            Spot s = spot(e, mountain ? "Mountains" : "Attractions", mountain ? "natural" : "tourism", lat, lng);
            if (s != null) out.add(s);
        }
        return out;
    }

    public static class Photo {
        public String url, page, credit;
        public boolean nearby;
    }

    /** Free photos of a place from Wikimedia Commons, then photos taken close to it. */
    public static List<Photo> photos(String wikidata, String image, double lat, double lng, boolean around) throws Exception {
        List<Photo> out = new ArrayList<>();
        String file = image.startsWith("File:") ? image : "";
        if (file.isEmpty() && wikidata.matches("Q[0-9]+")) {
            JSONObject claims = new JSONObject(Net.get("https://www.wikidata.org/w/api.php?action=wbgetclaims&property=P18&format=json&entity="
                    + wikidata)).optJSONObject("claims");
            JSONArray p = claims == null ? null : claims.optJSONArray("P18");
            JSONObject v = p == null ? null : p.getJSONObject(0).getJSONObject("mainsnak").optJSONObject("datavalue");
            if (v != null) file = "File:" + v.getString("value");
        }
        if (!file.isEmpty()) commons("titles=" + Net.enc(file), false, out);
        if (around) {
            commons(String.format(Locale.US, "generator=geosearch&ggsnamespace=6&ggsradius=250&ggslimit=8&ggscoord=%.5f%%7C%.5f", lat, lng),
                    true, out);
        }
        return out;
    }

    private static void commons(String query, boolean nearby, List<Photo> out) throws Exception {
        JSONObject q = new JSONObject(Net.get("https://commons.wikimedia.org/w/api.php?action=query&format=json&prop=imageinfo"
                + "&iiprop=url%7Cextmetadata%7Cmime&iiurlwidth=900&" + query)).optJSONObject("query");
        JSONObject pages = q == null ? null : q.optJSONObject("pages");
        if (pages == null) return;
        for (java.util.Iterator<String> i = pages.keys(); i.hasNext(); ) {
            JSONArray info = pages.getJSONObject(i.next()).optJSONArray("imageinfo");
            if (info == null) continue;
            JSONObject f = info.getJSONObject(0);
            if (!f.optString("mime").startsWith("image/") || f.optString("thumburl").isEmpty()) continue;
            Photo p = new Photo();
            p.url = f.getString("thumburl");
            p.page = f.optString("descriptionurl");
            p.nearby = nearby;
            boolean known = false;
            for (Photo o : out) known |= o.page.equals(p.page);
            if (known) continue;
            JSONObject m = f.optJSONObject("extmetadata");
            p.credit = meta(m, "Artist") + " · " + meta(m, "LicenseShortName");
            out.add(p);
        }
    }

    private static String meta(JSONObject m, String key) {
        JSONObject v = m == null ? null : m.optJSONObject(key);
        String s = v == null ? "" : v.optString("value").replaceAll("<[^>]*>", "").replace("&amp;", "&").replaceAll("\\s+", " ").trim();
        return s.isEmpty() ? "Wikimedia Commons" : s.length() > 40 ? s.substring(0, 40) + "…" : s;
    }

    public static double meters(double lat1, double lng1, double lat2, double lng2) {
        double p = Math.PI / 180;
        double h = Math.pow(Math.sin((lat2 - lat1) * p / 2), 2)
                + Math.cos(lat1 * p) * Math.cos(lat2 * p) * Math.pow(Math.sin((lng2 - lng1) * p / 2), 2);
        return 12742000 * Math.asin(Math.sqrt(h));
    }

    public static String distance(double m) {
        return m < 1000 ? Math.round(m) + " m" : String.format(Locale.US, "%.1f km", m / 1000);
    }

    /** Asks Gemini for a plan. The answer is an array of {day, time, title, place, note}. */
    public static JSONArray aiPlan(String key, String prompt) throws Exception {
        JSONObject part = new JSONObject().put("text", prompt);
        JSONObject body = new JSONObject()
                .put("contents", new JSONArray().put(new JSONObject().put("parts", new JSONArray().put(part))))
                .put("generationConfig", new JSONObject().put("responseMimeType", "application/json"));
        JSONObject o = new JSONObject(Net.call(
                "https://generativelanguage.googleapis.com/v1beta/models/gemini-flash-latest:generateContent",
                body.toString(), "x-goog-api-key", key));
        String text = o.getJSONArray("candidates").getJSONObject(0).getJSONObject("content")
                .getJSONArray("parts").getJSONObject(0).getString("text").trim();
        int a = text.indexOf('['), b = text.lastIndexOf(']');
        if (a < 0 || b < a) throw new IllegalStateException("The planner sent an answer that could not be read");
        return new JSONArray(text.substring(a, b + 1));
    }
}