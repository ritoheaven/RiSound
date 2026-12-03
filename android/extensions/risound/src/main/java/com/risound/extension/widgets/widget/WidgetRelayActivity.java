package com.risound.extension.widgets.widget;

import android.app.Activity;
import android.os.Bundle;

/** Legacy manifest stub kept for patch compatibility. */
public final class WidgetRelayActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        finish();
        overridePendingTransition(0, 0);
    }
}
