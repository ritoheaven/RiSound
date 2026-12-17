/**
 * The shared foundation of local music: the entry model, SoundCloud urn reflection, preferences, files and covers.
 *
 * <p>{@code Entry} is one track of a playlist that exists only on this phone - {@code FileEntry} for an imported
 * file, {@code TrackEntry} for a SoundCloud track - and the code that handles entries never asks which kind it has.
 * The stored text is kept in users' preferences and batch reports, so its format does not change:
 * {@code soundcloud:tracks:123} and {@code file:/data/.../imported/name.mp3}.
 *
 * <p>{@code LocalUrns} finds and makes SoundCloud's {@code Urn} objects by reflection (the class names are shrunk,
 * so only structure is relied on). {@code LocalPrefs}, {@code LocalText}, {@code FileIo}, {@code TimedCache},
 * {@code Debounced} and {@code PositionStore} are the small device helpers every other package uses.
 * {@code LocalCovers} keeps covers of imported tracks and playlists as files, apart from the audio; the pictures
 * themselves - downloading, squaring, decoding small - are {@code CoverImages}.
 */
package com.risound.extension.download.local.core;
