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
    private static final List<String> REQUIRED_HELP_FINDINGS = new ArrayList<>();
    private static final Map<String, Integer> REQUIRED_HELP_APPLIED = new LinkedHashMap<>();
    private static int requiredHelpComparisons;
    private static String requiredHelpPicture;
    private static String requiredHelpLowerPicture;
    private static List<String> requiredHelpLowerDifferences;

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
                    if (ParityConfigs.reduced().stream().anyMatch(r -> r.id().equals(config.id()))) {
                        compareRequiredWithHelp(cdp, server, config, legacyBase, currentBase);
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

    /**
     * Required AND help together, which the variants of the matrices hold only apart: the asterisk on the legend, the help text under the pickers and, after a refused submit, each picker's own
     * error between them. Its legacy markup is a fixture of its own ({@code date-range-picker-legacy-required-help.html}, rendered by the unchanged template like the other sections), so
     * the matrices are not grown by it: it is compared here, computed styles with every element box, and pixels, stacked and in a row, in the four configurations of
     * {@link ParityConfigs#reduced()}, in the browser that took the matrix's pictures. The control is a help text three pixels lower.
     */
    private static void compareRequiredWithHelp(DevToolsSession cdp, CascadeFixtureServer server, ParityConfigs.Config config, String legacyBase, String currentBase) throws Exception {
        String legacyMarkup = SelectBrowser.resource("/parity/date-range-picker/date-range-picker-legacy-required-help.html").replace(DatePickerBrowser.TOKEN, "rh");
        Map<String, Object> params = new LinkedHashMap<>(DateRangePickerBrowser.VARIANTS.get("rangerequired").params());
        params.put("helpText", "Both days count.");
        String currentMarkup = OverlayBrowser.renderComponent("date-range-picker.jte", params).replace(DatePickerBrowser.TOKEN, "rh");
        String legacyUrl = server.registerRaw(requiredHelpPage(DateRangePickerBrowser.sheets(true), config, legacyMarkup, legacyBase, ""));
        String currentUrl = server.registerRaw(requiredHelpPage(DateRangePickerBrowser.sheets(false), config, currentMarkup, currentBase, ""));
        for (int width : new int[] {375, DateRangePickerStates.DESKTOP}) {
            Map<String, String[]> legacy = requiredHelpStates(cdp, legacyUrl, width);
            Map<String, String[]> current = requiredHelpStates(cdp, currentUrl, width);
            for (String state : legacy.keySet()) {
                requiredHelpComparisons++;
                String where = config.id() + " " + width + " " + state;
                REQUIRED_HELP_FINDINGS.addAll(TextEntryBrowser.differences(where, legacy.get(state)[0], current.get(state)[0], REQUIRED_HELP_APPLIED));
                if (!legacy.get(state)[1].equals(current.get(state)[1])) {
                    REQUIRED_HELP_FINDINGS.add(where + " | the picture differs");
                }
            }
            if (config.id().equals("light/none") && width == 375) {
                String lower = requiredHelpPage(DateRangePickerBrowser.sheets(true), config, legacyMarkup, legacyBase, "[id$=\"-help\"]{margin-top:7px !important}");
                Map<String, String[]> broken = requiredHelpStates(cdp, server.registerRaw(lower), width);
                requiredHelpPicture = legacy.get("rest")[1];
                requiredHelpLowerPicture = broken.get("rest")[1];
                requiredHelpLowerDifferences = TextEntryBrowser.differences("control", legacy.get("rest")[0], broken.get("rest")[0], new LinkedHashMap<>());
            }
        }
    }

    @Test
    void requiredWithHelpIsComputedSpacedAndPaintedAsItWas() {
        assertEquals(List.of(), REQUIRED_HELP_FINDINGS.size() > 40 ? REQUIRED_HELP_FINDINGS.subList(0, 40) : REQUIRED_HELP_FINDINGS);
        assertEquals(16, requiredHelpComparisons);
        assertTrue(Set.of("invisible-shadow-layers").containsAll(REQUIRED_HELP_APPLIED.keySet()), REQUIRED_HELP_APPLIED.toString());
        assertNotEquals(requiredHelpPicture, requiredHelpLowerPicture, "a lower help text must make a different picture");
        assertNotEquals(List.of(), requiredHelpLowerDifferences, "and a different measurement");
    }

    private static String requiredHelpPage(List<String> sheets, ParityConfigs.Config config, String markup, String scriptBase, String css) throws Exception {
        StringBuilder links = new StringBuilder();
        sheets.forEach(href -> links.append("<link rel=\"stylesheet\" href=\"").append(href).append("\">"));
        return "<!doctype html><html data-theme=\"" + config.theme() + "\"><head><meta charset=\"utf-8\">" + links + "<script>" + DatePickerBrowser.CLOCK + "</script>"
                + "<style>*,*::before,*::after{transition:none !important;animation-play-state:paused !important}" + css + "</style></head><body style=\"margin:8px\">"
                + "<div style=\"font-family:Arial,Helvetica,sans-serif;color:rgb(15, 23, 42)\">"
                + OverlayBrowser.withScripts("<div data-field=\"rh\"><form onsubmit=\"event.preventDefault()\" action=\"#\">" + markup + "<button id=\"rh-submit\" type=\"submit\">submit</button></form></div>",
                        scriptBase) + "</div></body></html>";
    }

    /** At rest and after a refused submit: for each, the measurement and the picture. The state is checked before it is taken, so an unmade state cannot pass for parity. */
    private static Map<String, String[]> requiredHelpStates(DevToolsSession cdp, String url, int width) throws Exception {
        OverlayBrowser.viewport(cdp, width, 900);
        DatePickerStates.load(cdp, url);
        Map<String, String[]> states = new LinkedHashMap<>();
        for (String state : List.of("rest", "refused")) {
            if (state.equals("refused")) {
                DatePickerBrowser.perform(cdp, "click|#rh-submit");
            }
            DatePickerBrowser.perform(cdp, "leave");
            DatePickerStates.settle(cdp);
            String made = cdp.evaluate("(function(){var f=document.querySelector('[data-field=\"rh\"] [data-date-range-picker]'),h=f.querySelector('[id$=\"-help\"]').getBoundingClientRect(),"
                    + "r=f.querySelector('[data-date-range-start]').parentNode.getBoundingClientRect();return [f.querySelector('legend span[aria-hidden]')!==null,h.height>0,h.top>=r.bottom,"
                    + "[].filter.call(f.querySelectorAll('[data-date-picker-error]'),function(e){return e.getClientRects().length>0}).length].join(' ')})()");
            assertEquals("true true true " + (state.equals("rest") ? 0 : 2), made, "asterisk, help shown, help below the pickers, errors shown: " + state + " at " + width);
            states.put(state, new String[] {cdp.evaluate(OverlayBrowser.measureScript("rh")), shot(cdp, "rh")});
        }
        return states;
    }
}
