package com.amaannaleem.wanderleaf.ui.place;

import android.app.DownloadManager;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.widget.TextView;

import com.amaannaleem.wanderleaf.R;
import com.amaannaleem.wanderleaf.data.Prefs;
import com.amaannaleem.wanderleaf.ui.kit.Kit;
import com.amaannaleem.wanderleaf.ui.kit.Scenery;
import com.amaannaleem.wanderleaf.ui.kit.ScreenActivity;

import java.io.File;

/** Whole-country maps from mapsforge.org, made from OpenStreetMap data for offline use. */
public class OfflineMapsActivity extends ScreenActivity {
    private static final String SITE = "https://download.mapsforge.org/maps/v5/";
    private static final String[][] LIST = {
            {"Sri Lanka", "asia/sri-lanka", "138 MB"}, {"Maldives", "asia/maldives", "6 MB"}, {"India", "asia/india", "1.5 GB"},
            {"Nepal", "asia/nepal", "378 MB"}, {"Bangladesh", "asia/bangladesh", "400 MB"}, {"Bhutan", "asia/bhutan", "23 MB"},
            {"Pakistan", "asia/pakistan", "189 MB"}, {"Thailand", "asia/thailand", "299 MB"},
            {"Malaysia, Singapore, Brunei", "asia/malaysia-singapore-brunei", "217 MB"}, {"Indonesia", "asia/indonesia", "1.7 GB"},
            {"Vietnam", "asia/vietnam", "278 MB"}, {"Cambodia", "asia/cambodia", "43 MB"}, {"Laos", "asia/laos", "59 MB"},
            {"Philippines", "asia/philippines", "563 MB"}, {"Japan", "asia/japan", "1.6 GB"},
            {"South Korea", "asia/south-korea", "262 MB"}, {"Taiwan", "asia/taiwan", "243 MB"},
            {"Gulf states (UAE, Qatar, Saudi Arabia...)", "asia/gcc-states", "313 MB"}, {"Turkey", "europe/turkey", "586 MB"},
            {"Great Britain", "europe/great-britain", "1.5 GB"}, {"Ireland", "europe/ireland-and-northern-ireland", "323 MB"},
            {"France", "europe/france", "3.3 GB"}, {"Germany", "europe/germany", "3.0 GB"}, {"Italy", "europe/italy", "1.6 GB"},
            {"Spain", "europe/spain", "1.1 GB"}, {"Portugal", "europe/portugal", "365 MB"}, {"Greece", "europe/greece", "256 MB"},
            {"Switzerland", "europe/switzerland", "319 MB"}, {"Austria", "europe/austria", "528 MB"},
            {"Netherlands", "europe/netherlands", "903 MB"}, {"Belgium", "europe/belgium", "499 MB"},
            {"Norway", "europe/norway", "1.7 GB"}, {"Sweden", "europe/sweden", "792 MB"}, {"Iceland", "europe/iceland", "92 MB"},
            {"Georgia", "europe/georgia", "89 MB"}};
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected int sceneType() {
        return Scenery.MOUNTAINS;
    }

    private DownloadManager manager() {
        return (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
    }

    private static String name(String[] m) {
        return m[1].substring(m[1].indexOf('/') + 1);
    }

    @Override
    protected void build() {
        handler.removeCallbacksAndMessages(null);
        head("Offline maps", "Find your way without a signal");
        File dir = getExternalFilesDir("maps");
        if (dir == null) {
            k.note("The phone's storage is not available right now.");
            return;
        }
        k.toggle(R.drawable.ic_offline, "Always use offline maps", "Saves mobile data", Prefs.on("offline_maps", false),
                on -> Prefs.put("offline_maps", on));
        k.note("Downloaded maps are used automatically when there is no internet. Download over Wi-Fi: the files are large.");
        Kit have = null, get = null;
        for (int pass = 0; pass < 2; pass++) {
            for (String[] m : LIST) {
                File f = new File(dir, name(m) + ".map");
                boolean mine = f.exists();
                if (pass == 0 && mine) {
                    if (have == null) {
                        k.section("On this phone");
                        have = k.card();
                    }
                    have.item(R.drawable.ic_map, m[0], m[2], have.iconButton(R.drawable.ic_delete, "Delete " + m[0], R.color.berry, () ->
                            Kit.ask(this, "Delete this map?", m[0], "Delete", () -> {
                                f.delete();
                                refresh();
                            })), null);
                }
                if (pass == 1 && !mine) {
                    if (get == null) {
                        k.section("Available maps");
                        get = k.card();
                    }
                    long id = Prefs.num("dl_" + name(m));
                    if (id != 0) {
                        TextView v = get.label("", 13.5f, R.color.leaf, R.font.body_bold);
                        get.item(R.drawable.ic_download, m[0], "Tap to cancel", v, () -> {
                            manager().remove(id);
                            Prefs.remove("dl_" + name(m));
                            refresh();
                        });
                        watch(id, m, v);
                    } else {
                        get.item(R.drawable.ic_download, m[0], m[2], null, () ->
                                Kit.ask(this, "Download map?", m[0] + ", " + m[2], "Download", () -> start(m)));
                    }
                }
            }
        }
        k.note("Map files: mapsforge.org. Map data © OpenStreetMap contributors.");
    }

    private void start(String[] m) {
        new File(getExternalFilesDir("maps"), name(m) + ".part").delete();
        long id = manager().enqueue(new DownloadManager.Request(Uri.parse(SITE + m[1] + ".map")).setTitle("Map of " + m[0])
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
                .setDestinationInExternalFilesDir(this, "maps", name(m) + ".part"));
        Prefs.put("dl_" + name(m), id);
        refresh();
    }

    /** The file keeps the ending .part until it is complete, so the map never opens half a file. */
    private void watch(long id, String[] m, TextView v) {
        try (Cursor c = manager().query(new DownloadManager.Query().setFilterById(id))) {
            if (c == null || !c.moveToFirst()) {
                Prefs.remove("dl_" + name(m));
                handler.post(this::refresh);
                return;
            }
            int state = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
            long now = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));
            long all = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES));
            if (state == DownloadManager.STATUS_SUCCESSFUL) {
                File dir = getExternalFilesDir("maps");
                boolean ok = new File(dir, name(m) + ".part").renameTo(new File(dir, name(m) + ".map"));
                Prefs.remove("dl_" + name(m));
                if (!ok) Kit.toast(this, "The map could not be saved. Please download it again.");
                manager().remove(id);
                handler.post(this::refresh);
                return;
            }
            if (state == DownloadManager.STATUS_FAILED) {
                manager().remove(id);
                Prefs.remove("dl_" + name(m));
                Kit.toast(this, "The download failed. Check your storage and internet, then try again.");
                handler.post(this::refresh);
                return;
            }
            v.setText(all > 0 ? now * 100 / all + "%" : "...");
        }
        handler.postDelayed(() -> watch(id, m, v), 1200);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacksAndMessages(null);
    }
}
