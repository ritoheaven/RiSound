package app.risound.patches.soundcloud.offline

import app.risound.patches.soundcloud.misc.SOUNDCLOUD_PACKAGE
import app.risound.patches.soundcloud.misc.SOUNDCLOUD_VERSION
import app.revanced.patcher.definingClass
import app.revanced.patcher.extensions.ExternalLabel
import app.revanced.patcher.extensions.addInstructions
import app.revanced.patcher.extensions.addInstructionsWithLabels
import app.revanced.patcher.extensions.getInstruction
import app.revanced.patcher.extensions.methodReference
import app.revanced.patcher.gettingFirstMethodDeclaratively
import app.revanced.patcher.name
import app.revanced.patcher.patch.BytecodePatchContext
import app.revanced.patcher.patch.PatchException
import app.revanced.patcher.patch.bytecodePatch
import app.risound.patches.soundcloud.download.downloadTrackPatch
import app.risound.util.indexOfFirstInstructionOrThrow
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction

private const val EXTENSION_CLASS_DESCRIPTOR =
    "Lcom/risound/extension/offline/offline/DownloadedPlaybackPatch;"

private const val FUNCTION_CLASS =
    "Lcom/soundcloud/android/playback/PlaybackItemOperations\$playbackItemForTrack\$1;"

/**
 * Turns a loaded track into a playback item. It already plays local files for LocalTrackUrn,
 * with a FileStream that skips stream selection and the network.
 */
private val BytecodePatchContext.playbackItemForTrackMethod by gettingFirstMethodDeclaratively {
    name("apply")
    definingClass(FUNCTION_CLASS)
}

/**
 * Maps player errors to states. A source error while Android reports a connection becomes fatal.
 */
private val BytecodePatchContext.playerStateChangedMethod by gettingFirstMethodDeclaratively {
    name("onPlayerStateChanged")
    definingClass("Lcom/soundcloud/android/exoplayer/BaseExoPlayer\$exoPlayerEventListener\$1;")
}

/**
 * Builds what the player waits for before a queue item starts: the playback item and the
 * notification metadata. For tracks both waited for SoundCloud's repository without a timeout.
 */
private val BytecodePatchContext.playbackDataMethod by gettingFirstMethodDeclaratively {
    name("j")
    definingClass("Lcom/soundcloud/android/playback/PlaybackMediaProvider;")
}

