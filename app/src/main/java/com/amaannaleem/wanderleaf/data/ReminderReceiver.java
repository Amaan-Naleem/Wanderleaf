package com.amaannaleem.wanderleaf.data;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class ReminderReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        Doc d = Db.get(c).find(i.getStringExtra("id"));
        if (d == null || !Session.signedIn()) return;
        if (d.kind.equals("trip")) {
            Notify.show(c, "r_" + d.id, d.str("name") + " starts tomorrow",
                    "Check your packing list and keep your tickets ready.", "reminder", d.id);
        } else {
            String where = d.str("place");
            Notify.show(c, "r_" + d.id, d.str("title") + " at " + d.str("time"), where, "reminder", d.tripId);
        }
    }
}
