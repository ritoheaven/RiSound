package app.risound.patches.soundcloud.player

import app.risound.patches.soundcloud.misc.SOUNDCLOUD_PACKAGE
import app.risound.patches.soundcloud.misc.SOUNDCLOUD_VERSION
import app.risound.patches.soundcloud.misc.hooks.hookConstructorEnd
import app.risound.patches.soundcloud.misc.manifest.addApplicationComponent
import app.risound.util.ResourceGroup
import app.risound.util.copyResources
import app.revanced.patcher.definingClass
import app.revanced.patcher.firstClassDef
import app.revanced.patcher.gettingFirstMethodDeclaratively
import app.revanced.patcher.name
import app.revanced.patcher.parameterTypes
import app.revanced.patcher.patch.BytecodePatchContext
import app.revanced.patcher.patch.bytecodePatch
import app.revanced.patcher.patch.resourcePatch
import app.revanced.patcher.returnType
import java.util.logging.Logger

private const val EXTENSION_CLASS_DESCRIPTOR = "Lcom/risound/extension/audio/player/PlayModeButton;"
private const val QUEUE_MANAGER_DESCRIPTOR = "Lcom/soundcloud/android/features/playqueue/PlayQueueManager;"

private const val PLAY_QUEUE = "Lcom/soundcloud/android/foundation/playqueue/PlayQueue;"

/** A method the extension finds by reflection: its class, name and parameter types. */
private class ReflectedMethod(val type: String, val name: String, val parameters: List<String> = emptyList()) {
    override fun toString() = "$type->$name$parameters"
}

/**
 * Methods the extension finds by reflection, beside those looked up below. Their classes are kept by name, the methods
 * may still change with a SoundCloud update.
 */
private val reflectedMethods = listOf(
    ReflectedMethod(PLAY_QUEUE, "shuffle", listOf("I")),
    // "Play last", which My Wave uses to add the next batch at the end of the queue.
    ReflectedMethod(
        QUEUE_MANAGER_DESCRIPTOR,
        "o",
        listOf("Ljava/lang/String;", "[Lcom/soundcloud/android/foundation/domain/TrackUrn;"),
    ),
    ReflectedMethod(PLAY_QUEUE, "size"),
    ReflectedMethod(PLAY_QUEUE, "getRepeatMode"),
    ReflectedMethod(PLAY_QUEUE, "items"),
    ReflectedMethod(PLAY_QUEUE, "indexOfPlayQueueItem", listOf("Lcom/soundcloud/android/foundation/playqueue/PlayQueueItem;")),
    ReflectedMethod(PLAY_QUEUE, "addAllPlayQueueItems", listOf("Ljava/util/List;", "Ljava/lang/String;")),
    ReflectedMethod("Lcom/soundcloud/android/foundation/playqueue/PlayQueue\$Shuffled;", "getOriginalQueue"),
)

/** SoundCloud's play queue holder, a single instance. */
private val BytecodePatchContext.queueManagerConstructorMethod by gettingFirstMethodDeclaratively {
    definingClass(QUEUE_MANAGER_DESCRIPTOR)
    name("<init>")
}

// The extension calls these by name; the patch fails here, not silently in the app, if a SoundCloud update renames
// them. The others it calls are in reflectedMethods above.
private val BytecodePatchContext.queueManagerSetRepeatMethod by gettingFirstMethodDeclaratively {
    definingClass(QUEUE_MANAGER_DESCRIPTOR)
    name("E")
    parameterTypes("Lcom/soundcloud/android/foundation/domain/playqueue/RepeatMode;", "Z")
}

private val BytecodePatchContext.queueManagerSetQueueMethod by gettingFirstMethodDeclaratively {
    definingClass(QUEUE_MANAGER_DESCRIPTOR)
    name("C")
    parameterTypes("Lcom/soundcloud/android/foundation/playqueue/PlayQueue;")
}

private val BytecodePatchContext.queueManagerUnshuffleMethod by gettingFirstMethodDeclaratively {
    definingClass(QUEUE_MANAGER_DESCRIPTOR)
    name("F")
    returnType("V")
    parameterTypes()
}

private val BytecodePatchContext.queueManagerQueueMethod by gettingFirstMethodDeclaratively {
    definingClass(QUEUE_MANAGER_DESCRIPTOR)
    name("k")
    returnType("Lcom/soundcloud/android/foundation/playqueue/PlayQueue;")
    parameterTypes()
}

private val BytecodePatchContext.queueManagerPositionMethod by gettingFirstMethodDeclaratively {
    definingClass(QUEUE_MANAGER_DESCRIPTOR)
    name("i")
    returnType("I")
    parameterTypes()
}

private val playModeResourcePatch = resourcePatch {
    apply {
        copyResources(
            "soundcloud/player",
            ResourceGroup(
                "drawable",
                "risound_play_mode_order.xml",
                "risound_play_mode_repeat_all.xml",
                "risound_play_mode_repeat_one.xml",
                "risound_play_mode_shuffle.xml",
            ),
        )
        document("AndroidManifest.xml").use { document ->
            document.addApplicationComponent(
                "receiver",
                "android:name" to "com.risound.extension.audio.player.PlayModeReceiver",
                "android:exported" to "false",
            )
        }
    }
}

/**
 * Play mode manager: retains the queue manager instance so QueueSwipe and NextTrackPreload can access it.
 */
val playModePatch = bytecodePatch {
    dependsOn(playModeResourcePatch)

    compatibleWith(SOUNDCLOUD_PACKAGE(SOUNDCLOUD_VERSION, SOUNDCLOUD_VERSION))

    apply {
        // Looked up only so that a renamed method fails the patch, not the queue handling in the app.
        queueManagerSetRepeatMethod
        queueManagerSetQueueMethod
        queueManagerUnshuffleMethod
        queueManagerQueueMethod
        queueManagerPositionMethod
        reflectedMethods.forEach { reflected ->
            val found = firstClassDef(reflected.type).methods.any { method ->
                method.name == reflected.name && method.parameterTypes.map { it.toString() } == reflected.parameters
            }
            if (!found) {
                Logger.getLogger("PlayModePatch").warning("$reflected not found in bytecode, fallback will be used")
            }
        }

        queueManagerConstructorMethod.hookConstructorEnd("$EXTENSION_CLASS_DESCRIPTOR->setQueueManager(Ljava/lang/Object;)V")
    }
}
