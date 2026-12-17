/**
 * Two things that both move data in and out of the phone: the transfer of music from other services, and the backup
 * of the settings to a file and back.
 *
 * <p>User view: "Your music" -> "Transfer from other services" takes a link of Yandex Music, VK or YouTube Music (or
 * an account signed in to one of them) and makes a private SoundCloud playlist; "Updates and data" saves the settings
 * to a file and loads them back on a new phone. Among the apps of SoundCloud's "Import from another app" there are
 * tiles of the three services.
 *
 * <p>Entry points (Kotlin: {@code local/ImportEntryPatch.kt}): {@code TransferTiles} - the three tiles, each opening
 * {@code TransferScreen} with its service picked. {@code TransferScreen} is also opened from "Your music".
 *
 * <p>Classes:
 * <ul>
 * <li>Service transfer: {@code TransferScreen} (the screen; one "Service" row picks whose account is shown; the work
 * itself is in {@code com.risound.extension.transfer}), {@code TransferTiles}.</li>
 * <li>Settings backup: {@code SettingsTransfer} - the JSON format and the import plan (pure); {@code TransferPlan} -
 * what travels and what never does; {@code TransferFiles} - the Android side (reading and writing the real
 * preferences and files); {@code SettingsTransferRows} - the two rows and dialogs on the Updates screen;
 * {@code TransferBackup}, {@code TransferChanges}, {@code TransferExport}, {@code TransferException} - the typed
 * results of reading, planning and writing; {@code TransferTexts} - the words the user reads (pure);
 * {@code AdditionsMerge}, {@code PlaylistCoversMerge} - the made-up values of the local file (playlist additions and
 * covers) that travel as one string.</li>
 * </ul>
 *
 * <p>Settings: the transfer job's own keys and the settings files listed by {@code TransferPlan}.
 *
 * <p>Gotchas: no sign-in ever travels in the settings file - {@code TransferPlan} is the one place that decides, and
 * a test holds the rule. {@code SettingsTransfer} and {@code TransferTexts} are pure Java and tested on the JVM; the
 * disk work stays in {@code TransferFiles}.
 */
package com.risound.extension.ui.settings.transfer;
