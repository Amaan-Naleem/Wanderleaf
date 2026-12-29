package com.amaannaleem.wanderleaf.ui.trip;

import static com.amaannaleem.wanderleaf.ui.kit.I18n.t;

import android.os.Bundle;
import android.text.InputType;
import android.text.format.DateUtils;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.core.content.res.ResourcesCompat;
import androidx.core.widget.NestedScrollView;

import com.amaannaleem.wanderleaf.R;
import com.amaannaleem.wanderleaf.data.Cloud;
import com.amaannaleem.wanderleaf.data.Doc;
import com.amaannaleem.wanderleaf.data.Session;
import com.amaannaleem.wanderleaf.ui.kit.BaseActivity;
import com.amaannaleem.wanderleaf.ui.kit.Kit;
import com.amaannaleem.wanderleaf.ui.kit.Scenery;

import java.util.List;

/** Messages between the people in one trip. */
public class ChatActivity extends BaseActivity {
    private Doc trip;
    private Kit list;
    private NestedScrollView scroll;
    private int shown = -1;

    @Override
    protected void onCreate(@Nullable Bundle b) {
        super.onCreate(b);
        trip = doc("trip");
        if (trip == null || !Session.signedIn()) {
            finish();
            return;
        }
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundResource(R.color.bg);
        Kit k = new Kit(root);

        Kit bar = k.across(0);
        bar.body.setPadding(k.dp(8), k.dp(6), k.dp(20), k.dp(6));
        bar.body.addView(bar.iconButton(R.drawable.ic_back, "Back", R.color.ink, this::finish));
        TextView title = bar.label("", 21, R.color.ink, R.font.display);
        title.setText(trip.str("name"));
        bar.share(Kit.oneLine(title), 0);

        scroll = new NestedScrollView(this);
        scroll.setClipToPadding(false);
        LinearLayout in = new LinearLayout(this);
        in.setOrientation(LinearLayout.VERTICAL);
        in.setPadding(k.dp(16), k.dp(8), k.dp(16), k.dp(16));
        scroll.addView(in);
        list = new Kit(in);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(k.dp(16), k.dp(8), k.dp(8), k.dp(10));
        EditText text = new EditText(this);
        text.setHint(t("Message"));
        text.setBackground(k.shape(R.color.surface, 24));
        text.setPadding(k.dp(18), k.dp(12), k.dp(18), k.dp(12));
        text.setTextSize(16);
        text.setTextColor(k.color(R.color.ink));
        text.setHintTextColor(k.color(R.color.ink_soft));
        text.setTypeface(ResourcesCompat.getFont(this, R.font.body));
        text.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        text.setMaxLines(5);
        text.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(2000)});
        row.addView(text, new LinearLayout.LayoutParams(0, -2, 1));
        ImageView send = k.iconButton(R.drawable.ic_send, "Send", R.color.leaf, () -> {
            String s = text.getText().toString().trim();
            if (s.isEmpty()) return;
            text.setText("");
            Doc m = new Doc("chat");
            m.tripId = trip.id;
            m.owner = Session.uid();
            db().save(m.set("text", s).set("by", Session.name()).set("at", System.currentTimeMillis()));
            show();
            Cloud.send(this, m, (ok, e) -> {
                if (e != null) Kit.toast(this, "Not sent yet. It is sent when you are online.");
            });
        });
        row.addView(send, new LinearLayout.LayoutParams(k.dp(52), k.dp(52)));
        root.addView(row);
        setContentView(root);
        bars(root, (top, bottom) -> root.setPadding(0, top, 0, bottom));
        // The keyboard makes the list shorter, so keep the newest message in view.
        scroll.addOnLayoutChangeListener((v, l, t, r, bottom, ol, ot, or, oldBottom) -> {
            if (bottom != oldBottom) down();
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (trip == null) return;
        Cloud.chatOpen(trip.id, this::show);
        Cloud.startLive(this);
        shown = -1;
        show();
    }

    @Override
    protected void onPause() {
        super.onPause();
        Cloud.chatOpen("", () -> { });
    }

    private void down() {
        scroll.post(() -> scroll.scrollTo(0, list.body.getHeight()));
    }

    private void show() {
        if (isFinishing() || isDestroyed()) return;
        List<Doc> all = db().inTrip("chat", trip.id);
        if (all.size() == shown) return;
        shown = all.size();
        all.sort((a, b) -> Long.compare(a.time("at"), b.time("at")));
        list.clear();
        if (all.isEmpty()) {
            list.empty(Scenery.LAKE, "Start the conversation", Cloud.ready() ? "Everyone in this trip sees the messages."
                    : "Friends see your messages after you connect Firebase.", null, null);
            return;
        }
        String last = "";
        // The newest 300 messages are enough to read and keep the screen fast.
        for (Doc m : all.subList(Math.max(0, all.size() - 300), all.size())) {
            boolean mine = m.owner.equals(Session.uid());
            LinearLayout bubble = new LinearLayout(this);
            bubble.setOrientation(LinearLayout.VERTICAL);
            bubble.setBackground(list.shape(mine ? R.color.leaf_soft : R.color.surface, 20));
            bubble.setPadding(list.dp(15), list.dp(9), list.dp(15), list.dp(9));
            if (!mine && !last.equals(m.owner)) {
                TextView who = list.label("", 13, R.color.leaf, R.font.body_bold);
                who.setText(m.str("by"));
                bubble.addView(who);
            }
            TextView text = list.label("", 16, R.color.ink, R.font.body);
            text.setText(m.str("text"));
            text.setTextIsSelectable(true);
            text.setMaxWidth(getResources().getDisplayMetrics().widthPixels * 3 / 4);
            bubble.addView(text);
            TextView time = list.label("", 11.5f, R.color.ink_soft, R.font.body);
            time.setText(DateUtils.formatDateTime(this, m.time("at"), DateUtils.isToday(m.time("at")) ? DateUtils.FORMAT_SHOW_TIME
                    : DateUtils.FORMAT_SHOW_TIME | DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_ABBREV_ALL));
            bubble.addView(time);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
            p.gravity = mine ? Gravity.END : Gravity.START;
            p.topMargin = list.dp(last.equals(m.owner) ? 4 : 12);
            list.body.addView(bubble, p);
            if (mine) bubble.setOnLongClickListener(v -> delete(m));
            last = m.owner;
        }
        down();
    }

    private boolean delete(Doc m) {
        Kit.ask(this, "Delete this message?", m.str("text"), "Delete", () -> {
            db().delete(m);
            show();
            Cloud.send(this, m, (ok, e) -> { });
        });
        return true;
    }
}
