/**
 * Small helpers that several features share. Look here before writing a new utility; do not copy these into a feature.
 *
 * <p>User view: none directly. These packages give the whole mod the same language switching, dialog look, reflection
 * and file handling.
 *
 * <p>Entry points: none from Kotlin patches. (The mod-wide {@code Utils}, {@code Logger} and {@code PlaybackLog} are not
 * here but in the separate module {@code extensions/risound-shared}, package {@code app.revanced.extension.shared}.)
 *
 * <p>The helpers are grouped by what they are about; this package holds only the map:
 * <ul>
 * <li>{@code shared.text}: text and language: {@code Lang}, {@code SearchText}, {@code Urns}, {@code CleanLinks},
 * {@code CleanShareLinks}.</li>
 * <li>{@code shared.ui}: drawing and views: {@code Dimens}, {@code Colors}, {@code DesignTokens}, the dialogs and
 * toasts, the placement helpers, the A9 loader and its mark, {@code AppResources}, {@code ReorderColumn}.</li>
 * <li>{@code shared.reflect}: finding SoundCloud's obfuscated parts: {@code Reflect}, {@code Getters}, {@code Rx},
 * {@code KotlinUnit}, {@code Screens}, {@code PlaybackStreams}.</li>
 * <li>{@code shared.data}: data and files: {@code AtomicFiles}, {@code BatchedPreferences}, {@code StrictJson},
 * {@code OwnPlaylists}.</li>
 * <li>{@code shared.work}: work and threading: {@code SerialWork}, {@code ForegroundWork}, {@code CallSlot}.</li>
 * </ul>
 *
 * <p>Settings: none.
 *
 * <p>Gotchas: the non-UI helpers must stay free of feature packages (only some UI ones look outward, as their package
 * says); the pure classes {@code Colors}, {@code Lang}, {@code Reflect}, {@code AtomicFiles}, {@code StrictJson} and
 * {@code Urns} have JUnit tests. SoundCloud's classes are renamed on every release, so {@code Reflect} and {@code Rx}
 * find them by shape; fix breakage there once, not in each caller.
 */
package com.risound.extension.system.shared;
