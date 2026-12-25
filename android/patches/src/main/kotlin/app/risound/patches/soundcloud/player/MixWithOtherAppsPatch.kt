package app.risound.patches.soundcloud.player

import app.risound.patches.soundcloud.misc.SOUNDCLOUD_PACKAGE
import app.risound.patches.soundcloud.misc.SOUNDCLOUD_VERSION
import app.risound.patches.soundcloud.misc.hooks.GuardExit
import app.risound.patches.soundcloud.misc.hooks.insertGuard
import app.risound.patches.soundcloud.misc.hooks.wrapEveryReturn
import app.risound.patches.soundcloud.misc.settings.settingsPatch
import app.revanced.patcher.definingClass
import app.revanced.patcher.extensions.addInstruction
import app.revanced.patcher.extensions.fieldReference
import app.revanced.patcher.extensions.getInstruction
import app.revanced.patcher.extensions.methodReference
import app.revanced.patcher.gettingFirstMethodDeclaratively
import app.revanced.patcher.instructions
import app.revanced.patcher.method
import app.revanced.patcher.name
import app.revanced.patcher.parameterTypes
import app.revanced.patcher.patch.BytecodePatchContext
import app.revanced.patcher.patch.PatchException
import app.revanced.patcher.patch.bytecodePatch
import app.revanced.patcher.returnType
import app.risound.util.indexOfFirstInstructionOrThrow
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction

private const val EXTENSION_CLASS_DESCRIPTOR =
    "Lcom/risound/extension/audio/player/MixWithOtherApps;"

private const val FOREGROUND_GUARD = "Lcom/risound/extension/audio/player/MediaForegroundGuard;"
private const val AUDIO_FOCUS_GUARD = "Lcom/risound/extension/audio/player/AudioFocusGuard;"

private const val AUDIO_MANAGER = "Landroid/media/AudioManager;"
private const val LOCAL_PLAYBACK = "Lcom/soundcloud/android/playback/players/playback/local/LocalPlayback;"
private const val AUDIO_FOCUS_REQUEST = "Landroidx/media/AudioFocusRequestCompat;"

/**
 * Asks Android for audio focus before the player starts. Every start and resume of SoundCloud's own player goes
 * through it (PlaybackManager plays only if it returns true).
 */
private val BytecodePatchContext.requestAudioFocusMethod by gettingFirstMethodDeclaratively {
    definingClass(LOCAL_PLAYBACK)
    returnType("Z")
    parameterTypes()
    instructions(
        method { name == "requestAudioFocus" },
    )
}

/** {@code LocalPlayback.stop()}: it abandons the focus, so the guard must forget it. */
private val BytecodePatchContext.localPlaybackStopMethod by gettingFirstMethodDeclaratively {
    definingClass(LOCAL_PLAYBACK)
    name("stop")
    returnType("V")
    parameterTypes()
}

/**
 * The listener of the player's focus request ({@code AudioManager.OnAudioFocusChangeListener}). It is a
 * synthetic class shared with Media3's own focus manager, and its name is shrunk.
 */
private val BytecodePatchContext.audioFocusListenerMethod by gettingFirstMethodDeclaratively {
    definingClass("Lm4/a;")
    name("onAudioFocusChange")
    parameterTypes("I")
    returnType("V")
}

/** The ExoPlayer listener that turns the player states into SoundCloud's playback states. */
private val BytecodePatchContext.exoPlayerStateChangedMethod by gettingFirstMethodDeclaratively {
    definingClass("Lcom/soundcloud/android/exoplayer/BaseExoPlayer\$exoPlayerEventListener\$1;")
    name("onPlayerStateChanged")
    parameterTypes("Z", "I")
    returnType("V")
}

/**
 * Play along with other apps: the player starts without taking the audio focus, so a video, a voice message or
 * another player does not pause SoundCloud. Calls still pause it. Part of the "RiSound" patch, not shown on its own.
 */
