package com.risound.extension.audio.player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.function.LongSupplier;

import org.junit.Test;

import com.risound.extension.audio.stats.ListeningStats;

public class CrossfadeOverlapTest {
    private static final long FADE = 6_000;
    private static final long FADE_STARTS = 1_000;

    @Test
    public void theSecondPlayerStartsALittleBeforeTheFade() {
        // The lead is 250 ms: the player is started early enough to be heard from the fade's start.
        assertEquals(FADE_STARTS - 250, CrossfadeOverlap.startAt(FADE_STARTS));
    }

    @Test
    public void theGaplessChangeStartsJustBeforeTheEndNotEarlier() {
        // No fade: the sound is not faded in, so the lead is only what a started player needs to make its first sound.
        assertEquals(FADE_STARTS - 80, CrossfadeOverlap.startAt(FADE_STARTS, 0));
        assertEquals(FADE_STARTS - 250, CrossfadeOverlap.startAt(FADE_STARTS, FADE));
    }

    @Test
    public void withoutAFadeTheSecondPlayerIsFullFromTheEndOfTheTrack() {
        assertEquals(0f, CrossfadeOverlap.fadeInLevel(FADE_STARTS - 1, FADE_STARTS, 0), 0f);
        assertEquals(1f, CrossfadeOverlap.fadeInLevel(FADE_STARTS + 1, FADE_STARTS, 0), 0f);
    }

    @Test
    public void theFadeInIsSilentBeforeItStartsAndFullAtItsEnd() {
        assertEquals(0f, CrossfadeOverlap.fadeInLevel(FADE_STARTS - 1, FADE_STARTS, FADE), 0f);
        assertEquals(0f, CrossfadeOverlap.fadeInLevel(FADE_STARTS, FADE_STARTS, FADE), 0f);
        assertEquals(0.25f, CrossfadeOverlap.fadeInLevel(FADE_STARTS + FADE / 2, FADE_STARTS, FADE), 1e-6f);
        assertEquals(1f, CrossfadeOverlap.fadeInLevel(FADE_STARTS + FADE, FADE_STARTS, FADE), 0f);
        assertEquals(1f, CrossfadeOverlap.fadeInLevel(FADE_STARTS + 2 * FADE, FADE_STARTS, FADE), 0f);
    }

    @Test
    public void aFadeWithoutLengthDoesNotDivideByZero() {
        assertEquals(1f, CrossfadeOverlap.fadeInLevel(5_000, 4_000, 0), 0f);
    }

    @Test
    public void theHandoffFadesOutUnderSoundCloud() {
        assertEquals(1f, CrossfadeOverlap.handoffLevel(500, 500), 0f);
        assertEquals(0.5f, CrossfadeOverlap.handoffLevel(580, 500), 1e-6f);
        assertEquals(0f, CrossfadeOverlap.handoffLevel(660, 500), 0f);
        assertEquals(0f, CrossfadeOverlap.handoffLevel(9_000, 500), 0f);
    }

    @Test
    public void theSecondPlayerPlaysAtTheSpeedSoundCloudWouldGiveTheTrack() {
        // The common choice slows a track, unless its title says it is retimed already.
        assertTrue(CrossfadeOverlap.playsSlowed(null, TrackSpeed.of(VersionSpeed.SLOWED), false));
        assertFalse(CrossfadeOverlap.playsSlowed(null, TrackSpeed.of(VersionSpeed.SLOWED), true));
        assertFalse(CrossfadeOverlap.playsSlowed(null, TrackSpeed.of(VersionSpeed.NORMAL), false));
        // The track's own speed holds whatever its title says and whatever is chosen for the rest.
        assertTrue(CrossfadeOverlap.playsSlowed(TrackSpeed.of(VersionSpeed.SPEED_UP), TrackSpeed.of(VersionSpeed.NORMAL), true));
        assertFalse(CrossfadeOverlap.playsSlowed(TrackSpeed.of(VersionSpeed.NORMAL), TrackSpeed.of(VersionSpeed.SLOWED), false));
        // An exact speed of the track's own is a choice of its own too, whatever the title says.
        assertTrue(CrossfadeOverlap.playsSlowed(TrackSpeed.percent(110), TrackSpeed.of(VersionSpeed.NORMAL), true));
        assertFalse(CrossfadeOverlap.playsSlowed(TrackSpeed.percent(100), TrackSpeed.of(VersionSpeed.SLOWED), false));
    }

