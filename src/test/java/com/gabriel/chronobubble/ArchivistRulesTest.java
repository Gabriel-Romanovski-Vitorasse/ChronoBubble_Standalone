package com.gabriel.chronobubble;

import com.gabriel.chronobubble.dungeon.ArchivistRules;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ArchivistRulesTest {
    @Test
    void theTipIsAboutWhatIsMissing() {
        assertEquals("tip_sentinel", ArchivistRules.tip(0, 0, false, false, false));
        assertEquals("tip_wraith", ArchivistRules.tip(0b001, 0, false, false, false));
        assertEquals("tip_sentinel", ArchivistRules.tip(0b110, 0, false, false, false));     // fora de ordem
        assertEquals("tip_mage", ArchivistRules.tip(0b001, 0b010, false, false, false));     // a que está com você conta
        assertEquals("tip_seal", ArchivistRules.tip(0b011, 0b100, false, false, false));
        assertEquals("tip_knight", ArchivistRules.tip(0b111, 0, false, false, false));
        assertEquals("tip_vault", ArchivistRules.tip(0b111, 0, true, false, false));
        assertEquals("tip_key", ArchivistRules.tip(0b111, 0, true, false, true));
        assertEquals("tip_done", ArchivistRules.tip(0b111, 0, true, true, false));
    }

    @Test
    void readingNeverRepeatsWhileAPageIsMissing() {
        int known = 0;
        for (int i = 0; i < 5; i++) {
            int page = ArchivistRules.nextPage(known, 0b11111, 0.99D);
            assertEquals(0, known >> page & 1);
            known |= 1 << page;
        }
        assertEquals(0b11111, known);
    }

    @Test
    void afterAllFiveItBringsBackALostPage() {
        for (double roll = 0; roll < 1; roll += 0.1) assertEquals(3, ArchivistRules.nextPage(0b11111, 0b10111, roll));
        Set<Integer> any = new HashSet<>();
        for (double roll = 0; roll < 1; roll += 0.1) any.add(ArchivistRules.nextPage(0b11111, 0b11111, roll));
        assertEquals(5, any.size());
    }

    @Test
    void theOnlyCopyIsNeverARepeat() {
        assertEquals(-1, ArchivistRules.repeated(new int[] { 1, 1, 0, 1, 1 }));
        assertEquals(2, ArchivistRules.repeated(new int[] { 1, 0, 2, 1, 3 }));
        assertTrue(ArchivistRules.nextPage(0, 0, 0.0D) >= 0);
    }

    @Test
    void theGrimoireNeedsTheFiveDifferentPages() {
        assertTrue(ArchivistRules.complete(new int[] { 1, 2, 1, 1, 3 }));
        assertFalse(ArchivistRules.complete(new int[] { 5, 1, 0, 1, 1 }));
        assertFalse(ArchivistRules.complete(new int[5]));
    }
}
