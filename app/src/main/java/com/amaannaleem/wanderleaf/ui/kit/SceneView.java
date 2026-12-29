package com.amaannaleem.wanderleaf.ui.kit;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;

import com.amaannaleem.wanderleaf.data.Net;

/** A living landscape. It turns to night when the app is in dark mode. */
public class SceneView extends View {
    private int type = Scenery.MOUNTAINS;
    private boolean moving = true;
    private long seed = 7;
    private Scenery scene;
    private Bitmap still;
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private long shownAt;
    private float scroll;
    private int job;

    public SceneView(Context c) {
        this(c, null);
    }

    public SceneView(Context c, AttributeSet a) {
        super(c, a);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setBackgroundColor(night() ? 0xFF12241F : 0xFFA9CFC4);
    }

    /** Use moving = false for small pictures in lists. */
    public SceneView scene(int type, long seed, boolean moving) {
        this.type = type;
        this.seed = seed;
        this.moving = moving && ValueAnimator.areAnimatorsEnabled();
        rebuild();
        return this;
    }

    public void setScroll(float s) {
        scroll = Math.max(-1, Math.min(1, s));
    }

    private boolean night() {
        return (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        rebuild();
    }

    private void rebuild() {
        int w = getWidth(), h = getHeight(), mine = ++job;
        if (w == 0 || h == 0) return;
        boolean night = night(), keep = moving;
        int kind = type;
        long s = seed;
        Net.run(() -> {
            if (keep) return new Object[]{new Scenery(kind, w, h, night, s), null};
            float k = Math.min(1f, 640f / w);
            int sw = Math.max(1, Math.round(w * k)), sh = Math.max(1, Math.round(h * k));
            Scenery one = new Scenery(kind, sw, sh, night, s);
            Bitmap b = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888);
            one.draw(new Canvas(b), 8f + s % 40, 1f, 0f);
            one.recycle();
            return new Object[]{null, b};
        }, (r, e) -> {
            if (r == null || mine != job) return;
            scene = (Scenery) r[0];
            still = (Bitmap) r[1];
            shownAt = SystemClock.uptimeMillis();
            invalidate();
        });
    }

    @Override
    protected void onDraw(Canvas k) {
        super.onDraw(k);
        if (still != null) {
            k.save();
            k.scale(getWidth() / (float) still.getWidth(), getHeight() / (float) still.getHeight());
            k.drawBitmap(still, 0, 0, paint);
            k.restore();
        } else if (scene != null) {
            float t = (SystemClock.uptimeMillis() - shownAt) / 1000f;
            float p = Math.min(1f, t / 1.5f);
            scene.draw(k, t + 6f, 1 - (float) Math.pow(1 - p, 3), scroll);
            if (isShown()) postInvalidateOnAnimation();
        }
    }

    @Override
    protected void onWindowVisibilityChanged(int v) {
        super.onWindowVisibilityChanged(v);
        if (v == VISIBLE) invalidate();
    }

    @Override
    protected void onVisibilityChanged(View changed, int v) {
        super.onVisibilityChanged(changed, v);
        if (v == VISIBLE) invalidate();
    }
}
