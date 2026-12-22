package com.gabriel.chronobubble.common;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DeferWhileBusyTest {
    @Test
    void runsAtOnceWhenIdle() {
        DeferWhileBusy d = new DeferWhileBusy();
        List<String> log = new ArrayList<>();
        assertTrue(d.runOrDefer(() -> log.add("a")));
        assertEquals(List.of("a"), log);
    }

    @Test
    void defersWhileBusyAndRunsAfter() {
        DeferWhileBusy d = new DeferWhileBusy();
        List<String> log = new ArrayList<>();
        d.busy(() -> {
            assertFalse(d.runOrDefer(() -> log.add("b")));     // no meio do tick: espera
            assertEquals(List.of(), log);
        });
        assertEquals(List.of("b"), log);                        // rodou ao fim do tick
        assertTrue(d.runOrDefer(() -> log.add("c")));
        assertEquals(List.of("b", "c"), log);
    }

    @Test
    void workQueuedWhileDrainingAlsoRuns() {
        DeferWhileBusy d = new DeferWhileBusy();
        List<String> log = new ArrayList<>();
        d.busy(() -> d.runOrDefer(() -> {
            log.add("x");
            d.runOrDefer(() -> log.add("y"));
        }));
        assertEquals(List.of("x", "y"), log);
    }
}
