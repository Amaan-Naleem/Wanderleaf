package com.amaannaleem.wanderleaf.ui.kit;

import android.text.Editable;
import android.text.TextWatcher;

/** Runs something after the text in a field changes. */
public class After implements TextWatcher {
    private final Runnable go;

    public After(Runnable go) {
        this.go = go;
    }

    @Override
    public void beforeTextChanged(CharSequence s, int a, int b, int c) {
    }

    @Override
    public void onTextChanged(CharSequence s, int a, int b, int c) {
    }

    @Override
    public void afterTextChanged(Editable e) {
        go.run();
    }
}
