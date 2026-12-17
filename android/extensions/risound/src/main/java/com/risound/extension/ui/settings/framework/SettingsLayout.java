package com.risound.extension.ui.settings.framework;

import static com.risound.extension.system.shared.text.Lang.text;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import com.risound.extension.ui.settings.equalizer.EqualizerScreen;
import com.risound.extension.ui.settings.screens.AboutScreen;
import com.risound.extension.ui.settings.screens.AccountScreen;
import com.risound.extension.ui.settings.screens.AdsScreen;
import com.risound.extension.ui.settings.screens.AppIconScreen;
import com.risound.extension.ui.settings.screens.BottomBarScreen;
import com.risound.extension.ui.settings.screens.DeveloperScreen;
import com.risound.extension.ui.settings.screens.MainScreen;
import com.risound.extension.ui.settings.screens.MusicScreen;
import com.risound.extension.ui.settings.screens.NetworkScreen;
import com.risound.extension.ui.settings.screens.PrivacyScreen;
import com.risound.extension.ui.settings.screens.RecommendationsScreen;
import com.risound.extension.ui.settings.screens.ScrobbleScreen;
import com.risound.extension.ui.settings.screens.SupportScreen;
import com.risound.extension.ui.settings.screens.UpdatesScreen;
import com.risound.extension.ui.settings.stats.StatsScreen;
import com.risound.extension.ui.settings.storage.StorageScreen;

/**
 * How the main screen groups the sections: the order of the groups, their headings and which section stands in which.
 * What people change most comes first; set-once and rare things come last. Sections are named by their id; a section
 * that has a row but is not listed here falls into the last group, so a new section is never lost. Used by MainScreen.
 */
public final class SettingsLayout {
    /** One group of section rows under a heading; a null heading means no heading (the last, quiet group). */
    public static final class Group {
        private final String russian;
        private final String english;
        public final List<String> sectionIds;

        Group(String russian, String english, String... sectionIds) {
            this.russian = russian;
            this.english = english;
            this.sectionIds = Collections.unmodifiableList(Arrays.asList(sectionIds));
        }

        /** The heading in the app language, or null for none. */
        public String heading() {
            return russian == null ? null : text(russian, english);
        }
    }

    private SettingsLayout() {
    }

    public static List<Group> groups() {
        return Arrays.asList(
                new Group("Навигация и интерфейс", "Navigation & Interface", BottomBarScreen.ID, AppIconScreen.ID),
                new Group("Локальная музыка и стриминг", "Local Music & Streaming", MusicScreen.ID, RecommendationsScreen.ID, EqualizerScreen.ID),
                new Group("Сеть и приватность", "Network & Privacy", NetworkScreen.ID, PrivacyScreen.ID, AdsScreen.ID),
                new Group("Данные и хранилище", "Data & Storage", StorageScreen.ID, StatsScreen.ID, ScrobbleScreen.ID, AccountScreen.ID),
                new Group("О проекте", "About", AboutScreen.ID, UpdatesScreen.ID),
                new Group("Поддержать проект", "Support", SupportScreen.ID),
                new Group(null, null, DeveloperScreen.ID));
    }
}
