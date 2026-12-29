package com.amaannaleem.wanderleaf.ui.trip;

import android.content.Intent;

import com.amaannaleem.wanderleaf.R;
import com.amaannaleem.wanderleaf.data.Cloud;
import com.amaannaleem.wanderleaf.data.Doc;
import com.amaannaleem.wanderleaf.data.Net;
import com.amaannaleem.wanderleaf.data.Session;
import com.amaannaleem.wanderleaf.data.Trips;
import com.amaannaleem.wanderleaf.ui.MainActivity;
import com.amaannaleem.wanderleaf.ui.kit.Kit;
import com.amaannaleem.wanderleaf.ui.kit.ScreenActivity;
import com.amaannaleem.wanderleaf.ui.place.TripMapActivity;
import com.amaannaleem.wanderleaf.ui.tools.BookingActivity;
import com.amaannaleem.wanderleaf.ui.tools.DocumentsActivity;
import com.amaannaleem.wanderleaf.ui.tools.WeatherActivity;

import java.util.List;

/** One trip and the way into all its parts. */
public class TripDetailActivity extends ScreenActivity {
    @Override
    protected int sceneType() {
        Doc t = doc("trip");
        return t == null ? 0 : t.integer("scene");
    }

    @Override
    protected void build() {
        Doc t = doc("trip");
        if (t == null) {
            finish();
            return;
        }
        String id = t.id;
        title.setText(t.str("name"));
        sub.setText(t.str("place") + "\n" + Trips.range(t));

        Kit pills = k.sideways(2);
        pills.add(k.pill(Trips.status(t), R.color.ink, R.color.leaf_soft), -2, -2, 8);
        List<String> people = Trips.people(t);
        pills.add(k.pill(people.size() == 1 ? "1 traveller" : people.size() + " travellers", R.color.ink, R.color.surface_soft), -2, -2, 8);

        int stops = db().inTrip("stop", id).size();
        Kit plan = k.card();
        plan.item(R.drawable.ic_calendar, "Itinerary", stops == 0 ? "Plan each day" : stops + " stops in " + Trips.days(t) + " days",
                null, () -> open(ItineraryActivity.class, "trip", id));
        plan.item(R.drawable.ic_map, "Trip map", "Your stops, route and friends", null,
                () -> open(TripMapActivity.class, "trip", id));
        plan.item(R.drawable.ic_spark, "Trip planner", "Fill the days with one tap", null,
                () -> open(PlannerActivity.class, "trip", id));

        double spent = Trips.spent(t), budget = t.num("budget");
        Kit money = k.card(R.color.surface, () -> open(ExpensesActivity.class, "trip", id));
        money.item(R.drawable.ic_wallet, "Budget", budget > 0 ? Trips.money(spent, t.str("currency")) + " of "
                        + Trips.money(budget, t.str("currency")) : Trips.money(spent, t.str("currency")) + " spent", null,
                () -> open(ExpensesActivity.class, "trip", id));
        if (budget > 0) money.bar((float) (spent / budget), spent > budget ? R.color.berry : spent > budget * 0.8 ? R.color.sun : R.color.leaf);

        int packed = 0;
        List<Doc> items = db().inTrip("packing", id);
        for (Doc p : items) if (p.bool("done")) packed++;
        Kit more = k.card();
        more.item(R.drawable.ic_checklist, "Packing list", items.isEmpty() ? "Start your list" : packed + " of " + items.size() + " packed",
                null, () -> open(PackingActivity.class, "trip", id));
        more.item(R.drawable.ic_ticket, "Tickets and documents", "Locked on this phone", null,
                () -> open(DocumentsActivity.class, "trip", id));
        more.item(R.drawable.ic_weather, "Weather", "", null, () -> open(WeatherActivity.class, "trip", id));
        more.item(R.drawable.ic_flight, "Hotels and flights", "", null, () -> open(BookingActivity.class, "trip", id));

        Kit social = k.card();
        social.item(R.drawable.ic_group, "Travellers", String.join(", ", people), null, () -> open(InviteActivity.class, "trip", id));
        social.item(R.drawable.ic_mail, "Group chat", "Talk about the plan", null, () -> open(ChatActivity.class, "trip", id));
        social.item(R.drawable.ic_photo, "Memories", "Photos and journal", null, () -> open(MemoriesActivity.class, "trip", id));

        boolean mine = t.owner.equals(Session.uid());
        k.soft("Export as PDF", R.drawable.ic_doc, () -> Kit.choose(this, "Export as PDF",
                new String[]{"Itinerary only", "Itinerary and budget"}, i -> pdf(t, i == 1)));
        k.soft("Edit trip", R.drawable.ic_edit, () -> open(TripEditActivity.class, "trip", id));
        k.danger(mine ? "Delete trip" : "Leave trip", R.drawable.ic_delete, () -> {
            if (mine) {
                Kit.ask(this, "Delete this trip?", "Its plan, spending, photos and documents are deleted too. This cannot be undone.",
                        "Delete", () -> {
                            Trips.delete(this, t);
                            Cloud.sync(this, (ok, e) -> { });
                            home();
                        });
            } else {
                Kit.ask(this, "Leave this trip?", "It disappears from your phone. The others keep it.", "Leave", () ->
                        Net.run(() -> {
                            Cloud.leave(getApplicationContext(), t);
                            return true;
                        }, (ok, e) -> {
                            if (e != null) Kit.toast(this, Kit.reason(e));
                            else home();
                        }));
            }
        });
    }

    private void pdf(Doc t, boolean budget) {
        Kit.toast(this, "Creating the PDF...");
        Net.run(() -> TripPdf.make(getApplicationContext(), t, budget), (file, e) -> {
            if (gone()) return;
            if (e != null) {
                Kit.toast(this, Kit.reason(e));
                return;
            }
            android.net.Uri uri = androidx.core.content.FileProvider.getUriForFile(this, getPackageName() + ".files", file);
            Intent i = new Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, uri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            i.setClipData(android.content.ClipData.newRawUri("", uri));
            startActivity(Intent.createChooser(i, null));
        });
    }

    private void home() {
        startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));
        finish();
    }
}
