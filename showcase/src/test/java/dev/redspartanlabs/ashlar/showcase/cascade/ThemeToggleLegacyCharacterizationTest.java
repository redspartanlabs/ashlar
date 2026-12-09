package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What Theme Toggle DID before its Tailwind classes became {@code ash-theme-toggle}: the frozen legacy script ({@code theme-toggle-legacy.js}, a verbatim copy of {@code theme.js} as it
 * was at commit fe5c359) driving the legacy markup, with every step of every scenario of {@link ThemeToggleScenarios} written down in {@code theme-toggle-legacy-transcripts.txt}.
 *
 * <p>The behavior suite proves the migrated toggle equals the legacy one by running both side by side. This suite is what keeps the legacy side honest: it fails if the frozen copy is edited
 * (its SHA-256, recomputed here, is the one its provenance header states and the one this test pins), if the legacy class strings are edited, or if the legacy rendering stops producing
 * the recorded transcripts. Without it, an edit to the copy that "fixed" a difference would make the equality meaningless.
 *
 * <p>Two things the transcripts record that a reader might not expect, both unchanged by the migration: the page's bootstrap and the script read storage separately, so a stored value that
 * is not a theme ({@code blue}) stays in storage untouched until the first explicit choice replaces it; and with storage blocked the toggle still works for the page's lifetime and
 * keeps following the system color scheme, because nothing is ever stored.
 */
class ThemeToggleLegacyCharacterizationTest {

    /** SHA-256 of the original {@code theme.js} (LF line endings), the value in the copy's provenance header. */
    private static final String ORIGINAL_SHA256 = "c2ced6fd3e27412e234868a63dd48469dd87e17ac16006e9d4316c95554936b4";
    private static final String MARKER = "// ==== END OF PROVENANCE HEADER (the original file follows byte for byte) ====\n";

    private static final Map<String, List<String>> RECORDED = new LinkedHashMap<>();
    private static final Map<String, List<String>> ACTUAL = new LinkedHashMap<>();
    private static String legacyScript;

    private static String resource(String name) throws IOException {
        try (InputStream in = ThemeToggleLegacyCharacterizationTest.class.getResourceAsStream(name)) {
            if (in == null) {
                throw new IOException(name + " is not on the test classpath");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
        }
    }

    private static String sha256(String text) throws Exception {
        StringBuilder hex = new StringBuilder();
        for (byte b : MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8))) {
            hex.append(String.format("%02x", b));
        }
        return hex.toString();
    }

    @BeforeAll
    static void run() throws Exception {
        legacyScript = resource("/parity/theme-toggle/theme-toggle-legacy.js");
        String current = null;
        for (String line : resource("/parity/theme-toggle/theme-toggle-legacy-transcripts.txt").split("\n")) {
            if (line.startsWith("## ")) {
                current = line.substring(3);
                RECORDED.put(current, new ArrayList<>());
            } else if (!line.isBlank()) {
                RECORDED.get(current).add(line);
            }
        }
        ParitySession session = ParitySession.open("theme-toggle-legacy-characterization");
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            String base = server.registerScripts(Map.of("theme.js", legacyScript));
            for (ThemeToggleScenarios.Scenario scenario : ThemeToggleScenarios.all()) {
                String url = server.registerRaw(ThemeToggleScenarios.page(true, base + "theme.js", scenario));
                try (DevToolsSession cdp = new DevToolsSession(session.chrome().executable())) {
                    List<String> transcript = ThemeToggleScenarios.run(cdp, url, scenario);
                    List<String> lines = new ArrayList<>();
                    for (int i = 0; i < transcript.size(); i++) {
                        lines.add(scenario.steps().get(i).action() + "\t" + transcript.get(i));
                    }
                    ACTUAL.put(scenario.name(), lines);
                }
            }
        }
    }

    @Test
    void theFrozenLegacyScriptIsTheOriginalByteForByte() throws Exception {
        int at = legacyScript.indexOf(MARKER);
        assertTrue(at > 0, "the provenance marker is there");
        String original = legacyScript.substring(at + MARKER.length());
        assertEquals(ORIGINAL_SHA256, sha256(original), "the copy below the marker must be the original theme.js");
        assertTrue(legacyScript.contains(ORIGINAL_SHA256), "the provenance header states the same hash");
        assertTrue(original.contains("classList.toggle(\"hidden\", isDark)") && original.contains("classList.toggle(\"hidden\", !isDark)"), "the original toggled a hidden class on the icons");
    }

    @Test
    void theLegacyClassStringsAreTheOnesTheTemplateHadBeforeTheMigration() throws Exception {
        Map<String, String> classes = ThemeToggleBrowser.legacyClasses();
        assertEquals("inline-flex items-center gap-2 rounded-md border border-slate-300 bg-white px-3 py-2 text-sm font-medium text-slate-700 shadow-sm transition-colors hover:bg-slate-50 focus:outline-none "
                + "focus-visible:ring-2 focus-visible:ring-blue-500 focus-visible:ring-offset-2 dark:border-slate-600 dark:bg-slate-800 dark:text-slate-200 dark:hover:bg-slate-700", classes.get("button"));
        assertEquals("hidden", classes.get("icon-hidden"));
        assertEquals("h-4 w-4", classes.get("icon"));
    }

    @Test
    void everyRecordedScenarioIsStillRunByTheSuiteAndTheOtherWayAround() {
        assertEquals(RECORDED.keySet(), ACTUAL.keySet());
        assertEquals(8, RECORDED.size());
        assertEquals(43, RECORDED.values().stream().mapToInt(List::size).sum());
    }

    @Test
    void theLegacyScriptOnTheLegacyMarkupStillDoesExactlyWhatWasRecorded() {
        List<String> differences = new ArrayList<>();
        for (Map.Entry<String, List<String>> e : RECORDED.entrySet()) {
            List<String> actual = ACTUAL.get(e.getKey());
            assertEquals(e.getValue().size(), actual.size(), e.getKey());
            for (int i = 0; i < actual.size(); i++) {
                if (!e.getValue().get(i).equals(actual.get(i))) {
                    differences.add(e.getKey() + " | step #" + i + "\n  recorded: " + e.getValue().get(i) + "\n  actual:   " + actual.get(i));
                }
            }
        }
        assertEquals(List.of(), differences);
    }

    @Test
    void theRecordingMeetsTheExpectationsWrittenFromWhatAThemeToggleIsFor() {
        List<String> problems = new ArrayList<>();
        for (ThemeToggleScenarios.Scenario scenario : ThemeToggleScenarios.all()) {
            List<String> snapshots = RECORDED.get(scenario.name()).stream().map(l -> l.substring(l.indexOf('\t') + 1)).toList();
            problems.addAll(ThemeToggleScenarios.unmet("recorded", scenario, snapshots));
        }
        assertEquals(List.of(), problems);
    }
}
