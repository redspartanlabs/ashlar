package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Freezes the Date Picker as it was before its CSS migration: a verbatim copy of {@code date-picker.js} (185acc3) driving the legacy Tailwind markup the templates rendered at that commit, with
 * every step of every scenario of {@link DatePickerScenarios} written down in {@code date-picker-legacy-transcripts.txt}, on a clock fixed at Wednesday 16 December 2026 ({@code en-US},
 * {@code America/New_York}).
 *
 * <p>It also holds the migrated template to the frozen markup: the same elements, attributes and text, with only the classes, the state attributes and the number of empty lines different.
 *
 * <p>It fails if the copy of the script is edited (its SHA-256, recomputed here, is the one its provenance header states and the one this test pins), if the legacy markup file is edited (its
 * SHA-256 is pinned), or if the legacy rendering stops producing the recorded transcripts. Without it, an edit to the copy that "fixed" a difference would make the equality meaningless.
 */
class DatePickerLegacyCharacterizationTest {

    /** SHA-256 of the original {@code date-picker.js} (LF line endings), the value in the copy's provenance header. */
    private static final String ORIGINAL_SHA256 = "0ffe357b3dcb8b4813be5677cbeb442a75cb7ac6a4fb5d438fad21b700abc9eb";
    private static final String MARKER = "// ==== END OF PROVENANCE HEADER (the original file follows byte for byte) ====\n";
    /** SHA-256 of the frozen markup file {@code date-picker-legacy.html} (LF line endings). */
    private static final String FIXTURE_SHA256 = "5d394a3189ef5fcc9058dc7a61d9be9a21d6fff5d23dfdaf45d3bb9650c49746";

    private static String actual;
    private static String recorded;

    private static String sha256(String text) throws Exception {
        StringBuilder sb = new StringBuilder();
        for (byte b : MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8))) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

    @BeforeAll
    static void run() throws Exception {
        recorded = SelectBrowser.resource("/parity/date-picker/date-picker-legacy-transcripts.txt");
        ParitySession session = ParitySession.open("date-picker-legacy-characterization");
        List<DatePickerScenarios.Scenario> scenarios = DatePickerScenarios.all();
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            actual = DatePickerScenarios.transcript(scenarios, DatePickerScenarios.runAll(session, server, true, scenarios, false));
        }
        Files.writeString(session.generatedDir().resolve("date-picker-legacy-transcripts.actual.txt"), actual);
    }

    @Test
    void theFrozenScriptIsTheOriginalDatePicker() throws Exception {
        String legacyScript = DatePickerBrowser.legacyScript();
        int at = legacyScript.indexOf(MARKER);
        assertTrue(at > 0, "the provenance marker is there");
        String original = legacyScript.substring(at + MARKER.length());
        assertEquals(ORIGINAL_SHA256, sha256(original), "the copy below the marker must be the original date-picker.js");
        assertTrue(legacyScript.contains(ORIGINAL_SHA256), "the provenance header states the same hash");
        assertTrue(original.contains("panel.classList.contains(\"hidden\")") && original.contains("trigger.dataset.datePickerErrorClasses"), "it is the Tailwind-class script");
    }

    @Test
    void theFrozenMarkupIsTheOriginalMarkup() throws Exception {
        assertEquals(FIXTURE_SHA256, sha256(DatePickerBrowser.legacyFixture()), "date-picker-legacy.html must not be edited");
        assertEquals(List.copyOf(DatePickerBrowser.VARIANTS.keySet()), List.copyOf(DatePickerBrowser.legacyMarkups().keySet()), "one marked section per variant, in order");
    }

    @Test
    void theTemplatesRenderTheFrozenMarkupWithOnlyTheClassesAndStateAttributesChanged() throws Exception {
        // In the commit that froze it, the templates rendered the fixture exactly. Since the migration they render it once the Date Picker's classes and state attributes are written back.
        DatePickerLegacyMarkup legacy = new DatePickerLegacyMarkup();
        // The range variants render the Date Pickers inside the Date Range Picker's wrapper, migrated since: its classes are written back too.
        DateRangePickerLegacyMarkup range = new DateRangePickerLegacyMarkup();
        for (Map.Entry<String, String> e : DatePickerBrowser.legacyMarkups().entrySet()) {
            String migrated = DatePickerBrowser.realTemplate(e.getKey()).replace("\r\n", "\n");
            assertTrue(migrated.contains("ash-date-picker__trigger") && !migrated.contains("data-date-picker-error-classes"), e.getKey() + " is the migrated markup");
            // Empty lines only: the template's preamble is two lines shorter than it was, and JTE writes a line for each. Where markup stands around the picker, those lines are inside the output.
            assertEquals(e.getValue().replaceAll("\\n+", "\n").strip(), range.rewrite(legacy.rewrite(migrated, true), true).replaceAll("\\n+", "\n").strip(), e.getKey());
        }
    }

    @Test
    void theLegacyRenderingProducesTheRecordedTranscripts() {
        List<String> differences = new ArrayList<>();
        String[] a = actual.split("\n");
        String[] r = recorded.split("\n");
        if (a.length != r.length) {
            differences.add("lines: recorded " + r.length + ", actual " + a.length);
        }
        for (int i = 0; i < Math.min(a.length, r.length) && differences.size() < 20; i++) {
            if (!a[i].equals(r[i])) {
                differences.add("line " + (i + 1) + "\n  recorded: " + r[i] + "\n  actual:   " + a[i]);
            }
        }
        assertEquals(List.of(), differences);
    }

    @Test
    void theLegacyRenderingMeetsEveryExpectationTheStepsState() {
        List<String> problems = new ArrayList<>();
        Map<String, List<String>> parsed = DatePickerScenarios.parse(actual);
        for (DatePickerScenarios.Scenario scenario : DatePickerScenarios.all()) {
            problems.addAll(DatePickerScenarios.unmet("legacy", scenario, parsed.get(scenario.name())));
        }
        assertEquals(List.of(), problems);
    }
}
