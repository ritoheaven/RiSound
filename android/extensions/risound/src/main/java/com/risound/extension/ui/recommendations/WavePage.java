package com.risound.extension.ui.recommendations;

import static com.risound.extension.system.shared.text.Lang.text;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.util.TypedValue;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.fragment.app.Fragment;

import java.util.List;
import java.util.Map;

import app.revanced.extension.shared.Logger;
import app.revanced.extension.shared.ResourceType;
import app.revanced.extension.shared.Utils;
import com.risound.extension.audio.player.CurrentPlayState;
import com.risound.extension.audio.player.MediaKeys;
import com.risound.extension.audio.stats.TrackTitleResolver;
import com.risound.extension.download.download.WaveDownloads;
import com.risound.extension.download.local.playlist.LocalAdditions;
import com.risound.extension.ui.settings.screens.WaveScreenLauncher;
import com.risound.extension.settings.Settings;
import com.risound.extension.wave.MyWave;
import com.risound.extension.wave.WaveBatch;
import com.risound.extension.wave.WaveLikes;
import com.risound.extension.wave.WaveSession;
import com.risound.extension.wave.WaveSource;
import com.risound.extension.system.shared.ui.RiSoundDialog;
import com.risound.extension.system.shared.ui.Colors;
import com.risound.extension.system.shared.ui.DesignTokens;
import com.risound.extension.system.shared.ui.Dimens;
import com.risound.extension.ui.settings.framework.CardSurface;
import com.risound.extension.ui.theme.RiSoundTheme;

/**
 * The page of the "My Wave" tab ({@code navbar.WaveNavigationTarget}), in the shape of the final mockup
 * ({@code docs/design/my-wave-redesign}): the title and the gear, the strip of three moving lines with the play button in
 * the middle ({@link WaveLines}, the player's play and pause for the wave), under it the name with the download of the
 * whole list and the "more" button of the wave (add all to a playlist, like all), the sources as chips and the list of
 * tracks, each with its download and its "more" (SoundCloud's own track menu).
 * The finer settings (what to forget) are behind the gear, on the wave's settings screen. The colours come from the
 * theme; the shapes are the mockup's.
 * <p>
 * The bottom bar makes the page once and hides it while another tab is open; the picture moves and the page looks at
 * the wave again every two seconds only while it is on screen. Main thread.
 */
public final class WavePage extends Fragment {
    /** How many tracks the list shows, and how many of them played before the one playing now. */
    private static final int RECENT = 15;
    private static final int BEFORE = 2;
    /** The line about how the wave works was hidden with "Do not show again". */
    private static final String NOTE_HIDDEN = "wave_note_hidden";

    private WaveLines orb;
    private ImageView heroCover;
    private String heroCoverAddress = "";
    private TextView status;
    private WaveIconButton download;
    private LinearLayout chips;
    private String chipStates = "";
    /** What the last tap asked of the player, shown until {@link #expectedUntil}; null when nothing was asked. */
    private Boolean expected;
    private long expectedUntil;
    private LinearLayout history;
    private TextView historyHeading;
    private boolean resumed;
    /** What the list was last drawn for (the tracks added and the one playing), so it is read again only on a change. */
    private String shownKey = "";
    /** Counts the requests for the list of the wave's tracks; main thread only. */
    private int historyRequest;
    /** How many times more the list may be read again for the same tracks. */
    private int retriesLeft;
    private static final int RETRY_DELAY_MS = 6000;
    private static final int RETRIES = 3;
    private final Runnable retryHistory = this::retryHistory;
    private final CurrentPlayState.Listener playStateListener = (playing, urn) -> {
        if (orb == null || !resumed || isHidden()) return;
        update();
    };

    public WavePage() {
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        Context context = inflater.getContext();
        try {
            return build(context);
        } catch (Exception ex) {
            Logger.printException(() -> "My Wave: the tab page was not built", ex);
            return new FrameLayout(context);
        }
    }

