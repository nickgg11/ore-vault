package com.orevault.orevault.core.curve;

import com.orevault.orevault.core.tree.TreeConstants;
import java.util.Optional;

/**
 * The team's level and skill points as derived values (§4.3 "Skill point award", §11 "Nothing derived is stored"; E5-S4,
 * #274). The level is the curve's level for the pool or {@code level_reached}, whichever is higher: {@code level_reached} is
 * stored so a {@code curve_divisor} change never takes a level, or the points it paid, back. Points are
 * {@link TreeConstants#POINTS_PER_LEVEL} a level, so a gain that crosses several thresholds pays every level it crosses
 * (old #115), and the pool is never reset on a level-up.
 *
 * <p>Pure, so the award and the Tome read one rule (Architect, #264 review).
 */
public final class TeamLevel {
    private TeamLevel() {
    }

    /** A rise in the team's level, from the level reached before to the curve's level after a gain. */
    public record LevelUp(int from, int to) {
        public LevelUp {
            if (from < 0 || to <= from) {
                throw new IllegalArgumentException("no level-up from " + from + " to " + to);
            }
        }

        public int levelsGained() {
            return to - from;
        }

        public int pointsGained() {
            return levelsGained() * TreeConstants.POINTS_PER_LEVEL;
        }
    }

    /** The team's level (§11). */
    public static int effective(int curveLevel, int levelReached) {
        return Math.max(curveLevel, levelReached);
    }

    /** The level-up a gain makes, or empty when the curve's level has not passed the level reached. */
    public static Optional<LevelUp> crossing(int levelReached, int curveLevelAfter) {
        return curveLevelAfter > levelReached ? Optional.of(new LevelUp(levelReached, curveLevelAfter)) : Optional.empty();
    }

    /**
     * Points the team can still spend: five a level less those spent (§4.3 step 2). Spending arrives with the buy rules
     * (E8a-S5, #220) and the owned set (E6-S3, #251); until then every caller passes 0.
     *
     * @throws IllegalArgumentException for a negative level or more spent than the level gives, which only a bug makes
     */
    public static int unspentPoints(int level, int pointsSpent) {
        int earned = level * TreeConstants.POINTS_PER_LEVEL;
        if (level < 0 || pointsSpent < 0 || pointsSpent > earned) {
            throw new IllegalArgumentException("level " + level + " gives " + earned + " points, " + pointsSpent + " spent");
        }
        return earned - pointsSpent;
    }
}
