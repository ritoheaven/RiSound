package com.risound.extension.audio.stats;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;

public class TrackTitleResolverTest {
    @Test
    public void theTitleCacheKeepsOnlyTheNewest() throws Exception {
        JSONObject titles = new JSONObject();
        for (int i = 0; i < 5; i++) titles.put("t" + i, i);
        List<String> order = new ArrayList<>();
        for (Iterator<String> keys = titles.keys(); keys.hasNext(); ) order.add(keys.next());
        TrackTitleResolver.dropOldest(titles, 3);
        assertEquals(3, titles.length());
        // Whatever order the JSONObject keeps (Android's keeps the insertion order), the entries first in it go.
        for (String key : order.subList(0, 2)) assertFalse(titles.has(key));
        for (String key : order.subList(2, 5)) assertTrue(titles.has(key));
        // Under the bound nothing goes.
        TrackTitleResolver.dropOldest(titles, 3);
        assertEquals(3, titles.length());
    }

    @Test
    public void notFoundMarksGoOnceTheirRetryIsOver() throws Exception {
        JSONObject marks = new JSONObject();
        marks.put("old", 1_000);
        marks.put("edge", 5_000);
        marks.put("new", 9_000);
        TrackTitleResolver.dropOlderThan(marks, 5_000);
        // The mark exactly at the retry time is still kept: only older ones change nothing any more.
        assertEquals(2, marks.length());
        assertTrue(marks.has("edge"));
        assertTrue(marks.has("new"));
    }

    @Test
    public void foundTitlesAreRemovedFromTheListOnce() {
        List<String> missing = new ArrayList<>(Arrays.asList("a", "b", "c", "b", "d"));
        TrackTitleResolver.removeFound(missing, new HashSet<>(Arrays.asList("b", "d", "not asked")));
        assertEquals(Arrays.asList("a", "c"), missing);
        // Nothing found: the list is untouched.
        TrackTitleResolver.removeFound(missing, new HashSet<>());
        assertEquals(Arrays.asList("a", "c"), missing);
    }
}
