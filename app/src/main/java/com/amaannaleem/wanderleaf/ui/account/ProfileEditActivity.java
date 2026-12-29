package com.amaannaleem.wanderleaf.ui.account;

import android.view.ViewOutlineProvider;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.amaannaleem.wanderleaf.R;
import com.amaannaleem.wanderleaf.data.Cloud;
import com.amaannaleem.wanderleaf.data.Doc;
import com.amaannaleem.wanderleaf.data.Media;
import com.amaannaleem.wanderleaf.data.Net;
import com.amaannaleem.wanderleaf.data.Prefs;
import com.amaannaleem.wanderleaf.data.Session;
import com.amaannaleem.wanderleaf.ui.kit.Kit;
import com.amaannaleem.wanderleaf.ui.kit.Scenery;
import com.amaannaleem.wanderleaf.ui.kit.ScreenActivity;
import com.amaannaleem.wanderleaf.ui.tools.CurrencyActivity;
import com.google.android.material.textfield.TextInputEditText;

public class ProfileEditActivity extends ScreenActivity {
    private String photo = "";
    private ImageView face;

    private final ActivityResultLauncher<String> pick =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri == null) return;
                Net.run(() -> Media.importPhoto(this, uri), (name, e) -> {
                    if (e != null) {
                        Kit.toast(this, Kit.reason(e));
                        return;
                    }
                    photo = name;
                    face();
                });
            });

    @Override
    protected boolean once() {
        return true;
    }

    @Override
    protected int sceneType() {
        return Scenery.HILLS;
    }

    private void face() {
        if (photo.isEmpty() || !Media.file(this, photo).exists()) return;
        face.setPadding(0, 0, 0, 0);
        face.setImageTintList(null);
        Media.show(face, photo, 400);
    }

    @Override
    protected void build() {
        Doc me = Session.user();
        if (me == null) {
            finish();
            return;
        }
        head("Edit profile", me.str("email"));
        photo = me.str("photo");
        face = new ImageView(this);
        face.setBackground(k.shape(R.color.leaf_soft, 60));
        face.setOutlineProvider(ViewOutlineProvider.BACKGROUND);
        face.setClipToOutline(true);
        face.setScaleType(ImageView.ScaleType.CENTER_CROP);
        face.setImageResource(R.drawable.ic_person);
        face.setImageTintList(android.content.res.ColorStateList.valueOf(k.color(R.color.leaf)));
        face.setPadding(k.dp(28), k.dp(28), k.dp(28), k.dp(28));
        face.setContentDescription("Change photo");
        Kit.tap(face, () -> pick.launch("image/*"));
        k.add(face, 120, 120, 10);
        ((LinearLayout.LayoutParams) face.getLayoutParams()).gravity = android.view.Gravity.CENTER_HORIZONTAL;
        face();
        k.soft("Change photo", R.drawable.ic_camera, () -> pick.launch("image/*"));
        TextInputEditText name = k.field("Your name", me.str("name"));
        String[] cur = {Session.currency()};
        TextView[] v = new TextView[1];
        v[0] = k.chooser("Home currency", cur[0], R.drawable.ic_currency, x -> Kit.choose(this, "Home currency", CurrencyActivity.CODES, i -> {
            cur[0] = CurrencyActivity.CODES[i];
            v[0].setText(cur[0]);
        }));
        k.button("Save changes", R.drawable.ic_check, () -> {
            if (Kit.val(name).isEmpty() && !Kit.wrong(name, "Enter your name")) return;
            db().save(me.set("name", Kit.val(name)).set("photo", photo));
            Prefs.put("currency", cur[0]);
            Cloud.sync(this, (ok, e) -> { });
            finish();
        });
    }
}
