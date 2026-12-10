package com.gabriel.chronobubble.common;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CooldownsTest {
    private final UUID a = UUID.randomUUID(), b = UUID.randomUUID();

    @Test
    void unknownIsReady() {
        assertEquals(0, new Cooldowns().remaining(a, 1, 1000));
    }

    @Test
    void countsDownAndEnds() {
        Cooldowns c = new Cooldowns();
        c.start(a, 1, 100, 40);
        assertEquals(40, c.remaining(a, 1, 100));
        assertEquals(15, c.remaining(a, 1, 125));
        assertEquals(0, c.remaining(a, 1, 140));
        assertEquals(0, c.remaining(a, 1, 500));
    }

    @Test
    void keysAndPlayersAreSeparate() {
        Cooldowns c = new Cooldowns();
        c.start(a, 1, 0, 40);
        assertEquals(0, c.remaining(a, 2, 10));
        assertEquals(0, c.remaining(b, 1, 10));
    }

    @Test
    void restartReplacesTheOldCooldown() {
        Cooldowns c = new Cooldowns();
        c.start(a, 1, 0, 100);
        c.start(a, 1, 0, 20);
        assertEquals(20, c.remaining(a, 1, 0));
    }

    @Test
    void forgetAndClear() {
        Cooldowns c = new Cooldowns();
        c.start(a, 1, 0, 100);
        c.start(b, 1, 0, 100);
        c.forget(a);
        assertEquals(0, c.remaining(a, 1, 0));
        assertEquals(100, c.remaining(b, 1, 0));
        c.clear();
        assertEquals(0, c.remaining(b, 1, 0));
    }
}
