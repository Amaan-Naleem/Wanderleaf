package com.amaannaleem.wanderleaf.data;

import android.app.Notification;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.amaannaleem.wanderleaf.R;
import com.amaannaleem.wanderleaf.ui.tools.SafetyActivity;

/** Shares the position with the people in one trip, for a limited time, with a visible notification. */
public class LiveLocationService extends Service {
    private Runnable stop;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private String tripId = "";
    private long until;

    public static void start(Context c, String tripId, int minutes) {
        Prefs.put("live_trip", tripId);
        Prefs.put("live_until", System.currentTimeMillis() + minutes * 60_000L);
        ContextCompat.startForegroundService(c, new Intent(c, LiveLocationService.class));
    }

    public static void stop(Context c) {
        c.stopService(new Intent(c, LiveLocationService.class));
        clear(c);
    }

    public static boolean running() {
        return Prefs.num("live_until") > System.currentTimeMillis();
    }

    private static void clear(Context c) {
        Doc d = Db.get(c).find("live_" + Prefs.get("live_trip", "") + "_" + Session.uid());
        Prefs.put("live_until", 0L);
        if (d == null) return;
        Db.get(c).delete(d);
        send(d);
    }

    private static void send(Doc d) {
        if (Cloud.ready()) Net.run(() -> {
            Cloud.push(d);
            Db.get(com.amaannaleem.wanderleaf.App.context()).clean(d);
            return true;
        }, (ok, error) -> { });
    }

    @Override
    public int onStartCommand(Intent i, int flags, int id) {
        PendingIntent open = PendingIntent.getActivity(this, 1, new Intent(this, SafetyActivity.class),
                PendingIntent.FLAG_IMMUTABLE);
        Notification n = new NotificationCompat.Builder(this, Notify.LIVE).setSmallIcon(R.drawable.ic_live)
                .setContentTitle("Sharing your live location").setContentText("Tap to stop").setContentIntent(open)
                .setOngoing(true).build();
        startForeground(77, n);
        tripId = Prefs.get("live_trip", "");
        until = Prefs.num("live_until");
        if (stop != null) stop.run();
        handler.removeCallbacksAndMessages(null);
        if (until <= System.currentTimeMillis() || !Where.allowed(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        stop = Where.follow(this, 30_000, l -> {
            Doc d = new Doc("live", "live_" + tripId + "_" + Session.uid());
            d.tripId = tripId;
            d.owner = Session.uid();
            d.set("name", Session.name()).set("lat", l.getLatitude()).set("lng", l.getLongitude()).set("until", until);
            Db.get(this).save(d);
            send(d);
        });
        handler.postDelayed(() -> {
            clear(this);
            stopSelf();
        }, until - System.currentTimeMillis());
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        if (stop != null) stop.run();
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent i) {
        return null;
    }
}
