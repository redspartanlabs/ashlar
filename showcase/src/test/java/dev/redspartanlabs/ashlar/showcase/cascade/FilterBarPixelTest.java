package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Byte-exact pixel parity: the twelve states of {@link FilterBarStates} at 375 and 1280 pixels in the four configurations of {@link ParityConfigs#reduced()}, and the two states with every kind
 * of control at 1280 in the other eighteen. One browser takes both renderings' pictures. The default browser command, with no raster switch, no tolerance and no retry.
 */
class FilterBarPixelTest {

    private static final List<String> MISMATCHES = new ArrayList<>();
    private static final Set<String> DISTINCT = new HashSet<>();
    private static final Map<String, String> CONTROLS = new LinkedHashMap<>();
    private static String controlOriginal;
    private static int compared;

    private static String shot(DevToolsSession cdp, String fieldId) throws Exception {
        DatePickerStates.settle(cdp);
        String box = cdp.evaluate("(function(){var b=document.querySelector('[data-field=\"" + fieldId + "\"]').getBoundingClientRect();return JSON.stringify({x:b.x+scrollX-6,y:b.y+scrollY-6,width:b.width+12,height:b.height+12})})()");
        String response = cdp.call("Page.captureScreenshot", "{\"clip\":" + box.replace("}", ",\"scale\":1}") + "}");
        int at = response.indexOf("\"data\":\"");
        assertTrue(at > 0, response);
        return response.substring(at + 8, response.indexOf('"', at + 8));
    }

    private static Map<String, String> capture(DevToolsSession cdp, String url, int width, List<Integer> states) throws Exception {
        FilterBarStates.load(cdp, url, width);
        Map<String, String> pictures = new LinkedHashMap<>();
        for (int i : states) {
            FilterBarStates.prepare(cdp, i);
            FilterBarStates.make(cdp, i);
            FilterBarStates.verify(cdp, i, width);
            pictures.put(FilterBarStates.CASES.get(i).key(), shot(cdp, FilterBarStates.id(i)));
            FilterBarStates.undo(cdp);
        }
        return pictures;
    }

    @BeforeAll
    static void run() throws Exception {
        ParitySession session = ParitySession.open("filter-bar-pixels");
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            String scripts = server.ashlarScript("");
            for (ParityConfigs.Config config : ParityConfigs.all()) {
                boolean reduced = FilterBarStates.reduced(config);
                List<Integer> states = reduced ? FilterBarStates.all() : FilterBarStates.swept();
                String legacyUrl = server.registerRaw(FilterBarStates.page(FilterBarBrowser.sheets(true), config, true, scripts, states, false, "", ""));
                String currentUrl = server.registerRaw(FilterBarStates.page(FilterBarBrowser.sheets(false), config, false, scripts, states, false, "", ""));
                try (DevToolsSession cdp = FilterBarStates.pinned(new DevToolsSession(session.chrome().executable()))) {
                    for (int width : reduced ? FilterBarStates.SWEEP_WIDTHS : List.of(1280)) {
                        Map<String, String> legacy = capture(cdp, legacyUrl, width, states);
                        Map<String, String> current = capture(cdp, currentUrl, width, states);
                        compared += legacy.size();
                        legacy.forEach((key, picture) -> {
                            if (!picture.equals(current.get(key))) {
                                MISMATCHES.add(config.id() + " " + width + " " + key);
                            }
                        });
                        if (config.id().equals("light/none")) {
                            DISTINCT.addAll(legacy.values());
                        }
                    }
                    if (config.id().equals("light/none")) {
                        List<Integer> one = List.of(FilterBarStates.indexOf("full-row"));
                        controlOriginal = capture(cdp, legacyUrl, 1280, one).get("full-row");
                        for (Map.Entry<String, String> control : Map.of(
                                "gap", "[data-field] fieldset > div{column-gap:13px !important}",
                                "width", "[data-field] fieldset > div > :not(button){width:11rem !important}",
                                "alignment", "[data-field] fieldset > div{align-items:flex-start !important}",
                                "legend", "[data-field] fieldset > legend{position:static !important;width:auto !important;height:auto !important;clip-path:none !important}").entrySet()) {
                            String url = server.registerRaw(FilterBarStates.page(FilterBarBrowser.sheets(true), config, true, scripts, one, false, "", control.getValue()));
                            CONTROLS.put(control.getKey(), capture(cdp, url, 1280, one).get("full-row"));
                        }
                    }
                }
            }
        }
    }

    @Test
    void everyStateIsPaintedByteForByteTheSame() {
        assertEquals(List.of(), MISMATCHES);
    }

    @Test
    void theComparisonIsNotVacuous() {
        assertEquals(4 * 12 * 2 + 18 * 2, compared);
        assertTrue(DISTINCT.size() >= 18, "the states are pictured differently from each other: " + DISTINCT.size());
    }

    @Test
    void theComparisonSeesTheGapTheWidthTheAlignmentAndAVisibleLegend() {
        assertEquals(4, CONTROLS.size());
        CONTROLS.forEach((name, picture) -> assertNotEquals(controlOriginal, picture, "a broken " + name + " must make a different picture"));
    }
}
