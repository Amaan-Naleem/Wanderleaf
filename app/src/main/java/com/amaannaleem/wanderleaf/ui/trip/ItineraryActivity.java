package com.amaannaleem.wanderleaf.ui.trip;

import static com.amaannaleem.wanderleaf.ui.kit.I18n.t;

import android.annotation.SuppressLint;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.amaannaleem.wanderleaf.R;
import com.amaannaleem.wanderleaf.data.Cloud;
import com.amaannaleem.wanderleaf.data.Doc;
import com.amaannaleem.wanderleaf.data.Net;
import com.amaannaleem.wanderleaf.data.Reminders;
import com.amaannaleem.wanderleaf.data.TravelApi;
import com.amaannaleem.wanderleaf.data.Trips;
import com.amaannaleem.wanderleaf.ui.kit.Kit;
import com.amaannaleem.wanderleaf.ui.kit.ScreenActivity;
import com.amaannaleem.wanderleaf.ui.place.PlaceActivity;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.textfield.TextInputEditText;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/** The day-by-day plan. Stops can be dragged into a new order. */
public class ItineraryActivity extends ScreenActivity {
    public static final String[] TYPES = {"Sightseeing", "Food", "Hotel", "Transport", "Activity", "Shopping"};
    private static final int[] ICONS = {R.drawable.ic_camera, R.drawable.ic_food, R.drawable.ic_hotel, R.drawable.ic_bus,
            R.drawable.ic_activity, R.drawable.ic_shopping};
    private static final int[] MINUTES = {-1, 0, 15, 30, 60, 120};
    private static final String[] REMIND = {"No reminder", "At the time", "15 minutes before", "30 minutes before",
            "1 hour before", "2 hours before"};
    private Doc trip;
    private int day = -1;
    private final List<Doc> stops = new ArrayList<>();
    private ItemTouchHelper drag;

    public static int icon(String type) {
        for (int i = 0; i < TYPES.length; i++) if (TYPES[i].equals(type)) return ICONS[i];
        return R.drawable.ic_pin;
    }

    @Override
    protected int sceneType() {
        Doc t = doc("trip");
        return t == null ? 0 : t.integer("scene");
    }

