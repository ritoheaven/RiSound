package com.risound.extension.ui.settings.framework;

import java.util.Arrays;
import java.util.List;

import com.risound.extension.ui.wallpaper.WallhavenScreen;
import com.risound.extension.ui.settings.equalizer.EqualizerScreen;
import com.risound.extension.ui.settings.screens.AboutScreen;
import com.risound.extension.ui.settings.screens.AccountScreen;
import com.risound.extension.ui.settings.screens.AdsScreen;
import com.risound.extension.ui.settings.screens.AppIconScreen;
import com.risound.extension.ui.settings.screens.AppearanceScreen;
import com.risound.extension.ui.settings.screens.BottomBarScreen;
import com.risound.extension.ui.settings.screens.DeveloperScreen;
import com.risound.extension.ui.settings.screens.LocalMusicScreen;
import com.risound.extension.ui.settings.screens.MainScreen;
import com.risound.extension.ui.settings.screens.MusicScreen;
import com.risound.extension.ui.settings.screens.NetworkScreen;
import com.risound.extension.ui.settings.screens.PlaybackScreen;
import com.risound.extension.ui.settings.screens.PrivacyScreen;
import com.risound.extension.ui.settings.screens.RecommendationsScreen;
import com.risound.extension.ui.settings.screens.ScrobbleScreen;
import com.risound.extension.ui.settings.screens.SupportScreen;
import com.risound.extension.ui.settings.screens.UpdatesScreen;
import com.risound.extension.ui.settings.screens.WaveScreen;
import com.risound.extension.ui.settings.screens.WidgetSettingsScreen;
import com.risound.extension.ui.settings.stats.StatsScreen;
import com.risound.extension.ui.settings.storage.StorageScreen;
import com.risound.extension.ui.settings.theme.CustomThemeScreen;
import com.risound.extension.ui.settings.transfer.TransferScreen;

/** The screens of the settings and how they are told apart. */
public final class SettingsScreens {
    private SettingsScreens() {
    }

    /** The screen an Activity was asked to show: the main one for no id, a section otherwise. */
    public static SettingsScreen open(SettingsUi ui, String id) {
        if (id == null) return new MainScreen(ui);
        if (LocalMusicScreen.ID.equals(id)) return new LocalMusicScreen(ui);
        if (WallhavenScreen.ID.equals(id)) return new WallhavenScreen(ui);
        if (TransferScreen.ID.equals(id)) return new TransferScreen(ui);
        for (SectionScreen section : sections(ui)) {
            if (section.id().equals(id)) return section;
        }
        return new DeveloperScreen(ui);
    }

    /**
     * Every section, in the order of the main screen (see {@link SettingsLayout}); the search reads those that say so, in
     * this order, and equal scores keep it.
     */
    public static List<SectionScreen> sections(SettingsUi ui) {
        return Arrays.asList(
                new AppearanceScreen(ui),
                new CustomThemeScreen(ui),
                new BottomBarScreen(ui),
                new PlaybackScreen(ui),
                new EqualizerScreen(ui),
                new MusicScreen(ui),
                new RecommendationsScreen(ui),
                new WaveScreen(ui),
                new StatsScreen(ui),
                new ScrobbleScreen(ui),
                new StorageScreen(ui),
                new NetworkScreen(ui),
                new AccountScreen(ui),
                new AdsScreen(ui),
                new PrivacyScreen(ui),
                new UpdatesScreen(ui),
                new SupportScreen(ui),
                new AboutScreen(ui),
                new DeveloperScreen(ui),
                new AppIconScreen(ui),
                new WidgetSettingsScreen(ui));
    }
}
