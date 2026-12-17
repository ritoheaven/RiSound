package com.risound.extension.network.region;

import com.risound.extension.system.shared.text.Lang;

/** The words of the switch in the RiSound settings that brings the hint back after "Don't show again". */
public final class RegionHintSettings {
    private RegionHintSettings() {
    }

    public static String title() {
        return RegionHintText.settingTitle(Lang.russian());
    }

    public static String description() {
        return RegionHintText.settingDescription(Lang.russian());
    }
}
