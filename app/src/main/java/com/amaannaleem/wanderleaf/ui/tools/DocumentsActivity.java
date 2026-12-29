package com.amaannaleem.wanderleaf.ui.tools;

import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.InputType;
import android.view.WindowManager;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;

import com.amaannaleem.wanderleaf.R;
import com.amaannaleem.wanderleaf.data.Doc;
import com.amaannaleem.wanderleaf.data.Media;
import com.amaannaleem.wanderleaf.data.Net;
import com.amaannaleem.wanderleaf.data.Prefs;
import com.amaannaleem.wanderleaf.data.Session;
import com.amaannaleem.wanderleaf.data.Trips;
import com.amaannaleem.wanderleaf.data.Vault;
import com.amaannaleem.wanderleaf.ui.kit.Kit;
import com.amaannaleem.wanderleaf.ui.kit.Scenery;
import com.amaannaleem.wanderleaf.ui.kit.ScreenActivity;
import com.google.android.material.textfield.TextInputEditText;

import java.io.FileOutputStream;
import java.util.List;
import java.util.UUID;

/** Tickets, bookings, passport and visa copies. Encrypted, behind a PIN, and never uploaded. */
public class DocumentsActivity extends ScreenActivity {
    private static final String[] TYPES = {"Ticket", "Booking", "Passport", "Visa", "Insurance", "Other"};
    private static final int[] ICONS = {R.drawable.ic_ticket, R.drawable.ic_hotel, R.drawable.ic_passport, R.drawable.ic_doc,
            R.drawable.ic_privacy, R.drawable.ic_doc};
    private static final int PIN = InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD;
    private static long openUntil;
    private boolean prompted;

