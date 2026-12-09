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
 * Theme Toggle in a page that has Ashlar's stylesheet and NO Tailwind, and so no Tailwind Preflight: the parity suite loads Tailwind utilities (a host app has them), so on its own it
 * cannot see a button that quietly depends on a host utility or on Preflight's button reset (the inherited font, the transparent background, the zero border).
 *
 * <p>Three kinds of evidence. (1) Absolute, from the migrated rendering alone: a plain {@code h-4 w-4} box is not 16px here (Tailwind is absent); the button is an inline flex box with
 * 8px between its parts, 8px by 12px of padding, a 1px border, 6px corners, 14px/20px text at weight 500, the light colors, the dark colors, the hover color, the focus ring with its white
 * offset (in dark too), and the dark icon's wrapper is not displayed in the light state (the light one is not in the dark state). (2) The scoped legacy rendering (only the utilities and
 * the few preflight rules the toggle used, see {@code theme-toggle-legacy-scoped-entry.css}) must equal the FULL legacy rendering, so it is a faithful stand-in for "the legacy toggle
 * without Tailwind's page-wide reset". (3) The migrated rendering with Ashlar alone must equal that scoped legacy rendering, element by element, in six configurations covering both
 * themes and skins. Both sides carry the showcase's own page environment.
 *
 * <p>What is not compared, and why: {@code font-family} is not measured (both pages pin the same font on a wrapper); the style and the color of a zero-width border are not compared,
 * only the width (Preflight's blanket {@code border: 0 solid currentcolor} gives every element an invisible {@code solid} style and a text-colored border the bare page lacks). Also
 * not compared: {@code box-sizing} of the shapes inside an icon's svg (circle, line, path: they have no CSS box) and of the test's own measuring wrapper div (it has no padding or border
 * for the box model to size). Fully transparent zero-size shadow layers are set aside as in {@link ThemeToggleParityTest}. Nothing else is excluded.
 *
 * <p>Firefox and Safari are not covered: only Chrome is driven.
 */
class ThemeToggleTailwindFreeTest {

    private static final List<String> CONFIGS = List.of("light/none", "dark/none", "light/ledger", "light/foundry", "dark/axiom", "dark/harbor");

    private static final List<String> FINDINGS_SCOPED_VS_FULL = new ArrayList<>();
    private static final List<String> FINDINGS_FREE_VS_SCOPED = new ArrayList<>();
    private static final Map<String, Integer> APPLIED = new LinkedHashMap<>();
    private static final Map<String, String> FREE_LIGHT = new LinkedHashMap<>();
    private static final Map<String, String> FREE_DARK = new LinkedHashMap<>();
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
            if (p[1].equals("border-top-style") || p[1].matches("border-(?:top|right|bottom|left)-color")) {
                return false;
            }
            // box-sizing of an svg's shapes (they have no CSS box) and of the test's own measuring wrapper (no padding or border: nothing for it to size)
            return !(p[1].equals("box-sizing") && (p[0].matches(".*:(?:circle|line|path|rect|polyline|polygon|ellipse)$") || p[0].endsWith(":0:div")));
        }).collect(Collectors.joining("\n"));
    }

    @BeforeAll
    static void measure() throws Exception {
        ParitySession session = ParitySession.open("theme-toggle-tailwind-free");
        String[] bodies = ThemeToggleBrowser.bodies(ThemeToggleBrowser.legacyClasses());
        String probe = "<div id=\"probe\" class=\"h-4 w-4\"></div>";
        String environment = ParityFrames.environment(session.generatedDir());
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            for (String id : CONFIGS) {
                ParityConfigs.Config config = ParityConfigs.get(id);
                String full = server.registerRaw(ThemeToggleBrowser.page(ThemeToggleBrowser.legacySheets(), config, bodies[1] + probe));
                String scoped = server.registerRaw(insertEnvironment(ThemeToggleBrowser.page(ThemeToggleBrowser.scopedSheets(), config, bodies[1] + probe), environment));
                String free = server.registerRaw(insertEnvironment(ThemeToggleBrowser.page(List.of(ParityFrames.ASHLAR), config, bodies[0] + probe), environment));
                String fullM;
                String scopedM;
                String freeM;
                try (DevToolsSession cdp = new DevToolsSession(session.chrome().executable())) {
                    fullM = ThemeToggleParityTest.measure(cdp, full);
                    scopedM = ThemeToggleParityTest.measure(cdp, scoped);
                    freeM = ThemeToggleParityTest.measure(cdp, free);
                    if (id.equals("light/none")) {
                        controlProbe = cdp.evaluate("(function(){var p=document.getElementById('probe').getBoundingClientRect();return p.width+'x'+p.height})()");
                    }
                }
                configurations++;
                Map<String, Integer> ignored = new LinkedHashMap<>();
                for (int i = 0; i < ThemeToggleBrowser.CASES.size(); i++) {
                    String prefix = ThemeToggleBrowser.idOf(i) + ":";
                    String where = id + " " + ThemeToggleBrowser.idOf(i) + " (" + ThemeToggleBrowser.CASES.get(i).key() + ")";
                    FINDINGS_SCOPED_VS_FULL.addAll(TextEntryBrowser.differences(where + " scoped-vs-full", comparable(ThemeToggleParityTest.slice(fullM, prefix)), comparable(ThemeToggleParityTest.slice(scopedM, prefix)), ignored));
                    FINDINGS_FREE_VS_SCOPED.addAll(TextEntryBrowser.differences(where + " free-vs-scoped", comparable(ThemeToggleParityTest.slice(scopedM, prefix)), comparable(ThemeToggleParityTest.slice(freeM, prefix)), APPLIED));
                }
                if (id.equals("light/none")) {
                    FREE_LIGHT.putAll(ThemeToggleBrowser.toMap(freeM));
                }
                if (id.equals("dark/none")) {
                    FREE_DARK.putAll(ThemeToggleBrowser.toMap(freeM));
                }
            }
        }
    }

    private static String v(Map<String, String> map, String caseKey, String tag, int nth, String property) {
        return ThemeToggleBrowser.value(map, caseKey, tag, nth, property);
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
    void theMigratedTogglesStandOnTheirOwnWithoutTailwind() {
        Map<String, String> l = FREE_LIGHT;
        // elements by position in a field: div 0 (the measuring wrapper), button 0, span 0 (light icon wrapper), span 1 (dark icon wrapper), span 2 (label), svg 0 and 1 (the icons)
        assertEquals("inline-flex", v(l, "light", "button", 0, "display"));
        assertEquals("center", v(l, "light", "button", 0, "align-items"));
        assertEquals("8px", v(l, "light", "button", 0, "column-gap"));
        assertEquals("8px", v(l, "light", "button", 0, "padding-top"));
        assertEquals("12px", v(l, "light", "button", 0, "padding-left"));
        assertEquals("1px", v(l, "light", "button", 0, "border-top-width"));
        assertEquals("6px", v(l, "light", "button", 0, "border-top-left-radius"));
        assertEquals("14px", v(l, "light", "button", 0, "font-size"));
        assertEquals("20px", v(l, "light", "button", 0, "line-height"), "calc(1.25 / 0.875) of 14px");
        assertEquals("500", v(l, "light", "button", 0, "font-weight"));
        assertEquals("0px", v(l, "light", "button", 0, "margin-top"), "a button's own margin is stated, not Preflight's");
        assertEquals("none", v(l, "light", "button", 0, "text-transform"));
        assertEquals("rgb(255, 255, 255)", v(l, "light", "button", 0, "background-color"));
        assertEquals("oklch(0.869 0.022 252.894)", v(l, "light", "button", 0, "border-top-color"));
        assertEquals("oklch(0.372 0.044 257.287)", v(l, "light", "button", 0, "color"));
        assertEquals("oklch(0.984 0.003 247.858)", v(l, "light hover", "button", 0, "background-color"), "slate-50 under a hovering pointer");
        assertEquals("oklch(0.279 0.041 260.031)", v(FREE_DARK, "light", "button", 0, "background-color"), "dark mode follows data-theme");
        assertEquals("oklch(0.446 0.043 257.281)", v(FREE_DARK, "light", "button", 0, "border-top-color"));
        assertEquals("oklch(0.929 0.013 255.508)", v(FREE_DARK, "light", "button", 0, "color"));
        assertEquals("oklch(0.372 0.044 257.287)", v(FREE_DARK, "light hover", "button", 0, "background-color"), "slate-700 under a hovering pointer");
        assertEquals("none", v(l, "light", "span", 1, "display"), "the dark icon is not displayed in the light state");
        assertEquals("none", v(l, "dark", "span", 0, "display"), "the light icon is not displayed in the dark state");
        assertEquals("16px", v(l, "light", "svg", 0, "width"), "the icon is 1rem");
        assertEquals("16px", v(l, "light", "svg", 0, "height"));
        String ring = v(l, "light focus-visible", "button", 0, "box-shadow");
        assertTrue(TextEntryBrowser.visibleShadow(ring).startsWith("rgb(255, 255, 255) 0px 0px 0px 2px, "), "the focus ring keeps its white offset: " + ring);
        assertTrue(TextEntryBrowser.visibleShadow(v(FREE_DARK, "light focus-visible", "button", 0, "box-shadow")).startsWith("rgb(255, 255, 255) 0px 0px 0px 2px, "), "in dark mode too");
        assertTrue(!TextEntryBrowser.visibleShadow(v(l, "light focus only", "button", 0, "box-shadow")).contains("0px 0px 0px 4px"), "a plain focus draws no ring");
        assertTrue(v(l, "light", "button", 0, "box-shadow").contains("0px 1px 3px 0px"), "the button has its drop shadow");
    }

    @Test
    void everyElementOfEveryMigratedToggleHasNoBorderWidthExceptTheButtonsOneRealBorder() {
        List<String> wide = FREE_LIGHT.entrySet().stream()
                .filter(e -> e.getKey().matches(".*\\|border-(?:top|right|bottom|left)-width") && !e.getValue().equals("0px") && !e.getKey().contains(":button|")).map(Map.Entry::getKey).toList();
        assertEquals(List.of(), wide);
        assertTrue(FREE_LIGHT.keySet().stream().filter(k -> k.endsWith("|border-top-width")).count() > 100);
    }

    @Test
    void theScopedLegacyRenderingEqualsTheFullLegacyRendering() {
        assertEquals(6, configurations);
        assertEquals(List.of(), FINDINGS_SCOPED_VS_FULL.stream().limit(40).toList(), FINDINGS_SCOPED_VS_FULL.size() + " differences, by property: " + byProperty(FINDINGS_SCOPED_VS_FULL));
    }

    @Test
    void theMigratedTogglesWithoutTailwindEqualTheLegacyTogglesWithoutPageWideTailwind() {
        assertEquals(List.of(), FINDINGS_FREE_VS_SCOPED.stream().limit(40).toList(), FINDINGS_FREE_VS_SCOPED.size() + " differences, by property: " + byProperty(FINDINGS_FREE_VS_SCOPED));
    }

    @Test
    void onlyInvisibleShadowLayersWereSetAside() {
        assertEquals(Set.of("invisible-shadow-layers"), APPLIED.keySet(), APPLIED.toString());
    }
}
