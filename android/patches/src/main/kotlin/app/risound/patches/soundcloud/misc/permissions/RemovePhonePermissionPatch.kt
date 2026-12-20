package app.risound.patches.soundcloud.misc.permissions

import app.revanced.patcher.patch.resourcePatch
import app.risound.patches.soundcloud.misc.SOUNDCLOUD_PACKAGE
import app.risound.util.asSequence
import org.w3c.dom.Element

/**
 * Remove phone permission: SoundCloud asks for "Phone" to pause music during calls, which audio focus already does.
 * Part of the "RiSound" patch, not shown on its own.
 */
val removePhonePermissionPatch = resourcePatch {
    compatibleWith(SOUNDCLOUD_PACKAGE)

    apply {
        document("AndroidManifest.xml").use { document ->
            document.getElementsByTagName("uses-permission").asSequence()
                .map { it as Element }
                .filter { it.getAttribute("android:name") == "android.permission.READ_PHONE_STATE" }
                .toList()
                .forEach { it.parentNode.removeChild(it) }
        }
    }
}
