package com.amaannaleem.wanderleaf.ui.kit;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;

import com.amaannaleem.wanderleaf.R;

/** The budget ring: one arc for each spending category. */
public class RingView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private float[] parts = {};
    private int[] colors = {};
    private String big = "", small = "";
    private float grow = 1;

    public RingView(Context c) {
        super(c);
        p.setStyle(Paint.Style.STROKE);
        text.setTextAlign(Paint.Align.CENTER);
    }

    /** Parts are shares of the whole ring and may add up to less than 1. */
    public void show(float[] parts, int[] colors, String big, String small) {
        this.parts = parts;
        this.colors = colors;
        this.big = big;
        this.small = small;
        setContentDescription(big + " " + small);
        ValueAnimator a = ValueAnimator.ofFloat(0, 1);
        a.setDuration(900);
        a.setInterpolator(new DecelerateInterpolator(2f));
        a.addUpdateListener(v -> {
            grow = (float) v.getAnimatedValue();
            invalidate();
        });
        a.start();
    }

    @Override
    protected void onDraw(Canvas k) {
        float s = Math.min(getWidth(), getHeight()), stroke = s * 0.085f;
        float cx = getWidth() / 2f, cy = getHeight() / 2f, r = s / 2 - stroke;
        box.set(cx - r, cy - r, cx + r, cy + r);
        p.setStrokeWidth(stroke);
        p.setColor(ContextCompat.getColor(getContext(), R.color.surface_soft));
        k.drawArc(box, 0, 360, false, p);
        float at = -90;
        for (int i = 0; i < parts.length; i++) {
            float sweep = parts[i] * 360 * grow;
            p.setColor(colors[i]);
            k.drawArc(box, at, Math.max(0.5f, sweep - (parts.length > 1 ? 2f : 0f)), false, p);
            at += sweep;
        }
        text.setTypeface(ResourcesCompat.getFont(getContext(), R.font.display));
        text.setColor(ContextCompat.getColor(getContext(), R.color.ink));
        text.setTextSize(s * 0.13f);
        float room = (r - stroke) * 1.7f;
        if (text.measureText(big) > room) text.setTextSize(text.getTextSize() * room / text.measureText(big));
        k.drawText(big, cx, cy + s * 0.01f, text);
        text.setTypeface(ResourcesCompat.getFont(getContext(), R.font.body));
        text.setColor(ContextCompat.getColor(getContext(), R.color.ink_soft));
        text.setTextSize(s * 0.068f);
        k.drawText(small, cx, cy + s * 0.12f, text);
    }
}
