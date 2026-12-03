package app.risound.patches.soundcloud.player

import app.risound.patches.soundcloud.misc.SOUNDCLOUD_VERSION
import app.risound.patches.soundcloud.misc.hooks.GuardExit
import app.risound.patches.soundcloud.misc.hooks.insertGuard
import app.revanced.patcher.definingClass
import app.revanced.patcher.extensions.addInstruction
import app.revanced.patcher.gettingFirstMethodDeclaratively
import app.revanced.patcher.name
import app.revanced.patcher.parameterTypes
import app.revanced.patcher.patch.BytecodePatchContext
import app.revanced.patcher.patch.bytecodePatch
import app.revanced.patcher.returnType

private const val EXTENSION_CLASS_DESCRIPTOR =
    "Lcom/risound/extension/audio/player/NotificationPauseBridge;"

private val BytecodePatchContext.mediaSessionOnPauseMethod by gettingFirstMethodDeclaratively {
    definingClass("Lcom/soundcloud/android/playback/players/playback/PlaybackManager\$MediaSessionCallback;")
    name("e")
    returnType("V")
    parameterTypes()
}

private val BytecodePatchContext.playbackManagerOnCompletionMethod by gettingFirstMethodDeclaratively {
    definingClass("Lcom/soundcloud/android/playback/players/playback/PlaybackManager;")
    name("k")
    returnType("V")
    parameterTypes("Landroid/support/v4/media/session/PlaybackStateCompat;")
}

/**
 * Eliminates notification pause delay and prevents accidental track switches on the last second of a track.
 */
val notificationPausePatch = bytecodePatch {
    compatibleWith("com.soundcloud.android"(SOUNDCLOUD_VERSION))

    apply {
        mediaSessionOnPauseMethod.addInstruction(
            0,
            "invoke-static { p0 }, $EXTENSION_CLASS_DESCRIPTOR->onMediaSessionPause(Ljava/lang/Object;)V",
        )

        playbackManagerOnCompletionMethod.insertGuard(
            "invoke-static { p0, p1 }, $EXTENSION_CLASS_DESCRIPTOR->onTrackCompletion(Ljava/lang/Object;Ljava/lang/Object;)Z",
            GuardExit.ReturnVoid,
        )
    }
}
