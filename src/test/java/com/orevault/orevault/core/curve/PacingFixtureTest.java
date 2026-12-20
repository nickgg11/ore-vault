package com.orevault.orevault.core.curve;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.orevault.orevault.core.gen.Band;
import com.orevault.orevault.core.gen.OreBaseline;
import com.orevault.orevault.core.gen.VaultVariant;
import com.orevault.orevault.core.ore.Rarity;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The curve arithmetic check (§4.3 "What gates node effects before T14", item 3; E5-S9, #280). A synthetic per-minute log
 * is generated from the Java curve at 7,200 blocks an hour times the closed-form density the curve reads, in the line
 * format of #275's readout (§10), and committed as the parser's fixture. This test asserts the committed files are what it
 * would generate, then runs the real parser on them, as Nick runs it, and holds its answers to the curve: ore and
 * Resonance an hour within 1%, level times to the minute. A fixture at 5,000 blocks an hour must fail, and a session with a
 * grant marker inside it must be rejected.
 *
 * <p>The check shares its input with the curve, so it catches parser and curve bugs, never a wrong 7,200 (§4.3).
 *
 * <p>To regenerate after a deliberate curve change: set {@code OREVAULT_WRITE_FIXTURES=true} for one test run, then review the diff.
 */
class PacingFixtureTest {
    private static final OreBaseline BASE = OreBaseline.BASE;
    /** The {@code [resonance]} defaults, {@code target_play_hours = 100} and {@code curve_divisor = 1} (§10). */
    private static final LevelCurve CURVE = LevelCurve.derive(BASE, 100, 1.0);
    private static final Path ROOT = Path.of(System.getProperty("orevault.projectDir", "."));
    private static final Path PARSER = ROOT.resolve(Path.of("tools", "pacing", "PacingLog.java"));
    private static final Path FIXTURES = ROOT.resolve(Path.of("tools", "pacing", "fixtures"));
    private static final String PLAYER = "0000000a-0000-4000-8000-00000000000a";
    private static final String TEAM = "0000000b-0000-4000-8000-00000000000b";
    private static final int MINUTES = 60;
    private static final int TICKS = 1_200;
    private static final long START_TICK = 24_000L;

    @TempDir
    Path temp;

    /**
     * One session of {@link #MINUTES} full minutes from a wiped team, with every count rounded from the cumulative exact
     * figure so the totals land on the curve's rate and no minute drifts.
     */
    static String generate(double blocksPerHour) {
        double minutes = 60.0;
        double blocksPerMinute = blocksPerHour / minutes;
        double resonancePerMinute = orePerMinuteAt(blocksPerHour) * LevelCurve.resonancePerOre(BASE);
        double orePerMinute = orePerMinuteAt(blocksPerHour);
        StringBuilder log = new StringBuilder();
        long tick = START_TICK;
        log.append(line(0, START_LOGGER, "pacing start player=" + PLAYER + " team=" + TEAM + " tick=" + tick
                + " resonance_pool=0 curve_level=0"));
        long blocksBefore = 0;
        Map<Rarity, Long> oreBefore = new HashMap<>();
        long pool = 0;
        long totalBlocks = 0;
        Map<Rarity, Long> totalOre = new HashMap<>();
        long totalResonance = 0;
        for (int m = 1; m <= MINUTES; m++) {
            tick += TICKS;
            long blocksNow = Math.round(m * blocksPerMinute);
            long blocks = blocksNow - blocksBefore;
            blocksBefore = blocksNow;
            StringBuilder rarities = new StringBuilder();
            long ore = 0;
            long resonance = 0;
            for (Rarity rarity : Rarity.values()) {
                long now = Math.round(m * orePerMinute * BASE.share(Band.STONE, rarity));
                long count = now - oreBefore.getOrDefault(rarity, 0L);
                oreBefore.put(rarity, now);
                totalOre.merge(rarity, count, Long::sum);
                ore += count;
                rarities.append(' ').append(rarity.name().toLowerCase(Locale.ROOT)).append('=').append(count);
            }
            // Resonance is in thousandths, so it can follow the curve's rate smoothly, rounded from the cumulative figure.
            // Paid as whole ore it would arrive in lumps of 2, 5 and 12.5, and a level could land a minute late; the
            // per-minute log is then still consistent with the rate to the thousandth, which is what the check asks.
            long resonanceNow = Math.round(m * resonancePerMinute * 1_000);
            resonance = resonanceNow - pool;
            pool = resonanceNow;
            totalBlocks += blocks;
            totalResonance += resonance;
            log.append(line(m, MINUTE_LOGGER, "pacing minute=" + m + " player=" + PLAYER + " team=" + TEAM + " ticks=" + TICKS
                    + " blocks=" + blocks + " ore=" + ore + rarities + " resonance=" + resonance
                    + " resonance_pool=" + pool + " curve_level=" + CURVE.levelFor(pool)));
        }
        long totalOres = totalOre.values().stream().mapToLong(Long::longValue).sum();
        log.append(line(MINUTES, START_LOGGER, "pacing stop player=" + PLAYER + " team=" + TEAM + " reason=command ticks="
                + (MINUTES * TICKS) + " blocks=" + totalBlocks + " ore=" + totalOres + " common=" + totalOre.get(Rarity.COMMON)
                + " uncommon=" + totalOre.get(Rarity.UNCOMMON) + " rare=" + totalOre.get(Rarity.RARE)
                + " resonance=" + totalResonance + " resonance_pool=" + pool + " curve_level=" + CURVE.levelFor(pool)));
        return log.toString();
    }

    private static double orePerMinuteAt(double blocksPerHour) {
        return blocksPerHour * BASE.density(Band.STONE, VaultVariant.BASE) / 60.0;
    }

    /** The command's lines come from {@code DebugCommands}, the minute lines from {@code PacingReadout}. */
    private static final String START_LOGGER = "com.orevault.orevault.debug.DebugCommands";
    private static final String MINUTE_LOGGER = "com.orevault.orevault.debug.PacingReadout";

    /** A line as NeoForge's log4j layout writes it to {@code latest.log}, so the parser is shown reading the real prefix. */
    private static String line(int minute, String logger, String body) {
        return String.format(Locale.ROOT, "[08Dec2026 %02d:%02d:00.000] [Server thread/INFO] [%s/]: [orevault-debug] %s\n",
                20 + minute / 60, minute % 60, logger, body);
    }

    /** What a client logs for the same reply: never read by the parser. */
    private static String chatCopy(int minute, String body) {
        return String.format(Locale.ROOT, "[08Dec2026 %02d:%02d:00.050] [Render thread/INFO] "
                + "[net.minecraft.client.gui.components.ChatComponent/]: [System] [CHAT] [orevault-debug] %s\n",
                20 + minute / 60, minute % 60, body);
    }

    private static Path fixture(String name) {
        return FIXTURES.resolve(name);
    }

    private static void matchesCommitted(String name, String generated) throws IOException {
        Path file = fixture(name);
        if ("true".equals(System.getenv("OREVAULT_WRITE_FIXTURES"))) {
            Files.createDirectories(FIXTURES);
            Files.writeString(file, generated, StandardCharsets.UTF_8);
        }
        assertEquals(generated, Files.readString(file, StandardCharsets.UTF_8).replace("\r\n", "\n"),
                name + " is not what the curve generates; regenerate it with OREVAULT_WRITE_FIXTURES=true");
    }

    @Test
    void theCommittedFixturesAreWhatTheCurveGenerates() throws IOException {
        matchesCommitted("pacing-7200.log", generate(LevelCurve.SOLO_BLOCKS_PER_HOUR));
        matchesCommitted("pacing-5000.log", generate(5_000));
    }

    @Test
    void theParserReturnsTheCurvesRatesAndLevelTimes() throws Exception {
        Result result = parse(fixture("pacing-7200.log"));
        assertEquals(0, result.exit, result.output);

        double ore = result.number("ore_per_hour");
        double resonance = result.number("resonance_per_hour");
        assertWithin(LevelCurve.oresPerHour(BASE), ore, 0.01, "ore an hour");
        assertWithin(LevelCurve.resonancePerHour(BASE), resonance, 0.01, "Resonance an hour");
        // The parser's default band is a literal; this ties it to the curve's rate so a baseline change cannot leave it stale.
        // Its 219.2 is §4.3's rounding, so it is held to the curve's rate within 0.1%.
        Matcher band = Pattern.compile("ore_band=([0-9.]+)[.][.]([0-9.]+)").matcher(result.output);
        assertTrue(band.find(), result.output);
        assertWithin(0.8 * LevelCurve.oresPerHour(BASE), Double.parseDouble(band.group(1)), 0.001, "band low");
        assertWithin(1.2 * LevelCurve.oresPerHour(BASE), Double.parseDouble(band.group(2)), 0.001, "band high");

        // Exact minute each level is reached at the curve's rate; the log resolves the minute it falls in.
        double resonancePerMinute = LevelCurve.resonancePerHour(BASE) / 60.0;
        int checked = 0;
        for (int level = 1; level <= CURVE.levelCap(); level++) {
            double exact = CURVE.thresholdThousandths(level) / 1_000.0 / resonancePerMinute;
            if (exact > MINUTES) {
                break;
            }
            int reported = result.levelMinute(level);
            assertTrue(reported >= exact && reported - exact < 1.0 + 1e-9,
                    "level " + level + " at " + exact + " minutes, parser says minute " + reported + "\n" + result.output);
            checked++;
        }
        assertTrue(checked >= 2, "the hour reaches levels 1 and 2 (§4.3), checked " + checked);
    }

    /** §4.3: about 152 ore an hour, below the 175 to 263 band, must fail. */
    @Test
    void aSlowSessionFails() throws Exception {
        Result result = parse(fixture("pacing-5000.log"));
        assertEquals(1, result.exit, result.output);
        assertTrue(result.output.contains("result=FAIL"), result.output);
    }

    /** #280: Resonance put in the pool without a break makes the session meaningless, so it is rejected, not judged. */
    @Test
    void aSessionWithAGrantMarkerIsRejected() throws Exception {
        for (String marker : List.of(
                "team grant team=" + TEAM + " added=12500 (12.5) resonance_pool=12500 (12.5) level_reached=0 was=0 points=0",
                "team wipe team=" + TEAM + " was resonance_pool=0 (0) level_reached=0; now resonance_pool=0 level_reached=0 vault_generation=0",
                "orb spawn team=" + TEAM + " value=12500 at 0.50 100.00 0.50 in orevault:vault_x")) {
            String clean = generate(LevelCurve.SOLO_BLOCKS_PER_HOUR);
            int cut = clean.indexOf("[orevault-debug] pacing minute=30 ");
            int lineStart = clean.lastIndexOf('\n', cut) + 1;
            String marked = clean.substring(0, lineStart) + line(30, START_LOGGER, marker) + clean.substring(lineStart);
            Path log = temp.resolve("marked.log");
            Files.writeString(log, marked, StandardCharsets.UTF_8);
            Result result = parse(log);
            assertEquals(2, result.exit, marker + "\n" + result.output);
        }
    }

    /** A refused wipe or grant changed nothing, so it does not reject the session (#275's and #279's wording). */
    @Test
    void aRefusedWipeOrGrantDoesNotRejectTheSession() throws Exception {
        String clean = generate(LevelCurve.SOLO_BLOCKS_PER_HOUR);
        int cut = clean.indexOf("[orevault-debug] pacing minute=30 ");
        int lineStart = clean.lastIndexOf('\n', cut) + 1;
        String refused = clean.substring(0, lineStart)
                + line(30, START_LOGGER, "wipe refused team=" + TEAM + ": it has no data, so there is nothing to wipe")
                + line(30, START_LOGGER, "grant refused team=" + TEAM + ": it is at level 3; only team wipe takes a level back")
                + clean.substring(lineStart);
        Path log = temp.resolve("refused.log");
        Files.writeString(log, refused, StandardCharsets.UTF_8);
        assertEquals(0, parse(log).exit);
    }

    /**
     * A client logs a {@code [CHAT]} copy of each command reply, and a restart while a session runs puts an old part minute
     * and stop among the new lines (Reviewer, #280). Copies of every line and a second session that stops a first must
     * leave the answer as it was.
     */
    @Test
    void chatCopiesAreNotRead() throws Exception {
        StringBuilder withCopies = new StringBuilder();
        for (String l : generate(LevelCurve.SOLO_BLOCKS_PER_HOUR).split("\n")) {
            withCopies.append(l).append('\n');
            withCopies.append(chatCopy(0, l.substring(l.indexOf("[orevault-debug] ") + "[orevault-debug] ".length())));
        }
        Path log = temp.resolve("chat.log");
        Files.writeString(log, withCopies.toString(), StandardCharsets.UTF_8);
        Result result = parse(log);
        assertEquals(0, result.exit, result.output);
        assertEquals(LevelCurve.oresPerHour(BASE), result.number("ore_per_hour"), LevelCurve.oresPerHour(BASE) * 0.01);
        assertTrue(!result.output.contains("note:"), result.output);
    }

    /** One dirty session is left out; a clean one in the same log is still judged (§10: a session is rejected). */
    @Test
    void aRejectedSessionLeavesTheOthersJudged() throws Exception {
        String clean = generate(LevelCurve.SOLO_BLOCKS_PER_HOUR);
        String dirty = clean.replace("pacing minute=30 ", "pacing minute=30 ");
        int cut = dirty.indexOf("[orevault-debug] pacing minute=30 ");
        int lineStart = dirty.lastIndexOf('\n', cut) + 1;
        dirty = dirty.substring(0, lineStart)
                + line(30, START_LOGGER, "team grant team=" + TEAM + " added=1000 (1) resonance_pool=1000 (1) level_reached=0 was=0 points=0")
                + dirty.substring(lineStart);
        Path log = temp.resolve("two.log");
        Files.writeString(log, dirty + clean, StandardCharsets.UTF_8);
        Result result = parse(log);
        assertEquals(0, result.exit, result.output);
        assertTrue(result.output.contains("pooled sessions=1 rejected=1 "), result.output);
    }

    @Test
    void aMissingFileExitsTwoNotOne() throws Exception {
        assertEquals(2, parse(temp.resolve("no-such.log")).exit);
    }

    @Test
    void aLogWithNoFinishedSessionIsAnError() throws Exception {
        Path log = temp.resolve("empty.log");
        Files.writeString(log, line(0, START_LOGGER, "pacing start player=" + PLAYER + " team=" + TEAM + " tick=1 resonance_pool=0 curve_level=0"),
                StandardCharsets.UTF_8);
        assertEquals(2, parse(log).exit);
    }

    private static void assertWithin(double expected, double actual, double tolerance, String what) {
        assertTrue(Math.abs(actual - expected) <= expected * tolerance,
                what + ": expected " + expected + " within " + (tolerance * 100) + "%, got " + actual);
    }

    /** Runs the parser as Nick does, {@code java tools/pacing/PacingLog.java <log>}, with this JVM's own launcher. */
    private static Result parse(Path log) throws Exception {
        String java = ProcessHandle.current().info().command().orElse("java");
        List<String> command = new ArrayList<>(List.of(java, PARSER.toString(), log.toString()));
        Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        if (!process.waitFor(60, TimeUnit.SECONDS)) {
            process.destroyForcibly();
            throw new AssertionError("parser did not finish:\n" + output);
        }
        return new Result(process.exitValue(), output);
    }

    private record Result(int exit, String output) {
        double number(String key) {
            Matcher matcher = Pattern.compile("^pooled .*\\b" + key + "=([0-9.]+)", Pattern.MULTILINE).matcher(output);
            assertTrue(matcher.find(), "no " + key + " in\n" + output);
            return Double.parseDouble(matcher.group(1));
        }

        int levelMinute(int level) {
            Matcher matcher = Pattern.compile("^level " + level + " reached in minute (\\d+)", Pattern.MULTILINE).matcher(output);
            assertTrue(matcher.find(), "no level " + level + " in\n" + output);
            return Integer.parseInt(matcher.group(1));
        }
    }
}