    private final ActivityResultLauncher<String[]> pick =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                extend();
                if (uri != null) details(uri);
            });

    static boolean unlocked() {
        return SystemClock.elapsedRealtime() < openUntil;
    }

    /** Stays open for two minutes of use, then asks again. */
    static void extend() {
        openUntil = SystemClock.elapsedRealtime() + 120_000;
    }

    public static void lock() {
        openUntil = 0;
    }

    private static String key(String name) {
        return name + "_" + Session.uid();
    }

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
        head("Documents", "Locked, encrypted and only on this phone");
        Kit.gone(fab, true);
        if (Prefs.get(key("pin"), "").isEmpty()) makePin();
        else if (!unlocked()) askPin();
        else list();
    }

    private void makePin() {
        k.empty(Scenery.FOREST, "Make a PIN first", "It protects your passport, visa and tickets. Choose 4 to 8 numbers.", null, null);
        TextInputEditText a = k.field("New PIN", "", PIN), b = k.field("Repeat PIN", "", PIN);
        k.button("Lock my documents", R.drawable.ic_lock, () -> {
            String p = Kit.val(a);
            if ((p.length() < 4 || p.length() > 8) && !Kit.wrong(a, "Use 4 to 8 numbers")) return;
            if (!p.equals(Kit.val(b)) && !Kit.wrong(b, "The two PINs are different")) return;
            Net.run(() -> Vault.hash(p), (h, e) -> {
                if (e != null) {
                    Kit.toast(this, Kit.reason(e));
                    return;
                }
                Prefs.put(key("pin"), h);
                extend();
                refresh();
            });
        });
    }

    private void askPin() {
        k.title("Enter your PIN");
        TextInputEditText pin = k.field("PIN", "", PIN);
        k.button("Unlock", R.drawable.ic_lock, () -> {
            long wait = Prefs.num(key("pin_wait")) - System.currentTimeMillis();
            if (wait > 0) {
                Kit.wrong(pin, "Too many tries. Wait " + (wait / 1000 + 1) + " seconds.");
                return;
            }
            String p = Kit.val(pin), stored = Prefs.get(key("pin"), "");
            Net.run(() -> Vault.matches(p, stored), (ok, e) -> {
                if (Boolean.TRUE.equals(ok)) {
                    Prefs.remove(key("pin_tries"));
                    extend();
                    refresh();
                    return;
                }
                long n = Prefs.num(key("pin_tries")) + 1;
                Prefs.put(key("pin_tries"), n);
                if (n % 5 == 0) Prefs.put(key("pin_wait"), System.currentTimeMillis() + 30_000L * (n / 5));
                pin.setText("");
                Kit.wrong(pin, "Wrong PIN");
            });
        });
        boolean finger = BiometricManager.from(this).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK)
                == BiometricManager.BIOMETRIC_SUCCESS;
        if (finger && Prefs.on(key("finger"), false)) {
            k.soft("Use fingerprint or face", R.drawable.ic_fingerprint, this::finger);
            if (!prompted) {
                prompted = true;
                finger();
            }
        }
        forgot();
    }

    private void forgot() {
        k.soft("Forgot PIN", R.drawable.ic_help, () -> Kit.ask(this, "Start again?",
                "The PIN cannot be recovered. You can make a new one, but all documents saved here are deleted.", "Delete and start again", () -> {
                    for (Doc d : db().owned("document", Session.uid())) remove(d);
                    Prefs.remove(key("pin"));
                    Prefs.remove(key("pin_tries"));
                    Prefs.put(key("finger"), false);
                    refresh();
                }));
    }

    private void finger() {
        new BiometricPrompt(this, ContextCompat.getMainExecutor(this), new BiometricPrompt.AuthenticationCallback() {
            @Override
            public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult r) {
                extend();
                refresh();
            }
        }).authenticate(new BiometricPrompt.PromptInfo.Builder().setTitle("Unlock your documents")
                .setNegativeButtonText("Use PIN").setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK).build());
    }

    private void list() {
        extend();
        fab("Add document", R.drawable.ic_add, () -> {
            extend();
            pick.launch(new String[]{"image/*", "application/pdf"});
        });
        String tripId = getIntent().getStringExtra("trip");
        List<Doc> all = db().owned("document", Session.uid());
        if (tripId != null) all.removeIf(d -> !d.tripId.equals(tripId) && !d.tripId.isEmpty());
        if (all.isEmpty()) {
            k.empty(Scenery.FOREST, "No documents yet", "Add photos or PDF files of your tickets, bookings, passport and visa.", null, null);
        }
        for (int i = 0; i < TYPES.length; i++) {
            Kit c = null;
            for (Doc d : all) {
                if (!d.str("type").equals(TYPES[i])) continue;
                if (c == null) {
                    k.section(TYPES[i]);
                    c = k.card();
                }
                Doc trip = d.tripId.isEmpty() ? null : db().find(d.tripId);
                c.item(ICONS[i], d.str("name"), trip == null ? "For all trips" : trip.str("name"),
                        c.iconButton(R.drawable.ic_delete, "Delete " + d.str("name"), R.color.berry, () ->
                                Kit.ask(this, "Delete this document?", d.str("name"), "Delete", () -> {
                                    remove(d);
                                    refresh();
                                })), () -> open(DocViewerActivity.class, "doc", d.id));
            }
        }
        boolean can = BiometricManager.from(this).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK)
                == BiometricManager.BIOMETRIC_SUCCESS;
        if (can) {
            k.section("Lock");
            k.toggle(R.drawable.ic_fingerprint, "Fingerprint or face", "Unlock without typing the PIN",
                    Prefs.on(key("finger"), false), on -> Prefs.put(key("finger"), on));
        }
        k.soft("Lock now", R.drawable.ic_lock, () -> {
            lock();
            finish();
        });
        k.note("These files are not part of sync or backup. Keep the originals safe.");
    }

    private void remove(Doc d) {
        Media.file(this, d.str("file")).delete();
        db().erase("id=?", d.id);
    }

    private void details(Uri uri) {
        String mime = getContentResolver().getType(uri);
        boolean pdf = "application/pdf".equals(mime);
        Kit.sheet(this, "Add document", (s, d) -> {
            int[] type = {0};
            s.chips(TYPES, 0, i -> type[0] = i);
            TextInputEditText name = s.field("Name", "");
            s.button("Save safely", R.drawable.ic_lock, () -> {
                if (Kit.val(name).isEmpty() && !Kit.wrong(name, "Give the document a name")) return;
                String label = Kit.val(name), trip = getIntent().getStringExtra("trip");
                Net.run(() -> {
                    byte[] plain = Media.read(getApplicationContext(), uri);
                    if (plain.length > 25_000_000) throw new Exception("This file is larger than 25 MB");
                    String file = UUID.randomUUID() + ".enc";
                    try (FileOutputStream out = new FileOutputStream(Media.file(getApplicationContext(), file))) {
                        out.write(Vault.encrypt(plain));
                    }
                    return file;
                }, (file, e) -> {
                    if (e != null) {
                        Kit.wrong(name, Kit.reason(e));
                        return;
                    }
                    Doc doc = new Doc("document");
                    doc.owner = Session.uid();
                    doc.tripId = trip == null ? "" : trip;
                    db().save(doc.set("name", label).set("type", TYPES[type[0]]).set("file", file).set("pdf", pdf));
                    d.dismiss();
                    extend();
                    refresh();
                });
            });
        });
    }
}
