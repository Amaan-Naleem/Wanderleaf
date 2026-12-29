package com.amaannaleem.wanderleaf.ui.place;

import android.app.Application;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

import androidx.core.content.ContextCompat;

import com.amaannaleem.wanderleaf.R;
import com.amaannaleem.wanderleaf.data.Categories;
import com.amaannaleem.wanderleaf.data.Net;
import com.amaannaleem.wanderleaf.data.Prefs;
import com.amaannaleem.wanderleaf.data.TravelApi;
import com.amaannaleem.wanderleaf.ui.kit.BaseActivity;
import com.amaannaleem.wanderleaf.ui.kit.Kit;

import org.osmdroid.mapsforge.MapsForgeTileProvider;
import org.osmdroid.mapsforge.MapsForgeTileSource;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.tileprovider.util.SimpleRegisterReceiver;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.CustomZoomButtonsController;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.TilesOverlay;

import java.io.File;
import java.util.List;
import java.util.Set;

/** Creates maps. They use OpenStreetMap online and the downloaded map files offline. */
public final class Maps {
    private Maps() {
    }

    public static File[] files(Context c) {
        File dir = c.getExternalFilesDir("maps");
        File[] f = dir == null ? null : dir.listFiles((d, name) -> name.endsWith(".map"));
        return f == null ? new File[0] : f;
    }

    public static MapView create(Context c) {
        MapView m = new MapView(c);
        File[] files = files(c);
        boolean offline = files.length > 0 && (!Net.online(c) || Prefs.on("offline_maps", false));
        if (offline) {
            try {
                MapsForgeTileSource.createInstance((Application) c.getApplicationContext());
                m.setTileProvider(new MapsForgeTileProvider(new SimpleRegisterReceiver(c),
                        MapsForgeTileSource.createFromFiles(files), null));
            } catch (Exception e) {
                offline = false; // a half-downloaded or damaged file
            }
        }
        if (!offline) m.setTileSource(TileSourceFactory.MAPNIK);
        m.setDestroyMode(false); // each screen calls onDetach itself
        m.setMultiTouchControls(true);
        m.setTilesScaledToDpi(true);
        m.setMinZoomLevel(3.0);
        m.getZoomController().setVisibility(CustomZoomButtonsController.Visibility.NEVER);
        int mode = c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        if (mode == Configuration.UI_MODE_NIGHT_YES) m.getOverlayManager().getTilesOverlay().setColorFilter(TilesOverlay.INVERT_COLORS);
        m.getController().setZoom(13.0);
        return m;
    }

    public static Marker pin(MapView m, double lat, double lng, String name, int icon, int color, Runnable go) {
        Marker p = new Marker(m);
        p.setPosition(new GeoPoint(lat, lng));
        p.setTitle(name);
        p.setIcon(draw(m.getContext(), icon, color));
        p.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        p.setOnMarkerClickListener((x, map) -> {
            if (go == null) x.showInfoWindow();
            else go.run();
            return true;
        });
        m.getOverlays().add(p);
        return p;
    }

    /** Adds nearby attractions and mountains below the other pins. Tapping one opens its page. */
    public static void sights(MapView m, BaseActivity a, List<TravelApi.Spot> spots, Set<String> skip) {
        for (TravelApi.Spot s : spots) {
            if (skip.contains(s.id) || Categories.hidden(s.category)) continue;
            Marker p = pin(m, s.lat, s.lng, s.name, Categories.icon(s.category),
                    s.category.equals("Mountains") ? R.color.ink_soft : R.color.berry, () -> PlaceActivity.open(a, PlaceActivity.doc(s)));
            m.getOverlays().remove(p);
            m.getOverlays().add(0, p);
        }
        m.invalidate();
    }

    /** A leaf-shaped pin with an icon in it. */
    private static Drawable draw(Context c, int icon, int colorId) {
        int s = Kit.dp(c, 44);
        Bitmap b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas k = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Path leaf = new Path();
        leaf.moveTo(s * 0.5f, s * 0.98f);
        leaf.cubicTo(s * 0.12f, s * 0.68f, s * 0.08f, s * 0.5f, s * 0.08f, s * 0.42f);
        leaf.cubicTo(s * 0.08f, s * 0.17f, s * 0.27f, s * 0.03f, s * 0.5f, s * 0.03f);
        leaf.cubicTo(s * 0.73f, s * 0.03f, s * 0.92f, s * 0.17f, s * 0.92f, s * 0.42f);
        leaf.cubicTo(s * 0.92f, s * 0.5f, s * 0.88f, s * 0.68f, s * 0.5f, s * 0.98f);
        leaf.close();
        p.setColor(ContextCompat.getColor(c, colorId));
        k.drawPath(leaf, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(s * 0.045f);
        p.setColor(ContextCompat.getColor(c, R.color.surface));
        k.drawPath(leaf, p);
        Drawable d = ContextCompat.getDrawable(c, icon);
        if (d != null) {
            d = d.mutate();
            d.setTint(ContextCompat.getColor(c, R.color.on_leaf));
            int in = Math.round(s * 0.27f);
            d.setBounds(in, Math.round(s * 0.2f), s - in, Math.round(s * 0.2f) + s - 2 * in);
            d.draw(k);
        }
        return new BitmapDrawable(c.getResources(), b);
    }
}
