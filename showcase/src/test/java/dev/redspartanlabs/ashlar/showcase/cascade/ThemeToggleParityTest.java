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
 * Visual parity of Theme Toggle with Tailwind PRESENT, in all 22 configurations (two themes, no skin and the ten skins): the legacy rendering (the migrated markup rewritten to the
 * Tailwind classes the template used to write, with the cumulative Tailwind oracle, over Ashlar's own stylesheet because the Icon inside it was already Ashlar's) against the migrated rendering (the real application stylesheet, Tailwind and Ashlar together).
 * Every element of every toggle is measured for {@link ToggleBrowser#PROPERTIES}, with its box, in every state the button has: light and dark, hovered, with the keyboard focus ring,
 * with a plain focus, pressed, and the same light, dark, hovered and focused toggles in the page's masthead (a direct child of the body, which is what the Civic skin's masthead rules
 * select).
 *
 * <p>Focus and hover are forced on the real button with the browser's own pseudo-state API (:focus together with :focus-visible, as a keyboard focus has both). The comparison is EXACT
 * except one documented, narrow normalisation, Text Entry's: the computed {@code box-shadow} with its fully transparent zero-size layers removed ({@link TextEntryBrowser#visibleShadow},
 * because Tailwind composes a ring from unused layers and the migrated rule writes only what it draws; every visible layer, the white offset included, is compared exactly). The shared
 * page switches transitions off so a state is measured at rest; the transition itself is {@link ThemeToggleMotionTest}'s.
 *
 * <p>This is also the skin suite: the ten skins neutralize every Tailwind shadow utility through its class, and the button no longer has one, so a skin that did not give the button's
 * own shadow property a flat value would show a drop shadow here that the legacy rendering does not.
 */
