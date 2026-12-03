package dev.redspartanlabs.ashlar.showcase.cascade;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Function;

/**
 * TEMPORARY DIAGNOSTIC for issue #34, not for merge. Compares Table captures made with the browser exactly as the suites start it (condition A) and with the same command plus
 * {@code --disable-partial-raster} (condition B). The capture, the pages and the comparison are {@link TablePixelTest}'s own; nothing here changes that test, {@link PixelPolicy},
 * the noise envelopes or any other suite. It records and reports: it asserts no parity and no finding.
 */
final class TablePartialRasterExperiment {

    static final String FLAG = "--disable-partial-raster";

    enum Condition {
        A, B
    }

    /** A replay of one of TablePixelTest's browser blocks, from its first case up to and including {@code lastField}, at the test's own positions. */
    private record Replay(String config, String lastField) {
    }

    /** One case as the first page of a fresh browser. */
    private record Cell(String config, String field) {
    }

    private static final List<Replay> REPLAYS = List.of(new Replay("dark/summit", "tb20"), new Replay("light/fathom", "tb20"), new Replay("dark/fathom", "tb20"),
            new Replay("dark/harbor", "tb20"), new Replay("light/sterling", "tb20"), new Replay("light/foundry", "tb8"));

    private static final List<Cell> FRESH = List.of(new Cell("dark/summit", "tb20"), new Cell("light/fathom", "tb19"), new Cell("dark/fathom", "tb19"),
            new Cell("light/foundry", "tb6"), new Cell("light/foundry", "tb8"));

    private final ParitySession session;
    private final CascadeFixtureServer server;
    private final List<TableParityTest.Field> fields = TableParityTest.fields();
    private final Map<String, String> urls = new LinkedHashMap<>();
    private final Map<String, Map<String, Integer>> pictures = new LinkedHashMap<>();
    private final Map<String, int[]> pairs = new LinkedHashMap<>();
    private final Map<Condition, String> commandLines = new LinkedHashMap<>();
    private final StringBuilder lines = new StringBuilder();
    private int captures;
    private int unstableSecondShots;
    private int infrastructure;
    private int consecutiveInfrastructure;

    private TablePartialRasterExperiment(ParitySession session, CascadeFixtureServer server) {
        this.session = session;
        this.server = server;
    }

    // ---------------------------------------------------------------- browsers

