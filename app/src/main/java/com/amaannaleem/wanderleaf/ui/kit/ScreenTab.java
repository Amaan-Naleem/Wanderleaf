package com.amaannaleem.wanderleaf.ui.kit;

import static com.amaannaleem.wanderleaf.ui.kit.I18n.t;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.widget.NestedScrollView;
import androidx.fragment.app.Fragment;

import com.amaannaleem.wanderleaf.R;
import com.amaannaleem.wanderleaf.data.Db;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;

/** The same landscape layout, used for the tabs on the main screen. */
public abstract class ScreenTab extends Fragment {
    protected Kit k;
    protected SceneView scene;
    protected TextView title, sub;
    protected ExtendedFloatingActionButton fab;
    private boolean built;

    protected abstract void build();

    protected abstract int sceneType();

    /** Height of the landscape in dp. */
    protected int heroHeight() {
        return 240;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater in, @Nullable ViewGroup p, @Nullable Bundle b) {
        View v = in.inflate(R.layout.screen, p, false);
        scene = v.findViewById(R.id.scene);
        title = v.findViewById(R.id.title);
        sub = v.findViewById(R.id.sub);
        fab = v.findViewById(R.id.fab);
        k = new Kit((LinearLayout) v.findViewById(R.id.body));
        built = false;
        v.findViewById(R.id.bar).setVisibility(View.GONE);
        View hero = v.findViewById(R.id.hero);
        hero.getLayoutParams().height = k.dp(heroHeight());
        scene.scene(sceneType(), 9, true);
        k.body.setPadding(k.dp(20), k.dp(16), k.dp(20), k.dp(100));
        ((NestedScrollView) v.findViewById(R.id.scroll)).setOnScrollChangeListener(
                (NestedScrollView s, int x, int y, int ox, int oy) -> {
                    hero.setTranslationY(y * 0.45f);
                    scene.setScroll(y / (float) Math.max(1, hero.getHeight()));
                });
        return v;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (!isHidden()) refresh();
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        if (!hidden) refresh();
    }

    protected void refresh() {
        if (!isAdded() || getView() == null) return;
        k.clear();
        build();
        if (!built) k.reveal();
        built = true;
    }

    protected BaseActivity host() {
        return (BaseActivity) requireActivity();
    }

    protected Db db() {
        return Db.get(requireContext());
    }

    protected void head(String big, String small) {
        title.setText(t(big));
        sub.setText(t(small));
    }

    protected void fab(String text, int icon, Runnable go) {
        fab.setText(t(text));
        fab.setIconResource(icon);
        fab.setVisibility(View.VISIBLE);
        fab.setOnClickListener(v -> go.run());
    }
}
