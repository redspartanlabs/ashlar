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
 * The Date Range Picker's painting, compared in PIXELS, in the same browser: a screenshot of every state of {@link DateRangePickerStates#CASES} in the frozen legacy rendering and in the current
 * rendering, in one browser process, in all 22 configurations (the responsive states in four), with identical bytes required everywhere. No golden image is stored: painting differs by
 * operating system and browser version, so only a rendering of the same page in the same browser is a fair reference. The states are made by trusted input on a fixed clock; the page switches
 * transitions off.
 *
 * <p>The browser is the one the Date Picker's pixel suite captures with ({@link DatePickerPixelTest#pixelBrowser}): partial rasterization switched off. Measured on this component before it was
 * migrated, with the default browser, 19 of 770 pictures of the frozen legacy rendering differed from a second picture of the SAME frozen rendering, in different states from run to run
 * (including a plain rest state); the measurement with the switch is recorded in the migration's evidence. The flag changes how Chrome re-rasterizes a tile, not what is painted; the
 * comparison stays byte for byte, and the controls below still have to tell a changed border, cell, connector, legend and error apart.
 */
class DateRangePickerPixelTest {

    /** A browser for pixel captures of the Date Range Picker. Every browser this suite opens comes from here. */
    static DevToolsSession pixelBrowser(java.nio.file.Path chrome) throws Exception {
        return DatePickerPixelTest.pixelBrowser(chrome);
    }

    private static final List<String> MISMATCHES = new ArrayList<>();
    private static final Set<String> DISTINCT_LIGHT = new HashSet<>();
    private static final Set<String> DISTINCT_DARK = new HashSet<>();
    private static int compared;
    private static String controlOriginal;
    private static String controlBrokenBorder;
    private static String controlBrokenCell;
    private static String controlOpen;
    private static String controlConnector;
    private static String controlBrokenConnector;
    private static String controlLegend;
    private static String controlBrokenLegend;
    private static String controlError;
    private static String controlBrokenError;

    private static String clip(DevToolsSession cdp, String box) throws Exception {
        String response = cdp.call("Page.captureScreenshot", "{\"clip\":" + box.replace("}", ",\"scale\":1}") + "}");
        int at = response.indexOf("\"data\":\"");
        assertTrue(at > 0, response);
        return response.substring(at + 8, response.indexOf('"', at + 8));
    }

    private static String shot(DevToolsSession cdp, String fieldId) throws Exception {
        DatePickerStates.settle(cdp);
        String box = cdp.evaluate("(function(){var b=document.querySelector('[data-field=\"" + fieldId + "\"]').getBoundingClientRect();return JSON.stringify({x:b.x+scrollX-6,y:b.y+scrollY-6,width:b.width+12,height:b.height+12})})()");
        return clip(cdp, box);
    }

    /** Every case's picture from one page, with its state made by real input while it is taken ({@code only} is a case's index, or -1 for all of the configuration's). */
    static Map<String, String> capture(DevToolsSession cdp, String url, ParityConfigs.Config config, int only) throws Exception {
        DatePickerStates.load(cdp, url);
        Map<String, String> pictures = new LinkedHashMap<>();
        for (int i : DateRangePickerStates.casesFor(config)) {
            if (only >= 0 && i != only) {
                continue;
            }
            DateRangePickerStates.prepare(cdp, i);
            DateRangePickerStates.make(cdp, i);
            DateRangePickerStates.verify(cdp, i);
            pictures.put(DateRangePickerStates.CASES.get(i).key(), shot(cdp, DateRangePickerStates.id(i)));
            DateRangePickerStates.undo(cdp);
        }
        return pictures;
    }

