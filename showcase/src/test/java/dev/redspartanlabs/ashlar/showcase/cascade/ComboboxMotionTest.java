package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Motion: the legacy list and chevron (Tailwind's transition and transition-transform utilities, duration-150, ease-out) against the migrated ones, with transitions ON and the real scripts
 * driving them with trusted input. Duration, easing and delay are the legacy ones exactly; the migrated rules animate exactly what changes between the closed and the open state (the list's
 * opacity and scale, the chevron's rotate), which the legacy lists included among their twenty-three and four properties; the transitions that really run when the list opens and closes are
 * the same in both renderings; the close takes the same time (the list is still rendered part-way through it and gone after it); and under prefers-reduced-motion: reduce neither rendering has a
 * transition left and the list is gone at once.
 */
class ComboboxMotionTest {

    private static final String LIST = "[data-combobox-listbox]";
    private static final String CHEVRON = "[data-combobox-chevron]";
    private static final Map<String, String> PARTS = Map.of("list", LIST, "chevron", CHEVRON);

    private static final List<String> FINDINGS = new ArrayList<>();
    private static final Map<String, String> MIGRATED = new LinkedHashMap<>();
    private static final Map<String, Set<String>> CHANGED = new LinkedHashMap<>();
    private static final Map<String, String> RUN = new LinkedHashMap<>();
    private static final Map<String, String> CLOSE = new LinkedHashMap<>();
    private static final Map<String, String> REDUCED = new LinkedHashMap<>();

    private static String transitions(DevToolsSession cdp, String selector) throws Exception {
        return cdp.evaluate("(function(){var s=getComputedStyle(document.querySelector('" + selector + "'));return [s.transitionProperty,s.transitionDuration,"
                + "s.transitionTimingFunction,s.transitionDelay].join(' | ')})()");
    }

    private static Map<String, String> all(DevToolsSession cdp, String selector) throws Exception {
        String dump = cdp.evaluate("(function(){var s=getComputedStyle(document.querySelector('" + selector + "'));var o=[];for(var i=0;i<s.length;i++){o.push(s[i]+'='+s.getPropertyValue(s[i]))}"
                + "return o.join('\\n')})()");
        Map<String, String> m = new LinkedHashMap<>();
        for (String line : dump.split("\n")) {
            int eq = line.indexOf('=');
            m.put(line.substring(0, eq), line.substring(eq + 1));
        }
        return m;
    }

    private static String url(CascadeFixtureServer server, boolean legacy, String theme) throws Exception {
        String base = legacy ? server.registerScriptsOverAshlar(Map.of("combobox.js", ComboboxBrowser.resource("/parity/combobox/combobox-legacy.js"))) : server.ashlarScript("");
        return server.registerRaw(ComboboxBrowser.page(legacy, "basic", "page", false, false, base).replace("data-theme=\"light\"", "data-theme=\"" + theme + "\""));
    }

    private static void load(DevToolsSession cdp, String url) throws Exception {
        cdp.navigate(url);
        OverlayBrowser.ready(cdp);
        cdp.evaluate("(function(){window.__runs=[];document.addEventListener('transitionrun',function(e){var t=e.target.matches('" + LIST + "')?'list':e.target.matches('" + CHEVRON
                + "')?'chevron':'other';window.__runs.push(t+':'+e.propertyName)},true);return 'ok'})()");
        ComboboxBrowser.perform(cdp, "leave");
    }

    private static String runs(DevToolsSession cdp) throws Exception {
        return String.join(",", new TreeSet<>(Arrays.asList(cdp.evaluate("window.__runs.join(',')").split(","))));
    }

    @BeforeAll
    static void run() throws Exception {
        ParitySession session = ParitySession.open("combobox-motion");
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir());
             DevToolsSession cdp = new DevToolsSession(session.chrome().executable())) {
            OverlayBrowser.viewport(cdp, 1000, 900);
            for (String theme : List.of("light", "dark")) {
                String legacyUrl = url(server, true, theme);
                String currentUrl = url(server, false, theme);
                for (Map.Entry<String, String> part : PARTS.entrySet()) {
                    load(cdp, legacyUrl);
                    String[] legacy = transitions(cdp, part.getValue()).split(" \\| ");
                    load(cdp, currentUrl);
                    String[] migrated = transitions(cdp, part.getValue()).split(" \\| ");
                    for (int i = 1; i <= 3; i++) {
                        if (!legacy[i].split(",\\s*")[0].equals(migrated[i].split(",\\s*")[0])) {
                            FINDINGS.add(theme + " " + part.getKey() + " " + List.of("", "duration", "timing", "delay").get(i) + ": " + legacy[i] + " -> " + migrated[i]);
                        }
                    }
                    Set<String> legacyList = new TreeSet<>(Arrays.asList(legacy[0].split(",\\s*")));
                    for (String p : migrated[0].split(",\\s*")) {
                        if (!legacyList.contains(p)) {
                            FINDINGS.add(theme + " " + part.getKey() + ": the migrated rule animates " + p + ", which the legacy one did not");
                        }
                    }
                    MIGRATED.put(theme + " " + part.getKey(), String.join(" | ", migrated));
                }
                // What changes between the closed and the open state, measured on the legacy rendering (the list un-hidden but still in its closed look, then opened by the real script).
                if (theme.equals("light")) {
                    load(cdp, legacyUrl);
                    cdp.evaluate("(function(){document.querySelector('" + LIST + "').classList.remove('hidden');return 'ok'})()");
                    Map<String, String> listClosed = all(cdp, LIST);
                    Map<String, String> chevronClosed = all(cdp, CHEVRON);
                    cdp.evaluate("(function(){document.querySelector('" + LIST + "').classList.add('hidden');return 'ok'})()");
                    ComboboxBrowser.perform(cdp, "click|#c1-input");
                    ComboboxScenarios.settled(cdp);
                    CHANGED.put("list", changed(listClosed, all(cdp, LIST)));
                    CHANGED.put("chevron", changed(chevronClosed, all(cdp, CHEVRON)));
                }
                // What really runs when the list opens, and what a close looks like in time.
                for (boolean legacy : new boolean[] {true, false}) {
                    load(cdp, legacy ? legacyUrl : currentUrl);
                    ComboboxBrowser.perform(cdp, "click|#c1-input");
                    ComboboxScenarios.settled(cdp);
                    RUN.put(theme + (legacy ? " legacy open" : " migrated open"), runs(cdp));
                    cdp.evaluate("(function(){window.__runs.length=0;return 'ok'})()");
                    ComboboxBrowser.perform(cdp, "key|Escape");
                    Thread.sleep(60);
                    String partway = cdp.evaluate("(function(){var l=document.querySelector('" + LIST + "');var o=parseFloat(getComputedStyle(l).opacity);return (l.getClientRects().length>0?'rendered':'gone')+'/'+(o>0&&o<1?'fading':'not-fading')})()");
                    ComboboxScenarios.settled(cdp);
                    String after = cdp.evaluate("(function(){var l=document.querySelector('" + LIST + "');return l.getClientRects().length>0?'rendered':'gone'})()");
                    RUN.put(theme + (legacy ? " legacy close" : " migrated close"), runs(cdp));
                    CLOSE.put(theme + (legacy ? " legacy" : " migrated"), partway + " then " + after);
                }
            }
            OverlayBrowser.reducedMotion(cdp, true);
            for (boolean legacy : new boolean[] {true, false}) {
                load(cdp, url(server, legacy, "light"));
                String list = transitions(cdp, LIST).split(" \\| ")[0];
                String chevron = transitions(cdp, CHEVRON).split(" \\| ")[0];
                ComboboxBrowser.perform(cdp, "click|#c1-input");
                ComboboxScenarios.settled(cdp);
                String openRuns = runs(cdp);
                ComboboxBrowser.perform(cdp, "key|Escape");
                String immediately = cdp.evaluate("(function(){var l=document.querySelector('" + LIST + "');return l.getClientRects().length>0?'rendered':'gone'})()");
                REDUCED.put(legacy ? "legacy" : "migrated", list + " / " + chevron + " / runs=" + openRuns + " / " + immediately);
            }
        }
    }

    private static Set<String> changed(Map<String, String> a, Map<String, String> b) {
        Set<String> changed = new TreeSet<>();
        a.forEach((k, v) -> {
            if (!v.equals(b.get(k)) && !k.startsWith("--") && !k.equals("display")) {
                changed.add(k);
            }
        });
        return changed;
    }

    @Test
    void durationEasingAndDelayAreTheLegacyOnesExactly() {
        assertEquals(List.of(), FINDINGS);
    }

    @Test
    void theMigratedRulesAnimateExactlyWhatChangesBetweenTheStates() {
        assertEquals(Set.of("opacity", "scale"), CHANGED.get("list"));
        assertEquals(Set.of("rotate"), CHANGED.get("chevron"));
        for (String theme : List.of("light", "dark")) {
            for (String part : PARTS.keySet()) {
                assertEquals(CHANGED.get(part), new TreeSet<>(Arrays.asList(MIGRATED.get(theme + " " + part).split(" \\| ")[0].split(",\\s*"))), theme + " " + part);
            }
        }
    }

    @Test
    void everyAnimatedPropertyHasTheSameDurationAndDelayAndTheDurationIs150ms() {
        MIGRATED.forEach((part, value) -> {
            String[] p = value.split(" \\| ");
            assertTrue(Set.of(p[1].split(",\\s*")).size() == 1 && Set.of(p[3].split(",\\s*")).size() == 1, part + ": " + value);
            assertEquals("0.15s", p[1].split(",\\s*")[0], part);
            assertEquals("0s", p[3].split(",\\s*")[0], part);
        });
    }

    @Test
    void theTransitionsThatReallyRunWhenTheListOpensAndClosesAreTheSameInBothRenderings() {
        for (String theme : List.of("light", "dark")) {
            for (String when : List.of("open", "close")) {
                assertEquals(RUN.get(theme + " legacy " + when), RUN.get(theme + " migrated " + when), theme + " " + when);
                assertTrue(RUN.get(theme + " migrated " + when).contains("list:opacity") && RUN.get(theme + " migrated " + when).contains("list:scale")
                        && RUN.get(theme + " migrated " + when).contains("chevron:rotate"), RUN.toString());
            }
        }
    }

    @Test
    void aCloseTakesTheSameTimeInBothRenderings() {
        for (String theme : List.of("light", "dark")) {
            assertEquals("rendered/fading then gone", CLOSE.get(theme + " legacy"), theme + " legacy");
            assertEquals(CLOSE.get(theme + " legacy"), CLOSE.get(theme + " migrated"), theme);
        }
    }

    @Test
    void reducedMotionTurnsEveryTransitionOffAndTheListGoesAtOnceInBothRenderings() {
        assertEquals(2, REDUCED.size());
        REDUCED.forEach((who, value) -> assertEquals("none / none / runs= / gone", value, who));
    }
}
