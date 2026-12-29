package com.amaannaleem.wanderleaf.ui.trip;

import android.content.Intent;
import android.view.Gravity;
import android.widget.TextView;

import com.amaannaleem.wanderleaf.R;
import com.amaannaleem.wanderleaf.data.Cloud;
import com.amaannaleem.wanderleaf.data.Doc;
import com.amaannaleem.wanderleaf.data.Session;
import com.amaannaleem.wanderleaf.data.Trips;
import com.amaannaleem.wanderleaf.ui.kit.Kit;
import com.amaannaleem.wanderleaf.ui.kit.Scenery;
import com.amaannaleem.wanderleaf.ui.kit.ScreenActivity;
import com.google.android.material.textfield.TextInputEditText;

/** The people in a trip, and the invite code for friends. */
public class InviteActivity extends ScreenActivity {
    @Override
    protected int sceneType() {
        return Scenery.LAKE;
    }

    @Override
    protected void build() {
        Doc t = doc("trip");
        if (t == null) {
            finish();
            return;
        }
        head("Travellers", "Good company makes the road shorter");
        Kit list = k.card();
        for (Doc m : db().inTrip("member", t.id)) {
            boolean me = m.str("uid").equals(Session.uid());
            boolean plain = m.str("uid").isEmpty();
            list.item(R.drawable.ic_person, m.str("name"), me ? "You" : plain ? "Added by name" : "Joined with the app",
                    plain ? list.iconButton(R.drawable.ic_close, "Remove", R.color.ink_soft, () ->
                            Kit.ask(this, "Remove " + m.str("name") + "?", "Bills already split with this person stay as they are.",
                                    "Remove", () -> {
                                        db().delete(m);
                                        refresh();
                                    })) : null, null);
        }
        k.soft("Add someone by name", R.drawable.ic_invite, () -> Kit.sheet(this, "Add a traveller", (s, d) -> {
            s.note("For splitting bills with someone who does not use the app.");
            TextInputEditText n = s.field("Name", "");
            s.button("Add", R.drawable.ic_add, () -> {
                String name = Kit.val(n);
                if (name.isEmpty() && !Kit.wrong(n, "Enter a name")) return;
                if (Trips.people(t).contains(name) && !Kit.wrong(n, "This name is already in the trip")) return;
                Trips.addMember(t, "", name);
                d.dismiss();
                refresh();
            });
        }));

        k.section("Invite friends");
        if (!Cloud.ready()) {
            k.note("Inviting friends to plan together starts working after you connect Firebase.");
            return;
        }
        Kit c = k.card(R.color.leaf_soft, null);
        c.note("Invite code").setGravity(Gravity.CENTER);
        TextView code = c.wide(c.label("", 30, R.color.ink, R.font.display), 2);
        code.setText(t.str("code"));
        code.setGravity(Gravity.CENTER);
        code.setTextIsSelectable(true);
        c.button("Share invite", R.drawable.ic_share, () -> Cloud.sync(this, (ok, e) -> {
            if (gone()) return;
            if (e != null) {
                Kit.toast(this, Kit.reason(e));
                return;
            }
            startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, "Join my trip \"" + t.str("name") + "\" on Wanderleaf. Open Trips, tap "
                            + "\"Join a friend's trip\" and enter this code: " + t.str("code")), null));
        }));
        k.note("Anyone with this code can see and edit the trip, so share it only with people you trust.");
    }
}
