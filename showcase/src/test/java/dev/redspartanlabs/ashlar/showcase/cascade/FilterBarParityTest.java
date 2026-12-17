package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Computed-style and box parity WITH Tailwind present: the twelve states of {@link FilterBarStates} at 375, 639, 640 and 1280 pixels in the four configurations of
 * {@link ParityConfigs#reduced()}, and the two states with every kind of control at 375 and 1280 in the other eighteen. The frozen wrapper on Ashlar's stylesheet and the Filter Bar oracle
 * against the real template on the application stylesheet, every property of every element and every element box, both measured in the same browser. Exact, with the single normalization the
 * other families use (a computed box-shadow without its fully transparent zero-size layers); the hidden legend's clipping is compared separately, by {@link #clipDifferences}.
 *
 * <p>Before the migration both renderings are the same markup, so this proves the harness. After it, it is the migration's parity proof.
 */
class FilterBarParityTest {

    private static final List<String> FINDINGS = new ArrayList<>();
    private static final List<String> CLIP_FINDINGS = new ArrayList<>();
    private static final Map<String, Integer> APPLIED = new LinkedHashMap<>();
    private static int comparisons;
    private static int legends;
    private static int measuredValues;
    private static List<String> controlDifferences;
    private static Map<String, String> consumerLegacy;
    private static Map<String, String> consumerCurrent;

    /** What the hidden legend computes for clipping must be the same in both renderings. */
    static List<String> clipDifferences(String where, String legacy, String current) {
        return TextEntryBrowser.differences(where, legacy, current, new LinkedHashMap<>());
    }

    @BeforeAll
    static void run() throws Exception {
        ParitySession session = ParitySession.open("filter-bar-parity");
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            String scripts = server.ashlarScript("");
            for (ParityConfigs.Config config : ParityConfigs.all()) {
                boolean reduced = FilterBarStates.reduced(config);
                List<Integer> states = reduced ? FilterBarStates.all() : FilterBarStates.swept();
                String legacyUrl = server.registerRaw(FilterBarStates.page(FilterBarBrowser.sheets(true), config, true, scripts, states, false, "", ""));
                String currentUrl = server.registerRaw(FilterBarStates.page(FilterBarBrowser.sheets(false), config, false, scripts, states, false, "", ""));
                try (DevToolsSession cdp = FilterBarStates.pinned(new DevToolsSession(session.chrome().executable()))) {
                    for (int width : reduced ? FilterBarStates.WIDTHS : FilterBarStates.SWEEP_WIDTHS) {
                        String legacy = FilterBarStates.measure(cdp, legacyUrl, width, states);
                        String current = FilterBarStates.measure(cdp, currentUrl, width, states);
                        measuredValues += current.split("\n").length;
                        for (int i : states) {
                            comparisons++;
                            String where = config.id() + " " + width + " " + FilterBarStates.CASES.get(i).key();
                            String l = OverlayBrowser.slice(legacy, FilterBarStates.id(i) + ":");
                            String c = OverlayBrowser.slice(current, FilterBarStates.id(i) + ":");
                            FINDINGS.addAll(TextEntryBrowser.differences(where, FilterBarStates.clipLines(l, false), FilterBarStates.clipLines(c, false), APPLIED));
                            legends += (int) FilterBarStates.clipLines(l, true).lines().count();
                            CLIP_FINDINGS.addAll(clipDifferences(where, FilterBarStates.clipLines(l, true), FilterBarStates.clipLines(c, true)));
                        }
                    }
                    if (config.id().equals("light/none")) {
                        List<Integer> quick = List.of(FilterBarStates.indexOf("quick"));
                        String plain = server.registerRaw(FilterBarStates.page(FilterBarBrowser.sheets(true), config, true, scripts, quick, false, "", ""));
                        String broken = server.registerRaw(FilterBarStates.page(FilterBarBrowser.sheets(true), config, true, scripts, quick, false, "",
                                "[data-field] fieldset > div{column-gap:13px !important}"));
                        controlDifferences = TextEntryBrowser.differences("control", FilterBarStates.measure(cdp, plain, 1280, quick), FilterBarStates.measure(cdp, broken, 1280, quick), new LinkedHashMap<>());
                        consumerLegacy = consumer(cdp, server, true);
                        consumerCurrent = consumer(cdp, server, false);
                    }
                }
            }
        }
    }

    /** A direct child with the CONSUMER's own width and margin utilities, and a button with the consumer's own width: what each computes to, stacked and in a row. */
    private static Map<String, String> consumer(DevToolsSession cdp, CascadeFixtureServer server, boolean legacyRendering) throws Exception {
        StringBuilder links = new StringBuilder();
        FilterBarBrowser.sheets(legacyRendering).forEach(href -> links.append("<link rel=\"stylesheet\" href=\"").append(href).append("\">"));
        String content = "<div data-own=\"div\" class=\"w-64 mb-4\">own width and margin</div><button data-own=\"button\" type=\"button\" class=\"w-64\">own width</button>";
        String url = server.registerRaw("<!doctype html><html data-theme=\"light\"><head><meta charset=\"utf-8\">" + links + "</head><body style=\"margin:8px\">"
                + FilterBarBrowser.markup(legacyRendering, "Quick filters", content) + "</body></html>");
        Map<String, String> out = new LinkedHashMap<>();
        for (int width : new int[] {375, 1280}) {
            FilterBarStates.load(cdp, url, width);
            for (String part : List.of("div", "button")) {
                out.put(width + " " + part, cdp.evaluate("(function(){var s=getComputedStyle(document.querySelector('[data-own=\"" + part + "\"]'));return s.width+' '+s.marginBottom})()"));
            }
        }
        return out;
    }

    @Test
    void everyStateComputesTheSameWithTailwindPresent() {
        assertEquals(List.of(), FINDINGS.size() > 60 ? FINDINGS.subList(0, 60) : FINDINGS);
    }

    @Test
    void theHiddenLegendIsClippedAsExpected() {
        assertEquals(List.of(), CLIP_FINDINGS.size() > 20 ? CLIP_FINDINGS.subList(0, 20) : CLIP_FINDINGS);
    }

    @Test
    void theBarsVariantsBeatAConsumersOwnUtilitiesOnADirectChild() {
        Map<String, String> legacy = Map.of("375 div", "359px 0px", "375 button", "256px 0px", "1280 div", "192px 0px", "1280 button", "256px 0px");
        assertEquals(legacy, consumerLegacy);
        assertEquals(legacy, consumerCurrent);
    }

    @Test
    void theComparisonIsNotVacuous() {
        assertEquals(12, FilterBarStates.CASES.size());
        assertEquals(4 * 12 * 4 + 18 * 2 * 2, comparisons);
        assertTrue(measuredValues > 100_000, "measured values: " + measuredValues);
        assertTrue(legends >= comparisons - 4 * 4, "every state with a bar measured its legend: " + legends);
        assertNotEquals(List.of(), controlDifferences, "a wider gap must be seen");
        assertTrue(Set.of("invisible-shadow-layers").containsAll(APPLIED.keySet()), APPLIED.toString());
    }
}
