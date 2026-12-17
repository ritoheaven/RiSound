package com.risound.extension.audio.player.ui;

import static com.risound.extension.system.shared.text.Lang.text;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import com.risound.extension.audio.player.AudioEqualizer;
import com.risound.extension.audio.player.SleepTimerScheduler;
import com.risound.extension.audio.player.SlowedPlayback;
import com.risound.extension.audio.player.TrackVersions;
import com.risound.extension.audio.player.VersionSpeed;
import com.risound.extension.audio.player.VersionStrength;

import java.util.function.Consumer;

import com.risound.extension.audio.player.dsp.EqualizerChoice;
import com.risound.extension.settings.Settings;
import com.risound.extension.system.shared.ui.RiSoundDialog;
import com.risound.extension.ui.settings.controls.M3ExpressiveCheckBox;

/**
 * The small window of the versions of a track, opened by {@link VersionsButton}: the speed (normal, slowed, sped up), and
 * the reverb and the bass boost, each with a tick and a choice of weak, medium or strong. They combine; every change
 * is heard at once and remembered ({@link TrackVersions}).
 */
final class VersionsPopup {
    private final Context context;
    private final PopupParts parts;
    private final Runnable onChange;

    private VersionsPopup(Context context, Runnable onChange) {
        this.context = context;
        this.onChange = onChange;
        parts = new PopupParts(context);
    }

    /** Opens the window; {@code onChange} runs after every change, for the button to follow it. */
    static void show(Context context, Runnable onChange) {
        new VersionsPopup(context, onChange).show();
    }

    private void show() {
        LinearLayout root = new LinearLayout(context);
        root.setTag(RiSoundDialog.KEEP_COLORS);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(parts.dp(24), 0, parts.dp(24), 0);

        root.addView(parts.heading(text("Скорость и тон", "Speed and pitch")));
        root.addView(speedChips());
        root.addView(pitchLockCheckbox());

        root.addView(parts.heading(text("Эффекты", "Effects")));
        root.addView(effectRow("Reverb", TrackVersions.reverb(), TrackVersions::setReverb));
        root.addView(effectRow("Bass boost", TrackVersions.bass(), TrackVersions::setBass));

        root.addView(parts.heading(text("Эквалайзер", "Equalizer")));
        root.addView(equalizerChips());

        root.addView(parts.heading(text("Таймер сна", "Sleep timer")));
        root.addView(sleepTimerChips());

        new RiSoundDialog(context)
                .setTitle(text("Версии трека и звук", "Track versions & sound"))
                .setView(root)
                .setPositiveButton(text("Готово", "Done"), null)
                .show();
    }

    private View equalizerChips() {
        LinearLayout row = parts.chipRow();
        String[] ids = new String[]{"off", "flat", "bass", "vocal", "acoustic"};
        String[] labels = new String[]{
                text("Выкл", "Off"),
                text("Ровно", "Flat"),
                text("Бас", "Bass"),
                text("Голос", "Vocal"),
                text("Акустика", "Acoustic")
        };
        boolean enabled = AudioEqualizer.isEnabled();
        String choice = enabled ? Settings.getString(AudioEqualizer.CHOICE, "") : "";
        String current = !enabled ? "off"
                : choice.startsWith(EqualizerChoice.BUILT_IN_PREFIX)
                ? choice.substring(EqualizerChoice.BUILT_IN_PREFIX.length()) : "";
        TextView[] chips = new TextView[ids.length];
        for (int i = 0; i < ids.length; i++) {
            final int index = i;
            final String id = ids[i];
            boolean selected = id.equals(current);
            TextView chip = parts.chip(labels[i], selected);
            chips[i] = chip;
            chip.setOnClickListener(v -> {
                if ("off".equals(id)) {
                    AudioEqualizer.setEnabled(false);
                } else {
                    AudioEqualizer.setEnabled(true);
                    AudioEqualizer.Preset p = AudioEqualizer.preset(id);
                    if (p != null) {
                        short[] levels = p.levels(AudioEqualizer.readInfo());
                        AudioEqualizer.setLevels(levels, EqualizerChoice.BUILT_IN_PREFIX + id);
                    }
                }
                for (int j = 0; j < chips.length; j++) {
                    parts.paint(chips[j], j == index);
                }
            });
            row.addView(chip, new LinearLayout.LayoutParams(0, parts.dp(36), 1));
        }
        return row;
    }

