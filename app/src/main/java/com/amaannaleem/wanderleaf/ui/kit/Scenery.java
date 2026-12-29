package com.amaannaleem.wanderleaf.ui.kit;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;

import java.util.Random;

/** Draws the landscapes. Slow parts are painted once into layers, then only moved on each frame. */
public final class Scenery {
    public static final int MOUNTAINS = 0, FOREST = 1, BEACH = 2, LAKE = 3, HILLS = 4, DESERT = 5;
    public static final int COUNT = 6;
    public static final String[] NAMES = {"Mountains", "Forest", "Beach", "Lake", "Tea hills", "Desert"};

    // sky top, sky middle, horizon, light, far land, middle land, near land, front
    private static final int[][] DAY = {
            {0xFF3E86A8, 0xFF9CC9CF, 0xFFFBDDB0, 0xFFFFF3D2, 0xFF7FA3AE, 0xFF4F8078, 0xFF2E6250, 0xFF153B2D},
            {0xFF6FA9A0, 0xFFBFDCBF, 0xFFF7EFC6, 0xFFFFF9DC, 0xFF93B9A0, 0xFF568C6A, 0xFF2C6646, 0xFF123A28},
            {0xFF2F7FA5, 0xFFF0A889, 0xFFFFD9A0, 0xFFFFF1CC, 0xFF7E8FA6, 0xFF2A7F92, 0xFFE9C893, 0xFF2D3B33},
            {0xFF4D7FA6, 0xFFB9CFDD, 0xFFFFE3C4, 0xFFFFF6DF, 0xFF8AA0B8, 0xFF55758A, 0xFF35605F, 0xFF17383A},
            {0xFF5BA3B8, 0xFFCBE5D2, 0xFFFFF1C2, 0xFFFFFBE0, 0xFF94BFA8, 0xFF69A568, 0xFF3F8449, 0xFF1D5330},
            {0xFF4A86A3, 0xFFF3B98A, 0xFFFFE0A8, 0xFFFFF2CF, 0xFFD79A73, 0xFFC97F4F, 0xFFA85F39, 0xFF5E3423}};
    private static final int[][] NIGHT = {
            {0xFF08131F, 0xFF16303F, 0xFF3A5A5E, 0xFFEAF2E4, 0xFF294754, 0xFF1C383D, 0xFF10292A, 0xFF071714},
            {0xFF07161A, 0xFF123029, 0xFF32554A, 0xFFEAF5DF, 0xFF24483E, 0xFF17382D, 0xFF0D261D, 0xFF061610},
            {0xFF0A1428, 0xFF253A5C, 0xFF6B5C78, 0xFFF5EBDD, 0xFF303F5C, 0xFF143A50, 0xFF4B4A4C, 0xFF0A1517},
            {0xFF070F22, 0xFF1C3050, 0xFF47627C, 0xFFEDF1F5, 0xFF2D4462, 0xFF1E3449, 0xFF122B33, 0xFF07191D},
            {0xFF081820, 0xFF17363A, 0xFF406456, 0xFFEFF5DE, 0xFF2A5048, 0xFF1D4434, 0xFF123325, 0xFF081C14},
            {0xFF120F24, 0xFF3A2B4A, 0xFF7A5261, 0xFFF7EADB, 0xFF533B4F, 0xFF43303F, 0xFF2F222E, 0xFF191219}};

    private final int type, w, h;
    private final boolean night;
    private final int[] c;
    private final float scale, over;
    private final Bitmap[] layers = new Bitmap[4];
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint sky = new Paint(), glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final float[] stars = new float[70 * 3];
    private final float sunX, sunY, horizon;
    private Bitmap cloud;

