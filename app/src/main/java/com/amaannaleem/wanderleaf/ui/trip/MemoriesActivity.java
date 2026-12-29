package com.amaannaleem.wanderleaf.ui.trip;

import android.content.Intent;
import android.net.Uri;
import android.widget.ImageView;
import android.widget.LinearLayout;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.FileProvider;

import com.amaannaleem.wanderleaf.R;
import com.amaannaleem.wanderleaf.data.Cloud;
import com.amaannaleem.wanderleaf.data.Doc;
import com.amaannaleem.wanderleaf.data.Media;
import com.amaannaleem.wanderleaf.data.Net;
import com.amaannaleem.wanderleaf.data.Session;
import com.amaannaleem.wanderleaf.data.Trips;
import com.amaannaleem.wanderleaf.ui.kit.Kit;
import com.amaannaleem.wanderleaf.ui.kit.Scenery;
import com.amaannaleem.wanderleaf.ui.kit.ScreenActivity;
import com.amaannaleem.wanderleaf.ui.place.MemoryMapActivity;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.textfield.TextInputEditText;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.FileInputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Photos, journal and sharing the trip. */
public class MemoriesActivity extends ScreenActivity {
    private Doc trip;

    private final ActivityResultLauncher<String> pick =
            registerForActivityResult(new ActivityResultContracts.GetMultipleContents(), uris -> {
                if (uris == null || uris.isEmpty()) return;
                Net.run(() -> {
                    List<String> names = new ArrayList<>();
                    for (Uri u : uris) names.add(Media.importPhoto(this, u));
                    return names;
                }, (names, e) -> {
                    if (e != null) {
                        Kit.toast(this, Kit.reason(e));
                        return;
                    }
                    for (String n : names) store(new Doc("memory").set("file", n));
                    refresh();
                });
            });

    @Override
    protected int sceneType() {
        return Scenery.BEACH;
    }

    private void store(Doc m) {
        Doc t = trip == null ? doc("trip") : trip;
        m.tripId = t.id;
        m.owner = Session.uid();
        if (!m.has("date")) m.set("date", LocalDate.now().toString());
        m.set("by", Session.name());
        db().save(m);
        Cloud.sync(this, (ok, e) -> { });
    }

    @Override
    protected void build() {
        trip = doc("trip");
        if (trip == null) {
            finish();
            return;
        }
        head("Memories", trip.str("name"));
        List<Doc> photos = new ArrayList<>(), notes = new ArrayList<>();
        for (Doc m : db().inTrip("memory", trip.id)) (m.str("file").isEmpty() ? notes : photos).add(m);
        photos.removeIf(p -> !Media.file(this, p.str("file")).exists());
        Kit row = k.across(4);
        row.share(row.plainButton("Photos", R.drawable.ic_photo, R.color.leaf, R.color.on_leaf, () -> pick.launch("image/*")), 10);
        row.share(row.plainButton("Write", R.drawable.ic_journal, R.color.leaf_soft, R.color.ink, () -> write(null)), 0);
        k.soft("Memory map", R.drawable.ic_map, () -> open(MemoryMapActivity.class, "trip", trip.id));
        if (photos.isEmpty() && notes.isEmpty()) {
            k.empty(Scenery.BEACH, "Keep the good days", "Add photos and write down what you want to remember.", null, null);
        }
        if (!photos.isEmpty()) {
            k.section("Photos");
            for (int i = 0; i < photos.size(); i += 2) {
                Kit r = k.across(i == 0 ? 12 : 10);
                r.share(photo(photos.get(i)), 10);
                if (i + 1 < photos.size()) r.share(photo(photos.get(i + 1)), 0);
                else r.share(new android.view.View(this), 0);
            }
            k.note(Cloud.ready() ? "Everyone in this trip can see these photos after the next sync." : "Photos stay on this phone.");
        }
        if (!notes.isEmpty()) {
            k.section("Journal");
            for (Doc n : notes) {
                Kit c = k.card(R.color.surface, () -> write(n));
                c.wide(c.label(Trips.nice(Trips.date(n.str("date"))) + "  ·  " + n.str("by"), 13, R.color.leaf, R.font.body_bold), 0);
                if (!n.str("title").isEmpty()) c.wide(c.label(n.str("title"), 20, R.color.ink, R.font.display), 4);
                c.text(n.str("text"));
            }
        }
        k.soft("Share trip", R.drawable.ic_share, () -> share(photos));
    }

