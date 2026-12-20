package app.risound.patches.soundcloud.player

import app.risound.patches.soundcloud.misc.manifest.addApplicationComponent
import app.risound.patches.soundcloud.misc.manifest.appendElement
import app.risound.patches.soundcloud.misc.manifest.insertBeforeApplication
import app.revanced.patcher.patch.resourcePatch

/**
 * vivo control centre player: The music player of vivo phones (com.vivo.musicwidgetmix) shows only the apps of its
 * own list. RiSound gives a command for a computer that grants it WRITE_SECURE_SETTINGS and wakes the receiver, which
 * adds RiSound to that list. Part of the "RiSound" patch, not shown on its own.
 */
val vivoMusicCardPatch = resourcePatch {
    apply {
        document("AndroidManifest.xml").use { document ->
            // Only adb can grant it; without it RiSound only reads the list.
            document.insertBeforeApplication(
                document.createElement("uses-permission").apply {
                    setAttribute("android:name", "android.permission.WRITE_SECURE_SETTINGS")
                },
            )
            // Lets RiSound see whether the vivo player is on the phone.
            document.appendElement("manifest", "queries").appendChild(
                document.createElement("package").apply {
                    setAttribute("android:name", "com.vivo.musicwidgetmix")
                },
            )
            // Only a sender holding WRITE_SECURE_SETTINGS itself (the adb shell) may wake it.
            document.addApplicationComponent(
                "receiver",
                "android:name" to "com.risound.extension.audio.player.VivoMusicCardReceiver",
                "android:exported" to "true",
                "android:permission" to "android.permission.WRITE_SECURE_SETTINGS",
            )
        }
    }
}
