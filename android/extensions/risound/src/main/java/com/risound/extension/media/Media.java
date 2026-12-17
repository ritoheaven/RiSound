package com.risound.extension.media;

/**
 * The facade between the offline and the download packages: each side calls the other only through these interfaces.
 * <p>
 * The implementations are the existing entry points of both packages ({@link DownloadSide}, {@link OfflineSide});
 * this class is the one place that knows both of them, so neither package imports the other.
 */
public final class Media {
    private static final Downloads DOWNLOADS = new DownloadSide();
    private static final OfflineLibrary OFFLINE = new OfflineSide();

    private Media() {
    }

    /** The download side, for the offline package. */
    public static Downloads downloads() {
        return DOWNLOADS;
    }

    /** The offline side, for the download package. */
    public static OfflineLibrary offline() {
        return OFFLINE;
    }
}
