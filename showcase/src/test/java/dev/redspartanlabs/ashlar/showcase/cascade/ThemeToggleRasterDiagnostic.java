package dev.redspartanlabs.ashlar.showcase.cascade;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * TEMPORARY DIAGNOSTIC for the intermittent {@code ThemeTogglePixelTest} failure on Linux CI, not for merge. It measures; it asserts nothing, so it can never turn a run red
 * or be mistaken for the production gate. It changes nothing in {@code ThemeTogglePixelTest}, {@link PixelPolicy}, any threshold or the workflow.
 *
 * <p>It repeats the production test's own capture (the same pages, the same twelve fields, the same forced states, the same two animation frames, the same screenshot clip, the
 * same byte-for-byte comparison; the capture code below is a copy of that test's private methods) in five arms:
 * <ul>
 *   <li>A0 the baseline: the legacy rendering, then the migrated one, in one browser started exactly as the suites start it;</li>
 *   <li>A1 legacy/legacy: the legacy rendering captured twice, in that order, so any difference is not between two renderings at all;</li>
 *   <li>A2 migrated/migrated: the same for the migrated rendering;</li>
 *   <li>A3 reversed: the migrated rendering first, then the legacy one;</li>
 *   <li>A4 the baseline order with {@code --disable-partial-raster}, the switch that ended the Table pixel instability (issue 34).</li>
 * </ul>
 * A0 is the reference the other arms are read against. Arms run in pairs inside one class, one sweep of each in turn, so both see the same runner at the same time.
 *
 * <p>Every unit of work is one configuration (a fresh browser, 12 fields on each of two pages = 12 field comparisons). A round is one complete sweep (the 22 configurations) of every
 * arm in turn. A new round starts only if the last one fits in the time budget, so every arm has exactly the same complete sweeps and the sample sizes it reports are exact.
 */
final class ThemeToggleRasterDiagnostic {

    private static final String TAG = "THEME-TOGGLE-DIAG ";

    enum Arm {
        A0("A0 baseline (legacy then migrated)"),
        A1("A1 legacy/legacy"),
        A2("A2 migrated/migrated"),
        A3("A3 reversed (migrated then legacy)"),
        A4("A4 baseline order with --disable-partial-raster");

        final String label;

        Arm(String label) {
            this.label = label;
        }
    }

    private static final class Tally {
        int sweeps;
        int configs;
        long comparisons;
        long mismatches;
        int infrastructure;
        final Map<String, Integer> byField = new LinkedHashMap<>();
        final Map<String, Integer> byConfig = new LinkedHashMap<>();
    }

    private ThemeToggleRasterDiagnostic() {
    }

    // ---------------------------------------------------------------- the production capture, copied

    private static void settle(DevToolsSession cdp) throws Exception {
        cdp.call("Runtime.evaluate", "{\"expression\":\"new Promise(function(r){requestAnimationFrame(function(){requestAnimationFrame(function(){r('ok')})})})\",\"awaitPromise\":true,\"returnByValue\":true}");
    }

    private static String shot(DevToolsSession cdp, String fieldId) throws Exception {
        cdp.evaluate("(function(){document.querySelector('[data-field=\"" + fieldId + "\"]').scrollIntoView({block:\"center\"});return \"ok\"})()");
        settle(cdp);
        String box = cdp.evaluate("(function(){var b=document.querySelector('[data-field=\"" + fieldId + "\"]').getBoundingClientRect();return JSON.stringify({x:b.x+scrollX-6,y:b.y+scrollY-6,width:b.width+12,height:b.height+12})})()");
        String response = cdp.call("Page.captureScreenshot", "{\"clip\":" + box.replace("}", ",\"scale\":1}") + "}");
        int at = response.indexOf("\"data\":\"");
        if (at <= 0) {
            throw new IllegalStateException("no screenshot data: " + response);
        }
        return response.substring(at + 8, response.indexOf('"', at + 8));
    }

