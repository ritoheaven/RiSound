/**
 * Telemetry: stops SoundCloud from creating its tracking API.
 *
 * <p>User view: with usage statistics off (the default) SoundCloud's analytics backend is never started.
 *
 * <p>Entry points (called by {@code soundcloud/analytics/DisableTelemetryPatch.kt}):
 * {@code DisableTelemetryPatch.shouldTrackTelemetry()} decides whether SoundCloud's tracker is created at all, and
 * {@code shouldTrackEvent(Object)} drops single events. Both answer from the telemetry setting.
 *
 * <p>Settings: {@code telemetry_enabled} ({@code Settings.isTelemetryEnabled()}, default off), on the privacy screen
 * {@code PrivacyScreen} of the {@code settings} package. Reports of other bundled SDKs are cut elsewhere, by
 * {@code power.PowerSavingPatch.isBackgroundReportBlocked}.
 *
 * <p>Gotchas: do not rename the method; the patch calls it by name. The only class here is
 * {@code DisableTelemetryPatch}.
 */
package com.risound.extension.network.analytics;
