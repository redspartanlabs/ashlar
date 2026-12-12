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
 * Freezes the Select as it was before its CSS migration: a verbatim copy of {@code select.js} (2b34f6d, the scrollbar-press correction of #52 included) driving the legacy Tailwind markup the
 * template rendered at that commit, with every step of every scenario of {@link SelectScenarios} written down in {@code select-legacy-transcripts.txt}.
 *
 * <p>It fails if the copy of the script is edited (its SHA-256, recomputed here, is the one its provenance header states and the one this test pins), if the legacy markup file is edited (its
 * SHA-256 is pinned), if the legacy class strings are edited, or if the legacy rendering stops producing the recorded transcripts. Without it, an edit to the copy that "fixed" a difference
 * would make the equality meaningless.
 *
 * <p>The migrated template is no longer the frozen markup, which is the point: it is checked here only for what it must no longer carry (a Tailwind class, the error class list), and the other
 * suites compare what it does with what the frozen markup did. (Until the migration, this test also checked that the unchanged template rendered exactly the frozen markup, which is what makes
 * the markup a faithful record of it rather than a rewrite; the markup's hash is pinned below instead.)
 */
class SelectLegacyCharacterizationTest {

    /** SHA-256 of the original {@code select.js} (LF line endings), the value in the copy's provenance header. */
    private static final String ORIGINAL_SHA256 = "bcb5cae1e423640edcc6460c745f7c38d3f05061b1ed9cae400906ffdc4140cc";
    private static final String MARKER = "// ==== END OF PROVENANCE HEADER (the original file follows byte for byte) ====\n";
    /** SHA-256 of the frozen markup file {@code select-legacy.html} (LF line endings). */
    private static final String FIXTURE_SHA256 = "60d39bcd0dd6d773c632db035bc28268f81fb749650ae59bf7142e56c0cdeecb";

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
        recorded = SelectBrowser.resource("/parity/select/select-legacy-transcripts.txt");
        ParitySession session = ParitySession.open("select-legacy-characterization");
        List<SelectScenarios.Scenario> scenarios = SelectScenarios.everything();
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            Map<String, List<String>> legacy = SelectScenarios.runAll(session, server, true, scenarios, false);
            actual = SelectScenarios.transcript(scenarios, legacy);
        }
        Files.writeString(session.generatedDir().resolve("select-legacy-transcripts.actual.txt"), actual);
    }

    @Test
    void theFrozenScriptIsTheOriginalSelect() throws Exception {
        String legacyScript = SelectBrowser.resource("/parity/select/select-legacy.js");
        int at = legacyScript.indexOf(MARKER);
        assertTrue(at > 0, "the provenance marker is there");
        String original = legacyScript.substring(at + MARKER.length());
        assertEquals(ORIGINAL_SHA256, sha256(original), "the copy below the marker must be the original select.js");
        assertTrue(legacyScript.contains(ORIGINAL_SHA256), "the provenance header states the same hash");
        assertTrue(original.contains("menu.classList.contains(\"hidden\")") && original.contains("trigger.dataset.selectErrorClasses"), "it is the Tailwind-class script");
    }

    @Test
    void theFrozenMarkupIsTheOriginalMarkup() throws Exception {
        assertEquals(FIXTURE_SHA256, sha256(SelectBrowser.legacyFixture()), "select-legacy.html must not be edited");
        assertEquals(List.copyOf(SelectBrowser.VARIANTS.keySet()), List.copyOf(SelectBrowser.legacyMarkups().keySet()), "one marked section per variant, in order");
    }

    @Test
    void theMigratedScriptHoldsNoClassListAndDoesNotReadTheRemovedErrorClassAttribute() throws Exception {
        // D-S2: data-select-error-classes is removed from the template AND the script; the script swaps no class list, and states its state in attributes.
        String script = OverlayBrowser.script("/META-INF/resources/ashlar/js/select.js");
        assertTrue(!script.contains("error-classes") && !script.contains("errorClasses") && !script.contains("classList"), "no class list is read, swapped or toggled");
        assertTrue(script.contains("menu.hidden = true") && script.contains("dataset.state = \"open\"") && script.contains("errorMessage.hidden") && script.contains("clearButton.hidden"),
                "the state is written as attributes");
        // The scroll-bar press guard is the one PickerScrollbarPressTest pins, still there and still the only place that cancels a press.
        assertEquals(2, script.split("isScrollbarPress", -1).length - 1, "the guard's definition and its one call");
    }

    @Test
    void theMigratedTemplateCarriesNoTailwindClassAndNoErrorClassList() throws Exception {
        java.util.regex.Pattern classes = java.util.regex.Pattern.compile("class=\"([^\"]*)\"");
        for (String key : SelectBrowser.VARIANTS.keySet()) {
            String live = SelectBrowser.realTemplate(key);
            assertTrue(!live.contains("data-select-error-classes"), key + ": the error class list is gone");
            assertTrue(live.length() > 3000, "variant " + key + " is a whole Select");
            java.util.regex.Matcher m = classes.matcher(live);
            int seen = 0;
            while (m.find()) {
                for (String token : m.group(1).trim().split("\\s+")) {
                    seen++;
                    // The navbar's and the Filter Bar's wrappers are the PAGE's own Tailwind (arbitrary variants), not the component's: they are not in the Select's markup.
                    if (!SelectBrowser.VARIANTS.get(key).before().contains(token)) {
                        assertTrue(token.startsWith("ash-"), key + ": " + token + " is not an Ashlar class");
                    }
                }
            }
            assertTrue(seen > 20, key + ": the classes were read");
            assertTrue(live.contains("data-select-menu") && live.contains("hidden") && live.contains("data-state=\"closed\""), key + ": the list renders closed, by attribute");
            String state = SelectBrowser.VARIANTS.get(key).params().containsKey("value") ? "chosen" : "placeholder";
            assertTrue(live.contains("data-select-value data-state=\"" + state + "\""), key + ": the value states whether anything is chosen (" + state + ")");
        }
    }

    @Test
    void theLegacyClassStringsAreTheOnesTheTemplateHadBeforeTheMigration() throws Exception {
        String basic = SelectBrowser.legacyMarkups().get("basic");
        for (String classes : LEGACY_CLASS_STRINGS) {
            assertTrue(basic.contains(classes), "the legacy markup carries the class string " + classes);
        }
        assertTrue(basic.contains("data-select-error-classes=\"flex w-full items-center justify-between gap-2 rounded-md border border-red-500"), "the legacy trigger carries its whole error class list");
        assertTrue(basic.contains("dark:hover:border-red-400"), "and its dark hover is red-400");
        assertTrue(basic.contains("class=\"text-slate-400 dark:text-slate-500 truncate\""), "the placeholder is a pair of Tailwind classes on the value, which the ten skins read");
        assertTrue(SelectBrowser.legacyMarkups().get("clearable").contains("class=\"hidden absolute inset-y-0 right-1 items-center rounded px-1"), "the clear button hides with the hidden class");
        assertTrue(SelectBrowser.legacyMarkups().get("clearableselected").contains("class=\"flex absolute inset-y-0 right-1 items-center rounded px-1"), "and shows with flex");
        assertTrue(SelectBrowser.legacyMarkups().get("clearable").contains("py-2 pl-3 pr-8 text-left"), "a clearable trigger reserves pr-8");
        assertTrue(basic.contains("py-2 pl-3 pr-3 text-left"), "a plain one pr-3");
    }

    private static final List<String> LEGACY_CLASS_STRINGS = List.of(
            "class=\"mb-6\" data-select data-placeholder=\"Select an option\"",
            "class=\"mb-2 block text-sm font-medium text-slate-700 dark:text-slate-300\"",
            "class=\"relative w-full max-w-sm\"",
            "class=\"flex w-full items-center justify-between gap-2 rounded-md border border-slate-300 bg-white py-2 pl-3 pr-3 text-left text-slate-900 shadow-sm hover:border-slate-400",
            "class=\"shrink-0 text-slate-400 transition-transform duration-150 ease-out motion-reduce:transition-none dark:text-slate-500\"",
            "class=\"absolute z-10 mt-1 hidden max-h-64 w-full origin-top scale-95 overflow-auto rounded-md bg-white py-1 opacity-0 shadow-lg ring-1 ring-slate-200",
            "class=\"mt-1 hidden text-sm text-red-600 dark:text-red-400\"");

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
    void theLegacyRenderingMeetsEveryExpectationWrittenFromWhatASelectIsFor() {
        List<String> problems = new ArrayList<>();
        Map<String, List<String>> parsed = SelectScenarios.parse(actual);
        for (SelectScenarios.Scenario scenario : SelectScenarios.everything()) {
            problems.addAll(SelectScenarios.unmet("legacy", scenario, parsed.get(scenario.name())));
        }
        assertEquals(List.of(), problems);
    }
}
