package app.risound.patches.soundcloud.local

import app.revanced.patcher.definingClass
import app.revanced.patcher.extensions.addInstructions
import app.revanced.patcher.extensions.getInstruction
import app.revanced.patcher.extensions.methodReference
import app.revanced.patcher.extensions.fieldReference
import app.revanced.patcher.firstClassDef
import app.revanced.patcher.gettingFirstMethodDeclaratively
import app.revanced.patcher.instructions
import app.revanced.patcher.method
import app.revanced.patcher.name
import app.revanced.patcher.returnType
import app.revanced.patcher.patch.BytecodePatchContext
import app.revanced.patcher.patch.bytecodePatch
import app.revanced.patcher.patch.resourcePatch
import app.risound.patches.soundcloud.misc.hooks.GuardExit
import app.risound.patches.soundcloud.misc.hooks.insertGuard
import app.risound.patches.soundcloud.misc.hooks.wrapEveryReturn
import app.risound.patches.soundcloud.misc.resources.ensureValuesFile
import app.risound.util.getNode
import app.risound.util.indexOfFirstInstructionOrThrow
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction

private const val EXTENSION_CLASS_DESCRIPTOR =
    "Lcom/risound/extension/download/local/ui/TrackCellMarks;"

private const val QUALITY_MARKS = "Lcom/risound/extension/download/local/library/QualityMarks;"

private const val CELL_ICON_DESCRIPTOR = "Lcom/soundcloud/android/ui/components/compose/listviews/CellIcon;"

/** Composes a track cell of the playlist screen. */
private val BytecodePatchContext.playlistTrackCellMethod by gettingFirstMethodDeclaratively {
    name("a")
    definingClass("Lcom/soundcloud/android/playlist/view/renderers/PlaylistTrackItemRenderer\$PlaylistTrackItemViewHolder;")
}

/** The icon buttons at the end of a playlist track cell: "add" for suggestions, otherwise "more". */
private val BytecodePatchContext.playlistTrackCellEndMethod by gettingFirstMethodDeclaratively {
    name("invoke")
    definingClass("Lcom/soundcloud/android/playlist/view/renderers/e;")
}

/** The tap actions of a playlist track cell: 0 plays the track. */
private val BytecodePatchContext.playlistTrackCellTapMethod by gettingFirstMethodDeclaratively {
    name("invoke")
    definingClass("Lcom/soundcloud/android/playlist/view/renderers/c;")
}

/**
 * Builds the line under the title of a track in the lists: plays, length and the like.
 * Found by its first parameter (the track item) and the offline state it reads: the obfuscated
 * name changes per release (in 2026.12.04 it is "g"; "e" there is an unrelated overload whose
 * first parameter is an int, and patching it breaks verification).
 */
private val BytecodePatchContext.trackLineMethod by gettingFirstMethodDeclaratively {
    definingClass("Lcom/soundcloud/android/uievo/statemappers/MetaLabelsKt;")
    returnType("Lcom/soundcloud/android/ui/components/labels/MetaLabel\$ViewState;")
    instructions(
        method { name == "getOfflineState" && definingClass.endsWith("/TrackItem;") },
    )
}

private val importedTrackStringPatch = resourcePatch {
    apply {
        mapOf("values" to "Imported track", "values-ru" to "Импортированный трек").forEach { (folder, text) ->
            val path = "res/$folder/strings.xml"
            ensureValuesFile(path)
            document(path).use { document ->
                document.getNode("resources").appendChild(
                    document.createElement("string").apply {
                        setAttribute("name", "risound_imported_track")
                        textContent = text
                    },
                )
            }
        }
    }
}

/**
 * Track cells of the playlist screen: a note icon next to "more" for imported tracks, greyed-out cells for
 * tracks deleted on SoundCloud. In every list, the quality of an imported track under its title.
 * Part of "Local music".
 */
internal val trackCellMarksPatch = bytecodePatch {
    dependsOn(importedTrackStringPatch)

    apply {
        // The registers of this method are above v15; the mark goes in at each of its many returns.
        trackLineMethod.apply {
            addInstructions(0, "invoke-static/range { p0 .. p0 }, $QUALITY_MARKS->onLineStart(Ljava/lang/Object;)V")
            wrapEveryReturn(
                Opcode.RETURN_OBJECT,
                "$QUALITY_MARKS->withMark(Ljava/lang/Object;)Ljava/lang/Object;",
                castTo = "Lcom/soundcloud/android/ui/components/labels/MetaLabel\$ViewState;",
                useRange = true,
            )
        }

        // The icon is a new value of the CellIcon enum, created by the extension.
        firstClassDef(CELL_ICON_DESCRIPTOR).methods.first { it.name == "<init>" }.apply {
            accessFlags = (accessFlags and AccessFlags.PRIVATE.value.inv()) or AccessFlags.PUBLIC.value
        }

        playlistTrackCellEndMethod.apply {
            val overflowIndex = indexOfFirstInstructionOrThrow {
                opcode == Opcode.SGET_OBJECT && fieldReference?.let {
                    it.definingClass == CELL_ICON_DESCRIPTOR && it.name == "d"
                } == true
            }
            // At this point the row scope is in v0 and the composer in v4; v1 is set right after.
            addInstructions(
                overflowIndex,
                """
                    iget-object v1, p0, Lcom/soundcloud/android/playlist/view/renderers/e;->d:Lcom/soundcloud/android/foundation/domain/tracks/TrackItem;
                    invoke-static { v0, v1, v4 }, $EXTENSION_CLASS_DESCRIPTOR->addImportedIcon(Ljava/lang/Object;Ljava/lang/Object;Landroidx/compose/runtime/Composer;)V
                """,
            )
        }

        playlistTrackCellMethod.apply {
            val modifierCallIndex = indexOfFirstInstructionOrThrow {
                opcode == Opcode.INVOKE_STATIC &&
                    methodReference?.definingClass?.endsWith("/UnavailableTrackImpressionModifierKt;") == true
            }
            val trackItemRegister = getInstruction<FiveRegisterInstruction>(modifierCallIndex).registerD
            val modifierRegister = getInstruction<OneRegisterInstruction>(modifierCallIndex + 1).registerA
            addInstructions(
                modifierCallIndex + 2,
                """
                    invoke-static { v$modifierRegister, v$trackItemRegister }, $EXTENSION_CLASS_DESCRIPTOR->cellModifier(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
                    move-result-object v$modifierRegister
                    check-cast v$modifierRegister, Landroidx/compose/ui/Modifier;
                """,
            )
        }

        playlistTrackCellTapMethod.insertGuard(
            "invoke-static { p0 }, $EXTENSION_CLASS_DESCRIPTOR->onTap(Ljava/lang/Object;)Z",
            GuardExit.ReturnUnit,
        )
    }
}