class ThemeToggleParityTest {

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
        for (int i = 0; i < ThemeToggleBrowser.CASES.size(); i++) {
            ThemeToggleBrowser.Case c = ThemeToggleBrowser.CASES.get(i);
            String id = ThemeToggleBrowser.idOf(i);
            List<Integer> nodes = c.pseudo().isEmpty() ? List.of() : cdp.nodes(ThemeToggleBrowser.target(id));
            if (!c.pseudo().isEmpty()) {
                cdp.force(nodes, c.pseudo());
            }
            all.append(cdp.evaluate(ToggleBrowser.measureScript(id))).append('\n');
            if (!c.pseudo().isEmpty()) {
                cdp.force(nodes, List.of());
            }
        }
        return all.toString();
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
        ParitySession session = ParitySession.open("theme-toggle-parity");
        String[] bodies = ThemeToggleBrowser.bodies(ThemeToggleBrowser.legacyClasses());
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            for (ParityConfigs.Config config : ParityConfigs.all()) {
                String legacyUrl = server.registerRaw(ThemeToggleBrowser.page(ThemeToggleBrowser.legacySheets(), config, bodies[1]));
                String migratedUrl = server.registerRaw(ThemeToggleBrowser.page(List.of(ParityFrames.APP), config, bodies[0]));
                String legacy;
                String migrated;
                try (DevToolsSession cdp = new DevToolsSession(session.chrome().executable())) {
                    legacy = measure(cdp, legacyUrl);
                    migrated = measure(cdp, migratedUrl);
                }
                configurations++;
                measuredFields += ThemeToggleBrowser.CASES.size();
                measuredValues += legacy.split("\n").length;
                if (config.id().equals("light/none") || config.id().equals("dark/none")) {
                    Map<String, String> target = config.theme().equals("light") ? LEGACY_LIGHT : LEGACY_DARK;
                    for (String line : legacy.split("\n")) {
                        String[] p = line.split("\t", -1);
                        if (p.length == 3) {
                            target.put(p[0] + "|" + p[1], p[2]);
                        }
                    }
                }
                for (int i = 0; i < ThemeToggleBrowser.CASES.size(); i++) {
                    String id = ThemeToggleBrowser.idOf(i);
                    FINDINGS.addAll(TextEntryBrowser.differences(config.id() + " " + id + " (" + ThemeToggleBrowser.CASES.get(i).key() + ")", slice(legacy, id + ":"), slice(migrated, id + ":"), APPLIED));
                }
            }
        }
    }

    private static String legacy(Map<String, String> map, String key, String tag, int nth, String property) {
        String field = ThemeToggleBrowser.idOf(indexOf(key));
        int seen = 0;
        for (Map.Entry<String, String> e : map.entrySet()) {
            if (e.getKey().startsWith(field + ":") && e.getKey().contains(":" + tag + "|") && e.getKey().endsWith("|" + property) && seen++ == nth) {
                return e.getValue();
            }
        }
        throw new AssertionError("no legacy " + property + " of " + tag + "#" + nth + " in " + key);
    }

    private static int indexOf(String key) {
        for (int i = 0; i < ThemeToggleBrowser.CASES.size(); i++) {
            if (ThemeToggleBrowser.CASES.get(i).key().equals(key)) {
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
    void theMigratedTogglesAreIdenticalToTheLegacyOnesInAll22Configurations() {
        assertEquals(22, configurations);
        assertEquals(List.of(), FINDINGS.stream().limit(60).toList(), FINDINGS.size() + " differences, by property: " + summary() + "; first of each: " + firstOfEach());
    }

    @Test
    void theMeasurementCoversEveryStateAndIsLargeEnoughToMeanSomething() {
        assertTrue(measuredFields >= 22 * 12, "fields measured: " + measuredFields);
        assertTrue(measuredValues >= 22 * 12 * 60, "values measured per rendering: " + measuredValues);
    }

    @Test
    void theLegacyOracleShowsTheStatesTheComparisonClaimsToCover() {
        Map<String, String> l = LEGACY_LIGHT;
        // elements of a toggle, by position in the field: 0 the wrapper div, 1 the button, 2 the light wrapper, 3 its svg (then the paths), then the dark wrapper, then the label
        assertEquals("inline-flex", legacy(l, "light", "button", 0, "display"));
        assertEquals("8px", legacy(l, "light", "button", 0, "column-gap"));
        assertEquals("1px", legacy(l, "light", "button", 0, "border-top-width"));
        assertEquals("16px", legacy(l, "light", "svg", 0, "width"), "the icon is 1rem wide (h-4 w-4 beats ash-icon's 1.25rem)");
        assertEquals("none", legacy(l, "light", "span", 1, "display"), "the dark icon's wrapper is hidden in the light state");
        assertEquals("none", legacy(l, "dark", "span", 0, "display"), "the light icon's wrapper is hidden in the dark state");
        assertNotEquals(legacy(l, "light", "button", 0, "background-color"), legacy(l, "light hover", "button", 0, "background-color"), "hover changes the background");
        assertNotEquals(legacy(l, "light", "button", 0, "background-color"), legacy(LEGACY_DARK, "light", "button", 0, "background-color"), "dark mode changes the background");
        assertTrue(legacy(l, "light focus-visible", "button", 0, "box-shadow").contains("0px 0px 0px 4px"), "the focus ring is drawn: " + legacy(l, "light focus-visible", "button", 0, "box-shadow"));
        assertTrue(!legacy(l, "light focus only", "button", 0, "box-shadow").contains("0px 0px 0px 4px"), "a plain focus draws no ring: " + legacy(l, "light focus only", "button", 0, "box-shadow"));
    }

    @Test
    void onlyInvisibleShadowLayersWereSetAside() {
        assertEquals(java.util.Set.of("invisible-shadow-layers"), APPLIED.keySet(), "no other normalisation exists: " + APPLIED);
        assertTrue(APPLIED.get("invisible-shadow-layers") > 20, "Tailwind's unused transparent ring layers are what the migrated rule leaves out: " + APPLIED);
    }
}
