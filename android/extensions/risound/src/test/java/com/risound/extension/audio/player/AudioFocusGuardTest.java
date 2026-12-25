package com.risound.extension.audio.player;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Test;

public class AudioFocusGuardTest {
    private static final int GRANTED = 1;
    private static final int FAILED = 0;
    private static final int DELAYED = 2;

    private static final int GAIN = 1;
    private static final int LOSS = -1;
    private static final int LOSS_TRANSIENT = -2;
    private static final int LOSS_TRANSIENT_CAN_DUCK = -3;

    private static final int STATE_READY = 2;
    private static final int STATE_ENDED = 4;

    @Before
    public void forgetFocus() {
        AudioFocusGuard.forgetFocus();
    }

    @Test
    public void aGrantAlwaysAllowsPlayback() {
        assertTrue(AudioFocusGuard.mayPlay(false, GRANTED));
        assertTrue(AudioFocusGuard.mayPlay(true, GRANTED));
    }

    @Test
    public void aRefusalWhileTheFocusIsHeldIsIgnored() {
        // The automatic next track in the background: Android may answer FAILED although the focus is held.
        assertTrue(AudioFocusGuard.mayPlay(true, FAILED));
        assertTrue(AudioFocusGuard.mayPlay(true, DELAYED));
    }

    @Test
    public void aRefusalWithoutTheFocusStopsThePlayer() {
        assertFalse(AudioFocusGuard.mayPlay(false, FAILED));
        assertFalse(AudioFocusGuard.mayPlay(false, DELAYED));
    }

    @Test
    public void aRequestIsSkippedOnlyWhileTheFocusIsHeld() {
        assertFalse(AudioFocusGuard.shouldSkipRequest(false));
        assertTrue(AudioFocusGuard.shouldSkipRequest(true));
    }

    @Test
    public void aGrantRemembersTheFocus() {
        assertTrue(AudioFocusGuard.onRequestResult(GRANTED));
        assertTrue(AudioFocusGuard.isFocusHeld());
    }

    @Test
    public void aHeldFocusAllowsDelayedAndFailedResults() {
        assertTrue(AudioFocusGuard.onRequestResult(GRANTED));

        assertTrue(AudioFocusGuard.isFocusHeld());
        assertTrue(AudioFocusGuard.skipRequest());
        assertTrue(AudioFocusGuard.mayPlay(AudioFocusGuard.isFocusHeld(), DELAYED));

        assertTrue(AudioFocusGuard.mayPlay(AudioFocusGuard.isFocusHeld(), FAILED));
        assertTrue(AudioFocusGuard.isFocusHeld());
    }

    @Test
    public void aRefusalWithoutTheFocusIsNotRemembered() {
        assertFalse(AudioFocusGuard.onRequestResult(FAILED));
        assertFalse(AudioFocusGuard.isFocusHeld());
    }

    @Test
    public void gainHoldsTheFocus() {
        AudioFocusGuard.onFocusChange(GAIN);
        assertTrue(AudioFocusGuard.isFocusHeld());
    }

    @Test
    public void lossAndTransientLossReleaseTheFocus() {
        AudioFocusGuard.onFocusChange(GAIN);
        AudioFocusGuard.onFocusChange(LOSS_TRANSIENT);
        assertFalse(AudioFocusGuard.isFocusHeld());

        AudioFocusGuard.onFocusChange(GAIN);
        AudioFocusGuard.onFocusChange(LOSS);
        assertFalse(AudioFocusGuard.isFocusHeld());
    }

    @Test
    public void duckingKeepsTheFocus() {
        AudioFocusGuard.onFocusChange(GAIN);
        AudioFocusGuard.onFocusChange(LOSS_TRANSIENT_CAN_DUCK);
        assertTrue(AudioFocusGuard.isFocusHeld());
    }

    @Test
    public void anAbandonedFocusIsForgotten() {
        AudioFocusGuard.onFocusChange(GAIN);
        AudioFocusGuard.onAbandon();
        assertFalse(AudioFocusGuard.isFocusHeld());
        assertFalse(AudioFocusGuard.skipRequest());
    }

    @Test
    public void anEndedEventOfAPausedPlayerIsIgnored() {
        assertTrue(AudioFocusGuard.ignoreEndedWhilePaused(false, STATE_ENDED));
    }

    @Test
    public void aRealCompletionIsNotIgnored() {
        assertFalse(AudioFocusGuard.ignoreEndedWhilePaused(true, STATE_ENDED));
        assertFalse(AudioFocusGuard.ignoreEndedWhilePaused(false, STATE_READY));
        assertFalse(AudioFocusGuard.ignoreEndedWhilePaused(true, STATE_READY));
    }
}
