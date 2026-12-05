package org.kylepitcock.legacyconnector.v1_12_2.client;

import java.util.ArrayList;
import java.util.List;

/** Work requiring real block-atlas coordinates, run once after the first actual stitch. */
public final class AfterFirstAtlas1122 {
    private static final List<Runnable> WAITING = new ArrayList<>();
    private static boolean ready;
    private AfterFirstAtlas1122() {}

    public static void submit(Runnable work) {
        synchronized (WAITING) {
            if (!ready) {
                WAITING.add(work);
                return;
            }
        }
        run(work);
    }

    private static void run(Runnable work) {
        try {
            work.run();
        } catch (RuntimeException | LinkageError e) {
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/Atlas").warn("A post-stitch callback failed", e);
        }
    }

    static void complete() {
        List<Runnable> pending;
        synchronized (WAITING) {
            if (ready) return;
            ready = true;
            pending = List.copyOf(WAITING);
            WAITING.clear();
        }
        for (Runnable work : pending) run(work);
    }
}
