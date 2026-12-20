package app.risound.patches.soundcloud.upsell

import app.risound.patches.soundcloud.misc.SOUNDCLOUD_PACKAGE
import app.risound.patches.soundcloud.misc.SOUNDCLOUD_VERSION
import app.risound.patches.soundcloud.misc.settings.settingsPatch
import app.revanced.patcher.patch.bytecodePatch

/**
 * Hide subscription offers: Adds an option to remove the SoundCloud Go and Go+ offer screen and marketing popups.
 * Part of the "RiSound" patch, not shown on its own.
 *
 * The work is split by what is hidden: the offer screens ([paywallScreensPatch]), the banners
 * ([upsellBannersPatch]), the Upgrade tab ([navigationTabsPatch]) and the marketing popups ([inAppMessagesPatch]).
 */
val hideSubscriptionOffersPatch = bytecodePatch {
    dependsOn(settingsPatch, paywallScreensPatch, upsellBannersPatch, navigationTabsPatch, inAppMessagesPatch)

    compatibleWith(SOUNDCLOUD_PACKAGE(SOUNDCLOUD_VERSION, SOUNDCLOUD_VERSION))
}
