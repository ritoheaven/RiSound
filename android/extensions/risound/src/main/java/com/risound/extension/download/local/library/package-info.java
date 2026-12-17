/**
 * Imported audio files: import, tags, playback, the "Imported" playlist's search and order, and batch downloads.
 *
 * <p>{@code LocalMusic} copies picked audio into files/risound/imported and plays it through the regular SoundCloud
 * player; {@code ImportActivity} (the system file picker) and {@code WatchFolder} (a folder whose new files are
 * imported) feed it. {@code DownloadImporter} turns downloads SoundCloud deleted into imported tracks;
 * {@code LegacyForYou} takes out what an earlier version left of the "For you" playlist.
 *
 * <p>{@code LocalTrackLoader} and {@code LocalFileTracks} put the tracks of imported files into SoundCloud's track
 * repository, {@code TagReader} reads the tags, and {@code QualityLabel}/{@code QualityMarks} show the format under
 * the title ("FLAC 24/96", "MP3 320"). {@code ImportedQuery} holds the search and order of the "Imported" playlist
 * without Android; {@code ImportedView} sets it in one window from the playlist's "⋮".
 *
 * <p>{@code BatchActivity}/{@code BatchRunner}/{@code BatchOutcome} fill a playlist from a list of tracks pushed by a
 * computer. {@code TrackFinder}/{@code TrackMatcher}/{@code SongChoice}/{@code TrackAnswer} pick the SoundCloud
 * upload that matches a wanted song.
 */
package com.risound.extension.download.local.library;
