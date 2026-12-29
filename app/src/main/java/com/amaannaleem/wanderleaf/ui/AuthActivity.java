package com.amaannaleem.wanderleaf.ui;

import static com.amaannaleem.wanderleaf.ui.kit.I18n.t;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.util.Patterns;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;

import com.amaannaleem.wanderleaf.R;
import com.amaannaleem.wanderleaf.data.Cloud;
import com.amaannaleem.wanderleaf.data.Net;
import com.amaannaleem.wanderleaf.data.Prefs;
import com.amaannaleem.wanderleaf.data.Reminders;
import com.amaannaleem.wanderleaf.data.Session;
import com.amaannaleem.wanderleaf.ui.kit.BaseActivity;
import com.amaannaleem.wanderleaf.ui.kit.Kit;
import com.amaannaleem.wanderleaf.ui.kit.SceneView;
import com.amaannaleem.wanderleaf.ui.kit.Scenery;
import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

import java.util.concurrent.Callable;

/** Log in and sign up. */
@SuppressWarnings("deprecation")
public class AuthActivity extends BaseActivity {
    private static final int EMAIL = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS;
    private static final int PASSWORD = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD;
    private static final int NAME = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PERSON_NAME
            | InputType.TYPE_TEXT_FLAG_CAP_WORDS;

    private Kit k;
    private boolean signUp;
    private MaterialButton go;

    private final ActivityResultLauncher<Intent> google =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), r -> {
                try {
                    GoogleSignInAccount a = GoogleSignIn.getSignedInAccountFromIntent(r.getData()).getResult(ApiException.class);
                    enter(() -> {
                        Cloud.google(this, a.getIdToken());
                        return true;
                    });
                } catch (ApiException e) {
                    if (r.getResultCode() == RESULT_OK || e.getStatusCode() == 10) {
                        Kit.toast(this, "Google login did not work. Check that your SHA-1 is added in Firebase.");
                    }
                }
            });

    @Override
    protected void onCreate(@Nullable Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_auth);
        ((SceneView) findViewById(R.id.scene)).scene(Scenery.HILLS, 4, true);
        LinearLayout body = findViewById(R.id.body);
        k = new Kit(body);
        bars(findViewById(R.id.root), (top, bottom) ->
                body.setPadding(k.dp(24), k.dp(22), k.dp(24), bottom + k.dp(24)));
        show();
    }

    private void show() {
        k.clear();
        k.title(signUp ? "Create your account" : "Welcome back");
        k.note(signUp ? "Your trips, budgets and memories in one place." : "Log in to pick up where you left off.");
        TextInputEditText name = signUp ? k.field("Your name", "", NAME) : null;
        TextInputEditText email = k.field("Email", "", EMAIL);
        TextInputEditText pass = k.field("Password", "", PASSWORD);
        if (!signUp) {
            TextView forgot = k.wide(k.label("Forgot password?", 14, R.color.leaf, R.font.body_bold), 0);
            forgot.setGravity(Gravity.END);
            forgot.setPadding(0, k.dp(12), 0, k.dp(6));
            forgot.setOnClickListener(v -> forgot(Kit.val(email)));
        }
        go = k.button(signUp ? "Create account" : "Log in", 0, () -> {
            String mail = Kit.val(email), secret = pass.getText() == null ? "" : pass.getText().toString();
            if (name != null && Kit.val(name).isEmpty() && !Kit.wrong(name, "Enter your name")) return;
            if (!Patterns.EMAIL_ADDRESS.matcher(mail).matches() && !Kit.wrong(email, "Enter a valid email")) return;
            if (secret.length() < (signUp ? 8 : 1)
                    && !Kit.wrong(pass, signUp ? "Use at least 8 characters" : "Enter your password")) return;
            String who = name == null ? "" : Kit.val(name);
            boolean fresh = signUp;
            enter(() -> {
                if (Cloud.ready()) {
                    if (fresh) Cloud.signUp(this, who, mail, secret);
                    else Cloud.login(this, mail, secret);
                } else {
                    Session.start((fresh ? Session.localSignUp(this, who, mail, secret)
                            : Session.localLogin(this, mail, secret)).id);
                }
                return true;
            });
        });
        k.soft("Continue with Google", R.drawable.ic_google, this::google);
        TextView swap = k.wide(k.label(signUp ? "Already have an account? Log in" : "New here? Create an account",
                15, R.color.leaf, R.font.body_bold), 6);
        swap.setGravity(Gravity.CENTER);
        swap.setPadding(0, k.dp(14), 0, k.dp(14));
        swap.setOnClickListener(v -> {
            signUp = !signUp;
            show();
        });
        k.reveal();
    }

    private void enter(Callable<Boolean> job) {
        go.setEnabled(false);
        go.setText(t("One moment..."));
        Net.run(job, (ok, e) -> {
            if (isDestroyed()) return;
            if (e != null) {
                go.setEnabled(true);
                go.setText(t(signUp ? "Create account" : "Log in"));
                Kit.toast(this, Kit.reason(e));
                return;
            }
            Prefs.put("welcomed", true);
            Reminders.scheduleAll(this);
            Cloud.sync(this, (done, error) -> { });
            startActivity(new Intent(this, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        });
    }

    @SuppressLint("DiscouragedApi")
    private void google() {
        // Google login writes this value into the app when google-services.json is added.
        int id = getResources().getIdentifier("default_web_client_id", "string", getPackageName());
        if (!Cloud.ready() || id == 0) {
            Kit.toast(this, "Google login starts working after you connect Firebase. See README.");
            return;
        }
        GoogleSignInOptions o = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(getString(id)).requestEmail().build();
        google.launch(GoogleSignIn.getClient(this, o).getSignInIntent());
    }

    private void forgot(String typed) {
        Kit.sheet(this, "Reset your password", (s, d) -> {
            if (!Cloud.ready()) {
                s.note("This account is saved only on this phone, so no reset email can be sent. "
                        + "Password reset starts working after you connect Firebase.");
                s.button("OK", 0, d::dismiss);
                return;
            }
            s.note("We will email you a link to choose a new password.");
            TextInputEditText e = s.field("Email", typed, EMAIL);
            s.button("Send link", R.drawable.ic_mail, () -> {
                if (!Patterns.EMAIL_ADDRESS.matcher(Kit.val(e)).matches() && !Kit.wrong(e, "Enter a valid email")) return;
                String mail = Kit.val(e);
                Net.run(() -> {
                    Cloud.resetPassword(mail);
                    return true;
                }, (ok, x) -> {
                    d.dismiss();
                    Kit.toast(this, x == null ? "If this email has an account, the link is on its way." : Kit.reason(x));
                });
            });
        });
    }
}
