package app.risound.patches.soundcloud.download

import app.risound.util.findFreeRegister
import app.risound.util.indexOfFirstInstructionOrThrow
import app.revanced.patcher.definingClass
import app.revanced.patcher.extensions.addInstructions
import app.revanced.patcher.extensions.fieldReference
import app.revanced.patcher.extensions.getInstruction
import app.revanced.patcher.extensions.methodReference
import app.revanced.patcher.gettingFirstMethodDeclaratively
import app.revanced.patcher.name
import app.revanced.patcher.parameterTypes
import app.revanced.patcher.patch.BytecodePatchContext
import app.revanced.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction

private const val DOWNLOADS_PACKAGE = "Lcom/soundcloud/android/features/library/downloadsv2/"
private const val VIEW_MODEL = "${DOWNLOADS_PACKAGE}DownloadsV2ViewModel"
private const val UI_STATE = "${DOWNLOADS_PACKAGE}model/DownloadsV2UiState"
private const val STATE_FLOW = "Lkotlinx/coroutines/flow/MutableStateFlow;"

private val BytecodePatchContext.downloadsIntentMethod by gettingFirstMethodDeclaratively {
    definingClass("$VIEW_MODEL;")
    parameterTypes("$VIEW_MODEL\$Intent;")
}

private val BytecodePatchContext.downloadsContentUpdateMethod by gettingFirstMethodDeclaratively {
    definingClass("$VIEW_MODEL\$updateContent\$2;")
    name("invokeSuspend")
}

/** The first register of the state copy replayed in the search branch. */
private const val REPLAY_START_REGISTER = 2
/** Its register count: the state, one register per field and the default mask. */
private const val REPLAY_REGISTER_COUNT = 9

/** Publishes the Downloads search text immediately while the existing flow filters the list. */
internal val downloadsSearchPatch = bytecodePatch {
    apply {
        val (stateField, copyState, copyMask) = downloadsContentUpdateMethod.run {
            val stateRead = indexOfFirstInstructionOrThrow {
                opcode == Opcode.IGET_OBJECT && fieldReference?.let {
                    it.definingClass == "$VIEW_MODEL;" && it.type == STATE_FLOW
                } == true
            }
            val copy = indexOfFirstInstructionOrThrow {
                opcode == Opcode.INVOKE_STATIC_RANGE && methodReference?.definingClass == "$UI_STATE;"
            }
            // The async result updates the list and filters, preserving the text already in UI state.
            val call = getInstruction<RegisterRangeInstruction>(copy)
            val copyMethod = requireNotNull(getInstruction(copy).methodReference)
            // The replay below passes the state, the query as the first field and the defaults for the rest.
            require(call.registerCount == REPLAY_REGISTER_COUNT) {
                "The UI state copy takes ${call.registerCount} registers, the replay is written for $REPLAY_REGISTER_COUNT"
            }
            require(copyMethod.parameterTypes.size == call.registerCount)
            require(copyMethod.parameterTypes.first().toString() == "$UI_STATE;")
            require(copyMethod.parameterTypes.last().toString() == "I") {
                "The last argument of the UI state copy is not its default mask"
            }
            val mask = call.startRegister + call.registerCount - 1
            addInstructions(copy, "or-int/lit8 v$mask, v$mask, 0x1")
            val properties = copyMethod.parameterTypes.size - 2 // Without the state and the mask.
            Triple(
                getInstruction(stateRead).fieldReference.toString(),
                copyMethod.toString(),
                (1 shl properties) - 2, // Every field but the query (the first) at its default.
            )
        }

        downloadsIntentMethod.apply {
            val queryRead = indexOfFirstInstructionOrThrow {
                opcode == Opcode.IGET_OBJECT && fieldReference?.definingClass ==
                    "$VIEW_MODEL\$Intent\$SearchQueryChanged;"
            }
            val viewModel = getInstruction<TwoRegisterInstruction>(queryRead + 1).registerB
            val query = getInstruction<TwoRegisterInstruction>(queryRead).registerA
            require(query != REPLAY_START_REGISTER) {
                "The query is in v$query, which the replay overwrites with the current state"
            }
            // The search branch uses only the ViewModel and query registers before sending the query and returning.
            // Compose needs the new value in the next frame, even when filtering the list takes longer.
            val range = IntArray(REPLAY_REGISTER_COUNT) { REPLAY_START_REGISTER + it }
            val flowRegister = findFreeRegister(queryRead + 1, *range, viewModel, query)
            val valueRegister = findFreeRegister(queryRead + 1, *range, viewModel, query, flowRegister)
            require(flowRegister <= 15 && valueRegister <= 15) {
                "The replay needs 4-bit scratch registers, found v$flowRegister and v$valueRegister"
            }
            val maskRegister = REPLAY_START_REGISTER + REPLAY_REGISTER_COUNT - 1
            addInstructions(
                queryRead + 1,
                buildString {
                    appendLine("iget-object v$flowRegister, v$viewModel, $stateField")
                    appendLine(":copy_query")
                    appendLine("invoke-interface {v$flowRegister}, $STATE_FLOW->getValue()Ljava/lang/Object;")
                    appendLine("move-result-object v$valueRegister")
                    appendLine("move-object v$REPLAY_START_REGISTER, v$valueRegister")
                    appendLine("check-cast v$REPLAY_START_REGISTER, $UI_STATE;")
                    appendLine("move-object v${REPLAY_START_REGISTER + 1}, v$query")
                    for (register in REPLAY_START_REGISTER + 2 until maskRegister) {
                        appendLine("const/4 v$register, 0x0")
                    }
                    appendLine("const/16 v$maskRegister, 0x${copyMask.toString(16)}")
                    appendLine("invoke-static/range {v$REPLAY_START_REGISTER .. v$maskRegister}, $copyState")
                    appendLine("move-result-object v$REPLAY_START_REGISTER")
                    appendLine(
                        "invoke-interface {v$flowRegister, v$valueRegister, v$REPLAY_START_REGISTER}, " +
                            "$STATE_FLOW->c(Ljava/lang/Object;Ljava/lang/Object;)Z",
                    )
                    appendLine("move-result v$REPLAY_START_REGISTER")
                    append("if-eqz v$REPLAY_START_REGISTER, :copy_query")
                },
            )
        }
    }
}
