/**
 * The live preview cards shown next to the settings that shape them: each card draws a small, real piece of the app
 * and reacts at once to the change, so the choice is seen before it is applied.
 *
 * <p>User view: while adjusting cards, crossfade, the mini player, the player buttons, the wave or the app icon, a
 * miniature of the result sits under the controls and moves with the finger.
 *
 * <p>Entry points: none from Kotlin patches. The cards are built by the screen that owns the setting ({@code
 * screens.AppearanceScreen}, {@code screens.PlaybackScreen}, {@code screens.WaveScreen}, {@code rows.CardRows},
 * {@code rows.VersionRows}, {@code screens.RecommendationsScreen}, {@code screens.NetworkScreen},
 * {@code screens.MusicScreen}, {@code screens.AppIconScreen}).
 *
 * <p>Classes: {@code AppIconPreviewCard}, {@code CardsPreviewCard}, {@code CrossfadeCurveGraph},
 * {@code DuplicateFilterPreviewCard}, {@code FloatingMiniPlayerPreviewCard}, {@code MusicImportPreviewCard},
 * {@code NetworkRoutingPreviewCard}, {@code ParticlePreviewCard}, {@code PlayerButtonsPreviewBar},
 * {@code TrackVersionPreviewCard}, {@code WaveRadialPreviewCard}.
 *
 * <p>Settings: none of their own; they read the values the owning screen hands them.
 *
 * <p>Gotchas: a card is a plain Android view drawn by hand - no XML, no Compose - and must not keep state the screen
 * does not; it is built again when the screen is.
 */
package com.risound.extension.ui.settings.preview;
