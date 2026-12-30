package com.risound.extension.download.local.library;

/** Serializes folder selection, publication of a completed local copy, and scan bookkeeping. */
final class WatchFolderJobs {
    static final class Ticket {
        final long generation;
        Ticket(long generation) { this.generation = generation; }
    }
    private long generation;
    private Ticket active;
    private int pending; // 0 none, 1 silent, 2 report

    synchronized void invalidate() {
        generation++;
        pending = 0;
    }
    synchronized Ticket request(boolean report) {
        if (active != null) {
            if (report || active.generation != generation) pending = Math.max(pending, report ? 2 : 1);
            return null;
        }
        active = new Ticket(generation);
        return active;
    }
    synchronized boolean isCurrent(Ticket ticket) {
        return active == ticket && generation == ticket.generation;
    }
    synchronized boolean sameGeneration(Ticket ticket) { return generation == ticket.generation; }
    synchronized int finish(Ticket ticket) {
        if (active != ticket) return 0;
        active = null;
        int next = pending;
        pending = 0;
        return next;
    }
    static int nextFailureCount(int previous) {
        return Math.min(6, Math.max(0, previous)) + 1;
    }
    static long retryDelay(int count) {
        return Math.min(60 * 60 * 1000L, 60_000L << (Math.max(1, Math.min(7, count)) - 1));
    }
    static boolean retryBlocked(long now, long retryAt) {
        return retryAt > now && retryAt - now > 0 && retryAt - now <= retryDelay(7);
    }
}
