package com.amaannaleem.wanderleaf.ui;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.animation.OvershootInterpolator;

import androidx.annotation.Nullable;

import com.amaannaleem.wanderleaf.R;
import com.amaannaleem.wanderleaf.data.Cloud;
import com.amaannaleem.wanderleaf.data.Prefs;
import com.amaannaleem.wanderleaf.data.Session;
import com.amaannaleem.wanderleaf.ui.kit.BaseActivity;
import com.amaannaleem.wanderleaf.ui.kit.SceneView;
import com.amaannaleem.wanderleaf.ui.kit.Scenery;

public class SplashActivity extends BaseActivity {
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(@Nullable Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_splash);
        ((SceneView) findViewById(R.id.scene)).scene(Scenery.MOUNTAINS, 7, true);
        View logo = findViewById(R.id.logo), brand = findViewById(R.id.brand), credit = findViewById(R.id.credit);
        bars(findViewById(R.id.root), (top, bottom) -> credit.setPadding(0, 0, 0, bottom + 60));
        logo.setScaleX(0.4f);
        logo.setScaleY(0.4f);
        logo.setRotation(-35);
        brand.setAlpha(0);
        credit.setAlpha(0);
        brand.animate().alpha(1).setDuration(500).setStartDelay(150).start();
        logo.animate().scaleX(1).scaleY(1).rotation(0).setDuration(900).setStartDelay(150)
                .setInterpolator(new OvershootInterpolator(1.4f)).start();
        credit.animate().alpha(1).setDuration(600).setStartDelay(700).start();
        handler.postDelayed(this::next, 2000);
    }

    private void next() {
        if (Session.signedIn()) {
            Cloud.sync(this, (ok, e) -> { });
            open(MainActivity.class);
        } else {
            open(Prefs.on("welcomed", false) ? AuthActivity.class : OnboardingActivity.class);
        }
        finish();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
