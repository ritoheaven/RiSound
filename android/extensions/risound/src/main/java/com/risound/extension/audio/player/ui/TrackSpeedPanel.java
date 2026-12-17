package com.risound.extension.audio.player.ui;

import static com.risound.extension.system.shared.text.Lang.text;

import android.app.Dialog;
import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import app.revanced.extension.shared.Logger;
import app.revanced.extension.shared.ResourceType;
import app.revanced.extension.shared.Utils;
import com.risound.extension.audio.player.TrackSpeed;
import com.risound.extension.audio.player.TrackSpeeds;
import com.risound.extension.audio.player.TrackVersions;
import com.risound.extension.audio.player.VersionSpeed;
import com.risound.extension.download.download.DownloadTrackPatch;
import com.risound.extension.system.shared.ui.RiSoundDialog;

/**
 * "Set up playback…" in the menu of a track, and the small window it opens: the speed this one track always plays
 * at (normal, slowed, sped up, or an exact percent), wherever it plays, or none of its own. Kept by {@link TrackSpeeds}.
 * <p>
 * For the listener who wants one track of a playlist always slowed or sped up, without switching the version of every
 * track back and forth, or a track that needs exactly 110 %.
 */
public final class TrackSpeedPanel {
    private static final String ROW_TAG = "risound_track_speed_row";

    private final Context context;
    private final PopupParts parts;
    private final Object urn;
    private final TextView[] chips = new TextView[VersionSpeed.values().length];
    private SeekBar exactBar;
    private TextView exactLabel;
    private TextView note;

    private TrackSpeedPanel(Context context, Object urn) {
        this.context = context;
        this.urn = urn;
        parts = new PopupParts(context);
    }

