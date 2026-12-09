package com.orevault.orevault.core.tree;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/** Points from level (§4.3 step 2, §4.4; #274). */
class SkillPointsTest {
    @Test
    void fivePointsALevel() {
        assertEquals(0, SkillPoints.earned(0));
        assertEquals(20, SkillPoints.earned(4));
        assertEquals(150, SkillPoints.earned(TreeConstants.LEVEL_CAP));
    }

    @Test
    void unspentIsFiveALevelLessOwnedVisibleNodes() {
        assertEquals(15, SkillPoints.unspent(3, 0));
        assertEquals(11, SkillPoints.unspent(3, 4));
    }

    /** §4.4: a tree update can leave a team owning more than its level gives; the count goes below zero, it does not throw. */
    @Test
    void unspentCanBeNegative() {
        assertEquals(-1, SkillPoints.unspent(1, 6));
    }

    @Test
    void refusesNegativeInputs() {
        assertThrows(IllegalArgumentException.class, () -> SkillPoints.earned(-1));
        assertThrows(IllegalArgumentException.class, () -> SkillPoints.unspent(1, -1));
    }
}