val mixWithOtherAppsPatch = bytecodePatch {
    dependsOn(settingsPatch)

    compatibleWith(SOUNDCLOUD_PACKAGE(SOUNDCLOUD_VERSION, SOUNDCLOUD_VERSION))

    apply {
        requestAudioFocusMethod.apply {
            val registerCount = implementation!!.registerCount
            if (registerCount <= 1) {
                throw PatchException("Audio focus request: $registerCount registers, no local v0 for the guard")
            }
            // Promote only for local playback and only once Android has allowed it, before stream preparation.
            val focusCallIndex = indexOfFirstInstructionOrThrow {
                opcode == Opcode.INVOKE_VIRTUAL && methodReference?.definingClass == AUDIO_MANAGER &&
                    methodReference?.name == "requestAudioFocus"
            }
            val grantedReturn = indexOfFirstInstructionOrThrow(focusCallIndex + 1, Opcode.RETURN)
            val granted = getInstruction<OneRegisterInstruction>(grantedReturn).registerA
            addInstruction(grantedReturn, "invoke-static { v$granted }, $FOREGROUND_GUARD->onPlaybackRequested(Z)V")

            // The focus request object of the player; the extension reads its listener and Android request from it.
            val requestField = getInstruction<ReferenceInstruction>(
                indexOfFirstInstructionOrThrow {
                    opcode == Opcode.IGET_OBJECT && fieldReference?.type == AUDIO_FOCUS_REQUEST
                },
            ).reference

            // Remembers the platform's answer; a refusal while the focus is held keeps the player playing. Wrapped
            // before the guards below exist: their own "return true" is no answer of the platform, and the one of
            // "mix with other apps" (no focus at all) would otherwise be taken for a held focus, so turning that
            // setting off would never ask for the focus again. Range form: no 4-bit register assumption.
            wrapEveryReturn(Opcode.RETURN, "$AUDIO_FOCUS_GUARD->onRequestResult(I)Z", useRange = true)

            // A request made while the focus is already held (the automatic next track in the background) is
            // skipped: on Android 15-17 asking again may be refused, and PlaybackManager then stops the music
            // for good. The guard follows the focus through the listener and stop().
            insertGuard("invoke-static {}, $AUDIO_FOCUS_GUARD->skipRequest()Z", GuardExit.ReturnTrue)
            // Inserted last, so it runs first: "mix with other apps" decides before the held-focus shortcut.
            insertGuard(
                "invoke-static { v0 }, $EXTENSION_CLASS_DESCRIPTOR->skipAudioFocus(Ljava/lang/Object;)Z",
                GuardExit.ReturnTrue,
                prelude = "iget-object v0, p0, $requestField",
            )
        }

        // The focus was abandoned: forget it.
        localPlaybackStopMethod.apply {
            val abandonIndex = indexOfFirstInstructionOrThrow {
                opcode == Opcode.INVOKE_VIRTUAL && methodReference?.definingClass == AUDIO_MANAGER &&
                    methodReference?.name == "abandonAudioFocusRequest"
            }
            addInstruction(abandonIndex + 1, "invoke-static {}, $AUDIO_FOCUS_GUARD->onAbandon()V")
        }

        // The synthetic listener also serves Media3. Only the LocalPlayback branch owns the guarded request.
        audioFocusListenerMethod.apply {
            val localCastIndex = indexOfFirstInstructionOrThrow {
                opcode == Opcode.CHECK_CAST &&
                    (this as ReferenceInstruction).reference.toString() == LOCAL_PLAYBACK
            }
            val localRegister = getInstruction<OneRegisterInstruction>(localCastIndex).registerA
            // onAudioFocusChange(I)V has two incoming registers: p0 is the object just cast, p1 the change.
            val focusChangeRegister = implementation!!.registerCount - 1
            if (localRegister + 1 != focusChangeRegister || focusChangeRegister > 15) {
                throw PatchException(
                    "Audio focus listener: change register v$focusChangeRegister does not follow " +
                        "LocalPlayback v$localRegister in the 4-bit invoke range",
                )
            }
            addInstruction(
                localCastIndex + 1,
                "invoke-static { v$focusChangeRegister }, $AUDIO_FOCUS_GUARD->onFocusChange(I)V",
            )
        }

        // A STATE_ENDED event of a paused player is the echo of the track that already ended: it must not
        // trigger a second completion that skips the next track.
        exoPlayerStateChangedMethod.apply {
            // this, playWhenReady and playbackState: v0 is a local only with a fourth register.
            if (implementation!!.registerCount <= 3) {
                throw PatchException(
                    "Exo player state listener: ${implementation!!.registerCount} registers, no local v0 for the guard",
                )
            }
            // /range: the method has many registers, p1 and p2 are above v15 (same as the other hooks there).
            insertGuard(
                "invoke-static/range { p1 .. p2 }, $AUDIO_FOCUS_GUARD->ignoreEndedWhilePaused(ZI)Z",
                GuardExit.ReturnVoid,
            )
        }
    }
}
