package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Visual parity of Toast and Toast Region with Tailwind PRESENT, in all 22 configurations (two themes, no skin and the ten skins): the legacy rendering (the migrated markup rewritten to the
 * Tailwind classes the templates used to write, with the cumulative Tailwind oracle, over Ashlar's own stylesheet because the Icon inside a toast was already Ashlar's) against the migrated
 * rendering (the real application stylesheet, Tailwind and Ashlar together). Every element of every toast is measured for {@link ToastBrowser#PROPERTIES}, with its box, for each of the five
 * variants, with and without a close button and an action, with only a title and with only a message, closed and hidden, with a long unbreakable message, and with the close button hovered,
 * keyboard-focused, plainly focused and pressed; the region is measured around two toasts at a wide and at a narrow viewport.
 *
 * <p>Hover, focus and press are forced on the real close button with the browser's own pseudo-state API (:focus together with :focus-visible, as a keyboard focus has both). The comparison is
 * EXACT except one documented, narrow normalisation, Text Entry's: the computed {@code box-shadow} with its fully transparent zero-size layers removed ({@link TextEntryBrowser#visibleShadow},
 * because Tailwind composes a ring and a shadow from unused layers and the migrated rules write only what they draw; every visible layer is compared exactly). The {@code clip} property is not
 * measured: {@code ash-sr-only} writes one that Tailwind's {@code sr-only} does not, and nothing renders differently (its {@code clip-path}, size, position and overflow, which do the hiding,
 * are measured and equal). The shared page switches transitions off so a state is measured at rest; the transitions are {@link ToastMotionTest}'s.
 *
 * <p>This is also the skin suite: every skin sets the toast's own box-shadow, and Civic and Ledger widen its left border.
 */
class ToastParityTest {

    private static final List<String> FINDINGS = new ArrayList<>();
    private static final Map<String, Integer> APPLIED = new LinkedHashMap<>();
    private static final Map<String, String> LEGACY_LIGHT = new LinkedHashMap<>();
    private static final Map<String, String> LEGACY_DARK = new LinkedHashMap<>();
    private static int configurations;
    private static int measuredFields;
    private static int measuredValues;

    static String measure(DevToolsSession cdp, String url) throws Exception {
        cdp.navigate(url);
        String sheets = cdp.evaluate("(function(){var ok=[].every.call(document.styleSheets,function(s){try{return s.cssRules.length>0}catch(e){return false}});return document.styleSheets.length+':'+ok})()");
        assertTrue(sheets.endsWith(":true") && !sheets.startsWith("0:"), "every stylesheet must have loaded - infrastructure failure, not a parity result: " + sheets);
        StringBuilder all = new StringBuilder();
        for (int i = 0; i < ToastBrowser.CASES.size(); i++) {
            ToastBrowser.Case c = ToastBrowser.CASES.get(i);
            List<Integer> nodes = c.pseudo().isEmpty() ? List.of() : cdp.nodes(ToastBrowser.closeTarget(i));
            if (!c.pseudo().isEmpty()) {
                cdp.force(nodes, c.pseudo());
            }
            all.append(cdp.evaluate(ToastBrowser.measureScript(ToastBrowser.idOf(i)))).append('\n');
            if (!c.pseudo().isEmpty()) {
                cdp.force(nodes, List.of());
            }
        }
        return all.toString();
    }

    static String measureRegion(DevToolsSession cdp, String url, int width) throws Exception {
        cdp.navigate(url);
        OverlayBrowser.viewport(cdp, width, 700);
        return cdp.evaluate(ToastBrowser.measureScript("rg"));
    }

    static String slice(String all, String prefix) {
        StringBuilder sb = new StringBuilder();
        for (String line : all.split("\n")) {
            if (line.startsWith(prefix)) {
                sb.append(line).append('\n');
            }
        }
        return sb.toString().stripTrailing();
    }