    @Test
    public void aSilenceWithAFadeIsAPause() {
        assertFalse(CrossfadeOverlap.isPaused(6_000, 11_000, 10_000, 15_000));
        assertTrue(CrossfadeOverlap.isPaused(6_000, 11_501, 10_000, 10_200));
    }

    @Test
    public void withoutAFadeOnlyASilenceFarFromTheEndIsAPause() {
        // The track played out: the last report was 300 ms before its end.
        assertFalse(CrossfadeOverlap.isPaused(0, 12_000, 10_000, 10_300));
        // Paused with 5 s left.
        assertTrue(CrossfadeOverlap.isPaused(0, 12_000, 10_000, 15_000));
        // Reports are still coming.
        assertFalse(CrossfadeOverlap.isPaused(0, 10_500, 10_000, 15_000));
    }

    @Test
    public void theSecondPlayerIsPreparedEarlierToOpenAStream() {
        // The fade, the 250 ms lead, a second of slack and six seconds for a stream to open.
        assertEquals(6_000 + 250 + 1_000 + 6_000, CrossfadeOverlap.startWindow(6_000));
        assertEquals(0 + 250 + 1_000 + 6_000, CrossfadeOverlap.startWindow(0));
    }

    @Test
    public void aStreamedNextTrackDoesNotOverlap() {
        // SoundCloud starts a streamed track from 0, so the second player's head start would sound twice.
        assertFalse(CrossfadeOverlap.canHandOver(null));
        assertFalse(CrossfadeOverlap.canHandOver(""));
        assertTrue(CrossfadeOverlap.canHandOver("/storage/emulated/0/Music/a.mp3"));
        assertTrue(CrossfadeOverlap.canHandOver("content://media/external/audio/media/5"));
    }

    private static Object get(String name) throws Exception {
        Field field = CrossfadeOverlap.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(null);
    }

    private static void set(String name, Object value) throws Exception {
        Field field = CrossfadeOverlap.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(null, value);
    }

    private static Object invoke(String name, Class<?>[] types, Object... args) throws Exception {
        Method method = CrossfadeOverlap.class.getDeclaredMethod(name, types);
        method.setAccessible(true);
        return method.invoke(null, args);
    }

    private static boolean isCurrent(long mine) throws Exception {
        return (Boolean) invoke("isCurrent", new Class<?>[]{long.class}, mine);
    }

    private static Map<String, Object> snapshot(String... names) throws Exception {
        Map<String, Object> values = new HashMap<>();
        for (String name : names) values.put(name, get(name));
        return values;
    }

    private static void restore(Map<String, Object> values) throws Exception {
        for (Map.Entry<String, Object> value : values.entrySet()) set(value.getKey(), value.getValue());
    }

    private static Object fakePlayer() throws Exception {
        Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
        Field the = unsafeClass.getDeclaredField("theUnsafe");
        the.setAccessible(true);
        Object unsafe = the.get(null);
        return unsafeClass.getMethod("allocateInstance", Class.class).invoke(unsafe, android.media.MediaPlayer.class);
    }

    @Test
    public void aStopAfterAPauseLetsTheTrackStartTheOverlapAgain() throws Exception {
        set("player", fakePlayer());
        set("starting", true);
        long before = (Long) get("attempt");
        // The overlap stopped because the track was paused: the start must not stay marked as pending, or no later
        // report would ever start the overlap for this track.
        assertTrue(CrossfadeOverlap.detach(true) != null);
        assertFalse((Boolean) get("starting"));
        assertTrue((Long) get("attempt") > before);
        assertTrue(get("player") == null);
    }

