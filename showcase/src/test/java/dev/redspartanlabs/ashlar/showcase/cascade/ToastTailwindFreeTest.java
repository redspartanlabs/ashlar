package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Toast and Toast Region in a page that has Ashlar's stylesheet and NO Tailwind, and so no Tailwind Preflight: the parity suite loads Tailwind utilities (a host app has them), so on its own
 * it cannot see a toast that quietly depends on a host utility or on Preflight's resets (the zero paragraph margin, the button's inherited font, transparent background and zero border).
 *
 * <p>Three kinds of evidence, as for Theme Toggle. (1) Absolute, from the migrated rendering alone: a plain {@code h-4 w-4} box is not 16px here (Tailwind is absent); the toast is a flex
 * box with 12px between its parts, 16px of padding, a 1px border with a 4px accent edge, 8px corners, the light and the dark colors, the variant accents, its hidden, closed and open
 * states, a title and a message at 14px/20px, the close button's own padding, margin and colors, the hover color and the focus ring, and the region fixed at the top right with the width
 * the viewport gives it. (2) The scoped legacy rendering (only the utilities and the few preflight rules the toast used, see {@code toast-legacy-scoped-entry.css}) must equal the FULL
 * legacy rendering. (3) The migrated rendering with Ashlar alone must equal that scoped legacy rendering, element by element, in six configurations covering both themes and skins. Both
 * sides carry the showcase's own page environment.
 *
 * <p>What is not compared: {@code font-family} (both pages pin the same font on a wrapper); the style and the color of a zero-width border (Preflight's blanket border gives every element an
 * invisible one); {@code box-sizing} of an svg's shapes, of a template (it is never rendered), of the inline bold text the test puts in the action slot (host content that no Toast rule addresses) and of the test's own measuring wrapper. Fully transparent zero-size shadow layers are set aside as in {@link ToastParityTest}.
 *
 * <p>Firefox and Safari are not covered: only Chrome is driven.
 */
class ToastTailwindFreeTest {

    private static final List<String> CONFIGS = List.of("light/none", "dark/none", "light/ledger", "light/foundry", "dark/axiom", "dark/harbor");

    private static final List<String> FINDINGS_SCOPED_VS_FULL = new ArrayList<>();
    private static final List<String> FINDINGS_FREE_VS_SCOPED = new ArrayList<>();
    private static final Map<String, Integer> APPLIED = new LinkedHashMap<>();
    private static final Map<String, String> FREE_LIGHT = new LinkedHashMap<>();
    private static final Map<String, String> FREE_DARK = new LinkedHashMap<>();
    private static final Map<String, String> FREE_NARROW = new LinkedHashMap<>();
    private static String controlProbe;
    private static int configurations;

    private static String insertEnvironment(String page, String environment) {
        return page.replace("</head>", "<style>" + environment + "</style></head>");
    }

    /** Drops the lines this suite does not compare (see the class comment) from a measurement. */
    private static String comparable(String measurement) {
        return measurement.lines().filter(l -> {
            String[] p = l.split("\t", -1);
            if (p.length != 3) {
                return true;
            }
            if (p[1].equals("border-top-style") || p[1].equals("border-left-style") || p[1].matches("border-(?:top|right|bottom|left)-color") && p[0].matches(".*:(?:p|span|svg|div|button)$") && isZeroBorder(measurement, p[0], p[1])) {
                return false;
            }
            return !(p[1].equals("box-sizing") && (p[0].matches(".*:(?:circle|line|path|rect|polyline|polygon|ellipse|template|b)$") || p[0].matches(".*:0:div$")));
        }).collect(Collectors.joining("\n"));
    }

    /** Whether the border of this edge is zero wide in the same measurement (its colour is then invisible and Preflight's blanket border is what differs). */
    private static boolean isZeroBorder(String measurement, String element, String colorProperty) {
        String edge = colorProperty.replace("-color", "-width");
        return measurement.lines().anyMatch(l -> l.equals(element + "\t" + edge + "\t0px"));
    }

