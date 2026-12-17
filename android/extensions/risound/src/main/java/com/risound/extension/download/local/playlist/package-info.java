/**
 * Playlists that live on this phone: local additions to any playlist, own order, the "Imported" playlist, the saved
 * queue, covers and export.
 *
 * <p>{@code LocalAdditions} is the facade of tracks added to a playlist or album only on this device (also to
 * playlists of other users), with {@code AdditionsMenus} for its menu rows and {@code AdditionsStore} for what was
 * added and the playlists opened recently. {@code SavedPlaylist} is the "Imported" playlist and
 * {@code SavedPlaylistSync} keeps it in step with the app; {@code LocalPlaylists} makes the phone-only playlists as
 * rows of SoundCloud's own database and {@code SavedQueue} saves the play queue as one.
 *
 * <p>{@code TrackOrder} and {@code PlaylistOrder} keep the user's own order (through {@code ManualOrder}),
 * {@code PlaylistTracks} remembers what each playlist shows, {@code RemovedTracks} keeps the place of tracks
 * SoundCloud deleted, {@code PlaylistChanges} tells the screens about a change, {@code PlaylistOps} calls
 * SoundCloud's playlist operations. {@code PlaylistLimit}/{@code PlaylistOverflow} handle the server's 500-track
 * limit. {@code PlaylistHeader} draws the header of the playlist and album screen, {@code PlaylistExport} with
 * {@code M3uPlaylist} writes an M3U8, {@code PlaylistCoverBackup} keeps covers for the settings backup.
 */
package com.risound.extension.download.local.playlist;
