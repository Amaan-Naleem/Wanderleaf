package com.amaannaleem.wanderleaf.ui.tools;

import android.view.Gravity;
import android.widget.TextView;

import com.amaannaleem.wanderleaf.R;
import com.amaannaleem.wanderleaf.data.Net;
import com.amaannaleem.wanderleaf.data.Prefs;
import com.amaannaleem.wanderleaf.data.Session;
import com.amaannaleem.wanderleaf.data.TravelApi;
import com.amaannaleem.wanderleaf.data.Trips;
import com.amaannaleem.wanderleaf.ui.kit.After;
import com.amaannaleem.wanderleaf.ui.kit.Kit;
import com.amaannaleem.wanderleaf.ui.kit.Scenery;
import com.amaannaleem.wanderleaf.ui.kit.ScreenActivity;
import com.google.android.material.textfield.TextInputEditText;

import java.text.DateFormat;
import java.util.Date;

public class CurrencyActivity extends ScreenActivity {
    public static final String[] CODES = {"LKR", "USD", "EUR", "GBP", "INR", "AED", "AUD", "BDT", "CAD", "CHF", "CNY", "IDR",
            "JPY", "KRW", "MVR", "MYR", "NPR", "NZD", "PHP", "PKR", "QAR", "SAR", "SEK", "SGD", "THB", "TRY", "VND", "ZAR"};
    private String from, to;
    private double rate;
    private TextView out, info;
    private TextInputEditText amount;

    @Override
    protected boolean once() {
        return true;
    }

    @Override
    protected int sceneType() {
        return Scenery.DESERT;
    }

    @Override
    protected void build() {
        head("Currency", "Know what it really costs");
        from = Prefs.get("fx_from", "USD");
        to = Prefs.get("fx_to", Session.currency().equals("USD") ? "LKR" : Session.currency());
        amount = k.number("Amount", "100");
        amount.setTextSize(24);
        TextView[] v = new TextView[2];
        Kit row = k.across(12);
        v[0] = row.chooser("From", from, R.drawable.ic_currency, x -> Kit.choose(this, "From", CODES, i -> {
            from = CODES[i];
            v[0].setText(from);
            load();
        }));
        v[1] = row.chooser("To", to, R.drawable.ic_currency, x -> Kit.choose(this, "To", CODES, i -> {
            to = CODES[i];
            v[1].setText(to);
            load();
        }));
        k.soft("Swap", R.drawable.ic_swap, () -> {
            String s = from;
            from = to;
            to = s;
            v[0].setText(from);
            v[1].setText(to);
            load();
        });
        Kit c = k.card(R.color.leaf_soft, null);
        out = c.wide(c.label("", 34, R.color.ink, R.font.display), 8);
        out.setGravity(Gravity.CENTER);
        info = c.note("");
        info.setGravity(Gravity.CENTER);
        k.note("These are middle market rates. Banks and exchange shops add their own margin.");
        amount.addTextChangedListener(new After(this::show));
        load();
    }

    private void load() {
        Prefs.put("fx_from", from);
        Prefs.put("fx_to", to);
        out.setText("...");
        String a = from, b = to;
        Net.run(() -> TravelApi.rates(a).getDouble(b), (r, e) -> {
            if (gone() || !a.equals(from) || !b.equals(to)) return;
            if (e != null) {
                rate = 0;
                out.setText("–");
                info.setText(Kit.reason(e));
                return;
            }
            rate = r;
            show();
        });
    }

    private void show() {
        if (rate == 0) return;
        out.setText(Trips.money(Kit.amount(amount) * rate, to));
        info.setText("1 " + from + " = " + String.format(java.util.Locale.US, rate < 0.01 ? "%.6f" : "%,.4f", rate) + " " + to + "\n"
                + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(new Date(Prefs.num("rates_" + from + "_at"))));
    }
}
