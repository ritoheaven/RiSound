package app.risound.patches.soundcloud.download

import app.risound.patches.soundcloud.misc.settings.settingsPatch
import app.risound.util.indexOfFirstInstructionReversedOrThrow
import app.revanced.com.android.tools.smali.dexlib2.mutable.MutableMethod
import app.revanced.patcher.definingClass
import app.revanced.patcher.extensions.ExternalLabel
import app.revanced.patcher.extensions.addInstructions
import app.revanced.patcher.extensions.addInstructionsWithLabels
import app.revanced.patcher.extensions.getInstruction
import app.revanced.patcher.gettingFirstMethodDeclaratively
import app.revanced.patcher.name
import app.revanced.patcher.parameterTypes
import app.revanced.patcher.patch.BytecodePatchContext
import app.revanced.patcher.patch.bytecodePatch
import app.revanced.patcher.returnType
import com.android.tools.smali.dexlib2.Opcode

private const val EXTENSION_CLASS_DESCRIPTOR =
    "Lcom/risound/extension/download/download/DownloadButtons;"

/** Every screen change of SoundCloud goes through this method, the subscription offer of a download button too. */
private val BytecodePatchContext.navigateMethod by gettingFirstMethodDeclaratively {
    definingClass("Lcom/soundcloud/android/navigation/Navigator;")
    returnType("V")
    parameterTypes("Lcom/soundcloud/android/foundation/navigation/NavigationTarget;")
}

/** The "Download" item of the track menu; its last parameter shows the Go or Go+ badge. */
private val BytecodePatchContext.selectiveDownloadItemConstructor: MutableMethod?
    get() = classes.asSequence()
        .flatMap { it.methods.asSequence() }
        .filterIsInstance<MutableMethod>()
        .firstOrNull { method ->
            method.definingClass == "Lcom/soundcloud/android/features/bottomsheet/track/TrackMenuItem\$SelectiveDownload;" &&
                method.name == "<init>"
        }

/** SoundCloud's plan features; the extension asks it whether the user's subscription includes downloads. */
private val BytecodePatchContext.featureOperationsConstructor by gettingFirstMethodDeclaratively {
    definingClass("Lcom/soundcloud/android/configuration/features/DefaultFeatureOperations;")
    name("<init>")
}

/**
 * SoundCloud download buttons: "Download" in the menus of tracks, playlists and albums, on the track page and in
 * "Your likes" download with RiSound instead of opening the subscription offer. Part of "Download tracks", not shown
 * on its own.
 */
internal val downloadButtonsPatch = bytecodePatch {
    dependsOn(settingsPatch)

    apply {
        navigateMethod.addInstructionsWithLabels(
            0,
            """
                invoke-static { p1 }, $EXTENSION_CLASS_DESCRIPTOR->interceptNavigation(Ljava/lang/Object;)Z
                move-result v0
                if-eqz v0, :navigate
                return-void
            """,
            ExternalLabel("navigate", navigateMethod.getInstruction(0)),
        )

        featureOperationsConstructor.apply {
            addInstructions(
                indexOfFirstInstructionReversedOrThrow(Opcode.RETURN_VOID),
                "invoke-static { p0 }, $EXTENSION_CLASS_DESCRIPTOR->setFeatureOperations(Ljava/lang/Object;)V",
            )
        }

        // Only parameters are changed before the super constructor call, which the verifier allows.
        selectiveDownloadItemConstructor?.apply {
            val lastParamIndex = parameterTypes.size
            addInstructions(
                0,
                """
                    invoke-static { p$lastParamIndex }, $EXTENSION_CLASS_DESCRIPTOR->showPlanBadge(Z)Z
                    move-result p$lastParamIndex
                """,
            )
        }
    }
}
