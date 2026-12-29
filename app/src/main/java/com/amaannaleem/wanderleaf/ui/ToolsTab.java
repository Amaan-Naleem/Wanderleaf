package com.amaannaleem.wanderleaf.ui;

import android.widget.LinearLayout;

import com.amaannaleem.wanderleaf.R;
import com.amaannaleem.wanderleaf.ui.kit.Kit;
import com.amaannaleem.wanderleaf.ui.kit.Scenery;
import com.amaannaleem.wanderleaf.ui.kit.ScreenTab;
import com.amaannaleem.wanderleaf.ui.place.MemoryMapActivity;
import com.amaannaleem.wanderleaf.ui.place.OfflineMapsActivity;
import com.amaannaleem.wanderleaf.ui.place.SavedPlacesActivity;
import com.amaannaleem.wanderleaf.ui.tools.BookingActivity;
import com.amaannaleem.wanderleaf.ui.tools.CurrencyActivity;
import com.amaannaleem.wanderleaf.ui.tools.DocumentsActivity;
import com.amaannaleem.wanderleaf.ui.tools.SafetyActivity;
import com.amaannaleem.wanderleaf.ui.tools.TranslatorActivity;
import com.amaannaleem.wanderleaf.ui.tools.WeatherActivity;
import com.google.android.material.card.MaterialCardView;

public class ToolsTab extends ScreenTab {
    @Override
    protected int sceneType() {
        return Scenery.HILLS;
    }

    @Override
    protected void build() {
        head("Travel tools", "Everything you reach for on the road");
        Kit sos = k.card(R.color.berry_soft, () -> host().open(SafetyActivity.class));
        sos.item(R.drawable.ic_sos, "Safety", "SOS, emergency numbers and live location", null,
                () -> host().open(SafetyActivity.class));
        pair(R.drawable.ic_weather, "Weather", "7-day forecast", WeatherActivity.class,
                R.drawable.ic_translate, "Translator", "Works offline", TranslatorActivity.class);
        pair(R.drawable.ic_currency, "Currency", "Live rates", CurrencyActivity.class,
                R.drawable.ic_passport, "Documents", "Locked and private", DocumentsActivity.class);
        pair(R.drawable.ic_download, "Offline maps", "No signal needed", OfflineMapsActivity.class,
                R.drawable.ic_bookmark, "Saved places", "Your favourites", SavedPlacesActivity.class);
        Kit b = k.card();
        b.item(R.drawable.ic_map, "Memory map", "Photos and notes from places you visited", null,
                () -> host().open(MemoryMapActivity.class));
        b.item(R.drawable.ic_flight, "Hotels and flights", "Search with your trip dates filled in", null,
                () -> host().open(BookingActivity.class));
    }

    private void pair(int i1, String t1, String s1, Class<?> c1, int i2, String t2, String s2, Class<?> c2) {
        Kit r = k.across(12);
        r.share(tile(i1, t1, s1, c1), 12);
        r.share(tile(i2, t2, s2, c2), 0);
    }

    private MaterialCardView tile(int icon, String title, String text, Class<?> screen) {
        MaterialCardView m = k.cardView(R.color.surface);
        LinearLayout l = new LinearLayout(k.c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(k.dp(16), k.dp(18), k.dp(16), k.dp(18));
        l.setMinimumHeight(k.dp(146));
        l.addView(k.badge(icon, R.color.leaf, R.color.leaf_soft, 46));
        android.widget.TextView a = k.label(title, 16, R.color.ink, R.font.body_bold);
        a.setPadding(0, k.dp(14), 0, k.dp(1));
        l.addView(a);
        l.addView(k.label(text, 13.5f, R.color.ink_soft, R.font.body));
        m.addView(l);
        Kit.tap(m, () -> host().open(screen));
        return m;
    }
}