    @Test
    public void aPauseCancelsAStartThatIsStillBeingPrepared() throws Exception {
        set("player", null);
        set("starting", true);
        long before = (Long) get("attempt");
        // A pause comes while the second player is being prepared: the posted start is stale and must not play.
        CrossfadeOverlap.cancel();
        assertFalse((Boolean) get("starting"));
        assertTrue((Long) get("attempt") > before);
        assertTrue(get("player") == null);
    }

    @Test
    public void aPauseReportFromThePlayerCancelsAPreparedStart() throws Exception {
        set("player", null);
        set("starting", true);
        set("attempt", 7L);
        // The player reports a pause: ListeningStats.onPlayerState(playWhenReady = false, state) is the hook.
        ListeningStats.onPlayerState(false, 3);
        assertFalse((Boolean) get("starting"));
        assertTrue((Long) get("attempt") > 7L);
        assertFalse(isCurrent(7));
    }

    @Test
    public void aPauseDropsTheQueuedStartAndTheResumedReportQueuesAFreshOne() throws Exception {
        LongSupplier clock = CrossfadeOverlap.clock;
        Executor scheduler = CrossfadeOverlap.scheduler;
        // Every static field the driven onProgress and the queued start change is put back, so this test leaves
        // nothing for another one to trip over.
        Map<String, Object> saved = snapshot(
                "player", "starting", "attempt", "handedOff",
                "reportedAt", "endAt", "fadeMs", "fadeWallMs", "fadeStartAt");
        List<Runnable> queued = new ArrayList<>();
        try {
            CrossfadeOverlap.clock = () -> 100_000;
            CrossfadeOverlap.scheduler = queued::add;
            set("player", null);
            set("handedOff", false);
            set("starting", false);
            set("attempt", 0L);

            // A report near the end of the track prepares the overlap: its start is queued.
            CrossfadeOverlap.onProgress(57_000, 60_000, 6_000);
            assertEquals(1, queued.size());
            long prepared = (Long) get("attempt");
            assertTrue((Boolean) get("starting"));
            assertTrue(isCurrent(prepared));

            // A pause through the production hook cancels it: the queued start is stale.
            ListeningStats.onPlayerState(false, 3);
            assertFalse((Boolean) get("starting"));
            assertFalse(isCurrent(prepared));

            // The queued callback runs anyway: it must do no player work and not revive the attempt.
            queued.get(0).run();
            assertFalse((Boolean) get("starting"));
            assertTrue(get("player") == null);

            // Resume: the next report prepares a new attempt and queues it; that one is current.
            CrossfadeOverlap.onProgress(57_000, 60_000, 6_000);
            assertEquals(2, queued.size());
            long resumed = (Long) get("attempt");
            assertTrue(resumed > prepared);
            assertTrue((Boolean) get("starting"));
            assertTrue(isCurrent(resumed));
            assertFalse(isCurrent(prepared));
        } finally {
            CrossfadeOverlap.clock = clock;
            CrossfadeOverlap.scheduler = scheduler;
            restore(saved);
        }
    }

    @Test
    public void aStopAfterTheHandoffLeavesTheNextTracksStartAlone() throws Exception {
        set("player", fakePlayer());
        set("starting", true);
        long before = (Long) get("attempt");
        CrossfadeOverlap.detach(false);
        assertTrue((Boolean) get("starting"));
        assertEquals(before, (long) (Long) get("attempt"));
        set("starting", false);
    }

    @Test
    public void withTheEqualizerOnOrAPreampTheSecondPlayerIsNotUsed() {
        // It is outside the player's sound chain: it would come in at another level, without the curve.
        assertTrue(CrossfadeOverlap.outsideChain(true, 0));
        assertTrue(CrossfadeOverlap.outsideChain(false, -2000));
        assertTrue(CrossfadeOverlap.outsideChain(false, 500));
        assertFalse(CrossfadeOverlap.outsideChain(false, 0));
    }

