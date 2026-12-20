package com.risound.extension.ui.branding;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

/** The reconciliation states: what is asked for against what the system says is enabled. */
public class LauncherAliasPlanTest {
    private static final List<String> KNOWN =
            Arrays.asList("classic", "monogram_rs", "monochrome_dark", "sc_cloud");
    private static final String DEFAULT = "classic";
    /** Every alias the branding patch declares: APP_ICONS plus SoundCloud's, in manifest order. */
    private static final List<String> MANIFEST_IDS = Arrays.asList(
            "classic", "monogram_rs", "monogram_ri", "waves_neon", "equalizer", "vinyl", "resonance",
            "aurora_emerald", "amber_fire", "cobalt_matrix", "crimson_bass", "violet_pulse", "monochrome_dark",
            "monochrome_light", "vaporwave", "gold_lux", "glass_frost", "underground", "monet_dynamic",
            "cyber_glitch",
            "sc_orange", "sc_og", "sc_black", "sc_blue", "sc_lavender", "sc_lime", "sc_sunset", "sc_soft_purple",
            "sc_hot_pink", "sc_silver", "sc_rose_gold", "sc_chrome", "sc_tie_dye", "sc_leopard");

    private static LauncherAlias.Plan plan(String desired, String... enabled) {
        return LauncherAlias.plan(desired, Arrays.asList(enabled), KNOWN, DEFAULT);
    }

    @Test
    public void desiredAloneIsEnabledAgainAndNothingIsDisabled() {
        // Applying the same icon twice must change nothing: the enable is idempotent.
        LauncherAlias.Plan plan = plan("monogram_rs", "monogram_rs");
        assertEquals("monogram_rs", plan.enable);
        assertTrue(plan.disable.isEmpty());
    }

    @Test
    public void desiredReplacesTheEntryShownSoFar() {
        LauncherAlias.Plan plan = plan("monogram_rs", "classic");
        assertEquals("monogram_rs", plan.enable);
        assertEquals(Collections.singletonList("classic"), plan.disable);
    }

    @Test
    public void desiredIsEnabledEvenWhenNothingIsEnabled() {
        LauncherAlias.Plan plan = plan("monochrome_dark");
        assertEquals("monochrome_dark", plan.enable);
        assertTrue(plan.disable.isEmpty());
    }

    @Test
    public void anInterruptedChangeLeavingOldAndNewIsFinished() {
        // Killed between enabling the new entry and disabling the old one: retrying keeps the new, drops the old.
        LauncherAlias.Plan plan = plan("monogram_rs", "classic", "monogram_rs");
        assertEquals("monogram_rs", plan.enable);
        assertEquals(Collections.singletonList("classic"), plan.disable);
    }

    @Test
    public void anInterruptedChangeIsRepairedForTheOldTargetToo() {
        // The user asks for the old variant again: the half-shown new one must not stay enabled.
        LauncherAlias.Plan plan = plan("classic", "classic", "monogram_rs");
        assertEquals("classic", plan.enable);
        assertEquals(Collections.singletonList("monogram_rs"), plan.disable);
    }

    @Test
    public void noEntryEnabledFallsBackToTheDefaultAndEnablesIt() {
        // The old scan returned the default without switching it on, leaving no launcher entry at all.
        LauncherAlias.Plan plan = plan(null);
        assertEquals(DEFAULT, plan.enable);
        assertTrue(plan.disable.isEmpty());
    }

    @Test
    public void oneEnabledEntryIsKeptWhenThereIsNoIntent() {
        LauncherAlias.Plan plan = plan(null, "monogram_rs");
        assertEquals("monogram_rs", plan.enable);
        assertTrue(plan.disable.isEmpty());
    }

    @Test
    public void severalStraysWithoutIntentFallBackToTheDefault() {
        LauncherAlias.Plan plan = plan(null, "monogram_rs", "monochrome_dark");
        assertEquals(DEFAULT, plan.enable);
        assertEquals(Arrays.asList("monogram_rs", "monochrome_dark"), plan.disable);
    }

    @Test
    public void theDefaultIsEnabledWhileStraysAreDisabled() {
        LauncherAlias.Plan plan = plan(DEFAULT, "monogram_rs");
        assertEquals(DEFAULT, plan.enable);
        assertEquals(Collections.singletonList("monogram_rs"), plan.disable);
    }

    @Test
    public void anUnknownDesiredFallsBackToAWorkingEntry() {
        LauncherAlias.Plan plan = plan("gone", "monogram_rs");
        assertEquals("monogram_rs", plan.enable);
        assertTrue(plan.disable.isEmpty());
    }

    @Test
    public void anUnknownDesiredWithNothingEnabledEnablesTheDefault() {
        LauncherAlias.Plan plan = plan("gone");
        assertEquals(DEFAULT, plan.enable);
        assertTrue(plan.disable.isEmpty());
    }

    @Test
    public void anUnfinishedIntentIsRetriedEvenAfterTheProcessWasReconciled() {
        // A failed apply leaves PENDING: the next current() must reconcile again, not trust the one-time flag.
        assertTrue(LauncherAlias.needsReconcile(true, "monogram_rs"));
        assertFalse(LauncherAlias.needsReconcile(true, null));
        // The first call of a process always checks the whole alias set.
        assertTrue(LauncherAlias.needsReconcile(false, null));
    }

    @Test
    public void onlyAMissingAliasIsIgnoredWhenSwitchingOff() {
        // Not in the manifest: no launcher entry can be left enabled.
        assertTrue(LauncherAlias.missingAlias(new IllegalArgumentException()));
        // Operational failures could leave a stray enabled: the intent is kept and retried.
        assertFalse(LauncherAlias.missingAlias(new SecurityException()));
        assertFalse(LauncherAlias.missingAlias(new RuntimeException()));
    }

    @Test
    public void theManifestSetHasEveryAliasThePatchDeclares() {
        // The picker is curated, the manifest is not: every declared alias must be reconciled, including the 13
        // RiSound variants the picker does not offer and the 13 SoundCloud icons it leaves out.
        assertEquals(MANIFEST_IDS, LauncherAlias.manifestIds());
    }

    @Test
    public void aMissingTargetKeepsTheEntryShownSoFar() {
        assertEquals("monogram_rs",
                LauncherAlias.unavailableFallback("monogram_rs", Arrays.asList("classic", "monogram_rs"), DEFAULT));
    }

    @Test
    public void aMissingTargetPrefersTheDefaultWhenItIsOn() {
        assertEquals(DEFAULT,
                LauncherAlias.unavailableFallback("gone", Arrays.asList("monogram_rs", DEFAULT), DEFAULT));
    }

    @Test
    public void aMissingTargetFallsBackToAnyEnabledEntry() {
        assertEquals("monogram_rs",
                LauncherAlias.unavailableFallback("gone", Collections.singletonList("monogram_rs"), DEFAULT));
    }

    @Test
    public void aMissingTargetWithNothingEnabledFallsBackToTheDefault() {
        assertEquals(DEFAULT, LauncherAlias.unavailableFallback("gone", Collections.emptyList(), DEFAULT));
    }
}
