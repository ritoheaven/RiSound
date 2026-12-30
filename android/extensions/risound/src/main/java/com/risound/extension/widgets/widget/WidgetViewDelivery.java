package com.risound.extension.widgets.widget;

import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** A rejected widget update must not replace its last accepted frame. */
final class WidgetViewDelivery {
    private WidgetViewDelivery() { }

    static <T> boolean update(int id, T views, Map<Integer, T> lastViews,
                              BiConsumer<Integer, T> send, Consumer<RuntimeException> rejected) {
        return update(id, views, lastViews::put, send, rejected);
    }

    /** Caller can coordinate accepted-frame publication with a render generation. */
    static <T> boolean update(int id, T views, BiConsumer<Integer, T> accepted,
                              BiConsumer<Integer, T> send, Consumer<RuntimeException> rejected) {
        if (views == null) return false;
        try {
            send.accept(id, views);
        } catch (RuntimeException ex) {
            rejected.accept(ex);
            return false;
        }
        accepted.accept(id, views);
        return true;
    }
}
