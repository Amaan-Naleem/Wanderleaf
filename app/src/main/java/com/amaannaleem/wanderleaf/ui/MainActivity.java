package com.amaannaleem.wanderleaf.ui;

import static com.amaannaleem.wanderleaf.ui.kit.I18n.t;

import android.Manifest;
import android.os.Build;
import android.os.Bundle;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentTransaction;

import com.amaannaleem.wanderleaf.R;
import com.amaannaleem.wanderleaf.data.Cloud;
import com.amaannaleem.wanderleaf.data.Prefs;
import com.amaannaleem.wanderleaf.data.Session;
import com.amaannaleem.wanderleaf.ui.kit.BaseActivity;
import com.google.android.material.bottomnavigation.BottomNavigationView;

public class MainActivity extends BaseActivity {
    private static final int[] TABS = {R.id.nav_home, R.id.nav_trips, R.id.nav_explore, R.id.nav_tools, R.id.nav_profile};
    private static final String[] NAMES = {"Home", "Trips", "Explore", "Tools", "Profile"};
    private BottomNavigationView nav;

    private final ActivityResultLauncher<String> notifications =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), ok -> { });

    @Override
    protected void onCreate(@Nullable Bundle b) {
        super.onCreate(b);
        if (!Session.signedIn()) {
            open(AuthActivity.class);
            finish();
            return;
        }
        setContentView(R.layout.activity_main);
        nav = findViewById(R.id.nav);
        for (int i = 0; i < TABS.length; i++) nav.getMenu().findItem(TABS[i]).setTitle(t(NAMES[i]));
        bars(findViewById(R.id.root), (top, bottom) -> nav.setPadding(0, 0, 0, bottom));
        nav.setOnItemSelectedListener(i -> {
            show(i.getItemId());
            return true;
        });
        if (b == null) show(R.id.nav_home);
        if (Build.VERSION.SDK_INT >= 33 && !Prefs.on("asked_notify", false)) {
            Prefs.put("asked_notify", true);
            notifications.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        Cloud.startLive(this); // again after each screen, so new trips are followed too
    }

    @Override
    protected void onDestroy() {
        if (isFinishing()) Cloud.stopLive();
        super.onDestroy();
    }

    public void go(int tab) {
        nav.setSelectedItemId(tab);
    }

    private static Fragment make(int id) {
        if (id == R.id.nav_home) return new HomeTab();
        if (id == R.id.nav_trips) return new TripsTab();
        if (id == R.id.nav_explore) return new ExploreTab();
        return id == R.id.nav_tools ? new ToolsTab() : new ProfileTab();
    }

    private void show(int id) {
        FragmentTransaction x = getSupportFragmentManager().beginTransaction();
        x.setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out);
        for (int tab : TABS) {
            Fragment f = getSupportFragmentManager().findFragmentByTag("tab" + tab);
            if (tab == id) {
                if (f == null) x.add(R.id.frame, make(tab), "tab" + tab);
                else x.show(f);
            } else if (f != null) {
                x.hide(f);
            }
        }
        x.commit();
    }
}
