package com.risound.extension.download.local.core;
import static org.junit.Assert.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.HashSet;
import java.util.Arrays;
import java.util.Set;
import org.junit.Test;
public class CoverCommitGuardTest {
    @Test public void failedCommitRestoresOldRefAndProtectsFilesEvenAfterLaterSuccess() {
        CoverCommitGuard guard = new CoverCommitGuard();
        AtomicReference<String> memory = new AtomicReference<>("old");
        AtomicReference<String> disk = new AtomicReference<>("old");
        Set<String> files = new HashSet<>(Arrays.asList("old", "new"));
        assertFalse(guard.commit(() -> { memory.set("new"); return false; }, () -> memory.set("old")));
        assertEquals("old", memory.get());
        assertEquals("old", disk.get());
        assertFalse(guard.canCollect());
        assertTrue(guard.commit(() -> { disk.set(memory.get()); return true; }, () -> fail("rollback")));
        if (guard.canCollect()) files.removeIf(f -> !f.equals(memory.get()));
        assertTrue(files.contains("old"));
        assertTrue(files.contains("new"));
    }
    @Test public void successDoesNotRollbackAndPermitsGc() {
        CoverCommitGuard guard = new CoverCommitGuard();
        assertTrue(guard.commit(() -> true, () -> fail("rollback")));
        assertTrue(guard.canCollect());
    }
    @Test public void failedBarrierDoesNotAuthorizeCollection() {
        CoverCommitGuard guard = new CoverCommitGuard();
        assertFalse(guard.commit(() -> false, () -> { }));
        assertFalse(guard.canCollect());
    }
    @Test public void exceptionBlocksGcEvenIfRollbackThrows() {
        CoverCommitGuard guard = new CoverCommitGuard();
        try {
            guard.commit(() -> { throw new IllegalStateException("write"); },
                    () -> { throw new IllegalStateException("restore"); });
            fail("expected failure");
        } catch (IllegalStateException expected) { assertFalse(guard.canCollect()); }
    }
}
