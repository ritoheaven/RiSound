package com.risound.extension.download.local.library;

import static com.risound.extension.system.shared.text.Lang.text;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.widget.Toast;
import app.revanced.extension.shared.Logger;
import app.revanced.extension.shared.Utils;
import com.risound.extension.download.local.core.LocalCovers;
import com.risound.extension.download.local.playlist.LocalAdditions;
import com.risound.extension.download.local.playlist.PlaylistExport;
import com.risound.extension.download.local.playlist.PlaylistHeader;
import com.risound.extension.download.local.playlist.SavedPlaylist;
import com.risound.extension.download.local.ui.LocalActivity;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;




/**
 * An invisible screen that opens the system file picker, imports the picked audio files and,
 * if a playlist is given, adds them to that playlist on this device.
 * <p>
 * It also picks a picture from the gallery as the cover of an imported track or of a playlist.
 */
@SuppressWarnings("unused")
public final class ImportActivity extends LocalActivity {
    private static final String EXTRA_PLAYLIST_URN = "risound_playlist_urn";
    private static final String EXTRA_COVER_FILE = "risound_cover_file";
    private static final String EXTRA_COVER_PLAYLIST = "risound_cover_playlist";
    private static final int REQUEST_PICK = 1;
    private static final int REQUEST_COVER = 2;
    private static final int REQUEST_FOLDER = 3;
    private static final String EXTRA_WATCH_FOLDER = "risound_watch_folder";
    private static final String EXTRA_EXPORT_PLAYLIST = "risound_export_playlist";
    private static final String EXTRA_EXPORT_NAME = "risound_export_name";
    private static final int REQUEST_EXPORT = 4;
    /** A picked picture bigger than this is refused: it is read into memory before it is made smaller. */
    private static final int MAX_PICTURE_BYTES = 32 * 1024 * 1024;
    private static final String STATE_IMPORT_RUNNING = "risound_import_running";
    private ImportSession importSession;

    /** Keep the picker Activity's task alive until the copy completes without taking persistent file grants. */
    private static final class ImportSession {
        private java.lang.ref.WeakReference<ImportActivity> owner;
        private boolean done;

        void attach(ImportActivity activity) {
            owner = new java.lang.ref.WeakReference<>(activity);
            if (done) activity.finish();
        }

        void complete() {
            done = true;
            ImportActivity activity = owner == null ? null : owner.get();
            if (activity != null && !activity.isDestroyed()) activity.finish();
        }
    }

    /** Asks where to save a playlist as M3U8 ({@link PlaylistExport}); the file name is suggested. */
    public static void exportPlaylist(Context context, String playlistUrn, String fileName) {
        try {
            context.startActivity(newIntent(context).putExtra(EXTRA_EXPORT_PLAYLIST, playlistUrn)
                    .putExtra(EXTRA_EXPORT_NAME, fileName));
        } catch (Exception ex) {
            Logger.printException(() -> "Could not open the save screen", ex);
        }
    }

    /** Opens the folder picker for the watched folder. */
    public static void pickWatchFolder(Context context) {
        startForCover(context, EXTRA_WATCH_FOLDER, "1");
    }

    /**
     * Opens the file picker.
     *
     * @param playlistUrn The playlist to add the imported files to, or null to only import them.
     */
    public static void start(Context context, String playlistUrn) {
        try {
            Intent intent = newIntent(context);
            if (playlistUrn != null) intent.putExtra(EXTRA_PLAYLIST_URN, playlistUrn);
            context.startActivity(intent);
        } catch (Exception ex) {
            Logger.printException(() -> "Could not open the import screen", ex);
        }
    }

    /** An intent for this screen; it starts a task of its own when the caller is not an activity. */
    private static Intent newIntent(Context context) {
        Intent intent = new Intent(context, ImportActivity.class);
        if (!(context instanceof Activity)) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return intent;
    }

    /** Opens the gallery to pick the cover of an imported file. */
    public static void pickTrackCover(Context context, File audio) {
        startForCover(context, EXTRA_COVER_FILE, audio.getPath());
    }

    /** Opens the gallery to pick the cover of a playlist on this device. */
    public static void pickPlaylistCover(Context context, String playlistUrn) {
        startForCover(context, EXTRA_COVER_PLAYLIST, playlistUrn);
    }