    @Test
    public void theTimeLeftIsWallTimeNotMediaTime() {
        // At 140 % speed 10 s of the track pass in about 7.1 s.
        assertEquals(7_143, CrossfadeOverlap.wallLeft(10_000, 1.4f));
        assertEquals(11_765, CrossfadeOverlap.wallLeft(10_000, 0.85f));
        assertEquals(10_000, CrossfadeOverlap.wallLeft(10_000, 1f));
        assertEquals(10_000, CrossfadeOverlap.wallLeft(10_000, 0f));
    }

    @Test
    public void aSpeedChosenInTheMiddleOfATrackMovesTheEndAndTheFadeWithIt() {
        long now = 100_000;
        long left = 20_000;
        long fade = 6_000;
        // Normal speed: the end is 20 s away and the fade begins 14 s from now.
        long end = CrossfadeOverlap.endAtFor(now, left, 1f);
        assertEquals(now + 20_000, end);
        assertEquals(now + 14_000, CrossfadeOverlap.fadeStartFor(end, fade, 1f));
        // Slowed 85 % chosen: the same 20 s of the track take 23.5 s; the fade begins when 6 s OF THE TRACK are left (Crossfade fades by
        // position), 14 s of the track = 16.5 s from now, not 2.5 s too early.
        long slowedEnd = CrossfadeOverlap.endAtFor(now, left, 0.85f);
        assertEquals(now + 23_529, slowedEnd);
        assertEquals(now + 16_470, CrossfadeOverlap.fadeStartFor(slowedEnd, fade, 0.85f));
        // Sped up to 140 %: it is over sooner.
        assertEquals(now + 14_286, CrossfadeOverlap.endAtFor(now, left, 1.4f));
    }

    @Test
    public void theSecondPlayerWaitsAgainWhenTheFadeMovedWhileItWaited() {
        // The start moved 100 ms later (a speed chosen meanwhile): it is posted again for that time.
        assertEquals(100, CrossfadeOverlap.rewait(1_000, 900));
        // Within 40 ms of the time, or past it: it starts.
        assertEquals(0, CrossfadeOverlap.rewait(1_000, 960));
        assertEquals(0, CrossfadeOverlap.rewait(1_000, 2_000));
    }

    @Test
    public void onlyTracksAndImportedFilesHaveASpeedOfTheirOwn() {
        assertTrue(CrossfadeOverlap.hasSpeed("soundcloud:tracks:42", false));
        // An imported file: no ":tracks:" in its urn, a file of the phone.
        assertTrue(CrossfadeOverlap.hasSpeed("RiSound:local:abc", true));
        // An ad, or nothing: the normal speed.
        assertFalse(CrossfadeOverlap.hasSpeed("soundcloud:ads:7", false));
        assertFalse(CrossfadeOverlap.hasSpeed(null, true));
    }

    @Test
    public void aFileNamedSlowedIsLeftAtItsOwnSpeedLikeThePlayerDoes() {
        // The file name of an imported file says it is retimed: with Slowed chosen the player stays at 1.0, so does the overlap.
        assertTrue(SlowedPlayback.isRetimed("x (slowed).mp3"));
        assertFalse(CrossfadeOverlap.playsSlowed(null, TrackSpeed.of(VersionSpeed.SLOWED), SlowedPlayback.isRetimed("x (slowed).mp3")));
    }
    @Test
    public void theFadeOutOfASlowedTrackTakesLongerOnTheWallClockAndTheFadeInMatchesIt() {
        // Crossfade fades the first track by its position: at 85 % speed a 6 s fade lasts about 7.06 s of real time. The second
        // player's fade-in starts as early and lasts as long, so the two meet without a dip (review r15).
        long end = 100_000;
        assertEquals(end - FADE, CrossfadeOverlap.fadeStartFor(end, FADE, 1f));
        assertEquals(end - 7_059, CrossfadeOverlap.fadeStartFor(end, FADE, 0.85f));
        assertEquals(end - 4_286, CrossfadeOverlap.fadeStartFor(end, FADE, 1.4f));
        long start = CrossfadeOverlap.fadeStartFor(end, FADE, 0.85f);
        long wallFade = CrossfadeOverlap.wallLeft(FADE, 0.85f);
        // Half way through the fade on the wall clock the second player is at a quarter, as the first one is at its half.
        assertEquals(0.25f, CrossfadeOverlap.fadeInLevel(start + wallFade / 2, start, wallFade), 1e-3f);
        assertEquals(1f, CrossfadeOverlap.fadeInLevel(end, start, wallFade), 0f);
        // The gapless change has no fade at any speed.
        assertEquals(end, CrossfadeOverlap.fadeStartFor(end, 0, 0.85f));
    }

