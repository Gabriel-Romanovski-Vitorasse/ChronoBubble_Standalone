package com.gabriel.chronobubble;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Migração dos saves antigos do {@link TimeData} (a conta fica em {@link SaveMigration}). */
class TimeDataTest {
    @Test
    void oldAwakenedSaveBecomesTime() {
        assertEquals(Magic.TIME, SaveMigration.magic("", true));
        assertEquals(Magic.NONE, SaveMigration.magic("", false));
        assertEquals(Magic.STAR, SaveMigration.magic(Magic.STAR, true));
    }

    @Test
    void oldAntimagicSaveMovesChargeToBlackEnergy() {
        assertArrayEquals(new int[] { 0, 80 }, SaveMigration.chargeAndEnergy(Magic.ANTIMAGIC, 80, SaveMigration.MISSING));
    }

    @Test
    void oldSaveOfOtherMagicKeepsCharge() {
        assertArrayEquals(new int[] { 60, 0 }, SaveMigration.chargeAndEnergy(Magic.LIGHT, 60, SaveMigration.MISSING));
    }

    @Test
    void newSaveIsKept() {
        assertArrayEquals(new int[] { 5, 350 }, SaveMigration.chargeAndEnergy(Magic.ANTIMAGIC, 5, 350));
        assertArrayEquals(new int[] { 60, 0 }, SaveMigration.chargeAndEnergy(Magic.LIGHT, 60, 0));
    }
}
