package com.amaannaleem.wanderleaf;

import android.app.Application;
import android.content.Context;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import com.amaannaleem.wanderleaf.data.Cloud;
import com.amaannaleem.wanderleaf.data.Notify;
import com.amaannaleem.wanderleaf.data.Prefs;
import com.amaannaleem.wanderleaf.data.SyncWorker;
import com.amaannaleem.wanderleaf.ui.kit.I18n;

import org.osmdroid.config.Configuration;

import java.util.concurrent.TimeUnit;

public class App extends Application {
    private static App app;

    public static Context context() {
        return app;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        app = this;
        Prefs.init(this);
        applyTheme();
        I18n.load(this);
        Notify.channels(this);
        Configuration.getInstance().load(this, getSharedPreferences("maps", MODE_PRIVATE));
        Configuration.getInstance().setUserAgentValue(getPackageName());
        Cloud.init(this);
        if (Cloud.ready()) {
            WorkManager.getInstance(this).enqueueUniquePeriodicWork("sync", ExistingPeriodicWorkPolicy.UPDATE,
                    new PeriodicWorkRequest.Builder(SyncWorker.class, 15, TimeUnit.MINUTES)
                            .setConstraints(new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                            .build());
        }
    }

    public static void applyTheme() {
        String t = Prefs.get("theme", "System");
        AppCompatDelegate.setDefaultNightMode("Dark".equals(t) ? AppCompatDelegate.MODE_NIGHT_YES
                : "Light".equals(t) ? AppCompatDelegate.MODE_NIGHT_NO : AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
    }
}
