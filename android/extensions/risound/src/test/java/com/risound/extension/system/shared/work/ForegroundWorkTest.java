package com.risound.extension.system.shared.work;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ForegroundWorkTest {
    @Test
    public void beforeAndroid13UpdatesNeedNoPermission() {
        assertTrue(ForegroundWork.canPostUpdate(32, false));
        assertTrue(ForegroundWork.canPostUpdate(32, true));
    }

    @Test
    public void fromAndroid13UpdatesNeedTheNotificationPermission() {
        assertFalse(ForegroundWork.canPostUpdate(33, false));
        assertTrue(ForegroundWork.canPostUpdate(33, true));
    }

    @Test
    public void oldWorkCannotEndANewerForegroundService() {
        assertFalse(ForegroundWork.isCurrentGeneration(8, 7));
        assertTrue(ForegroundWork.isCurrentGeneration(8, 8));
        assertFalse(ForegroundWork.isCurrentGeneration(8, 0));
    }
}
