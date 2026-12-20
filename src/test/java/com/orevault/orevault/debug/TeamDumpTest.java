package com.orevault.orevault.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.orevault.orevault.data.TeamFields;
import java.util.OptionalLong;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** The lines the restart check reads (S44, #241); its lists match on them, so they are pinned here. */
class TeamDumpTest {
    private static final UUID TEAM = UUID.fromString("0000000b-0000-4000-8000-00000000000b");

    @Test
    void printsEveryStoredFieldWithThePoolInBothUnits() {
        TeamFields fields = new TeamFields(15_300L, 2, 1, OptionalLong.empty());
        assertEquals("team 0000000b-0000-4000-8000-00000000000b record=ok resonance_pool=15300 (15.3) level_reached=2 "
                + "vault_generation=1 disbanded_at=none curve_level=1", new TeamDump(TEAM, TeamDump.Record.OK, fields, "1").line());
    }

    @Test
    void printsADisbandTime() {
        TeamFields fields = new TeamFields(0L, 0, 0, OptionalLong.of(3_000_000_000L));
        assertEquals("team 0000000b-0000-4000-8000-00000000000b record=ok resonance_pool=0 (0) level_reached=0 "
                + "vault_generation=0 disbanded_at=3000000000 curve_level=0", new TeamDump(TEAM, TeamDump.Record.OK, fields, "0").line());
    }

    /**
     * A team with no file and a team whose file cannot be read both read as the defaults; the line keeps them apart so a
     * damaged file never reads as a fresh team (Architect, #241 C2a).
     */
    @Test
    void saysWhetherTheTeamHasARecord() {
        assertEquals("team 0000000b-0000-4000-8000-00000000000b record=none resonance_pool=0 (0) level_reached=0 "
                + "vault_generation=0 disbanded_at=none curve_level=0",
                new TeamDump(TEAM, TeamDump.Record.NONE, TeamFields.DEFAULTS, "0").line());
        assertEquals("team 0000000b-0000-4000-8000-00000000000b record=unreadable resonance_pool=0 (0) level_reached=0 "
                + "vault_generation=0 disbanded_at=none curve_level=0",
                new TeamDump(TEAM, TeamDump.Record.UNREADABLE, TeamFields.DEFAULTS, "0").line());
    }

    /** Thousandths shown as Resonance exactly, never through a double. */
    @Test
    void showsThousandthsAsResonanceExactly() {
        assertEquals("0.001", TeamDump.resonance(1L));
        assertEquals("12.5", TeamDump.resonance(12_500L));
        assertEquals("2.8", TeamDump.resonance(2_800L));
        assertEquals("1000", TeamDump.resonance(1_000_000L));
        assertEquals("9223372036854775.807", TeamDump.resonance(Long.MAX_VALUE));
    }

    /**
     * The curve's level for the pool is derived, never stored (§11), and printed after the stored fields so the restart
     * check's patterns read it last. Before the server has started there is no curve, and the line says so.
     */
    @Test
    void theCurveLevelComesLastAndCanBeUnknown() {
        assertEquals("team 0000000b-0000-4000-8000-00000000000b record=none resonance_pool=0 (0) level_reached=0 "
                + "vault_generation=0 disbanded_at=none curve_level=?",
                new TeamDump(TEAM, TeamDump.Record.NONE, TeamFields.DEFAULTS, TeamDump.UNKNOWN_LEVEL).line());
    }

    /** The token {@code team wipe} lets the pacing parser reject a session a wipe happened inside (#275, #280). */
    @Test
    void aWipeSaysWhatThePoolAndLevelWere() {
        TeamFields before = new TeamFields(15_300L, 2, 1, OptionalLong.empty());
        assertEquals("team wipe team=0000000b-0000-4000-8000-00000000000b was resonance_pool=15300 (15.3) level_reached=2; "
                + "now resonance_pool=0 level_reached=0 vault_generation=1", TeamDump.wiped(TEAM, before, before.withProgressWiped()));
    }

    /** The token {@code team grant} lets the pacing parser reject a session a grant happened inside (#279). */
    @Test
    void aGrantSaysWhatWasAddedAndEveryLevelItPaid() {
        TeamFields before = new TeamFields(15_300L, 1, 0, OptionalLong.empty());
        TeamFields after = new TeamFields(415_300L, 3, 0, OptionalLong.empty());
        assertEquals("team grant team=0000000b-0000-4000-8000-00000000000b added=400000 (400) resonance_pool=415300 (415.3) "
                + "level_reached=3 was=1 points=10", TeamDump.granted(TEAM, 400_000L, before, after));
    }
}
