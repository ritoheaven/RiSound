package app.risound.patches.soundcloud.widget

import app.risound.patches.soundcloud.misc.SOUNDCLOUD_PACKAGE
import app.risound.patches.soundcloud.misc.SOUNDCLOUD_VERSION
import app.risound.patches.soundcloud.misc.manifest.addApplicationComponent
import app.risound.patches.soundcloud.misc.manifest.insertBeforeApplication
import app.risound.patches.soundcloud.misc.resources.ensureValuesFile
import app.risound.util.ResourceGroup
import app.risound.util.asSequence
import app.risound.util.copyResources
import app.risound.util.getNode
import app.revanced.patcher.definingClass
import app.revanced.patcher.extensions.addInstruction
import app.revanced.patcher.gettingFirstMethodDeclaratively
import app.revanced.patcher.name
import app.revanced.patcher.parameterTypes
import app.revanced.patcher.patch.BytecodePatchContext
import app.revanced.patcher.patch.bytecodePatch
import app.revanced.patcher.patch.resourcePatch
import app.revanced.patcher.returnType

private const val EXTENSION_CLASS = "com.risound.extension.widgets.widget.SquarePlayerWidget"
private const val EXTENSION_CLASS_DESCRIPTOR = "Lcom/risound/extension/widgets/widget/SquarePlayerWidget;"

/** Hands SoundCloud's player widget to the home screen: every update of the widget goes through it. */
private val BytecodePatchContext.pushPlayerWidgetMethod by gettingFirstMethodDeclaratively {
    definingClass("Lcom/soundcloud/android/playback/widget/PlayerWidgetPresenter;")
    name("b")
    returnType("V")
    parameterTypes("Landroid/widget/RemoteViews;")
}

private val squarePlayerWidgetResourcePatch = resourcePatch {
    apply {
        copyResources(
            "soundcloud/widget",
            ResourceGroup("layout", "risound_widget_square.xml", "risound_widget_square_empty.xml"),
            ResourceGroup(
                "drawable",
                "risound_widget_square_background.xml",
                "risound_widget_square_scrim.xml",
                "risound_widget_square_round.xml",
                "risound_widget_pill_circle.xml",
                "risound_widget_badge_circle.xml",
                "widget_button_ripple.xml",
                "risound_widget_shuffle.xml",
                "risound_widget_repeat.xml",
                "risound_widget_play.xml",
                "risound_widget_pause.xml",
                "risound_widget_prev.xml",
                "risound_widget_next.xml",
                "risound_widget_heart.xml",
                "risound_widget_heart_active.xml",
                "risound_widget_dislike.xml",
            ),
            ResourceGroup("xml", "risound_widget_square_info.xml"),
        )
        mapOf("values" to "Not for me", "values-ru" to "Не нравится").forEach { (folder, text) ->
            val path = "res/$folder/strings.xml"
            ensureValuesFile(path)
            document(path).use { document ->
                document.getNode("resources").appendChild(
                    document.createElement("string").apply {
                        setAttribute("name", "risound_widget_dislike")
                        textContent = text
                    },
                )
            }
        }

        document("AndroidManifest.xml").use { document ->
            val hasVibrate = document.getElementsByTagName("uses-permission").asSequence()
                .map { it as org.w3c.dom.Element }
                .any { it.getAttribute("android:name") == "android.permission.VIBRATE" }
            if (!hasVibrate) {
                document.insertBeforeApplication(
                    document.createElement("uses-permission").apply {
                        setAttribute("android:name", "android.permission.VIBRATE")
                    },
                )
            }

            val receiver = document.addApplicationComponent(
                "receiver",
                "android:name" to EXTENSION_CLASS,
                // Not exported: the system still delivers the widget update, and only this app sends the clicks.
                "android:exported" to "false",
                // The name in the launcher's widget list: the same in Russian and English.
                "android:label" to "RiSound 2×2",
            )
            // Only the system update: the widget's own actions are not in the filter. Its clicks are explicit
            // intents to this receiver (setClass + PendingIntent.getBroadcast), sent as this app, and the system
            // sends the update to the component: with exported=false no other app can send anything to it.
            val filter = document.createElement("intent-filter")
            filter.appendChild(document.createElement("action").apply {
                setAttribute("android:name", "android.appwidget.action.APPWIDGET_UPDATE")
            })
            receiver.appendChild(filter)
            receiver.appendChild(document.createElement("meta-data").apply {
                setAttribute("android:name", "android.appwidget.provider")
                setAttribute("android:resource", "@xml/risound_widget_square_info")
            })
        }
    }
}

/**
 * Square player widget: A 2 x 2 player widget on the home screen, the cover with the track, the buttons and the heart
 * over it, filled by SoundCloud's own widget builder. Part of the "RiSound" patch, not shown on its own.
 */
val squarePlayerWidgetPatch = bytecodePatch {
    dependsOn(squarePlayerWidgetResourcePatch)

    compatibleWith(SOUNDCLOUD_PACKAGE(SOUNDCLOUD_VERSION, SOUNDCLOUD_VERSION))

    apply {
        pushPlayerWidgetMethod.addInstruction(
            0,
            "invoke-static { p0, p1 }, $EXTENSION_CLASS_DESCRIPTOR->onPlayerWidget(Ljava/lang/Object;Landroid/widget/RemoteViews;)V",
        )
    }
}
