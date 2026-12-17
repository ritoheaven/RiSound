package com.risound.extension.download.local;

import android.app.Activity;
import android.content.Context;

import com.risound.extension.ui.theme.RiSoundTheme;

/** The base of RiSound's invisible screens of the local music: dark like SoundCloud's own screens. */
abstract class LocalActivity extends Activity {
    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(base);
        // Dark like SoundCloud's own screens, whatever the phone's mode.
        RiSoundTheme.forceDark(this, base);
    }
}
