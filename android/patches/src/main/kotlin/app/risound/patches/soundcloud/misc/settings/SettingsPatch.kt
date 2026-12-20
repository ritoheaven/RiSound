package app.risound.patches.soundcloud.misc.settings

import app.revanced.patcher.definingClass
import app.revanced.patcher.gettingFirstMethodDeclaratively
import app.revanced.patcher.name
import app.revanced.patcher.returnType
import app.revanced.patcher.extensions.addInstruction
import app.revanced.patcher.extensions.fieldReference
import app.revanced.patcher.extensions.getInstruction
import app.revanced.patcher.extensions.methodReference
import app.revanced.patcher.extensions.replaceInstruction
import app.revanced.patcher.patch.BytecodePatchContext
import app.revanced.patcher.patch.bytecodePatch
import app.revanced.patcher.patch.resourcePatch
import app.risound.patches.soundcloud.misc.SOUNDCLOUD_PACKAGE
import app.risound.patches.soundcloud.misc.SOUNDCLOUD_VERSION
import app.risound.patches.soundcloud.misc.applicationOnCreateMethod
import app.risound.patches.soundcloud.misc.extension.sharedExtensionPatch
import app.risound.patches.soundcloud.misc.hooks.GuardExit
import app.risound.patches.soundcloud.misc.hooks.insertGuard
import app.risound.patches.soundcloud.misc.manifest.addApplicationComponent
import app.risound.patches.soundcloud.misc.manifest.insertBeforeApplication
import app.risound.util.ResourceGroup
import app.risound.util.asSequence
import app.risound.util.copyResources
import app.risound.util.getNode
import app.risound.util.indexOfFirstInstructionOrThrow
import org.w3c.dom.Element
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction

private const val SETTINGS_ACTIVITY_CLASS =
    "com.risound.extension.ui.settings.ReVancedSettingsActivity"

private const val SETTINGS_ENTRY_CLASS_DESCRIPTOR =
    "Lcom/risound/extension/ui/settings/SettingsEntry;"

private const val LANGUAGE_CHOICE_CLASS_DESCRIPTOR =
    "Lcom/risound/extension/ui/settings/screens/LanguageChoice;"

/** SoundCloud opens a subscription offer from Downloads for accounts without offline settings. */
private val BytecodePatchContext.offlineSettingsOfferMethod by gettingFirstMethodDeclaratively {
    definingClass("Lcom/soundcloud/android/listeners/navigation/DefaultSettingsFragmentNavigator;")
    returnType("V")
    name("E")
}

private val settingsActivityPatch = resourcePatch {
    apply {
        document("AndroidManifest.xml").use { document ->
            document.addApplicationComponent(
                "activity",
                "android:name" to SETTINGS_ACTIVITY_CLASS,
                "android:exported" to "true",
                "android:theme" to "@style/SoundcloudAppTheme",
                "android:configChanges" to "orientation|screenSize|uiMode",
            )

            // Permissions used by the extension; avoid duplicates in the patched host manifest.
            val permissions = listOf(
                "android.permission.ACCESS_NETWORK_STATE",
                "android.permission.VIBRATE",
                "android.permission.POST_NOTIFICATIONS",
            )
            val manifest = document.getNode("manifest") as Element
            val declared = manifest
                .getElementsByTagName("uses-permission").asSequence()
                .map { (it as Element).getAttribute("android:name") }
                .toSet()
            permissions.filterNot(declared::contains).forEach { permission ->
                document.insertBeforeApplication(
                    document.createElement("uses-permission").apply {
                        setAttribute("android:name", permission)
                    },
                )
            }
        }
    }
}

/**
 * The pictures of the settings rows (a palette, a globe, a shield...): our own vector drawables, white, tinted by the
 * rows in code. A row falls back to a SoundCloud icon, or to none, when one of them is missing (SettingsIcons).
 */
private val settingsIconsResourcePatch = resourcePatch {
    apply {
        copyResources(
            "soundcloud/settings",
            ResourceGroup(
                "drawable",
                "risound_set_adult.xml", "risound_set_ads.xml", "risound_set_animation.xml", "risound_set_appearance.xml",
                "risound_set_appicon.xml", "risound_set_battery.xml", "risound_set_cache.xml", "risound_set_developer.xml",
                "risound_set_dns.xml", "risound_set_folder.xml", "risound_set_key.xml", "risound_set_language.xml",
                "risound_set_mix.xml", "risound_set_privacy.xml", "risound_set_reset.xml", "risound_set_storage.xml",
                "risound_set_update.xml", "risound_set_widget.xml",
            ),
        )
    }
}

