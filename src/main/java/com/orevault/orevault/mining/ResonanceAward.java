package com.orevault.orevault.mining;

import com.orevault.orevault.core.curve.TeamLevel;
import com.orevault.orevault.core.curve.TeamScaling;
import com.orevault.orevault.core.mining.GainLine;
import com.orevault.orevault.data.LevelCurves;
import com.orevault.orevault.data.OreVaultTeamData;
import com.orevault.orevault.team.TeamHelper;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The one path into the team pool (§4.2), and so the one place a team levels up (§4.3, #274). The sync lands here with E7
 * and the Hoarder multiplier with #347. Main thread only: an orb pays inside the collecting player's server tick.
 */
public final class ResonanceAward {
    private static final Logger LOG = LoggerFactory.getLogger(ResonanceAward.class);
    /** "Level %1$s: %2$s skill points. Open the Tome of the Deep Seam." (§4.3, #274). */
    public static final String LEVEL_UP_KEY = "message.orevault.level_up";
    private static volatile BooleanSupplier logGains = () -> false;
    private static volatile CollectionObserver collections = (collector, team, pooled) -> { };
    private static boolean collectionsSet;

    /** Told what each pickup put in the pool: the S44 pacing readout (#275), wired by the root. */
    @FunctionalInterface
    public interface CollectionObserver {
        void collected(UUID collector, UUID team, long pooledThousandths);
    }

    private ResonanceAward() {
    }

    /**
     * Hands over the reader of {@code debug.log_resonance_gain} (§10), read on each pickup so a change takes effect at
     * once. A supplier because {@code mining} may not import {@code config} (ADR 0001). Called once from the mod constructor.
     */
    public static void logGainsWhen(BooleanSupplier enabled) {
        logGains = enabled;
    }

    /**
     * §4.3 "Skill point award": one line to every online member naming the level and the points it brought, and where to
     * spend them. An overlay message until the Tome's toast arrives with E7 (#274). A gain across several levels is one
     * line naming the level reached and every point gained.
     */
    private static void announce(UUID team, TeamLevel.LevelUp up) {
        Component line = Component.translatable(LEVEL_UP_KEY, up.to(), up.pointsGained());
        for (ServerPlayer member : TeamHelper.onlineMembers(team)) {
            member.sendOverlayMessage(line);
        }
        LOG.info("Team {} reached level {} from {} (+{} skill points)", team, up.to(), up.from(), up.pointsGained());
    }

    /**
     * Hands over the S44 pacing readout (#275). An observer, because {@code mining} may not import {@code debug}
     * (ADR 0001). Told after the pool is paid, 0 included, and changes nothing. Called once from the mod constructor.
     */
    public static void observeCollections(CollectionObserver observer) {
        if (collectionsSet) {
            throw new IllegalStateException("the collection observer is set once; a second would drop the first");
        }
        collectionsSet = true;
        collections = observer;
    }

    /**
     * Pays a team. A disbanded team is paid nothing. A team with no file yet is paid, and its file created: that is every
     * team's first orb (ADR 0005 section 10, amended 2026-11-25).
     *
     * <p>The amount is scaled by team size ({@link TeamScaling#poolGainThousandths}), which rounds once, half up, in
     * integers: 1 thousandth on a team of three is 0.4 and adds nothing, on a team of two it is 0.55 and adds 1. An amount
     * that rounds to 0 writes nothing.
     *
     * @param collector the member who touched the orb; never a fake player
     * @param valueThousandths the orb's value before team scaling, never negative
     * @param orbCount the orbs merged into this one, for the gain log
     */
    public static void collect(ServerPlayer collector, UUID team, long valueThousandths, int orbCount) {
        MinecraftServer server = collector.level().getServer();
        int teamSize = TeamHelper.size(team);
        long scaled = pay(server, team, TeamScaling.poolGainThousandths(valueThousandths, teamSize));
        collections.collected(collector.getUUID(), team, scaled);
        if (logGains.getAsBoolean()) {
            LOG.info("{}", new GainLine(team, collector.getUUID(), orbCount, valueThousandths, teamSize, scaled).line());
        }
    }

    /**
     * Puts an amount already scaled into the pool and pays every level it crosses (§4.3). Apart from {@link #collect} only
     * the debug {@code team grant} and {@code team level} call it (#279), so a granted level is a mined level: the same
     * {@code level_reached}, points and line to the members. The collection observer is not told, because nobody picked
     * anything up.
     *
     * @param pooledThousandths what enters the pool, never negative
     * @return the amount paid, or 0 for a disbanded team; the pool itself stops at the top of a long
     */
    public static long pay(MinecraftServer server, UUID team, long pooledThousandths) {
        if (pooledThousandths == 0L || OreVaultTeamData.read(server, team).disbandedAt().isPresent()) {
            return 0L;
        }
        OreVaultTeamData data = OreVaultTeamData.forWrite(server, team);
        long pool = data.addResonance(pooledThousandths);
        data.raiseLevelTo(LevelCurves.require().levelFor(pool)).ifPresent(up -> announce(team, up));
        return pooledThousandths;
    }
}
