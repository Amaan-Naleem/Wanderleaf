package com.amaannaleem.wanderleaf.data;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.amaannaleem.wanderleaf.R;
import com.amaannaleem.wanderleaf.ui.account.NotificationsActivity;

/** Adds a message to the notifications screen and shows it in the status bar. */
public final class Notify {
    public static final String TRIPS = "trips";
    public static final String LIVE = "live";

    private Notify() {
    }

    public static void channels(Context c) {
        NotificationManager m = c.getSystemService(NotificationManager.class);
        m.createNotificationChannel(new NotificationChannel(TRIPS, "Trip updates", NotificationManager.IMPORTANCE_DEFAULT));
        m.createNotificationChannel(new NotificationChannel(LIVE, "Live location", NotificationManager.IMPORTANCE_LOW));
    }

    public static void show(Context c, String id, String title, String text, String type, String tripId) {
        Doc n = new Doc("note", id);
        n.owner = Session.uid();
        n.set("title", title).set("text", text).set("type", type).set("trip", tripId).set("read", false)
                .set("time", System.currentTimeMillis());
        Db.get(c).save(n);
        if (!Prefs.on("notify", true)) return;
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) return;
        PendingIntent open = PendingIntent.getActivity(c, id.hashCode(), new Intent(c, NotificationsActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        NotificationManagerCompat.from(c).notify(id.hashCode(), new NotificationCompat.Builder(c, TRIPS)
                .setSmallIcon(R.drawable.ic_forest).setColor(ContextCompat.getColor(c, R.color.leaf))
                .setContentTitle(title).setContentText(text)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(open).setAutoCancel(true).build());
    }
}
