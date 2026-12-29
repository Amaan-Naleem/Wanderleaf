package com.amaannaleem.wanderleaf.ui.account;

import com.amaannaleem.wanderleaf.R;
import com.amaannaleem.wanderleaf.ui.kit.Kit;
import com.amaannaleem.wanderleaf.ui.kit.Scenery;
import com.amaannaleem.wanderleaf.ui.kit.ScreenActivity;

/** The premium plan page. Nothing is sold yet: payments need Google Play Billing and a Play Console account. */
public class PremiumActivity extends ScreenActivity {
    @Override
    protected int sceneType() {
        return Scenery.MOUNTAINS;
    }

    @Override
    protected void build() {
        head("Premium", "Free for everyone during launch");
        Kit c = k.card(R.color.sun_soft, null);
        c.wide(c.label("Everything is unlocked", 24, R.color.ink, R.font.display), 2);
        c.text("There is nothing to pay. These features may become part of a Premium plan later:");
        Kit l = k.card();
        l.item(R.drawable.ic_spark, "AI trip planner", "Plans written around your style", null, null);
        l.item(R.drawable.ic_download, "Offline maps", "Whole countries without a signal", null, null);
        l.item(R.drawable.ic_split, "Bill splitting", "Settle up in a few payments", null, null);
        l.item(R.drawable.ic_live, "Live location", "Keep the group together", null, null);
        k.button("Continue for free", R.drawable.ic_check, this::finish);
    }
}
