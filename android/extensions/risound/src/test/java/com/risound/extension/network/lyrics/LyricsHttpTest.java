package com.risound.extension.network.lyrics;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.junit.Test;

public class LyricsHttpTest {
    private static InputStream stream(String text) {
        return new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    public void aSmallAnswerIsReadWhole() throws Exception {
        assertEquals("{\"lyrics\":\"la\"}", LyricsHttp.read(stream("{\"lyrics\":\"la\"}"), 64, true));
    }

    @Test
    public void anAnswerExactlyAtTheLimitIsRead() throws Exception {
        assertEquals("0123", LyricsHttp.read(stream("0123"), 4, true));
    }

    @Test
    public void aSuccessfulAnswerOverTheLimitIsAnError() {
        try {
            LyricsHttp.read(stream("0123456789"), 4, true);
            fail();
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("longer"));
        }
    }

    @Test
    public void aSampledAnswerIsCutAtTheLimit() throws Exception {
        assertEquals("0123", LyricsHttp.read(stream("0123456789"), 4, false));
    }
}