    public Scenery(int type, int w, int h, boolean night, long seed) {
        this.type = Math.floorMod(type, COUNT);
        this.w = w;
        this.h = h;
        this.night = night;
        c = (night ? NIGHT : DAY)[this.type];
        over = w * 0.06f;
        scale = Math.min(1f, 1100f / Math.max(w, h));
        Random r = new Random(seed * 31 + this.type);
        horizon = h * (this.type == BEACH ? 0.56f : this.type == LAKE ? 0.6f : 0.5f);
        sunX = w * (0.3f + r.nextFloat() * 0.42f);
        sunY = night ? h * 0.2f : this.type == BEACH ? horizon - h * 0.09f : h * 0.27f;
        sky.setShader(new LinearGradient(0, 0, 0, horizon + h * 0.1f, new int[]{c[0], c[1], c[2]},
                new float[]{0f, 0.62f, 1f}, Shader.TileMode.CLAMP));
        glow.setShader(new RadialGradient(sunX, sunY, Math.max(1f, h * 0.42f),
                new int[]{alpha(c[3], night ? 0.4f : 0.85f), alpha(c[3], 0.16f), alpha(c[3], 0)},
                new float[]{0f, 0.35f, 1f}, Shader.TileMode.CLAMP));
        for (int i = 0; i < stars.length; i += 3) {
            stars[i] = r.nextFloat() * w;
            stars[i + 1] = r.nextFloat() * horizon * 0.85f;
            stars[i + 2] = r.nextFloat();
        }
        paintCloud(r);
        for (int i = 0; i < 4; i++) {
            layers[i] = Bitmap.createBitmap(Math.max(1, (int) ((w + over * 2) * scale)), Math.max(1, (int) (h * scale)),
                    Bitmap.Config.ARGB_8888);
            Canvas k = new Canvas(layers[i]);
            k.scale(scale, scale);
            paintLayer(k, i, r, w + over * 2);
        }
    }

    public void recycle() {
        for (Bitmap b : layers) b.recycle();
        cloud.recycle();
    }

    // ---- One frame. t = seconds, enter = 0..1 opening movement, scroll = -1..1 ----

    public void draw(Canvas k, float t, float enter, float scroll) {
        k.drawRect(0, 0, w, h, sky);
        if (night) {
            for (int i = 0; i < stars.length; i += 3) {
                float a = 0.35f + 0.55f * (float) Math.abs(Math.sin(t * 0.7 + stars[i + 2] * 9));
                solid(alpha(c[3], a));
                k.drawCircle(stars[i], stars[i + 1], h * (0.0011f + stars[i + 2] * 0.0016f), paint);
            }
        }
        float rise = (1 - enter) * h * 0.16f;
        k.save();
        k.translate(0, rise);
        k.drawRect(0, -rise, w, h, glow);
        solid(alpha(c[3], night ? 0.95f : 0.9f));
        float sr = Math.min(w, h) * (night ? 0.052f : 0.07f);
        if (night) {
            path.reset();
            for (int i = 0; i <= 60; i++) {
                // Out along the full edge, then back along a flatter one: a crescent
                double a = Math.toRadians(i <= 30 ? 60 + i * 8 : 300 - (i - 30) * 8);
                float x = (float) Math.cos(a), y = (float) Math.sin(a);
                if (i > 30) x = 0.5f + (x - 0.5f) * 0.45f;
                x = sunX + x * sr;
                y = sunY + y * sr;
                if (i == 0) path.moveTo(x, y);
                else path.lineTo(x, y);
            }
            path.close();
            k.drawPath(path, paint);
        } else {
            k.drawCircle(sunX, sunY, sr, paint);
        }
        k.restore();
        drawClouds(k, t);
        for (int i = 0; i < 4; i++) {
            float dx = (float) Math.sin(t * 0.11) * over * 0.22f * (i + 1) / 4f - over;
            float dy = (1 - enter) * h * (0.05f + 0.07f * i) - scroll * h * 0.03f * (3 - i);
            blit(k, layers[i], dx, dy, w + over * 2, h, 255);
            if (i == 1 && (type == BEACH || type == LAKE)) water(k, t, dy);
            if (i == 1 && !night) birds(k, t);
        }
        if (night) fireflies(k, t);
    }

    private void drawClouds(Canvas k, float t) {
        for (int i = 0; i < 3; i++) {
            float cw = w * (0.62f - i * 0.12f), ch = cw * 0.3f;
            float x = ((i * 0.41f + 0.1f + t * (0.004f + i * 0.0018f)) % 1.6f) * w - cw * 0.7f;
            blit(k, cloud, x, h * (0.1f + i * 0.085f), cw, ch, night ? 46 : 190 - i * 40);
        }
    }

