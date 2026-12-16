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
 * Computed-style parity WITH Tailwind present: every state of {@link DatePickerStates#CASES} (at rest, hovered, focused, the three calendar views, every tone of a cell, invalid, in the Filter
 * Bar's row) in all 22 configurations (light and dark, with no skin and with each of the ten), the legacy markup with the frozen legacy script on the Date Picker oracle (the pre-migration
 * stylesheet plus the legacy classes of the template and of the script) against the real template with the real script on the application stylesheet, every property of every element of the
 * component and every element box. Exact, with the single normalization the other families use: a computed box-shadow with its fully transparent zero-size layers removed
 * ({@link TextEntryBrowser#visibleShadow}). Every state is made with trusted input, on a fixed clock.
 */
class DatePickerParityTest {

    private static final List<String> FINDINGS = new ArrayList<>();
    private static final Map<String, Integer> APPLIED = new LinkedHashMap<>();
    private static int configurations;
    private static int measuredValues;
    private static String oracleCss;
    private static String legacyBody;
    private static List<String> uncompiled;

    /** Every class the legacy rendering can carry: the markup's (and the error list it holds as data) and the ones the legacy script writes, adds and removes. */
    static Set<String> legacyTokens() throws Exception {
        Set<String> tokens = new TreeSet<>();
        add(tokens, DatePickerBrowser.legacyFixture(), "(?:class|data-date-picker-error-classes)=\"([^\"]*)\"");
        add(tokens, DatePickerBrowser.legacyScript(), "(?:className =|classList\\.(?:add|remove|toggle)\\()\\s*\"([^\"]*)\"");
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
        ParitySession session = ParitySession.open("date-picker-parity");
        oracleCss = Files.readString(session.generatedDir().resolve("date-picker-oracle.css"));
        uncompiled = legacyTokens().stream().filter(t -> !compiles(oracleCss, t)).toList();
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            String legacyBase = server.registerScriptsOverAshlar(Map.of("date-picker.js", DatePickerBrowser.legacyScript()));
            String currentBase = server.ashlarScript("");
            for (ParityConfigs.Config config : ParityConfigs.all()) {
                String legacyHtml = DatePickerStates.page(List.of(ParityFrames.generated("date-picker-oracle.css")), config, true, legacyBase);
                legacyBody = legacyHtml;
                String legacyUrl = server.registerRaw(legacyHtml);
                String currentUrl = server.registerRaw(DatePickerStates.page(List.of(ParityFrames.APP), config, false, currentBase));
                String legacy;
                String current;
                try (DevToolsSession cdp = DatePickerStates.pinned(new DevToolsSession(session.chrome().executable()))) {
                    legacy = DatePickerStates.measure(cdp, legacyUrl);
                    current = DatePickerStates.measure(cdp, currentUrl);
                }
                configurations++;
                measuredValues += legacy.split("\n").length;
                for (int i = 0; i < DatePickerStates.CASES.size(); i++) {
                    FINDINGS.addAll(TextEntryBrowser.differences(config.id() + " " + DatePickerStates.CASES.get(i).key(), OverlayBrowser.slice(legacy, DatePickerStates.id(i) + ":"),
                            OverlayBrowser.slice(current, DatePickerStates.id(i) + ":"), APPLIED));
                }
            }
        }
    }

    @Test
    void everyStateComputesTheSameInEveryConfigurationWithTailwindPresentExceptTheApprovedColor() {
        List<String> unexplained = FINDINGS.stream().filter(f -> !DatePickerStates.approved(f)).toList();
        assertEquals(List.of(), unexplained.size() > 60 ? unexplained.subList(0, 60) : unexplained);
    }

    @Test
    void theApprovedDarkColorDifferenceIsExactlyWhereItWasApproved() {
        assertEquals(DatePickerStates.expectedApprovedKeys(), DatePickerStates.approvedKeys(FINDINGS.stream().filter(DatePickerStates::approved).toList()));
    }

    @Test
    void theComparisonIsNotVacuous() {
        assertEquals(22, configurations);
        assertEquals(CASES, DatePickerStates.CASES.size());
        assertTrue(measuredValues > 1_000_000, "expected over a million measured values, got " + measuredValues);
        assertEquals(List.of(), uncompiled, "every legacy class must be compiled into the oracle, or an unstyled legacy would match an unstyled current rendering");
        assertTrue(legacyTokens(List.of("ring-sky-400", "hover:bg-sky-50", "bg-blue-600", "grid-cols-3")), "the script's own classes are among the legacy ones");
    }

    private static boolean legacyTokens(List<String> expected) {
        try {
            return legacyTokens().containsAll(expected);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static final int CASES = 59;

    @Test
    void theLegacyRenderingCannotBorrowTheMigratedStyling() {
        for (String own : List.of(".ash-date-picker", "--ash-date-picker")) {
            assertTrue(!oracleCss.contains(own), "the oracle must not contain " + own);
        }
        assertTrue(!legacyBody.contains("ash-date-picker") && !legacyBody.contains("data-tone="), "the legacy markup carries no migrated class or state attribute");
        assertTrue(legacyBody.contains("w-72") && legacyBody.contains("shadow-lg") && legacyBody.contains("data-date-picker-error-classes"), "the legacy markup is the legacy markup");
    }

    @Test
    void theOnlyNormalizationAppliedIsTheDocumentedOne() {
        assertTrue(Set.of("invisible-shadow-layers").containsAll(APPLIED.keySet()), APPLIED.toString());
    }
}