    @BeforeAll
    static void run() throws Exception {
        ParitySession session = ParitySession.open("toast-parity");
        ToastLegacyMarkup legacyMarkup = new ToastLegacyMarkup();
        String[] bodies = ToastBrowser.bodies(legacyMarkup);
        String[] regions = ToastBrowser.regionBodies(legacyMarkup);
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            for (ParityConfigs.Config config : ParityConfigs.all()) {
                String legacyUrl = server.registerRaw(ToastBrowser.page(ToastBrowser.legacySheets(), config, bodies[1]));
                String migratedUrl = server.registerRaw(ToastBrowser.page(List.of(ParityFrames.APP), config, bodies[0]));
                String legacyRegionUrl = server.registerRaw(ToastBrowser.page(ToastBrowser.legacySheets(), config, regions[1]));
                String migratedRegionUrl = server.registerRaw(ToastBrowser.page(List.of(ParityFrames.APP), config, regions[0]));
                String legacy;
                String migrated;
                Map<Integer, String[]> region = new LinkedHashMap<>();
                try (DevToolsSession cdp = new DevToolsSession(session.chrome().executable())) {
                    legacy = measure(cdp, legacyUrl);
                    migrated = measure(cdp, migratedUrl);
                    for (int width : List.of(1000, 400)) {
                        region.put(width, new String[]{measureRegion(cdp, legacyRegionUrl, width), measureRegion(cdp, migratedRegionUrl, width)});
                    }
                }
                configurations++;
                measuredFields += ToastBrowser.CASES.size() + 2;
                measuredValues += legacy.split("\n").length;
                if (config.id().equals("light/none") || config.id().equals("dark/none")) {
                    Map<String, String> target = config.theme().equals("light") ? LEGACY_LIGHT : LEGACY_DARK;
                    target.putAll(ToastBrowser.toMap(legacy));
                    target.putAll(ToastBrowser.toMap(region.get(1000)[0]));
                    region.get(400)[0].lines().map(l -> l.split("\t", -1)).filter(p -> p.length == 3).forEach(p -> target.put("narrow:" + p[0] + "|" + p[1], p[2]));
                }
                for (int i = 0; i < ToastBrowser.CASES.size(); i++) {
                    String id = ToastBrowser.idOf(i);
                    FINDINGS.addAll(TextEntryBrowser.differences(config.id() + " " + id + " (" + ToastBrowser.CASES.get(i).key() + ")", slice(legacy, id + ":"), slice(migrated, id + ":"), APPLIED));
                }
                for (Map.Entry<Integer, String[]> e : region.entrySet()) {
                    FINDINGS.addAll(TextEntryBrowser.differences(config.id() + " region at " + e.getKey() + "px", e.getValue()[0], e.getValue()[1], APPLIED));
                    measuredValues += e.getValue()[0].split("\n").length;
                }
            }
        }
    }

    private static String legacy(Map<String, String> map, String key, String tag, int nth, String property) {
        String field = ToastBrowser.idOf(indexOf(key));
        int seen = 0;
        for (Map.Entry<String, String> e : map.entrySet()) {
            if (e.getKey().startsWith(field + ":") && e.getKey().contains(":" + tag + "|") && e.getKey().endsWith("|" + property) && seen++ == nth) {
                return e.getValue();
            }
        }
        throw new AssertionError("no legacy " + property + " of " + tag + "#" + nth + " in " + key);
    }

    private static String legacyRegion(Map<String, String> map, String prefix, String tag, int nth, String property) {
        int seen = 0;
        for (Map.Entry<String, String> e : map.entrySet()) {
            String key = e.getKey();
            if (key.startsWith(prefix + "rg:") && key.contains(":" + tag + "|") && key.endsWith("|" + property) && seen++ == nth) {
                return e.getValue();
            }
        }
        throw new AssertionError("no legacy " + property + " of " + tag + "#" + nth + " in the region (" + prefix + ")");
    }

    private static int indexOf(String key) {
        for (int i = 0; i < ToastBrowser.CASES.size(); i++) {
            if (ToastBrowser.CASES.get(i).key().equals(key)) {
                return i;
            }
        }
        throw new AssertionError("no case " + key);
    }

    private static Map<String, Integer> summary() {
        Map<String, Integer> byProperty = new java.util.TreeMap<>();
        for (String finding : FINDINGS) {
            String[] p = finding.split(" \\| ");
            byProperty.merge(p.length > 2 ? p[2] : p[1], 1, Integer::sum);
        }
        return byProperty;
    }

    private static List<String> firstOfEach() {
        Map<String, String> first = new java.util.TreeMap<>();
        for (String finding : FINDINGS) {
            String[] p = finding.split(" \\| ");
            first.putIfAbsent(p.length > 2 ? p[2] : p[1], finding);
        }
        return List.copyOf(first.values());
    }

    @Test
    void theMigratedToastsAndRegionAreIdenticalToTheLegacyOnesInAll22Configurations() {
        assertEquals(22, configurations);
        assertEquals(List.of(), FINDINGS.stream().limit(60).toList(), FINDINGS.size() + " differences, by property: " + summary() + "; first of each: " + firstOfEach());
    }

    @Test
    void theMeasurementCoversEveryStateAndIsLargeEnoughToMeanSomething() {
        assertEquals(16, ToastBrowser.CASES.size());
        assertTrue(measuredFields >= 22 * 18, "fields measured: " + measuredFields);
        assertTrue(measuredValues >= 22 * 16 * 60, "values measured per rendering: " + measuredValues);
    }

    @Test
    void theLegacyOracleShowsTheStatesTheComparisonClaimsToCover() {
        Map<String, String> l = LEGACY_LIGHT;
        // elements of a toast field, by position: 0 the field div, 1 the toast, then the icon svg (children of the svg are not measured), the content, the label, the title, the message, ...
        assertEquals("flex", legacy(l, "info", "div", 1, "display"));
        assertEquals("4px", legacy(l, "info", "div", 1, "border-left-width"));
        assertEquals("1px", legacy(l, "info", "div", 1, "border-top-width"));
        assertEquals("12px", legacy(l, "info", "div", 1, "column-gap"));
        assertEquals("16px", legacy(l, "info", "div", 1, "padding-top"));
        assertEquals("8px", legacy(l, "info", "div", 1, "border-top-left-radius"));
        assertEquals("auto", legacy(l, "info", "div", 1, "pointer-events"));
        assertEquals("none", legacy(l, "hidden", "div", 1, "display"), "the hidden state is display: none");
        assertEquals("0", legacy(l, "closed", "div", 1, "opacity"), "the closed state is transparent");
        assertEquals("16px", legacy(l, "closed", "div", 1, "translate"), "the closed state is offset by the individual translate property");
        assertEquals("0px", legacy(l, "info", "div", 1, "translate"), "the open state is in place");
        assertEquals("1", legacy(l, "info", "div", 1, "opacity"));
        assertEquals("none", legacy(l, "title only", "p", 1, "display"), "an empty message is hidden");
        assertEquals("none", legacy(l, "message only", "p", 0, "display"), "an empty title is hidden");
        assertEquals("pan-y", legacy(l, "info", "div", 1, "touch-action"));
        assertNotEquals(legacy(l, "success", "div", 1, "border-left-color"), legacy(l, "danger", "div", 1, "border-left-color"), "the variant sets the accent");
        assertNotEquals(legacy(l, "info", "button", 0, "background-color"), legacy(l, "close hover", "button", 0, "background-color"), "hover changes the close button's background");
        assertNotEquals(legacy(l, "info", "div", 1, "background-color"), legacy(LEGACY_DARK, "info", "div", 1, "background-color"), "dark mode changes the background");
        assertTrue(legacy(l, "close focus-visible", "button", 0, "box-shadow").contains("0px 0px 0px 2px"), "the focus ring is drawn: " + legacy(l, "close focus-visible", "button", 0, "box-shadow"));
        assertTrue(!legacy(l, "close focus only", "button", 0, "box-shadow").contains("0px 0px 0px 2px"), "a plain focus draws no ring: " + legacy(l, "close focus only", "button", 0, "box-shadow"));
        assertEquals("break-word", legacy(l, "long message", "p", 1, "overflow-wrap"));
        assertEquals("fixed", legacyRegion(l, "", "section", 0, "position"));
        assertEquals("50", legacyRegion(l, "", "section", 0, "z-index"));
        assertEquals("384px", legacyRegion(l, "", "section", 0, "width"), "w-96 at a wide viewport");
        assertEquals("none", legacyRegion(l, "", "section", 0, "pointer-events"));
        assertNotEquals(legacyRegion(l, "", "section", 0, "width"), legacyRegion(l, "narrow:", "section", 0, "width"), "the region is narrower on a narrow viewport");
    }

    @Test
    void onlyInvisibleShadowLayersWereSetAside() {
        assertEquals(java.util.Set.of("invisible-shadow-layers"), APPLIED.keySet(), "no other normalisation exists: " + APPLIED);
        assertTrue(APPLIED.get("invisible-shadow-layers") > 20, "Tailwind's unused transparent ring layers are what the migrated rule leaves out: " + APPLIED);
    }
}