    private View sleepTimerChips() {
        LinearLayout row = parts.chipRow();
        int[] minutes = new int[]{0, 15, 30, 45, 60};
        String[] labels = new String[]{
                text("Выкл", "Off"),
                "15 " + text("мин", "m"),
                "30 " + text("мин", "m"),
                "45 " + text("мин", "m"),
                "60 " + text("мин", "m")
        };
        boolean active = SleepTimerScheduler.isActive();
        TextView[] chips = new TextView[minutes.length];
        for (int i = 0; i < minutes.length; i++) {
            final int index = i;
            final int m = minutes[i];
            boolean selected = (m == 0 && !active);
            TextView chip = parts.chip(labels[i], selected);
            chips[i] = chip;
            chip.setOnClickListener(v -> {
                if (m == 0) {
                    SleepTimerScheduler.cancel(context);
                } else {
                    SleepTimerScheduler.start(context, System.currentTimeMillis() + m * 60_000L);
                }
                for (int j = 0; j < chips.length; j++) {
                    parts.paint(chips[j], j == index);
                }
            });
            row.addView(chip, new LinearLayout.LayoutParams(0, parts.dp(36), 1));
        }
        return row;
    }

    /** Normal, Slowed, Sped up: one of the three. */
    private View speedChips() {
        LinearLayout row = parts.chipRow();
        VersionSpeed chosen = TrackVersions.speed();
        TextView[] chips = new TextView[VersionSpeed.values().length];
        for (VersionSpeed speed : VersionSpeed.values()) {
            TextView chip = parts.chip(speed.label(), speed == chosen);
            chips[speed.ordinal()] = chip;
            chip.setOnClickListener(v -> {
                TrackVersions.setSpeed(speed);
                for (VersionSpeed other : VersionSpeed.values()) parts.paint(chips[other.ordinal()], other == speed);
                SlowedPlayback.onSettingChanged();
                onChange.run();
            });
            row.addView(chip, new LinearLayout.LayoutParams(0, parts.dp(40), 1));
        }
        return row;
    }

    private View pitchLockCheckbox() {
        LinearLayout row = checkRow(text("Сохранять тон (Pitch Lock)", "Keep pitch (Pitch Lock)"), 15,
                TrackVersions.isPitchLocked(), (button, checked) -> {
                    TrackVersions.setPitchLocked(checked);
                    SlowedPlayback.onSettingChanged();
                    onChange.run();
                });
        return row;
    }

    /** A labelled tick, the label taking the row and the box at its end. */
    private LinearLayout checkRow(String label, int sp, boolean checked,
                                  android.widget.CompoundButton.OnCheckedChangeListener listener) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(parts.dp(44));
        TextView textView = parts.label(label, sp);
        M3ExpressiveCheckBox box = new M3ExpressiveCheckBox(context, parts.accent, parts.secondary);
        box.setChecked(checked);
        box.setOnCheckedChangeListener(listener);
        row.addView(textView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(box, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        row.setOnClickListener(v -> box.toggle());
        return row;
    }

    /** A tick with the name of the effect; with it on, the choice of the strength shows under it. */
    private View effectRow(String name, VersionStrength current, Consumer<VersionStrength> store) {
        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);

        LinearLayout strengths = parts.chipRow();
        VersionStrength[] last = {current.isOn() ? current : VersionStrength.MID};
        TextView[] chips = new TextView[VersionStrength.values().length];
        M3ExpressiveCheckBox box = new M3ExpressiveCheckBox(context, parts.accent, parts.secondary);
        LinearLayout boxRow = new LinearLayout(context);
        boxRow.setOrientation(LinearLayout.HORIZONTAL);
        boxRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        boxRow.setMinimumHeight(parts.dp(44));
        boxRow.addView(parts.label(name, 17), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        boxRow.addView(box, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        boxRow.setOnClickListener(v -> box.toggle());
        for (VersionStrength strength : VersionStrength.values()) {
            if (!strength.isOn()) continue;
            TextView chip = parts.chip(strength.label(), strength == last[0]);
            chips[strength.ordinal()] = chip;
            chip.setOnClickListener(v -> {
                last[0] = strength;
                store.accept(strength);
                for (VersionStrength other : VersionStrength.values()) {
                    if (other.isOn()) parts.paint(chips[other.ordinal()], other == strength);
                }
                AudioEqualizer.onVersionsChanged();
                onChange.run();
            });
            strengths.addView(chip, new LinearLayout.LayoutParams(0, parts.dp(36), 1));
        }
        box.setChecked(current.isOn());
        strengths.setVisibility(current.isOn() ? View.VISIBLE : View.GONE);
        box.setOnCheckedChangeListener((button, checked) -> {
            strengths.setVisibility(checked ? View.VISIBLE : View.GONE);
            store.accept(checked ? last[0] : VersionStrength.OFF);
            AudioEqualizer.onVersionsChanged();
            onChange.run();
        });
        column.addView(boxRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        column.addView(strengths, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return column;
    }
}