private val updaterResourcePatch = resourcePatch {
    apply {
        copyResources(
            "soundcloud/updater",
            ResourceGroup("xml", "risound_file_paths.xml"),
        )
        document("AndroidManifest.xml").use { document ->
            val manifest = document.getNode("manifest") as Element
            val pkg = manifest.getAttribute("package")

            manifest.setAttribute("android:versionName", app.risound.patches.RiSoundVersion.VERSION_NAME)
            manifest.setAttribute("android:versionCode", (380000 + app.risound.patches.RiSoundVersion.VERSION_CODE).toString())

            // Allow requesting installation of APK packages for OTA updater
            document.insertBeforeApplication(
                document.createElement("uses-permission").apply {
                    setAttribute("android:name", "android.permission.REQUEST_INSTALL_PACKAGES")
                },
            )

            // Register FileProvider for secure APK installation. UpdateChecker asks for
            // "<package>.risound.fileprovider": unique next to the host's own "<package>.fileprovider".
            val provider = document.addApplicationComponent(
                "provider",
                "android:name" to "androidx.core.content.FileProvider",
                "android:authorities" to "$pkg.risound.fileprovider",
                "android:exported" to "false",
                "android:grantUriPermissions" to "true",
            )
            val meta = document.createElement("meta-data")
            meta.setAttribute("android:name", "android.support.FILE_PROVIDER_PATHS")
            meta.setAttribute("android:resource", "@xml/risound_file_paths")
            provider.appendChild(meta)
        }
    }
}

/** Settings: Adds a ReVanced menu to the SoundCloud settings, styled like the app. Part of the "RiSound" patch, not shown on its own. */
val settingsPatch = bytecodePatch {
    dependsOn(sharedExtensionPatch, settingsActivityPatch, settingsIconsResourcePatch, updaterResourcePatch)

    compatibleWith(SOUNDCLOUD_PACKAGE(SOUNDCLOUD_VERSION, SOUNDCLOUD_VERSION))

    apply {
        settingsScreenContentMethod.apply {
            // The string resource ids are read from the R class of the settings module, not inlined as literals.
            // The first row of the list is "Import my music" (settings_transfer_your_library_title).
            val firstRowStringIndex = indexOfFirstInstructionOrThrow {
                opcode == Opcode.SGET && fieldReference?.name == "settings_transfer_your_library_title"
            }

            // stringResource(id, composer, changed): the composer of the settings list is its second argument.
            val stringResourceIndex = indexOfFirstInstructionOrThrow(firstRowStringIndex) {
                opcode == Opcode.INVOKE_STATIC && methodReference?.name == "stringResource"
            }
            val composerRegister = getInstruction<FiveRegisterInstruction>(stringResourceIndex).registerD

            // Add the RiSound row at the top of the list, before "Import my music". It goes after the title's
            // move-result: a jump label sits on the sget above, and code inserted there would be jumped over.
            addInstruction(
                stringResourceIndex + 2,
                "invoke-static { v$composerRegister }, " +
                    "$SETTINGS_ENTRY_CLASS_DESCRIPTOR->addEntry(Landroidx/compose/runtime/Composer;)V",
            )
        }

        // "Language" on SoundCloud's "Basic settings": the system's page of app languages for the original app's package
        // (nothing on a phone without it, the wrong app's languages with it) is replaced by RiSound's own choice.
        languageRowClickMethod.apply {
            val start = indexOfFirstInstructionOrThrow {
                opcode == Opcode.INVOKE_VIRTUAL && methodReference?.name == "startActivity"
            }
            val fragment = getInstruction<FiveRegisterInstruction>(start).registerC
            replaceInstruction(
                start,
                "invoke-static { v$fragment }, $LANGUAGE_CHOICE_CLASS_DESCRIPTOR->openFromSoundCloud(Ljava/lang/Object;)V",
            )
        }

        // A hidden subscription offer otherwise leaves Downloads as a dead row for free accounts.
        offlineSettingsOfferMethod.apply {
            indexOfFirstInstructionOrThrow {
                opcode == Opcode.SGET_OBJECT && fieldReference?.let {
                    it.definingClass == "Lcom/soundcloud/android/foundation/upsell/UpsellContext;" && it.name == "OFFLINE_SETTINGS"
                } == true
            }
            insertGuard(
                "invoke-static {}, $SETTINGS_ENTRY_CLASS_DESCRIPTOR->openStorageIfOffersHidden()Z",
                GuardExit.ReturnVoid,
            )
        }

        // Background update check on every launch, shown on the first screen that opens.
        applicationOnCreateMethod.apply {
            // At the start: later in onCreate the p0 register is reused for other objects.
            addInstruction(
                0,
                "invoke-static { p0 }, Lcom/risound/extension/system/update/UpdateChecker;" +
                    "->onApplicationCreate(Landroid/app/Application;)V",
            )
        }
    }
}