    private View build(Context context) {
        int accent = RiSoundTheme.palette(context, "special");
        int side = Dimens.dp(context, 16);
        int topBarH = com.risound.extension.ui.theme.TopBarUnderlay.barHeight(context);
        int statusH = com.risound.extension.ui.theme.TopBarUnderlay.statusBarHeight(context);

        FrameLayout root = new FrameLayout(context);

        ScrollView scroll = new ScrollView(context);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setPadding(0, 0, 0, Dimens.dp(context, 48));
        scroll.setVerticalScrollBarEnabled(false);

        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        // Under the pinned top bar; at the bottom, room for the mini player and the bottom bar.
        column.setPadding(side, topBarH + Dimens.dp(context, 8), side, Dimens.dp(context, 160));
        scroll.addView(column, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        int primary = RiSoundTheme.palette(context, "primary");
        int surface = RiSoundTheme.palette(context, "surface");
        if (surface == 0) surface = 0xFF141418;

        // Expressive Hero Card: the L1 card surface, the blurred playing track artwork over it and a contrast scrim.
        FrameLayout heroCard = new FrameLayout(context);
        CardSurface heroBg = new CardSurface(context);
        heroBg.setStroke(Math.max(1, Dimens.dp(context, 1)), Colors.withAlpha(accent, 0x1F));
        float heroCorner = RiSoundDialog.cardRadius(context);
        heroCard.setBackground(heroBg);
        heroCard.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), heroCorner);
            }
        });
        heroCard.setClipToOutline(true);

        heroCover = new ImageView(context);
        heroCover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        heroCover.setAlpha(0f);
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            heroCover.setRenderEffect(android.graphics.RenderEffect.createBlurEffect(
                    36f, 36f, android.graphics.Shader.TileMode.CLAMP));
        }
        heroCard.addView(heroCover, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        View heroScrim = new View(context);
        heroScrim.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x440E0E14, 0x660E0E14, 0xCC0E0E14}));
        heroCard.addView(heroScrim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout heroContent = new LinearLayout(context);
        heroContent.setOrientation(LinearLayout.VERTICAL);
        int heroPad = Dimens.dp(context, 16);
        heroContent.setPadding(heroPad, heroPad, heroPad, heroPad);

        orb = new WaveLines(context, accent, primary, surface);
        orb.setOnClickListener(v -> toggle(context));
        heroContent.addView(orb, matchWidth());
        heroContent.addView(waveRow(context, primary, accent));
        heroCard.addView(heroContent, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout.LayoutParams heroParams = matchWidth();
        heroParams.topMargin = Dimens.dp(context, 8);
        column.addView(heroCard, heroParams);

        column.addView(heading(context, text("ОТКУДА БРАТЬ ТРЕКИ", "WHERE THE TRACKS COME FROM"), 12, 600, 0.06f, 22));
        chips = new LinearLayout(context);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        column.addView(chips, matchWidth());
        fillChips(context, accent);

        historyHeading = heading(context, text("В волне", "In the wave"), 15, 700, 0f, 24);
        column.addView(historyHeading);
        history = new LinearLayout(context);
        history.setOrientation(LinearLayout.VERTICAL);
        column.addView(history, matchWidth());

        if (!Settings.getBoolean(NOTE_HIDDEN, false)) {
            View note = note(context);
            LinearLayout.LayoutParams noteParams = matchWidth();
            noteParams.topMargin = Dimens.dp(context, 12);
            column.addView(note, noteParams);
        }

        update();

        root.addView(scroll, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Pinned top bar matching Home, Search, and Library across all TopBarStyles
        FrameLayout topBar = new FrameLayout(context);
        com.risound.extension.ui.theme.TopBarUnderlay.applyTo(topBar);
        topBar.setPadding(side, statusH, side, 0);

        View headerView = header(context);
        topBar.addView(headerView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(topBar, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, topBarH));

        return root;
    }

    /** The title of the tab and the gear that opens the wave's settings. */
    private View header(Context context) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = label(context, "H1.Primary", text("Моя волна", "My Wave"));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
        title.setTypeface(Typeface.create(Typeface.DEFAULT, 800, false));
        title.setLetterSpacing(-0.02f);
        row.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        WaveIconButton gear = new WaveIconButton(context, WaveIconButton.Kind.GEAR,
                RiSoundTheme.palette(context, "primary"), 44, 44, 26);
        gear.setContentDescription(text("Настройки волны", "Wave settings"));
        gear.setOnClickListener(v -> context.startActivity(WaveScreenLauncher.intent(context)));
        row.addView(gear);
        return row;
    }

    /** Under the visualizer: the name, live status pill badge, and compact action buttons. */
    private View waveRow(Context context, int primary, int accent) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout texts = new LinearLayout(context);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView name = label(context, "H3.Primary", text("Слушать волну", "Play the wave"));
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        name.setTypeface(Typeface.create(Typeface.DEFAULT, 700, false));
        texts.addView(name);

        status = label(context, "Body.Secondary", "");
        status.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        status.setTextColor(primary);
        status.setSingleLine(true);
        status.setEllipsize(TextUtils.TruncateAt.END);
        status.setPadding(Dimens.dp(context, 10), Dimens.dp(context, 3), Dimens.dp(context, 10), Dimens.dp(context, 3));
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setCornerRadius(Dimens.dp(context, com.risound.extension.system.shared.ui.DesignTokens.PILL_RADIUS_DP));
        badgeBg.setColor(Colors.withAlpha(accent, 0x26));
        badgeBg.setStroke(Math.max(1, Dimens.dp(context, 1)), Colors.withAlpha(accent, 0x44));
        status.setBackground(badgeBg);
        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        statusLp.topMargin = Dimens.dp(context, 5);
        texts.addView(status, statusLp);
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        download = new WaveIconButton(context, WaveIconButton.Kind.DOWNLOAD, primary, 38, 40, 22);
        download.setContentDescription(text("Скачать весь список", "Download the whole list"));
        download.setOnClickListener(v -> downloadList(context));
        row.addView(download);

        WaveIconButton more = new WaveIconButton(context, WaveIconButton.Kind.MORE, primary, 34, 40, 22);
        more.setContentDescription(text("Ещё: действия со всем списком", "More: actions on the whole list"));
        more.setOnClickListener(v -> WaveMenu.show(more,
                new WaveMenu.Row("ic_actions_playlist_add_to_playlist",
                        text("Добавить все треки в плейлист", "Add all the tracks to a playlist"), () -> addAll(context)),
                new WaveMenu.Row("ic_actions_heart", text("Лайкнуть все в списке", "Like all in the list"),
                        () -> likeAll(context))));
        row.addView(more);
        LinearLayout.LayoutParams params = matchWidth();
        params.topMargin = Dimens.dp(context, 4);
        row.setLayoutParams(params);
        return row;
    }

    /** The tracks of the list at this moment, fixed for an action on the whole list; empty when there are none. */
    private static List<String> snapshot(Context context) {
        List<String> tracks = WaveBatch.snapshot(MyWave.queue());
        if (tracks.isEmpty()) {
            Toast.makeText(context, text("В списке нет треков", "The list has no tracks"), Toast.LENGTH_SHORT).show();
        }
        return tracks;
    }

    private void downloadList(Context context) {
        List<String> tracks = snapshot(context);
        if (tracks.isEmpty()) return;
        startDownload(context, tracks);
    }

    private void startDownload(Context context, List<String> tracks) {
        if (!WaveDownloads.start(context, tracks)) {
            Toast.makeText(context, text("Скачивание уже идёт", "A download is already running"), Toast.LENGTH_SHORT).show();
            return;
        }
        Toast.makeText(context, text("Скачиваю треков: " + tracks.size(), "Downloading tracks: " + tracks.size()),
                Toast.LENGTH_SHORT).show();
        update();
    }

    private void addAll(Context context) {
        List<String> tracks = snapshot(context);
        if (!tracks.isEmpty()) LocalAdditions.pickPlaylistForAll(context, tracks);
    }

    private void likeAll(Context context) {
        List<String> tracks = snapshot(context);
        if (tracks.isEmpty()) return;
        int most = Math.min(tracks.size(), WaveLikes.MAX_PER_RUN);
        // A burst of likes is what the server limits an account for: the user is told before it starts.
        new RiSoundDialog(context)
                .setTitle(text("Лайкнуть все треки?", "Like every track?"))
                .setMessage(text("Будет поставлено до " + most + " лайков подряд. SoundCloud ограничивает лайки: лишние "
                                + "могут не сохраниться, а аккаунт может быть ограничен. Продолжить?",
                        "Up to " + most + " likes will be given in a row. SoundCloud limits likes: extra ones may not be "
                                + "kept and the account may be limited. Continue?"))
                .setPositiveButton(text("Лайкнуть", "Like"), (dialog, which) -> startLikeAll(context, tracks))
                .setNegativeButton(text("Отмена", "Cancel"), null)
                .show();
    }

    private void startLikeAll(Context context, List<String> tracks) {
        if (!WaveLikes.start(context, tracks)) {
            Toast.makeText(context, text("Лайки уже ставятся", "The likes are already being given"), Toast.LENGTH_SHORT).show();
            return;
        }
        Toast.makeText(context, text("Ставлю лайки: " + Math.min(tracks.size(), WaveLikes.MAX_PER_RUN),
                "Liking: " + Math.min(tracks.size(), WaveLikes.MAX_PER_RUN)), Toast.LENGTH_SHORT).show();
    }

    /** One chip per source, flooded with the accent when it is on. At least one stays on. */
    private void fillChips(Context context, int accent) {
        chips.removeAllViews();
        int textColor = RiSoundTheme.palette(context, "primary");
        chipStates = "";
        for (WaveSource source : WaveSource.values()) {
            chipStates += source.isOn() ? '1' : '0';
            WaveChip chip = new WaveChip(context, source.shortLabel(), source.isOn(), accent, textColor);
            chip.setToggle(nowOn -> {
                if (!nowOn && WaveSource.onCount() <= 1) {
                    Toast.makeText(context, text("Хотя бы один источник остаётся включённым",
                            "At least one source stays on"), Toast.LENGTH_SHORT).show();
                    return false;
                }
                source.set(nowOn);
                chipStates = currentStates();
                return true;
            });
            // The mockup's grid: the first chip is a little wider (1.3 : 1 : 1), six dp between them.
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT,
                    chips.getChildCount() == 0 ? 1.3f : 1f);
            if (chips.getChildCount() > 0) params.leftMargin = Dimens.dp(context, 6);
            chips.addView(chip, params);
        }
    }

    /** The sources on and off, one character each, to see they were changed elsewhere. */
    private static String currentStates() {
        StringBuilder states = new StringBuilder();
        for (WaveSource source : WaveSource.values()) states.append(source.isOn() ? '1' : '0');
        return states.toString();
    }

    /**
     * The button is the player's: it starts the wave when none plays, and pauses or resumes the music of a wave that
     * plays, as the player's own button does.
     */
    private void toggle(Context context) {
        if (!MyWave.isActive()) {
            MyWave.start(context);
            expected = Boolean.TRUE;
        } else if (CurrentPlayState.isPlaying()) {
            com.risound.extension.audio.player.PlaybackEvents.markPaused();
            MediaKeys.pause(context);
            expected = Boolean.FALSE;
        } else {
            MediaKeys.play(context);
            expected = Boolean.TRUE;
        }
        // The player answers in a moment: until then the button shows what was asked, so it does not flicker back.
        expectedUntil = android.os.SystemClock.uptimeMillis() + 1500;
        update();
        orb.postDelayed(this::update, 600);
        orb.postDelayed(this::update, 1600);
    }

    /** Whether the music plays, as the button shows it: what was just asked for, else what the player says. */
    private boolean playing() {
        boolean actual = MyWave.isActive() && CurrentPlayState.isPlaying();
        if (expected != null && android.os.SystemClock.uptimeMillis() < expectedUntil) {
            if (actual == expected) {
                expected = null;
                return actual;
            }
            return expected;
        }
        expected = null;
        return actual;
    }

    /** The button, the line under it and, when the wave added tracks, the history. */
    private void update() {
        if (orb == null) return;
        boolean on = MyWave.isActive();
        boolean sounds = playing();
        int added = MyWave.addedCount();
        orb.setLoading(MyWave.isStarting());
        orb.setPlaying(sounds);
        orb.setContentDescription(sounds ? text("Пауза", "Pause") : text("Играть", "Play"));
        download.setProgress(WaveDownloads.progress());
        String problem = MyWave.problem();
        status.setText(!on && problem != null ? problem
                : on && added == 0 ? text("Подбираю треки…", "Picking tracks…")
                : sounds ? text("Играет · " + added + " " + tracksWord(added), "Playing · " + added + " tracks")
                : on ? text("На паузе · " + added + " " + tracksWord(added), "Paused · " + added + " tracks")
                : text("Готова к запуску", "Ready to play"));
        if (!on) MyWave.prepare();
        historyHeading.setText(MyWave.isPast() ? text("В прошлый раз", "Last time") : text("В волне", "In the wave"));
        String key = added + "/" + MyWave.current() + "/" + on;
        if (!key.equals(shownKey)) {
            retriesLeft = RETRIES;
            shownKey = key;
            if (orb != null) orb.removeCallbacks(retryHistory);
            loadHistory();
        }
    }

    private void loadHistory() {
        List<String> urns = MyWave.around(BEFORE, RECENT);
        String playing = MyWave.current();
        // Only the newest request is shown: an older one whose answer comes late (the API is slow) put the list of
        // a track ago over the current one.
        int request = ++historyRequest;
        Utils.runOnBackgroundThread(() -> {
            // What the phone knows is shown at once; the API, which may be slow or out of reach, fills in the rest.
            Map<String, String[]> known = knownTracks(urns);
            Utils.runOnMainThread(() -> {
                if (request == historyRequest) showHistory(urns, known, playing);
            });
            if (WaveSession.tracksCover(urns)) return;
            Map<String, String[]> fetched = fetchMissing(urns, known);
            if (!fetched.isEmpty()) {
                Utils.runOnMainThread(() -> {
                    if (request == historyRequest) showHistory(urns, fetched, playing);
                });
            }
        });
    }

    /**
     * Titles, artists and covers the phone has, off the main thread: those found before (kept on the phone), then
     * SoundCloud's own database, then the names kept by the first version of the list (uploaders, not artists).
     */
    private static Map<String, String[]> knownTracks(List<String> urns) {
        Map<String, String[]> tracks = WaveSession.tracks();
        tracks.keySet().retainAll(urns);
        List<String> missing = new java.util.ArrayList<>(urns);
        missing.removeAll(tracks.keySet());
        if (!missing.isEmpty()) {
            Map<String, String[]> stored = TrackTitleResolver.storedTitles(missing);
            tracks.putAll(stored);
            WaveSession.putTracks(stored, MyWave.queue());
            missing.removeAll(stored.keySet());
        }
        if (!missing.isEmpty()) {
            Map<String, String[]> old = WaveSession.oldTracks();
            for (String urn : missing) if (old.containsKey(urn)) tracks.put(urn, old.get(urn));
        }
        return tracks;
    }

    /**
     * The tracks the phone does not know, asked from SoundCloud's API: it knows the wave's next tracks, which SoundCloud
     * stores only once it has loaded them itself. All the tracks, or empty when the API gave nothing new.
     */
    private static Map<String, String[]> fetchMissing(List<String> urns, Map<String, String[]> known) {
        List<String> missing = new java.util.ArrayList<>(urns);
        missing.removeAll(WaveSession.tracks().keySet());
        Map<String, String[]> found = TrackTitleResolver.fetchTracks(missing);
        if (found.isEmpty()) return found;
        WaveSession.putTracks(found, MyWave.queue());
        Map<String, String[]> all = new java.util.HashMap<>(known);
        all.putAll(found);
        return all;
    }

    private void showHistory(List<String> urns, Map<String, String[]> tracks, String playing) {
        if (history == null) return;
        Context context = history.getContext();
        updateHeroCover(playing != null ? tracks.get(playing) : null);
        history.removeAllViews();
        if (urns.isEmpty()) {
            TextView none = label(context, "Body.Secondary", text("Здесь появятся треки волны: что играло, что играет и что дальше.",
                    "The wave's tracks will show here: what played, what plays and what comes next."));
            none.setPadding(0, Dimens.dp(context, 4), 0, Dimens.dp(context, 4));
            history.addView(none);
            return;
        }
        for (String urn : urns) {
            View row = historyRow(context, tracks.get(urn), urn.equals(playing), urn);
            // A tap plays the wave from this track, the ones after it following, as in a playlist.
            row.setOnClickListener(v -> {
                MyWave.playFrom(urn);
                expected = Boolean.TRUE;
                expectedUntil = android.os.SystemClock.uptimeMillis() + 1500;
                update();
            });
            history.addView(row);
        }
        // A track neither SoundCloud nor its API gave (no connection, say) is looked for again a little later.
        if (!tracks.keySet().containsAll(urns) && retriesLeft-- > 0 && orb != null && resumed && !isHidden()) {
            orb.removeCallbacks(retryHistory);
            orb.postDelayed(retryHistory, RETRY_DELAY_MS);
        }
    }

    /**
     * A row of the list: the cover, the title and the artist, and on the right the download of this track and its "more",
     * which opens SoundCloud's own track menu (add to a playlist, play next, share and the rest). The track playing now has
     * its title in the accent.
     */
    private View historyRow(Context context, String[] track, boolean playing, String urn) {
        int accent = RiSoundTheme.palette(context, "special");
        if (accent == 0) accent = 0xFF4C7BFE;
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        if (playing) {
            GradientDrawable activeBg = new GradientDrawable();
            activeBg.setColor(Colors.withAlpha(accent, 0x26));
            activeBg.setCornerRadius(Dimens.dp(context, 16));
            activeBg.setStroke(Math.max(1, Dimens.dp(context, 1)), Colors.withAlpha(accent, 0x44));
            row.setBackground(new RippleDrawable(ColorStateList.valueOf(
                    Colors.withAlpha(DesignTokens.ink(context), 0x22)), activeBg,
                    rounded(0xFFFFFFFF, Dimens.dp(context, 16))));
            row.setPadding(Dimens.dp(context, 10), Dimens.dp(context, 8), Dimens.dp(context, 6), Dimens.dp(context, 8));
        } else {
            row.setBackground(new RippleDrawable(ColorStateList.valueOf(
                    Colors.withAlpha(DesignTokens.ink(context), 0x22)), null,
                    rounded(0xFFFFFFFF, Dimens.dp(context, 12))));
            row.setPadding(Dimens.dp(context, 2), Dimens.dp(context, 7), Dimens.dp(context, 2), Dimens.dp(context, 7));
        }
        row.setClickable(true);
        row.setFocusable(true);

        FrameLayout coverHolder = new FrameLayout(context);
        ImageView cover = new ImageView(context);
        cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        cover.setBackground(rounded(Colors.withAlpha(accent, 0x40), Dimens.dp(context, 12)));
        float corner = Dimens.dpExact(context, 12);
        cover.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), corner);
            }
        });
        cover.setClipToOutline(true);
        WaveCovers.show(cover, track == null || track.length < 3 ? null : WaveCovers.address(track[2]));
        int size = Dimens.dp(context, 48);
        coverHolder.addView(cover, new FrameLayout.LayoutParams(size, size));
        if (playing) {
            TextView eqDot = new TextView(context);
            eqDot.setText("ılı");
            eqDot.setTextColor(Colors.contrast(accent));
            eqDot.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
            eqDot.setTypeface(Typeface.DEFAULT_BOLD);
            eqDot.setGravity(Gravity.CENTER);
            GradientDrawable dotBg = new GradientDrawable();
            dotBg.setShape(GradientDrawable.OVAL);
            dotBg.setColor(accent);
            eqDot.setBackground(dotBg);
            int badgeSize = Dimens.dp(context, 18);
            FrameLayout.LayoutParams badgeLp = new FrameLayout.LayoutParams(badgeSize, badgeSize, Gravity.BOTTOM | Gravity.END);
            badgeLp.rightMargin = Dimens.dp(context, 3);
            badgeLp.bottomMargin = Dimens.dp(context, 3);
            coverHolder.addView(eqDot, badgeLp);
        }
        row.addView(coverHolder, new LinearLayout.LayoutParams(size, size));

        LinearLayout texts = new LinearLayout(context);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView title = label(context, "Body.Primary", track == null ? text("Трек SoundCloud", "SoundCloud track") : track[0]);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        title.setTypeface(Typeface.create(Typeface.DEFAULT, 600, false));
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        if (playing) title.setTextColor(accent);
        texts.addView(title);
        String uploader = track == null || track[1] == null ? "" : track[1];
        if (!uploader.isEmpty()) {
            TextView artist = label(context, "Body.Secondary", uploader);
            artist.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            artist.setSingleLine(true);
            artist.setEllipsize(TextUtils.TruncateAt.END);
            texts.addView(artist);
        }
        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        textParams.leftMargin = Dimens.dp(context, 12);
        row.addView(texts, textParams);

        int ink = RiSoundTheme.palette(context, "primary");
        WaveIconButton save = new WaveIconButton(context, WaveIconButton.Kind.DOWNLOAD, ink, 40, 44, 26);
        save.setContentDescription(text("Скачать трек", "Download the track"));
        save.setOnClickListener(v -> startDownload(context, java.util.Collections.singletonList(urn)));
        row.addView(save);
        WaveIconButton more = new WaveIconButton(context, WaveIconButton.Kind.MORE, ink, 36, 44, 24);
        more.setContentDescription(text("Меню трека", "Track menu"));
        more.setOnClickListener(v -> {
            if (!TrackMenuLauncher.open(context, urn)) {
                Toast.makeText(context, text("Меню трека не открылось", "The track menu did not open"), Toast.LENGTH_SHORT).show();
            }
        });
        row.addView(more);
        return row;
    }

    @Override
    public void onResume() {
        super.onResume();
        resumed = true;
        onShown();
    }

    @Override
    public void onPause() {
        resumed = false;
        onShown();
        super.onPause();
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        onShown();
    }

    private void updateHeroCover(String[] playingTrack) {
        if (heroCover == null) return;
        String address = (playingTrack != null && playingTrack.length >= 3)
                ? WaveCovers.address(playingTrack[2]) : null;
        if (address == null) address = "";
        if (address.equals(heroCoverAddress)) return;
        heroCoverAddress = address;
        if (address.isEmpty()) {
            heroCover.animate().alpha(0f).setDuration(250).start();
        } else {
            heroCover.animate().cancel();
            heroCover.setAlpha(0f);
            WaveCovers.show(heroCover, address);
            heroCover.animate().alpha(0.75f).setDuration(360).start();
        }
    }

    @Override
    public void onDestroyView() {
        CurrentPlayState.removeListener(playStateListener);
        if (orb != null) {
            orb.setRunning(false);
            orb.removeCallbacks(retryHistory);
        }
        orb = null;
        heroCover = null;
        heroCoverAddress = "";
        history = null;
        shownKey = "";
        retriesLeft = RETRIES;
        expected = null;
        expectedUntil = 0;
        super.onDestroyView();
    }

    /** Starts or stops the movement and the looking, as the page comes on screen or leaves it. */
    private void onShown() {
        if (orb == null) return;
        boolean visible = resumed && !isHidden();
        orb.setRunning(visible);
        orb.removeCallbacks(retryHistory);
        if (visible) {
            CurrentPlayState.addListener(playStateListener);
            // The sources may have been changed on the settings screen behind the gear.
            if (!currentStates().equals(chipStates)) fillChips(orb.getContext(), RiSoundTheme.palette(orb.getContext(), "special"));
            update();
        } else {
            CurrentPlayState.removeListener(playStateListener);
        }
    }

    private void retryHistory() {
        if (orb == null || !resumed || isHidden()) return;
        loadHistory();
    }

    /** The short line at the end of the page: a tap opens how the wave works, where it can be hidden for good. */
    private View note(Context context) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, Dimens.dp(context, 8), 0, Dimens.dp(context, 8));
        TextView line = label(context, "Body.Secondary", text("Как волна подбирает треки", "How the wave picks tracks"));
        row.addView(line, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView mark = label(context, "Body.Secondary", "?");
        mark.setGravity(Gravity.CENTER);
        mark.setTypeface(Typeface.DEFAULT_BOLD);
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setStroke(Dimens.dp(context, 1), mark.getCurrentTextColor());
        mark.setBackground(circle);
        int size = Dimens.dp(context, 22);
        row.addView(mark, new LinearLayout.LayoutParams(size, size));
        row.setBackground(new RippleDrawable(ColorStateList.valueOf(
                Colors.withAlpha(DesignTokens.ink(context), 0x22)), null,
                rounded(0xFFFFFFFF, Dimens.dp(context, 10))));
        row.setContentDescription(text("Как волна подбирает треки, подробнее", "How the wave picks tracks, more"));
        row.setOnClickListener(v -> explain(context, row));
        return row;
    }

    /** How the wave works, with "Do not show again", which takes the line off the page. */
    private void explain(Context context, View note) {
        int accent = RiSoundTheme.palette(context, "special");
        int primary = RiSoundTheme.palette(context, "primary");
        int secondary = RiSoundTheme.palette(context, "secondary");
        int count = MyWave.addedCount();
        LinearLayout content = new LinearLayout(context);
        content.setTag(RiSoundDialog.KEEP_COLORS);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(Dimens.dp(context, 24), 0, Dimens.dp(context, 24), Dimens.dp(context, 4));
        content.addView(paragraph(context, primary, text(
                "Волна подбирает треки по вашим лайкам и трекам, дослушанным хотя бы 45 секунд.",
                "The wave picks tracks by your likes and the tracks heard at least 45 seconds.")));
        content.addView(paragraph(context, secondary, text(
                "Она наполняется постепенно, пока вы слушаете: сначала несколько треков, потом следующие — когда впереди "
                        + "остаётся шесть, волна сама добавляет новые. Поэтому сейчас в ней " + count + " "
                        + tracksWord(count) + ", дальше будет больше: она не кончается.",
                "It fills up gradually as you listen: a few tracks first, then more — when six are left ahead, the wave "
                        + "adds new ones by itself. So now it holds " + count + " tracks, and there will be more: it does "
                        + "not end.")));
        content.addView(paragraph(context, secondary, text(
                "«Не нравится» убирает трек навсегда. Трек, пропущенный в первые 15 секунд, не считается неудачным: "
                        + "он отдохнёт три дня и потом может вернуться.",
                "\"Not for me\" removes a track for good. A track skipped in the first 15 seconds does not count as a "
                        + "miss: it rests three days and may come back after that.")));
        content.addView(paragraph(context, secondary, text(
                "Нажмите на трек в списке — волна заиграет с него.",
                "Tap a track in the list and the wave plays from it.")));

        CheckBox box = new CheckBox(context);
        box.setText(text("Больше не показывать", "Do not show again"));
        box.setTextColor(secondary);
        box.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        box.setButtonTintList(ColorStateList.valueOf(accent));

        new RiSoundDialog(context)
                .setTitle(text("Как работает волна", "How the wave works"))
                .setView(content)
                .setButtonsStart(box)
                .setPositiveButton(text("Понятно", "Got it"), (dialog, which) -> {
                    if (!box.isChecked()) return;
                    Settings.putBoolean(NOTE_HIDDEN, true);
                    if (note.getParent() instanceof ViewGroup) ((ViewGroup) note.getParent()).removeView(note);
                })
                .show();
    }

    /** "трек", "трека" or "треков" for the number. */
    private static String tracksWord(int count) {
        int tens = count % 100, ones = count % 10;
        if (tens >= 11 && tens <= 14) return "треков";
        if (ones == 1) return "трек";
        if (ones >= 2 && ones <= 4) return "трека";
        return "треков";
    }

    private static TextView paragraph(Context context, int color, CharSequence value) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextColor(color);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        view.setPadding(0, Dimens.dp(context, 6), 0, Dimens.dp(context, 6));
        return view;
    }

    private static TextView label(Context context, String style, String value) {
        TextView view = new TextView(context);
        int id = Utils.getResourceIdentifier(ResourceType.STYLE, style);
        if (id != 0) {
            view.setTextAppearance(id);
            // The app's styles carry the dark look's ink; the light look takes its ink from the palette.
            if (DesignTokens.isLight(context)) {
                if (style.endsWith(".Secondary")) view.setTextColor(DesignTokens.inkMuted(context));
                else if (style.endsWith(".Primary")) view.setTextColor(DesignTokens.ink(context));
            }
        }
        view.setText(value);
        return view;
    }

    private static TextView heading(Context context, String value, float size, int weight, float tracking, int topDp) {
        TextView view = label(context, "Body.Secondary", value);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        view.setTypeface(Typeface.create(Typeface.DEFAULT, weight, false));
        view.setLetterSpacing(tracking);
        if (weight >= 700) view.setTextColor(RiSoundTheme.palette(context, "primary"));
        view.setPadding(0, Dimens.dp(context, topDp), 0, Dimens.dp(context, 10));
        return view;
    }

    private static LinearLayout.LayoutParams matchWidth() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private static GradientDrawable rounded(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(radius);
        return shape;
    }
}
