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
 * The Select's painting, compared in PIXELS, in the same browser. Computed styles say what each element is; the picture says what they add up to (the border and focus ring, the menu's
 * shadow and rounded corners, the highlight, the check mark, the text, the placeholder, the chevron, the clear button): this takes a screenshot of every state of {@link SelectStates#CASES} in
 * the legacy rendering and in the current rendering, in one browser process, in all 22 configurations, and requires identical bytes.
 *
 * <p>No golden image is stored: painting differs by operating system and browser version, so only a rendering of the same page in the same browser is a fair reference. The suite does NOT force
 * pseudo-classes through the DevTools protocol: the hover, the focus, the open menu and the option under the pointer are made by TRUSTED INPUT (the pointer moved onto the control, a real
 * click, real keys), so what is painted is what a person gets. The page switches transitions off, so a state is painted at rest.
 *
 * <p>Every browser this suite opens, for the comparison and for its control, is a {@link #pixelBrowser}: the harness's browser with {@value #RASTER_FLAG}, as {@link TablePixelTest}'s,
 * {@link ThemeTogglePixelTest}'s and {@link ComboboxPixelTest}'s are (issue #34). The rationale was measured BEFORE the switch was applied (D-S5): the frozen legacy Select alone, 37 states in
 * 22 configurations, was captured by three separate fresh default browsers (2442 captures): 3 of the 814 (configuration, state) pairs gave more than one distinct picture (dark/foundry
 * open-clearable-selected, dark/harbor and dark/summit open-hover-option-then-key), so the difference is not the migration's; with the switch, the same 2442 captures gave 0 of 814 (evidence:
 * ashlar-evidence/select-migration-2026-12-11/raster-diagnostic.txt). The comparison itself is unchanged: identical bytes, no tolerance, no retry, every state kept. What the switch gives up: a
 * difference that only Chrome's partial redraw would show is not exercised here. {@link TablePixelBrowserTest} pins what the browser is asked for.
 */
class SelectPixelTest {

    /** The one switch the browsers of this suite have beyond the harness's own (see the class comment); the same switch as {@link TablePixelTest#RASTER_FLAG}. */
    static final String RASTER_FLAG = "--disable-partial-raster";

    /** A browser for pixel captures of the Select. Every browser this suite opens comes from here. */
    static DevToolsSession pixelBrowser(java.nio.file.Path chrome) throws Exception {
        return DevToolsSession.withStartupFlag(chrome, RASTER_FLAG);
    }

    private static final List<String> MISMATCHES = new ArrayList<>();
    private static final Set<String> DISTINCT_LIGHT = new HashSet<>();
    private static final Set<String> DISTINCT_DARK = new HashSet<>();
    private static int compared;
    private static String controlOriginal;
    private static String controlBrokenBorder;

    private static String clip(DevToolsSession cdp, String box) throws Exception {
        String response = cdp.call("Page.captureScreenshot", "{\"clip\":" + box.replace("}", ",\"scale\":1}") + "}");
        int at = response.indexOf("\"data\":\"");
        assertTrue(at > 0, response);
        return response.substring(at + 8, response.indexOf('"', at + 8));
    }

    private static String shot(DevToolsSession cdp, String fieldId) throws Exception {
        SelectStates.settle(cdp);
        String box = cdp.evaluate("(function(){var b=document.querySelector('[data-field=\"" + fieldId + "\"]').getBoundingClientRect();return JSON.stringify({x:b.x+scrollX-6,y:b.y+scrollY-6,width:b.width+12,height:b.height+12})})()");
        return clip(cdp, box);
    }

    /** Every case's picture from one page, with its state made by real input while it is taken. */
    static Map<String, String> capture(DevToolsSession cdp, String url, int only) throws Exception {
        cdp.navigate(url);
        OverlayBrowser.ready(cdp);
        Map<String, String> pictures = new LinkedHashMap<>();
        for (int i = 0; i < SelectStates.CASES.size(); i++) {
            if (only >= 0 && i != only) {
                continue;
            }
            SelectStates.prepare(cdp, i);
            SelectStates.make(cdp, i);
            SelectStates.verify(cdp, i);
            pictures.put(SelectStates.CASES.get(i).key(), shot(cdp, SelectStates.id(i)));
            SelectStates.undo(cdp);
        }
        return pictures;
    }

    @BeforeAll
    static void run() throws Exception {
        ParitySession session = ParitySession.open("select-pixels");
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            String legacyBase = server.registerScriptsOverAshlar(Map.of("select.js", SelectBrowser.resource("/parity/select/select-legacy.js")));
            String currentBase = server.ashlarScript("");
            for (ParityConfigs.Config config : ParityConfigs.all()) {
                String legacyUrl = server.registerRaw(SelectStates.page(List.of(ParityFrames.generated("select-oracle.css")), config, true, legacyBase));
                String currentUrl = server.registerRaw(SelectStates.page(List.of(ParityFrames.APP), config, false, currentBase));
                Map<String, String> legacy;
                Map<String, String> current;
                // One browser holds BOTH renderings: the comparison is always between two pictures taken by the same browser process.
                try (DevToolsSession cdp = pixelBrowser(session.chrome().executable())) {
                    OverlayBrowser.viewport(cdp, 1000, 900);
                    legacy = capture(cdp, legacyUrl, -1);
                    current = capture(cdp, currentUrl, -1);
                    if (config.id().equals("light/none")) {
                        controlOriginal = legacy.get("rest-basic");
                        String broken = SelectStates.page(List.of(ParityFrames.generated("select-oracle.css")), config, true, legacyBase)
                                .replace("</head>", "<style>[data-select-trigger]{border-color:rgb(255,0,0) !important}</style></head>");
                        controlBrokenBorder = capture(cdp, server.registerRaw(broken), 0).get("rest-basic");
                    }
                }
                compared += SelectStates.CASES.size();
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

    @Test
    void everyStateIsPaintedByteForByteTheSameInEveryConfiguration() {
        assertEquals(List.of(), MISMATCHES);
    }

    @Test
    void theComparisonIsNotVacuous() {
        assertEquals(22 * SelectStates.CASES.size(), compared);
        assertTrue(DISTINCT_LIGHT.size() >= 25, "the light states are pictured differently from each other: " + DISTINCT_LIGHT.size());
        assertTrue(DISTINCT_DARK.size() >= 25, "the dark states are pictured differently from each other: " + DISTINCT_DARK.size());
        Set<String> both = new HashSet<>(DISTINCT_LIGHT);
        both.retainAll(DISTINCT_DARK);
        assertTrue(both.isEmpty(), "no dark picture is a light picture");
    }

    @Test
    void theComparisonIsSensitiveToAChangeOfTheBorder() {
        assertNotEquals(controlOriginal, controlBrokenBorder, "a red border must make a different picture, or the pixel comparison could not see a border");
    }
}
