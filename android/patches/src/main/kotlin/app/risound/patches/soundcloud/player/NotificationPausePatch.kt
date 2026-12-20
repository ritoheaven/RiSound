package app.risound.patches.soundcloud.player

import app.risound.patches.soundcloud.misc.SOUNDCLOUD_PACKAGE
import app.risound.patches.soundcloud.misc.SOUNDCLOUD_VERSION
import app.risound.patches.soundcloud.misc.hooks.GuardExit
import app.risound.patches.soundcloud.misc.hooks.insertGuard
import app.revanced.patcher.definingClass
import app.revanced.patcher.extensions.addInstruction
import app.revanced.patcher.firstClassDef
import app.revanced.patcher.gettingFirstMethodDeclaratively
import app.revanced.patcher.name
import app.revanced.patcher.parameterTypes
import app.revanced.patcher.patch.BytecodePatchContext
import app.revanced.patcher.patch.bytecodePatch
import app.revanced.com.android.tools.smali.dexlib2.mutable.MutableMethod
import app.revanced.patcher.returnType
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.StringReference

private const val EXTENSION_CLASS_DESCRIPTOR =
    "Lcom/risound/extension/audio/player/NotificationPauseBridge;"

private val BytecodePatchContext.mediaSessionOnPauseMethod by gettingFirstMethodDeclaratively {
    definingClass("Lcom/soundcloud/android/playback/players/playback/PlaybackManager\$MediaSessionCallback;")
    name("e")
    returnType("V")
    parameterTypes()
}

/**
 * PlaybackManager's completion handler: the obfuscated name changes per release (k, then j), but it is the only
 * method taking a PlaybackStateCompat that logs "onCompletion()".
 */
private val BytecodePatchContext.playbackManagerOnCompletionMethod: MutableMethod
    get() = firstClassDef("Lcom/soundcloud/android/playback/players/playback/PlaybackManager;")
        .methods.firstOrNull { method ->
            method.returnType == "V" &&
                method.parameterTypes.map { it.toString() } ==
                listOf("Landroid/support/v4/media/session/PlaybackStateCompat;") &&
                method.implementation?.instructions?.any { instruction ->
                    instruction.opcode == Opcode.CONST_STRING &&
                        ((instruction as? ReferenceInstruction)?.reference as? StringReference)
                            ?.string?.contains("onCompletion()") == true
                } == true
        }
        ?: error("PlaybackManager onCompletion not found")

/**
 * Eliminates notification pause delay and prevents accidental track switches on the last second of a track.
 */
val notificationPausePatch = bytecodePatch {
    compatibleWith(SOUNDCLOUD_PACKAGE(SOUNDCLOUD_VERSION, SOUNDCLOUD_VERSION))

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
