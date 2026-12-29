package com.amaannaleem.wanderleaf.ui.kit;

import static com.amaannaleem.wanderleaf.ui.kit.I18n.t;

import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.core.widget.NestedScrollView;

import com.amaannaleem.wanderleaf.R;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;

/** The shared layout of most screens: a landscape on top, content sliding over it and a back button. */
public abstract class ScreenActivity extends BaseActivity {
    protected Kit k;
    protected SceneView scene;
    protected TextView title, sub;
    protected ExtendedFloatingActionButton fab;
    private boolean built;

    /** Adds the content. It runs again whenever the screen comes back or refresh() is called. */
    protected abstract void build();

    /** Screens with a form are built once, so typed text is never lost. */
    protected boolean once() {
        return false;
    }

    protected int sceneType() {
        return Scenery.FOREST;
    }

    @Override
    protected void onCreate(@Nullable Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.screen);
        scene = findViewById(R.id.scene);
        title = findViewById(R.id.title);
        sub = findViewById(R.id.sub);
        fab = findViewById(R.id.fab);
        k = new Kit((LinearLayout) findViewById(R.id.body));
        scene.scene(sceneType(), getClass().getSimpleName().hashCode() & 31, true);
        findViewById(R.id.back).setOnClickListener(v -> finish());
        findViewById(R.id.back).setContentDescription(t("Back"));
        NestedScrollView scroll = findViewById(R.id.scroll);
        View hero = findViewById(R.id.hero), bar = findViewById(R.id.bar);
        TextView small = findViewById(R.id.small_title);
        scroll.setOnScrollChangeListener((NestedScrollView v, int x, int y, int ox, int oy) -> {
            hero.setTranslationY(y * 0.45f);
            scene.setScroll(y / (float) Math.max(1, hero.getHeight()));
            float a = Math.max(0, Math.min(1, (y - hero.getHeight() * 0.42f) / (hero.getHeight() * 0.22f)));
            bar.getBackground().mutate().setAlpha(Math.round(a * 255));
            small.setAlpha(a);
            small.setText(title.getText());
            if (y > oy + 8) fab.shrink();
            if (y < oy - 8) fab.extend();
        });
        bar.getBackground().mutate().setAlpha(0);
        View content = findViewById(R.id.body);
        bars(findViewById(R.id.root), (top, bottom) -> {
            bar.setPadding(bar.getPaddingLeft(), top, bar.getPaddingRight(), 0);
            content.setPadding(content.getPaddingLeft(), content.getPaddingTop(), content.getPaddingRight(), bottom + k.dp(96));
            FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) fab.getLayoutParams();
            p.bottomMargin = bottom + k.dp(20);
            fab.setLayoutParams(p);
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    protected void refresh() {
        if (isFinishing() || (built && once())) return;
        k.clear();
        build();
        if (!built) k.reveal();
        built = true;
    }

    protected void head(String big, String small) {
        title.setText(t(big));
        sub.setText(t(small));
        Kit.gone(sub, small.isEmpty());
    }

    protected void fab(String text, int icon, Runnable go) {
        fab.setText(t(text));
        fab.setIconResource(icon);
        fab.setVisibility(View.VISIBLE);
        fab.setOnClickListener(v -> go.run());
    }

    protected boolean gone() {
        return isFinishing() || isDestroyed();
    }
}
