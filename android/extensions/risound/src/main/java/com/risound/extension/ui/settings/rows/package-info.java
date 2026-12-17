/**
 * Row builders that belong to more than one screen, and the rows that hold the project's links.
 *
 * <p>User view: these are the rows inside the settings cards - the "Cards and outlines" rows on Appearance, the custom
 * DNS and diagnostics rows on Network, the IP country block, the track version rows on Playback, and the About/Support
 * links.
 *
 * <p>Entry points: none from Kotlin patches.
 *
 * <p>Classes: {@code CardRows} (radius, outline and fill, with the card preview), {@code DnsRows} (custom DNS),
 * {@code NetDiagRows} (the network diagnostics table), {@code RegionGuardRows} (the countries of the IP country
 * block), {@code VersionRows} (speed, reverb and bass boost of a track), {@code SupportLinks} (the author's links and
 * the rows About and Support share), {@code SoundCloudLinks} (soundcloud.com links opening in RiSound).
 *
 * <p>Settings: read and written through {@code com.risound.extension.settings} and the keys kept next to each
 * feature.
 *
 * <p>Gotchas: {@code SupportLinks} is shared by two screens so they do not drift apart; change it once for both.
 */
package com.risound.extension.ui.settings.rows;
