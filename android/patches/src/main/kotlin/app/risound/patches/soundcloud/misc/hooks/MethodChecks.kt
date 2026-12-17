package app.risound.patches.soundcloud.misc.hooks

import app.risound.util.indexOfFirstInstructionOrThrow
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.Instruction

/** Fails the patch when the method has no instruction that matches [filter]; the method is not changed. */
internal fun Method.requireInstruction(filter: Instruction.() -> Boolean) {
    indexOfFirstInstructionOrThrow(0, filter)
}
