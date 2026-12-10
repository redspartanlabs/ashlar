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
 * What Toast DID before its Tailwind classes became {@code ash-toast}: the frozen legacy script ({@code toast-legacy.js}, a verbatim copy of {@code toast.js} as it was at commit cde74a6,
 * the Escape correction of #49 included) driving the legacy markup, with every step of every scenario of {@link ToastScenarios} written down in {@code toast-legacy-transcripts.txt}.
 *
 * <p>The behavior suite proves the migrated toast equals the legacy one by running both side by side. This suite is what keeps the legacy side honest: it fails if the frozen copy is edited (its
 * SHA-256, recomputed here, is the one its provenance header states and the one this test pins), if the legacy class strings are edited, or if the legacy rendering stops producing the recorded
 * transcripts. Without it, an edit to the copy that "fixed" a difference would make the equality meaningless.
 */
class ToastLegacyCharacterizationTest {

    /** SHA-256 of the original {@code toast.js} (LF line endings), the value in the copy's provenance header. */
    private static final String ORIGINAL_SHA256 = "86f1c2726629e8eb35414521ad66de5ad6d25adf1e9b2b37ad6cc52b47887e59";
    private static final String MARKER = "// ==== END OF PROVENANCE HEADER (the original file follows byte for byte) ====\n";

    private static final Map<String, List<String>> RECORDED = new LinkedHashMap<>();
    private static final Map<String, List<String>> ACTUAL = new LinkedHashMap<>();
    private static String legacyScript;

    private static String resource(String name) throws IOException {
        try (InputStream in = ToastLegacyCharacterizationTest.class.getResourceAsStream(name)) {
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
        legacyScript = resource("/parity/toast/toast-legacy.js");
        String current = null;
        for (String line : resource("/parity/toast/toast-legacy-transcripts.txt").split("\n")) {
            if (line.startsWith("## ")) {
                current = line.substring(3);
                RECORDED.put(current, new ArrayList<>());
            } else if (!line.isBlank()) {
                RECORDED.get(current).add(line);
            }
        }
        ParitySession session = ParitySession.open("toast-legacy-characterization");
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            String base = server.registerScripts(Map.of("toast.js", legacyScript));
            for (ToastScenarios.Scenario scenario : ToastScenarios.all()) {
                String url = server.registerRaw(ToastScenarios.page(true, base + "toast.js", scenario));
                try (DevToolsSession cdp = new DevToolsSession(session.chrome().executable())) {
                    List<String> transcript = ToastScenarios.run(cdp, url, scenario);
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
        assertEquals(ORIGINAL_SHA256, sha256(original), "the copy below the marker must be the original toast.js");
        assertTrue(legacyScript.contains(ORIGINAL_SHA256), "the provenance header states the same hash");
        assertTrue(original.contains("titleElement.classList.toggle(\"hidden\", !title)") && original.contains("messageElement.classList.toggle(\"hidden\", !message)"),
                "the original toggled a hidden class on the title and the message");
        assertTrue(original.contains("event.stopPropagation();"), "the original carries the Escape correction of #49");
    }

    @Test
    void theLegacyClassStringsAreTheOnesTheTemplatesHadBeforeTheMigration() throws Exception {
        Map<String, String> classes = ToastBrowser.legacyClasses();
        assertEquals("pointer-events-auto flex w-full items-start gap-3 rounded-lg border border-l-4 border-slate-200 bg-white p-4 shadow-lg dark:border-slate-700 dark:bg-slate-800 translate-x-4 opacity-0 "
                + "transition duration-200 ease-out motion-reduce:transition-none touch-pan-y data-[toast-state=open]:translate-x-0 data-[toast-state=open]:opacity-100 data-[toast-state=hidden]:hidden "
                + "border-l-sky-500 dark:border-l-sky-500", classes.get("container-info"));
        assertEquals("mt-0.5 h-5 w-5 text-sky-600 dark:text-sky-400", classes.get("icon-info"));
        assertEquals("flex min-w-0 flex-1 flex-col gap-1", classes.get("content"));
        assertEquals("text-sm font-semibold text-slate-900 dark:text-slate-100", classes.get("title"));
        assertEquals("break-words text-sm text-slate-600 dark:text-slate-300", classes.get("message"));
        assertEquals("mt-2 flex flex-wrap items-center gap-3 text-sm", classes.get("actions"));
        assertEquals("-m-1 shrink-0 rounded-md p-1 text-slate-400 hover:bg-slate-100 hover:text-slate-600 focus:outline-none focus-visible:ring-2 focus-visible:ring-blue-500 dark:text-slate-500 "
                + "dark:hover:bg-slate-700 dark:hover:text-slate-300", classes.get("close"));
        assertEquals("pointer-events-none fixed inset-x-4 top-4 z-50 flex flex-col gap-3 sm:left-auto sm:w-96", classes.get("region"));
        assertEquals("sr-only", classes.get("announcer"));
    }

    @Test
    void everyRecordedScenarioIsStillRunByTheSuiteAndTheOtherWayAround() {
        assertEquals(RECORDED.keySet(), ACTUAL.keySet());
        assertEquals(19, RECORDED.size());
        assertEquals(ToastScenarios.all().stream().mapToInt(s -> s.steps().size()).sum(), RECORDED.values().stream().mapToInt(List::size).sum());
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
    void theRecordingMeetsTheExpectationsWrittenFromWhatAToastIsFor() {
        List<String> problems = new ArrayList<>();
        for (ToastScenarios.Scenario scenario : ToastScenarios.all()) {
            List<String> snapshots = RECORDED.get(scenario.name()).stream().map(l -> l.substring(l.indexOf('\t') + 1)).toList();
            problems.addAll(ToastScenarios.unmet("recorded", scenario, snapshots));
        }
        assertEquals(List.of(), problems);
    }
}
