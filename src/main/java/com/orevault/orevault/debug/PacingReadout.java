package com.orevault.orevault.debug;

import com.orevault.orevault.core.mining.BreakContext;
import com.orevault.orevault.data.LevelCurves;
import com.orevault.orevault.data.OreVaultTeamData;
import com.orevault.orevault.team.TeamHelper;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The live half of the S44 per-minute readout (#275): which players have a {@link PacingSession} running, fed by the drop
 * pipeline and the award through the root package, because {@code debug} may not import {@code mining} (ADR 0001). The
 * minute lines go to {@code latest.log} only; a line a minute in chat would be in the way of the session it measures.
 *
 * <p>A session is started and stopped by {@code /orevault pacing}, behind the debug flag, and ends on its own when the
 * player logs out, the server stops or the player changes team, each with its reason in the stop line. Nothing here is saved. Main thread only: the
 * break, the pickup, the tick and the commands all run on the server thread.
 */
public final class PacingReadout {
    private static final Logger LOG = LoggerFactory.getLogger(PacingReadout.class);
    private static final String TAG = "[orevault-debug] ";
    private static final Map<UUID, PacingSession> SESSIONS = new HashMap<>();

    private PacingReadout() {
    }

    /** Called once from the mod constructor. Gameplay events, so the game bus (rule 3). */
    public static void register() {
        NeoForge.EVENT_BUS.addListener(PacingReadout::onServerTick);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                stop(player.level().getServer(), player.getUUID(), PacingSession.StopReason.LOGOUT).forEach(PacingReadout::log);
            }
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppingEvent event) -> {
            for (UUID player : List.copyOf(SESSIONS.keySet())) {
                stop(event.getServer(), player, PacingSession.StopReason.SERVER_STOP).forEach(PacingReadout::log);
            }
        });
    }

    /**
     * Starts a session for the player, in their current team, and returns its start line. A session already running is
     * stopped first, with its lines in the log, so a second start never doubles the counts.
     */
    static List<String> start(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        List<String> lines = new ArrayList<>(stop(server, player.getUUID(), PacingSession.StopReason.COMMAND));
        UUID team = TeamHelper.teamId(player);
        PacingSession session = new PacingSession(player.getUUID(), team, server.getTickCount());
        SESSIONS.put(player.getUUID(), session);
        long pool = pool(server, team);
        lines.add(session.startLine(pool, curveLevel(pool)));
        return lines;
    }

    /** The session's last lines, or none when the player had no session. */
    static List<String> stop(MinecraftServer server, UUID player, PacingSession.StopReason reason) {
        PacingSession session = SESSIONS.remove(player);
        if (session == null) {
            return List.of();
        }
        long pool = pool(server, session.team());
        return session.stop(server.getTickCount(), pool, curveLevel(pool), reason);
    }

    /**
     * A break the pipeline worked out. Counted only when it was by hand, by a member, in the Vault of the team the session
     * started in: pacing measures one player mining their own Vault (§4.3), and a machine or another team's Vault is not that.
     */
    public static void broke(UUID player, BreakContext context) {
        PacingSession session = SESSIONS.get(player);
        if (session != null && context.member() && session.team().equals(context.vaultTeam())) {
            session.broke(context.rarity());
        }
    }

    /** What a pickup put in the pool, after team scaling; counted for the collector's session if it is in that team. */
    public static void collected(UUID collector, UUID team, long pooledThousandths) {
        PacingSession session = SESSIONS.get(collector);
        if (session != null && session.team().equals(team)) {
            session.collected(pooledThousandths);
        }
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        if (SESSIONS.isEmpty()) {
            return;
        }
        MinecraftServer server = event.getServer();
        long tick = server.getTickCount();
        for (UUID id : List.copyOf(SESSIONS.keySet())) {
            PacingSession session = SESSIONS.get(id);
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player != null && !TeamHelper.teamId(player).equals(session.team())) {
                // Nothing the player does counts once they leave the session's team; end it rather than log empty minutes.
                stop(server, id, PacingSession.StopReason.TEAM_CHANGE).forEach(PacingReadout::log);
            } else if (session.minuteDue(tick)) {
                long pool = pool(server, session.team());
                session.tick(tick, pool, curveLevel(pool)).ifPresent(PacingReadout::log);
            }
        }
    }

    private static long pool(MinecraftServer server, UUID team) {
        return OreVaultTeamData.read(server, team).resonancePool();
    }

    /** The curve's level for the pool. The curve is published at server start, before anyone can run a command. */
    private static int curveLevel(long pool) {
        return LevelCurves.isPublished() ? LevelCurves.require().levelFor(pool) : 0;
    }

    private static void log(String line) {
        LOG.info("{}{}", TAG, line);
    }
}
