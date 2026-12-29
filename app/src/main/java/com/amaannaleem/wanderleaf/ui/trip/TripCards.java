package com.amaannaleem.wanderleaf.ui.trip;

import static com.amaannaleem.wanderleaf.ui.kit.I18n.t;

import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.amaannaleem.wanderleaf.R;
import com.amaannaleem.wanderleaf.data.Doc;
import com.amaannaleem.wanderleaf.data.Media;
import com.amaannaleem.wanderleaf.data.Trips;
import com.amaannaleem.wanderleaf.ui.kit.Kit;
import com.amaannaleem.wanderleaf.ui.kit.SceneView;
import com.google.android.material.card.MaterialCardView;

/** A trip shown as a picture card. */
public final class TripCards {
    private TripCards() {
    }

    public static MaterialCardView make(Kit k, Doc trip, int height, Runnable go) {
        MaterialCardView m = k.cardView(R.color.surface);
        m.setRadius(k.dp(26));
        FrameLayout f = new FrameLayout(k.c);
        f.addView(cover(k, trip), new FrameLayout.LayoutParams(-1, k.dp(height)));
        View shade = new View(k.c);
        shade.setBackgroundResource(R.drawable.scrim);
        f.addView(shade, new FrameLayout.LayoutParams(-1, k.dp(height)));

        TextView when = k.pill(Trips.status(trip), Trips.when(trip) == 0 ? R.color.on_leaf : R.color.ink,
                Trips.when(trip) == 0 ? R.color.leaf : R.color.surface);
        FrameLayout.LayoutParams wp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
        wp.setMargins(k.dp(16), k.dp(16), k.dp(16), 0);
        f.addView(when, wp);

        LinearLayout words = new LinearLayout(k.c);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setPadding(k.dp(18), 0, k.dp(18), k.dp(16));
        TextView name = k.label("", height > 180 ? 25 : 21, R.color.ink, R.font.display);
        name.setText(trip.str("name"));
        name.setTextColor(0xFFFFFFFF);
        words.addView(Kit.oneLine(name));
        TextView line = k.label("", 14, R.color.ink, R.font.body);
        line.setText(trip.str("place") + "  ·  " + Trips.range(trip));
        line.setTextColor(0xF2FFFFFF);
        words.addView(Kit.oneLine(line));
        f.addView(words, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        m.addView(f);
        m.setContentDescription(trip.str("name") + ", " + trip.str("place") + ", " + t(Trips.status(trip)));
        Kit.tap(m, go);
        return m;
    }

    public static View cover(Kit k, Doc trip) {
        String photo = trip.str("cover");
        if (!photo.isEmpty() && Media.file(k.c, photo).exists()) {
            ImageView v = new ImageView(k.c);
            v.setScaleType(ImageView.ScaleType.CENTER_CROP);
            Media.show(v, photo, 1100);
            return v;
        }
        return new SceneView(k.c).scene(trip.integer("scene"), trip.id.hashCode() & 0xFF, false);
    }
}
