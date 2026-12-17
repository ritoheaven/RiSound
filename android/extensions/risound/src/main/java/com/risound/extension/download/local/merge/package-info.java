/**
 * "Merge playlists": the tracks of other playlists and albums of the library are added to a playlist.
 *
 * <p>{@code PlaylistMerge} is the entry point of the menu row and of the dialog; {@code MergePicker} is the window,
 * {@code MergeLibrary} lists the candidates. {@code MergePlan} decides which tracks are added, in the order chosen
 * (pure rules, no SoundCloud and no Android); {@code MergeJob} runs one merge from reading the playlists to writing
 * the tracks, {@code MergeProgress} shows it while it takes a moment, and {@code MergeReport} says what it did.
 */
package com.risound.extension.download.local.merge;
