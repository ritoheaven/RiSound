package app.risound.patches.soundcloud.player

import app.risound.patches.soundcloud.misc.SOUNDCLOUD_PACKAGE
import app.risound.patches.soundcloud.misc.SOUNDCLOUD_VERSION
import app.risound.patches.soundcloud.misc.hooks.wrapLastReturnedObject
import app.revanced.patcher.definingClass
import app.revanced.patcher.gettingFirstMethodDeclaratively
import app.revanced.patcher.name
import app.revanced.patcher.parameterTypes
import app.revanced.patcher.patch.BytecodePatchContext
import app.revanced.patcher.patch.bytecodePatch
import app.revanced.patcher.returnType

private const val EXTENSION_CLASS_DESCRIPTOR =
    "Lcom/risound/extension/audio/player/OriginIslandBridge;"

/** SoundCloud's media notification builder: its return value carries the notification about to be posted. */
private val BytecodePatchContext.mediaNotificationMethod by gettingFirstMethodDeclaratively {
    definingClass("Lcom/soundcloud/android/playback/PlaybackNotificationProvider;")
    name("a")
    returnType("Landroid/app/Notification;")
    parameterTypes("Landroid/support/v4/media/session/MediaControllerCompat;")
}

/**
 * OriginOS SuperX island (Vivo): merges superx extras into SoundCloud's own media notification — cover,
 * title, artist, live progress, capsule — instead of posting a second player card. The extension decides
 * by the Origin Island setting (Auto on Vivo/iQOO only, On, Off) and strips the extras when disabled.
 */
val originIslandPatch = bytecodePatch {
    compatibleWith(SOUNDCLOUD_PACKAGE(SOUNDCLOUD_VERSION, SOUNDCLOUD_VERSION))

    apply {
        mediaNotificationMethod.apply {
            wrapLastReturnedObject(
                "$EXTENSION_CLASS_DESCRIPTOR->applyIsland(Ljava/lang/Object;)Ljava/lang/Object;",
                castTo = "Landroid/app/Notification;",
            )
        }
    }
}