    @Test
    public void theJitterOfReportsDoesNotPushAFadedStartAgainAndAgain() {
        // With a fade a start up to 150 ms early is still under the 250 ms silent lead; the gapless start keeps 40 ms.
        long slack = CrossfadeOverlap.FADE_REWAIT_SLACK_MS;
        assertTrue(slack < 250);
        assertEquals(0, CrossfadeOverlap.rewait(1_000, 900, slack));
        assertEquals(0, CrossfadeOverlap.rewait(1_000, 850, slack));
        assertEquals(200, CrossfadeOverlap.rewait(1_000, 800, slack));
        assertEquals(100, CrossfadeOverlap.rewait(1_000, 900));
    }

    private static final String[] HANDOFF_STATE = {
            "player", "starting", "attempt", "handedOff", "handedOffAt",
            "handoffRequested", "handoffPending", "handoffBaseline", "handoffPendingAt",
            "reportedAt", "endAt", "fadeMs", "fadeWallMs", "fadeStartAt", "trackId", "currentFactor"};

    private interface Checked {
        void run() throws Exception;
    }

    /**
     * Runs a test with the second player playing and a handoff requested at 6 s, then puts every field back.
     *
     * @param now   The overlap clock; a test may move it on.
     * @param queued Takes the tasks the overlap posts instead of its thread.
     */
    private static void withPendingHandoff(long[] now, List<Runnable> queued, Checked body) throws Exception {
        LongSupplier clock = CrossfadeOverlap.clock;
        Executor scheduler = CrossfadeOverlap.scheduler;
        Map<String, Object> saved = snapshot(HANDOFF_STATE);
        try {
            CrossfadeOverlap.clock = () -> now[0];
            CrossfadeOverlap.scheduler = queued::add;
            set("player", fakePlayer());
            set("starting", false);
            set("attempt", 0L);
            set("handedOff", false);
            set("handedOffAt", 0L);
            set("handoffRequested", false);
            set("handoffPending", true);
            set("handoffBaseline", 6_000L);
            set("handoffPendingAt", 100_000L);
            set("reportedAt", 100_000L);
            set("endAt", 96_000L);
            set("fadeMs", FADE);
            set("fadeWallMs", FADE);
            set("fadeStartAt", 90_000L);
            set("trackId", "42");
            set("currentFactor", 1f);
            body.run();
        } finally {
            CrossfadeOverlap.clock = clock;
            CrossfadeOverlap.scheduler = scheduler;
            restore(saved);
        }
    }

    @Test
    public void aRequestedHandoffStaysPendingUntilTheTrackMovedPastItsStart() throws Exception {
        long[] now = {100_000};
        List<Runnable> queued = new ArrayList<>();
        withPendingHandoff(now, queued, () -> {
            // The position SoundCloud was started at, then 20 ms more: not moved on yet.
            CrossfadeOverlap.onProgress(6_000, 180_000, FADE);
            assertTrue((Boolean) get("handoffPending"));
            assertFalse((Boolean) get("handedOff"));
            CrossfadeOverlap.onProgress(6_000 + CrossfadeOverlap.HANDOFF_ADVANCE_MS, 180_000, FADE);
            assertTrue((Boolean) get("handoffPending"));
            assertFalse((Boolean) get("handedOff"));
            // Its ordinary reports are far from the end of the track: that is no seek away while the handoff waits.
            assertTrue(queued.isEmpty());
        });
    }

