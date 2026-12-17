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
 * Computed-style parity WITH Tailwind present: every state of {@link DateRangePickerStates#CASES} (at rest, hovered, focused, with a calendar open, invalid, in a Filter Bar's row, at the
 * widths of {@code 639}, {@code 640} and {@code 641} pixels and at a phone's and a wide desktop's) in all 22 configurations (the responsive ones in four), the frozen legacy rendering (the
 * wrapper's Tailwind classes, the frozen script, Ashlar's stylesheet and the Date Range Picker oracle) against the real template with the real script on the application stylesheet, every
 * property of every element of the component and every element box. Exact, with the single normalization the other families use: a computed box-shadow with its fully transparent zero-size
 * layers removed ({@link TextEntryBrowser#visibleShadow}). Every state is made with trusted input, on a fixed clock.
 *
 * <p>Before the migration both renderings are the same markup, so this proves the harness: that the frozen rendering on Ashlar's stylesheet and the oracle is the rendering the application
 * stylesheet gives. After it, it is the migration's parity proof.
 */
class DateRangePickerParityTest {

    private static final List<String> FINDINGS = new ArrayList<>();
    private static final Map<String, Integer> APPLIED = new LinkedHashMap<>();
    private static int configurations;
    private static int measuredValues;
    private static int comparedCases;
    private static String oracleCss;
    private static String legacyBody;
    private static List<String> uncompiled;

    /** Every class the frozen rendering carries (the wrapper's classes; the script writes none but toggles the one in the markup). */
    static Set<String> legacyTokens() throws Exception {
        Set<String> tokens = new TreeSet<>();
        add(tokens, DateRangePickerBrowser.legacyFixture(), "class=\"([^\"]*)\"");
        add(tokens, DateRangePickerBrowser.legacyScript(), "classList\\.(?:add|remove|toggle)\\(\\s*\"([^\"]*)\"");
        tokens.removeIf(t -> t.startsWith("ash-"));
        return tokens;
    }

    private static void add(Set<String> tokens, String text, String regex) {
        Matcher m = Pattern.compile(regex).matcher(text);
        while (m.find()) {
            for (String t : m.group(1).trim().split("\\s+")) {
                if (!t.isEmpty()) {
                    tokens.add(t);
                }
            }
        }
    }

    /** Whether the oracle defines a rule for the class: the selector as Tailwind writes it, followed by what can follow a class in a selector. */
    private static boolean compiles(String css, String token) {
        String selector = "." + token.replaceAll("([:/.\\[\\]()=,#%&>*])", "\\\\$1");
        return Pattern.compile(Pattern.quote(selector) + "[{:,\\[\\s>+~)]").matcher(css).find();
    }

    @BeforeAll
    static void run() throws Exception {
        ParitySession session = ParitySession.open("date-range-picker-parity");
        oracleCss = Files.readString(session.generatedDir().resolve("date-range-picker-oracle.css"));
        uncompiled = legacyTokens().stream().filter(t -> !compiles(oracleCss, t)).toList();
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            String legacyBase = server.registerScriptsOverAshlar(Map.of("date-range-picker.js", DateRangePickerBrowser.legacyScript()));
            String currentBase = server.ashlarScript("");
            for (ParityConfigs.Config config : ParityConfigs.all()) {
                String legacyHtml = DateRangePickerStates.page(DateRangePickerBrowser.sheets(true), config, true, legacyBase);
                legacyBody = legacyHtml;
                String legacyUrl = server.registerRaw(legacyHtml);
                String currentUrl = server.registerRaw(DateRangePickerStates.page(DateRangePickerBrowser.sheets(false), config, false, currentBase));
                String legacy;
                String current;
                try (DevToolsSession cdp = DateRangePickerStates.pinned(new DevToolsSession(session.chrome().executable()))) {
                    legacy = DateRangePickerStates.measure(cdp, legacyUrl, config);
                    current = DateRangePickerStates.measure(cdp, currentUrl, config);
                }
                configurations++;
                measuredValues += legacy.split("\n").length;
                for (int i : DateRangePickerStates.casesFor(config)) {
                    comparedCases++;
                    FINDINGS.addAll(TextEntryBrowser.differences(config.id() + " " + DateRangePickerStates.CASES.get(i).key(), OverlayBrowser.slice(legacy, DateRangePickerStates.id(i) + ":"),
                            OverlayBrowser.slice(current, DateRangePickerStates.id(i) + ":"), APPLIED));
                }
            }
        }
    }

    @Test
    void everyStateComputesTheSameInEveryConfigurationWithTailwindPresent() {
        assertEquals(List.of(), FINDINGS.size() > 60 ? FINDINGS.subList(0, 60) : FINDINGS);
    }

    @Test
    void theComparisonIsNotVacuous() throws Exception {
        assertEquals(22, configurations);
        long responsive = DateRangePickerStates.CASES.stream().filter(DateRangePickerStates.Case::responsive).count();
        assertEquals(22L * (DateRangePickerStates.CASES.size() - responsive) + 4L * responsive, comparedCases);
        assertTrue(measuredValues > 500_000, "expected over half a million measured values, got " + measuredValues);
        assertEquals(List.of(), uncompiled, "every legacy class must be compiled into the oracle, or an unstyled legacy would match an unstyled current rendering");
        assertTrue(legacyTokens().containsAll(List.of("sm:flex-row", "sm:flex-1", "sm:flex", "text-slate-400", "dark:text-slate-500", "shrink-0")), "the wrapper's classes are among the legacy ones");
        for (int width : List.of(375, 639, 640, 641, 1280)) {
            assertTrue(DateRangePickerStates.CASES.stream().anyMatch(c -> c.width() == width), "a case at " + width + "px");
        }
    }

    @Test
    void theLegacyRenderingCannotBorrowTheMigratedStyling() {
        for (String own : List.of(".ash-date-range-picker", "--ash-date-range-picker")) {
            assertTrue(!oracleCss.contains(own), "the oracle must not contain " + own);
        }
        assertTrue(legacyBody.contains("sm:flex-row") && legacyBody.contains("data-date-range-picker"), "the legacy markup is the legacy markup");
    }

    @Test
    void theOnlyNormalizationAppliedIsTheDocumentedOne() {
        assertTrue(Set.of("invisible-shadow-layers").containsAll(APPLIED.keySet()), APPLIED.toString());
    }
}
