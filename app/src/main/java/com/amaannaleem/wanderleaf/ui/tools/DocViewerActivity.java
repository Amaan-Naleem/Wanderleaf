package com.amaannaleem.wanderleaf.ui.tools;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.pdf.PdfRenderer;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.view.WindowManager;
import android.widget.ImageView;

import androidx.annotation.Nullable;

import com.amaannaleem.wanderleaf.data.Doc;
import com.amaannaleem.wanderleaf.data.Media;
import com.amaannaleem.wanderleaf.data.Net;
import com.amaannaleem.wanderleaf.data.Session;
import com.amaannaleem.wanderleaf.data.Vault;
import com.amaannaleem.wanderleaf.ui.kit.Kit;
import com.amaannaleem.wanderleaf.ui.kit.Scenery;
import com.amaannaleem.wanderleaf.ui.kit.ScreenActivity;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

/** Opens a locked document inside the app. Screenshots are blocked. */
public class DocViewerActivity extends ScreenActivity {
    @Override
    protected void onCreate(@Nullable Bundle b) {
        super.onCreate(b);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE);
    }

    @Override
    protected int sceneType() {
        return Scenery.FOREST;
    }

    @Override
    protected void build() {
        Doc d = doc("doc");
        if (d == null || !d.owner.equals(Session.uid()) || !DocumentsActivity.unlocked()) {
            finish();
            return;
        }
        DocumentsActivity.extend();
        title.setText(d.str("name"));
        sub.setText(com.amaannaleem.wanderleaf.ui.kit.I18n.t(d.str("type")));
        k.loading("Unlocking...");
        int width = getResources().getDisplayMetrics().widthPixels;
        Net.run(() -> pages(d, width), (pages, e) -> {
            if (gone()) return;
            k.clear();
            if (e != null) {
                k.error("This file could not be opened.", this::refresh);
                return;
            }
            for (Bitmap p : pages) {
                ImageView v = new ImageView(this);
                v.setAdjustViewBounds(true);
                v.setImageBitmap(p);
                v.setContentDescription(d.str("name"));
                k.wide(v, 10);
            }
        });
    }

    private List<Bitmap> pages(Doc d, int width) throws Exception {
        List<Bitmap> out = new ArrayList<>();
        byte[] plain = Vault.decrypt(Net.bytes(new FileInputStream(Media.file(this, d.str("file")))));
        if (!d.bool("pdf")) {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(plain, 0, plain.length, o);
            o.inSampleSize = Math.max(1, Integer.highestOneBit(Math.max(1, o.outWidth / 2000)));
            o.inJustDecodeBounds = false;
            Bitmap b = BitmapFactory.decodeByteArray(plain, 0, plain.length, o);
            if (b == null) throw new Exception("Not a picture");
            out.add(b);
            return out;
        }
        File temp = File.createTempFile("page", null, getCacheDir());
        try (FileOutputStream f = new FileOutputStream(temp)) {
            f.write(plain);
        }
        try (ParcelFileDescriptor fd = ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_READ_ONLY)) {
            // The open handle keeps working, so the unlocked copy leaves the storage right away.
            temp.delete();
            PdfRenderer r = new PdfRenderer(fd);
            for (int i = 0; i < Math.min(20, r.getPageCount()); i++) {
                PdfRenderer.Page p = r.openPage(i);
                Bitmap b = Bitmap.createBitmap(width, Math.max(1, width * p.getHeight() / p.getWidth()), Bitmap.Config.ARGB_8888);
                b.eraseColor(0xFFFFFFFF);
                p.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                p.close();
                out.add(b);
            }
            r.close();
        } finally {
            temp.delete();
        }
        return out;
    }
}