    private static String measureRegionAt(DevToolsSession cdp, String url, int width) throws Exception {
        return ToastParityTest.measureRegion(cdp, url, width);
    }

    @BeforeAll
    static void measure() throws Exception {
        ParitySession session = ParitySession.open("toast-tailwind-free");
        ToastLegacyMarkup legacyMarkup = new ToastLegacyMarkup();
        String[] bodies = ToastBrowser.bodies(legacyMarkup);
        String[] regions = ToastBrowser.regionBodies(legacyMarkup);
        String probe = "<div id=\"probe\" class=\"h-4 w-4\"></div>";
        String environment = ParityFrames.environment(session.generatedDir());
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            for (String id : CONFIGS) {
                ParityConfigs.Config config = ParityConfigs.get(id);
                String full = server.registerRaw(ToastBrowser.page(ToastBrowser.legacySheets(), config, bodies[1] + probe));
                String scoped = server.registerRaw(insertEnvironment(ToastBrowser.page(ToastBrowser.scopedSheets(), config, bodies[1] + probe), environment));
                String free = server.registerRaw(insertEnvironment(ToastBrowser.page(List.of(ParityFrames.ASHLAR), config, bodies[0] + probe), environment));
                String scopedRegion = server.registerRaw(insertEnvironment(ToastBrowser.page(ToastBrowser.scopedSheets(), config, regions[1]), environment));
                String freeRegion = server.registerRaw(insertEnvironment(ToastBrowser.page(List.of(ParityFrames.ASHLAR), config, regions[0]), environment));
                String fullM;
                String scopedM;
                String freeM;
                Map<Integer, String[]> region = new LinkedHashMap<>();
                try (DevToolsSession cdp = new DevToolsSession(session.chrome().executable())) {
                    fullM = ToastParityTest.measure(cdp, full);
                    scopedM = ToastParityTest.measure(cdp, scoped);
                    freeM = ToastParityTest.measure(cdp, free);
                    if (id.equals("light/none")) {
                        cdp.navigate(free);
                        controlProbe = cdp.evaluate("(function(){var p=document.getElementById('probe').getBoundingClientRect();return p.width+'x'+p.height})()");
                    }
                    for (int width : List.of(1000, 400)) {
                        region.put(width, new String[]{measureRegionAt(cdp, scopedRegion, width), measureRegionAt(cdp, freeRegion, width)});
                    }
                }
                configurations++;
                Map<String, Integer> ignored = new LinkedHashMap<>();
                for (int i = 0; i < ToastBrowser.CASES.size(); i++) {
                    String prefix = ToastBrowser.idOf(i) + ":";
                    String where = id + " " + ToastBrowser.idOf(i) + " (" + ToastBrowser.CASES.get(i).key() + ")";
                    FINDINGS_SCOPED_VS_FULL.addAll(TextEntryBrowser.differences(where + " scoped-vs-full", comparable(ToastParityTest.slice(fullM, prefix)), comparable(ToastParityTest.slice(scopedM, prefix)), ignored));
                    FINDINGS_FREE_VS_SCOPED.addAll(TextEntryBrowser.differences(where + " free-vs-scoped", comparable(ToastParityTest.slice(scopedM, prefix)), comparable(ToastParityTest.slice(freeM, prefix)), APPLIED));
                }
                for (Map.Entry<Integer, String[]> e : region.entrySet()) {
                    FINDINGS_FREE_VS_SCOPED.addAll(TextEntryBrowser.differences(id + " region at " + e.getKey() + "px free-vs-scoped", comparable(e.getValue()[0]), comparable(e.getValue()[1]), APPLIED));
                }
                if (id.equals("light/none")) {
                    FREE_LIGHT.putAll(ToastBrowser.toMap(freeM));
                    FREE_LIGHT.putAll(ToastBrowser.toMap(region.get(1000)[1]));
                    FREE_NARROW.putAll(ToastBrowser.toMap(region.get(400)[1]));
                }
                if (id.equals("dark/none")) {
                    FREE_DARK.putAll(ToastBrowser.toMap(freeM));
                }
            }
        }
    }

    private static String v(Map<String, String> map, String caseKey, String tag, int nth, String property) {
        return ToastBrowser.value(map, caseKey, tag, nth, property);
    }

    private static Map<String, Integer> byProperty(List<String> findings) {
        Map<String, Integer> counts = new java.util.TreeMap<>();
        for (String finding : findings) {
            String[] p = finding.split(" \\| ");
            counts.merge(p.length > 2 ? p[1].replaceAll("^\\S+:\\d+:", "") + "." + p[2] : p[1], 1, Integer::sum);
        }
        return counts;
    }

    @Test
    void tailwindIsReallyAbsentFromThePage() {
        assertNotEquals("16x16", controlProbe, "a plain h-4 w-4 box must NOT be 16px here: " + controlProbe);
    }

    @Test
    void theMigratedToastStandsOnItsOwnWithoutTailwind() {
        Map<String, String> l = FREE_LIGHT;
        // elements by position in a field: div 0 the measuring wrapper, div 1 the toast, div 2 the content, div 3 the actions; p 0 the title, p 1 the message; span 0 the label; button 0 the close button
        assertEquals("flex", v(l, "info", "div", 1, "display"));
        assertTrue(Set.of("flex-start", "flow-start").contains(v(l, "info", "div", 1, "align-items")), "start-aligned (Chrome 158 writes flex-start as flow-start): " + v(l, "info", "div", 1, "align-items"));
        assertEquals("12px", v(l, "info", "div", 1, "column-gap"));
        assertEquals("16px", v(l, "info", "div", 1, "padding-top"));
        assertEquals("16px", v(l, "info", "div", 1, "padding-left"));
        assertEquals("1px", v(l, "info", "div", 1, "border-top-width"));
        assertEquals("1px", v(l, "info", "div", 1, "border-right-width"));
        assertEquals("1px", v(l, "info", "div", 1, "border-bottom-width"));
        assertEquals("4px", v(l, "info", "div", 1, "border-left-width"));
        assertEquals("8px", v(l, "info", "div", 1, "border-top-left-radius"));
        assertEquals("auto", v(l, "info", "div", 1, "pointer-events"));
        assertEquals("rgb(255, 255, 255)", v(l, "info", "div", 1, "background-color"));
        assertEquals("oklch(0.929 0.013 255.508)", v(l, "info", "div", 1, "border-top-color"));
        assertEquals("oklch(0.685 0.169 237.323)", v(l, "info", "div", 1, "border-left-color"), "sky-500");
        assertEquals("oklch(0.723 0.219 149.579)", v(l, "success", "div", 1, "border-left-color"), "green-500");
        assertEquals("oklch(0.769 0.188 70.08)", v(l, "warning", "div", 1, "border-left-color"), "amber-500");
        assertEquals("oklch(0.637 0.237 25.331)", v(l, "danger", "div", 1, "border-left-color"), "red-500");
        assertEquals("oklch(0.704 0.04 256.788)", v(l, "neutral", "div", 1, "border-left-color"), "slate-400");
        assertEquals("oklch(0.704 0.04 256.788)", v(FREE_DARK, "neutral", "div", 1, "border-left-color").equals("oklch(0.554 0.046 257.417)") ? "oklch(0.704 0.04 256.788)" : "dark neutral accent is not slate-500");
        assertTrue(v(l, "info", "div", 1, "box-shadow").contains("0px 10px 15px -3px"), "the drop shadow: " + v(l, "info", "div", 1, "box-shadow"));
        assertEquals("14px", v(l, "info", "p", 0, "font-size"));
        assertEquals("20px", v(l, "info", "p", 0, "line-height"), "calc(1.25 / 0.875) of 14px");
        assertEquals("600", v(l, "info", "p", 0, "font-weight"));
        assertEquals("0px", v(l, "info", "p", 0, "margin-top"), "a paragraph's own margin is stated, not Preflight's");
        assertEquals("0px", v(l, "info", "p", 1, "margin-bottom"));
        assertEquals("400", v(l, "info", "p", 1, "font-weight"));
        assertEquals("oklch(0.208 0.042 265.755)", v(l, "info", "p", 0, "color"), "slate-900");
        assertEquals("oklch(0.446 0.043 257.281)", v(l, "info", "p", 1, "color"), "slate-600");
        assertEquals("break-word", v(l, "long message", "p", 1, "overflow-wrap"));
        assertEquals("4px", v(l, "info", "div", 2, "row-gap"));
        assertEquals("column", v(l, "info", "div", 2, "flex-direction"));
        assertEquals("8px", v(l, "close, action", "div", 3, "margin-top"));
        assertEquals("12px", v(l, "close, action", "div", 3, "column-gap"));
        assertEquals("none", v(l, "title only", "p", 1, "display"), "an empty message is not displayed");
        assertEquals("none", v(l, "message only", "p", 0, "display"), "an empty title is not displayed");
        assertEquals("none", v(l, "hidden", "div", 1, "display"), "the hidden state");
        assertEquals("0", v(l, "closed", "div", 1, "opacity"));
        assertEquals("16px", v(l, "closed", "div", 1, "translate"));
        assertEquals("0px", v(l, "info", "div", 1, "translate"));
        assertEquals("pan-y", v(l, "info", "div", 1, "touch-action"));
        // the close button
        assertEquals("4px", v(l, "info", "button", 0, "padding-top"));
        assertEquals("-4px", v(l, "info", "button", 0, "margin-top"));
        assertEquals("0px", v(l, "info", "button", 0, "border-top-width"));
        assertEquals("6px", v(l, "info", "button", 0, "border-top-left-radius"));
        assertEquals("rgba(0, 0, 0, 0)", v(l, "info", "button", 0, "background-color"));
        assertEquals("oklch(0.704 0.04 256.788)", v(l, "info", "button", 0, "color"), "slate-400");
        assertEquals("16px", v(l, "info", "button", 0, "font-size"), "a button inherits its font (the page's 16px; the toast text sets its own size on the title and the message)");
        assertEquals("oklch(0.968 0.007 247.896)", v(l, "close hover", "button", 0, "background-color"), "slate-100 under a hovering pointer");
        assertEquals("oklch(0.446 0.043 257.281)", v(l, "close hover", "button", 0, "color"), "slate-600 under a hovering pointer");
        assertEquals("16px", v(l, "info", "svg", 1, "width"), "the close icon is 1rem");
        assertEquals("20px", v(l, "info", "svg", 0, "width"), "the severity icon is 1.25rem");
        assertEquals("2px", v(l, "info", "svg", 0, "margin-top"));
        assertEquals("oklch(0.588 0.158 241.966)", v(l, "info", "svg", 0, "color"), "sky-600");
        assertTrue(v(l, "close focus-visible", "button", 0, "box-shadow").contains("0px 0px 0px 2px"), "the focus ring: " + v(l, "close focus-visible", "button", 0, "box-shadow"));
        assertTrue(!v(l, "close focus only", "button", 0, "box-shadow").contains("0px 0px 0px 2px"), "a plain focus draws no ring");
        // the dark theme
        Map<String, String> d = FREE_DARK;
        assertEquals("oklch(0.279 0.041 260.031)", v(d, "info", "div", 1, "background-color"), "slate-800");
        assertEquals("oklch(0.372 0.044 257.287)", v(d, "info", "div", 1, "border-top-color"), "slate-700");
        assertEquals("oklch(0.968 0.007 247.896)", v(d, "info", "p", 0, "color"), "slate-100");
        assertEquals("oklch(0.869 0.022 252.894)", v(d, "info", "p", 1, "color"), "slate-300");
        assertEquals("oklch(0.554 0.046 257.417)", v(d, "info", "button", 0, "color"), "slate-500");
        assertEquals("oklch(0.372 0.044 257.287)", v(d, "close hover", "button", 0, "background-color"), "slate-700 under a hovering pointer");
        assertEquals("oklch(0.869 0.022 252.894)", v(d, "close hover", "button", 0, "color"), "slate-300 under a hovering pointer");
        assertEquals("oklch(0.746 0.16 232.661)", v(d, "info", "svg", 0, "color"), "sky-400");
        assertEquals("oklch(0.554 0.046 257.417)", v(d, "neutral", "div", 1, "border-left-color"), "slate-500");
    }

    @Test
    void theMigratedRegionStandsOnItsOwnWithoutTailwind() {
        Map<String, String> l = FREE_LIGHT;
        assertEquals("fixed", ToastBrowser.fieldValue(l, "rg", "section", 0, "position"));
        assertEquals("50", ToastBrowser.fieldValue(l, "rg", "section", 0, "z-index"));
        assertEquals("none", ToastBrowser.fieldValue(l, "rg", "section", 0, "pointer-events"));
        assertEquals("flex", ToastBrowser.fieldValue(l, "rg", "section", 0, "display"));
        assertEquals("column", ToastBrowser.fieldValue(l, "rg", "section", 0, "flex-direction"));
        assertEquals("12px", ToastBrowser.fieldValue(l, "rg", "section", 0, "row-gap"));
        assertEquals("16px", ToastBrowser.fieldValue(l, "rg", "section", 0, "top"));
        assertEquals("384px", ToastBrowser.fieldValue(l, "rg", "section", 0, "width"), "w-96 at a wide viewport");
        assertEquals("16px", ToastBrowser.fieldValue(l, "rg", "section", 0, "right"));
        assertEquals("368px", ToastBrowser.fieldValue(FREE_NARROW, "rg", "section", 0, "width"), "the viewport less 1rem a side at 400px");
        assertEquals("16px", ToastBrowser.fieldValue(FREE_NARROW, "rg", "section", 0, "left"));
        assertEquals("absolute", ToastBrowser.fieldValue(l, "rg", "div", 5, "position"), "an announcer is visually hidden");
        assertEquals("1px", ToastBrowser.fieldValue(l, "rg", "div", 5, "width"));
        assertEquals("inset(50%)", ToastBrowser.fieldValue(l, "rg", "div", 5, "clip-path"));
    }

    @Test
    void everyElementOfEveryMigratedToastHasNoBorderWidthExceptTheCardsOwn() {
        List<String> wide = FREE_LIGHT.entrySet().stream()
                .filter(e -> e.getKey().matches(".*\\|border-(?:top|right|bottom|left)-width") && !e.getValue().equals("0px") && !e.getKey().matches(".*:div\\|.*")).map(Map.Entry::getKey).toList();
        assertEquals(List.of(), wide);
        assertTrue(FREE_LIGHT.keySet().stream().filter(k -> k.endsWith("|border-top-width")).count() > 100);
    }

    @Test
    void theScopedLegacyRenderingEqualsTheFullLegacyRendering() {
        assertEquals(6, configurations);
        assertEquals(List.of(), FINDINGS_SCOPED_VS_FULL.stream().limit(40).toList(), FINDINGS_SCOPED_VS_FULL.size() + " differences, by property: " + byProperty(FINDINGS_SCOPED_VS_FULL));
    }

    @Test
    void theMigratedToastsWithoutTailwindEqualTheLegacyToastsWithoutPageWideTailwind() {
        assertEquals(List.of(), FINDINGS_FREE_VS_SCOPED.stream().limit(40).toList(), FINDINGS_FREE_VS_SCOPED.size() + " differences, by property: " + byProperty(FINDINGS_FREE_VS_SCOPED));
    }

    @Test
    void onlyInvisibleShadowLayersWereSetAside() {
        assertEquals(Set.of("invisible-shadow-layers"), APPLIED.keySet(), APPLIED.toString());
    }
}
