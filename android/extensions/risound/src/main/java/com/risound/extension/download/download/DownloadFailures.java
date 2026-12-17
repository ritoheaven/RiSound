package com.risound.extension.download.download;

import com.risound.extension.system.shared.text.Lang;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The downloads of the batch being shown that failed: their ids, with their title when one was at hand.
 * <p>
 * One owner for the failures, read by both the progress counter ({@link ProgressPill}: a failed track is not
 * counted as done) and the summary the user is told when the batch ends. The set is bounded by its batch: it is
 * cleared when a new batch starts and when its summary is shown, and a track started again leaves it.
 */
final class DownloadFailures {
    /** How many titles the summary names; the rest are only counted ("and 4 more"). */
    private static final int MAX_NAMED = 3;

    /** Track id to "Artist - Title" (or just the title), or null when the track's data was not at hand. In order. */
    private static final Map<String, String> failed = new LinkedHashMap<>();

    private DownloadFailures() {
    }

    /** Records a failed download; the same track twice counts once. */
    static synchronized void record(String trackId, String label) {
        if (trackId == null || failed.containsKey(trackId)) return;
        failed.put(trackId, label == null || label.isEmpty() ? null : label);
    }

    /** Whether the track failed: the counter does not count it as done. */
    static synchronized boolean contains(String trackId) {
        return failed.containsKey(trackId);
    }

    /** The track started again: its earlier failure is not counted any more. */
    static synchronized void clear(String trackId) {
        failed.remove(trackId);
    }

    /** Forgets every failure: a new batch started, or their summary was shown. */
    static synchronized void clearAll() {
        failed.clear();
    }

    /** What is told and logged about the failures of a batch. */
    static final class Report {
        final int count;
        final String summary;
        final String details;

        private Report(int count, String summary, String details) {
            this.count = count;
            this.summary = summary;
            this.details = details;
        }
    }

    /** The failures as one report, then forgets them; null if there were none. */
    static synchronized Report takeReport() {
        if (failed.isEmpty()) return null;
        Report report = new Report(failed.size(), summary(), details());
        failed.clear();
        return report;
    }

    /** The summary of the failures as they are now, in the language of the app; null if there are none. */
    static synchronized String summary() {
        if (failed.isEmpty()) return null;
        int count = failed.size();
        List<String> titles = new ArrayList<>();
        for (String label : failed.values()) {
            if (label == null) continue;
            if (titles.size() == MAX_NAMED) break;
            titles.add(label);
        }
        int more = count - titles.size();
        String list = String.join(", ", titles);
        String russian = "Не удалось скачать " + count + " " + tracksWord(count)
                + (list.isEmpty() ? "" : ": " + list + (more > 0 ? " и ещё " + more : ""));
        String english = "Could not download " + count + (count == 1 ? " track" : " tracks")
                + (list.isEmpty() ? "" : ": " + list + (more > 0 ? " and " + more + " more" : ""));
        return Lang.text(russian, english);
    }

    /** Every failure for the log, one "id (label)" after another. */
    private static String details() {
        StringBuilder text = new StringBuilder();
        for (Map.Entry<String, String> entry : failed.entrySet()) {
            if (text.length() > 0) text.append("; ");
            text.append(entry.getKey());
            if (entry.getValue() != null) text.append(" (").append(entry.getValue()).append(')');
        }
        return text.toString();
    }

    /** The Russian word for a number of tracks: 1 трек, 2 трека, 5 треков. */
    private static String tracksWord(int count) {
        int lastTwo = count % 100;
        int last = count % 10;
        if (lastTwo >= 11 && lastTwo <= 14) return "треков";
        if (last == 1) return "трек";
        if (last >= 2 && last <= 4) return "трека";
        return "треков";
    }
}
