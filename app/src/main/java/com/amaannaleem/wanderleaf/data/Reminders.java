package com.amaannaleem.wanderleaf.data;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;

/** Schedules trip and itinerary reminders. They survive a restart of the phone. */
public final class Reminders {
    private Reminders() {
    }

    private static PendingIntent intent(Context c, String id) {
        return PendingIntent.getBroadcast(c, id.hashCode(), new Intent(c, ReminderReceiver.class).putExtra("id", id),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    public static void cancel(Context c, String id) {
        ((AlarmManager) c.getSystemService(Context.ALARM_SERVICE)).cancel(intent(c, id));
    }

    private static void at(Context c, String id, long when) {
        if (when <= System.currentTimeMillis()) return;
        ((AlarmManager) c.getSystemService(Context.ALARM_SERVICE))
                .setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, intent(c, id));
    }

    /** The day before the trip, at 9 in the morning. */
    public static void trip(Context c, Doc t) {
        cancel(c, t.id);
        at(c, t.id, millis(Trips.start(t).minusDays(1), LocalTime.of(9, 0)));
    }

    public static void stop(Context c, Doc trip, Doc s) {
        cancel(c, s.id);
        if (!s.has("remind") || s.integer("remind") < 0) return;
        LocalDate day = Trips.start(trip).plusDays(s.integer("day"));
        at(c, s.id, millis(day, time(s)) - s.integer("remind") * 60_000L);
    }

    public static LocalTime time(Doc s) {
        try {
            return LocalTime.parse(s.str("time"));
        } catch (Exception e) {
            return LocalTime.of(9, 0);
        }
    }

    private static long millis(LocalDate d, LocalTime t) {
        return d.atTime(t).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    public static void scheduleAll(Context c) {
        for (Doc t : Trips.mine()) {
            if (Trips.when(t) < 0) continue;
            trip(c, t);
            for (Doc s : Db.get(c).inTrip("stop", t.id)) stop(c, t, s);
        }
    }

    public static void cancelAll(Context c) {
        for (Doc t : Trips.mine()) {
            cancel(c, t.id);
            for (Doc s : Db.get(c).inTrip("stop", t.id)) cancel(c, s.id);
        }
    }
}
