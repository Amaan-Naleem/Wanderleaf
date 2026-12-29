package com.amaannaleem.wanderleaf.ui;

import com.amaannaleem.wanderleaf.R;
import com.amaannaleem.wanderleaf.data.Cloud;
import com.amaannaleem.wanderleaf.data.Doc;
import com.amaannaleem.wanderleaf.data.Net;
import com.amaannaleem.wanderleaf.data.Trips;
import com.amaannaleem.wanderleaf.ui.kit.Kit;
import com.amaannaleem.wanderleaf.ui.kit.Scenery;
import com.amaannaleem.wanderleaf.ui.kit.ScreenTab;
import com.amaannaleem.wanderleaf.ui.trip.TripCards;
import com.amaannaleem.wanderleaf.ui.trip.TripDetailActivity;
import com.amaannaleem.wanderleaf.ui.trip.TripEditActivity;
import com.google.android.material.textfield.TextInputEditText;

import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class TripsTab extends ScreenTab {
    private int filter;

    @Override
    protected int sceneType() {
        return Scenery.LAKE;
    }

    @Override
    protected void build() {
        List<Doc> all = Trips.mine();
        head("Your trips", all.size() == 1 ? "1 trip" : all.size() + " trips");
        fab("New trip", R.drawable.ic_add, () -> host().open(TripEditActivity.class));
        k.chips(new String[]{"Upcoming", "Ongoing", "Past"}, filter, i -> {
            filter = i;
            refresh();
        });
        int want = filter == 0 ? 1 : filter == 1 ? 0 : -1, n = 0;
        if (want < 0) Collections.reverse(all);
        for (Doc x : all) {
            if (Trips.when(x) != want) continue;
            n++;
            k.wide(TripCards.make(k, x, 190, () -> host().open(TripDetailActivity.class, "trip", x.id)), 14);
        }
        if (n == 0) {
            k.empty(filter == 0 ? Scenery.MOUNTAINS : filter == 1 ? Scenery.BEACH : Scenery.DESERT,
                    filter == 0 ? "No upcoming trips" : filter == 1 ? "No trip right now" : "No past trips yet",
                    filter == 2 ? "Finished trips stay here with their photos and spending." : "A new journey starts with one tap.",
                    filter == 2 ? null : "Plan a trip", () -> host().open(TripEditActivity.class));
        }
        k.soft("Join a friend's trip", R.drawable.ic_invite, this::join);
    }

    private void join() {
        Kit.sheet(requireContext(), "Join a trip", (s, d) -> {
            if (!Cloud.ready()) {
                s.note("Joining a trip needs online accounts. It starts working after you connect Firebase.");
                s.button("OK", 0, d::dismiss);
                return;
            }
            s.note("Ask your friend for the invite code of the trip.");
            TextInputEditText code = s.field("Invite code", "");
            s.button("Join trip", R.drawable.ic_check, () -> {
                String c = Kit.val(code).toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
                if (c.length() != 10 && !Kit.wrong(code, "The code has 10 letters and numbers")) return;
                Net.run(() -> Cloud.join(requireContext().getApplicationContext(), c), (id, e) -> {
                    if (!isAdded()) return;
                    if (e != null) {
                        Kit.wrong(code, Kit.reason(e));
                        return;
                    }
                    d.dismiss();
                    host().open(TripDetailActivity.class, "trip", id);
                });
            });
        });
    }
}
