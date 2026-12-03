package com.risound.extension.ui.wallpaper;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;
import java.util.Locale;

/** The wallpaper source registry and Wallhaven source tests. */
public class WallpaperSourcesTest {

    @Test
    public void wallhavenIsPrimarySource() {
        WallpaperSource[] all = WallpaperSources.all();
        assertEquals(1, all.length);
        assertEquals("wallhaven", all[0].id());
        assertSame(Wallhaven.SOURCE, all[0]);
    }

    @Test
    public void aSavedIdFindsItsSourceAndAnUnknownOneFindsWallhaven() {
        assertEquals("wallhaven", WallpaperSources.byId("wallhaven").id());
        assertEquals("wallhaven", WallpaperSources.byId("flickr").id());
        assertEquals("wallhaven", WallpaperSources.byId(null).id());
        assertEquals("wallhaven", WallpaperSources.byId("").id());
    }

    @Test
    public void everyAddressBelongsToTheSourceOfItsHostOrToNone() {
        assertEquals("wallhaven", WallpaperSources.owning("https://th.wallhaven.cc/orig/dp/dpm5ll.jpg").id());
        assertEquals("wallhaven", WallpaperSources.owning("https://w.wallhaven.cc/full/dp/wallhaven-dpm5ll.jpg").id());
        assertNull(WallpaperSources.owning("https://th.wallhaven.cc.attacker.org/x.jpg"));
        assertNull(WallpaperSources.owning("http://th.wallhaven.cc/x.jpg"));
        assertNull(WallpaperSources.owning(""));
        assertNull(WallpaperSources.owning(null));
    }

    @Test
    public void sourceProperties() {
        WallpaperSource source = Wallhaven.SOURCE;
        assertEquals("wallhaven", source.id());
        assertEquals("Wallhaven", source.name());
        assertFalse(source.curatedOnly());
        assertNull(source.imageGate());
    }
}
