package com.gabriel.chronobubble;

import com.gabriel.chronobubble.dungeon.BossRules;
import com.gabriel.chronobubble.dungeon.KnightAttack;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BossRulesTest {
    @Test
    void noHitSkipsAPhase() {
        assertEquals(260.0F, BossRules.capped(-1000.0F, 1, 400.0F), 0.01F);
        assertEquals(120.0F, BossRules.capped(5.0F, 2, 400.0F), 0.01F);
        assertEquals(300.0F, BossRules.capped(300.0F, 1, 400.0F), 0.01F);
        assertEquals(-3.0F, BossRules.capped(-3.0F, 3, 400.0F), 0.01F);         // na última ele morre
        assertTrue(BossRules.phaseOver(260.0F, 1, 400.0F));
        assertFalse(BossRules.phaseOver(261.0F, 1, 400.0F));
        assertFalse(BossRules.phaseOver(0.0F, 3, 400.0F));
    }

    @Test
    void healthGrowsWithEachExtraFighter() {
        assertEquals(400.0D, BossRules.health(400, 0.5, 1), 1e-6);
        assertEquals(800.0D, BossRules.health(400, 0.5, 3), 1e-6);
        assertEquals(400.0D, BossRules.health(400, 0.5, 0), 1e-6);
    }

    @Test
    void fanAndLineHitOnlyInFront() {
        assertTrue(BossRules.inFan(0, 4, 0, 1, 5, 65));
        assertFalse(BossRules.inFan(0, 6, 0, 1, 5, 65));
        assertFalse(BossRules.inFan(0, -2, 0, 1, 5, 65));
        assertTrue(BossRules.inFan(2, 2, 0, 1, 5, 65));
        assertFalse(BossRules.inFan(4, 1, 0, 1, 5, 65));
        assertTrue(BossRules.inFan(0, 0, 0, 1, 5, 65));                         // em cima dele também leva
        assertTrue(BossRules.inLine(0.9, 9, 0, 1, 10, 1.2));
        assertFalse(BossRules.inLine(1.5, 9, 0, 1, 10, 1.2));
        assertFalse(BossRules.inLine(0, -1, 0, 1, 10, 1.2));
    }

    @Test
    void waveSweepsEveryDistanceOnce() {
        for (double dist = 0; dist < 9; dist += 0.37) {
            int hits = 0;
            for (int t = 1; t <= 18; t++) if (BossRules.waveHits(dist, t, 18, 9.0)) hits++;
            assertEquals(1, hits, "distância " + dist);
        }
        for (int t = 1; t <= 18; t++) assertFalse(BossRules.waveHits(9.5, t, 18, 9.0));
    }

    @Test
    void attacksRespectPhaseCooldownAndDoNotRepeat() {
        Set<KnightAttack> one = EnumSet.noneOf(KnightAttack.class), three = EnumSet.noneOf(KnightAttack.class);
        for (double d = 1; d < 14; d += 0.5) {
            for (double roll = 0; roll < 1; roll += 0.01) {
                KnightAttack a = BossRules.choose(1, d, x -> true, null, roll);
                if (a != null) one.add(a);
                KnightAttack b = BossRules.choose(3, d, x -> true, KnightAttack.SLASH, roll);
                assertNotEquals(KnightAttack.SLASH, b);
                if (b != null) three.add(b);
            }
        }
        assertEquals(EnumSet.of(KnightAttack.SLASH, KnightAttack.LUNGE, KnightAttack.SLAM), one);
        assertEquals(EnumSet.complementOf(EnumSet.of(KnightAttack.SLASH)), three);
        assertNull(BossRules.choose(1, 30, x -> true, null, 0.5));              // longe demais: só anda
        assertNull(BossRules.choose(3, 3, x -> false, null, 0.5));
        for (double roll = 0; roll < 1; roll += 0.05)
            assertNotEquals(KnightAttack.MAGIC_CUT, BossRules.choose(3, 3, x -> x != KnightAttack.MAGIC_CUT, null, roll));
    }

    @Test
    void lastPhaseRecoversFasterButWarnsTheSame() {
        for (KnightAttack a : KnightAttack.values()) {
            assertTrue(a.hit < a.total(1));
            assertEquals(a.total(1), a.total(2));
            assertTrue(a.total(3) > a.hit && a.total(3) < a.total(1));
        }
    }

    @Test
    void theGateOpensAfterTheConfiguredMinutes() {
        assertFalse(BossRules.gateYields(3 * 1200 - 1, 3));
        assertTrue(BossRules.gateYields(3 * 1200, 3));
        assertFalse(BossRules.gateYields(1_000_000, 0));                        // 0 = só abre no fim da luta
    }

    @Test
    void healthAboveTheGameLimitBecomesToughness() {
        assertEquals(1.0D, BossRules.toughness(800.0D, 1024.0D), 1.0E-9);
        assertEquals(1600.0D / 1024.0D, BossRules.toughness(1600.0D, 1024.0D), 1.0E-9);
        // 1600 de dano, de 100 em 100, esvaziam a barra de 1024
        float health = 1024.0F;
        for (int i = 0; i < 16; i++) health = BossRules.soften(health, health - 100.0F, 1600.0D / 1024.0D);
        assertEquals(0.0F, health, 0.01F);
        assertEquals(700.0F, BossRules.soften(800.0F, 700.0F, 1.0D), 1.0E-4F);
    }

    @Test
    void lateViewersSeeTheAttackWhereItIs() {
        assertEquals(0, BossRules.elapsed(100, 100));
        assertEquals(0, BossRules.elapsed(103, 100));       // atraso normal da rede: começa do começo, sem pular
        assertEquals(0, BossRules.elapsed(98, 100));
        assertEquals(20, BossRules.elapsed(120, 100));
    }
}
