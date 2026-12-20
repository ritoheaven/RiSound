package com.risound.extension.download.local.library;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

public class LocalMusicTest {
    @Test
    public void onlyTheEntriesThePlayerTookAreKept() {
        List<String> urns = new ArrayList<>();
        List<String> taken = LocalMusic.accepted(
                Arrays.asList("soundcloud:tracks:1", "file:/gone.mp3", "soundcloud:tracks:2"),
                entry -> entry.startsWith("file:") ? null : entry,
                urns);
        assertEquals(Arrays.asList("soundcloud:tracks:1", "soundcloud:tracks:2"), taken);
        assertEquals(Arrays.asList("soundcloud:tracks:1", "soundcloud:tracks:2"), urns);
    }

    @Test
    public void nothingThePlayerTakesLeavesTheQueueEmpty() {
        List<String> urns = new ArrayList<>();
        assertTrue(LocalMusic.accepted(Collections.singletonList("file:/gone.mp3"), entry -> null, urns).isEmpty());
        assertTrue(urns.isEmpty());
    }
}
