/**
 * Data and files: reading and writing the mod's own files and preferences.
 *
 * <p>User view: settings and download records survive a restart, and a file is never seen half written.
 *
 * <p>Entry points: none from Kotlin patches.
 *
 * <p>Classes by purpose:
 * <ul>
 * <li>{@code AtomicFiles}: write through a temporary file, then move it into place in one step.</li>
 * <li>{@code BatchedPreferences}: a preferences file whose changes reach the disk together, at most once per
 * {@code FLUSH_MS}; all access must go through its one wrapper.</li>
 * <li>{@code StrictJson}: the one strict JSON reader and quoting, for the settings file and the answers of the
 * picture services.</li>
 * <li>{@code OwnPlaylists}: the playlists the app made on SoundCloud itself, the only ones it may delete.</li>
 * </ul>
 *
 * <p>Settings: none.
 *
 * <p>Gotchas: {@code StrictJson} and {@code AtomicFiles} are pure Java (or nearly) because {@code org.json} is only a
 * stub in the JVM tests; both have JUnit tests, as does the wrapper-free part of the others.
 */
package com.risound.extension.system.shared.data;
