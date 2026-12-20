package com.risound.extension.system.permissions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Test;

public class WelcomePermissionsTickTest {
    @Before
    public void fresh() {
        WelcomeLock.reset();
    }

    @Test
    public void aDestroyedScreenStopsTheTickEvenWhileTheDialogReportsShown() {
        // The regression: the dialog of a destroyed screen can still say it is showing, and the tick
        // then reposted for ever without spending any time.
        assertFalse(WelcomePermissions.countTick(1_000, true, true, true));
        assertEquals(10, WelcomeLock.secondsLeft());
    }

    @Test
    public void timeInFrontCountsAndTheTickGoesOnWhileLocked() {
        assertTrue(WelcomePermissions.countTick(2_500, true, true, false));
        assertEquals(8, WelcomeLock.secondsLeft());
    }

    @Test
    public void timeBehindTheGreetingIsNotCountedButTheTickWaitsForIt() {
        assertTrue(WelcomePermissions.countTick(2_500, false, true, false));
        assertEquals(10, WelcomeLock.secondsLeft());
    }

    @Test
    public void aClosedGreetingStopsTheTick() {
        assertFalse(WelcomePermissions.countTick(1_000, false, false, false));
    }

    @Test
    public void theTickStopsOnceTheLockIsOver() {
        assertFalse(WelcomePermissions.countTick(10_000, true, true, false));
        assertEquals(0, WelcomeLock.secondsLeft());
    }
}
