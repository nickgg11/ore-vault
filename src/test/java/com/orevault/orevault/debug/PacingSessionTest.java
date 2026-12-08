package com.orevault.orevault.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.orevault.orevault.core.ore.Rarity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * The per-minute readout's counting and its lines (S44, §4.3 "Pacing check"; #275). E5-S9's parser (#280) reads these
 * lines, so their format is pinned here, and a change to it is a change to the parser.
 */
class PacingSessionTest {
    private static final UUID PLAYER = UUID.fromString("0000000a-0000-4000-8000-00000000000a");
    private static final UUID TEAM = UUID.fromString("0000000b-0000-4000-8000-00000000000b");
    private static final String WHO = "player=0000000a-0000-4000-8000-00000000000a team=0000000b-0000-4000-8000-00000000000b";

    private static PacingSession started() {
        return new PacingSession(PLAYER, TEAM, 1_000L);
    }

    @Test
    void theStartLineNamesTheTickAndThePool() {
        assertEquals("pacing start " + WHO + " tick=1000 resonance_pool=4500 curve_level=0",
                started().startLine(4_500L, 0));
    }

    @Test
    void nothingIsPrintedBeforeAMinuteHasPassed() {
        PacingSession session = started();
        for (long tick = 1_001L; tick < 2_200L; tick++) {
            assertEquals(Optional.empty(), session.tick(tick, 0L, 0), "tick " + tick);
        }
    }

    @Test
    void aMinuteIsTwelveHundredTicksAndCountsBlocksOreByRarityAndResonance() {
        PacingSession session = started();
        session.broke(null);
        session.broke(null);
        session.broke(Rarity.COMMON);
        session.broke(Rarity.UNCOMMON);
        session.broke(Rarity.RARE);
        session.broke(Rarity.COMMON);
        session.collected(2_000L);
        session.collected(12_500L);

        assertEquals(Optional.of("pacing minute=1 " + WHO + " ticks=1200 blocks=6 ore=4 common=2 uncommon=1 rare=1 "
                + "resonance=14500 resonance_pool=19000 curve_level=0"), session.tick(2_200L, 19_000L, 0));
    }

    @Test
    void eachMinuteStartsFromZeroAndAnEmptyMinuteIsStillPrinted() {
        PacingSession session = started();
        session.broke(Rarity.RARE);
        session.collected(12_500L);
        session.tick(2_200L, 12_500L, 0);

        assertEquals(Optional.of("pacing minute=2 " + WHO + " ticks=1200 blocks=0 ore=0 common=0 uncommon=0 rare=0 "
                + "resonance=0 resonance_pool=12500 curve_level=0"), session.tick(3_400L, 12_500L, 0));
    }

    /** The last minute is usually short; it is printed with its own length so the parser can weight it. */
    @Test
    void stopPrintsThePartMinuteThenTheTotals() {
        PacingSession session = started();
        session.broke(Rarity.COMMON);
        session.collected(2_000L);
        session.tick(2_200L, 2_000L, 0);
        session.broke(null);
        session.broke(Rarity.UNCOMMON);
        session.collected(5_000L);

        assertEquals(List.of(
                "pacing minute=2 " + WHO + " ticks=300 blocks=2 ore=1 common=0 uncommon=1 rare=0 resonance=5000 "
                        + "resonance_pool=120000 curve_level=1",
                "pacing stop " + WHO + " reason=command ticks=1500 blocks=3 ore=2 common=1 uncommon=1 rare=0 "
                        + "resonance=7000 resonance_pool=120000 curve_level=1"),
                session.stop(2_500L, 120_000L, 1, PacingSession.StopReason.COMMAND));
    }

    @Test
    void aStopOnAMinuteBoundaryPrintsNoEmptyPartMinute() {
        PacingSession session = started();
        session.tick(2_200L, 0L, 0);

        assertEquals(List.of("pacing stop " + WHO + " reason=logout ticks=1200 blocks=0 ore=0 common=0 uncommon=0 "
                + "rare=0 resonance=0 resonance_pool=0 curve_level=0"),
                session.stop(2_200L, 0L, 0, PacingSession.StopReason.LOGOUT));
    }

    @Test
    void theStopReasonsAreTheParsersTokens() {
        assertEquals(List.of("command", "logout", "server_stop", "team_change"),
                List.of(PacingSession.StopReason.values()).stream().map(PacingSession.StopReason::id).toList());
    }

    /** A negative amount can only be a bug in the caller: the pool is never lowered (§11). */
    @Test
    void refusesANegativeAmount() {
        assertThrows(IllegalArgumentException.class, () -> started().collected(-1L));
    }

    @Test
    void theMinuteLineStartsWithTheParsersToken() {
        PacingSession session = started();
        String line = session.tick(2_200L, 0L, 0).orElseThrow();
        assertTrue(line.startsWith(PacingSession.MINUTE_TOKEN + "=1 "), line);
    }
}
