package com.risound.extension.network.search;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class PlayerCipherTest {
    @Test
    public void decodesJsonEscapesWithoutReinterpretingAnEscapedBackslash() {
        assertEquals("\\n", PlayerCipher.unquoteJsString("\"\\\\n\""));
        assertEquals("line\nnext", PlayerCipher.unquoteJsString("\"line\\nnext\""));
        assertEquals("\"quoted\"", PlayerCipher.unquoteJsString("\"\\\"quoted\\\"\""));
        assertEquals("/", PlayerCipher.unquoteJsString("\"\\/\""));
        assertEquals("\b\f", PlayerCipher.unquoteJsString("\"\\b\\f\""));
        assertEquals("A", PlayerCipher.unquoteJsString("\"\\u0041\""));
        assertEquals("", PlayerCipher.unquoteJsString("\"\""));
        assertEquals("null", PlayerCipher.unquoteJsString("\"null\""));
        assertEquals("plain", PlayerCipher.unquoteJsString("plain"));
    }

    @Test
    public void nullJavascriptResultsStayNull() {
        assertNull(PlayerCipher.unquoteJsString(null));
        assertNull(PlayerCipher.unquoteJsString("null"));
    }
}
