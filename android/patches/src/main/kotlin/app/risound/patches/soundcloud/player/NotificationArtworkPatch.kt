package app.risound.patches.soundcloud.player

import app.risound.patches.soundcloud.misc.SOUNDCLOUD_PACKAGE
import app.risound.patches.soundcloud.misc.SOUNDCLOUD_VERSION
import app.risound.util.indexOfFirstInstructionOrThrow
import app.revanced.patcher.definingClass
import app.revanced.patcher.extensions.addInstructions
import app.revanced.patcher.extensions.getInstruction
import app.revanced.patcher.extensions.methodReference
import app.revanced.patcher.gettingFirstMethodDeclaratively
import app.revanced.patcher.name
import app.revanced.patcher.parameterTypes
import app.revanced.patcher.patch.BytecodePatchContext
import app.revanced.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction

/**
 * Builds the content:// address of a cover for the notification and Android Auto from an image URL and a package
 * name: the authority is "<package>.imageProvider". Both callers pass the literal "com.soundcloud.android".
 */
private val BytecodePatchContext.imageProviderUriMethod by gettingFirstMethodDeclaratively {
    name("c")
    definingClass("Lcom/soundcloud/android/image/url/uri/UriToUrlMapperKt;")
    parameterTypes("Ljava/lang/String;", "Ljava/lang/String;")
}

/** Builds the media session metadata of a track: title, artist, the cover (as a bitmap or an address), the like. */
private val BytecodePatchContext.trackMetadataMethod by gettingFirstMethodDeclaratively(
    "android.media.metadata.ALBUM_ART_URI",
    "android.media.metadata.USER_RATING",
) {
    name("apply")
    definingClass("Lcom/soundcloud/android/playback/mediasession/MetadataOperations\$trackMediaMetadata\$4;")
}

/**
 * Ensures SoundCloud's imageProvider authority matches RiSound's actual package name, allowing
 * Android's native MediaStyle notification and Android Auto to load full-resolution artwork without errors.
 */
val notificationArtworkPatch = bytecodePatch {
    compatibleWith(SOUNDCLOUD_PACKAGE(SOUNDCLOUD_VERSION, SOUNDCLOUD_VERSION))

    apply {
        imageProviderUriMethod.addInstructions(
            0,
            """
                invoke-static { p1 }, Lcom/risound/extension/audio/player/NotificationArtwork;->imageProviderPackage(Ljava/lang/String;)Ljava/lang/String;
                move-result-object p1
            """,
        )

        trackMetadataMethod.apply {
            val build = indexOfFirstInstructionOrThrow {
                opcode == Opcode.INVOKE_VIRTUAL && methodReference?.let {
                    it.definingClass == "Landroid/support/v4/media/MediaMetadataCompat\$Builder;" &&
                        it.returnType == "Landroid/support/v4/media/MediaMetadataCompat;"
                } == true
            }
            val builder = getInstruction<FiveRegisterInstruction>(build).registerC
            addInstructions(
                build,
                "invoke-static { v$builder }, Lcom/risound/extension/audio/player/NotificationArtwork;->style(Ljava/lang/Object;)V",
            )
            // Covers are kept first, before p1 is overwritten later in the method. p0 is the lambda instance itself,
            // which holds the captured decoded bitmap in current builds; p1 is the method's argument.
            addInstructions(
                0,
                """
                    invoke-static { p0 }, Lcom/risound/extension/audio/player/NotificationArtwork;->remember(Ljava/lang/Object;)V
                    invoke-static { p1 }, Lcom/risound/extension/audio/player/NotificationArtwork;->remember(Ljava/lang/Object;)V
                """,
            )
        }
    }
}
