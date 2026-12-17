package com.risound.extension.download.download;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.Locale;

public class DownloadFailuresTest {
    private Locale locale;

    @Before
    public void setUp() {
        locale = Locale.getDefault();
        DownloadFailures.clearAll();
    }

    @After
    public void tearDown() {
        DownloadFailures.clearAll();
        Locale.setDefault(locale);
    }

    @Test
    public void englishSummaryNamesThreeTracksThenCountsTheRest() {
        Locale.setDefault(Locale.ENGLISH);
        for (int i = 1; i <= 5; i++) DownloadFailures.record(String.valueOf(i), "Artist " + i + " - Title " + i);

        assertEquals("Could not download 5 tracks: Artist 1 - Title 1, Artist 2 - Title 2, "
                        + "Artist 3 - Title 3 and 2 more",
                DownloadFailures.summary());
        assertTrue(DownloadFailures.contains("4"));
    }

    @Test
    public void russianSummaryUsesTheRightPlural() {
        Locale.setDefault(new Locale("ru"));

        DownloadFailures.record("1", null);
        assertEquals("Не удалось скачать 1 трек", DownloadFailures.summary());

        DownloadFailures.record("2", null);
        assertEquals("Не удалось скачать 2 трека", DownloadFailures.summary());

        DownloadFailures.record("3", "Artist - Title");
        DownloadFailures.record("4", null);
        DownloadFailures.record("5", null);
        assertEquals("Не удалось скачать 5 треков: Artist - Title и ещё 4", DownloadFailures.summary());
    }

    @Test
    public void aTrackWithoutTitleIsCountedButNotNamed() {
        Locale.setDefault(Locale.ENGLISH);
        DownloadFailures.record("11", null);
        DownloadFailures.record("12", "Known");

        assertEquals("Could not download 2 tracks: Known and 1 more", DownloadFailures.summary());
    }

    @Test
    public void theSameTrackTwiceCountsOnce() {
        Locale.setDefault(Locale.ENGLISH);
        DownloadFailures.record("7", "A - B");
        DownloadFailures.record("7", "A - B");

        assertEquals("Could not download 1 track: A - B", DownloadFailures.summary());
    }

    @Test
    public void aTrackStartedAgainLeavesTheFailures() {
        DownloadFailures.record("1", "First");
        DownloadFailures.record("2", "Second");
        DownloadFailures.clear("1");

        assertFalse(DownloadFailures.contains("1"));
        assertTrue(DownloadFailures.contains("2"));
    }

    @Test
    public void theReportIsTakenOnceAndClearsTheFailures() {
        DownloadFailures.record("1", "A - B");

        DownloadFailures.Report report = DownloadFailures.takeReport();
        assertNotNull(report);
        assertEquals(1, report.count);
        assertEquals("1 (A - B)", report.details);
        assertFalse(DownloadFailures.contains("1"));
        assertNull(DownloadFailures.takeReport());
        assertNull(DownloadFailures.summary());
    }
}
