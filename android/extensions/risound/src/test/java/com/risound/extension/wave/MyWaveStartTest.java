package com.risound.extension.wave;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/**
 * A track the person starts while the wave's first batch is being built must drop that batch: the delayed build
 * result may not take over the track the person chose.
 */
public class MyWaveStartTest {
    /** The static state the start and the switch touch; kept and put back so the tests of the class leave no trace. */
    private static final String[] FIELDS = {"active", "starting", "startingBuild", "building", "holdUntil",
            "waveGeneration", "current", "problem", "emptyBatches", "nextBatchAt", "restored"};

    private final Map<String, Object> saved = new HashMap<>();
    private Collection<String> savedQueue;

    @Before
    @SuppressWarnings("unchecked")
    public void snapshot() throws Exception {
        for (String name : FIELDS) saved.put(name, get(name));
        savedQueue = new ArrayList<>((Set<String>) get("QUEUED"));
    }

    @After
    @SuppressWarnings("unchecked")
    public void restore() throws Exception {
        for (String name : FIELDS) set(name, saved.get(name));
        Set<String> queue = (Set<String>) get("QUEUED");
        queue.clear();
        queue.addAll(savedQueue);
    }

    @Test
    public void aTrackStartedWhileTheFirstBatchBuildsDropsTheBuiltResult() throws Exception {
        // The tab's tap: the first batch begins to build off the main thread.
        int gen = MyWave.beginStart();
        assertTrue(MyWave.startStillWanted(gen));

        // The person starts a track that is not the wave's: the switch gate runs on the player's thread.
        MyWave.onTrackChanged("soundcloud:tracks:999");

        assertFalse((Boolean) get("active"));
        assertFalse((Boolean) get("starting"));
        assertFalse((Boolean) get("startingBuild"));
        assertEquals(gen + 1, (int) (Integer) get("waveGeneration"));
        assertFalse(MyWave.startStillWanted(gen));

        // The delayed result of that build does not play: play() stops at the gate, before the player.
        play(gen);
        assertTrue(((Set<?>) get("QUEUED")).isEmpty());
        assertNull(get("problem"));

        // A new start is a new generation: only its result goes on to the player.
        int fresh = MyWave.beginStart();
        assertTrue(MyWave.startStillWanted(fresh));
        assertFalse(MyWave.startStillWanted(gen));
        play(fresh);
        // The gate let it through; the JVM has no player, so it stops at the player check.
        assertNotNull(get("problem"));
    }

    /** Runs the production play() of a built batch, as the delayed background result does. */
    private static void play(int gen) throws Exception {
        Method play = MyWave.class.getDeclaredMethod("play", List.class, int.class);
        play.setAccessible(true);
        play.invoke(null, Collections.singletonList("soundcloud:tracks:1"), gen);
    }

    private static Object get(String name) throws Exception {
        Field field = MyWave.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(null);
    }

    private static void set(String name, Object value) throws Exception {
        Field field = MyWave.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(null, value);
    }
}
