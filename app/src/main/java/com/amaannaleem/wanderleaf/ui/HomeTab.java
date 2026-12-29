package com.amaannaleem.wanderleaf.ui;

import static com.amaannaleem.wanderleaf.ui.kit.I18n.t;

import android.text.InputType;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import com.amaannaleem.wanderleaf.R;
import com.amaannaleem.wanderleaf.data.Doc;
import com.amaannaleem.wanderleaf.data.Reminders;
import com.amaannaleem.wanderleaf.data.Session;
import com.amaannaleem.wanderleaf.data.Trips;
import com.amaannaleem.wanderleaf.ui.account.NotificationsActivity;
import com.amaannaleem.wanderleaf.ui.kit.After;
import com.amaannaleem.wanderleaf.ui.kit.Kit;
import com.amaannaleem.wanderleaf.ui.kit.Scenery;
import com.amaannaleem.wanderleaf.ui.kit.ScreenTab;
import com.amaannaleem.wanderleaf.ui.place.PlaceActivity;
import com.amaannaleem.wanderleaf.ui.tools.SafetyActivity;
import com.amaannaleem.wanderleaf.ui.tools.WeatherActivity;
import com.amaannaleem.wanderleaf.ui.trip.ExpensesActivity;
import com.amaannaleem.wanderleaf.ui.trip.ItineraryActivity;
import com.amaannaleem.wanderleaf.ui.trip.TripCards;
import com.amaannaleem.wanderleaf.ui.trip.TripDetailActivity;
import com.amaannaleem.wanderleaf.ui.trip.TripEditActivity;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.textfield.TextInputEditText;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class HomeTab extends ScreenTab {
    @Override
    protected int sceneType() {
        return LocalDate.now().getDayOfYear() % Scenery.COUNT;
    }

    @Override
    protected int heroHeight() {
        return 330;
    }

    @Override
    protected void build() {
        int hour = LocalTime.now().getHour();
        String hello = t(hour < 12 ? "Good morning" : hour < 17 ? "Good afternoon" : "Good evening");
        title.setText(hello + ",\n" + Session.name().split(" ")[0]);
        sub.setText(Trips.nice(LocalDate.now()));

        Kit top = k.across(2);
        MaterialCardView find = top.cardView(R.color.surface);
        LinearLayout in = new LinearLayout(top.c);
        in.setGravity(Gravity.CENTER_VERTICAL);
        in.setPadding(k.dp(16), 0, k.dp(16), 0);
        in.setMinimumHeight(k.dp(52));
        in.addView(k.icon(R.drawable.ic_search, R.color.ink_soft, 22));
        android.widget.TextView hint = k.label("Search trips, stops and places", 15, R.color.ink_soft, R.font.body);
        hint.setPadding(k.dp(12), 0, 0, 0);
        in.addView(hint);
        find.addView(in);
        Kit.tap(find, this::search);
        top.share(find, 10);
        int unread = 0;
        for (Doc n : db().owned("note", Session.uid())) if (!n.bool("read")) unread++;
        FrameLayout bell = k.badge(R.drawable.ic_bell, unread > 0 ? R.color.on_leaf : R.color.leaf,
                unread > 0 ? R.color.leaf : R.color.surface, 52);
        bell.setContentDescription(t("Notifications") + (unread > 0 ? ", " + unread : ""));
        Kit.tap(bell, () -> host().open(NotificationsActivity.class));
        top.body.addView(bell);

        List<Doc> all = Trips.mine(), next = new ArrayList<>();
        Doc now = null;
        for (Doc x : all) {
            if (Trips.when(x) == 0 && now == null) now = x;
            else if (Trips.when(x) >= 0) next.add(x);
        }
        if (now == null && next.isEmpty()) {
            k.empty(sceneType(), "Where to next?", "Create your first trip and build it day by day.", "Plan a trip",
                    () -> host().open(TripEditActivity.class));
        }
        Doc focus = now != null ? now : next.isEmpty() ? null : next.remove(0);
        if (focus != null) {
            k.section(now != null ? "Happening now" : "Your next trip");
            Doc f = focus;
            k.wide(TripCards.make(k, focus, 210, () -> host().open(TripDetailActivity.class, "trip", f.id)), 12);
            if (now != null) today(now);
        }

        k.section("Quick actions");
        String id = focus == null ? null : focus.id;
        Kit row = k.across(12);
        quick(row, R.drawable.ic_add, "New trip", TripEditActivity.class, null);
        quick(row, R.drawable.ic_wallet, "Add expense", id == null ? TripEditActivity.class : ExpensesActivity.class, id);
        quick(row, R.drawable.ic_weather, "Weather", WeatherActivity.class, id);
        quick(row, R.drawable.ic_sos, "SOS", SafetyActivity.class, null);

        if (!next.isEmpty()) {
            k.section("Upcoming trips", "See all", () -> ((MainActivity) requireActivity()).go(R.id.nav_trips));
            Kit side = k.sideways(4);
            for (Doc x : next) {
                side.add(TripCards.make(side, x, 170, () -> host().open(TripDetailActivity.class, "trip", x.id)), 250, -2, 12);
            }
        }
    }

    private void quick(Kit row, int icon, String text, Class<?> screen, String trip) {
        LinearLayout col = new LinearLayout(row.c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        boolean sos = icon == R.drawable.ic_sos;
        col.addView(k.badge(icon, sos ? R.color.berry : R.color.leaf, sos ? R.color.berry_soft : R.color.leaf_soft, 58));
        android.widget.TextView v = k.label(text, 13, R.color.ink, R.font.body);
        v.setGravity(Gravity.CENTER);
        v.setPadding(0, k.dp(7), 0, 0);
        col.addView(v);
        Kit.tap(col, () -> {
            if (trip == null) host().open(screen);
            else host().open(screen, "trip", trip);
        });
        row.share(col, 4);
    }

    private void today(Doc trip) {
        int day = (int) ChronoUnit.DAYS.between(Trips.start(trip), LocalDate.now());
        List<Doc> stops = new ArrayList<>();
        for (Doc s : db().inTrip("stop", trip.id)) if (s.integer("day") == day) stops.add(s);
        stops.sort((a, b) -> Double.compare(a.num("order"), b.num("order")));
        Kit c = k.card(R.color.surface, () -> host().open(ItineraryActivity.class, "trip", trip.id, "day", "" + day));
        c.wide(c.label("Today's plan", 16, R.color.ink, R.font.body_bold), 0);
        if (stops.isEmpty()) c.note("Nothing planned yet. Tap to add a stop.");
        for (Doc s : stops.subList(0, Math.min(3, stops.size()))) {
            c.item(ItineraryActivity.icon(s.str("type")), s.str("title"),
                    Reminders.time(s) + (s.str("place").isEmpty() ? "" : "  ·  " + s.str("place")), null, null);
        }
    }

    private void search() {
        Kit.sheet(requireContext(), "Search", (s, d) -> {
            TextInputEditText q = s.field("Trip, stop or place", "", InputType.TYPE_CLASS_TEXT);
            Kit results = new Kit(new LinearLayout(s.c));
            results.body.setOrientation(LinearLayout.VERTICAL);
            results.body.setMinimumHeight(s.dp(260));
            s.wide(results.body, 10);
            Runnable run = () -> {
                results.clear();
                String text = Kit.val(q).toLowerCase(Locale.ROOT);
                if (text.length() < 2) return;
                int n = 0;
                for (Doc x : Trips.mine()) {
                    if ((x.str("name") + " " + x.str("place")).toLowerCase(Locale.ROOT).contains(text)) {
                        n++;
                        results.item(R.drawable.ic_trips, x.str("name"), x.str("place"), null, () -> {
                            d.dismiss();
                            host().open(TripDetailActivity.class, "trip", x.id);
                        });
                    }
                    for (Doc p : db().inTrip("stop", x.id)) {
                        if (!(p.str("title") + " " + p.str("place")).toLowerCase(Locale.ROOT).contains(text)) continue;
                        n++;
                        results.item(ItineraryActivity.icon(p.str("type")), p.str("title"), x.str("name"), null, () -> {
                            d.dismiss();
                            host().open(ItineraryActivity.class, "trip", x.id, "day", "" + p.integer("day"));
                        });
                    }
                }
                List<Doc> places = db().owned("saved", Session.uid());
                places.addAll(db().kind("place"));
                for (Doc p : places) {
                    if (!p.str("name").toLowerCase(Locale.ROOT).contains(text)) continue;
                    n++;
                    results.item(R.drawable.ic_pin, p.str("name"), p.str("category"), null, () -> {
                        d.dismiss();
                        PlaceActivity.open(host(), p);
                    });
                }
                if (n == 0) results.note("Nothing found. Use the Explore tab to look for new places.");
            };
            q.addTextChangedListener(new After(run));
            q.requestFocus();
        });
    }
}
