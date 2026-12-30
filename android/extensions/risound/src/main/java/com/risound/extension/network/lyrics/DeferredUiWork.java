package com.risound.extension.network.lyrics;

/** Main-thread owner of one deferred UI action; canceled wrappers drop the owner and action. */
final class DeferredUiWork {
    private Entry pending;

    Runnable replace(Runnable action) {
        cancel();
        Entry entry = new Entry(this, action);
        pending = entry;
        return entry;
    }

    void cancel() {
        Entry entry = pending;
        pending = null;
        if (entry != null) {
            entry.action = null;
            entry.owner = null;
        }
    }

    boolean isPending() { return pending != null; }

    private static final class Entry implements Runnable {
        private DeferredUiWork owner;
        private Runnable action;

        Entry(DeferredUiWork owner, Runnable action) {
            this.owner = owner;
            this.action = action;
        }

        @Override public void run() {
            if (owner == null || owner.pending != this) return;
            Runnable work = action;
            owner.pending = null;
            owner = null;
            action = null;
            if (work != null) work.run();
        }
    }
}