    private void blit(Canvas k, Bitmap b, float x, float y, float bw, float bh, int a) {
        k.save();
        k.translate(x, y);
        k.scale(bw / b.getWidth(), bh / b.getHeight());
        paint.setColor(0xFFFFFFFF);
        paint.setAlpha(a);
        k.drawBitmap(b, 0, 0, paint);
        k.restore();
        paint.setAlpha(255);
    }

    private void water(Canvas k, float t, float dy) {
        float top = horizon + dy, depth = (type == BEACH ? h * 0.24f : h - horizon);
        for (int i = 0; i < 26; i++) {
            float p = i / 26f;
            float y = top + p * p * depth + h * 0.004f;
            float sway = (float) Math.sin(t * 1.1 + i * 1.7) * w * 0.012f;
            float half = w * (0.035f + 0.1f * p) * (0.7f + 0.3f * (float) Math.sin(i * 2.3 + t * 0.8));
            solid(alpha(c[3], (night ? 0.34f : 0.5f) * (1 - p * 0.75f)));
            float thick = Math.max(1f, h * (0.0016f + 0.0032f * p));
            k.drawRect(sunX - half + sway, y, sunX + half + sway, y + thick, paint);
        }
        paint.setStyle(Paint.Style.STROKE);
        for (int i = 0; i < 5; i++) {
            float p = (i + 0.6f) / 5f, y = top + p * depth;
            paint.setColor(alpha(0xFFFFFFFF, night ? 0.06f : 0.16f));
            paint.setStrokeWidth(h * 0.0022f);
            path.reset();
            path.moveTo(-w * 0.1f, y);
            for (int s = 0; s <= 24; s++) {
                path.lineTo(w * (s / 20f - 0.1f), y + (float) Math.sin(s * 0.9 + t * 0.9 + i * 2) * h * 0.0035f);
            }
            k.drawPath(path, paint);
        }
        paint.setStyle(Paint.Style.FILL);
    }

