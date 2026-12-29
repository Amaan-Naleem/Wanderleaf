package com.amaannaleem.wanderleaf.ui.account;

import android.text.format.DateUtils;
import android.view.View;

import com.amaannaleem.wanderleaf.R;
import com.amaannaleem.wanderleaf.data.Doc;
import com.amaannaleem.wanderleaf.data.Session;
import com.amaannaleem.wanderleaf.ui.AuthActivity;
import com.amaannaleem.wanderleaf.ui.kit.Kit;
import com.amaannaleem.wanderleaf.ui.kit.Scenery;
import com.amaannaleem.wanderleaf.ui.kit.ScreenActivity;
import com.amaannaleem.wanderleaf.ui.trip.ChatActivity;
import com.amaannaleem.wanderleaf.ui.trip.ExpensesActivity;
import com.amaannaleem.wanderleaf.ui.trip.TripDetailActivity;

import java.util.List;

/** Trip reminders, budget alerts, friends who joined, and news from the admin. */
public class NotificationsActivity extends ScreenActivity {
    @Override
    protected int sceneType() {
        return Scenery.MOUNTAINS;
    }

    @Override
    protected void build() {
        if (!Session.signedIn()) {
            open(AuthActivity.class);
            finish();
            return;
        }
        head("Notifications", "What is new on your trips");
        List<Doc> all = db().owned("note", Session.uid());
        all.sort((a, b) -> Long.compare(b.time("time"), a.time("time")));
        if (all.isEmpty()) {
            k.empty(Scenery.MOUNTAINS, "All quiet", "Reminders, budget alerts and friend updates appear here.", null, null);
            return;
        }
        k.section("Latest", "Clear all", () -> Kit.ask(this, "Clear all notifications?", "", "Clear", () -> {
            for (Doc n : all) db().erase("id=?", n.id);
            refresh();
        }));
        Kit c = k.card();
        for (Doc n : all) {
            String type = n.str("type"), trip = n.str("trip");
            int icon = type.equals("budget") ? R.drawable.ic_wallet : type.equals("invite") || type.equals("chat") ? R.drawable.ic_group
                    : type.equals("reminder") ? R.drawable.ic_clock : R.drawable.ic_bell;
            View dot = new View(this);
            dot.setBackground(c.shape(R.color.sun, 5));
            dot.setLayoutParams(new android.widget.LinearLayout.LayoutParams(k.dp(10), k.dp(10)));
            Kit.gone(dot, n.bool("read"));
            c.item(icon, n.str("title"), n.str("text") + "\n" + DateUtils.getRelativeTimeSpanString(n.time("time")), dot, () -> {
                if (!trip.isEmpty() && db().find(trip) != null) {
                    open(type.equals("budget") ? ExpensesActivity.class : type.equals("chat") ? ChatActivity.class : TripDetailActivity.class, "trip", trip);
                }
            });
            if (!n.bool("read")) db().save(n.set("read", true));
        }
    }
}
