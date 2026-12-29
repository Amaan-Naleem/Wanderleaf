package com.amaannaleem.wanderleaf.ui.account;

import android.content.Intent;
import android.view.Gravity;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.amaannaleem.wanderleaf.App;
import com.amaannaleem.wanderleaf.R;
import com.amaannaleem.wanderleaf.data.Backup;
import com.amaannaleem.wanderleaf.data.Cloud;
import com.amaannaleem.wanderleaf.data.Doc;
import com.amaannaleem.wanderleaf.data.LiveLocationService;
import com.amaannaleem.wanderleaf.data.Media;
import com.amaannaleem.wanderleaf.data.Net;
import com.amaannaleem.wanderleaf.data.Prefs;
import com.amaannaleem.wanderleaf.data.Reminders;
import com.amaannaleem.wanderleaf.data.Session;
import com.amaannaleem.wanderleaf.data.Trips;
import com.amaannaleem.wanderleaf.data.Vault;
import com.amaannaleem.wanderleaf.ui.AuthActivity;
import com.amaannaleem.wanderleaf.ui.MainActivity;
import com.amaannaleem.wanderleaf.ui.kit.I18n;
import com.amaannaleem.wanderleaf.ui.kit.Kit;
import com.amaannaleem.wanderleaf.ui.kit.Scenery;
import com.amaannaleem.wanderleaf.ui.kit.ScreenActivity;
import com.amaannaleem.wanderleaf.ui.tools.CurrencyActivity;
import com.amaannaleem.wanderleaf.ui.tools.DocumentsActivity;
import com.google.android.material.textfield.TextInputEditText;

import java.time.LocalDate;

public class SettingsActivity extends ScreenActivity {
    private final ActivityResultLauncher<String> save =
            registerForActivityResult(new ActivityResultContracts.CreateDocument("application/json"), uri -> {
                if (uri == null) return;
                Net.run(() -> Backup.write(getApplicationContext(), uri), (n, e) ->
                        Kit.toast(this, e == null ? "Backup saved" : Kit.reason(e)));
            });

