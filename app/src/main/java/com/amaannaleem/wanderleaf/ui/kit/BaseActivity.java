package com.amaannaleem.wanderleaf.ui.kit;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.amaannaleem.wanderleaf.data.Db;
import com.amaannaleem.wanderleaf.data.Doc;

/** Draws behind the system bars and gives every screen the same transition. */
public abstract class BaseActivity extends AppCompatActivity {
    @Override
    protected void onCreate(@Nullable Bundle b) {
        super.onCreate(b);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
    }

    protected Db db() {
        return Db.get(this);
    }

    protected Doc doc(String extra) {
        return db().find(getIntent().getStringExtra(extra));
    }

    /** Extras are given in pairs: name, value, name, value. */
    public void open(Class<?> screen, String... extras) {
        Intent i = new Intent(this, screen);
        for (int n = 0; n + 1 < extras.length; n += 2) i.putExtra(extras[n], extras[n + 1]);
        startActivity(i);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void startActivity(Intent i) {
        super.startActivity(i);
        overridePendingTransition(com.amaannaleem.wanderleaf.R.anim.enter, com.amaannaleem.wanderleaf.R.anim.stay);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void finish() {
        super.finish();
        overridePendingTransition(com.amaannaleem.wanderleaf.R.anim.stay, com.amaannaleem.wanderleaf.R.anim.leave);
    }

    public interface Bars {
        void set(int top, int bottom);
    }

    /** Reports the space taken by the status bar, and by the navigation bar or keyboard. */
    public static void bars(View root, Bars use) {
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, in) -> {
            Insets s = in.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            Insets k = in.getInsets(WindowInsetsCompat.Type.ime());
            use.set(s.top, Math.max(s.bottom, k.bottom));
            return in;
        });
        if (root.isAttachedToWindow()) {
            ViewCompat.requestApplyInsets(root);
            return;
        }
        root.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View v) {
                v.removeOnAttachStateChangeListener(this);
                ViewCompat.requestApplyInsets(v);
            }

            @Override
            public void onViewDetachedFromWindow(View v) {
            }
        });
    }
}
