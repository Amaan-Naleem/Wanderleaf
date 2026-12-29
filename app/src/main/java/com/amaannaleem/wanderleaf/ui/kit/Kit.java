package com.amaannaleem.wanderleaf.ui.kit;

import static com.amaannaleem.wanderleaf.ui.kit.I18n.t;

import android.animation.ObjectAnimator;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;
import androidx.core.view.ViewCompat;
import androidx.core.widget.NestedScrollView;

import com.amaannaleem.wanderleaf.R;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.time.LocalDate;
import java.time.LocalTime;

/** The app's building blocks. Each call adds one piece to the screen, so every screen looks the same. */
public class Kit {
    public interface Pick {
        void at(int index);
    }

    public interface Flip {
        void to(boolean on);
    }

    public interface Say {
        void text(String value);
    }

    public final Context c;
    public final LinearLayout body;

    public Kit(LinearLayout body) {
        this.body = body;
        this.c = body.getContext();
    }

    // ---- Basics ----

    public static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public int dp(float v) {
        return dp(c, v);
    }

    public int color(int id) {
        return ContextCompat.getColor(c, id);
    }

    public Kit clear() {
        body.removeAllViews();
        return this;
    }

    public <V extends View> V add(V v, int w, int h, float top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w < 0 ? w : dp(w), h < 0 ? h : dp(h));
        if (body.getOrientation() == LinearLayout.VERTICAL) p.topMargin = dp(top);
        else p.setMarginEnd(dp(top));
        body.addView(v, p);
        return v;
    }

    public <V extends View> V wide(V v, float top) {
        return add(v, -1, -2, top);
    }

    public TextView label(String text, float size, int colorId, int font) {
        TextView v = new TextView(c);
        v.setText(t(text));
        v.setTextSize(size);
        v.setTextColor(color(colorId));
        v.setTypeface(ResourcesCompat.getFont(c, font));
        v.setLineSpacing(0, 1.12f);
        return v;
    }

    public TextView title(String text) {
        return wide(label(text, 26, R.color.ink, R.font.display), 4);
    }

    public TextView text(String text) {
        return wide(label(text, 15, R.color.ink, R.font.body), 8);
    }

    public TextView note(String text) {
        return wide(label(text, 13.5f, R.color.ink_soft, R.font.body), 6);
    }

    public Kit space(float dp) {
        add(new View(c), 1, (int) dp, 0);
        return this;
    }

    public TextView section(String text) {
        TextView v = label(text, 20, R.color.ink, R.font.display);
        ViewCompat.setAccessibilityHeading(v, true);
        return wide(v, 26);
    }

    public Kit section(String text, String action, Runnable go) {
        LinearLayout row = row();
        TextView a = label(text, 20, R.color.ink, R.font.display);
        row.addView(a, new LinearLayout.LayoutParams(0, -2, 1));
        TextView b = label(action, 14, R.color.leaf, R.font.body_bold);
        b.setPadding(dp(12), dp(14), dp(2), dp(14));
        b.setOnClickListener(x -> go.run());
        row.addView(b);
        wide(row, 14);
        return this;
    }

    private LinearLayout row() {
        LinearLayout r = new LinearLayout(c);
        r.setGravity(Gravity.CENTER_VERTICAL);
        return r;
    }

    /** Places several items side by side. */
    public Kit across(float top) {
        LinearLayout r = row();
        wide(r, top);
        return new Kit(r);
    }

    public <V extends View> V share(V v, float gapEnd) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
        p.setMarginEnd(dp(gapEnd));
        body.addView(v, p);
        return v;
    }

    /** A row that scrolls sideways. */
    public Kit sideways(float top) {
        HorizontalScrollView s = new HorizontalScrollView(c);
        s.setHorizontalScrollBarEnabled(false);
        s.setClipToPadding(false);
        s.setPadding(dp(20), 0, dp(20), 0);
        LinearLayout r = row();
        s.addView(r);
        wide(s, top);
        ((LinearLayout.LayoutParams) s.getLayoutParams()).setMargins(-dp(20), dp(top), -dp(20), 0);
        body.setClipChildren(false);
        return new Kit(r);
    }

    public Kit reveal() {
        for (int i = 0; i < body.getChildCount(); i++) {
            View v = body.getChildAt(i);
            v.setAlpha(0);
            v.setTranslationY(dp(22));
            v.animate().alpha(1).translationY(0).setStartDelay(Math.min(i, 9) * 38L).setDuration(380)
                    .setInterpolator(new DecelerateInterpolator(1.8f)).start();
        }
        return this;
    }

    // ---- Cards and rows ----

    public MaterialCardView cardView(int colorId) {
        MaterialCardView m = new MaterialCardView(c);
        m.setRadius(dp(22));
        m.setCardElevation(0);
        m.setStrokeWidth(0);
        m.setCardBackgroundColor(color(colorId));
        return m;
    }

    public Kit card() {
        return card(R.color.surface, null);
    }

    public Kit card(int colorId, Runnable go) {
        MaterialCardView m = cardView(colorId);
        LinearLayout in = new LinearLayout(c);
        in.setOrientation(LinearLayout.VERTICAL);
        in.setPadding(dp(18), dp(14), dp(18), dp(16));
        m.addView(in);
        wide(m, 12);
        if (go != null) tap(m, go);
        return new Kit(in);
    }

    /** A soft press-down when a card is touched. */
    @SuppressLint("ClickableViewAccessibility")
    public static void tap(View v, Runnable go) {
        v.setOnClickListener(x -> go.run());
        v.setOnTouchListener((x, e) -> {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) x.animate().scaleX(0.97f).scaleY(0.97f).setDuration(110).start();
            if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) x.animate().scaleX(1).scaleY(1).setDuration(180).start();
            return false;
        });
    }

    public ImageView icon(int res, int tint, float size) {
        ImageView v = new ImageView(c);
        v.setImageResource(res);
        v.setImageTintList(ColorStateList.valueOf(color(tint)));
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(size), dp(size)));
        return v;
    }

    public FrameLayout badge(int res, int tint, int back, float size) {
        FrameLayout f = new FrameLayout(c);
        f.setBackground(shape(back, size * 0.36f));
        f.addView(icon(res, tint, size * 0.5f), new FrameLayout.LayoutParams(dp(size * 0.5f), dp(size * 0.5f), Gravity.CENTER));
        f.setLayoutParams(new LinearLayout.LayoutParams(dp(size), dp(size)));
        return f;
    }

    public GradientDrawable shape(int colorId, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color(colorId));
        g.setCornerRadius(dp(radius));
        return g;
    }

    /** Icon, two lines and something at the end. Used inside cards. */
    public LinearLayout item(int icon, String title, String sub, View end, Runnable go) {
        LinearLayout r = row();
        r.setMinimumHeight(dp(56));
        r.setPadding(0, dp(7), 0, dp(7));
        r.addView(badge(icon, R.color.leaf, R.color.leaf_soft, 42));
        LinearLayout mid = new LinearLayout(c);
        mid.setOrientation(LinearLayout.VERTICAL);
        mid.addView(label(title, 15.5f, R.color.ink, R.font.body_bold));
        if (sub != null && !sub.isEmpty()) mid.addView(label(sub, 13.5f, R.color.ink_soft, R.font.body));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
        p.setMarginStart(dp(14));
        p.setMarginEnd(dp(8));
        r.addView(mid, p);
        if (end != null) r.addView(end);
        else if (go != null) r.addView(icon(R.drawable.ic_next, R.color.ink_soft, 20));
        if (go != null) tap(r, go);
        return wide(r, 0);
    }

    public ImageView iconButton(int res, String description, int tint, Runnable go) {
        ImageView v = icon(res, tint, 44);
        v.setPadding(dp(10), dp(10), dp(10), dp(10));
        v.setContentDescription(t(description));
        v.setOnClickListener(x -> go.run());
        return v;
    }

    public TextView pill(String text, int ink, int back) {
        TextView v = label(text, 12.5f, ink, R.font.body_bold);
        v.setBackground(shape(back, 14));
        v.setPadding(dp(11), dp(5), dp(11), dp(5));
        v.setMaxLines(1);
        v.setLayoutParams(new LinearLayout.LayoutParams(-2, -2));
        return v;
    }

    // ---- Input ----

    public MaterialButton button(String text, int icon, Runnable go) {
        return wide(plainButton(text, icon, R.color.leaf, R.color.on_leaf, go), 14);
    }

    public MaterialButton soft(String text, int icon, Runnable go) {
        return wide(plainButton(text, icon, R.color.leaf_soft, R.color.ink, go), 10);
    }

    public MaterialButton danger(String text, int icon, Runnable go) {
        return wide(plainButton(text, icon, R.color.berry_soft, R.color.berry, go), 10);
    }

    public MaterialButton plainButton(String text, int icon, int back, int ink, Runnable go) {
        MaterialButton b = new MaterialButton(c);
        b.setText(t(text));
        b.setAllCaps(false);
        b.setTextSize(15.5f);
        b.setTypeface(ResourcesCompat.getFont(c, R.font.body_bold));
        b.setTextColor(color(ink));
        b.setBackgroundTintList(ColorStateList.valueOf(color(back)));
        b.setCornerRadius(dp(18));
        b.setMinHeight(dp(54));
        b.setInsetTop(0);
        b.setInsetBottom(0);
        if (icon != 0) {
            b.setIconResource(icon);
            b.setIconTint(ColorStateList.valueOf(color(ink)));
            b.setIconSize(dp(20));
            b.setIconPadding(dp(8));
            b.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_START);
        }
        b.setOnClickListener(x -> go.run());
        return b;
    }

    public TextInputEditText field(String hint, String value, int inputType) {
        TextInputLayout l = new TextInputLayout(c);
        l.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        l.setBoxCornerRadii(dp(16), dp(16), dp(16), dp(16));
        l.setHint(t(hint));
        TextInputEditText e = new TextInputEditText(l.getContext());
        e.setInputType(inputType);
        e.setText(value);
        e.setTypeface(ResourcesCompat.getFont(c, R.font.body));
        if ((inputType & InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0) {
            e.setMinLines(3);
            e.setGravity(Gravity.TOP);
        }
        if ((inputType & InputType.TYPE_TEXT_VARIATION_PASSWORD) != 0 && (inputType & InputType.TYPE_CLASS_TEXT) != 0
                && (inputType & InputType.TYPE_MASK_VARIATION) == InputType.TYPE_TEXT_VARIATION_PASSWORD) {
            l.setEndIconMode(TextInputLayout.END_ICON_PASSWORD_TOGGLE);
        }
        l.addView(e);
        wide(l, 12);
        return e;
    }

    public TextInputEditText field(String hint, String value) {
        return field(hint, value, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
    }

    public TextInputEditText area(String hint, String value) {
        return field(hint, value, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
    }

    public TextInputEditText number(String hint, String value) {
        return field(hint, value, InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
    }

    public static String val(TextInputEditText e) {
        return e.getText() == null ? "" : e.getText().toString().trim();
    }

    public static double amount(TextInputEditText e) {
        try {
            double d = Double.parseDouble(val(e).replace(",", ""));
            return Double.isInfinite(d) || Double.isNaN(d) ? 0 : d;
        } catch (NumberFormatException x) {
            return 0;
        }
    }

    /** Shows a message on a field. Returns false so checks can be chained. */
    public static boolean wrong(TextInputEditText e, String message) {
        View p = (View) e.getParent();
        while (p != null && !(p instanceof TextInputLayout)) p = (View) p.getParent();
        if (p == null) return false;
        TextInputLayout l = (TextInputLayout) p;
        l.setError(t(message));
        e.requestFocus();
        ObjectAnimator.ofFloat(l, "translationX", 0, 14, -11, 7, -4, 0).setDuration(330).start();
        e.addTextChangedListener(new After(() -> l.setError(null)));
        return false;
    }

    /** A field-like button for dates, times and choices. */
    public TextView chooser(String hint, String value, int icon, Say open) {
        MaterialCardView m = cardView(R.color.surface);
        m.setRadius(dp(16));
        m.setStrokeWidth(dp(1));
        m.setStrokeColor(color(R.color.line));
        LinearLayout r = row();
        r.setPadding(dp(14), dp(9), dp(14), dp(9));
        r.setMinimumHeight(dp(56));
        r.addView(icon(icon, R.color.leaf, 22));
        LinearLayout mid = new LinearLayout(c);
        mid.setOrientation(LinearLayout.VERTICAL);
        mid.setPadding(dp(12), 0, 0, 0);
        mid.addView(label(hint, 12, R.color.ink_soft, R.font.body));
        TextView v = label(value, 15.5f, R.color.ink, R.font.body);
        mid.addView(v);
        r.addView(mid, new LinearLayout.LayoutParams(0, -2, 1));
        m.addView(r);
        tap(m, () -> open.text(v.getText().toString()));
        if (body.getOrientation() == LinearLayout.HORIZONTAL) share(m, 8);
        else wide(m, 12);
        return v;
    }

    public void chips(String[] options, int selected, Pick pick) {
        Kit row = sideways(10);
        Chip[] all = new Chip[options.length];
        for (int i = 0; i < options.length; i++) {
            int at = i;
            Chip x = new Chip(c);
            x.setText(t(options[i]));
            x.setCheckable(true);
            x.setCheckedIconVisible(false);
            x.setChipStrokeWidth(0);
            x.setTextSize(14);
            x.setTypeface(ResourcesCompat.getFont(c, R.font.body_bold));
            int[][] states = {{android.R.attr.state_checked}, {}};
            x.setChipBackgroundColor(new ColorStateList(states, new int[]{color(R.color.leaf), color(R.color.surface_soft)}));
            x.setTextColor(new ColorStateList(states, new int[]{color(R.color.on_leaf), color(R.color.ink)}));
            x.setChecked(i == selected);
            x.setOnClickListener(v -> {
                for (int j = 0; j < all.length; j++) all[j].setChecked(j == at);
                pick.at(at);
            });
            all[i] = x;
            row.add(x, -2, -2, 8);
        }
    }

    public MaterialSwitch toggle(int icon, String title, String sub, boolean on, Flip flip) {
        MaterialSwitch s = new MaterialSwitch(c);
        s.setChecked(on);
        s.setContentDescription(t(title));
        s.setOnCheckedChangeListener((v, now) -> flip.to(now));
        item(icon, title, sub, s, null);
        return s;
    }

    public void bar(float share, int colorId) {
        LinearLayout track = row();
        track.setBackground(shape(R.color.surface_soft, 5));
        View fill = new View(c);
        fill.setBackground(shape(colorId, 5));
        float s = Math.max(0.01f, Math.min(1, share));
        track.addView(fill, new LinearLayout.LayoutParams(0, -1, s));
        track.addView(new View(c), new LinearLayout.LayoutParams(0, -1, 1 - s));
        add(track, -1, 10, 10);
        fill.setPivotX(0);
        fill.setScaleX(0);
        fill.animate().scaleX(1).setDuration(700).setInterpolator(new DecelerateInterpolator(2)).start();
    }

    // ---- Loading, empty and error states ----

    public Kit loading(String text) {
        ProgressBar p = new ProgressBar(c);
        p.setIndeterminateTintList(ColorStateList.valueOf(color(R.color.leaf)));
        add(p, 44, 44, 34);
        ((LinearLayout.LayoutParams) p.getLayoutParams()).gravity = Gravity.CENTER_HORIZONTAL;
        TextView v = note(text);
        v.setGravity(Gravity.CENTER);
        return this;
    }

    public Kit empty(int scene, String title, String text, String action, Runnable go) {
        MaterialCardView m = cardView(R.color.surface);
        SceneView s = new SceneView(c);
        m.addView(s.scene(scene, 11, false), new FrameLayout.LayoutParams(-1, dp(170)));
        wide(m, 18);
        TextView a = wide(label(title, 21, R.color.ink, R.font.display), 16);
        a.setGravity(Gravity.CENTER);
        note(text).setGravity(Gravity.CENTER);
        if (action != null) button(action, 0, go);
        return this;
    }

    public Kit error(String text, Runnable retry) {
        Kit k = card(R.color.berry_soft, null);
        k.wide(k.label("This did not load", 17, R.color.berry, R.font.body_bold), 0);
        k.note(text);
        k.soft("Try again", R.drawable.ic_sync, retry);
        return this;
    }

    public static String reason(Exception e) {
        if (e instanceof java.net.UnknownHostException || e instanceof java.net.ConnectException) {
            return "You seem to be offline. Check your internet connection and try again.";
        }
        if (e instanceof java.net.SocketTimeoutException) return "The service took too long to answer. Please try again.";
        Throwable x = e instanceof java.util.concurrent.ExecutionException && e.getCause() != null ? e.getCause() : e;
        return x.getMessage() == null ? "Something went wrong. Please try again." : x.getMessage();
    }

    // ---- Dialogs ----

    public static Activity activity(Context c) {
        while (c instanceof ContextWrapper) {
            if (c instanceof Activity) return (Activity) c;
            c = ((ContextWrapper) c).getBaseContext();
        }
        return null;
    }

    public static void toast(Context c, String text) {
        Activity a = activity(c);
        if (a == null || a.isFinishing()) return;
        Snackbar.make(a.findViewById(android.R.id.content), t(text), Snackbar.LENGTH_LONG).show();
    }

    public static void ask(Context c, String title, String text, String yes, Runnable go) {
        new MaterialAlertDialogBuilder(c).setTitle(t(title)).setMessage(t(text))
                .setNegativeButton(t("Cancel"), null).setPositiveButton(t(yes), (d, w) -> go.run()).show();
    }

    public static void choose(Context c, String title, String[] options, Pick pick) {
        String[] shown = new String[options.length];
        for (int i = 0; i < shown.length; i++) shown[i] = t(options[i]);
        new MaterialAlertDialogBuilder(c).setTitle(t(title)).setItems(shown, (d, w) -> pick.at(w)).show();
    }

    public interface Fill {
        void with(Kit k, BottomSheetDialog d);
    }

    /** A panel that slides up from the bottom, used for all short forms. */
    public static BottomSheetDialog sheet(Context c, String title, Fill fill) {
        BottomSheetDialog d = new BottomSheetDialog(c);
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(c, 22), dp(c, 22), dp(c, 22), dp(c, 30));
        NestedScrollView s = new NestedScrollView(c);
        s.addView(l);
        Kit k = new Kit(l);
        k.title(title);
        fill.with(k, d);
        d.setContentView(s);
        d.getBehavior().setSkipCollapsed(true);
        d.getBehavior().setState(com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED);
        d.show();
        return d;
    }

    public interface OnDate {
        void picked(LocalDate d);
    }

    public static void date(Context c, LocalDate now, LocalDate min, OnDate done) {
        DatePickerDialog d = new DatePickerDialog(c, (v, y, m, day) -> done.picked(LocalDate.of(y, m + 1, day)),
                now.getYear(), now.getMonthValue() - 1, now.getDayOfMonth());
        if (min != null) d.getDatePicker().setMinDate(min.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli());
        d.show();
    }

    public static void time(Context c, LocalTime now, Say done) {
        new TimePickerDialog(c, (v, h, m) -> done.text(LocalTime.of(h, m).toString()), now.getHour(), now.getMinute(), true).show();
    }

    public static TextView oneLine(TextView v) {
        v.setMaxLines(1);
        v.setEllipsize(TextUtils.TruncateAt.END);
        return v;
    }

    public static void gone(View v, boolean gone) {
        v.setVisibility(gone ? View.GONE : View.VISIBLE);
    }

    public static ViewGroup.LayoutParams fill() {
        return new ViewGroup.LayoutParams(-1, -1);
    }
}
