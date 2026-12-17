/**
 * Finding SoundCloud's obfuscated parts by what they are, never by name.
 *
 * <p>User view: none directly; every feature that reaches into SoundCloud does it through these.
 *
 * <p>Entry points: none from Kotlin patches.
 *
 * <p>Classes by purpose:
 * <ul>
 * <li>{@code Reflect}: a field or method by type and shape, a class by name; found parts are made accessible.</li>
 * <li>{@code Getters}: calls SoundCloud's getters ({@code getUrn}, {@code getTitle}) by name, looked up once per class
 * and name.</li>
 * <li>{@code Rx}: reflective access to SoundCloud's RxJava 3 copy (operators by their unobfuscated return classes,
 * not by renamed method names).</li>
 * <li>{@code KotlinUnit}: the {@code Unit} singleton, read by type because the build renames its field.</li>
 * <li>{@code Screens.isMainActivity} and {@code PlaybackStreams.isFileStream}: questions about SoundCloud's classes
 * that several features ask the same way, answered by the end of the class name.</li>
 * </ul>
 *
 * <p>Settings: none.
 *
 * <p>Gotchas: SoundCloud's classes are renamed on every release. Fix breakage here once, not in each caller.
 */
package com.risound.extension.system.shared.reflect;
