package com.gabriel.chronobubble;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class CombatSlotsTest {
    @Test
    void namesMatchTheSpellIds() {
        assertEquals(Payloads.STASIS, CombatSlots.spellOf("stasis"));
        assertEquals(Payloads.STEAL, CombatSlots.spellOf("steal"));
        assertEquals(Payloads.HOP, CombatSlots.spellOf("hop"));
        assertEquals(Payloads.ZONE, CombatSlots.spellOf("zone"));
        assertEquals(Payloads.GRIGORA, CombatSlots.spellOf("grigora"));
        assertEquals(-1, CombatSlots.spellOf("xyz"));
        assertEquals("hop", CombatSlots.nameOf(Payloads.HOP));
    }

    @Test
    void customOrderAndGaps() {
        assertArrayEquals(new int[] { Payloads.HOP, Payloads.STASIS, -1, -1, -1 },
                CombatSlots.resolve(List.of("hop", "stasis")));
        assertArrayEquals(new int[] { -1, Payloads.ZONE, -1, -1, -1 },
                CombatSlots.resolve(List.of("nada", "zone")));
    }
}