    private static Map<String, String> capture(DevToolsSession cdp, String url) throws Exception {
        cdp.navigate(url);
        Map<String, String> pictures = new LinkedHashMap<>();
        for (int i = 0; i < ThemeToggleBrowser.CASES.size(); i++) {
            ThemeToggleBrowser.Case c = ThemeToggleBrowser.CASES.get(i);
            String id = ThemeToggleBrowser.idOf(i);
            List<Integer> nodes = c.pseudo().isEmpty() ? List.of() : cdp.nodes(ThemeToggleBrowser.target(id));
            if (!c.pseudo().isEmpty()) {
                cdp.force(nodes, c.pseudo());
            }
            pictures.put(id, shot(cdp, id));
            if (!c.pseudo().isEmpty()) {
                cdp.force(nodes, List.of());
            }
        }
        return pictures;
    }

    // ---------------------------------------------------------------- measuring a difference

    private record Difference(boolean sameSize, String sizes, int pixels, String box, int maxChannel) {
    }

    private static Difference measure(String first, String second) {
        try {
            BufferedImage a = ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(first)));
            BufferedImage b = ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(second)));
            String sizes = a.getWidth() + "x" + a.getHeight() + " vs " + b.getWidth() + "x" + b.getHeight();
            if (a.getWidth() != b.getWidth() || a.getHeight() != b.getHeight()) {
                return new Difference(false, sizes, -1, "-", -1);
            }
            int count = 0;
            int maxChannel = 0;
            int x0 = Integer.MAX_VALUE;
            int y0 = Integer.MAX_VALUE;
            int x1 = -1;
            int y1 = -1;
            for (int y = 0; y < a.getHeight(); y++) {
                for (int x = 0; x < a.getWidth(); x++) {
                    int p = a.getRGB(x, y);
                    int q = b.getRGB(x, y);
                    if (p != q) {
                        count++;
                        x0 = Math.min(x0, x);
                        y0 = Math.min(y0, y);
                        x1 = Math.max(x1, x);
                        y1 = Math.max(y1, y);
                        for (int shift = 0; shift <= 24; shift += 8) {
                            maxChannel = Math.max(maxChannel, Math.abs(((p >> shift) & 0xff) - ((q >> shift) & 0xff)));
                        }
                    }
                }
            }
            return new Difference(true, sizes, count, count == 0 ? "-" : x0 + "," + y0 + "-" + x1 + "," + y1, maxChannel);
        } catch (IOException | RuntimeException e) {
            return new Difference(true, "undecodable: " + e, -1, "-", -1);
        }
    }

    // ---------------------------------------------------------------- environment

    private static String firstLine(String file) {
        try {
            return Files.readAllLines(Path.of(file)).get(0).trim();
        } catch (IOException | RuntimeException e) {
            return "n/a";
        }
    }

    private static String chromeVersion(Path chrome) {
        try {
            Process p = new ProcessBuilder(chrome.toString(), "--version").redirectErrorStream(true).start();
            if (!p.waitFor(20, TimeUnit.SECONDS)) {
                p.destroyForcibly();
                return "timed out";
            }
            return new String(p.getInputStream().readAllBytes()).trim();
        } catch (Exception e) {
            return "n/a: " + e;
        }
    }

    private static void environment(String suite, Path chrome, List<Arm> arms, Duration budget) {
        String cpuModel = "n/a";
        try {
            cpuModel = Files.readAllLines(Path.of("/proc/cpuinfo")).stream().filter(l -> l.startsWith("model name")).findFirst().orElse("n/a").trim();
        } catch (IOException | RuntimeException ignored) {
            // not Linux
        }
        System.out.println(TAG + "ENV suite=" + suite + " arms=" + arms + " budgetSeconds=" + budget.toSeconds());
        System.out.println(TAG + "ENV chrome=" + chromeVersion(chrome));
        System.out.println(TAG + "ENV cpus=" + Runtime.getRuntime().availableProcessors() + " cpuModel=[" + cpuModel + "] memory=[" + firstLine("/proc/meminfo") + "] loadavgAtStart=[" + firstLine("/proc/loadavg") + "]");
        System.out.println(TAG + "ENV os=" + System.getProperty("os.name") + " " + System.getProperty("os.version") + " " + System.getProperty("os.arch") + " java=" + System.getProperty("java.version"));
        System.out.println(TAG + "ENV ci=" + System.getenv("CI") + " runner=" + System.getenv("RUNNER_NAME") + " runnerOs=" + System.getenv("RUNNER_OS") + " image=" + System.getenv("ImageOS")
                + " " + System.getenv("ImageVersion") + " sha=" + System.getenv("GITHUB_SHA") + " runId=" + System.getenv("GITHUB_RUN_ID") + " attempt=" + System.getenv("GITHUB_RUN_ATTEMPT"));
    }

    // ---------------------------------------------------------------- the measurement

    private static DevToolsSession open(Arm arm, Path chrome) throws Exception {
        return arm == Arm.A4 ? DevToolsSession.withStartupFlag(chrome, "--disable-partial-raster") : new DevToolsSession(chrome);
    }

    /** One configuration in one arm: a fresh browser, two pages captured in the arm's order, then every field compared. */
    private static void configuration(Arm arm, Tally tally, int sweep, ParityConfigs.Config config, Path chrome, CascadeFixtureServer server, String[] bodies) throws Exception {
        String legacyUrl = server.registerRaw(ThemeToggleBrowser.page(ThemeToggleBrowser.legacySheets(), config, bodies[1]));
        String migratedUrl = server.registerRaw(ThemeToggleBrowser.page(List.of(ParityFrames.APP), config, bodies[0]));
        // Which rendering is captured first and which second, per arm (the production test is A0: legacy, then migrated).
        boolean legacyFirst = arm == Arm.A0 || arm == Arm.A1 || arm == Arm.A4;
        boolean legacySecond = arm == Arm.A1 || arm == Arm.A3;
        String firstUrl = legacyFirst ? legacyUrl : migratedUrl;
        String secondUrl = legacySecond ? legacyUrl : migratedUrl;
        String firstName = legacyFirst ? "legacy" : "migrated";
        String secondName = legacySecond ? "legacy" : "migrated";
        Map<String, String> first;
        Map<String, String> second;
        try (DevToolsSession cdp = open(arm, chrome)) {
            first = capture(cdp, firstUrl);
            second = capture(cdp, secondUrl);
        }
        for (int i = 0; i < ThemeToggleBrowser.CASES.size(); i++) {
            String id = ThemeToggleBrowser.idOf(i);
            tally.comparisons++;
            if (!first.get(id).equals(second.get(id))) {
                tally.mismatches++;
                tally.byField.merge(id + " (" + ThemeToggleBrowser.CASES.get(i).key() + ")", 1, Integer::sum);
                tally.byConfig.merge(config.id(), 1, Integer::sum);
                Difference d = measure(first.get(id), second.get(id));
                System.out.println(TAG + "EVENT arm=" + arm + " sweep=" + sweep + " config=" + config.id() + " field=" + id + " case=\"" + ThemeToggleBrowser.CASES.get(i).key()
                        + "\" firstCaptured=" + firstName + " secondCaptured=" + secondName + " fieldIndexInPage=" + i + " captureIndexFirst=" + i + " captureIndexSecond=" + (ThemeToggleBrowser.CASES.size() + i)
                        + " sameSize=" + d.sameSize() + " sizes=[" + d.sizes() + "] differingPixels=" + d.pixels() + " box=" + d.box() + " maxChannelDifference=" + d.maxChannel());
            }
        }
    }

    /**
     * Runs {@code arms} interleaved (one sweep of each in turn) until {@code budget} is spent, stopping at a configuration boundary, and prints the exact tallies. Never throws for a
     * measurement problem: an infrastructure error is counted and printed, and three in a row end the run.
     */
    static void run(String suite, List<Arm> arms, Duration requestedBudget) throws Exception {
        // THEME_TOGGLE_DIAG_SECONDS shortens the budget for a local smoke test; CI sets nothing, so it runs for the full requested time.
        String override = System.getenv("THEME_TOGGLE_DIAG_SECONDS");
        Duration budget = override == null ? requestedBudget : Duration.ofSeconds(Long.parseLong(override));
        long began = System.nanoTime();
        long deadline = began + budget.toNanos();
        ParitySession session = ParitySession.open("theme-toggle-raster-diagnostic");
        Path chrome = session.chrome().executable();
        environment(suite, chrome, arms, budget);
        Map<Arm, Tally> tallies = new LinkedHashMap<>();
        arms.forEach(a -> tallies.put(a, new Tally()));
        String[] bodies = ThemeToggleBrowser.bodies(ThemeToggleBrowser.legacyClasses());
        List<ParityConfigs.Config> configs = ParityConfigs.all();
        int consecutiveInfrastructure = 0;
        String stopped = "budget";
        // Rounds, not a clock cut-off in the middle of a sweep: a round is one complete sweep of every arm, so each arm gets the same configurations the same number of times and a
        // partial sweep cannot bias one arm towards the configurations that come first. A new round starts only if the last one's duration still fits in the budget; the first always
        // runs. The hard cap is a backstop against a runaway, not a normal exit.
        long hardCap = deadline + TimeUnit.MINUTES.toNanos(5);
        long lastRound = 0;
        int rounds = 0;
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            outer:
            for (int sweep = 1; sweep <= 1000; sweep++) {
                long roundStart = System.nanoTime();
                if (sweep > 1 && roundStart + lastRound > deadline) {
                    stopped = "budget (another round would not finish in time)";
                    break;
                }
                for (Arm arm : arms) {
                    Tally tally = tallies.get(arm);
                    boolean complete = true;
                    for (ParityConfigs.Config config : configs) {
                        if (System.nanoTime() >= hardCap) {
                            stopped = "hard cap";
                            break outer;
                        }
                        try {
                            configuration(arm, tally, sweep, config, chrome, server, bodies);
                            tally.configs++;
                            consecutiveInfrastructure = 0;
                        } catch (Exception e) {
                            tally.infrastructure++;
                            consecutiveInfrastructure++;
                            complete = false;
                            System.out.println(TAG + "INFRASTRUCTURE arm=" + arm + " sweep=" + sweep + " config=" + config.id() + " " + e.getClass().getSimpleName() + ": "
                                    + String.valueOf(e.getMessage()).replace('\n', ' '));
                            if (consecutiveInfrastructure >= 3) {
                                stopped = "three infrastructure errors in a row";
                                break outer;
                            }
                        }
                    }
                    if (complete) {
                        tally.sweeps++;
                    }
                }
                lastRound = System.nanoTime() - roundStart;
                rounds++;
                System.out.println(TAG + "ROUND suite=" + suite + " round=" + sweep + " seconds=" + TimeUnit.NANOSECONDS.toSeconds(lastRound) + " loadavg=[" + firstLine("/proc/loadavg") + "]");
            }
        }
        long elapsed = TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - began);
        for (Map.Entry<Arm, Tally> e : tallies.entrySet()) {
            Tally t = e.getValue();
            System.out.println(TAG + "SUMMARY suite=" + suite + " arm=" + e.getKey() + " [" + e.getKey().label + "] completedSweeps=" + t.sweeps + " completedConfigurations=" + t.configs
                    + " fieldComparisons=" + t.comparisons + " mismatches=" + t.mismatches + " rate=" + (t.comparisons == 0 ? "n/a" : String.format("%.5f", (double) t.mismatches / t.comparisons))
                    + " infrastructureErrors=" + t.infrastructure + " byField=" + t.byField + " byConfig=" + t.byConfig);
        }
        System.out.println(TAG + "DONE suite=" + suite + " rounds=" + rounds + " stopped=" + stopped + " elapsedSeconds=" + elapsed + " loadavgAtEnd=[" + firstLine("/proc/loadavg") + "]");
    }
}
