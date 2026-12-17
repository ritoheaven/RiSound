/**
 * Local music: imported audio files, local additions to playlists, own ordering, merging, "Imported" playlist, and
 * imported files among "Your likes". Everything here lives on this phone only.
 *
 * <p>User view: "Import my music" copies audio files into the app (files/risound/imported); they play through the normal
 * SoundCloud player, appear in the "Imported" playlist and in "Your likes", can be added to any playlist (even someone
 * else's) on this device, get covers, can be rearranged by drag (playlists in the library, tracks in a playlist) and
 * merged ("Merge playlists"). A watched folder is imported automatically; a batch list can fill a playlist from a PC.
 *
 * <p>The work is split by concern, each package documented in its own {@code package-info}:
 * <ul>
 * <li>{@code core} - the entry model, urn reflection, preferences, files and covers that everything builds on.</li>
 * <li>{@code library} - imported audio files: import, tags, playback, the "Imported" playlist's search and order,
 * the watched folder, batch downloads, matching a song to its SoundCloud upload.</li>
 * <li>{@code playlist} - playlists that live on this phone: local additions to any playlist, the "Imported" playlist,
 * the saved queue, own order, export, covers.</li>
 * <li>{@code likes} - imported files among "Your likes", SoundCloud's like limit and the daily like queue.</li>
 * <li>{@code merge} - "Merge playlists": the dialog and the job behind it.</li>
 * <li>{@code ui} - the Views shared by these screens: menus, sheets, pickers, drag and drop.</li>
 * </ul>
 *
 * <p>Entry points (Kotlin: {@code local/*Patch.kt}; {@code ImportActivity}, {@code BatchActivity} are declared in the
 * manifest by {@code LocalMusicPatch.kt}; {@code settings.SettingsEntry.addImportEntry} is hooked by
 * {@code ImportEntryPatch.kt}):
 * <ul>
 * <li>{@code library.LocalMusic.setPlaybackInitiator}; {@code playlist.LocalAdditions.tracksWithLocalFiles/
 * withoutLocalAdditions/onPlaylistOpened/removeFromPlaylist/keepInCleanup} (the last one in SoundCloud's database
 * cleanup) and the menu rows (also called from {@code download/DownloadTrackPatch.java});
 * {@code playlist.PlaylistTracks.beforeItems/cellTracksCount/tagCell/withDownloadedCount};
 * {@code playlist.PlaylistHeader.onBind/addDownloadedCount};
 * {@code playlist.SavedPlaylist.hideFromLists/setPlaylistOperations/setPostsStorage/useStoredPlaylist}.</li>
 * <li>{@code likes.ImportedLikes.pagedLikes/playItems/withImportedCount/withoutLocalTracks/setTrackRepository} and
 * {@code likes.LikeHearts.isFilled/isLocalTrack/setStateProvider/toggle}
 * (the choice per file is {@code likes.LikeChoices}: liked on import while {@code like_on_import} is on, liked or
 * unliked by the user; the track menu row "Like" is in {@code playlist.AdditionsMenus});
 * {@code core.LocalCovers.addCoverUrl/coverOr/playlistArtwork};
 * {@code playlist.PlaylistOrder.applyOrder/attach/orderScreenItems}, {@code playlist.TrackOrder.attach};
 * {@code ui.TrackCellMarks.addImportedIcon/cellModifier/onTap}.</li>
 * <li>Screen hook (no patch, in {@code update.UpdateChecker}): {@code library.WatchFolder.onActivityResumed}.</li>
 * </ul>
 *
 * <p>Settings ({@code settings.Settings}): {@code imported_in_likes}, {@code like_on_import}, {@code saved_playlist},
 * {@code saved_playlist_hidden}, {@code playlist_order}. Own preference files: {@code risound_local_additions},
 * {@code risound_local_covers}, {@code risound_playlist_tracks}, {@code risound_removed_tracks},
 * {@code risound_watch_folder}; {@code risound_like_limit} keeps the like limit of each account apart (keys of
 * {@code system.login.AccountStore}), and the like queue is a file per account under {@code RiSound-transfer}. Screen:
 * {@code settings.LocalMusicScreen}.
 *
 * <p>{@code playlist.LocalPlaylists}: "Imported" lives on this phone only (the "For you" playlist of earlier versions
 * is taken out once by {@code library.LegacyForYou}), as rows of SoundCloud's own database under numbers the server
 * never gives. The patch keeps the sync, the requests for a changed track and "Add music" away from these numbers, and
 * {@code playlist.AdditionsMenus} takes what needs a page on SoundCloud out of their menu (public, share, repost,
 * like, copy, edit, delete).
 *
 * <p>Gotchas:
 * <ul>
 * <li>Methods named in patches must not be renamed. Local urns (a {@code LocalTrackUrn} made from a file path) must
 * never reach the {@code Likes} table or the server; the hooks above filter them out.</li>
 * <li>SoundCloud's classes are reached by reflection ({@code core.LocalUrns}, {@code playlist.PlaylistOps},
 * {@code shared.reflect.Rx}); {@code core.LocalUrns} finds and makes SoundCloud's {@code Urn} objects by reflection, while
 * {@code shared.text.Urns} only parses urn strings such as {@code soundcloud:tracks:123}.</li>
 * <li>Pure rules without Android ({@code merge.MergePlan}, {@code likes.LikesPaging}, {@code likes.LikeChoices},
 * {@code likes.LikedFiles}, {@code library.TrackMatcher}, {@code library.SongChoice}, {@code core.Debounced}) are
 * covered by JUnit tests; keep them Android-free. {@code library.SongChoice} is public for the transfer from
 * Yandex Music ({@code transfer}): it picks the SoundCloud upload of a song known by its artists, title and length.</li>
 * </ul>
 */
package com.risound.extension.download.local;