    private static void startForCover(Context context, String extra, String value) {
        try {
            context.startActivity(newIntent(context).putExtra(extra, value));
        } catch (Exception ex) {
            Logger.printException(() -> "Could not open the cover picker", ex);
        }
    }

    private boolean isCoverPick() {
        return getIntent().hasExtra(EXTRA_COVER_FILE) || getIntent().hasExtra(EXTRA_COVER_PLAYLIST);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Object retained = getLastNonConfigurationInstance();
        if (retained instanceof ImportSession) {
            importSession = (ImportSession) retained;
            importSession.attach(this);
            return;
        }
        if (savedInstanceState != null) {
            if (savedInstanceState.getBoolean(STATE_IMPORT_RUNNING)) {
                Toast.makeText(this, text("Импорт был прерван. Проверьте раздел «Импортированные».",
                        "Import was interrupted. Check the Imported section."), Toast.LENGTH_LONG).show();
                finish();
            }
            return;
        }
        if (isCoverPick()) {
            openGallery();
            return;
        }
        if (getIntent().hasExtra(EXTRA_EXPORT_PLAYLIST)) {
            try {
                startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                        .addCategory(Intent.CATEGORY_OPENABLE)
                        .setType("audio/x-mpegurl")
                        .putExtra(Intent.EXTRA_TITLE, getIntent().getStringExtra(EXTRA_EXPORT_NAME)), REQUEST_EXPORT);
            } catch (Exception ex) {
                Logger.printException(() -> "Could not open the save screen", ex);
                finish();
            }
            return;
        }
        if (getIntent().hasExtra(EXTRA_WATCH_FOLDER)) {
            try {
                startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), REQUEST_FOLDER);
            } catch (Exception ex) {
                Logger.printException(() -> "Could not open the folder picker", ex);
                finish();
            }
            return;
        }
        try {
            startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("audio/*")
                    .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true), REQUEST_PICK);
        } catch (Exception ex) {
            Logger.printException(() -> "Could not open the file picker", ex);
            finish();
        }
    }

    @Override
    public Object onRetainNonConfigurationInstance() {
        return importSession;
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(STATE_IMPORT_RUNNING, importSession != null);
    }

    /** The system photo picker needs no permission; older systems get the "choose an image" screen. */
    private void openGallery() {
        Intent picker = new Intent("android.provider.action.PICK_IMAGES");
        if (Build.VERSION.SDK_INT < 33 || picker.resolveActivity(getPackageManager()) == null) {
            picker = new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*");
        }
        try {
            startActivityForResult(picker, REQUEST_COVER);
        } catch (Exception ex) {
            Logger.printException(() -> "Could not open the gallery", ex);
            finish();
        }
    }

    /** Reads the whole stream, or returns null if it is longer than the limit. */
    private static byte[] readLimited(InputStream input, int limit) throws IOException {
        // Sized by what the stream says is left, so a picture is held once, not copied while it grows.
        byte[] data = new byte[Math.min(Math.max(input.available(), 64 * 1024), limit)];
        int size = 0;
        while (true) {
            if (size == data.length) {
                int next = input.read();
                if (next == -1) return data;
                if (size >= limit) return null;
                data = Arrays.copyOf(data, (int) Math.min((long) size * 2, limit));
                data[size++] = (byte) next;
            }
            int read = input.read(data, size, data.length - size);
            if (read == -1) return size == data.length ? data : Arrays.copyOf(data, size);
            size += read;
        }
    }

    private void onCoverPicked(Uri uri) {
        Context context = getApplicationContext();
        String file = getIntent().getStringExtra(EXTRA_COVER_FILE);
        String playlistUrn = getIntent().getStringExtra(EXTRA_COVER_PLAYLIST);
        Utils.runOnBackgroundThread(() -> {
            boolean saved = false;
            try (InputStream input = context.getContentResolver().openInputStream(uri)) {
                // Read at once: the access to the picture goes with this screen. LocalCovers makes a big picture smaller.
                byte[] image = input == null ? null : readLimited(input, MAX_PICTURE_BYTES);
                if (image == null) {
                    Logger.printInfo(() -> "The picked picture is missing or bigger than " + MAX_PICTURE_BYTES + " bytes");
                } else {
                    saved = file != null
                            ? LocalCovers.setUserCover(new File(file), image)
                            : LocalCovers.setPlaylistCover(playlistUrn, image);
                }
            } catch (Exception | OutOfMemoryError ex) {
                Logger.printException(() -> "Could not read the picked picture", ex);
            }
            boolean done = saved;
            Utils.runOnMainThread(() -> {
                if (playlistUrn != null) {
                    LocalAdditions.notifyPlaylistChanged(playlistUrn);
                    // The open header is not bound again by the list: its playlist did not change.
                    PlaylistHeader.redraw(playlistUrn);
                }
                if (file != null) LocalAdditions.notifyTrackChanged(new File(file));
                Toast.makeText(context, done
                        ? text("Обложка сохранена на этом телефоне", "The cover is saved on this phone")
                        : text("Не удалось сохранить обложку", "Could not save the cover"), Toast.LENGTH_SHORT).show();
            });
        });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_PICK && resultCode == RESULT_OK && data != null) {
            onFilesPicked(data);
            return;
        }
        if (requestCode == REQUEST_FOLDER) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null) onFolderPicked(data.getData());
            finish();
            return;
        }
        finish();
        if (requestCode == REQUEST_EXPORT) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                PlaylistExport.write(getApplicationContext(), getIntent().getStringExtra(EXTRA_EXPORT_PLAYLIST), data.getData());
            }
        } else if (requestCode == REQUEST_COVER) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null) onCoverPicked(data.getData());
        }
    }

    private void onFolderPicked(Uri folder) {
        try {
            getContentResolver().takePersistableUriPermission(folder, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Exception ex) {
            Logger.printException(() -> "Could not keep the folder access", ex);
            Toast.makeText(this, text("Нет постоянного доступа. Прежняя папка сохранена.",
                    "Persistent access unavailable. Previous folder kept."), Toast.LENGTH_LONG).show();
            return;
        }
        WatchFolder.setFolder(getApplicationContext(), folder);
    }

    private void onFilesPicked(Intent data) {
        List<Uri> uris = new ArrayList<>();
        if (data.getClipData() != null) {
            for (int i = 0; i < data.getClipData().getItemCount(); i++) uris.add(data.getClipData().getItemAt(i).getUri());
        } else if (data.getData() != null) {
            uris.add(data.getData());
        }
        if (uris.isEmpty()) {
            finish();
            return;
        }
        if (importSession != null) return;

        Context context = getApplicationContext();
        String playlistUrn = getIntent().getStringExtra(EXTRA_PLAYLIST_URN);
        ImportSession session = new ImportSession();
        importSession = session;
        session.attach(this);
        Toast.makeText(context, text("Импортирую…", "Importing…"), Toast.LENGTH_SHORT).show();
        Utils.runOnBackgroundThread(() -> {
            try {
                List<File> files = LocalMusic.importFileList(context, uris);
                boolean addToPlaylist = playlistUrn != null && !SavedPlaylist.isSavedPlaylist(playlistUrn);
                if (addToPlaylist) {
                    List<String> entries = new ArrayList<>(files.size());
                    for (File file : files) entries.add(LocalAdditions.fileEntry(file));
                    LocalAdditions.addAll(playlistUrn, entries);
                }
                String saved = SavedPlaylist.getUrn();
                Utils.runOnMainThread(() -> {
                    try {
                        if (addToPlaylist) LocalAdditions.notifyPlaylistChanged(playlistUrn);
                        if (saved != null) LocalAdditions.notifyPlaylistChanged(saved);
                        String count = files.size() < uris.size()
                                ? files.size() + text(" из ", " of ") + uris.size() : String.valueOf(files.size());
                        Toast.makeText(context, text("Импортировано: ", "Imported: ") + count, Toast.LENGTH_SHORT).show();
                    } finally {
                        session.complete();
                    }
                });
            } catch (RuntimeException ex) {
                Logger.printException(() -> "Could not complete local import", ex);
                Utils.runOnMainThread(() -> {
                    try {
                        Toast.makeText(context, text("Импорт не завершён. Проверьте раздел «Импортированные».",
                                "Import did not finish. Check the Imported section."), Toast.LENGTH_LONG).show();
                    } finally {
                        session.complete();
                    }
                });
            }
        });
    }

}