    private final ActivityResultLauncher<String[]> restore =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri == null) return;
                Net.run(() -> Backup.read(getApplicationContext(), uri), (n, e) -> {
                    if (e == null) {
                        Reminders.scheduleAll(this);
                        Cloud.sync(this, (ok, x) -> { });
                    }
                    Kit.toast(this, e != null ? Kit.reason(e) : n == 0 ? "Everything in this backup is already here" : n + " items restored");
                });
            });

    @Override
    protected int sceneType() {
        return Scenery.FOREST;
    }

    @Override
    protected void build() {
        head("Settings", "Make it yours");
        k.section("Look and language");
        Kit a = k.card();
        a.item(R.drawable.ic_dark, "Theme", Prefs.get("theme", "System"), null, () -> {
            String[] o = {"System", "Light", "Dark"};
            Kit.choose(this, "Theme", o, i -> {
                Prefs.put("theme", o[i]);
                App.applyTheme();
                refresh();
            });
        });
        a.item(R.drawable.ic_language, "Language", I18n.current(), null, () -> Kit.choose(this, "Language", I18n.NAMES, i -> {
            I18n.choose(this, i);
            startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        }));
        a.item(R.drawable.ic_currency, "Home currency", Session.currency(), null, () ->
                Kit.choose(this, "Home currency", CurrencyActivity.CODES, i -> {
                    Prefs.put("currency", CurrencyActivity.CODES[i]);
                    refresh();
                }));
        a.toggle(R.drawable.ic_bell, "Notifications", "Reminders and budget alerts", Prefs.on("notify", true), on -> Prefs.put("notify", on));

        k.section("AI trip planner");
        Kit p = k.card();
        boolean has = !Prefs.get("gemini", "").isEmpty();
        p.item(R.drawable.ic_spark, "Gemini API key", has ? "Added" : "Not added", null, () -> Kit.sheet(this, "Gemini API key", (s, d) -> {
            s.note("Get a key at aistudio.google.com. It is stored encrypted on this phone. Your destination, dates and wishes are sent to Google when you create an AI plan.");
            TextInputEditText key = s.field("API key", "", android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
            s.button("Save", R.drawable.ic_check, () -> {
                if (Kit.val(key).isEmpty() && !Kit.wrong(key, "Paste your key")) return;
                Prefs.put("gemini", Vault.seal(Kit.val(key)));
                d.dismiss();
                refresh();
            });
            if (has) s.danger("Remove key", R.drawable.ic_delete, () -> {
                Prefs.remove("gemini");
                d.dismiss();
                refresh();
            });
        }));

        k.section("Your data");
        Kit b = k.card();
        b.item(R.drawable.ic_backup, "Save a backup", "Trips, budgets and journal in one file", null,
                () -> save.launch("wanderleaf-backup-" + LocalDate.now() + ".json"));
        b.item(R.drawable.ic_restore, "Restore a backup", "", null, () -> restore.launch(new String[]{"application/json", "application/octet-stream"}));

        k.section("About");
        Kit c = k.card();
        c.item(R.drawable.ic_privacy, "Privacy policy", "", null, () -> open(TextActivity.class, "page", "privacy"));
        c.item(R.drawable.ic_gavel, "Terms of use", "", null, () -> open(TextActivity.class, "page", "terms"));

        k.soft("Log out", R.drawable.ic_logout, () -> Kit.ask(this, "Log out?", Cloud.ready()
                ? "Your synced trips come back when you log in again." : "Your trips stay on this phone for when you log in again.", "Log out", this::logout));
        k.danger("Delete account", R.drawable.ic_delete, () -> Kit.ask(this, "Delete your account?",
                "Your trips, photos, documents and reviews are deleted for good. This cannot be undone.", "Delete everything", this::erase));
        TextView credit = k.wide(k.label("", 14, R.color.ink_soft, R.font.body), 24);
        credit.setText(R.string.credit);
        credit.setGravity(Gravity.CENTER);
        ((android.widget.LinearLayout.LayoutParams) credit.getLayoutParams()).bottomMargin = -k.dp(64); // sits at the very bottom
    }

    private void logout() {
        // Send the last changes first, then forget the synced copy on this phone.
        Cloud.sync(this, (ok, e) -> {
            if (Cloud.ready() && e != null) {
                Kit.ask(this, "Some changes are not synced", "If you log out now, changes made since the last sync are lost.", "Log out anyway", this::leave);
            } else {
                leave();
            }
        });
    }

    private void leave() {
        LiveLocationService.stop(this);
        Reminders.cancelAll(this);
        DocumentsActivity.lock();
        // Documents never leave the phone, so they are kept for the next login.
        if (Cloud.ready()) db().erase("kind<>'document'");
        Cloud.stopLive();
        Cloud.signOut();
        Session.end();
        startActivity(new Intent(this, AuthActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
    }

    private void erase() {
        android.content.Context app = getApplicationContext();
        Net.run(() -> {
            if (Cloud.ready()) Cloud.deleteAccount(app);
            return true;
        }, (ok, e) -> {
            if (e != null) {
                Kit.toast(this, Kit.reason(e));
                return;
            }
            Cloud.stopLive();
            String uid = Session.uid();
            LiveLocationService.stop(this);
            Reminders.cancelAll(this);
            for (Doc t : Trips.mine()) if (t.owner.equals(uid)) Trips.delete(app, t);
            for (Doc d : db().query("owner=?", new String[]{uid}, null)) {
                if (!d.str("file").isEmpty()) Media.file(app, d.str("file")).delete();
                if (!d.str("photo").isEmpty()) Media.file(app, d.str("photo")).delete();
            }
            db().erase("owner=?", uid);
            for (String key : new String[]{"pin_", "pin_tries_", "pin_wait_", "finger_"}) Prefs.remove(key + uid);
            Prefs.remove("gemini");
            Session.end();
            startActivity(new Intent(this, AuthActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        });
    }
}
