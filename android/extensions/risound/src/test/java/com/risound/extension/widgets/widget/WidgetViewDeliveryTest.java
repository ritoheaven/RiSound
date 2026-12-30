package com.risound.extension.widgets.widget;

import static org.junit.Assert.*;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;

public class WidgetViewDeliveryTest {
    @Test public void rejectedFrameDoesNotReplaceLastAcceptedAndOtherIdStillUpdates() {
        Map<Integer, Object> last = new HashMap<>();
        Object old = new Object(), rejected = new Object(), next = new Object();
        last.put(1, old);
        AtomicInteger errors = new AtomicInteger();
        assertFalse(WidgetViewDelivery.update(1, rejected, last,
                (id, frame) -> { throw new IllegalArgumentException("oversized"); },
                ex -> errors.incrementAndGet()));
        assertSame(old, last.get(1));
        assertTrue(WidgetViewDelivery.update(2, next, last, (id, frame) -> { },
                ex -> fail("unexpected failure")));
        assertSame(next, last.get(2));
        assertEquals(1, errors.get());
    }

    @Test public void failedFirstFrameDoesNotCreateCacheEntry() {
        Map<Integer, Object> last = new HashMap<>();
        assertFalse(WidgetViewDelivery.update(5, new Object(), last,
                (id, frame) -> { throw new IllegalStateException("host rejected"); },
                ex -> { }));
        assertFalse(last.containsKey(5));
    }

    @Test public void successfulFramePublishedOnlyAfterSenderReturns() {
        Map<Integer, Object> last = new HashMap<>();
        Object old = new Object(), next = new Object();
        last.put(7, old);
        assertTrue(WidgetViewDelivery.update(7, next, last,
                (id, frame) -> { assertSame(old, last.get(id)); assertSame(next, frame); },
                ex -> fail("unexpected failure")));
        assertSame(next, last.get(7));
    }

    @Test public void nullFrameDoesNotSendOrChangeCache() {
        Map<Integer, Object> last = new HashMap<>();
        Object old = new Object();
        last.put(8, old);
        assertFalse(WidgetViewDelivery.update(8, null, last,
                (id, frame) -> fail("unexpected send"), ex -> fail("unexpected failure")));
        assertSame(old, last.get(8));
    }
    @Test public void revisionChangeDuringDeliveryDoesNotRecacheOldFrame() {
        WidgetRenderRequests requests = new WidgetRenderRequests();
        assertTrue(requests.request());
        long oldRevision = requests.revision();
        Map<Integer, Object> last = new HashMap<>();
        assertTrue(WidgetViewDelivery.update(1, new Object(), (id, frame) -> {
            synchronized (requests) {
                if (requests.current(oldRevision)) last.put(id, frame);
            }
        }, (id, frame) -> requests.request(), error -> fail("unexpected error")));
        assertFalse(last.containsKey(1));
        assertTrue(requests.finish(oldRevision));
    }
}
