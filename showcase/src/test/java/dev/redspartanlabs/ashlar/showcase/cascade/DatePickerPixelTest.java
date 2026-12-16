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
 * The Date Picker's painting, compared in PIXELS, in the same browser: a screenshot of every state of {@link DatePickerStates#CASES} in the legacy rendering and in the current rendering, in one
 * browser process, in all 22 configurations, with identical bytes required everywhere but the one approved dark-mode color difference. No golden image is stored: painting differs by operating system and browser version, so only a rendering of the same
 * page in the same browser is a fair reference. The states are made by trusted input on a fixed clock; the page switches transitions off.
 *
 * <p>The browser is started with {@code --disable-partial-raster}. Measured on this component before the Date Picker was migrated: with the default browser, 5 of 531 pictures of the legacy
 * rendering differed from a second picture of the SAME legacy rendering, in different states from run to run; with the flag, none of 531 did (legacy against current: none of 531). The flag
 * changes how Chrome re-rasterizes a tile, not what is painted; the comparison stays byte for byte, and the controls below still have to tell a changed border and a changed cell apart.
 */
class DatePickerPixelTest {

    /** The one switch the pixel browsers of the Date Picker have beyond the harness's own (see the class comment); the same switch as {@link TablePixelTest#RASTER_FLAG}. */
    static final String RASTER_FLAG = "--disable-partial-raster";

    /** A browser for pixel captures of the Date Picker. Every browser this suite opens comes from here. */
    static DevToolsSession pixelBrowser(java.nio.file.Path chrome) throws Exception {
        return DevToolsSession.withStartupFlag(chrome, RASTER_FLAG);
    }

    private static final List<String> MISMATCHES = new ArrayList<>();
    private static final Set<String> DISTINCT_LIGHT = new HashSet<>();
    private static final Set<String> DISTINCT_DARK = new HashSet<>();
    private static int compared;
    private static String controlOriginal;
    private static String controlBrokenBorder;
    private static String controlBrokenCell;
    private static String controlOpen;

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

    /** Every case's picture from one page, with its state made by real input while it is taken. */
    static Map<String, String> capture(DevToolsSession cdp, String url, int only) throws Exception {
        DatePickerStates.load(cdp, url);
        Map<String, String> pictures = new LinkedHashMap<>();
        for (int i = 0; i < DatePickerStates.CASES.size(); i++) {
            if (only >= 0 && i != only) {
                continue;
            }
            DatePickerStates.prepare(cdp, i);
            DatePickerStates.make(cdp, i);
            DatePickerStates.verify(cdp, i);
            pictures.put(DatePickerStates.CASES.get(i).key(), shot(cdp, DatePickerStates.id(i)));
            DatePickerStates.undo(cdp);
        }
        return pictures;
    }

    @BeforeAll
    static void run() throws Exception {
        ParitySession session = ParitySession.open("date-picker-pixels");
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            String legacyBase = server.registerScriptsOverAshlar(Map.of("date-picker.js", DatePickerBrowser.legacyScript()));
            String currentBase = server.ashlarScript("");
            for (ParityConfigs.Config config : ParityConfigs.all()) {
                String legacyUrl = server.registerRaw(DatePickerStates.page(List.of(ParityFrames.generated("date-picker-oracle.css")), config, true, legacyBase));
                String currentUrl = server.registerRaw(DatePickerStates.page(List.of(ParityFrames.APP), config, false, currentBase));
                Map<String, String> legacy;
                Map<String, String> current;
                // One browser holds BOTH renderings: the comparison is always between two pictures taken by the same browser process.
                try (DevToolsSession cdp = DatePickerStates.pinned(pixelBrowser(session.chrome().executable()))) {
                    legacy = capture(cdp, legacyUrl, -1);
                    current = capture(cdp, currentUrl, -1);
                    if (config.id().equals("light/none")) {
                        controlOriginal = legacy.get("rest-empty");
                        controlOpen = legacy.get("open-empty");
                        controlBrokenBorder = broken(cdp, server, config, legacyBase, "[data-date-picker-trigger]{border-color:rgb(255,0,0) !important}", "rest-empty");
                        controlBrokenCell = broken(cdp, server, config, legacyBase, "[data-date-picker-days] button:nth-of-type(20){background-color:rgb(255,0,0) !important}", "open-empty");
                    }
                }
                compared += DatePickerStates.CASES.size();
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
        String page = DatePickerStates.page(List.of(ParityFrames.generated("date-picker-oracle.css")), config, true, legacyBase).replace("</head>", "<style>" + css + "</style></head>");
        return capture(cdp, server.registerRaw(page), DatePickerStates.indexOf(key)).get(key);
    }

    @Test
    void everyStateIsPaintedByteForByteTheSameInEveryConfigurationExceptTheApprovedOne() {
        // The approved D-P1 difference (DatePickerStates.APPROVED_CASE) must be there in every dark configuration, and nothing else anywhere.
        assertEquals(ParityConfigs.all().stream().filter(c -> c.theme().equals("dark")).map(c -> c.id() + " " + DatePickerStates.APPROVED_CASE).toList(), MISMATCHES);
    }

    @Test
    void theComparisonIsNotVacuous() {
        assertEquals(22 * DatePickerStates.CASES.size(), compared);
        assertTrue(DISTINCT_LIGHT.size() >= 40, "the light states are pictured differently from each other: " + DISTINCT_LIGHT.size());
        assertTrue(DISTINCT_DARK.size() >= 40, "the dark states are pictured differently from each other: " + DISTINCT_DARK.size());
        Set<String> both = new HashSet<>(DISTINCT_LIGHT);
        both.retainAll(DISTINCT_DARK);
        assertTrue(both.isEmpty(), "no dark picture is a light picture");
    }

    @Test
    void theComparisonIsSensitiveToAChangeOfTheBorderAndOfOneCell() {
        assertNotEquals(controlOriginal, controlBrokenBorder, "a red border must make a different picture, or the pixel comparison could not see a border");
        assertNotEquals(controlOpen, controlBrokenCell, "one red cell must make a different picture, or the pixel comparison could not see the calendar");
    }
}
