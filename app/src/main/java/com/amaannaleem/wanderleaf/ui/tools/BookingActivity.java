package com.amaannaleem.wanderleaf.ui.tools;

import android.text.InputType;
import android.widget.TextView;

import com.amaannaleem.wanderleaf.R;
import com.amaannaleem.wanderleaf.data.Doc;
import com.amaannaleem.wanderleaf.data.Net;
import com.amaannaleem.wanderleaf.data.Trips;
import com.amaannaleem.wanderleaf.ui.kit.Kit;
import com.amaannaleem.wanderleaf.ui.kit.Scenery;
import com.amaannaleem.wanderleaf.ui.kit.ScreenActivity;
import com.amaannaleem.wanderleaf.ui.place.PlaceActivity;
import com.google.android.material.textfield.TextInputEditText;

import java.time.LocalDate;

/** Opens hotel and flight searches with the trip already filled in. Booking and payment happen on those sites. */
public class BookingActivity extends ScreenActivity {
    private LocalDate in, out;

    @Override
    protected boolean once() {
        return true;
    }

    @Override
    protected int sceneType() {
        return Scenery.BEACH;
    }

    @Override
    protected void build() {
        Doc t = doc("trip");
        if (t == null) for (Doc x : Trips.mine()) if (t == null && Trips.when(x) > 0) t = x;
        head("Hotels and flights", t == null ? "Search the big travel sites" : t.str("name"));
        LocalDate today = LocalDate.now();
        in = t == null || Trips.start(t).isBefore(today) ? today.plusDays(1) : Trips.start(t);
        out = t == null || !Trips.end(t).isAfter(in) ? in.plusDays(1) : Trips.end(t);
        TextInputEditText to = k.field("Where to", t == null ? "" : t.str("place"));
        TextInputEditText from = k.field("Flying from", "Colombo");
        TextView[] v = new TextView[2];
        Kit row = k.across(12);
        v[0] = row.chooser("From", Trips.nice(in), R.drawable.ic_calendar, x -> Kit.date(this, in, today, d -> {
            in = d;
            if (!out.isAfter(in)) out = in.plusDays(1);
            v[0].setText(Trips.nice(in));
            v[1].setText(Trips.nice(out));
        }));
        v[1] = row.chooser("To", Trips.nice(out), R.drawable.ic_calendar, x -> Kit.date(this, out, in.plusDays(1), d -> {
            out = d;
            v[1].setText(Trips.nice(out));
        }));
        TextInputEditText guests = k.field("Guests", "2", InputType.TYPE_CLASS_NUMBER);
        k.button("Find hotels", R.drawable.ic_hotel, () -> {
            if (Kit.val(to).isEmpty() && !Kit.wrong(to, "Enter a destination")) return;
            int n = (int) Math.max(1, Math.min(30, Kit.amount(guests)));
            PlaceActivity.web(this, "https://www.booking.com/searchresults.html?ss=" + Net.enc(Kit.val(to)) + "&checkin=" + in
                    + "&checkout=" + out + "&group_adults=" + n + "&no_rooms=1");
        });
        k.button("Find flights", R.drawable.ic_flight, () -> {
            if (Kit.val(to).isEmpty() && !Kit.wrong(to, "Enter a destination")) return;
            if (Kit.val(from).isEmpty() && !Kit.wrong(from, "Enter where you fly from")) return;
            PlaceActivity.web(this, "https://www.google.com/travel/flights?q=" + Net.enc("Flights from " + Kit.val(from) + " to "
                    + Kit.val(to) + " on " + in + " through " + out));
        });
        k.note("Opens Booking.com or Google Flights. Wanderleaf does not take payments. Save your booking under Documents afterwards.");
    }
}
