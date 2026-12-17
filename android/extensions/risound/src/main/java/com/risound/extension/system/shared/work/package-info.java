/**
 * Work and threading: running work in the background, and carrying a value across hooks on one thread.
 *
 * <p>User view: a transfer from another service keeps running, with a quiet notification, while the user leaves the
 * app; hundreds of finished downloads are handled one after another without a thread each.
 *
 * <p>Entry points: none from Kotlin patches.
 *
 * <p>Classes by purpose:
 * <ul>
 * <li>{@code SerialWork}: an executor of one thread that runs tasks one after another and ends when idle.</li>
 * <li>{@code ForegroundWork}: a foreground service with a quiet notification that keeps the app alive during long
 * work; added to the manifest by the local music patch, with the type "dataSync".</li>
 * <li>{@code CallSlot}: a value carried from the start of a SoundCloud call to its result on the same thread; a value
 * is taken once.</li>
 * </ul>
 *
 * <p>Settings: none.
 *
 * <p>Gotchas: {@code ForegroundWork} is a {@code Service}; {@code CallSlot} relies on the two hooks running on the
 * same thread.
 */
package com.risound.extension.system.shared.work;