    private MaterialCardView photo(Doc p) {
        MaterialCardView m = k.cardView(R.color.surface_soft);
        ImageView v = new ImageView(this);
        v.setScaleType(ImageView.ScaleType.CENTER_CROP);
        v.setContentDescription("Photo from " + Trips.nice(Trips.date(p.str("date"))));
        Media.show(v, p.str("file"), 600);
        m.addView(v, new android.widget.FrameLayout.LayoutParams(-1, k.dp(170)));
        Kit.tap(m, () -> Kit.sheet(this, Trips.nice(Trips.date(p.str("date"))), (s, d) -> {
            ImageView big = new ImageView(this);
            big.setAdjustViewBounds(true);
            Media.show(big, p.str("file"), 1600);
            s.wide(big, 10);
            if (!p.str("title").isEmpty()) s.wide(s.label(p.str("title"), 20, R.color.ink, R.font.display), 10);
            if (!p.str("text").isEmpty()) s.text(p.str("text"));
            s.soft(p.has("lat") ? "Show on the map" : "Add to the map", R.drawable.ic_map, () -> {
                d.dismiss();
                open(MemoryMapActivity.class, "trip", trip.id, "place", p.id);
            });
            s.danger("Delete photo", R.drawable.ic_delete, () -> {
                d.dismiss();
                Media.file(this, p.str("file")).delete();
                db().delete(p);
                refresh();
            });
        }));
        return m;
    }

    private void write(Doc old) {
        Kit.sheet(this, old == null ? "New journal page" : "Edit page", (s, d) -> {
            Doc n = old == null ? new Doc("memory") : old;
            TextInputEditText title = s.field("Title (optional)", n.str("title"));
            TextInputEditText text = s.area("What happened today?", n.str("text"));
            text.setMinLines(6);
            s.button("Save", R.drawable.ic_check, () -> {
                if (Kit.val(text).isEmpty() && !Kit.wrong(text, "Write something first")) return;
                n.set("title", Kit.val(title)).set("text", Kit.val(text));
                if (old == null) {
                    store(n);
                } else {
                    db().save(n);
                    Cloud.sync(this, (ok, e) -> { });
                }
                d.dismiss();
                refresh();
            });
            if (old != null) s.soft(n.has("lat") ? "Show on the map" : "Add to the map", R.drawable.ic_map, () -> {
                if (Kit.val(text).isEmpty() && !Kit.wrong(text, "Write something first")) return;
                db().save(n.set("title", Kit.val(title)).set("text", Kit.val(text)));
                d.dismiss();
                open(MemoryMapActivity.class, "trip", trip.id, "place", n.id);
            });
            if (old != null) s.danger("Delete page", R.drawable.ic_delete, () -> {
                db().delete(n);
                d.dismiss();
                refresh();
            });
        });
    }

    /** Shares a summary and up to ten photos. Budget, documents and journal stay private. */
    private void share(List<Doc> photos) {
        StringBuilder text = new StringBuilder(trip.str("name") + "\n" + trip.str("place") + "\n" + Trips.range(trip) + "\n");
        List<Doc> stops = db().inTrip("stop", trip.id);
        stops.sort((a, b) -> a.integer("day") != b.integer("day") ? a.integer("day") - b.integer("day")
                : Double.compare(a.num("order"), b.num("order")));
        int day = -1;
        for (Doc s : stops) {
            if (s.integer("day") != day) {
                day = s.integer("day");
                text.append("\nDay ").append(day + 1).append("\n");
            }
            text.append("• ").append(s.str("title")).append("\n");
        }
        text.append("\nPlanned with Wanderleaf");
        Net.run(() -> {
            File dir = new File(getCacheDir(), "share");
            dir.mkdirs();
            ArrayList<Uri> out = new ArrayList<>();
            for (Doc p : photos.subList(0, Math.min(10, photos.size()))) {
                File to = new File(dir, "photo" + out.size() + ".jpg");
                try (InputStream in = new FileInputStream(Media.file(this, p.str("file")));
                     FileOutputStream o = new FileOutputStream(to)) {
                    o.write(Net.bytes(in));
                }
                out.add(FileProvider.getUriForFile(this, getPackageName() + ".files", to));
            }
            return out;
        }, (uris, e) -> {
            if (gone()) return;
            if (e != null) {
                Kit.toast(this, Kit.reason(e));
                return;
            }
            Intent i = new Intent(uris.isEmpty() ? Intent.ACTION_SEND : Intent.ACTION_SEND_MULTIPLE);
            i.setType(uris.isEmpty() ? "text/plain" : "image/jpeg").putExtra(Intent.EXTRA_TEXT, text.toString());
            if (!uris.isEmpty()) {
                i.putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                android.content.ClipData clip = android.content.ClipData.newRawUri("", uris.get(0));
                for (int n = 1; n < uris.size(); n++) clip.addItem(new android.content.ClipData.Item(uris.get(n)));
                i.setClipData(clip);
            }
            startActivity(Intent.createChooser(i, null));
        });
    }
}