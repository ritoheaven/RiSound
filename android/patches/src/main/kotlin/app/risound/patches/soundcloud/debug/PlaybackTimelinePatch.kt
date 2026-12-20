package app.risound.patches.soundcloud.debug

import app.risound.patches.soundcloud.misc.SOUNDCLOUD_PACKAGE
import app.risound.patches.soundcloud.misc.SOUNDCLOUD_VERSION
import app.risound.patches.soundcloud.misc.applicationOnCreateMethod
import app.risound.patches.soundcloud.misc.extension.sharedExtensionPatch
import app.revanced.patcher.extensions.addInstructions
import app.revanced.patcher.patch.bytecodePatch

private const val EXTENSION_CLASS_DESCRIPTOR =
    "Lcom/risound/extension/system/debug/PlaybackTimeline;"

/**
 * Playback timeline (on by default, switched in the developer settings): Catches SoundCloud's own playback log and writes it to a file
 * kept for two days, with the delay of every track start and its cause.
 * Part of the "RiSound" patch, not shown on its own.
 */
val playbackTimelinePatch = bytecodePatch {
    dependsOn(sharedExtensionPatch)

    compatibleWith(SOUNDCLOUD_PACKAGE(SOUNDCLOUD_VERSION, SOUNDCLOUD_VERSION))

    apply {
        applicationOnCreateMethod.addInstructions(
            0,
            "invoke-static { }, $EXTENSION_CLASS_DESCRIPTOR->plant()V",
        )
    }
}
