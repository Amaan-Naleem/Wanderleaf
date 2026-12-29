package com.amaannaleem.wanderleaf.ui.tools;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.widget.TextView;

import com.amaannaleem.wanderleaf.R;
import com.amaannaleem.wanderleaf.data.Net;
import com.amaannaleem.wanderleaf.data.Prefs;
import com.amaannaleem.wanderleaf.ui.kit.Kit;
import com.amaannaleem.wanderleaf.ui.kit.Scenery;
import com.amaannaleem.wanderleaf.ui.kit.ScreenActivity;
import com.amaannaleem.wanderleaf.ui.place.PlaceActivity;
import com.google.android.material.textfield.TextInputEditText;
import com.google.mlkit.common.model.DownloadConditions;
import com.google.mlkit.nl.translate.TranslateLanguage;
import com.google.mlkit.nl.translate.Translation;
import com.google.mlkit.nl.translate.Translator;
import com.google.mlkit.nl.translate.TranslatorOptions;

/** Translates on the phone. Each language is downloaded once and then works offline. */
public class TranslatorActivity extends ScreenActivity {
    private static final String[] NAMES = {"English", "Sinhala", "Tamil", "Hindi", "Arabic", "Bengali", "Chinese", "Dutch", "French",
            "German", "Greek", "Indonesian", "Italian", "Japanese", "Korean", "Malay", "Portuguese", "Russian", "Spanish",
            "Swedish", "Thai", "Turkish", "Urdu", "Vietnamese"};
    private static final String[] CODES = {"en", "si", "ta", "hi", "ar", "bn", "zh", "nl", "fr", "de", "el", "id", "it", "ja", "ko",
            "ms", "pt", "ru", "es", "sv", "th", "tr", "ur", "vi"};
    private Translator translator;
    private int from, to, job;

    @Override
    protected boolean once() {
        return true;
    }

    @Override
    protected int sceneType() {
        return Scenery.BEACH;
    }

    @Override
    protected void build() {
        head("Translator", "Say it like a local");
        from = (int) Prefs.num("tr_from");
        to = Prefs.num("tr_to") == 0 && from == 0 ? 2 : (int) Prefs.num("tr_to");
        TextView[] v = new TextView[2];
        Kit row = k.across(4);
        v[0] = row.chooser("From", NAMES[from], R.drawable.ic_language, x -> Kit.choose(this, "From", NAMES, i -> {
            from = i;
            v[0].setText(com.amaannaleem.wanderleaf.ui.kit.I18n.t(NAMES[i]));
        }));
        v[1] = row.chooser("To", NAMES[to], R.drawable.ic_language, x -> Kit.choose(this, "To", NAMES, i -> {
            to = i;
            v[1].setText(com.amaannaleem.wanderleaf.ui.kit.I18n.t(NAMES[i]));
        }));
        TextInputEditText text = k.area("Text", "");
        TextView[] out = new TextView[1];
        k.button("Translate", R.drawable.ic_translate, () -> {
            if (Kit.val(text).isEmpty() && !Kit.wrong(text, "Type something to translate")) return;
            Prefs.put("tr_from", (long) from);
            Prefs.put("tr_to", (long) to);
            run(Kit.val(text), out[0]);
        });
        k.soft("Swap", R.drawable.ic_swap, () -> {
            int s = from;
            from = to;
            to = s;
            v[0].setText(com.amaannaleem.wanderleaf.ui.kit.I18n.t(NAMES[from]));
            v[1].setText(com.amaannaleem.wanderleaf.ui.kit.I18n.t(NAMES[to]));
            if (out[0].getTag() != null) text.setText(out[0].getText());
        });
        Kit c = k.card(R.color.leaf_soft, null);
        out[0] = c.wide(c.label("The translation appears here.", 20, R.color.ink, R.font.body), 4);
        out[0].setTextIsSelectable(true);
        c.soft("Copy", R.drawable.ic_doc, () -> {
            if (out[0].getTag() == null) return;
            ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("", out[0].getText()));
            Kit.toast(this, "Copied");
        });
        k.note("The first time, each language downloads about 30 MB. Sinhala opens Google Translate, because the offline translator does not support it.");
    }

    private void run(String text, TextView out) {
        String a = TranslateLanguage.fromLanguageTag(CODES[from]), b = TranslateLanguage.fromLanguageTag(CODES[to]);
        if (a == null || b == null) {
            PlaceActivity.web(this, "https://translate.google.com/?op=translate&sl=" + CODES[from] + "&tl=" + CODES[to] + "&text=" + Net.enc(text));
            return;
        }
        int mine = ++job;
        out.setTag(null);
        out.setText(com.amaannaleem.wanderleaf.ui.kit.I18n.t("Translating..."));
        if (translator != null) translator.close();
        translator = Translation.getClient(new TranslatorOptions.Builder().setSourceLanguage(a).setTargetLanguage(b).build());
        Translator t = translator;
        t.downloadModelIfNeeded(new DownloadConditions.Builder().build())
                .onSuccessTask(x -> t.translate(text))
                .addOnSuccessListener(s -> {
                    if (gone() || mine != job) return;
                    out.setText(s);
                    out.setTag("done");
                })
                .addOnFailureListener(e -> {
                    if (gone() || mine != job) return;
                    out.setText(com.amaannaleem.wanderleaf.ui.kit.I18n.t(Net.online(this) ? "The translation did not work. Please try again."
                            : "This language is not downloaded yet. Connect to the internet once to get it."));
                });
    }

    @Override
    protected void onDestroy() {
        if (translator != null) translator.close();
        super.onDestroy();
    }
}