    @Override
    protected void build() {
        trip = doc("trip");
        if (trip == null) {
            finish();
            return;
        }
        int days = Trips.days(trip);
        if (day < 0) {
            String asked = getIntent().getStringExtra("day");
            long today = java.time.temporal.ChronoUnit.DAYS.between(Trips.start(trip), java.time.LocalDate.now());
            day = asked != null ? Integer.parseInt(asked) : today > 0 && today < days ? (int) today : 0;
        }
        day = Math.min(day, days - 1);
        head("Itinerary", trip.str("name"));
        fab("Add stop", R.drawable.ic_add, () -> edit(null));
        String[] names = new String[days];
        for (int i = 0; i < days; i++) names[i] = t("Day") + " " + (i + 1);
        k.chips(names, day, i -> {
            day = i;
            refresh();
        });
        k.wide(k.label(Trips.nice(Trips.start(trip).plusDays(day)), 21, R.color.ink, R.font.display), 16);

        stops.clear();
        for (Doc s : db().inTrip("stop", trip.id)) if (s.integer("day") == day) stops.add(s);
        stops.sort((a, b) -> Double.compare(a.num("order"), b.num("order")));
        if (stops.isEmpty()) {
            k.empty(sceneType(), "A free day", "Add a stop, or let the trip planner fill the day.", "Open trip planner",
                    () -> open(PlannerActivity.class, "trip", trip.id));
            return;
        }
        RecyclerView list = new RecyclerView(this);
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setNestedScrollingEnabled(false);
        Stops adapter = new Stops();
        list.setAdapter(adapter);
        drag = new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0) {
            @Override
            public boolean onMove(@NonNull RecyclerView r, @NonNull RecyclerView.ViewHolder a, @NonNull RecyclerView.ViewHolder b) {
                int from = a.getBindingAdapterPosition(), to = b.getBindingAdapterPosition();
                if (from < 0 || to < 0) return false;
                stops.add(to, stops.remove(from));
                adapter.notifyItemMoved(from, to);
                return true;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder h, int direction) {
            }

            @Override
            public void clearView(@NonNull RecyclerView r, @NonNull RecyclerView.ViewHolder h) {
                super.clearView(r, h);
                for (int i = 0; i < stops.size(); i++) {
                    if (stops.get(i).num("order") != i) db().save(stops.get(i).set("order", i));
                }
                Cloud.sync(ItineraryActivity.this, (ok, e) -> { });
            }
        });
        drag.attachToRecyclerView(list);
        k.wide(list, 10);
        k.note("Hold a card, or drag its handle, to change the order.");
    }

    private void edit(Doc old) {
        Kit.sheet(this, old == null ? "Add stop" : "Edit stop", (s, d) -> {
            boolean fresh = old == null;
            Doc stop = fresh ? new Doc("stop") : old;
            int[] type = {0}, remind = {fresh ? 3 : 0}, on = {fresh ? day : stop.integer("day")};
            for (int i = 0; !fresh && i < TYPES.length; i++) if (TYPES[i].equals(stop.str("type"))) type[0] = i;
            for (int i = 0; !fresh && i < MINUTES.length; i++) if (stop.has("remind") && MINUTES[i] == stop.integer("remind")) remind[0] = i;
            s.chips(TYPES, type[0], i -> type[0] = i);
            TextInputEditText title = s.field("What", stop.str("title"));
            TextInputEditText place = s.field("Place", stop.str("place"));
            String[] at = {fresh ? nextTime() : Reminders.time(stop).toString()};
            Kit row = s.across(0);
            TextView[] v = new TextView[3];
            v[0] = row.chooser("Time", at[0], R.drawable.ic_clock, x -> Kit.time(this, LocalTime.parse(at[0]), now -> {
                at[0] = now;
                v[0].setText(now);
            }));
            v[1] = row.chooser("Day", t("Day") + " " + (on[0] + 1), R.drawable.ic_calendar, x -> {
                String[] names = new String[Trips.days(trip)];
                for (int i = 0; i < names.length; i++) names[i] = t("Day") + " " + (i + 1) + " · " + Trips.nice(Trips.start(trip).plusDays(i));
                Kit.choose(this, "Day", names, i -> {
                    on[0] = i;
                    v[1].setText(t("Day") + " " + (i + 1));
                });
            });
            v[2] = s.chooser("Reminder", REMIND[remind[0]], R.drawable.ic_bell, x -> Kit.choose(this, "Reminder", REMIND, i -> {
                remind[0] = i;
                v[2].setText(t(REMIND[i]));
            }));
            TextInputEditText note = s.area("Notes", stop.str("note"));
            s.button(fresh ? "Add stop" : "Save changes", R.drawable.ic_check, () -> {
                if (Kit.val(title).isEmpty() && !Kit.wrong(title, "Enter what you will do")) return;
                boolean moved = !Kit.val(place).equals(stop.str("place"));
                boolean otherDay = !fresh && on[0] != stop.integer("day");
                if (moved) {
                    stop.json.remove("lat");
                    stop.json.remove("lng");
                }
                stop.tripId = trip.id;
                if (fresh) stop.owner = com.amaannaleem.wanderleaf.data.Session.uid();
                stop.set("type", TYPES[type[0]]).set("title", Kit.val(title)).set("place", Kit.val(place)).set("time", at[0])
                        .set("day", on[0]).set("remind", MINUTES[remind[0]]).set("note", Kit.val(note));
                if (fresh || otherDay) stop.set("order", order(trip, on[0], at[0]));
                db().save(stop);
                Reminders.stop(this, trip, stop);
                if (!stop.has("lat") && !Kit.val(place).isEmpty()) locate(stop);
                day = on[0];
                d.dismiss();
                refresh();
                Cloud.sync(this, (ok, e) -> { });
            });
            if (!fresh) {
                if (stop.has("lat")) s.soft("Directions", R.drawable.ic_route, () ->
                        PlaceActivity.navigate(this, stop.num("lat"), stop.num("lng"), stop.str("title")));
                s.danger("Delete stop", R.drawable.ic_delete, () -> {
                    d.dismiss();
                    Reminders.cancel(this, stop.id);
                    db().delete(stop);
                    refresh();
                    Cloud.sync(this, (ok, e) -> { });
                });
            }
        });
    }

    private String nextTime() {
        if (stops.isEmpty()) return "09:00";
        LocalTime last = Reminders.time(stops.get(stops.size() - 1));
        return last.getHour() >= 22 ? last.toString() : last.plusHours(2).toString();
    }

    /** Places a new stop between the others by its time. */
    public static double order(Doc trip, int day, String time) {
        double before = -1, after = Double.MAX_VALUE;
        for (Doc s : com.amaannaleem.wanderleaf.data.Db.get(com.amaannaleem.wanderleaf.App.context()).inTrip("stop", trip.id)) {
            if (s.integer("day") != day) continue;
            double o = s.num("order");
            if (s.str("time").compareTo(time) <= 0) before = Math.max(before, o);
            else after = Math.min(after, o);
        }
        return after == Double.MAX_VALUE || after <= before ? before + 1 : (before + after) / 2;
    }

    private void locate(Doc stop) {
        android.content.Context app = getApplicationContext();
        String id = stop.id, place = stop.str("place");
        double lat = trip.num("lat"), lng = trip.num("lng");
        boolean known = trip.has("lat");
        Net.run(() -> TravelApi.search(place, known, lat, lng), (at, e) -> {
            com.amaannaleem.wanderleaf.data.Db db = com.amaannaleem.wanderleaf.data.Db.get(app);
            Doc now = db.find(id);
            if (e != null || at == null || now == null || !now.str("place").equals(place)) return;
            db.save(now.set("lat", at[0]).set("lng", at[1]));
        });
    }

    private class Stops extends RecyclerView.Adapter<Stops.Row> {
        class Row extends RecyclerView.ViewHolder {
            final LinearLayout box;

            Row(LinearLayout v) {
                super(v);
                box = v;
            }
        }

        @NonNull
        @Override
        public Row onCreateViewHolder(@NonNull ViewGroup p, int type) {
            LinearLayout l = new LinearLayout(p.getContext());
            l.setOrientation(LinearLayout.VERTICAL);
            l.setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
            return new Row(l);
        }

        @SuppressLint("ClickableViewAccessibility")
        @Override
        public void onBindViewHolder(@NonNull Row h, int at) {
            Doc s = stops.get(at);
            Kit q = new Kit(h.box).clear();
            Kit row = q.across(5);
            LinearLayout left = new LinearLayout(q.c);
            left.setOrientation(LinearLayout.VERTICAL);
            TextView time = q.label(Reminders.time(s).toString(), 14, R.color.leaf, R.font.body_bold);
            left.addView(time);
            row.add(left, 52, -2, 0);
            MaterialCardView m = q.cardView(R.color.surface);
            LinearLayout in = new LinearLayout(q.c);
            in.setOrientation(LinearLayout.VERTICAL);
            in.setPadding(q.dp(14), q.dp(6), q.dp(4), q.dp(6));
            m.addView(in);
            ImageView handle = q.iconButton(R.drawable.ic_drag, "Move", R.color.ink_soft, () -> { });
            handle.setOnTouchListener((v, e) -> {
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) drag.startDrag(h);
                return false;
            });
            String detail = s.str("place");
            if (!s.str("note").isEmpty()) detail += (detail.isEmpty() ? "" : "\n") + s.str("note");
            View line = new Kit(in).item(icon(s.str("type")), s.str("title"), detail, handle, null);
            line.setPadding(0, q.dp(4), 0, q.dp(4));
            m.setOnClickListener(v -> edit(s));
            row.share(m, 0);
        }

        @Override
        public int getItemCount() {
            return stops.size();
        }
    }
}
