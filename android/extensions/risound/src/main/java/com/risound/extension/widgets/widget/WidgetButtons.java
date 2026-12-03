package com.risound.extension.widgets.widget;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

/**
 * Direct broadcast wiring for player widget buttons without OEM activity relay hacks.
 */
public final class WidgetButtons {
    private WidgetButtons() {
    }

    /** Injection point. Passes widget button broadcasts directly. */
    public static PendingIntent pending(Context context, int code, Intent intent, int flags) {
        return PendingIntent.getBroadcast(context, code, intent, flags);
    }
}
