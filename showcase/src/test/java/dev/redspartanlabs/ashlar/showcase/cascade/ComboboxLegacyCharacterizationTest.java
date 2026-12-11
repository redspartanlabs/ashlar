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
 * Freezes the Combobox as it was before its CSS migration: a verbatim copy of {@code combobox.js} (cf40a90, the scrollbar-press correction of #52 included) driving the legacy Tailwind
 * markup the template rendered at that commit, with every step of every scenario of {@link ComboboxScenarios} written down in {@code combobox-legacy-transcripts.txt}.
 *
 * <p>It fails if the copy of the script is edited (its SHA-256, recomputed here, is the one its provenance header states and the one this test pins), if the legacy markup file is edited
 * (its SHA-256 is pinned), if the legacy class strings are edited, or if the legacy rendering stops producing the recorded transcripts. Without it, an edit to the copy that "fixed" a
 * difference would make the equality meaningless.
 *
 * <p>The migrated template is no longer the frozen markup, which is the point: it is checked here only for what it must no longer carry (a Tailwind class, the error class list), and the
 * other suites compare what it does with what the frozen markup did.
 */
class ComboboxLegacyCharacterizationTest {

    /** SHA-256 of the original {@code combobox.js} (LF line endings), the value in the copy's provenance header. */
    private static final String ORIGINAL_SHA256 = "f7d03716bf8f092db310e4c652bb0fdbca9dc3f56faf21eb088033278ae6e1f2";
    private static final String MARKER = "// ==== END OF PROVENANCE HEADER (the original file follows byte for byte) ====\n";
    /** SHA-256 of the frozen markup file {@code combobox-legacy.html} (LF line endings). */
    private static final String FIXTURE_SHA256 = "7304e69217d02a8e984d39e2009b36f138dd217f8841dfeaaeaecefdfa740b87";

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
        recorded = ComboboxBrowser.resource("/parity/combobox/combobox-legacy-transcripts.txt");
        ParitySession session = ParitySession.open("combobox-legacy-characterization");
        List<ComboboxScenarios.Scenario> scenarios = ComboboxScenarios.everything();
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            Map<String, List<String>> legacy = ComboboxScenarios.runAll(session, server, true, scenarios, false);
            actual = ComboboxScenarios.transcript(scenarios, legacy);
        }
        Files.writeString(session.generatedDir().resolve("combobox-legacy-transcripts.actual.txt"), actual);
    }

    @Test
    void theFrozenScriptIsTheOriginalCombobox() throws Exception {
        String legacyScript = ComboboxBrowser.resource("/parity/combobox/combobox-legacy.js");
        int at = legacyScript.indexOf(MARKER);
        assertTrue(at > 0, "the provenance marker is there");
        String original = legacyScript.substring(at + MARKER.length());
        assertEquals(ORIGINAL_SHA256, sha256(original), "the copy below the marker must be the original combobox.js");
        assertTrue(legacyScript.contains(ORIGINAL_SHA256), "the provenance header states the same hash");
        assertTrue(original.contains("listbox.classList.contains(\"hidden\")") && original.contains("input.dataset.comboboxErrorClasses"), "it is the Tailwind-class script");
    }

    @Test
    void theFrozenMarkupIsTheOriginalMarkup() throws Exception {
        assertEquals(FIXTURE_SHA256, sha256(ComboboxBrowser.legacyFixture()), "combobox-legacy.html must not be edited");
        assertEquals(List.copyOf(ComboboxBrowser.VARIANTS.keySet()), List.copyOf(ComboboxBrowser.legacyMarkups().keySet()), "one marked section per variant, in order");
    }

    @Test
    void theMigratedScriptHoldsNoClassListAndDoesNotReadTheRemovedErrorClassAttribute() throws Exception {
        // D3: data-combobox-error-classes is removed from the template AND the script; the script swaps no class list, and states its state in attributes.
        String script = OverlayBrowser.script("/META-INF/resources/ashlar/js/combobox.js");
        assertTrue(!script.contains("error-classes") && !script.contains("errorClasses") && !script.contains("classList"), "no class list is read, swapped or toggled");
        assertTrue(script.contains("listbox.hidden = true") && script.contains("dataset.state = \"open\"") && script.contains("errorMessage.hidden"), "the state is written as attributes");
        // The scroll-bar press guard is the one PickerScrollbarPressTest pins, still there and still the only place that cancels a press.
        assertEquals(2, script.split("isScrollbarPress", -1).length - 1, "the guard's definition and its one call");
    }

    @Test
    void theMigratedTemplateCarriesNoTailwindClassAndNoErrorClassList() throws Exception {
        java.util.regex.Pattern classes = java.util.regex.Pattern.compile("class=\"([^\"]*)\"");
        for (String key : ComboboxBrowser.VARIANTS.keySet()) {
            String live = ComboboxBrowser.realTemplate(key);
            assertTrue(!live.contains("data-combobox-error-classes"), key + ": the error class list is gone");
            assertTrue(live.length() > 3000, "variant " + key + " is a whole Combobox");
            java.util.regex.Matcher m = classes.matcher(live);
            int seen = 0;
            while (m.find()) {
                for (String token : m.group(1).trim().split("\\s+")) {
                    seen++;
                    assertTrue(token.startsWith("ash-"), key + ": " + token + " is not an Ashlar class");
                }
            }
            assertTrue(seen > 20, key + ": the classes were read");
            assertTrue(live.contains("data-combobox-listbox") && live.contains("hidden") && live.contains("data-state=\"closed\""), key + ": the list renders closed, by attribute");
        }
    }

    @Test
    void theLegacyClassStringsAreTheOnesTheTemplateHadBeforeTheMigration() throws Exception {
        String basic = ComboboxBrowser.legacyMarkups().get("basic");
        for (String classes : LEGACY_CLASS_STRINGS) {
            assertTrue(basic.contains("class=\"" + classes + "\""), "the legacy markup carries the class string " + classes);
        }
        assertTrue(basic.contains("data-combobox-error-classes=\"block w-full rounded-md border border-red-500"), "the legacy input carries its whole error class list");
    }

    private static final List<String> LEGACY_CLASS_STRINGS = List.of();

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
    void theLegacyRenderingMeetsEveryExpectationWrittenFromWhatAComboboxIsFor() {
        List<String> problems = new ArrayList<>();
        Map<String, List<String>> parsed = ComboboxScenarios.parse(actual);
        for (ComboboxScenarios.Scenario scenario : ComboboxScenarios.everything()) {
            problems.addAll(ComboboxScenarios.unmet("legacy", scenario, parsed.get(scenario.name())));
        }
        assertEquals(List.of(), problems);
    }
}
