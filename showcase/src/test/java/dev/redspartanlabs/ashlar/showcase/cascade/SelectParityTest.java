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
 * Computed-style parity WITH Tailwind present: every state of {@link SelectStates#CASES} (at rest, hovered, focused, opened, with an option under the pointer, clearable, in the navbar's and
 * the Filter Bar's wrappers, invalid) in all 22 configurations (light and dark, with no skin and with each of the ten), the legacy markup with the frozen legacy script on the Select oracle
 * (the pre-migration stylesheet plus the legacy classes) against the real template with the real script on the application stylesheet, every property of every element of the component and
 * every element box. Exact, with the single normalization the other families use: a computed box-shadow with its fully transparent zero-size layers removed
 * ({@link TextEntryBrowser#visibleShadow}), because Tailwind composes its shadow from five layers and leaves the unused ones transparent. Every state is made with trusted input.
 */
class SelectParityTest {

    private static final List<String> FINDINGS = new ArrayList<>();
    private static final Map<String, Integer> APPLIED = new LinkedHashMap<>();
    private static int configurations;
    private static int measuredValues;
    private static String oracleCss;
    private static String legacyBody;
    private static List<String> uncompiled;

    /** Every class the legacy markup can carry: the static ones and the ones the legacy script adds and swaps in (the error class list is data, in the attribute). */
    static Set<String> legacyTokens() throws Exception {
        Set<String> tokens = new TreeSet<>();
        Matcher m = Pattern.compile("(?:class|data-select-error-classes)=\"([^\"]*)\"").matcher(SelectBrowser.legacyFixture());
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
    private static final Set<String> MARKER_CLASSES = Set.of("group", "ash-icon");

    /**
     * Whether the oracle defines a rule for the class: the selector as Tailwind writes it (every one of {@code : / . [ ] ( ) = , # % & > *} in the name backslash-escaped), followed by what
     * can follow a class in a selector (a block, a pseudo-class, a list, an attribute test, a combinator or the next compound). The shared {@link ParityOracle} does not know the attribute
     * variants ({@code aria-selected:}, {@code data-[active=true]:}), whose selectors continue with {@code [aria-selected=true]}.
     */
    private static boolean compiles(String css, String token) {
        if (MARKER_CLASSES.contains(token)) {
            return true;
        }
        String selector = "." + token.replaceAll("([:/.\\[\\]()=,#%&>*])", "\\\\$1");
        return Pattern.compile(Pattern.quote(selector) + "[{:,\\[\\s>+~]").matcher(css).find();
    }

    @BeforeAll
    static void run() throws Exception {
        ParitySession session = ParitySession.open("select-parity");
        oracleCss = Files.readString(session.generatedDir().resolve("select-oracle.css"));
        uncompiled = legacyTokens().stream().filter(t -> !compiles(oracleCss, t)).toList();
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            String legacyBase = server.registerScriptsOverAshlar(Map.of("select.js", SelectBrowser.resource("/parity/select/select-legacy.js")));
            String currentBase = server.ashlarScript("");
            for (ParityConfigs.Config config : ParityConfigs.all()) {
                String legacyHtml = SelectStates.page(List.of(ParityFrames.generated("select-oracle.css")), config, true, legacyBase);
                legacyBody = legacyHtml;
                String legacyUrl = server.registerRaw(legacyHtml);
                String currentUrl = server.registerRaw(SelectStates.page(List.of(ParityFrames.APP), config, false, currentBase));
                String legacy;
                String current;
                try (DevToolsSession cdp = new DevToolsSession(session.chrome().executable())) {
                    OverlayBrowser.viewport(cdp, 1000, 900);
                    legacy = measure(cdp, legacyUrl);
                    current = measure(cdp, currentUrl);
                }
                configurations++;
                measuredValues += legacy.split("\n").length;
                for (int i = 0; i < SelectStates.CASES.size(); i++) {
                    SelectStates.Case c = SelectStates.CASES.get(i);
                    FINDINGS.addAll(TextEntryBrowser.differences(config.id() + " " + c.key(), OverlayBrowser.slice(legacy, SelectStates.id(i) + ":"),
                            OverlayBrowser.slice(current, SelectStates.id(i) + ":"), APPLIED));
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
        for (int i = 0; i < SelectStates.CASES.size(); i++) {
            SelectStates.prepare(cdp, i);
            SelectStates.make(cdp, i);
            SelectStates.verify(cdp, i);
            all.append(cdp.evaluate(OverlayBrowser.measureScript(SelectStates.id(i)))).append('\n');
            all.append(cdp.evaluate(truncationScript(SelectStates.id(i)))).append('\n');
            SelectStates.undo(cdp);
        }
        return all.toString();
    }

    /**
     * The one property of the Select's text that the shared property list does not hold, text-overflow (a long value or label is clipped with an ellipsis, not just clipped), of the value and of
     * every option's label, as extra lines of the case (their element positions are negative, so they never take the place of an element of the component).
     */
    private static String truncationScript(String fieldId) {
        return "(function(){var root=document.querySelector('[data-field=\"" + fieldId + "\"]');var out=[];[].slice.call(root.querySelectorAll('[data-select-value],[data-select-option] > span:first-child'))"
                + ".forEach(function(e,k){out.push(['" + fieldId + ":-'+(k+1)+':'+e.tagName.toLowerCase(),'text-overflow',getComputedStyle(e).textOverflow].join('\\t'))});return out.join('\\n')})()";
    }

    @Test
    void everyStateComputesTheSameInEveryConfigurationWithTailwindPresent() {
        assertEquals(List.of(), FINDINGS.size() > 60 ? FINDINGS.subList(0, 60) : FINDINGS);
    }

    @Test
    void theComparisonIsNotVacuous() {
        assertEquals(22, configurations);
        assertEquals(CASES, SelectStates.CASES.size());
        assertTrue(measuredValues > 100_000, "expected over a hundred thousand measured values, got " + measuredValues);
        assertEquals(List.of(), uncompiled, "every legacy class must be compiled into the oracle, or an unstyled legacy would match an unstyled current rendering");
    }

    private static final int CASES = 37;

    @Test
    void theLegacyRenderingCannotBorrowTheMigratedStyling() {
        for (String own : List.of(".ash-select", "--ash-select")) {
            assertTrue(!oracleCss.contains(own), "the oracle must not contain " + own);
        }
        assertTrue(!legacyBody.contains("ash-select") && !legacyBody.contains("data-state="), "the legacy markup carries no migrated class or state attribute");
        assertTrue(legacyBody.contains("origin-top") && legacyBody.contains("scale-95") && legacyBody.contains("data-select-error-classes"), "the legacy markup is the legacy markup");
    }

    @Test
    void theOnlyNormalizationAppliedIsTheDocumentedOne() {
        assertTrue(Set.of("invisible-shadow-layers").containsAll(APPLIED.keySet()), APPLIED.toString());
    }
}
