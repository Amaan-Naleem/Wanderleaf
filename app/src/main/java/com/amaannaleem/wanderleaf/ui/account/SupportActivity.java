package com.amaannaleem.wanderleaf.ui.account;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.widget.TextView;

import com.amaannaleem.wanderleaf.R;
import com.amaannaleem.wanderleaf.data.Cloud;
import com.amaannaleem.wanderleaf.data.Doc;
import com.amaannaleem.wanderleaf.data.Session;
import com.amaannaleem.wanderleaf.ui.kit.Kit;
import com.amaannaleem.wanderleaf.ui.kit.Scenery;
import com.amaannaleem.wanderleaf.ui.kit.ScreenActivity;
import com.google.android.material.textfield.TextInputEditText;

public class SupportActivity extends ScreenActivity {
    private static final String[][] FAQ = {
            {"Does the app work without internet?", "Yes. Trips, budgets, packing lists, journal and documents are on your phone. For maps, download your country under Offline maps first."},
            {"How do I invite a friend?", "Open the trip, tap Travellers, then Share invite. Your friend enters the code under Trips."},
            {"How is a bill split?", "Each expense is shared equally between the people you tick. Settle up shows who pays whom."},
            {"I forgot my document PIN", "It cannot be recovered. You can make a new PIN, but the saved documents are deleted."},
            {"Why did a reminder come a little late?", "Phones delay alarms to save battery. Allow Wanderleaf to run in the background in your phone's battery settings."},
            {"How do I move to a new phone?", "Log in with the same account, or save a backup in Settings and restore it on the new phone. Trip photos come with your account. Documents need to be moved by hand."}};

    @Override
    protected int sceneType() {
        return Scenery.LAKE;
    }

    @Override
    protected boolean once() {
        return true;
    }

    @Override
    protected void build() {
        head("Help and support", "How can we help?");
        k.section("Common questions");
        for (String[] q : FAQ) {
            TextView[] answer = new TextView[1];
            Kit c = k.card(R.color.surface, () -> Kit.gone(answer[0], answer[0].getVisibility() == android.view.View.VISIBLE));
            c.wide(c.label(q[0], 15.5f, R.color.ink, R.font.body_bold), 2);
            answer[0] = c.note(q[1]);
            Kit.gone(answer[0], true);
        }
        k.section("Contact us");
        Kit c = k.card();
        c.item(R.drawable.ic_mail, "Send an email", getString(R.string.support_email), null, () -> mail("Wanderleaf question", ""));
        c.item(R.drawable.ic_bug, "Report a problem", "Tell us what went wrong", null, this::report);
    }

    private void mail(String subject, String text) {
        try {
            startActivity(new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + getString(R.string.support_email)))
                    .putExtra(Intent.EXTRA_SUBJECT, subject).putExtra(Intent.EXTRA_TEXT, text));
        } catch (ActivityNotFoundException e) {
            Kit.toast(this, "No email app is set up on this phone");
        }
    }

    private void report() {
        Kit.sheet(this, "Report a problem", (s, d) -> {
            TextInputEditText what = s.area("What happened?", "");
            s.button(Cloud.ready() ? "Send report" : "Send by email", R.drawable.ic_check, () -> {
                if (Kit.val(what).length() < 5 && !Kit.wrong(what, "Describe the problem")) return;
                String phone = Build.MANUFACTURER + " " + Build.MODEL + ", Android " + Build.VERSION.RELEASE;
                Doc r = new Doc("report");
                r.owner = Session.uid();
                db().save(r.set("text", Kit.val(what)).set("by", Session.name()).set("phone", phone).set("status", "open"));
                d.dismiss();
                if (Cloud.ready()) {
                    Cloud.sync(this, (ok, e) -> Kit.toast(this, e == null ? "Thank you, the report was sent" : "Saved. It is sent when you are online."));
                } else {
                    mail("Wanderleaf problem", Kit.val(what) + "\n\n" + phone);
                }
            });
            s.note("Your phone model and Android version are included.");
        });
    }
}
