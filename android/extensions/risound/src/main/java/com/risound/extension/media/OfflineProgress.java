package com.risound.extension.media;

/** What SoundCloud's offline library does with a track, as far as the progress shown to the user goes. */
public enum OfflineProgress {
    /** Not in the library, or already downloaded: nothing is going on. */
    NONE,
    /** Downloading, or waiting for its turn behind a downloader that works. */
    RUNNING,
    /** Requested, but only waiting for Wi-Fi: nothing happens until then. */
    WAITING_FOR_WIFI
}
