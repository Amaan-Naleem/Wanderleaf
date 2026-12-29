package com.amaannaleem.wanderleaf.ui;

import static com.amaannaleem.wanderleaf.ui.kit.I18n.t;

import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;

import com.amaannaleem.wanderleaf.R;
import com.amaannaleem.wanderleaf.data.Prefs;
import com.amaannaleem.wanderleaf.ui.kit.BaseActivity;
import com.amaannaleem.wanderleaf.ui.kit.Kit;
import com.amaannaleem.wanderleaf.ui.kit.SceneView;
import com.amaannaleem.wanderleaf.ui.kit.Scenery;
import com.google.android.material.button.MaterialButton;

public class OnboardingActivity extends BaseActivity {
    private static final int[] SCENES = {Scenery.FOREST, Scenery.LAKE, Scenery.BEACH};
    private static final String[] TITLES = {"Plan the journey", "Find your way", "Travel light"};
    private static final String[] TEXTS = {
            "Build each day, invite friends and get a reminder before every stop.",
            "See your stops on the map, find places nearby and keep a map for when there is no signal.",
            "Track your budget, split the bills and keep your tickets and passport locked away safely."};

    @Override
    protected void onCreate(@Nullable Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_onboarding);
        ViewPager2 pager = findViewById(R.id.pager);
        LinearLayout dots = findViewById(R.id.dots);
        TextView skip = findViewById(R.id.skip);
        Kit k = new Kit((LinearLayout) findViewById(R.id.action));
        MaterialButton next = k.button("Next", 0, () -> {
            if (pager.getCurrentItem() == 2) done();
            else pager.setCurrentItem(pager.getCurrentItem() + 1);
        });
        skip.setText(t("Skip"));
        skip.setOnClickListener(v -> done());
        View controls = findViewById(R.id.controls);
        bars(findViewById(R.id.root), (top, bottom) -> {
            controls.setPadding(k.dp(24), 0, k.dp(24), bottom + k.dp(24));
            skip.setTranslationY(top);
        });
        for (int i = 0; i < 3; i++) {
            View d = new View(this);
            GradientDrawable g = new GradientDrawable();
            g.setColor(0xFFFFFFFF);
            g.setCornerRadius(k.dp(4));
            d.setBackground(g);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(k.dp(8), k.dp(8));
            p.setMarginEnd(k.dp(7));
            dots.addView(d, p);
        }
        pager.setAdapter(new Pages());
        // The words travel further than the picture, which gives the pages depth.
        pager.setPageTransformer((page, at) -> {
            View words = page.findViewById(R.id.words);
            words.setTranslationX(at * page.getWidth() * 0.4f);
            words.setAlpha(1 - Math.min(1, Math.abs(at) * 1.6f));
        });
        pager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int at) {
                next.setText(t(at == 2 ? "Start exploring" : "Next"));
                skip.setVisibility(at == 2 ? View.INVISIBLE : View.VISIBLE);
                for (int i = 0; i < 3; i++) {
                    View d = dots.getChildAt(i);
                    d.animate().alpha(i == at ? 1f : 0.45f).setDuration(200).start();
                    ViewGroup.LayoutParams p = d.getLayoutParams();
                    p.width = k.dp(i == at ? 26 : 8);
                    d.setLayoutParams(p);
                }
            }
        });
    }

    private void done() {
        Prefs.put("welcomed", true);
        open(AuthActivity.class);
        finish();
    }

    private static class Pages extends RecyclerView.Adapter<Pages.Page> {
        static class Page extends RecyclerView.ViewHolder {
            Page(View v) {
                super(v);
            }
        }

        @NonNull
        @Override
        public Page onCreateViewHolder(@NonNull ViewGroup p, int type) {
            return new Page(LayoutInflater.from(p.getContext()).inflate(R.layout.page_onboarding, p, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Page h, int at) {
            ((SceneView) h.itemView.findViewById(R.id.scene)).scene(SCENES[at], 5, true);
            ((TextView) h.itemView.findViewById(R.id.title)).setText(t(TITLES[at]));
            ((TextView) h.itemView.findViewById(R.id.text)).setText(t(TEXTS[at]));
        }

        @Override
        public int getItemCount() {
            return 3;
        }
    }
}
