package app.risound.patches.soundcloud.player

import app.risound.patches.soundcloud.misc.SOUNDCLOUD_VERSION
import app.revanced.patcher.definingClass
import app.revanced.patcher.extensions.addInstructions
import app.revanced.patcher.gettingFirstMethodDeclaratively
import app.revanced.patcher.name
import app.revanced.patcher.parameterTypes
import app.revanced.patcher.patch.BytecodePatchContext
import app.revanced.patcher.patch.bytecodePatch

/**
 * Builds the content:// address of a cover for the notification and Android Auto from an image URL and a package
 * name: the authority is "<package>.imageProvider". Both callers pass the literal "com.soundcloud.android".
 */
private val BytecodePatchContext.imageProviderUriMethod by gettingFirstMethodDeclaratively {
    name("c")
    definingClass("Lcom/soundcloud/android/image/url/uri/UriToUrlMapperKt;")
    parameterTypes("Ljava/lang/String;", "Ljava/lang/String;")
}

/**
 * Ensures SoundCloud's imageProvider authority matches RiSound's actual package name, allowing
 * Android's native MediaStyle notification and Android Auto to load full-resolution artwork without errors.
 */
val notificationArtworkPatch = bytecodePatch {
    compatibleWith("com.soundcloud.android"(SOUNDCLOUD_VERSION, "2026.12.04-release"))

    apply {
        imageProviderUriMethod.addInstructions(
            0,
            """
                invoke-static { p1 }, Lcom/risound/extension/audio/player/NotificationArtwork;->imageProviderPackage(Ljava/lang/String;)Ljava/lang/String;
                move-result-object p1
            """,
        )
    }
}
