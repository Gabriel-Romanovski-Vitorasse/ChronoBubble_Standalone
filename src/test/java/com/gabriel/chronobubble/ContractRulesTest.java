package com.gabriel.chronobubble;

import com.gabriel.chronobubble.contract.ContractRules;
import com.gabriel.chronobubble.contract.DemonAttack;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ContractRulesTest {
    private static Set<DemonAttack> chosen(int part, double dist, DemonAttack last) {
        Set<DemonAttack> out = EnumSet.noneOf(DemonAttack.class);
        for (int i = 0; i < 200; i++) {
            DemonAttack a = ContractRules.choose(part, dist, x -> true, last, i / 200.0D);
            if (a != null) out.add(a);
        }
        return out;
    }

    @Test
    void lifeStopsAtHalfAndThenAtTheKneelingPoint() {
        assertEquals(150.0F, ContractRules.capped(20.0F, 1, 300.0F));
        assertEquals(200.0F, ContractRules.capped(200.0F, 1, 300.0F));
        assertEquals(1.0F, ContractRules.capped(-50.0F, 2, 300.0F));
        assertTrue(ContractRules.partOver(150.0F, 1, 300.0F));
        assertFalse(ContractRules.partOver(150.0F, 2, 300.0F));
        assertTrue(ContractRules.partOver(1.0F, 2, 300.0F));
    }

    @Test
    void guardReturnsSixtyPercentWithinLimits() {
        assertEquals(6.0F, ContractRules.returned(1.0F));
        assertEquals(12.0F, ContractRules.returned(20.0F), 1.0E-4F);
        assertEquals(14.0F, ContractRules.returned(500.0F));
    }

    @Test
    void attacksFitTheDistanceAndNeverRepeat() {
        assertTrue(chosen(1, 2.0D, null).contains(DemonAttack.CLAW));
        assertFalse(chosen(1, 8.0D, null).contains(DemonAttack.CLAW));
        assertFalse(chosen(1, 8.0D, null).contains(DemonAttack.DESTROYER));
        for (double d = 0.5D; d < 14.0D; d += 0.5D) {
            for (DemonAttack last : DemonAttack.values()) {
                Set<DemonAttack> some = chosen(2, d, last);
                assertFalse(some.contains(last));
                assertFalse(some.contains(DemonAttack.RETURN));                 // só quando batem na guarda
                assertFalse(some.isEmpty(), "sem golpe a " + d);
            }
            assertFalse(chosen(1, d, null).contains(DemonAttack.RAIN));
        }
        assertNull(ContractRules.choose(1, 4.0D, a -> false, null, 0.5D));
    }

    @Test
    void combosOnlyInTheSecondPart() {
        assertEquals(DemonAttack.SLASHER, ContractRules.next(2, DemonAttack.DESTROYER));
        assertEquals(DemonAttack.SLAYER, ContractRules.next(2, DemonAttack.CLAW));
        assertNull(ContractRules.next(2, DemonAttack.SLASHER));
        assertNull(ContractRules.next(1, DemonAttack.DESTROYER));
    }

    @Test
    void everyAttackWarnsFirst() {
        for (DemonAttack a : DemonAttack.values()) {
            assertTrue(a.hit >= 14, a.name());
            assertTrue(a.total > a.hit, a.name());
            if (a.openTo > 0) assertTrue(a.openFrom >= a.hit && a.openTo <= a.total || a == DemonAttack.DWELLER, a.name());
        }
        assertTrue(DemonAttack.SLAYER.open(40));
        assertFalse(DemonAttack.SLAYER.open(20));
    }

    @Test
    void islandHasFivePetalsAndACentreThatNeverFalls() {
        Set<Integer> petals = new java.util.HashSet<>();
        for (int x = -16; x <= 16; x++) {
            for (int z = -16; z <= 16; z++) {
                int p = ContractRules.petal(x, z);
                if (Math.hypot(x, z) <= 4.0D) assertEquals(-1, p);
                if (ContractRules.onIsland(x, z) && p >= 0) petals.add(p);
            }
        }
        assertEquals(Set.of(0, 1, 2, 3, 4), petals);
        assertTrue(ContractRules.onIsland(0, 13));                              // a ponta de uma pétala
        assertFalse(ContractRules.onIsland(0, 16));
        assertNotEquals(ContractRules.petal(0, -9), ContractRules.petal(0, 9));
    }

    @Test
    void retryIsShownInWholeMinutes() {
        assertEquals(0, ContractRules.minutesLeft(100L, 100L));
        assertEquals(1, ContractRules.minutesLeft(100L, 120L));
        assertEquals(10, ContractRules.minutesLeft(0L, 12000L));
    }
}
