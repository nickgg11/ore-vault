package com.orevault.orevault.core.tree;

/**
 * Points from level (§4.3 step 2, §4.4; ADR 0001's {@code core.tree} row). In {@code core.tree} so the buy rules (E8a-S5,
 * #220) and the award (#274) read one rule. Derived, never stored (§11).
 */
public final class SkillPoints {
    private SkillPoints() {
    }

    /** Points a team has earned over {@code levels} levels: five a level. */
    public static int earned(int levels) {
        if (levels < 0) {
            throw new IllegalArgumentException("negative levels " + levels);
        }
        return levels * TreeConstants.POINTS_PER_LEVEL;
    }

    /**
     * Five a level less the visible nodes owned (§4.4). It can be below zero: a later version of the tree can leave a team
     * owning more than its level gives, and buying is then blocked until it is positive again (§4.4, ADR 0006
     * {@code no_points}). Until the owned set exists (E6-S3, #251), callers pass 0.
     */
    public static int unspent(int level, int ownedVisibleNodes) {
        if (ownedVisibleNodes < 0) {
            throw new IllegalArgumentException("negative owned count " + ownedVisibleNodes);
        }
        return earned(level) - ownedVisibleNodes;
    }
}
