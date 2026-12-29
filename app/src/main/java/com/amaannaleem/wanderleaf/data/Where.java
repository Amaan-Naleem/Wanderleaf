package com.amaannaleem.wanderleaf.data;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.core.content.ContextCompat;

/** The phone's current position, without Google Play services. */
public final class Where {
    public interface Found {
        void at(Location l);
    }

    private Where() {
    }

    public static boolean allowed(Context c) {
        return ContextCompat.checkSelfPermission(c, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(c, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    @SuppressLint("MissingPermission")
    public static Location last(Context c) {
        if (!allowed(c)) return null;
        LocationManager m = (LocationManager) c.getSystemService(Context.LOCATION_SERVICE);
        Location best = null;
        for (String p : m.getProviders(true)) {
            try {
                Location l = m.getLastKnownLocation(p);
                if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
            } catch (SecurityException ignored) {
                // only rough location was allowed
            }
        }
        return best;
    }

    /** Gives a fresh position, an older one if that takes too long, or null. */
    public static void now(Context c, Found found) {
        Location last = last(c);
        if (last != null && System.currentTimeMillis() - last.getTime() < 120_000) {
            found.at(last);
            return;
        }
        Runnable[] stop = new Runnable[1];
        boolean[] sent = {false};
        stop[0] = follow(c, 0, l -> {
            if (sent[0]) return;
            sent[0] = true;
            Net.ui(() -> stop[0].run());
            found.at(l);
        });
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            if (sent[0]) return;
            sent[0] = true;
            stop[0].run();
            found.at(last);
        }, 12000);
    }

    /** Keeps reporting the position until the returned action is run. */
    @SuppressLint("MissingPermission")
    public static Runnable follow(Context c, long everyMs, Found found) {
        LocationManager m = (LocationManager) c.getSystemService(Context.LOCATION_SERVICE);
        LocationListener l = new LocationListener() {
            @Override
            public void onLocationChanged(Location at) {
                found.at(at);
            }

            @Override
            public void onStatusChanged(String p, int s, Bundle b) {
            }

            @Override
            public void onProviderEnabled(String p) {
            }

            @Override
            public void onProviderDisabled(String p) {
            }
        };
        if (allowed(c)) {
            for (String p : new String[]{LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER}) {
                try {
                    if (m.isProviderEnabled(p)) m.requestLocationUpdates(p, everyMs, 0, l, Looper.getMainLooper());
                } catch (SecurityException | IllegalArgumentException ignored) {
                    // this phone or permission does not offer the provider
                }
            }
        }
        return () -> m.removeUpdates(l);
    }
}
