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
 * The Combobox's painting, compared in PIXELS, in the same browser. Computed styles say what each element is; the picture says what they add up to (the border and focus ring, the list's
 * shadow and rounded corners, the highlight, the check mark, the text, the placeholder, the chevron): this takes a screenshot of every state of {@link ComboboxStates#CASES} in the legacy
 * rendering and in the current rendering, in one browser process, in all 22 configurations, and requires identical bytes.
 *
 * <p>No golden image is stored: painting differs by operating system and browser version, so only a rendering of the same page in the same browser is a fair reference. The suite does NOT force
 * pseudo-classes through the DevTools protocol: the hover, the focus, the open list and the option under the pointer are made by TRUSTED INPUT (the pointer moved onto the control, a real
 * click, real typing and keys), so what is painted is what a person gets. The page switches transitions off, so a state is painted at rest.
 *
 * <p>Every browser this suite opens, for the comparison and for its control, is a {@link #pixelBrowser}: the harness's browser with {@value #RASTER_FLAG}, as {@link TablePixelTest}'s and
 * {@link ThemeTogglePixelTest}'s are (issue #34). Without it the same page captured twice by the legacy rendering alone differed: the open list filtered to three options, in dark with no
 * skin, gave two different pictures in 5 of 60 captures (11 of 60 with an extra 800ms of settling), a difference of 3 pixels in one column at the list's right edge, so the migration is not
 * the cause; with the switch 60 of 60 were identical. The unfiltered open list was identical 60 of 60 either way. The comparison itself is unchanged: identical bytes, no tolerance, no
 * retry, every state kept. What the switch gives up: a difference that only Chrome's partial redraw would show is not exercised here. {@link TablePixelBrowserTest} pins what the browser is
 * asked for.
 *
 * <p>The one intended visual difference (D1, see {@link ComboboxParityTest}) is kept apart from the strict result: the four first-paint error states are required to be painted DIFFERENTLY
 * from the legacy first paint (the border and focus ring are red now), and the three first-paint cases with a reference are required to be painted exactly as the LEGACY field is after its
 * {@code invalid} event. Every other state is byte for byte the same.
 */
class ComboboxPixelTest {

    /** The one switch the browsers of this suite have beyond the harness's own (see the class comment); the same switch as {@link TablePixelTest#RASTER_FLAG}. */
    static final String RASTER_FLAG = "--disable-partial-raster";

    /** A browser for pixel captures of the Combobox. Every browser this suite opens comes from here. */
    static DevToolsSession pixelBrowser(java.nio.file.Path chrome) throws Exception {
        return DevToolsSession.withStartupFlag(chrome, RASTER_FLAG);
    }

    private static final List<String> MISMATCHES = new ArrayList<>();
    private static final List<String> CORRECTION_MISMATCHES = new ArrayList<>();
    private static final List<String> UNCHANGED_FIRST_PAINTS = new ArrayList<>();
    private static int strictCompared;
    private static int referenceCompared;
    private static int correctionCompared;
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
        ComboboxStates.settle(cdp);
        String box = cdp.evaluate("(function(){var b=document.querySelector('[data-field=\"" + fieldId + "\"]').getBoundingClientRect();return JSON.stringify({x:b.x+scrollX-6,y:b.y+scrollY-6,width:b.width+12,height:b.height+12})})()");
        return clip(cdp, box);
    }

    /** Every case's picture from one page, with its state made by real input while it is taken. */
    private static Map<String, String> capture(DevToolsSession cdp, String url, int only) throws Exception {
        cdp.navigate(url);
        OverlayBrowser.ready(cdp);
        Map<String, String> pictures = new LinkedHashMap<>();
        for (int i = 0; i < ComboboxStates.CASES.size(); i++) {
            if (only >= 0 && i != only) {
                continue;
            }
            ComboboxStates.prepare(cdp, i);
            ComboboxStates.make(cdp, i);
            ComboboxStates.verify(cdp, i);
            pictures.put(ComboboxStates.CASES.get(i).key(), shot(cdp, ComboboxStates.id(i)));
            ComboboxStates.undo(cdp);
        }
        return pictures;
    }

    /**
     * The picture of a first-paint case, taken in the SLOT of the case it is compared with (the legacy field after its {@code invalid} event): the same field in the same place on the same
     * page, so the two pictures differ in nothing but what is being compared. (Taken in its own slot further down the page, a picture differs from the same state in another slot by a few
     * anti-aliased pixels of the chevron, whose pixel rows depend on the field's offset in the page; the legacy and the migrated pictures of one case, always taken in one slot, never do.)
     * The state is the case's own, made with its own input and checked: invalid from the first paint, with the list open when the case says so.
     */
    private static String captureInSlotOf(DevToolsSession cdp, String url, ComboboxStates.Case firstPaint) throws Exception {
        int slot = ComboboxStates.indexOf(firstPaint.reference());
        String id = ComboboxStates.id(slot);
        cdp.navigate(url);
        OverlayBrowser.ready(cdp);
        ComboboxStates.prepare(cdp, slot);
        for (String action : firstPaint.actions()) {
            ComboboxBrowser.perform(cdp, action.replace("{f}", "[data-field=\"" + id + "\"]").replace("{i}", id));
        }
        ComboboxStates.settle(cdp);
        boolean wantsOpen = firstPaint.actions().contains("click|" + ComboboxStates.INPUT);
        String state = cdp.evaluate("(function(){var r=document.querySelector('[data-field=\"" + id + "\"]'),i=r.querySelector('[data-combobox-input]'),l=r.querySelector('[data-combobox-listbox]');"
                + "return i.getAttribute('aria-invalid')+'/'+(l.getClientRects().length>0)})()");
        assertEquals("true/" + wantsOpen, state, "the first-paint state is the one the case asks for: " + firstPaint.key());
        return shot(cdp, id);
    }

    @BeforeAll
    static void run() throws Exception {
        ParitySession session = ParitySession.open("combobox-pixels");
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            String legacyBase = server.registerScriptsOverAshlar(Map.of("combobox.js", ComboboxBrowser.resource("/parity/combobox/combobox-legacy.js")));
            String currentBase = server.ashlarScript("");
            for (ParityConfigs.Config config : ParityConfigs.all()) {
                String legacyUrl = server.registerRaw(ComboboxStates.page(List.of(ParityFrames.generated("combobox-oracle.css")), config, true, legacyBase));
                String currentUrl = server.registerRaw(ComboboxStates.page(List.of(ParityFrames.APP), config, false, currentBase));
                Map<String, String> legacy;
                Map<String, String> current;
                // One browser holds BOTH renderings: the comparison is always between two pictures taken by the same browser process.
                try (DevToolsSession cdp = pixelBrowser(session.chrome().executable())) {
                    OverlayBrowser.viewport(cdp, 1000, 900);
                    legacy = capture(cdp, legacyUrl, -1);
                    current = capture(cdp, currentUrl, -1);
                    for (ComboboxStates.Case c : ComboboxStates.CASES) {
                        if (c.reference() != null) {
                            current.put(c.key(), captureInSlotOf(cdp, currentUrl, c));
                        }
                    }
                    if (config.id().equals("light/none")) {
                        controlOriginal = legacy.get("rest-basic");
                        String broken = ComboboxStates.page(List.of(ParityFrames.generated("combobox-oracle.css")), config, true, legacyBase)
                                .replace("</head>", "<style>[data-combobox-input]{border-color:rgb(255,0,0) !important}</style></head>");
                        controlBrokenBorder = capture(cdp, server.registerRaw(broken), 0).get("rest-basic");
                    }
                }
                compared += ComboboxStates.CASES.size();
                for (ComboboxStates.Case c : ComboboxStates.CASES) {
                    String where = config.id() + " " + c.key();
                    if (c.reference() != null) {
                        referenceCompared++;
                        if (!legacy.get(c.reference()).equals(current.get(c.key()))) {
                            CORRECTION_MISMATCHES.add(where + " (should equal legacy " + c.reference() + ")");
                        }
                    } else if (c.firstPaintError()) {
                        correctionCompared++;
                        if (legacy.get(c.key()).equals(current.get(c.key()))) {
                            UNCHANGED_FIRST_PAINTS.add(where);
                        }
                    } else {
                        strictCompared++;
                        Map.Entry<String, String> e = Map.entry(c.key(), legacy.get(c.key()));
                        if (!e.getValue().equals(current.get(e.getKey()))) {
                            MISMATCHES.add(where);
                        }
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
    void theApprovedFirstPaintErrorIsPaintedLikeTheLegacyFieldAfterItsInvalidEvent() {
        assertEquals(List.of(), CORRECTION_MISMATCHES);
        assertEquals(List.of(), UNCHANGED_FIRST_PAINTS, "the legacy first paint is not red, so the corrected one must be painted differently");
        assertEquals(22 * 3, referenceCompared);
        assertEquals(22 * 4, correctionCompared);
    }

    @Test
    void theComparisonIsNotVacuous() {
        assertEquals(22 * ComboboxStates.CASES.size(), compared);
        assertEquals(22 * 23, strictCompared);
        assertTrue(DISTINCT_LIGHT.size() >= 20, "the light states are pictured differently from each other: " + DISTINCT_LIGHT.size());
        assertTrue(DISTINCT_DARK.size() >= 20, "the dark states are pictured differently from each other: " + DISTINCT_DARK.size());
        Set<String> both = new HashSet<>(DISTINCT_LIGHT);
        both.retainAll(DISTINCT_DARK);
        assertTrue(both.isEmpty(), "no dark picture is a light picture");
    }

    @Test
    void theComparisonIsSensitiveToAChangeOfTheBorder() {
        assertNotEquals(controlOriginal, controlBrokenBorder, "a red border must make a different picture, or the pixel comparison could not see a border");
    }
}
