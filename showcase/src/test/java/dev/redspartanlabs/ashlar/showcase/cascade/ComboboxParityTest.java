package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Computed-style parity WITH Tailwind present: every state of {@link ComboboxStates#CASES} (at rest, hovered, opened, with an option under the pointer, filtered, invalid) in all 22
 * configurations (light and dark, with no skin and with each of the ten), the legacy markup with the frozen legacy script on the Combobox oracle (the pre-migration stylesheet plus the
 * legacy classes) against the real template with the real script on the application stylesheet, every property of every element of the component and every element box. Exact, with the
 * single normalization the other families use: a computed box-shadow with its fully transparent zero-size layers removed ({@link TextEntryBrowser#visibleShadow}), because Tailwind composes
 * its shadow from five layers and leaves the unused ones transparent. Every state is made with trusted input.
 *
 * <p>The one intended visual difference (D1) is kept apart from the strict result. A field rendered with {@code error = true} had {@code aria-invalid="true"} and its message from the first
 * paint but a NORMAL border, hover and focus ring until its first native {@code invalid} event turned them red; the migrated field is red from the first paint, because
 * {@code aria-invalid="true"} is what makes it so. The four cases of that kind ({@link ComboboxStates.Case#firstPaintError}) are therefore not required to equal the legacy first paint. They are
 * required to differ from it ONLY in the input's border colors and focus ring (nothing else on any element), in every configuration, and the three first-paint cases with a reference are required
 * to equal, exactly, the LEGACY rendering of the same field after its {@code invalid} event.
 */
class ComboboxParityTest {

    private static final List<String> FINDINGS = new ArrayList<>();
    private static final List<String> DOCUMENTED = new ArrayList<>();
    private static final Set<String> DOCUMENTED_CASES = new TreeSet<>();
    private static final List<String> CORRECTION = new ArrayList<>();
    private static final Set<String> LEGACY_FIRST_PAINT_IS_NOT_RED = new TreeSet<>();
    private static final Set<String> DOCUMENTED_PROPERTIES = Set.of("border-top-color", "border-right-color", "border-bottom-color", "border-left-color", "box-shadow");
    private static final Map<String, Integer> APPLIED = new LinkedHashMap<>();
    private static int configurations;
    private static int measuredValues;
    private static String oracleCss;
    private static String legacyBody;
    private static List<String> uncompiled;

    /** Every class the legacy markup can carry: the static ones and the ones the legacy script adds and swaps in (the error class list is data, in the attribute). */
    static Set<String> legacyTokens() throws Exception {
        Set<String> tokens = new TreeSet<>();
        Matcher m = Pattern.compile("(?:class|data-combobox-error-classes)=\"([^\"]*)\"").matcher(ComboboxBrowser.legacyFixture());
        while (m.find()) {
            for (String t : m.group(1).trim().split("\\s+")) {
                if (!t.isEmpty()) {
                    tokens.add(t);
                }
            }
        }
        tokens.removeIf(t -> t.startsWith("ash-"));
        return tokens;
    }

    /** {@code group} marks the option for the {@code group-aria-selected:} variant on its check mark and is the one class Tailwind writes no rule for. */
    private static final Set<String> MARKER_CLASSES = Set.of("group");

    /**
     * Whether the oracle defines a rule for the class: the selector as Tailwind writes it (every one of {@code : / . [ ] ( ) = , # %} in the name backslash-escaped), followed by what
     * can follow a class in a selector (a block, a pseudo-class, a list, an attribute test, a combinator or the next compound). The shared {@link ParityOracle} does not know the attribute
     * variants ({@code aria-selected:}, {@code data-[active=true]:}), whose selectors continue with {@code [aria-selected=true]}.
     */
    private static boolean compiles(String css, String token) {
        if (MARKER_CLASSES.contains(token)) {
            return true;
        }
        String selector = "." + token.replaceAll("([:/.\\[\\]()=,#%])", "\\\\$1");
        return Pattern.compile(Pattern.quote(selector) + "[{:,\\[\\s>+~]").matcher(css).find();
    }

    @BeforeAll
    static void run() throws Exception {
        ParitySession session = ParitySession.open("combobox-parity");
        oracleCss = Files.readString(session.generatedDir().resolve("combobox-oracle.css"));
        uncompiled = legacyTokens().stream().filter(t -> !compiles(oracleCss, t)).toList();
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            String legacyBase = server.registerScriptsOverAshlar(Map.of("combobox.js", ComboboxBrowser.resource("/parity/combobox/combobox-legacy.js")));
            String currentBase = server.ashlarScript("");
            for (ParityConfigs.Config config : ParityConfigs.all()) {
                String legacyHtml = ComboboxStates.page(List.of(ParityFrames.generated("combobox-oracle.css")), config, true, legacyBase);
                legacyBody = legacyHtml;
                String legacyUrl = server.registerRaw(legacyHtml);
                String currentUrl = server.registerRaw(ComboboxStates.page(List.of(ParityFrames.APP), config, false, currentBase));
                String legacy;
                String current;
                try (DevToolsSession cdp = new DevToolsSession(session.chrome().executable())) {
                    OverlayBrowser.viewport(cdp, 1000, 900);
                    legacy = measure(cdp, legacyUrl);
                    current = measure(cdp, currentUrl);
                }
                configurations++;
                measuredValues += legacy.split("\n").length;
                for (int i = 0; i < ComboboxStates.CASES.size(); i++) {
                    ComboboxStates.Case c = ComboboxStates.CASES.get(i);
                    String legacyLines = OverlayBrowser.slice(legacy, ComboboxStates.id(i) + ":");
                    String currentLines = OverlayBrowser.slice(current, ComboboxStates.id(i) + ":");
                    String where = config.id() + " " + c.key();
                    if (c.reference() != null) {
                        int ref = ComboboxStates.indexOf(c.reference());
                        String afterInvalid = OverlayBrowser.slice(legacy, ComboboxStates.id(ref) + ":").replace(ComboboxStates.id(ref) + ":", ComboboxStates.id(i) + ":");
                        CORRECTION.addAll(TextEntryBrowser.differences(where + " == legacy " + c.reference(), afterInvalid, currentLines, APPLIED));
                        if (!TextEntryBrowser.differences(where, legacyLines, afterInvalid, new LinkedHashMap<>()).isEmpty()) {
                            LEGACY_FIRST_PAINT_IS_NOT_RED.add(where);
                        }
                    } else if (c.firstPaintError()) {
                        List<String> found = TextEntryBrowser.differences(where, legacyLines, currentLines, APPLIED);
                        DOCUMENTED.addAll(found);
                        if (!found.isEmpty()) {
                            DOCUMENTED_CASES.add(where);
                        }
                    } else {
                        FINDINGS.addAll(TextEntryBrowser.differences(where, legacyLines, currentLines, APPLIED));
                    }
                }
            }
        }
    }

    /** Navigates, then makes every case's state in turn and measures it. */
    static String measure(DevToolsSession cdp, String url) throws Exception {
        cdp.navigate(url);
        OverlayBrowser.ready(cdp);
        String sheets = cdp.evaluate("(function(){var ok=[].every.call(document.styleSheets,function(s){try{return s.cssRules.length>0}catch(e){return false}});return document.styleSheets.length+':'+ok})()");
        if (!sheets.endsWith(":true") || sheets.startsWith("0:")) {
            throw new IllegalStateException("every stylesheet must have loaded - infrastructure failure, not a parity result: " + sheets);
        }
        StringBuilder all = new StringBuilder();
        for (int i = 0; i < ComboboxStates.CASES.size(); i++) {
            ComboboxStates.prepare(cdp, i);
            ComboboxStates.make(cdp, i);
            ComboboxStates.verify(cdp, i);
            all.append(cdp.evaluate(OverlayBrowser.measureScript(ComboboxStates.id(i)))).append('\n');
            ComboboxStates.undo(cdp);
        }
        return all.toString();
    }

    @Test
    void everyStateComputesTheSameInEveryConfigurationWithTailwindPresent() {
        assertEquals(List.of(), FINDINGS.size() > 60 ? FINDINGS.subList(0, 60) : FINDINGS);
    }

    @Test
    void theApprovedFirstPaintErrorCorrectionChangesOnlyTheInputsBorderAndFocusRingAndNothingElse() {
        // Every difference between the legacy first-paint error and the migrated one is on the input, in a border color or the focus ring (box-shadow).
        List<String> elsewhere = DOCUMENTED.stream().filter(line -> {
            String[] parts = line.split(" \\| ");
            return !(parts[1].endsWith(":input") && DOCUMENTED_PROPERTIES.contains(parts[2]));
        }).toList();
        assertEquals(List.of(), elsewhere.size() > 30 ? elsewhere.subList(0, 30) : elsewhere);
        // ...and the correction is really there: each of the four cases differs, in each of the 22 configurations.
        assertEquals(22 * 4, DOCUMENTED_CASES.size(), DOCUMENTED_CASES.toString());
    }

    @Test
    void theMigratedFirstPaintErrorEqualsTheLegacyFieldAfterItsInvalidEventExactly() {
        assertEquals(List.of(), CORRECTION.size() > 30 ? CORRECTION.subList(0, 30) : CORRECTION);
        assertEquals(22 * 3, LEGACY_FIRST_PAINT_IS_NOT_RED.size(), "the legacy first paint is not the state after the invalid event, in every configuration: " + LEGACY_FIRST_PAINT_IS_NOT_RED);
    }

    @Test
    void theComparisonIsNotVacuous() {
        assertEquals(22, configurations);
        assertEquals(30, ComboboxStates.CASES.size());
        assertTrue(measuredValues > 100_000, "expected over a hundred thousand measured values, got " + measuredValues);
        assertEquals(List.of(), uncompiled, "every legacy class must be compiled into the oracle, or an unstyled legacy would match an unstyled current rendering");
    }

    @Test
    void theLegacyRenderingCannotBorrowTheMigratedStyling() {
        for (String own : List.of(".ash-combobox", ".ash-listbox", "--ash-combobox", "--ash-listbox")) {
            assertTrue(!oracleCss.contains(own), "the oracle must not contain " + own);
        }
        assertTrue(!legacyBody.contains("ash-combobox") && !legacyBody.contains("ash-listbox") && !legacyBody.contains("data-state="), "the legacy markup carries no migrated class or state attribute");
        assertTrue(legacyBody.contains("origin-top") && legacyBody.contains("scale-95") && legacyBody.contains("data-combobox-error-classes"), "the legacy markup is the legacy markup");
    }

    @Test
    void theOnlyNormalizationAppliedIsTheDocumentedOne() {
        assertTrue(Set.of("invisible-shadow-layers").containsAll(APPLIED.keySet()), APPLIED.toString());
        assertTrue(APPLIED.getOrDefault("invisible-shadow-layers", 0) > 0, "Tailwind's unused shadow layers were met and normalized: " + APPLIED);
    }
}