    /** Adds the row under the items of the track menu. Main thread. */
    public static void addTrackMenuRow(Dialog dialog, Object trackUrn) {
        try {
            if (TrackSpeeds.keyOf(trackUrn) == null) return;
            View menuItems = dialog.findViewById(Utils.getResourceIdentifier(ResourceType.ID, "menuItems"));
            if (menuItems == null || !(menuItems.getParent() instanceof LinearLayout)) return;
            LinearLayout parent = (LinearLayout) menuItems.getParent();
            View existing = parent.findViewWithTag(ROW_TAG);
            if (existing != null) parent.removeView(existing);

            Context context = dialog.getContext();
            TrackSpeed own = TrackSpeeds.of(trackUrn);
            // The row says what is set, so the menu shows it without opening the window.
            String title = own == null ? text("Настроить проигрывание…", "Set up playback…")
                    : text("Проигрывание: всегда ", "Playback: always ") + own.label();
            ViewGroup row = DownloadTrackPatch.createMenuRow(context, title, "ic_actions_filter", v -> {
                dialog.dismiss();
                show(context, trackUrn);
            });
            row.setTag(ROW_TAG);
            parent.addView(row, parent.indexOfChild(menuItems) + 1, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        } catch (Exception ex) {
            Logger.printException(() -> "Could not add the playback row of the track", ex);
        }
    }

    /** Opens the window for this track. */
    static void show(Context context, Object urn) {
        try {
            new TrackSpeedPanel(context, urn).show();
        } catch (Exception ex) {
            Logger.printException(() -> "Could not open the playback window of the track", ex);
        }
    }

    private void show() {
        LinearLayout root = new LinearLayout(context);
        root.setTag(RiSoundDialog.KEEP_COLORS);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(parts.dp(20), 0, parts.dp(20), 0);

        root.addView(parts.heading(text("Этот трек всегда играет", "This track always plays")));
        LinearLayout row = parts.chipRow();
        for (VersionSpeed speed : VersionSpeed.values()) {
            TextView chip = parts.chip(speed.label(), false);
            chips[speed.ordinal()] = chip;
            // A tap on the chosen one takes the choice back.
            chip.setOnClickListener(v -> {
                TrackSpeed current = TrackSpeeds.of(urn);
                choose(current != null && current.version() == speed ? null : TrackSpeed.of(speed));
            });
            row.addView(chip, new LinearLayout.LayoutParams(0, parts.dp(40), 1));
        }
        root.addView(row);

        root.addView(parts.heading(text("Точная скорость", "Exact speed")));
        exactLabel = parts.label("", 14);
        root.addView(exactLabel);
        exactBar = new SeekBar(context);
        exactBar.setMax(TrackSpeed.MAX_PERCENT - TrackSpeed.MIN_PERCENT);
        exactBar.getProgressDrawable().setTint(parts.accent);
        if (exactBar.getThumb() != null) exactBar.getThumb().setTint(parts.accent);
        exactBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                paintExact(progress + TrackSpeed.MIN_PERCENT);
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
                choose(TrackSpeed.percent(bar.getProgress() + TrackSpeed.MIN_PERCENT));
            }
        });
        root.addView(exactBar, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        note = parts.label("", 14);
        note.setTextColor(parts.secondary);
        note.setPadding(0, parts.dp(12), 0, parts.dp(4));
        root.addView(note);
        paint();

        new RiSoundDialog(context)
                .setTitle(text("Проигрывание трека", "Playback of the track"))
                .setView(root)
                .setNeutralButton(text("Сбросить", "Reset"), (dialog, which) -> {
                    if (TrackSpeeds.of(urn) == null) return;
                    TrackSpeeds.set(urn, null);
                    Toast.makeText(context, text("Трек снова играет как остальные", "The track plays like the others again"),
                            Toast.LENGTH_SHORT).show();
                })
                .setPositiveButton(text("Готово", "Done"), null)
                .show();
    }

    private void choose(TrackSpeed speed) {
        TrackSpeeds.set(urn, speed);
        paint();
    }

    /** The percent under the slider, while it moves and after. */
    private void paintExact(int percent) {
        if (exactLabel == null) return;
        exactLabel.setText(text(percent + "% скорости трека", percent + "% of the track's speed"));
    }

    /** The chosen chip and the line under the chips, which says what the choice means. */
    private void paint() {
        TrackSpeed own = TrackSpeeds.of(urn);
        for (VersionSpeed speed : VersionSpeed.values()) parts.paint(chips[speed.ordinal()], own != null && own.version() == speed);
        int percent = Math.round((own != null ? own.factor() : TrackVersions.factorOf(TrackVersions.speed())) * 100);
        percent = Math.max(TrackSpeed.MIN_PERCENT, Math.min(TrackSpeed.MAX_PERCENT, percent));
        if (exactBar != null) exactBar.setProgress(percent - TrackSpeed.MIN_PERCENT);
        paintExact(percent);
        if (own == null) {
            note.setText(text("Сейчас трек играет как остальные (" + TrackVersions.speed().label() + "). Выберите скорость, "
                            + "и он всегда будет играть так: в любом плейлисте, в очереди и в «Моей волне».",
                    "The track plays like the others now (" + TrackVersions.speed().label() + "). Pick a speed, and it "
                            + "will always play so: in any playlist, in the queue and in My Wave."));
        } else if (own.version() == VersionSpeed.NORMAL) {
            note.setText(text("Трек всегда играет на своей скорости, даже когда для остальных выбрано Slowed или Speed up.",
                    "The track always plays at its own speed, also while Slowed or Speed up is chosen for the others."));
        } else if (own.version() != null) {
            int presetPercent = Math.round(own.factor() * 100);
            note.setText(text("Трек всегда играет " + own.label() + " (" + presetPercent + "% скорости, тон меняется вместе с ней). "
                            + "Насколько замедлять и ускорять, выбирается для всех треков сразу: Настройки → RiSound → Воспроизведение.",
                    "The track always plays " + own.label() + " (" + presetPercent + "% of its speed, the pitch follows). "
                            + "How much to slow down and speed up is one choice for all tracks: Settings → RiSound → Playback."));
        } else {
            note.setText(text("Трек всегда играет на " + own.label() + " скорости, тон меняется вместе с ней. Это выбор "
                            + "только для этого трека: остальные играют как выбрано.",
                    "The track always plays at " + own.label() + " of its speed, the pitch follows. This is a choice for "
                            + "this track only: the others play as chosen."));
        }
    }
}
