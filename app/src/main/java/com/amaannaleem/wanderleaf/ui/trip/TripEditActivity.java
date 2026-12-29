package com.amaannaleem.wanderleaf.ui.trip;

import android.content.Intent;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.amaannaleem.wanderleaf.R;
import com.amaannaleem.wanderleaf.data.Cloud;
import com.amaannaleem.wanderleaf.data.Doc;
import com.amaannaleem.wanderleaf.data.Media;
import com.amaannaleem.wanderleaf.data.Net;
import com.amaannaleem.wanderleaf.data.Reminders;
import com.amaannaleem.wanderleaf.data.Session;
import com.amaannaleem.wanderleaf.data.TravelApi;
import com.amaannaleem.wanderleaf.data.Trips;
import com.amaannaleem.wanderleaf.ui.kit.Kit;
import com.amaannaleem.wanderleaf.ui.kit.Scenery;
import com.amaannaleem.wanderleaf.ui.kit.ScreenActivity;
import com.amaannaleem.wanderleaf.ui.tools.CurrencyActivity;
import com.google.android.material.textfield.TextInputEditText;

import java.time.LocalDate;

/** Create or edit a trip. */
public class TripEditActivity extends ScreenActivity {
    private Doc trip;
    private LocalDate start, end;
    private int land;
    private String cover = "", currency;
    private TravelApi.City city;
    private TextView photo;

    private final ActivityResultLauncher<String> pick =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri == null) return;
                Net.run(() -> Media.importPhoto(this, uri), (name, e) -> {
                    if (e != null) {
                        Kit.toast(this, Kit.reason(e));
                        return;
                    }
                    cover = name;
                    photo.setText(com.amaannaleem.wanderleaf.ui.kit.I18n.t("Your photo is selected"));
                });
            });

    @Override
    protected boolean once() {
        return true;
    }

    @Override
    protected int sceneType() {
        Doc t = doc("trip");
        return t == null ? Scenery.MOUNTAINS : t.integer("scene");
    }

    @Override
    protected void build() {
        trip = doc("trip");
        boolean fresh = trip == null;
        head(fresh ? "Plan a new trip" : "Edit trip", "Where will the path take you?");
        start = fresh ? LocalDate.now().plusDays(7) : Trips.start(trip);
        end = fresh ? start.plusDays(3) : Trips.end(trip);
        land = fresh ? 0 : trip.integer("scene");
        cover = fresh ? "" : trip.str("cover");
        currency = fresh ? Session.currency() : trip.str("currency");

        TextInputEditText name = k.field("Trip name", fresh ? "" : trip.str("name"));
        TextInputEditText place = k.field("Destination", fresh ? "" : trip.str("place"));
        k.soft("Find on the map", R.drawable.ic_search, () -> find(place));

        TextView[] dates = new TextView[2];
        Kit row = k.across(12);
        dates[0] = row.chooser("Start", Trips.nice(start), R.drawable.ic_calendar, v ->
                Kit.date(this, start, null, d -> {
                    long days = java.time.temporal.ChronoUnit.DAYS.between(start, end);
                    start = d;
                    end = d.plusDays(days);
                    dates[0].setText(Trips.nice(start));
                    dates[1].setText(Trips.nice(end));
                }));
        dates[1] = row.chooser("End", Trips.nice(end), R.drawable.ic_calendar, v ->
                Kit.date(this, end, start, d -> {
                    end = d;
                    dates[1].setText(Trips.nice(end));
                }));

        TextView[] money = new TextView[1];
        money[0] = k.chooser("Currency", currency, R.drawable.ic_currency, v ->
                Kit.choose(this, "Currency", CurrencyActivity.CODES, i -> {
                    currency = CurrencyActivity.CODES[i];
                    money[0].setText(currency);
                }));
        TextInputEditText budget = k.number("Total budget", fresh || trip.num("budget") == 0 ? "" : plain(trip.num("budget")));

        k.section("Landscape");
        k.chips(Scenery.NAMES, land, i -> {
            land = i;
            scene.scene(i, 9, true);
        });
        photo = k.chooser("Cover photo", cover.isEmpty() ? "Use the landscape" : "Your photo is selected",
                R.drawable.ic_photo, v -> Kit.choose(this, "Cover photo", new String[]{"Choose a photo", "Use the landscape"}, i -> {
                    if (i == 0) {
                        pick.launch("image/*");
                    } else {
                        cover = "";
                        photo.setText(com.amaannaleem.wanderleaf.ui.kit.I18n.t("Use the landscape"));
                    }
                }));
        k.space(6);
        k.button(fresh ? "Create trip" : "Save changes", R.drawable.ic_check, () -> {
            if (Kit.val(name).isEmpty() && !Kit.wrong(name, "Give the trip a name")) return;
            if (Kit.val(place).isEmpty() && !Kit.wrong(place, "Enter a destination")) return;
            save(Kit.val(name), Kit.val(place), Kit.amount(budget));
        });
    }

    static String plain(double d) {
        return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d);
    }

    private void find(TextInputEditText place) {
        String text = Kit.val(place).split(",")[0].trim();
        if (text.length() < 2) {
            Kit.wrong(place, "Enter a destination");
            return;
        }
        Net.run(() -> TravelApi.cities(text), (list, e) -> {
            if (gone()) return;
            if (e != null || list.isEmpty()) {
                Kit.toast(this, e != null ? Kit.reason(e) : "No place with this name was found");
                return;
            }
            String[] names = new String[list.size()];
            for (int i = 0; i < names.length; i++) names[i] = list.get(i).label();
            Kit.choose(this, "Choose the place", names, i -> {
                city = list.get(i);
                place.setText(city.label());
            });
        });
    }

    private void save(String name, String place, double budget) {
        boolean fresh = trip == null;
        if (fresh) trip = Trips.create();
        boolean moved = !place.equals(trip.str("place"));
        trip.set("name", name).set("place", place).set("start", start.toString()).set("end", end.toString())
                .set("budget", budget).set("currency", currency).set("scene", land).set("cover", cover);
        if (city != null && place.equals(city.label())) {
            put(trip, city);
        } else if (moved) {
            trip.json.remove("lat");
            trip.json.remove("lng");
            trip.json.remove("country");
        }
        db().save(trip);
        if (fresh) Trips.addMember(trip, Session.uid(), Session.name());
        // Stops on days that no longer exist move to the last day.
        for (Doc s : db().inTrip("stop", trip.id)) {
            if (s.integer("day") >= Trips.days(trip)) db().save(s.set("day", Trips.days(trip) - 1));
        }
        Reminders.scheduleAll(this);
        if (!trip.has("lat")) locate(trip.id, place);
        Cloud.sync(this, (ok, e) -> { });
        if (fresh) startActivity(new Intent(this, TripDetailActivity.class).putExtra("trip", trip.id));
        finish();
    }

    private static void put(Doc t, TravelApi.City c) {
        t.set("lat", c.lat).set("lng", c.lng).set("country", c.countryCode);
    }

    /** Looks the destination up quietly, so the map and weather work even without "Find on the map". */
    private void locate(String id, String place) {
        android.content.Context app = getApplicationContext();
        Net.run(() -> TravelApi.cities(place.split(",")[0].trim()), (list, e) -> {
            Doc t = com.amaannaleem.wanderleaf.data.Db.get(app).find(id);
            if (e != null || list.isEmpty() || t == null || t.has("lat") || !t.str("place").equals(place)) return;
            put(t, list.get(0));
            com.amaannaleem.wanderleaf.data.Db.get(app).save(t);
        });
    }
}
