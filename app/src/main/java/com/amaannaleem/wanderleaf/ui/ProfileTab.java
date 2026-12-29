package com.amaannaleem.wanderleaf.ui;

import android.view.Gravity;
import android.view.ViewOutlineProvider;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.amaannaleem.wanderleaf.R;
import com.amaannaleem.wanderleaf.data.Cloud;
import com.amaannaleem.wanderleaf.data.Doc;
import com.amaannaleem.wanderleaf.data.Media;
import com.amaannaleem.wanderleaf.data.Prefs;
import com.amaannaleem.wanderleaf.data.Session;
import com.amaannaleem.wanderleaf.data.Trips;
import com.amaannaleem.wanderleaf.ui.account.AdminActivity;
import com.amaannaleem.wanderleaf.ui.account.NotificationsActivity;
import com.amaannaleem.wanderleaf.ui.account.PremiumActivity;
import com.amaannaleem.wanderleaf.ui.account.ProfileEditActivity;
import com.amaannaleem.wanderleaf.ui.account.SettingsActivity;
import com.amaannaleem.wanderleaf.ui.account.SupportActivity;
import com.amaannaleem.wanderleaf.ui.kit.Kit;
import com.amaannaleem.wanderleaf.ui.kit.Scenery;
import com.amaannaleem.wanderleaf.ui.kit.ScreenTab;

import java.util.HashSet;
import java.util.Set;

public class ProfileTab extends ScreenTab {
    @Override
    protected int sceneType() {
        return Scenery.BEACH;
    }

    @Override
    protected void build() {
        Doc me = Session.user();
        if (me == null) return;
        title.setText(Session.name());
        sub.setText(me.str("email"));

        Kit top = k.across(4);
        ImageView photo = new ImageView(k.c);
        photo.setBackground(k.shape(R.color.leaf_soft, 40));
        photo.setOutlineProvider(ViewOutlineProvider.BACKGROUND);
        photo.setClipToOutline(true);
        photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        photo.setContentDescription(I18nText("Edit profile"));
        if (!me.str("photo").isEmpty() && Media.file(k.c, me.str("photo")).exists()) {
            Media.show(photo, me.str("photo"), 300);
        } else {
            photo.setImageResource(R.drawable.ic_person);
            photo.setImageTintList(android.content.res.ColorStateList.valueOf(k.color(R.color.leaf)));
            photo.setPadding(k.dp(18), k.dp(18), k.dp(18), k.dp(18));
        }
        Kit.tap(photo, () -> host().open(ProfileEditActivity.class));
        top.add(photo, 80, 80, 14);
        int days = 0, done = 0;
        Set<String> countries = new HashSet<>();
        for (Doc x : Trips.mine()) {
            if (Trips.when(x) > 0) continue;
            done++;
            days += Trips.days(x);
            if (!x.str("country").isEmpty()) countries.add(x.str("country"));
        }
        stat(top, "" + done, "Trips");
        stat(top, "" + days, "Days");
        stat(top, "" + countries.size(), "Countries");

        Kit a = k.card();
        a.item(R.drawable.ic_edit, "Edit profile", "", null, () -> host().open(ProfileEditActivity.class));
        a.item(R.drawable.ic_bell, "Notifications", "", null, () -> host().open(NotificationsActivity.class));
        a.item(R.drawable.ic_settings, "Settings", "Theme, language, currency and backup", null,
                () -> host().open(SettingsActivity.class));
        if (Session.admin()) {
            a.item(R.drawable.ic_admin, "Admin panel", "Users, places, reviews and reports", null,
                    () -> host().open(AdminActivity.class));
        }
        Kit b = k.card();
        b.item(R.drawable.ic_premium, "Premium", "", null, () -> host().open(PremiumActivity.class));
        b.item(R.drawable.ic_help, "Help and support", "", null, () -> host().open(SupportActivity.class));

        Kit s = k.card(R.color.surface_soft, null);
        if (Cloud.ready()) {
            long last = Prefs.num("sync_last");
            int waiting = db().dirty().size();
            s.item(R.drawable.ic_sync, "Sync now", last == 0 ? "Not synced yet" : waiting > 0 ? waiting + " changes waiting"
                    : "Up to date", null, () -> Cloud.sync(requireContext(), (ok, e) -> {
                if (!isAdded()) return;
                Kit.toast(requireContext(), e == null ? "Everything is synced" : Kit.reason(e));
                refresh();
            }));
        } else {
            s.item(R.drawable.ic_offline, "Saved on this phone", "Connect Firebase to sync between phones", null, null);
        }
        TextView credit = k.wide(k.label("", 14, R.color.ink_soft, R.font.body), 26);
        credit.setText(R.string.credit);
        credit.setGravity(Gravity.CENTER);
        ((android.widget.LinearLayout.LayoutParams) credit.getLayoutParams()).bottomMargin = -k.dp(64); // sits at the very bottom
    }

    private static String I18nText(String s) {
        return com.amaannaleem.wanderleaf.ui.kit.I18n.t(s);
    }

    private void stat(Kit row, String number, String name) {
        LinearLayout l = new LinearLayout(row.c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER);
        l.addView(k.label(number, 26, R.color.ink, R.font.display));
        l.addView(k.label(name, 13, R.color.ink_soft, R.font.body));
        row.share(l, 0);
    }
}