package com.amaannaleem.wanderleaf.ui.trip;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;

import androidx.core.content.res.ResourcesCompat;

import com.amaannaleem.wanderleaf.R;
import com.amaannaleem.wanderleaf.data.Db;
import com.amaannaleem.wanderleaf.data.Doc;
import com.amaannaleem.wanderleaf.data.Reminders;
import com.amaannaleem.wanderleaf.data.Trips;
import com.amaannaleem.wanderleaf.ui.kit.Scenery;

import java.io.File;
import java.io.FileOutputStream;
import java.util.List;

/** Draws a trip as an A4 PDF: a cover picture, the plan for each day and, if wanted, the spending. */
public final class TripPdf {
    private static final int W = 595, H = 842, M = 44, INK = 0xFF14261D, SOFT = 0xFF55685C, LEAF = 0xFF1D6B49;
    private final PdfDocument pdf = new PdfDocument();
    private final Typeface display, body, bold;
    private PdfDocument.Page page;
    private Canvas k;
    private int number;
    private float y;

    private TripPdf(Context c) {
        display = ResourcesCompat.getFont(c, R.font.display);
        body = ResourcesCompat.getFont(c, R.font.body);
        bold = ResourcesCompat.getFont(c, R.font.body_bold);
    }

    /** Call this away from the main thread. */
    public static File make(Context c, Doc trip, boolean budget) throws Exception {
        TripPdf p = new TripPdf(c);
        try {
            p.draw(c, trip, budget);
            File dir = new File(c.getCacheDir(), "share");
            dir.mkdirs();
            String name = trip.str("name").replaceAll("[^\\p{L}\\p{M}\\p{N} _-]", "").trim();
            File out = new File(dir, (name.isEmpty() ? "Trip" : name) + ".pdf");
            try (FileOutputStream o = new FileOutputStream(out)) {
                p.pdf.writeTo(o);
            }
            return out;
        } finally {
            p.pdf.close();
        }
    }

    private void newPage() {
        if (page != null) endPage();
        page = pdf.startPage(new PdfDocument.PageInfo.Builder(W, H, ++number).create());
        k = page.getCanvas();
        y = M;
    }

    private void endPage() {
        TextPaint p = paint(body, 9, SOFT);
        k.drawText("Made with Wanderleaf", M, H - 22, p);
        String n = String.valueOf(number);
        k.drawText(n, W - M - p.measureText(n), H - 22, p);
        pdf.finishPage(page);
    }

    private TextPaint paint(Typeface f, float size, int color) {
        TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(f);
        p.setTextSize(size);
        p.setColor(color);
        return p;
    }

    private void room(float need) {
        if (y + need > H - 50) newPage();
    }

    private float text(String s, float x, float width, Typeface f, float size, int color, float after) {
        if (s.isEmpty()) return 0;
        StaticLayout l = new StaticLayout(s, paint(f, size, color), (int) width, Layout.Alignment.ALIGN_NORMAL, 1.12f, 0, false);
        // A long note is split line by line, so it can never run off the page.
        float used = 0;
        if (l.getHeight() < H - 150) {
            room(l.getHeight());
            k.save();
            k.translate(x, y);
            l.draw(k);
            k.restore();
            used = l.getHeight();
            y += used + after;
            return used;
        }
        for (int i = 0; i < l.getLineCount(); i++) {
            text(s.substring(l.getLineStart(i), l.getLineEnd(i)).trim(), x, width + 20, f, size, color, 0);
        }
        y += after;
        return used;
    }

    private void draw(Context c, Doc t, boolean budget) {
        newPage();
        int hero = 250;
        Scenery s = new Scenery(t.integer("scene"), W * 2, hero * 2, false, t.id.hashCode() & 0xFF);
        Bitmap b = Bitmap.createBitmap(W * 2, hero * 2, Bitmap.Config.ARGB_8888);
        s.draw(new Canvas(b), 8f, 1f, 0f);
        s.recycle();
        k.drawBitmap(b, null, new RectF(0, 0, W, hero), new Paint(Paint.FILTER_BITMAP_FLAG));
        y = hero + 26;
        text(t.str("name"), M, W - 2 * M, display, 30, INK, 4);
        text(t.str("place"), M, W - 2 * M, body, 14, SOFT, 2);
        text(Trips.range(t), M, W - 2 * M, body, 14, SOFT, 2);
        text(String.join(", ", Trips.people(t)), M, W - 2 * M, body, 12, SOFT, 14);

        List<Doc> stops = Db.get(c).inTrip("stop", t.id);
        stops.sort((x, z) -> Double.compare(x.num("order"), z.num("order")));
        for (int day = 0; day < Trips.days(t); day++) {
            room(70);
            y += 10;
            Paint line = new Paint();
            line.setColor(0xFFD5DFCD);
            k.drawRect(M, y, W - M, y + 1, line);
            y += 12;
            text("Day " + (day + 1) + "  ·  " + Trips.nice(Trips.start(t).plusDays(day)), M, W - 2 * M, display, 18, LEAF, 8);
            boolean any = false;
            for (Doc p : stops) {
                if (p.integer("day") != day) continue;
                any = true;
                room(46);
                k.drawText(Reminders.time(p).toString(), M, y + 11, paint(bold, 11.5f, LEAF));
                text(p.str("title"), M + 52, W - 2 * M - 52, bold, 12.5f, INK, 1);
                text(p.str("place"), M + 52, W - 2 * M - 52, body, 11, SOFT, 1);
                text(p.str("note"), M + 52, W - 2 * M - 52, body, 11, SOFT, 0);
                y += 9;
            }
            if (!any) text("Free day", M + 52, W - 2 * M - 52, body, 12, SOFT, 6);
        }
        if (budget) money(c, t);
        endPage();
    }

    private void money(Context c, Doc t) {
        newPage();
        String cur = t.str("currency");
        text("Budget", M, W - 2 * M, display, 24, INK, 10);
        double spent = Trips.spent(t), total = t.num("budget");
        row("Spent", Trips.money(spent, cur), true);
        if (total > 0) {
            row("Budget", Trips.money(total, cur), false);
            row(spent > total ? "Over budget" : "Left", Trips.money(Math.abs(total - spent), cur), false);
        }
        List<Doc> all = Db.get(c).inTrip("expense", t.id);
        all.sort((a, b) -> a.str("date").compareTo(b.str("date")));
        y += 14;
        text("Expenses", M, W - 2 * M, display, 18, LEAF, 8);
        for (Doc e : all) {
            row(Trips.nice(Trips.date(e.str("date"))) + "  ·  " + e.str("title") + "  ·  " + e.str("payer"), Trips.money(e.num("amount"), cur), false);
        }
        List<Object[]> owed = Trips.settle(all);
        if (owed.isEmpty()) return;
        y += 14;
        room(60);
        text("Settle up", M, W - 2 * M, display, 18, LEAF, 8);
        for (Object[] o : owed) row(o[0] + " pays " + o[1], Trips.money((double) o[2], cur), false);
    }

    private void row(String left, String right, boolean strong) {
        room(24);
        TextPaint p = paint(strong ? bold : body, 12, INK);
        k.drawText(right, W - M - p.measureText(right), y + 11, p);
        text(left, M, W - 2 * M - p.measureText(right) - 16, strong ? bold : body, 12, INK, 6);
    }
}
