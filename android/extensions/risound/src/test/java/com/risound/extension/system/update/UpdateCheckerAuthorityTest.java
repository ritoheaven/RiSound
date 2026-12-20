package com.risound.extension.system.update;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import org.junit.Test;

public class UpdateCheckerAuthorityTest {
    private static final String PACKAGE = "com.risound.app";

    @Test
    public void updaterAuthorityIsUniqueNextToTheHostFileProvider() {
        String authority = UpdateChecker.fileProviderAuthority(PACKAGE);
        assertEquals("com.risound.app.risound.fileprovider", authority);
        // The patched SoundCloud manifest already has its own "<package>.fileprovider" provider.
        assertNotEquals(PACKAGE + ".fileprovider", authority);
    }
}
