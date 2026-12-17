package com.risound.extension.ui.settings.framework;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import com.risound.extension.ui.settings.ReVancedSettingsActivity;

/**
 * One screen of the settings. The Activity only shows it and passes on what happens to it (back, resume, results of
 * other screens); each kind of screen answers for itself.
 */
public abstract class SettingsScreen {
    protected final ReVancedSettingsActivity activity;
    protected final SettingsUi ui;

    protected SettingsScreen(SettingsUi ui) {
        this.ui = ui;
        this.activity = ui.activity;
    }

    /** The views of the screen. */
    public abstract View create();

    /** Scrolls to the row the search led to and lets it glow; screens without a list ignore it. */
    public void revealRow(String title) {
    }

    /** True if the screen took the back press (a closing search, say). */
    public boolean onBackPressed() {
        return false;
    }

    public void onResume() {
    }

    public void onRestart() {
    }

    public void onDestroy() {
    }

    /** What the screen keeps for the system to hand back when the Activity is made again. */
    public void onSaveInstanceState(Bundle outState) {
    }

    public void onActivityResult(int requestCode, int resultCode, Intent data) {
    }

    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
    }
}
