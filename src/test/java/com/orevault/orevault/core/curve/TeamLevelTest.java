package com.orevault.orevault.core.curve;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.orevault.orevault.core.gen.OreBaseline;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** The team's level and its points (§4.3 "Skill point award", §11; E5-S4, #274; absorbs old #115's regression tests). */
class TeamLevelTest {
    /** §11: the curve's level for the pool or {@code level_reached}, whichever is higher; a lower curve takes nothing back. */
    @Test
    void theLevelIsTheHigherOfTheCurvesAndTheLevelReached() {
        assertEquals(4, TeamLevel.effective(4, 2));
        assertEquals(7, TeamLevel.effective(3, 7));
        assertEquals(0, TeamLevel.effective(0, 0));
    }

    @Test
    void crossingOneThresholdIsOneLevelAndFivePoints() {
        assertEquals(Optional.of(new TeamLevel.LevelUp(0, 1)), TeamLevel.crossing(0, 1));
        assertEquals(1, TeamLevel.crossing(0, 1).orElseThrow().levelsGained());
        assertEquals(5, TeamLevel.crossing(0, 1).orElseThrow().pointsGained());
    }

    /** Old #115: one gain past several thresholds pays every level it crosses, not only the next. */
    @Test
    void aGainAcrossSeveralThresholdsPaysEveryLevel() {
        TeamLevel.LevelUp up = TeamLevel.crossing(2, 6).orElseThrow();
        assertEquals(4, up.levelsGained());
        assertEquals(20, up.pointsGained());
        assertEquals(6, up.to());
    }

    /** No level-up when the curve's level has not passed the level reached, including after a curve change lowers it. */
    @Test
    void noLevelUpWithoutPassingTheLevelReached() {
        assertEquals(Optional.empty(), TeamLevel.crossing(3, 3));
        assertEquals(Optional.empty(), TeamLevel.crossing(5, 2));
    }

    /** Old #115: the pool is lifetime Resonance; a level-up is a threshold on it, and pool and level stay in step on a real curve. */
    @Test
    void thePoolIsNotResetOnALevelUp() {
        LevelCurve curve = LevelCurve.derive(OreBaseline.BASE, 100, 1.0);
        long pool = curve.thresholdThousandths(3) + 1;
        assertEquals(Optional.of(new TeamLevel.LevelUp(0, 3)), TeamLevel.crossing(0, curve.levelFor(pool)));
        long later = pool + curve.costThousandths(4);
        assertEquals(4, curve.levelFor(later), "the pool kept counting past level 3");
    }

    @Test
    void unspentPointsAreFivePerLevelLessThoseSpent() {
        assertEquals(0, TeamLevel.unspentPoints(0, 0));
        assertEquals(15, TeamLevel.unspentPoints(3, 0));
        assertEquals(11, TeamLevel.unspentPoints(3, 4));
        assertEquals(150, TeamLevel.unspentPoints(30, 0));
    }

    /** Spending more than the level gives is a bug in the caller (§11: unspent never negative). */
    @Test
    void refusesToGoNegative() {
        assertThrows(IllegalArgumentException.class, () -> TeamLevel.unspentPoints(1, 6));
        assertThrows(IllegalArgumentException.class, () -> TeamLevel.unspentPoints(-1, 0));
        assertThrows(IllegalArgumentException.class, () -> new TeamLevel.LevelUp(3, 3));
    }
}