    private void birds(Canvas k, float t) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(alpha(c[7], 0.7f));
        float unit = Math.min(w, h);
        paint.setStrokeWidth(unit * 0.0042f);
        for (int i = 0; i < 5; i++) {
            float x = ((0.15f + t * 0.016f + i * 0.052f) % 1.3f - 0.1f) * w;
            float y = h * 0.33f + (i % 2 == 0 ? i : -i) * h * 0.011f + (float) Math.sin(t * 0.6 + i) * h * 0.006f;
            float s = unit * (0.016f + (i % 3) * 0.004f), flap = (float) Math.sin(t * 5 + i * 1.3) * s * 0.55f;
            path.reset();
            path.moveTo(x - s, y - flap);
            path.quadTo(x - s * 0.45f, y - s * 0.35f, x, y);
            path.quadTo(x + s * 0.45f, y - s * 0.35f, x + s, y - flap);
            k.drawPath(path, paint);
        }
        paint.setStyle(Paint.Style.FILL);
    }

    private void fireflies(Canvas k, float t) {
        for (int i = 0; i < 16; i++) {
            float x = w * (float) (0.5 + 0.48 * Math.sin(i * 12.9 + t * 0.09 * (1 + i % 3)));
            float y = h * (float) (0.8 + 0.12 * Math.sin(i * 7.7 + t * 0.21));
            float a = (float) Math.max(0, Math.sin(t * 1.3 + i * 2.1));
            float r = Math.min(w, h) * 0.004f;
            solid(alpha(0xFFFFE59A, a * 0.22f));
            k.drawCircle(x, y, r * 3.4f, paint);
            solid(alpha(0xFFFFF0BC, a * 0.95f));
            k.drawCircle(x, y, r, paint);
        }
    }

    // ---- Layers ----

    private void paintLayer(Canvas k, int i, Random r, float lw) {
        switch (type) {
            case MOUNTAINS:
                if (i == 0) peaks(k, r, lw, horizon - h * 0.12f, h * 0.24f, c[4], true);
                if (i == 1) peaks(k, r, lw, horizon + h * 0.07f, h * 0.15f, c[5], false);
                if (i == 2) woods(k, r, lw, h * 0.72f, h * 0.05f, h * 0.075f, c[6]);
                if (i == 3) woods(k, r, lw, h * 0.88f, h * 0.05f, h * 0.17f, c[7]);
                break;
            case FOREST:
                if (i == 0) woods(k, r, lw, horizon + h * 0.02f, h * 0.07f, h * 0.07f, c[4]);
                if (i == 1) woods(k, r, lw, h * 0.63f, h * 0.05f, h * 0.12f, c[5]);
                if (i == 2) woods(k, r, lw, h * 0.78f, h * 0.04f, h * 0.2f, c[6]);
                if (i == 3) woods(k, r, lw, h * 0.94f, h * 0.03f, h * 0.32f, c[7]);
                break;
            case BEACH:
                if (i == 0) hills(k, r, lw, horizon, h * 0.05f, c[4], false);
                if (i == 1) fill(k, lw, horizon, c[5], blend(c[5], c[1], 0.5f));
                if (i == 2) sand(k, lw);
                if (i == 3) {
                    float s = Math.min(h * 0.56f, lw * 0.9f);
                    palm(k, lw * 0.13f, h * 1.02f, s, 0.32f);
                    palm(k, lw * 0.055f, h * 1.04f, s * 0.72f, 0.12f);
                }
                break;
            case LAKE:
                if (i == 0) {
                    long s = r.nextLong();
                    peaks(k, new Random(s), lw, horizon - h * 0.1f, h * 0.24f, c[4], true);
                }
                if (i == 1) {
                    woods(k, r, lw, horizon - h * 0.012f, h * 0.02f, h * 0.045f, c[6]);
                    fill(k, lw, horizon, blend(c[5], c[1], 0.45f), c[5]);
                }
                if (i == 3) {
                    woods(k, r, lw, h * 0.97f, h * 0.05f, h * 0.2f, c[7]);
                }
                break;
            case HILLS:
                if (i == 0) hills(k, r, lw, horizon, h * 0.12f, c[4], false);
                if (i == 1) hills(k, r, lw, h * 0.62f, h * 0.09f, c[5], true);
                if (i == 2) hills(k, r, lw, h * 0.76f, h * 0.08f, c[6], true);
                if (i == 3) hills(k, r, lw, h * 0.92f, h * 0.06f, c[7], true);
                break;
            default:
                if (i == 0) hills(k, r, lw, horizon + h * 0.02f, h * 0.06f, c[4], false);
                if (i == 1) dunes(k, r, lw, h * 0.62f, h * 0.08f, c[5]);
                if (i == 2) dunes(k, r, lw, h * 0.76f, h * 0.09f, c[6]);
                if (i == 3) dunes(k, r, lw, h * 0.92f, h * 0.07f, c[7]);
        }
        if (i < 2 && type != BEACH && type != LAKE) mist(k, lw, h * (i == 0 ? 0.55f : 0.68f));
    }

    private void vertical(Paint p, float y1, float y2, int top, int bottom) {
        p.setShader(new LinearGradient(0, y1, 0, y2, top, bottom, Shader.TileMode.CLAMP));
    }

    private void fill(Canvas k, float lw, float y, int top, int bottom) {
        Paint p = new Paint();
        vertical(p, y, h, top, bottom);
        k.drawRect(0, y, lw, h, p);
    }

    private void mist(Canvas k, float lw, float y) {
        Paint p = new Paint();
        p.setShader(new LinearGradient(0, y - h * 0.12f, 0, y + h * 0.1f,
                new int[]{alpha(c[2], 0), alpha(c[2], night ? 0.13f : 0.36f), alpha(c[2], 0)},
                new float[]{0f, 0.6f, 1f}, Shader.TileMode.CLAMP));
        k.drawRect(0, y - h * 0.12f, lw, y + h * 0.1f, p);
    }

    private float[] ridge(Random r, float base, float amp, int n, double rough) {
        float[] y = new float[n + 1];
        y[0] = r.nextFloat() - 0.5f;
        y[n] = r.nextFloat() - 0.5f;
        double a = 1;
        for (int step = n; step > 1; step /= 2) {
            for (int i = step / 2; i < n; i += step) {
                y[i] = (y[i - step / 2] + y[i + step / 2]) / 2 + (float) ((r.nextFloat() - 0.5) * a);
            }
            a *= rough;
        }
        for (int i = 0; i <= n; i++) y[i] = base - y[i] * amp;
        return y;
    }

    private void peaks(Canvas k, Random r, float lw, float base, float amp, int color, boolean snow) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint lit = new Paint(Paint.ANTI_ALIAS_FLAG);
        int count = 5;
        amp = Math.min(amp, lw * 0.36f);
        // Low shoulders first, so no gap shows between the peaks.
        vertical(p, base, base + amp * 2, color, blend(color, c[2], 0.4f));
        k.drawRect(0, base + amp * 0.75f, lw, h, p);
        for (int m = 0; m < count; m++) {
            int order = m % 2 == 0 ? m / 2 : count - 1 - m / 2;
            float cx = lw * (order + 0.2f + r.nextFloat() * 0.6f) / count;
            float top = base - amp * (0.15f + r.nextFloat() * 0.75f);
            float half = lw * (0.2f + r.nextFloat() * 0.1f), foot = base + amp * 0.95f;
            int n = 14;
            float[] lx = new float[n + 1], ly = new float[n + 1], rx = new float[n + 1];
            for (int i = 0; i <= n; i++) {
                float q = i / (float) n, j = i == 0 || i == n ? 0 : (r.nextFloat() - 0.5f) * half * 0.1f;
                ly[i] = top + (foot - top) * q;
                lx[i] = cx - half * (float) Math.pow(q, 0.9) + j;
                rx[i] = cx + half * (float) Math.pow(q, 0.9) + (i == 0 ? 0 : (r.nextFloat() - 0.5f) * half * 0.1f);
            }
            Path body = new Path();
            body.moveTo(cx, top);
            for (int i = 1; i <= n; i++) body.lineTo(rx[i], ly[i]);
            for (int i = n; i >= 1; i--) body.lineTo(lx[i], ly[i]);
            body.close();
            vertical(p, top, foot, blend(color, c[7], 0.16f), blend(color, c[2], 0.35f));
            k.drawPath(body, p);
            // The side facing the light
            boolean right = sunX + over > cx;
            float[] side = right ? rx : lx;
            Path face = new Path();
            face.moveTo(cx, top);
            for (int i = 1; i <= n; i++) face.lineTo(side[i], ly[i]);
            float ridgeX = cx;
            for (int i = n; i >= 1; i--) {
                ridgeX = cx + (float) Math.sin(i * 1.9 + m) * half * 0.08f * i / n + (right ? -1 : 1) * half * 0.12f * i / n;
                face.lineTo(ridgeX, ly[i]);
            }
            face.close();
            lit.setColor(alpha(blend(color, c[2], 0.75f), night ? 0.28f : 0.55f));
            k.drawPath(face, lit);
            if (snow) {
                int s = 5;
                Path cap = new Path();
                cap.moveTo(cx, top);
                for (int i = 1; i <= s; i++) cap.lineTo(rx[i], ly[i]);
                float a = lx[s], b = rx[s];
                for (int z = 1; z < 8; z++) {
                    float zx = b + (a - b) * z / 8f;
                    cap.lineTo(zx, ly[s] + (z % 2 == 1 ? 1 : -1) * amp * (0.05f + r.nextFloat() * 0.06f));
                }
                for (int i = s; i >= 1; i--) cap.lineTo(lx[i], ly[i]);
                cap.close();
                lit.setColor(alpha(night ? 0xFFB9CCD6 : 0xFFFDF8EF, night ? 0.6f : 0.92f));
                k.drawPath(cap, lit);
            }
        }
    }

    private void hills(Canvas k, Random r, float lw, float base, float amp, int color, boolean rows) {
        float a = r.nextFloat() * 6, b = r.nextFloat() * 6;
        int bands = rows ? 13 : 1;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (int band = 0; band < bands; band++) {
            Path q = new Path();
            q.moveTo(0, h);
            for (int s = 0; s <= 60; s++) {
                float x = s / 60f;
                float y = (float) (Math.sin(x * 5.2 + a) * 0.6 + Math.sin(x * 9.7 + b) * 0.25);
                // Lower rows flatten and slide sideways, which gives the curved look of planted tea.
                float drop = band * h * 0.0155f * (1 + band * 0.05f);
                float bend = (float) Math.sin(x * 7 + a + band * 0.16f) * amp * 0.05f * band;
                q.lineTo(x * lw, base - y * amp * (1 - band * 0.03f) + drop + bend * 0.5f);
            }
            q.lineTo(lw, h);
            q.close();
            int tone = !rows ? color : blend(color, band % 2 == 0 ? c[2] : c[7], band % 2 == 0 ? 0.13f - band * 0.006f : 0.2f);
            vertical(p, base - amp, h, tone, blend(tone, rows ? c[7] : c[2], rows ? 0.35f : 0.4f));
            k.drawPath(q, p);
        }
    }

    private void dunes(Canvas k, Random r, float lw, float base, float amp, int color) {
        float a = r.nextFloat() * 6;
        Path body = new Path(), shade = new Path();
        body.moveTo(0, h);
        for (int s = 0; s <= 80; s++) {
            float x = s / 80f;
            body.lineTo(x * lw, duneY(x, a, base, amp));
        }
        body.lineTo(lw, h);
        body.close();
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        vertical(p, base - amp, h, blend(color, c[2], 0.45f), color);
        k.drawPath(body, p);
        for (int d = -1; d < 3; d++) {
            float crest = (d + 0.62f - a / 6f) / 2f;
            shade.reset();
            shade.moveTo(crest * lw, duneY(crest, a, base, amp));
            for (int s = 1; s <= 24; s++) {
                float x = crest + s / 24f * 0.3f;
                shade.lineTo(x * lw, duneY(x, a, base, amp));
            }
            shade.quadTo((crest + 0.16f) * lw, base + amp * 1.5f, (crest - 0.04f) * lw, base + amp * 2.6f);
            shade.quadTo((crest + 0.05f) * lw, base + amp * 0.8f, crest * lw, duneY(crest, a, base, amp));
            shade.close();
            p.setShader(null);
            p.setColor(alpha(c[7], 0.26f));
            k.drawPath(shade, p);
        }
    }

    private float duneY(float x, float a, float base, float amp) {
        float q = x * 2 + a / 6f;
        q -= Math.floor(q);
        float up = q < 0.62f ? (float) Math.sin(q / 0.62f * Math.PI / 2) : (float) Math.cos((q - 0.62f) / 0.38f * Math.PI / 2);
        return base + amp * 0.5f - (float) Math.pow(Math.max(0, up), 1.5) * amp;
    }

    private void woods(Canvas k, Random r, float lw, float base, float amp, float tree, int color) {
        int n = 64;
        float[] y = ridge(r, base, amp, n, 0.5);
        Path q = new Path();
        q.moveTo(0, h);
        for (int i = 0; i <= n; i++) q.lineTo(lw * i / n, y[i]);
        q.lineTo(lw, h);
        q.close();
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        vertical(p, base - tree, base + h * 0.2f, color, blend(color, i(color), night ? 0.05f : 0.12f));
        k.drawPath(q, p);
        for (float x = 0; x < lw; x += tree * (0.13f + r.nextFloat() * 0.2f)) {
            int at = Math.min(n, Math.round(x / lw * n));
            pine(k, p, x, y[at] + tree * 0.1f, tree * (0.5f + r.nextFloat() * 0.55f), r);
        }
    }

    private int i(int color) {
        return blend(color, c[2], 0.5f);
    }

    private void pine(Canvas k, Paint p, float x, float y, float s, Random r) {
        Path t = new Path();
        int tiers = 6;
        float half = s * (0.17f + r.nextFloat() * 0.04f);
        t.moveTo(x, y - s);
        for (int j = 1; j <= tiers; j++) {
            float q = j / (float) tiers, yy = y - s + s * 0.93f * q;
            t.lineTo(x + half * q * (0.92f + r.nextFloat() * 0.16f), yy);
            if (j < tiers) t.lineTo(x + half * q * 0.52f, yy - s * 0.018f);
        }
        t.lineTo(x + s * 0.02f, y - s * 0.07f);
        t.lineTo(x + s * 0.02f, y + s * 0.16f);
        t.lineTo(x - s * 0.02f, y + s * 0.16f);
        t.lineTo(x - s * 0.02f, y - s * 0.08f);
        for (int j = tiers; j >= 1; j--) {
            float q = j / (float) tiers, yy = y - s + s * 0.93f * q;
            if (j < tiers) t.lineTo(x - half * q * 0.52f, yy - s * 0.018f);
            t.lineTo(x - half * q * (0.92f + r.nextFloat() * 0.16f), yy);
        }
        t.close();
        k.drawPath(t, p);
    }

    private void sand(Canvas k, float lw) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (int i = 0; i < 3; i++) {
            Path q = new Path();
            float y = h * (0.765f + i * 0.014f);
            q.moveTo(0, h);
            q.lineTo(0, y + h * 0.05f);
            q.cubicTo(lw * 0.3f, y - h * 0.03f, lw * 0.62f, y + h * 0.085f, lw, y - h * 0.012f);
            q.lineTo(lw, h);
            q.close();
            if (i == 0) p.setColor(alpha(0xFFFFFFFF, night ? 0.28f : 0.85f));
            if (i == 1) p.setColor(blend(c[6], c[5], 0.32f));
            if (i == 2) vertical(p, y, h, c[6], blend(c[6], c[7], 0.22f));
            k.drawPath(q, p);
        }
    }

    private void palm(Canvas k, float x, float y, float s, float lean) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(c[7]);
        float tx = x + s * lean, ty = y - s;
        float cx = x + s * lean * 0.25f, cy = y - s * 0.6f, b = s * 0.024f;
        Path trunk = new Path();
        trunk.moveTo(x - b * 1.3f, y);
        trunk.quadTo(cx - b, cy, tx - b * 0.5f, ty);
        trunk.lineTo(tx + b * 0.5f, ty);
        trunk.quadTo(cx + b, cy, x + b * 1.3f, y);
        trunk.close();
        k.drawPath(trunk, p);
        double[] angles = {-178, -152, -126, -72, -48, -30, -4, 22, 158};
        for (double deg : angles) {
            double a = Math.toRadians(deg);
            float len = s * 0.36f, droop = s * 0.17f;
            float ex = tx + (float) Math.cos(a) * len, ey = ty + (float) Math.sin(a) * len * 0.62f + droop;
            float mx = tx + (float) Math.cos(a) * len * 0.55f, my = ty + (float) Math.sin(a) * len * 0.95f - s * 0.02f;
            int n = 13;
            Path f = new Path();
            f.moveTo(tx, ty);
            for (int side = 0; side < 2; side++) {
                for (int z = 1; z <= n; z++) {
                    float q = side == 0 ? z / (float) n : 1 - z / (float) n;
                    float px = (1 - q) * (1 - q) * tx + 2 * q * (1 - q) * mx + q * q * ex;
                    float py = (1 - q) * (1 - q) * ty + 2 * q * (1 - q) * my + q * q * ey;
                    float wide = s * 0.062f * (float) Math.sin(Math.PI * Math.min(1, q * 0.9 + 0.08));
                    float dir = (float) Math.cos(a) >= 0 ? 1 : -1;
                    if (side == 0) {
                        f.lineTo(px, py - wide * 0.22f);
                    } else {
                        // Hanging leaflets along the lower edge
                        f.lineTo(px + dir * s * 0.014f, py + wide * 1.5f);
                        f.lineTo(px, py + wide * 0.35f);
                    }
                }
            }
            f.close();
            k.drawPath(f, p);
        }
        for (int j = 0; j < 3; j++) k.drawCircle(tx + (j - 1) * s * 0.022f, ty + s * 0.02f, s * 0.017f, p);
    }

    private void paintCloud(Random r) {
        cloud = Bitmap.createBitmap(420, 126, Bitmap.Config.ARGB_8888);
        Canvas k = new Canvas(cloud);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        int color = night ? 0xFFB9CAD4 : 0xFFFFFFFF;
        for (int i = 0; i < 26; i++) {
            float q = i / 25f, rad = 18 + 40 * (float) Math.sin(Math.PI * q) * (0.55f + r.nextFloat() * 0.45f);
            float x = 62 + q * 296, y = 84 - rad * 0.42f + r.nextFloat() * 8;
            p.setShader(new RadialGradient(x, y, rad, alpha(color, 0.42f), alpha(color, 0), Shader.TileMode.CLAMP));
            k.drawCircle(x, y, rad, p);
        }
    }

    // ---- Colour helpers ----

    private void solid(int color) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
    }

    static int alpha(int color, float a) {
        return (Math.round(Math.max(0, Math.min(1, a)) * 255) << 24) | (color & 0xFFFFFF);
    }

    static int blend(int a, int b, float t) {
        t = Math.max(0, Math.min(1, t));
        return Color.rgb(Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * t),
                Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * t),
                Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
    }
}
