package com.risound.extension.network.lyrics;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import static org.junit.Assert.*;

public class DeferredUiWorkTest {
    @Test public void canceledPostedWorkNeverRuns() {
        DeferredUiWork work=new DeferredUiWork();
        AtomicInteger calls=new AtomicInteger();
        Runnable old=work.replace(calls::incrementAndGet);
        assertTrue(work.isPending());
        work.cancel();
        old.run();
        assertFalse(work.isPending());
        assertEquals(0,calls.get());
    }
    @Test public void replacementRunsOnceEvenWithSameLogicalTrack() {
        DeferredUiWork work=new DeferredUiWork();
        AtomicInteger oldCalls=new AtomicInteger(),newCalls=new AtomicInteger();
        Runnable old=work.replace(oldCalls::incrementAndGet);
        Runnable fresh=work.replace(newCalls::incrementAndGet);
        old.run();
        assertTrue(work.isPending());
        fresh.run(); fresh.run();
        assertFalse(work.isPending());
        assertEquals(0,oldCalls.get());
        assertEquals(1,newCalls.get());
    }
    @Test public void actionCanScheduleNextWithoutBeingCanceled() {
        DeferredUiWork work=new DeferredUiWork();
        AtomicInteger calls=new AtomicInteger();
        Runnable[] next=new Runnable[1];
        Runnable first=work.replace(()->next[0]=work.replace(calls::incrementAndGet));
        first.run();
        assertTrue(work.isPending());
        next[0].run();
        assertEquals(1,calls.get());
        assertFalse(work.isPending());
    }
    @Test public void detachedOldWrapperCannotCancelReattachedOwner() {
        DeferredUiWork work=new DeferredUiWork();
        AtomicInteger calls=new AtomicInteger();
        Runnable old=work.replace(()->calls.addAndGet(100));
        work.cancel();
        Runnable latest=work.replace(calls::incrementAndGet);
        old.run(); latest.run(); old.run();
        assertEquals(1,calls.get());
    }
}
