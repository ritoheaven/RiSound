/**
 * The facade between the offline and the download packages.
 *
 * <p>Each side calls the other only through an interface here: {@link com.risound.extension.media.Downloads} is the
 * download side as the offline package sees it, {@link com.risound.extension.media.OfflineLibrary} is the offline
 * side as the download package sees it, and {@link com.risound.extension.media.Media} hands both out. The
 * implementations ({@code DownloadSide}, {@code OfflineSide}) only delegate to the existing entry points, so the
 * patched methods and their behaviour stay as they were.
 *
 * <p>No class of the download package references the offline package or the other way round; this package is the one
 * place that knows both, so the two can be built, moved and tested apart.
 */
package com.risound.extension.media;
