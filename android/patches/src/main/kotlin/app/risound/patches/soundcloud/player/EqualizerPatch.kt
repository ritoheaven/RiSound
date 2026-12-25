package app.risound.patches.soundcloud.player

import app.revanced.com.android.tools.smali.dexlib2.mutable.MutableMethod
import app.risound.patches.soundcloud.misc.SOUNDCLOUD_PACKAGE
import app.risound.patches.soundcloud.misc.SOUNDCLOUD_VERSION
import app.revanced.patcher.definingClass
import app.revanced.patcher.extensions.addInstruction
import app.revanced.patcher.extensions.addInstructions
import app.revanced.patcher.gettingFirstMethodDeclaratively
import app.revanced.patcher.name
import app.revanced.patcher.parameterTypes
import app.revanced.patcher.patch.BytecodePatchContext
import app.revanced.patcher.patch.PatchException
import app.revanced.patcher.extensions.getInstruction
import app.revanced.patcher.extensions.methodReference
import app.revanced.patcher.patch.bytecodePatch
import app.risound.patches.soundcloud.misc.settings.settingsPatch
import app.risound.util.indexOfFirstInstructionOrThrow
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction

private const val EXTENSION_CLASS_DESCRIPTOR =
    "Lcom/risound/extension/audio/player/AudioEqualizer;"

private const val SOFT_EQUALIZER = "Lcom/risound/extension/audio/player/SoftEqualizer;"

/**
 * The runnable of ExoPlayerImpl that asks Android for an audio session in the background.
 * Located dynamically to avoid brittle obfuscated class names.
 */
private val BytecodePatchContext.generateAudioSessionMethod: MutableMethod?
    get() = classes.asSequence()
        .filter { it.type.startsWith("Landroidx/media3/exoplayer/") }
        .flatMap { it.methods.asSequence() }
        .filterIsInstance<MutableMethod>()
        .firstOrNull { method ->
            method.name == "run" &&
                method.implementation?.instructions?.any { instruction ->
                    instruction.opcode == Opcode.INVOKE_VIRTUAL &&
                        (instruction as? com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction)
                            ?.reference?.toString()?.endsWith("->generateAudioSessionId()I") == true
                } == true
        }

/** The chain of audio processors of the player's audio sink: the equalizer is put into it. */
private val BytecodePatchContext.audioProcessorChainMethod by gettingFirstMethodDeclaratively {
    definingClass("Landroidx/media3/exoplayer/audio/DefaultAudioSink\$DefaultAudioProcessorChain;")
    name("<init>")
    parameterTypes("[Landroidx/media3/common/audio/AudioProcessor;")
}

/** Equalizer: shapes the player's sound in its own audio chain. Part of the "RiSound" patch, not shown on its own. */
val equalizerPatch = bytecodePatch {
    dependsOn(settingsPatch)

    compatibleWith(SOUNDCLOUD_PACKAGE(SOUNDCLOUD_VERSION, SOUNDCLOUD_VERSION))

    apply {
        // The equalizer, the preamp, the bass boost and the reverb run in the player's own audio chain, in software, so
        // they work where the phone has no audio effects (HyperOS). The processor goes first in the chain.
        audioProcessorChainMethod.addInstructions(
            0,
            """
                invoke-static { p1 }, $SOFT_EQUALIZER->withProcessor([Landroidx/media3/common/audio/AudioProcessor;)[Landroidx/media3/common/audio/AudioProcessor;
                move-result-object p1
            """,
        )
        generateAudioSessionMethod?.apply {
            val generateIndex = indexOfFirstInstructionOrThrow {
                opcode == Opcode.INVOKE_VIRTUAL && methodReference?.name == "generateAudioSessionId"
            }
            // The answer of the call is in the move-result right after it, and invoke-static (35c) takes v0..v15.
            if (getInstruction(generateIndex + 1).opcode != Opcode.MOVE_RESULT) {
                throw PatchException("AudioManager.generateAudioSessionId: no move-result after the call")
            }
            val sessionRegister = getInstruction<OneRegisterInstruction>(generateIndex + 1).registerA
            if (sessionRegister > 15) {
                throw PatchException("AudioManager.generateAudioSessionId: the session register v$sessionRegister is above v15")
            }
            addInstruction(
                generateIndex + 2,
                "invoke-static { v$sessionRegister }, $EXTENSION_CLASS_DESCRIPTOR->onAudioSession(I)V",
            )
        }
    }
}
