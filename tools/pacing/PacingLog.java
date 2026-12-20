import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the S44 per-minute pacing readout out of a {@code latest.log} and reports blocks, ore and Resonance an hour and the
 * minute each level was reached (§4.3 "Pacing check", S11; E5-S9, #280). The line format is #275's, given in spec §10.
 *
 * <p>Run from the repository root with JDK 25, no build needed:
 *
 * <pre>
 * java tools/pacing/PacingLog.java run/logs/latest.log
 * java tools/pacing/PacingLog.java run/logs/latest.log --expect-ore 184.7
 * </pre>
 *
 * <p>Every finished session in the log is read, and they are pooled (S11 allows two 30-minute sessions). Pacing is judged
 * on ore an hour against ±20% of the expected figure: 219.2 by default, the stone band's average (§4.3); pass a named
 * layer's figure from §4.3's table with {@code --expect-ore}. An hour is 72,000 server ticks.
 *
 * <p>A session with {@code team grant}, {@code team wipe} or {@code orb spawn} for its team inside it is rejected and
 * left out of the pool, since each moves the pool without a break; the other sessions are still judged. A refused wipe or
 * grant logs {@code wipe refused} or {@code grant refused} and does not count. Only the mod's own lines are read, never a client's {@code [CHAT]} copy.
 *
 * <p>Exit codes: 0 inside the band; 1 outside it; 2 when nothing can be judged: no session left after rejection, a
 * malformed line, a minute total that disagrees with the stop line, or a crash such as a wrong path.
 *
 * <p>Test: {@code PacingFixtureTest} runs this file on fixtures generated from the Java curve. Removed with the rest of the
 * playtest instrumentation at T14.
 */
public final class PacingLog {
    static final String TAG = "[orevault-debug] ";
    /**
     * Only the mod's own log lines count. A client logs a {@code [CHAT]} copy of every command reply, and a console's reply
     * is echoed by Minecraft's logger, both possibly before or after the original, so a copy would count a minute twice.
     */
    private static final Pattern OWN_LINE = Pattern.compile(
            "\\[com\\.orevault\\.orevault\\.debug\\.(?:PacingReadout|DebugCommands)/\\]: \\[orevault-debug\\] (.*)$");
    static final double TICKS_PER_HOUR = 72_000.0;
    static final double DEFAULT_EXPECTED_ORE = 219.2;
    static final double BAND = 0.20;
    static final List<String> MARKERS = List.of("team grant team=", "team wipe team=", "orb spawn ");
    private static final Pattern FIELD = Pattern.compile("(\\w+)=(\\S+)");

    private PacingLog() {
    }

    /** One player's session, summed from its minute lines. */
    static final class Session {
        final String player;
        final String team;
        final int startLevel;
        long ticks;
        long blocks;
        long ore;
        long resonance;
        String reason;
        String rejected;
        Map<String, String> stop;
        final Map<Integer, Integer> levelMinutes = new LinkedHashMap<>();
        int minutes;

        Session(String player, String team, int startLevel) {
            this.player = player;
            this.team = team;
            this.startLevel = startLevel;
        }
    }

    public static void main(String[] args) {
        Thread.setDefaultUncaughtExceptionHandler(PacingLog::crashToTwo);
        if (args.length == 0) {
            System.out.println("usage: java tools/pacing/PacingLog.java <latest.log> [--expect-ore <ore an hour>]");
            System.exit(2);
        }
        double expectedOre = DEFAULT_EXPECTED_ORE;
        for (int i = 1; i < args.length; i++) {
            if (args[i].equals("--expect-ore") && i + 1 < args.length) {
                try {
                    expectedOre = Double.parseDouble(args[++i]);
                } catch (NumberFormatException e) {
                    crashToTwo(Thread.currentThread(), e);
                }
            } else {
                System.out.println("unknown argument " + args[i]);
                System.exit(2);
            }
        }
        List<String> lines;
        try {
            lines = Files.readAllLines(Path.of(args[0]), StandardCharsets.UTF_8);
        } catch (IOException | RuntimeException e) {
            crashToTwo(Thread.currentThread(), e);
            return;
        }
        System.exit(run(lines, expectedOre));
    }

    /** Any crash exits 2, never 1, which means outside the band: a script reading the code must not take one for the other. */
    private static void crashToTwo(Thread thread, Throwable error) {
        System.out.println("error: " + error);
        System.out.println("result=REJECTED");
        System.exit(2);
    }

    static int run(List<String> lines, double expectedOre) {
        Map<String, Session> open = new HashMap<>();
        List<Session> finished = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        int number = 0;
        for (String raw : lines) {
            number++;
            Matcher own = OWN_LINE.matcher(raw);
            if (!own.find()) {
                continue;
            }
            String body = own.group(1).trim();
            for (String marker : MARKERS) {
                if (body.startsWith(marker)) {
                    String team = fields(body).get("team");
                    for (Session session : open.values()) {
                        if (session.team.equals(team) && session.rejected == null) {
                            session.rejected = "line " + number + ": " + body;
                        }
                    }
                }
            }
            if (!body.startsWith("pacing ")) {
                continue;
            }
            Map<String, String> f = fields(body);
            String player = f.get("player");
            if (player == null || f.get("team") == null) {
                errors.add("line " + number + " has no player or team: " + body);
                continue;
            }
            try {
                if (body.startsWith("pacing start ")) {
                    Session previous = open.put(player, new Session(player, f.get("team"), integer(f, "curve_level")));
                    if (previous != null) {
                        System.out.println("note: session of " + player + " started again before it stopped; the first is dropped");
                    }
                } else if (body.startsWith("pacing minute=")) {
                    Session session = open.get(player);
                    if (session == null) {
                        continue; // a minute of a session whose start is not in this log
                    }
                    session.minutes++;
                    session.ticks += count(f, "ticks");
                    session.blocks += count(f, "blocks");
                    session.ore += count(f, "ore");
                    session.resonance += count(f, "resonance");
                    int level = integer(f, "curve_level");
                    int minute = (int) Math.ceil(session.ticks / 1_200.0);
                    for (int l = session.startLevel + 1; l <= level; l++) {
                        session.levelMinutes.putIfAbsent(l, minute);
                    }
                } else if (body.startsWith("pacing stop ")) {
                    Session session = open.remove(player);
                    if (session == null) {
                        continue;
                    }
                    session.reason = f.get("reason");
                    session.stop = f;
                    finished.add(session);
                }
            } catch (NumberFormatException | NullPointerException e) {
                errors.add("line " + number + " is malformed: " + body);
            }
        }
        for (Session session : open.values()) {
            System.out.println("note: session of " + session.player + " has no stop line and is left out");
        }
        for (Session session : finished) {
            check(session, "ticks", session.ticks, errors);
            check(session, "blocks", session.blocks, errors);
            check(session, "ore", session.ore, errors);
            check(session, "resonance", session.resonance, errors);
        }
        return report(finished, errors, expectedOre);
    }

    private static void check(Session session, String key, long summed, List<String> errors) {
        String stated = session.stop.get(key);
        if (stated == null || Long.parseLong(stated) != summed) {
            errors.add("session of " + session.player + ": minute lines sum to " + key + "=" + summed + ", stop line says "
                    + stated);
        }
    }

    private static int report(List<Session> sessions, List<String> errors, double expectedOre) {
        int rejected = 0;
        long ticks = 0;
        long blocks = 0;
        long ore = 0;
        long resonance = 0;
        int index = 0;
        for (Session s : sessions) {
            index++;
            double hours = s.ticks / TICKS_PER_HOUR;
            System.out.println(String.format(Locale.ROOT,
                    "session %d player=%s team=%s reason=%s minutes=%.2f blocks=%d ore=%d resonance=%.3f "
                            + "blocks_per_hour=%.1f ore_per_hour=%.2f resonance_per_hour=%.2f start_level=%d",
                    index, s.player, s.team, s.reason, s.ticks / 1_200.0, s.blocks, s.ore, s.resonance / 1_000.0,
                    perHour(s.blocks, hours), perHour(s.ore, hours), perHour(s.resonance, hours) / 1_000.0, s.startLevel));
            if (s.startLevel > 0) {
                System.out.println("note: session " + index + " started at level " + s.startLevel
                        + ", not from a wiped team; its level times are not from zero");
            }
            s.levelMinutes.forEach((level, minute) ->
                    System.out.println("level " + level + " reached in minute " + minute + " (session " + s.player + ")"));
            if (s.rejected != null) {
                System.out.println("rejected: session " + index + " has a pool change without a break inside it, " + s.rejected);
                rejected++;
                continue;
            }
            ticks += s.ticks;
            blocks += s.blocks;
            ore += s.ore;
            resonance += s.resonance;
        }
        errors.forEach(error -> System.out.println("error: " + error));
        if (!errors.isEmpty() || ticks == 0) {
            if (sessions.isEmpty()) {
                System.out.println("error: no finished pacing session in this log");
            } else if (errors.isEmpty()) {
                System.out.println("error: every session was rejected");
            }
            System.out.println("result=REJECTED");
            return 2;
        }
        double hours = ticks / TICKS_PER_HOUR;
        double orePerHour = perHour(ore, hours);
        double low = expectedOre * (1 - BAND);
        double high = expectedOre * (1 + BAND);
        boolean pass = orePerHour >= low && orePerHour <= high;
        System.out.println(String.format(Locale.ROOT,
                "pooled sessions=%d rejected=%d minutes=%.2f blocks_per_hour=%.1f ore_per_hour=%.2f resonance_per_hour=%.2f "
                        + "ore_band=%.1f..%.1f result=%s",
                sessions.size() - rejected, rejected, ticks / 1_200.0, perHour(blocks, hours), orePerHour, perHour(resonance, hours) / 1_000.0,
                low, high, pass ? "PASS" : "FAIL"));
        return pass ? 0 : 1;
    }

    private static double perHour(long count, double hours) {
        return count / hours;
    }

    private static long count(Map<String, String> fields, String key) {
        return Long.parseLong(fields.get(key));
    }

    private static int integer(Map<String, String> fields, String key) {
        return Integer.parseInt(fields.get(key));
    }

    private static Map<String, String> fields(String body) {
        Map<String, String> fields = new HashMap<>();
        Matcher matcher = FIELD.matcher(body);
        while (matcher.find()) {
            fields.putIfAbsent(matcher.group(1), matcher.group(2));
        }
        return fields;
    }
}
