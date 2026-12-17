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
 * Freezes the Date Range Picker as it was before its CSS migration: a verbatim copy of {@code date-range-picker.js} (117d4ed) driving the Tailwind wrapper the template rendered at that commit
 * around the (already migrated) Date Pickers, with every step of every scenario of {@link DateRangePickerScenarios} written down in {@code date-range-picker-legacy-transcripts.txt}, on a
 * clock fixed at Wednesday 16 December 2026 ({@code en-US}, {@code America/New_York}).
 *
 * <p>It fails if the copy of the script is edited (its SHA-256, recomputed here, is the one its provenance header states and the one this test pins), if the legacy markup file is edited (its
 * SHA-256 is pinned), or if the legacy rendering stops producing the recorded transcripts. Without it, an edit to the copy that "fixed" a difference would make the equality meaningless.
 *
 * <p>The scenarios named {@code legacy-limitation-*} record what the legacy did that its own documentation does not say (D1 to D4 and D7 of the migration plan). They are findings, not
 * corrections: the migration must reproduce them.
 */
class DateRangePickerLegacyCharacterizationTest {

    /** SHA-256 of the original {@code date-range-picker.js} (LF line endings), the value in the copy's provenance header. */
    private static final String ORIGINAL_SHA256 = "480f1ab281065625fc9699e784721c7f7dcf3dda5eedc5077eb79de1a250a914";
    private static final String MARKER = "// ==== END OF PROVENANCE HEADER (the original file follows byte for byte) ====\n";
    /** SHA-256 of the frozen markup file {@code date-range-picker-legacy.html} (LF line endings). */
    private static final String FIXTURE_SHA256 = "78e0e1c5a1205666ed32bc04f834735b836d1954e12e4719cab1aa171eeb54fc";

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
        recorded = SelectBrowser.resource("/parity/date-range-picker/date-range-picker-legacy-transcripts.txt");
        ParitySession session = ParitySession.open("date-range-picker-legacy-characterization");
        List<DatePickerScenarios.Scenario> scenarios = DateRangePickerScenarios.all();
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            actual = DatePickerScenarios.transcript(scenarios, DateRangePickerBrowser.runAll(session, server, true, scenarios));
        }
        Files.writeString(session.generatedDir().resolve("date-range-picker-legacy-transcripts.actual.txt"), actual);
    }

    @Test
    void theFrozenScriptIsTheOriginalDateRangePicker() throws Exception {
        String legacyScript = DateRangePickerBrowser.legacyScript();
        int at = legacyScript.indexOf(MARKER);
        assertTrue(at > 0, "the provenance marker is there");
        String original = legacyScript.substring(at + MARKER.length());
        assertEquals(ORIGINAL_SHA256, sha256(original), "the copy below the marker must be the original date-range-picker.js");
        assertTrue(legacyScript.contains(ORIGINAL_SHA256), "the provenance header states the same hash");
        assertTrue(original.contains("errorMessage.classList.toggle(\"hidden\", !invalid)") && original.contains("delete endRoot.dataset.minDate"), "it is the Tailwind-class script");
    }

    @Test
    void theFrozenMarkupIsTheOriginalMarkup() throws Exception {
        assertEquals(FIXTURE_SHA256, sha256(DateRangePickerBrowser.legacyFixture()), "date-range-picker-legacy.html must not be edited");
        assertEquals(List.copyOf(DateRangePickerBrowser.VARIANTS.keySet()), List.copyOf(DateRangePickerBrowser.legacyMarkups().keySet()), "one marked section per variant, in order");
    }

    @Test
    void theTemplateRendersTheFrozenMarkupWithOnlyTheClassesAndTheHiddenAttributeChanged() throws Exception {
        // In the commit that froze it, the template rendered the fixture exactly. Since the migration it renders it once the wrapper's classes and the error's hidden attribute are written back.
        DateRangePickerLegacyMarkup legacy = new DateRangePickerLegacyMarkup();
        for (Map.Entry<String, String> e : DateRangePickerBrowser.legacyMarkups().entrySet()) {
            String migrated = DateRangePickerBrowser.realTemplate(e.getKey()).replace("\r\n", "\n");
            assertTrue(migrated.contains("ash-date-range-picker__row") && !migrated.contains("sm:flex-row"), e.getKey() + " is the migrated markup");
            // Empty lines only: the template's preamble is the same length, but JTE writes a line for each attribute it leaves out.
            assertEquals(e.getValue().replaceAll("\\s*\\n+\\s*", "\n").strip(), legacy.rewrite(migrated, true).replaceAll("\\s*\\n+\\s*", "\n").strip(), e.getKey());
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
        for (DatePickerScenarios.Scenario scenario : DateRangePickerScenarios.all()) {
            problems.addAll(DatePickerScenarios.unmet("legacy", scenario, parsed.get(scenario.name())));
        }
        assertEquals(List.of(), problems);
    }
}
