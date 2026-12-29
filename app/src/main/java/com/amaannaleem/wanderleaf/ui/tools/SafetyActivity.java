package com.amaannaleem.wanderleaf.ui.tools;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.text.InputType;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.amaannaleem.wanderleaf.R;
import com.amaannaleem.wanderleaf.data.Cloud;
import com.amaannaleem.wanderleaf.data.Doc;
import com.amaannaleem.wanderleaf.data.LiveLocationService;
import com.amaannaleem.wanderleaf.data.Prefs;
import com.amaannaleem.wanderleaf.data.Session;
import com.amaannaleem.wanderleaf.data.Trips;
import com.amaannaleem.wanderleaf.data.Where;
import com.amaannaleem.wanderleaf.ui.kit.Kit;
import com.amaannaleem.wanderleaf.ui.kit.Scenery;
import com.amaannaleem.wanderleaf.ui.kit.ScreenActivity;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class SafetyActivity extends ScreenActivity {
    /** Name, country code, police, ambulance, fire. */
    private static final String[][] NUMBERS = {
            {"Sri Lanka", "LK", "119", "1990", "110"}, {"Australia", "AU", "000", "000", "000"},
            {"Bangladesh", "BD", "999", "999", "999"}, {"Canada", "CA", "911", "911", "911"},
            {"China", "CN", "110", "120", "119"}, {"European Union", "EU", "112", "112", "112"},
            {"India", "IN", "112", "112", "112"}, {"Indonesia", "ID", "112", "112", "112"},
            {"Japan", "JP", "110", "119", "119"}, {"Malaysia", "MY", "999", "999", "999"},
            {"Maldives", "MV", "119", "102", "118"}, {"Nepal", "NP", "100", "102", "101"},
            {"New Zealand", "NZ", "111", "111", "111"}, {"Qatar", "QA", "999", "999", "999"},
            {"Singapore", "SG", "999", "995", "995"}, {"South Korea", "KR", "112", "119", "119"},
            {"Switzerland", "CH", "117", "144", "118"}, {"Thailand", "TH", "191", "1669", "199"},
            {"Turkey", "TR", "112", "112", "112"}, {"United Arab Emirates", "AE", "999", "998", "997"},
            {"United Kingdom", "GB", "999", "999", "999"}, {"United States", "US", "911", "911", "911"},
            {"Vietnam", "VN", "113", "115", "114"}};
    private static final String EU = " AT BE BG HR CY CZ DK EE FI FR DE GR HU IE IT LV LT LU MT NL PL PT RO SK SI ES SE ";
    private Runnable afterPermission;

    private final ActivityResultLauncher<String[]> permission =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), r -> {
                if (Where.allowed(this) && afterPermission != null) afterPermission.run();
                else Kit.toast(this, "Location is off, so your position cannot be shared");
            });

    @Override
    protected int sceneType() {
        return Scenery.LAKE;
    }

    private String[] country() {
        String chosen = Prefs.get("sos_country", "");
        if (chosen.isEmpty()) {
            for (Doc t : Trips.mine()) if (Trips.when(t) == 0) chosen = t.str("country");
        }
        if (chosen.isEmpty()) {
            android.telephony.TelephonyManager m = (android.telephony.TelephonyManager) getSystemService(TELEPHONY_SERVICE);
            if (m != null && m.getNetworkCountryIso() != null) chosen = m.getNetworkCountryIso();
        }
        String code = chosen.toUpperCase(Locale.ROOT);
        if (EU.contains(" " + code + " ") && !code.isEmpty()) code = "EU";
        for (String[] n : NUMBERS) if (n[1].equals(code)) return n;
        return code.isEmpty() ? NUMBERS[0] : null;
    }

    @Override
    protected void build() {
        head("Safety", "Help is close, even far from home");
        String[] n = country();
        MaterialCardView big = k.cardView(R.color.berry);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER);
        l.setPadding(k.dp(20), k.dp(26), k.dp(20), k.dp(26));
        l.addView(k.icon(R.drawable.ic_sos, R.color.surface, 60));
        TextView t = k.label("SOS", 34, R.color.surface, R.font.display);
        l.addView(t);
        l.addView(k.label("Call for help or text your location", 15, R.color.surface, R.font.body));
        big.addView(l);
        k.wide(big, 6);
        Kit.tap(big, () -> Kit.sheet(this, "Emergency", (s, d) -> {
            String call = n == null ? "112" : n[2], amb = n == null ? "112" : n[3];
            s.danger("Call police: " + call, R.drawable.ic_phone, () -> dial(call));
            if (!amb.equals(call)) s.danger("Call ambulance: " + amb, R.drawable.ic_hospital, () -> dial(amb));
            s.button("Text my location to my contacts", R.drawable.ic_live, () -> {
                d.dismiss();
                sos();
            });
            s.note("Your phone opens with everything filled in. You press call or send.");
        }));

        k.section("Emergency numbers", n == null ? "Choose country" : n[0], this::choose);
        if (n == null) {
            k.note("We have no list for this country yet. 112 works on mobile phones in many countries.");
        } else {
            Kit c = k.card();
            c.item(R.drawable.ic_privacy, "Police", n[2], null, () -> dial(n[2]));
            c.item(R.drawable.ic_hospital, "Ambulance", n[3], null, () -> dial(n[3]));
            c.item(R.drawable.ic_storm, "Fire", n[4], null, () -> dial(n[4]));
            k.note("Numbers can change. Check them when you arrive.");
        }

        k.section("My emergency contacts", "Add", this::contact);
        List<Doc> people = db().owned("contact", Session.uid());
        if (people.isEmpty()) k.note("Add family or friends who should get your location in an emergency.");
        else {
            Kit c = k.card();
            for (Doc p : people) {
                c.item(R.drawable.ic_person, p.str("name"), p.str("phone"), c.iconButton(R.drawable.ic_close, "Remove " + p.str("name"),
                        R.color.ink_soft, () -> {
                            db().delete(p);
                            Cloud.sync(this, (ok, e) -> { });
                            refresh();
                        }), () -> dial(p.str("phone")));
            }
        }

        k.section("Share location");
        Kit c = k.card();
        c.item(R.drawable.ic_share, "Send my location once", "With any app", null, () -> withLocation(this::shareOnce));
        if (LiveLocationService.running()) {
            Doc trip = db().find(Prefs.get("live_trip", ""));
            c.item(R.drawable.ic_live, "Live location is on", trip == null ? "" : trip.str("name"), null, null);
            c.danger("Stop sharing", R.drawable.ic_close, () -> {
                LiveLocationService.stop(this);
                refresh();
            });
        } else {
            c.item(R.drawable.ic_live, "Share live with a trip", "Friends see you on the trip map", null, () -> withLocation(this::startLive));
        }
    }

    private void choose() {
        String[] names = new String[NUMBERS.length];
        for (int i = 0; i < names.length; i++) names[i] = NUMBERS[i][0];
        Kit.choose(this, "Choose country", names, i -> {
            Prefs.put("sos_country", NUMBERS[i][1]);
            refresh();
        });
    }

    private void dial(String number) {
        try {
            startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(number))));
        } catch (ActivityNotFoundException e) {
            Kit.toast(this, "This device cannot make calls");
        }
    }

    private void withLocation(Runnable go) {
        if (Where.allowed(this)) {
            go.run();
            return;
        }
        afterPermission = go;
        permission.launch(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION});
    }

    private static String link(android.location.Location l) {
        return String.format(Locale.US, "https://maps.google.com/?q=%.6f,%.6f", l.getLatitude(), l.getLongitude());
    }

    private void sos() {
        List<String> numbers = new ArrayList<>();
        for (Doc p : db().owned("contact", Session.uid())) numbers.add(p.str("phone"));
        if (numbers.isEmpty()) {
            contact();
            return;
        }
        withLocation(() -> {
            Kit.toast(this, "Finding where you are...");
            Where.now(this, l -> {
                if (gone()) return;
                String text = "I need help. " + (l == null ? "I could not get my location. Please call me." : "This is where I am: " + link(l));
                try {
                    startActivity(new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(String.join(";", numbers))))
                            .putExtra("sms_body", text));
                } catch (ActivityNotFoundException e) {
                    startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null));
                }
            });
        });
    }

    private void shareOnce() {
        Kit.toast(this, "Finding where you are...");
        Where.now(this, l -> {
            if (gone()) return;
            if (l == null) {
                Kit.toast(this, "Your location was not found. Go near a window or outside and try again.");
                return;
            }
            startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, "I am here: " + link(l)), null));
        });
    }

    private void startLive() {
        if (!Cloud.ready()) {
            Kit.toast(this, "Live sharing starts working after you connect Firebase");
            return;
        }
        List<Doc> trips = Trips.mine();
        if (trips.isEmpty()) {
            Kit.toast(this, "Create a trip first");
            return;
        }
        String[] names = new String[trips.size()];
        for (int i = 0; i < names.length; i++) names[i] = trips.get(i).str("name");
        Kit.choose(this, "Share with everyone in", names, i ->
                Kit.choose(this, "For how long?", new String[]{"30 minutes", "1 hour", "4 hours", "8 hours"}, j -> {
                    LiveLocationService.start(this, trips.get(i).id, new int[]{30, 60, 240, 480}[j]);
                    refresh();
                }));
    }

    private void contact() {
        Kit.sheet(this, "Add emergency contact", (s, d) -> {
            TextInputEditText name = s.field("Name", "");
            TextInputEditText phone = s.field("Phone number", "", InputType.TYPE_CLASS_PHONE);
            s.button("Save", R.drawable.ic_check, () -> {
                String p = Kit.val(phone).replaceAll("[^0-9+]", "");
                if (Kit.val(name).isEmpty() && !Kit.wrong(name, "Enter a name")) return;
                if (p.length() < 5 && !Kit.wrong(phone, "Enter a phone number with the country code")) return;
                Doc c = new Doc("contact");
                c.owner = Session.uid();
                db().save(c.set("name", Kit.val(name)).set("phone", p));
                Cloud.sync(this, (ok, e) -> { });
                d.dismiss();
                refresh();
            });
        });
    }
}
