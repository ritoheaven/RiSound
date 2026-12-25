package com.risound.extension.network.network;

import static org.junit.Assert.assertArrayEquals;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;

/** The bounded byte reader used for cover answers: the bytes up to the limit, a failure past it. */
public class StreamTextTest {
    @Test
    public void bytesAreReadWholeUnderTheLimit() throws Exception {
        byte[] data = new byte[4096];
        for (int i = 0; i < data.length; i++) data[i] = (byte) i;
        assertArrayEquals(data, StreamText.readBytes(new ByteArrayInputStream(data), data.length));
    }

    @Test(expected = IOException.class)
    public void anAnswerPastTheLimitIsRefused() throws Exception {
        StreamText.readBytes(new ByteArrayInputStream(new byte[4097]), 4096);
    }
}
