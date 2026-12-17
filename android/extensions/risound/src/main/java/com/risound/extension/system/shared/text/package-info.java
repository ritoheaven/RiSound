/**
 * Text, language and links: the words the mod shows and the text it reads.
 *
 * <p>User view: the switch of the welcome screen changes the language of every label at once
 * ({@code Lang.text(russian, english)}); a copied SoundCloud link loses its tracking parameters.
 *
 * <p>Entry points: none from Kotlin patches.
 *
 * <p>Classes by purpose:
 * <ul>
 * <li>Language: {@code Lang.text(russian, english)} and {@code Lang.russian()} (the app language, read each time,
 * because it can change while the app runs).</li>
 * <li>Search: {@code SearchText} (lower case, "ё" as "е", every run of other characters as one space; a query matches
 * when each of its words is in the text). Pure Java.</li>
 * <li>Addresses: {@code Urns} (urn strings such as {@code soundcloud:tracks:123}; the reflection version is
 * {@code local.LocalUrns}). Pure Java.</li>
 * <li>Links: {@code CleanLinks} (strips {@code si}, {@code ref}, {@code utm_*}, {@code p} and {@code c}), and
 * {@code CleanShareLinks} (watches the clipboard and cleans a copied SoundCloud link when the setting is on).</li>
 * </ul>
 *
 * <p>Settings: {@code CleanShareLinks} follows {@code BoolSettings.CLEAN_SHARE_LINKS}.
 *
 * <p>Gotchas: {@code Lang}, {@code SearchText} and {@code Urns} are pure Java and have JUnit tests;
 * {@code CleanShareLinks} is the only one that needs Android (the clipboard).
 */
package com.risound.extension.system.shared.text;
