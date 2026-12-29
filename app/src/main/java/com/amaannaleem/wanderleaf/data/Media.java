package com.amaannaleem.wanderleaf.data;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.widget.ImageView;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;

/** Photos kept in the app's private folder. */
public final class Media {
    private Media() {
    }

    /** Only the last part of the name is used, so a synced record can never point outside the folder. */
    public static File file(Context c, String name) {
        return new File(c.getFilesDir(), "media_" + new File(name).getName());
    }

    public static byte[] read(Context c, Uri uri) throws IOException {
        InputStream in = c.getContentResolver().openInputStream(uri);
        if (in == null) throw new IOException("The file could not be opened");
        return Net.bytes(in);
    }

    /** Copies a picked photo into the app, turned the right way up and at a sensible size. */
    public static String importPhoto(Context c, Uri uri) throws IOException {
        byte[] data = read(c, uri);
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(data, 0, data.length, o);
        o.inSampleSize = sample(o, 1600);
        o.inJustDecodeBounds = false;
        Bitmap b = BitmapFactory.decodeByteArray(data, 0, data.length, o);
        if (b == null) throw new IOException("This photo could not be read");
        int turn = 0;
        int e = new ExifInterface(new ByteArrayInputStream(data))
                .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
        if (e == ExifInterface.ORIENTATION_ROTATE_90) turn = 90;
        if (e == ExifInterface.ORIENTATION_ROTATE_180) turn = 180;
        if (e == ExifInterface.ORIENTATION_ROTATE_270) turn = 270;
        if (turn != 0) {
            Matrix m = new Matrix();
            m.postRotate(turn);
            b = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
        }
        String name = UUID.randomUUID() + ".jpg";
        try (FileOutputStream out = new FileOutputStream(file(c, name))) {
            b.compress(Bitmap.CompressFormat.JPEG, 86, out);
        }
        return name;
    }

    private static int sample(BitmapFactory.Options o, int max) {
        int s = 1;
        while (Math.max(o.outWidth, o.outHeight) / (s * 2) >= max) s *= 2;
        return s;
    }

    public static Bitmap load(File f, int max) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getPath(), o);
        o.inSampleSize = sample(o, max);
        o.inJustDecodeBounds = false;
        return BitmapFactory.decodeFile(f.getPath(), o);
    }

    /** A smaller copy for syncing. Firestore records must stay under 1 MB. */
    public static byte[] small(File f) {
        Bitmap b = load(f, 1000);
        if (b == null) return null;
        float k = Math.min(1f, 1280f / Math.max(b.getWidth(), b.getHeight()));
        if (k < 1) b = Bitmap.createScaledBitmap(b, Math.round(b.getWidth() * k), Math.round(b.getHeight() * k), true);
        for (int quality = 76; quality >= 30; quality -= 15) {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            b.compress(Bitmap.CompressFormat.JPEG, quality, out);
            if (out.size() < 700_000) return out.toByteArray();
        }
        return null;
    }

    /** Shows a picture from the web and keeps a copy in the cache. */
    public static void web(ImageView v, String url) {
        File f = new File(v.getContext().getCacheDir(), "web_" + Integer.toHexString(url.hashCode()) + ".img");
        v.setTag(url);
        Net.run(() -> {
            if (!f.exists()) {
                byte[] data = Net.download(url);
                File part = new File(f.getPath() + ".part");
                try (FileOutputStream out = new FileOutputStream(part)) {
                    out.write(data);
                }
                if (!part.renameTo(f)) throw new IOException("The picture could not be saved");
            }
            return load(f, 900);
        }, (b, e) -> {
            if (b == null || !url.equals(v.getTag())) return;
            v.setAlpha(0f);
            v.setImageBitmap(b);
            v.animate().alpha(1f).setDuration(260).start();
        });
    }

    public static void show(ImageView v, String name, int max) {
        File f = file(v.getContext(), name);
        v.setTag(name);
        Net.run(() -> load(f, max), (b, e) -> {
            if (b == null || !name.equals(v.getTag())) return;
            v.setAlpha(0f);
            v.setImageBitmap(b);
            v.animate().alpha(1f).setDuration(260).start();
        });
    }
}