    @BeforeAll
    static void run() throws Exception {
        ParitySession session = ParitySession.open("date-range-picker-pixels");
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            String legacyBase = server.registerScriptsOverAshlar(Map.of("date-range-picker.js", DateRangePickerBrowser.legacyScript()));
            String currentBase = server.ashlarScript("");
            for (ParityConfigs.Config config : ParityConfigs.all()) {
                String legacyUrl = server.registerRaw(DateRangePickerStates.page(DateRangePickerBrowser.sheets(true), config, true, legacyBase));
                String currentUrl = server.registerRaw(DateRangePickerStates.page(DateRangePickerBrowser.sheets(false), config, false, currentBase));
                Map<String, String> legacy;
                Map<String, String> current;
                // One browser holds BOTH renderings: the comparison is always between two pictures taken by the same browser process.
                try (DevToolsSession cdp = DateRangePickerStates.pinned(pixelBrowser(session.chrome().executable()))) {
                    legacy = capture(cdp, legacyUrl, config, -1);
                    current = capture(cdp, currentUrl, config, -1);
                    if (config.id().equals("light/none")) {
                        controlOriginal = legacy.get("rest-empty");
                        controlOpen = legacy.get("open-end-empty");
                        controlConnector = legacy.get("rest-selected");
                        controlLegend = legacy.get("rest-required");
                        controlError = legacy.get("rest-backwards");
                        controlBrokenBorder = broken(cdp, server, config, legacyBase, "[data-date-picker-trigger]{border-color:rgb(255,0,0) !important}", "rest-empty");
                        controlBrokenCell = broken(cdp, server, config, legacyBase, "[data-date-picker-days] button:nth-of-type(20){background-color:rgb(255,0,0) !important}", "open-end-empty");
                        controlBrokenConnector = broken(cdp, server, config, legacyBase, "[data-date-range-start] ~ [aria-hidden=\"true\"] svg{color:rgb(255,0,0) !important}", "rest-selected");
                        controlBrokenLegend = broken(cdp, server, config, legacyBase, "[data-date-range-picker] legend{margin-bottom:9px !important}", "rest-required");
                        controlBrokenError = broken(cdp, server, config, legacyBase, "[data-date-range-error]{color:rgb(0,0,255) !important}", "rest-backwards");
                    }
                }
                compared += legacy.size();
                for (Map.Entry<String, String> e : legacy.entrySet()) {
                    if (!e.getValue().equals(current.get(e.getKey()))) {
                        MISMATCHES.add(config.id() + " " + e.getKey());
                    }
                }
                if (config.id().equals("light/none")) {
                    DISTINCT_LIGHT.addAll(legacy.values());
                } else if (config.id().equals("dark/none")) {
                    DISTINCT_DARK.addAll(legacy.values());
                }
            }
        }
    }

    private static String broken(DevToolsSession cdp, CascadeFixtureServer server, ParityConfigs.Config config, String legacyBase, String css, String key) throws Exception {
        String page = DateRangePickerStates.page(DateRangePickerBrowser.sheets(true), config, true, legacyBase).replace("</head>", "<style>" + css + "</style></head>");
        return capture(cdp, server.registerRaw(page), config, DateRangePickerStates.indexOf(key)).get(key);
    }

    @Test
    void everyStateIsPaintedByteForByteTheSameInEveryConfiguration() {
        assertEquals(List.of(), MISMATCHES);
    }

    @Test
    void theComparisonIsNotVacuous() {
        long responsive = DateRangePickerStates.CASES.stream().filter(DateRangePickerStates.Case::responsive).count();
        assertEquals(22L * (DateRangePickerStates.CASES.size() - responsive) + 4L * responsive, compared);
        assertTrue(DISTINCT_LIGHT.size() >= 50, "the light states are pictured differently from each other: " + DISTINCT_LIGHT.size());
        assertTrue(DISTINCT_DARK.size() >= 50, "the dark states are pictured differently from each other: " + DISTINCT_DARK.size());
        Set<String> both = new HashSet<>(DISTINCT_LIGHT);
        both.retainAll(DISTINCT_DARK);
        assertTrue(both.isEmpty(), "no dark picture is a light picture");
    }

    @Test
    void theComparisonIsSensitiveToTheTriggerTheCalendarTheConnectorTheLegendAndTheError() {
        assertNotEquals(controlOriginal, controlBrokenBorder, "a red border must make a different picture, or the pixel comparison could not see a border");
        assertNotEquals(controlOpen, controlBrokenCell, "one red cell must make a different picture, or the pixel comparison could not see the calendar");
        assertNotEquals(controlConnector, controlBrokenConnector, "a red connector icon must make a different picture, or the comparison could not see the connector");
        assertNotEquals(controlLegend, controlBrokenLegend, "a legend nine pixels from its pickers must make a different picture, or the comparison could not see the legend's spacing");
        assertNotEquals(controlError, controlBrokenError, "a blue error must make a different picture, or the comparison could not see the error");
    }
}
