package com.risound.extension.audio.player;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class NextTrackPreloadTest {
    @Test
    public void theQueueIsNotReadWhileALoadRunsOrRightAfterOne() {
        // A load is in flight: no second one, however long ago the last check was.
        assertFalse(NextTrackPreload.shouldCheck(true, 100_000, 0));
        assertFalse(NextTrackPreload.shouldCheck(true, 100_000, 99_000));
        // Four seconds between two checks, so a track playing on does not reflect over the queue twice a second.
        assertFalse(NextTrackPreload.shouldCheck(false, 3_999, 0));
        assertTrue(NextTrackPreload.shouldCheck(false, 4_000, 0));
        assertTrue(NextTrackPreload.shouldCheck(false, 9_000, 5_000));
        // A new track resets the wait (onTrackChanged sets the last check to 0): the next report at a normal uptime
        // checks at once.
        assertTrue(NextTrackPreload.shouldCheck(false, 123_456, 0));
    }
}