    @SuppressWarnings("unchecked")
    private DevToolsSession open(Condition condition) throws Exception {
        Path chrome = session.chrome().executable();
        DevToolsSession cdp;
        if (condition == Condition.A) {
            cdp = new DevToolsSession(chrome);
        } else {
            Method command = DevToolsSession.class.getDeclaredMethod("chromeCommand", Path.class, Path.class);
            command.setAccessible(true);
            Function<Path, List<String>> withFlag = profile -> {
                try {
                    List<String> c = new ArrayList<>((List<String>) command.invoke(null, chrome, profile));
                    c.add(c.indexOf("about:blank"), FLAG);
                    return c;
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            };
            cdp = new DevToolsSession(withFlag, DevToolsSession.Timing.DEFAULT, Files::readAllLines);
        }
        commandLines.computeIfAbsent(condition, c -> cdp.browser().info().arguments().map(a -> String.join(" ", a))
                .or(() -> cdp.browser().info().commandLine()).map(s -> s.replaceAll("--user-data-dir=\\S+", "--user-data-dir=<profile>")).orElse("unavailable on this system"));
        return cdp;
    }

    // ---------------------------------------------------------------- pages and records

    private TableParityTest.Field field(String id) {
        return fields.stream().filter(f -> f.id().equals(id)).findFirst().orElseThrow();
    }

    private static String legacyBody(TableParityTest.Field f) throws Exception {
        return new IconLegacyMarkup().rewrite(new TableLegacyMarkup().rewrite(f.markup()));
    }

    /** The page TablePixelTest's with-Tailwind comparison captures for one side of one case. */
    private String url(String config, TableParityTest.Field f, boolean legacy) throws Exception {
        String key = config + "|" + f.id() + "|" + legacy;
        String known = urls.get(key);
        if (known == null) {
            String page = legacy
                    ? TablePixelTest.singlePage(List.of(ParityFrames.generated("table-oracle.css")), ParityConfigs.get(config), legacyBody(f), null)
                    : TablePixelTest.singlePage(List.of(ParityFrames.APP), ParityConfigs.get(config), f.markup(), null);
            known = server.registerRaw(page);
            urls.put(key, known);
        }
        return known;
    }

    private void sample(int round, String mode, Condition condition, String config, TableParityTest.Field f, boolean legacy, String png) {
        captures++;
        Map<String, Integer> seen = pictures.computeIfAbsent(config + "\t" + f.id(), k -> new LinkedHashMap<>());
        Integer id = seen.get(png);
        if (id == null) {
            id = seen.size() + 1;
            seen.put(png, id);
            System.out.println("I34P\t" + config + "\t" + f.id() + "\t" + id + "\t" + png);
        }
        lines.append("I34S\t").append(round).append('\t').append(mode).append('\t').append(condition).append('\t').append(config).append('\t').append(f.id()).append('\t')
                .append(f.spec().key()).append('\t').append(legacy ? "legacy" : "migrated").append('\t').append(id).append('\n');
    }

    private void verdict(String mode, Condition condition, String config, TableParityTest.Field f, PixelPolicy.Verdict v) {
        int[] n = pairs.computeIfAbsent(mode + "\t" + condition + "\t" + config + "\t" + f.id() + "\t" + f.spec().key(), k -> new int[3]);
        n[v.exact() ? 0 : v.accepted() ? 1 : 2]++;
    }

    private void failed(String where, Throwable e) {
        if (e instanceof AssertionError) {
            unstableSecondShots++;
        } else {
            infrastructure++;
            consecutiveInfrastructure++;
        }
        System.out.println("I34 capture failed: " + where + ": " + e.getClass().getSimpleName() + ": " + String.valueOf(e.getMessage()).lines().findFirst().orElse(""));
    }

    // ---------------------------------------------------------------- sampling

    private void replay(int round, Condition condition, Replay r) {
        int last = Integer.parseInt(r.lastField().substring(2)) - 1;
        int blockStart = last / TablePixelTest.CHUNK * TablePixelTest.CHUNK;
        try (DevToolsSession cdp = open(condition)) {
            for (int index = blockStart; index <= last; index++) {
                TableParityTest.Field f = fields.get(index);
                TablePixelTest.Picture legacy = TablePixelTest.picture(cdp, url(r.config(), f, true), f);
                TablePixelTest.Picture migrated = TablePixelTest.picture(cdp, url(r.config(), f, false), f);
                sample(round, "position", condition, r.config(), f, true, legacy.png());
                sample(round, "position", condition, r.config(), f, false, migrated.png());
                verdict("position", condition, r.config(), f, PixelPolicy.compare(legacy.png(), migrated.png(), PixelPolicy.forCase(f.spec().key()), legacy.geometry()));
            }
            consecutiveInfrastructure = 0;
        } catch (Throwable e) {
            failed("replay " + condition + " " + r.config() + " to " + r.lastField(), e);
        }
    }

    private void fresh(int round, Condition condition, Cell c) {
        boolean legacy = round % 2 == 0;
        TableParityTest.Field f = field(c.field());
        try (DevToolsSession cdp = open(condition)) {
            sample(round, "fresh", condition, c.config(), f, legacy, TablePixelTest.picture(cdp, url(c.config(), f, legacy), f).png());
            consecutiveInfrastructure = 0;
        } catch (Throwable e) {
            failed("fresh " + condition + " " + c.config() + " " + c.field(), e);
        }
    }

    /** Rounds of every replay and every fresh cell, A and B back to back in a random order, until the time budget would be exceeded. */
    private void sampling(long seed, long budgetSeconds) {
        Random random = new Random(seed);
        long began = System.nanoTime();
        long lastRound = 0;
        int round = 0;
        while (round == 0 || (System.nanoTime() - began) + lastRound <= budgetSeconds * 1_000_000_000L) {
            long roundBegan = System.nanoTime();
            List<Object> units = new ArrayList<>(REPLAYS);
            units.addAll(FRESH);
            Collections.shuffle(units, random);
            for (Object unit : units) {
                List<Condition> order = new ArrayList<>(List.of(Condition.A, Condition.B));
                Collections.shuffle(order, random);
                for (Condition condition : order) {
                    if (unit instanceof Replay r) {
                        replay(round, condition, r);
                    } else {
                        fresh(round, condition, (Cell) unit);
                    }
                }
            }
            System.out.print(lines);
            lines.setLength(0);
            lastRound = System.nanoTime() - roundBegan;
            round++;
            System.out.println("I34 round " + round + " done in " + lastRound / 1_000_000_000L + " s, " + captures + " captures so far");
            if (consecutiveInfrastructure > 20) {
                throw new IllegalStateException("more than 20 captures in a row failed: infrastructure failure, the experiment is abandoned");
            }
        }
        System.out.println("I34 sampling: rounds=" + round + " captures=" + captures + " secondShotDiffered=" + unstableSecondShots + " infrastructureFailures=" + infrastructure
                + " seconds=" + (System.nanoTime() - began) / 1_000_000_000L);
        pairs.forEach((k, n) -> System.out.println("I34V\t" + k + "\tidentical=" + n[0] + "\ttolerated=" + n[1] + "\trejected=" + n[2]));
    }

    // ---------------------------------------------------------------- the whole Table comparison under condition B

    @SuppressWarnings("unchecked")
    private static <T> T ofTablePixelTest(String name) throws Exception {
        Field f = TablePixelTest.class.getDeclaredField(name);
        f.setAccessible(true);
        return (T) f.get(null);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, String> broken(String method) throws Exception {
        Method m = TablePixelTest.class.getDeclaredMethod(method);
        m.setAccessible(true);
        return (Map<String, String>) m.invoke(null);
    }

    /** Every comparison TablePixelTest makes (22 configurations with Tailwind, five without), with every browser under condition B. */
    private void sweep() throws Exception {
        long began = System.nanoTime();
        List<String> tailwindFree = ofTablePixelTest("TAILWIND_FREE");
        String environment = ParityFrames.environment(session.generatedDir());
        for (boolean free : new boolean[] {false, true}) {
            int[] n = new int[3];
            int failures = 0;
            List<String> configs = free ? tailwindFree : ParityConfigs.all().stream().map(ParityConfigs.Config::id).toList();
            List<String> legacySheets = List.of(ParityFrames.generated(free ? "table-legacy-scoped.css" : "table-oracle.css"));
            List<String> migratedSheets = List.of(free ? ParityFrames.ASHLAR : ParityFrames.APP);
            for (String id : configs) {
                ParityConfigs.Config config = ParityConfigs.get(id);
                for (int from = 0; from < fields.size(); from += TablePixelTest.CHUNK) {
                    try (DevToolsSession cdp = open(Condition.B)) {
                        for (TableParityTest.Field f : fields.subList(from, Math.min(fields.size(), from + TablePixelTest.CHUNK))) {
                            TablePixelTest.Picture legacy = TablePixelTest.picture(cdp,
                                    server.registerRaw(TablePixelTest.singlePage(legacySheets, config, legacyBody(f), free ? environment : null)), f);
                            TablePixelTest.Picture migrated = TablePixelTest.picture(cdp,
                                    server.registerRaw(TablePixelTest.singlePage(migratedSheets, config, f.markup(), free ? environment : null)), f);
                            PixelPolicy.Verdict v = PixelPolicy.compare(legacy.png(), migrated.png(), PixelPolicy.forCase(f.spec().key()), legacy.geometry());
                            n[v.exact() ? 0 : v.accepted() ? 1 : 2]++;
                            if (!v.exact()) {
                                System.out.println("I34W " + (free ? "tailwind-free " : "") + id + " " + f.id() + " (" + f.spec().key() + ") " + v.describe() + " :: "
                                        + PixelDiagnostics.measure(legacy.png(), migrated.png()).describe());
                                if (!v.accepted()) {
                                    System.out.println("I34WP\t" + id + "\t" + f.id() + "\tlegacy\t" + legacy.png());
                                    System.out.println("I34WP\t" + id + "\t" + f.id() + "\tmigrated\t" + migrated.png());
                                }
                            }
                        }
                    } catch (Throwable e) {
                        failures++;
                        failed("sweep " + id + " block " + from, e);
                    }
                }
            }
            System.out.println("I34 sweep under B " + (free ? "without Tailwind" : "with Tailwind") + ": identical=" + n[0] + " tolerated=" + n[1] + " rejected=" + n[2]
                    + " blocksFailed=" + failures);
        }
        System.out.println("I34 sweep seconds=" + (System.nanoTime() - began) / 1_000_000_000L);
    }

    // ---------------------------------------------------------------- negative controls

    private TablePixelTest.Picture capture(DevToolsSession cdp, String page, TableParityTest.Field f) throws Exception {
        return TablePixelTest.picture(cdp, server.registerRaw(page), f);
    }

    private static String with(String page, String css) {
        return page.replace("</head>", "<style>" + css + "</style></head>");
    }

    /** One broken rendering judged as TablePixelTest judges it: the legacy picture against the broken migrated one, by the case's own policy. Returns 1 if it was accepted. */
    private int judge(DevToolsSession cdp, Condition condition, String config, TableParityTest.Field f, TablePixelTest.Picture legacy, String page, String name) throws Exception {
        TablePixelTest.Picture picture = capture(cdp, page, f);
        PixelPolicy.Verdict v = PixelPolicy.compare(legacy.png(), picture.png(), PixelPolicy.forCase(f.spec().key()), legacy.geometry());
        System.out.println("I34C\t" + condition + "\t" + config + "\t" + f.id() + "\t" + name + "\t" + (v.accepted() ? "ACCEPTED" : "rejected") + "\t"
                + PixelDiagnostics.measure(legacy.png(), picture.png()).differing() + " px");
        return v.accepted() ? 1 : 0;
    }

    private void controls() throws Exception {
        List<String> controlConfigs = ofTablePixelTest("CONTROL_CONFIGS");
        for (Condition condition : Condition.values()) {
            // TablePixelTest's own broken rings and hovered buttons, taken from that class.
            int run = 0;
            int accepted = 0;
            for (String key : List.of("sort button focus-visible", "sort button hover", "active sort button hover")) {
                TableParityTest.Field f = fields.stream().filter(x -> x.spec().key().equals(key)).findFirst().orElseThrow();
                Map<String, String> broken = broken(key.endsWith("focus-visible") ? "brokenRings" : "brokenHovers");
                for (String id : controlConfigs) {
                    String migrated = TablePixelTest.singlePage(List.of(ParityFrames.APP), ParityConfigs.get(id), f.markup(), null);
                    try (DevToolsSession cdp = open(condition)) {
                        TablePixelTest.Picture legacy = capture(cdp,
                                TablePixelTest.singlePage(List.of(ParityFrames.generated("table-oracle.css")), ParityConfigs.get(id), legacyBody(f), null), f);
                        for (Map.Entry<String, String> m : broken.entrySet()) {
                            accepted += judge(cdp, condition, id, f, legacy, with(migrated, m.getValue()), m.getKey());
                            run++;
                        }
                    }
                }
            }
            System.out.println("I34 existing sort-button controls under " + condition + ": run=" + run + " accepted=" + accepted);
            // Added for this experiment: small real defects on and around the selection bar, where the alternates appear. Compared exactly, as those cases are.
            int barRun = 0;
            int barAccepted = 0;
            for (Cell c : List.of(new Cell("dark/summit", "tb20"), new Cell("light/fathom", "tb19"), new Cell("dark/fathom", "tb19"))) {
                TableParityTest.Field f = field(c.field());
                String migrated = TablePixelTest.singlePage(List.of(ParityFrames.APP), ParityConfigs.get(c.config()), f.markup(), null);
                Map<String, String> broken = new LinkedHashMap<>();
                broken.put("bar radius +1 px", ".ash-table__selection{border-radius:calc(var(--ash-radius-md) + 1px) !important}");
                broken.put("bar radius -1 px", ".ash-table__selection{border-radius:calc(var(--ash-radius-md) - 1px) !important}");
                broken.put("bar color 96%", ".ash-table__selection{background-color:color-mix(in srgb,var(--ash-table-selection) 96%,#808080) !important}");
                broken.put("bar shifted 1 px", ".ash-table__selection{position:relative !important;left:1px !important}");
                broken.put("clear button at 95% opacity", "[data-table-clear-selection]{opacity:.95 !important}");
                try (DevToolsSession cdp = open(condition)) {
                    TablePixelTest.Picture legacy = capture(cdp,
                            TablePixelTest.singlePage(List.of(ParityFrames.generated("table-oracle.css")), ParityConfigs.get(c.config()), legacyBody(f), null), f);
                    for (Map.Entry<String, String> m : broken.entrySet()) {
                        barAccepted += judge(cdp, condition, c.config(), f, legacy, with(migrated, m.getValue()), m.getKey());
                        barRun++;
                    }
                    // The forced state must still reach the picture: the same page with no state forced looks different.
                    TableParityTest.Field unforced = new TableParityTest.Field(f.id(), new TableBrowser.Case(f.spec().key(), f.spec().options(), List.of(), f.spec().target()), f.markup());
                    String rest = TablePixelTest.picture(cdp, server.registerRaw(migrated), unforced).png();
                    String forced = capture(cdp, migrated, f).png();
                    System.out.println("I34C\t" + condition + "\t" + c.config() + "\t" + f.id() + "\tforced state visible\t" + (rest.equals(forced) ? "NO" : "yes"));
                }
            }
            System.out.println("I34 selection-bar controls under " + condition + ": run=" + barRun + " accepted=" + barAccepted);
            // TablePixelTest's two other controls: a wrong accent color and the dark color scheme must change the picture.
            String markup = "<div data-field=\"c1\">" + TableBrowser.marked(TableBrowser.table(TableBrowser.o("selectable", true, "selected", List.of(0, 1)))) + "</div>";
            TableParityTest.Field c1 = new TableParityTest.Field("c1", new TableBrowser.Case("control", Map.of(), List.of(), null), markup);
            try (DevToolsSession cdp = open(condition)) {
                String light = TablePixelTest.singlePage(List.of(ParityFrames.APP), ParityConfigs.get("light/none"), markup, null);
                String dark = TablePixelTest.singlePage(List.of(ParityFrames.APP), ParityConfigs.get("dark/none"), markup, null);
                boolean accent = !capture(cdp, light, c1).png().equals(capture(cdp, with(light, ".ash-table__checkbox{accent-color:rgb(220,38,38) !important}"), c1).png());
                boolean scheme = !capture(cdp, dark, c1).png().equals(capture(cdp, with(dark, ":root{color-scheme:light !important}"), c1).png());
                System.out.println("I34 page controls under " + condition + ": wrong accent color detected=" + accent + ", color scheme detected=" + scheme);
            }
        }
    }

    // ---------------------------------------------------------------- entry

    /** Runs the experiment: the sampling for {@code ASHLAR_I34_BUDGET_SECONDS} (default 18 minutes), after the controls and the whole comparison under B when asked for. */
    static void run(String name, long seed, boolean controlsAndSweep) throws Exception {
        ParitySession session = ParitySession.open("table-partial-raster");
        String budget = System.getenv("ASHLAR_I34_BUDGET_SECONDS");
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            TablePartialRasterExperiment e = new TablePartialRasterExperiment(session, server);
            System.out.println("I34 experiment " + name + " seed=" + seed);
            System.out.println("I34 environment: " + PixelDiagnostics.environment(session.chrome().executable()));
            if (controlsAndSweep) {
                e.controls();
                e.sweep();
            }
            e.sampling(seed, budget == null || budget.isBlank() ? 18 * 60 : Long.parseLong(budget));
            e.commandLines.forEach((c, line) -> System.out.println("I34 command line " + c + " (flag present: " + line.contains(FLAG) + "): " + line));
        }
    }
}
