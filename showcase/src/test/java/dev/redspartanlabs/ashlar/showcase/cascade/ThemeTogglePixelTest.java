package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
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
 * Theme Toggle's painting, compared in PIXELS, in the same browser. Computed styles say what each element is; the picture says what they add up to (the drop shadow, the focus ring and
 * its white offset, the rounded corners, the two icons, the colors at rest and under the pointer): this takes a screenshot of every Theme Toggle field in the legacy rendering and in
 * the migrated rendering, in one browser process, in all 22 configurations, and requires identical bytes.
 *
 * <p>No golden image is stored: painting differs by operating system and browser version, so only a rendering of the same page in the same browser is a fair reference. The fields are
 * captured with forced states (focus-visible, plain focus, hover, active) exactly as the parity suite forces them. Also compared, in five configurations, is the migrated toggle with
 * Ashlar's stylesheet ALONE against the legacy toggle with only its own utilities (no Tailwind page reset), both with the showcase's own page environment.
 *
 * <p>Every browser this suite opens, for the comparisons and for the controls, is a {@link #pixelBrowser}: the harness's browser with {@value #RASTER_FLAG}, as {@link TablePixelTest}'s is
 * (issue #34). Without it, on the Linux CI runner (Chrome 158), 15 of 11352 captures of the legacy-then-migrated comparison differed by 1 to 31 anti-aliased pixels, at most 3 per color
 * channel, always a forced hover or keyboard-focus state, and the same page captured twice differed at the same rate (9 of 3960 legacy against legacy, 5 of 3960 migrated against migrated),
 * so the migration is not the cause; with the switch 0 of 7656 differed (diagnostic run 48498077520 of the draft PR #51, one run). Chrome redrawing only part of an already rasterized tile after
 * a state is forced is the likely cause; Chrome's internals were not traced, and a measurement of zero is no promise for later runs. The comparison itself is unchanged: identical bytes, no
 * tolerance, no retry. What the switch gives up: a difference that only Chrome's partial redraw would show is not exercised here. {@link TablePixelBrowserTest} pins what the browser is asked for.
 */
class ThemeTogglePixelTest {

    /** The one switch the browsers of this suite have beyond the harness's own (see the class comment); the same switch as {@link TablePixelTest#RASTER_FLAG}. */
    static final String RASTER_FLAG = "--disable-partial-raster";

    /** A browser for pixel captures of Theme Toggle. Every browser this suite opens comes from here. */
    static DevToolsSession pixelBrowser(Path chrome) throws Exception {
        return DevToolsSession.withStartupFlag(chrome, RASTER_FLAG);
    }

    private static final List<String> MISMATCHES = new ArrayList<>();
    private static final List<String> FREE_MISMATCHES = new ArrayList<>();
    private static final Set<String> DISTINCT_LIGHT = new HashSet<>();
    private static final Set<String> DISTINCT_DARK = new HashSet<>();
    private static int compared;
    private static int freeCompared;
    private static String controlOriginal;
    private static String controlBrokenBackground;
    private static String controlNoRing;
    private static String controlFlatShadow;

    /**
     * Waits for two animation frames, so a state forced a moment ago (and the scroll that brought the field into view) has been laid out and painted before the picture is taken. Measured
     * on this suite without it: on a busy machine, successive runs of the same code differed in 0, 4, 10 and 11 of 264 fields, a different handful each time, always a forced hover or
     * keyboard-focus state, while pictures taken one at a time on a freshly loaded page were identical in both renderings every time. The comparison itself is still byte for byte.
     */
    private static void settle(DevToolsSession cdp) throws Exception {
        cdp.call("Runtime.evaluate", "{\"expression\":\"new Promise(function(r){requestAnimationFrame(function(){requestAnimationFrame(function(){r('ok')})})})\",\"awaitPromise\":true,\"returnByValue\":true}");
    }

    private static String shot(DevToolsSession cdp, String fieldId) throws Exception {
        cdp.evaluate("(function(){document.querySelector('[data-field=\"" + fieldId + "\"]').scrollIntoView({block:\"center\"});return \"ok\"})()");
        settle(cdp);
        String box = cdp.evaluate("(function(){var b=document.querySelector('[data-field=\"" + fieldId + "\"]').getBoundingClientRect();return JSON.stringify({x:b.x+scrollX-6,y:b.y+scrollY-6,width:b.width+12,height:b.height+12})})()");
        String response = cdp.call("Page.captureScreenshot", "{\"clip\":" + box.replace("}", ",\"scale\":1}") + "}");
        int at = response.indexOf("\"data\":\"");
        assertTrue(at > 0, response);
        return response.substring(at + 8, response.indexOf('"', at + 8));
    }

    /** Every case's picture from one page, with its pseudo-classes forced while it is taken. */
    private static Map<String, String> capture(DevToolsSession cdp, String url) throws Exception {
        cdp.navigate(url);
        Map<String, String> pictures = new LinkedHashMap<>();
        for (int i = 0; i < ThemeToggleBrowser.CASES.size(); i++) {
            ThemeToggleBrowser.Case c = ThemeToggleBrowser.CASES.get(i);
            String id = ThemeToggleBrowser.idOf(i);
            List<Integer> nodes = c.pseudo().isEmpty() ? List.of() : cdp.nodes(ThemeToggleBrowser.target(id));
            if (!c.pseudo().isEmpty()) {
                cdp.force(nodes, c.pseudo());
            }
            pictures.put(id, shot(cdp, id));
            if (!c.pseudo().isEmpty()) {
                cdp.force(nodes, List.of());
            }
        }
        return pictures;
    }

    private static void compare(String where, Map<String, String> legacy, Map<String, String> migrated, List<String> into) {
        for (int i = 0; i < ThemeToggleBrowser.CASES.size(); i++) {
            String id = ThemeToggleBrowser.idOf(i);
            if (!legacy.get(id).equals(migrated.get(id))) {
                into.add(where + " " + id + " (" + ThemeToggleBrowser.CASES.get(i).key() + ")");
            }
        }
    }

    @BeforeAll
    static void run() throws Exception {
        ParitySession session = ParitySession.open("theme-toggle-pixels");
        String[] bodies = ThemeToggleBrowser.bodies(ThemeToggleBrowser.legacyClasses());
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            for (ParityConfigs.Config config : ParityConfigs.all()) {
                String legacyUrl = server.registerRaw(ThemeToggleBrowser.page(ThemeToggleBrowser.legacySheets(), config, bodies[1]));
                String migratedUrl = server.registerRaw(ThemeToggleBrowser.page(List.of(ParityFrames.APP), config, bodies[0]));
                Map<String, String> legacy;
                Map<String, String> migrated;
                // One browser holds BOTH renderings: the comparison is always between two pictures taken by the same browser process.
                try (DevToolsSession cdp = pixelBrowser(session.chrome().executable())) {
                    legacy = capture(cdp, legacyUrl);
                    migrated = capture(cdp, migratedUrl);
                }
                compared += ThemeToggleBrowser.CASES.size();
                compare(config.id(), legacy, migrated, MISMATCHES);
                if (config.id().equals("light/none")) {
                    DISTINCT_LIGHT.addAll(legacy.values());
                }
                if (config.id().equals("dark/none")) {
                    DISTINCT_DARK.addAll(legacy.values());
                }
            }
            // Without Tailwind: the scoped legacy rendering against the migrated one with Ashlar's stylesheet alone, both with the same page environment.
            String environment = ParityFrames.environment(session.generatedDir());
            for (String id : List.of("light/none", "dark/none", "light/ledger", "dark/axiom", "dark/foundry")) {
                ParityConfigs.Config config = ParityConfigs.get(id);
                String legacyUrl = server.registerRaw(ThemeToggleBrowser.page(ThemeToggleBrowser.scopedSheets(), config, bodies[1]).replace("</head>", "<style>" + environment + "</style></head>"));
                String migratedUrl = server.registerRaw(ThemeToggleBrowser.page(List.of(ParityFrames.ASHLAR), config, bodies[0]).replace("</head>", "<style>" + environment + "</style></head>"));
                Map<String, String> legacy;
                Map<String, String> migrated;
                try (DevToolsSession cdp = pixelBrowser(session.chrome().executable())) {
                    legacy = capture(cdp, legacyUrl);
                    migrated = capture(cdp, migratedUrl);
                }
                freeCompared += ThemeToggleBrowser.CASES.size();
                compare(id, legacy, migrated, FREE_MISMATCHES);
            }
            // Controls: the comparison can fail. The light toggle, then the same toggle with one thing wrong.
            ParityConfigs.Config light = ParityConfigs.get("light/none");
            String single = ThemeToggleBrowser.marked(ThemeToggleBrowser.field(ThemeToggleBrowser.CASES.get(0), ThemeToggleBrowser.idOf(0)));
            try (DevToolsSession cdp = pixelBrowser(session.chrome().executable())) {
                String page = ThemeToggleBrowser.page(List.of(ParityFrames.APP), light, single);
                cdp.navigate(server.registerRaw(page));
                controlOriginal = shot(cdp, ThemeToggleBrowser.idOf(0));
                cdp.navigate(server.registerRaw(page.replace("</head>", "<style>.ash-theme-toggle{background-color:rgb(220,38,38) !important}</style></head>")));
                controlBrokenBackground = shot(cdp, ThemeToggleBrowser.idOf(0));
                cdp.navigate(server.registerRaw(page.replace("</head>", "<style>.ash-theme-toggle{--ash-theme-toggle-shadow:0 0 #0000 !important}</style></head>")));
                controlFlatShadow = shot(cdp, ThemeToggleBrowser.idOf(0));
                // the keyboard ring: forced focus-visible against the plain light toggle
                cdp.navigate(server.registerRaw(ThemeToggleBrowser.page(List.of(ParityFrames.APP), light, single)));
                List<Integer> nodes = cdp.nodes(ThemeToggleBrowser.target(ThemeToggleBrowser.idOf(0)));
                cdp.force(nodes, List.of("focus", "focus-visible"));
                controlNoRing = shot(cdp, ThemeToggleBrowser.idOf(0));
                cdp.force(nodes, List.of());
            }
        }
    }

    @Test
    void everyFieldIsTheSamePictureInTheLegacyAndTheMigratedRenderingInAll22Configurations() {
        assertEquals(22 * ThemeToggleBrowser.CASES.size(), compared);
        assertEquals(List.of(), MISMATCHES.stream().limit(40).toList(), MISMATCHES.size() + " of " + compared + " fields differ");
    }

    @Test
    void withoutTailwindEveryFieldIsStillTheSamePictureAsTheLegacyFieldWithoutPageWideTailwind() {
        assertEquals(5 * ThemeToggleBrowser.CASES.size(), freeCompared);
        assertEquals(List.of(), FREE_MISMATCHES.stream().limit(40).toList(), FREE_MISMATCHES.size() + " of " + freeCompared + " fields differ");
    }

    @Test
    void theComparisonIsNotVacuousTheStatesLookDifferentFromEachOther() {
        // twelve states: light, dark, hover (x2), ring (x2), plain focus, active and four masthead variants. Equal pictures are expected only where a state paints nothing different.
        assertTrue(DISTINCT_LIGHT.size() >= 6, "distinct pictures in light: " + DISTINCT_LIGHT.size());
        assertTrue(DISTINCT_DARK.size() >= 6, "distinct pictures in dark: " + DISTINCT_DARK.size());
    }

    @Test
    void aWrongBackgroundOrAMissingShadowOrAKeyboardRingWouldBeCaught() {
        assertNotEquals(controlOriginal, controlBrokenBackground, "the picture changes when the background does");
        assertNotEquals(controlOriginal, controlFlatShadow, "a flat button is a different picture from one with its shadow, so every skin's flattening is really compared");
        assertNotEquals(controlOriginal, controlNoRing, "the keyboard focus ring is visible in the picture");
    }
}
