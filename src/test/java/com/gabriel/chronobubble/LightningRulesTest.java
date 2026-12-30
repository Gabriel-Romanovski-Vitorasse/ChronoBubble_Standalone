package com.gabriel.chronobubble;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LightningRulesTest {
    @Test
    void eachChargedTargetCrossedShortensTheDashCooldownUpToTheLimit() {
        assertEquals(60, LightningRules.dashCooldown(60, 0, 20, 60));
        assertEquals(20, LightningRules.dashCooldown(60, 2, 20, 60));
        assertEquals(40, LightningRules.dashCooldown(100, 9, 20, 60));
        assertEquals(0, LightningRules.dashCooldown(30, 3, 20, 60));
    }

    @Test
    void theMantleShockOnlyJoinsAPunchThatCounts() {
        assertTrue(LightningRules.punchCounts(0));
        assertTrue(LightningRules.punchCounts(10));
        assertFalse(LightningRules.punchCounts(11));
        assertFalse(LightningRules.punchCounts(20));
    }

    @Test
    void theStaticMarkIsNotSpentAndBelongsToOneMage() {
        CrackBook<String> marks = new CrackBook<>();
        marks.crack("a", "z", 80);
        assertTrue(marks.has("a", "z", 79));
        assertTrue(marks.has("a", "z", 79));
        assertFalse(marks.has("b", "z", 10));
        assertFalse(marks.has("a", "z", 80));
    }

    @Test
    void marksAreDroppedByOwnerAndTargetTogether() {
        CrackBook<String> marks = new CrackBook<>();
        marks.crack("a", "z", 80);
        marks.crack("b", "z", 80);
        marks.removeIf((owner, target) -> owner.equals("a") && target.equals("z"));
        assertFalse(marks.has("a", "z", 1));
        assertTrue(marks.has("b", "z", 1));
    }
}