/** Play downloaded files: Plays tracks downloaded by RiSound from the file instead of streaming them. Part of the "RiSound" patch, not shown on its own. */
val downloadedPlaybackPatch = bytecodePatch {
    dependsOn(downloadTrackPatch)

    compatibleWith(SOUNDCLOUD_PACKAGE(SOUNDCLOUD_VERSION, SOUNDCLOUD_VERSION))

    apply {
        playbackItemForTrackMethod.apply {
            // The injected code uses v16..v24 for the wide constructor call (range form): the method must have them.
            val registerCount = implementation!!.registerCount
            if (registerCount < 25) {
                throw PatchException("playbackItemForTrack: $registerCount registers, at least 25 are needed for the injection")
            }
            // v6 holds the Track, v3 is null; everything from here returns, so low registers are free.
            val localCheckIndex = indexOfFirstInstructionOrThrow {
                opcode == Opcode.INSTANCE_OF &&
                    (this as ReferenceInstruction).reference.toString() == "Lcom/soundcloud/android/foundation/domain/LocalTrackUrn;"
            }

            addInstructionsWithLabels(
                localCheckIndex,
                """
                    invoke-static { v6 }, $EXTENSION_CLASS_DESCRIPTOR->playableFilePath(Ljava/lang/Object;)Ljava/lang/String;
                    move-result-object v5
                    if-eqz v5, :stream
                    new-instance v7, Lcom/soundcloud/android/playback/core/stream/Stream${'$'}FileStream;
                    const/16 v4, 0xe
                    invoke-direct { v7, v5, v3, v4 }, Lcom/soundcloud/android/playback/core/stream/Stream${'$'}FileStream;-><init>(Ljava/lang/String;Lcom/soundcloud/android/playback/core/stream/Metadata${'$'}Known;I)V
                    new-instance v4, Lcom/soundcloud/android/playback/core/stream/Stream${'$'}None;
                    invoke-direct { v4 }, Lcom/soundcloud/android/playback/core/stream/Stream${'$'}None;-><init>()V
                    new-instance v5, Lcom/soundcloud/android/playback/core/stream/Streams;
                    invoke-direct { v5, v7, v4 }, Lcom/soundcloud/android/playback/core/stream/Streams;-><init>(Lcom/soundcloud/android/playback/core/stream/Stream;Lcom/soundcloud/android/playback/core/stream/Stream;)V
                    iget-object v7, v0, $FUNCTION_CLASS->b:Lcom/soundcloud/android/foundation/attribution/TrackSourceInfo;
                    iget-wide v8, v0, $FUNCTION_CLASS->c:J
                    invoke-virtual { v6 }, Lcom/soundcloud/android/foundation/domain/tracks/Track;->getTrackUrn()Lcom/soundcloud/android/foundation/domain/TrackUrn;
                    move-result-object v2
                    move-object/from16 v17, v5
                    move-wide/from16 v18, v8
                    const-wide/16 v20, 0x0
                    const/16 v22, 0x0
                    move-object/from16 v23, v7
                    move-object/from16 v24, v2
                    new-instance v16, Lcom/soundcloud/android/playback/AudioPlaybackItem;
                    invoke-direct/range { v16 .. v24 }, Lcom/soundcloud/android/playback/AudioPlaybackItem;-><init>(Lcom/soundcloud/android/playback/core/stream/Streams;JJLcom/soundcloud/android/playback/core/PlaybackItem${'$'}FadeOut;Lcom/soundcloud/android/foundation/attribution/TrackSourceInfo;Lcom/soundcloud/android/foundation/domain/TrackUrn;)V
                    invoke-static/range { v16 .. v16 }, Lio/reactivex/rxjava3/core/Single;->n(Ljava/lang/Object;)Lio/reactivex/rxjava3/internal/operators/single/SingleJust;
                    move-result-object v0
                    invoke-virtual { v0 }, Lio/reactivex/rxjava3/core/Single;->t()Lio/reactivex/rxjava3/core/Maybe;
                    move-result-object v0
                    return-object v0
                """,
                ExternalLabel("stream", getInstruction(localCheckIndex)),
            )
        }

        playbackDataMethod.apply {
            // Track branch: v4 = playbackItemForTrack(...).map(PlaybackItem), v8 TrackSourceInfo,
            // v9/v10 start position, v11 TrackUrn; then goto to AppPlaybackData.
            // Maybe.map and Observable.map are found by what they return: R8's names change between versions.
            val itemIndex = indexOfFirstInstructionOrThrow {
                opcode == Opcode.INVOKE_VIRTUAL && methodReference?.let {
                    it.definingClass == "Lio/reactivex/rxjava3/core/Maybe;" &&
                        it.returnType == "Lio/reactivex/rxjava3/internal/operators/maybe/MaybeMap;"
                } == true
            }
            val itemRegister = getInstruction<OneRegisterInstruction>(itemIndex + 1).registerA
            addInstructions(
                itemIndex + 2,
                """
                    invoke-static { v$itemRegister, v8, v9, v10, v11 }, Lcom/risound/extension/offline/offline/InstantFilePlayback;->deferredPlaybackItem(Ljava/lang/Object;Ljava/lang/Object;JLjava/lang/Object;)Ljava/lang/Object;
                    move-result-object v$itemRegister
                    check-cast v$itemRegister, Lio/reactivex/rxjava3/core/Maybe;
                """,
            )
        }

        playerStateChangedMethod.apply {
            val connectedIndex = indexOfFirstInstructionOrThrow {
                opcode == Opcode.INVOKE_INTERFACE &&
                    (this as ReferenceInstruction).reference.toString() ==
                    "Lcom/soundcloud/android/utilities/android/network/ConnectionHelper;->d()Z"
            }
            // iget-object vN, vPlayer, BaseExoPlayer;->c:ConnectionHelper
            val playerRegister = getInstruction<TwoRegisterInstruction>(connectedIndex - 1).registerB
            val connectedRegister = getInstruction<OneRegisterInstruction>(connectedIndex + 1).registerA
            addInstructions(
                connectedIndex + 2,
                """
                    invoke-static { v$playerRegister, v$connectedRegister }, Lcom/risound/extension/offline/offline/PlaybackRetryPatch;->onPlaybackError(Ljava/lang/Object;Z)Z
                    move-result v$connectedRegister
                """,
            )
        }
    }
}