    @Test
    public void aHandoffBeginsTheFadeOutOnceTheTrackMovedOn() throws Exception {
        long[] now = {100_000};
        List<Runnable> queued = new ArrayList<>();
        withPendingHandoff(now, queued, () -> {
            CrossfadeOverlap.onProgress(6_000 + CrossfadeOverlap.HANDOFF_ADVANCE_MS + 1, 180_000, FADE);
            assertFalse((Boolean) get("handoffPending"));
            assertTrue((Boolean) get("handedOff"));
            assertEquals(100_000L, (long) (Long) get("handedOffAt"));
            assertTrue(queued.isEmpty());
        });
    }

    @Test
    public void aHandoffIsNotBegunTwice() throws Exception {
        long[] now = {100_000};
        List<Runnable> queued = new ArrayList<>();
        withPendingHandoff(now, queued, () -> {
            CrossfadeOverlap.onProgress(6_021, 180_000, FADE);
            assertEquals(100_000L, (long) (Long) get("handedOffAt"));
            // A later report does not move the fade-out's start again.
            now[0] = 100_500;
            CrossfadeOverlap.onProgress(6_500, 180_000, FADE);
            assertTrue((Boolean) get("handedOff"));
            assertEquals(100_000L, (long) (Long) get("handedOffAt"));
        });
    }

    @Test
    public void aSeekBackWhileTheHandoffWaitsStopsTheOverlap() throws Exception {
        long[] now = {100_000};
        List<Runnable> queued = new ArrayList<>();
        withPendingHandoff(now, queued, () -> {
            long before = (Long) get("attempt");
            CrossfadeOverlap.onProgress(5_400, 180_000, FADE);
            assertFalse((Boolean) get("handoffPending"));
            assertFalse((Boolean) get("handedOff"));
            assertEquals(before + 1, (long) (Long) get("attempt"));
            // The second player is stopped on the overlap thread; the fake player is not touched here.
            assertEquals(1, queued.size());
        });
    }

    @Test
    public void aCancelDropsThePendingHandoff() throws Exception {
        Map<String, Object> saved = snapshot("player", "starting", "attempt", "handoffPending");
        try {
            set("player", null);
            set("starting", true);
            set("handoffPending", true);
            set("attempt", 3L);
            CrossfadeOverlap.cancel();
            assertFalse((Boolean) get("handoffPending"));
            assertFalse((Boolean) get("starting"));
            assertTrue((Long) get("attempt") > 3L);
        } finally {
            restore(saved);
        }
    }

    @Test
    public void anUnexpectedTrackDropsThePendingHandoff() throws Exception {
        long[] now = {100_000};
        List<Runnable> queued = new ArrayList<>();
        withPendingHandoff(now, queued, () -> {
            assertFalse(CrossfadeOverlap.onPlay("99", true));
            assertFalse((Boolean) get("handoffPending"));
            assertFalse((Boolean) get("handedOff"));
            // The speed lookup of the started track, then the stop of the second player.
            assertEquals(2, queued.size());
        });
    }

    @Test
    public void aRequestedHandoffOfTheSameUrnIsWaitedForInsteadOfTakenAtOnce() throws Exception {
        long[] now = {100_000};
        List<Runnable> queued = new ArrayList<>();
        withPendingHandoff(now, queued, () -> {
            // startPosition asked for the handoff (the file starts where the second player is): same URN, newTrack false.
            set("handoffRequested", true);
            assertTrue(CrossfadeOverlap.onPlay("42", false));
            assertTrue((Boolean) get("handoffPending"));
            assertFalse((Boolean) get("handedOff"));
            assertFalse((Boolean) get("handoffRequested"));
            // Only the speed lookup is queued: the second player is not stopped.
            assertEquals(1, queued.size());
        });
    }

    @Test
    public void aResumeOfTheSameUrnLeavesThePendingHandoffAlone() throws Exception {
        Map<String, Object> saved = snapshot("player", "handedOff", "handoffRequested", "handoffPending", "trackId");
        try {
            set("player", fakePlayer());
            set("handedOff", false);
            set("handoffRequested", false);
            set("handoffPending", true);
            set("trackId", "42");
            assertFalse(CrossfadeOverlap.onPlay("42", false));
            assertTrue((Boolean) get("handoffPending"));
        } finally {
            restore(saved);
        }
    }
}
