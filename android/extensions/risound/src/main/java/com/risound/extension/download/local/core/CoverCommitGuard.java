package com.risound.extension.download.local.core;

import java.util.function.BooleanSupplier;

/** An uncertain reference write must never authorize removal of cover files. */
final class CoverCommitGuard {
    private boolean gcAllowed = true;
    synchronized boolean canCollect() { return gcAllowed; }
    synchronized boolean commit(BooleanSupplier write, Runnable rollback) {
        final boolean ok;
        try { ok = write.getAsBoolean(); }
        catch (RuntimeException | Error failure) {
            gcAllowed = false;
            rollback.run();
            throw failure;
        }
        if (ok) return true;
        gcAllowed = false;
        rollback.run();
        return false;
    }
}
