package com.orevault.orevault.debug;

import com.orevault.orevault.core.ore.Rarity;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * One player's per-minute pacing readout (S44; §4.3 "Pacing check", S11; #275): blocks broken by hand in their own team's
 * Vault, ore by rarity, and the Resonance their pickups put in the pool, printed each minute of server ticks. Pacing is
 * judged on ore an hour from these lines, and E5-S9's parser (#280) reads them, so the format is pinned by
 * {@code PacingSessionTest}.
 *
 * <p>Held in memory only and never persisted (S44): a restart ends every session. A minute is 1,200 server ticks, not wall
 * time, because break speed is counted in ticks; a lagging server mines fewer blocks a wall-clock hour, and that is the
 * server's pace, not the curve's. Every minute is printed, an empty one too, so the parser divides by the time that passed.
 * Resonance is the amount after team scaling, what the pool received; pacing is solo, where the two are the same.
 *
 * <p>Plain logic with no Minecraft types, so it runs in JUnit; {@link PacingReadout} feeds it. Main thread only.
 */
final class PacingSession {
    static final int TICKS_PER_MINUTE = 1_200;
    /** The first word of every line, after the debug tag; the parser matches on it. */
    static final String TOKEN = "pacing";
    static final String MINUTE_TOKEN = TOKEN + " minute";

    /** Why a session ended. The parser reads the id; a session ended by anything but a command may be cut short. */
    enum StopReason {
        COMMAND, LOGOUT, SERVER_STOP, TEAM_CHANGE;

        String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private final UUID player;
    private final UUID team;
    private final long startTick;
    private final Tally minute = new Tally();
    private final Tally total = new Tally();
    private long minuteStart;
    private int minutesPrinted;

    PacingSession(UUID player, UUID team, long startTick) {
        this.player = player;
        this.team = team;
        this.startTick = startTick;
        this.minuteStart = startTick;
    }

    UUID team() {
        return team;
    }

    String startLine(long poolThousandths, int curveLevel) {
        return TOKEN + " start " + who() + " tick=" + startTick + pool(poolThousandths, curveLevel);
    }

    /** A block the player broke by hand in their own team's Vault; {@code rarity} is null for anything not ore. */
    void broke(@Nullable Rarity rarity) {
        minute.broke(rarity);
        total.broke(rarity);
    }

    /** What one of the player's pickups put in the pool, after team scaling, in thousandths. */
    void collected(long pooledThousandths) {
        if (pooledThousandths < 0L) {
            throw new IllegalArgumentException("Resonance is never taken from the pool: " + pooledThousandths);
        }
        minute.resonance += pooledThousandths;
        total.resonance += pooledThousandths;
    }

    /** Whether the minute is over at this tick; the caller reads the pool only then. */
    boolean minuteDue(long tick) {
        return tick - minuteStart >= TICKS_PER_MINUTE;
    }

    /** The minute's line once 1,200 ticks have passed since the minute began, and the next minute starts from zero. */
    Optional<String> tick(long tick, long poolThousandths, int curveLevel) {
        if (!minuteDue(tick)) {
            return Optional.empty();
        }
        return Optional.of(closeMinute(tick, poolThousandths, curveLevel));
    }

    /** The part minute, when any of it has passed, then the session's totals. */
    List<String> stop(long tick, long poolThousandths, int curveLevel, StopReason reason) {
        List<String> lines = new ArrayList<>(2);
        if (tick > minuteStart) {
            lines.add(closeMinute(tick, poolThousandths, curveLevel));
        }
        lines.add(TOKEN + " stop " + who() + " reason=" + reason.id() + " ticks=" + (tick - startTick) + total.counts()
                + pool(poolThousandths, curveLevel));
        return lines;
    }

    private String closeMinute(long tick, long poolThousandths, int curveLevel) {
        minutesPrinted++;
        String line = MINUTE_TOKEN + "=" + minutesPrinted + " " + who() + " ticks=" + (tick - minuteStart) + minute.counts()
                + pool(poolThousandths, curveLevel);
        minute.clear();
        minuteStart = tick;
        return line;
    }

    private String who() {
        return "player=" + player + " team=" + team;
    }

    private static String pool(long poolThousandths, int curveLevel) {
        return " resonance_pool=" + poolThousandths + " curve_level=" + curveLevel;
    }

    /** Counts over a minute or a session. Resonance is in thousandths, as the pool stores it (ADR 0005 section 3). */
    private static final class Tally {
        private final Map<Rarity, Integer> ore = new EnumMap<>(Rarity.class);
        private int blocks;
        private long resonance;

        void broke(@Nullable Rarity rarity) {
            blocks++;
            if (rarity != null) {
                ore.merge(rarity, 1, Integer::sum);
            }
        }

        String counts() {
            int ores = ore.values().stream().mapToInt(Integer::intValue).sum();
            StringBuilder line = new StringBuilder(" blocks=").append(blocks).append(" ore=").append(ores);
            for (Rarity rarity : Rarity.values()) {
                line.append(' ').append(rarity.name().toLowerCase(Locale.ROOT)).append('=').append(ore.getOrDefault(rarity, 0));
            }
            return line.append(" resonance=").append(resonance).toString();
        }

        void clear() {
            ore.clear();
            blocks = 0;
            resonance = 0L;
        }
    }
}
