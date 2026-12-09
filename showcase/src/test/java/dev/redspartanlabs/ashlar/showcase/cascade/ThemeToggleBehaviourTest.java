package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Behavior parity of Theme Toggle: the SAME sequence of trusted browser input (real key events, real mouse clicks, the system color scheme changing under the page) is run against (a) the
 * legacy Tailwind markup with the FROZEN legacy {@code theme.js} (a verbatim copy of the script as it was before the migration, see {@code theme-toggle-legacy.js}) and (b) the migrated
 * markup with the REAL {@code theme.js} the showcase serves, and the observable result must be identical after every step: the theme on the root element, what is in storage, and for each
 * toggle its {@code aria-pressed}, its visible word, which of its two icons is displayed, plus which element has focus and whether it matches {@code :focus-visible}.
 *
 * <p>EACH RENDERING RUNS IN ITS OWN FRESH BROWSER, one scenario at a time: a browser remembers how the last interaction happened, and that decides what a script-focused element matches for
 * {@code :focus-visible}.
 *
 * <p>Beside the equality the steps carry expectations written from what a theme toggle is for, not from either rendering's output, so both renderings must meet them: a click or Enter or
 * Space flips the theme once and stores it, every toggle on the page follows, focus stays on the button, a stored theme is shown at load and beats the system scheme, with nothing stored the
 * system scheme is followed live, a stored value that is not a theme is ignored, and blocked storage breaks nothing.
 */
class ThemeToggleBehaviourTest {

    private static final Map<String, List<String>> LEGACY = new LinkedHashMap<>();
    private static final Map<String, List<String>> MIGRATED = new LinkedHashMap<>();
    private static List<ThemeToggleScenarios.Scenario> scenarios;

    @BeforeAll
    static void run() throws Exception {
        ParitySession session = ParitySession.open("theme-toggle-behaviour");
        scenarios = ThemeToggleScenarios.all();
        String legacyScript = OverlayBrowser.script("/parity/theme-toggle/theme-toggle-legacy.js");
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            String legacyBase = server.registerScripts(Map.of("theme.js", legacyScript));
            for (ThemeToggleScenarios.Scenario scenario : scenarios) {
                String legacyUrl = server.registerRaw(ThemeToggleScenarios.page(true, legacyBase + "theme.js", scenario));
                String migratedUrl = server.registerRaw(ThemeToggleScenarios.page(false, server.ashlarScript("theme.js"), scenario));
                try (DevToolsSession cdp = new DevToolsSession(session.chrome().executable())) {
                    LEGACY.put(scenario.name(), ThemeToggleScenarios.run(cdp, legacyUrl, scenario));
                }
                try (DevToolsSession cdp = new DevToolsSession(session.chrome().executable())) {
                    MIGRATED.put(scenario.name(), ThemeToggleScenarios.run(cdp, migratedUrl, scenario));
                }
            }
        }
    }

    @Test
    void afterEveryStepOfEveryScenarioTheObservableBehaviorIsIdenticalInTheLegacyAndTheMigratedRendering() {
        List<String> differences = new ArrayList<>();
        int steps = 0;
        for (ThemeToggleScenarios.Scenario scenario : scenarios) {
            List<String> legacy = LEGACY.get(scenario.name());
            List<String> migrated = MIGRATED.get(scenario.name());
            assertEquals(scenario.steps().size(), legacy.size(), scenario.name());
            assertEquals(scenario.steps().size(), migrated.size(), scenario.name());
            for (int i = 0; i < scenario.steps().size(); i++) {
                steps++;
                if (!legacy.get(i).equals(migrated.get(i))) {
                    differences.add(scenario.name() + " | step #" + i + " " + scenario.steps().get(i).action() + "\n  legacy snapshot:   " + legacy.get(i) + "\n  migrated snapshot: " + migrated.get(i));
                }
            }
        }
        assertTrue(steps >= 40, "steps compared: " + steps);
        assertTrue(differences.isEmpty(), differences.size() + " of " + steps + " steps differ:\n" + String.join("\n", differences));
    }

    @Test
    void bothRenderingsMeetEveryExpectationWrittenFromWhatAThemeToggleIsFor() {
        List<String> problems = new ArrayList<>();
        for (ThemeToggleScenarios.Scenario scenario : scenarios) {
            problems.addAll(ThemeToggleScenarios.unmet("legacy", scenario, LEGACY.get(scenario.name())));
            problems.addAll(ThemeToggleScenarios.unmet("migrated", scenario, MIGRATED.get(scenario.name())));
        }
        assertEquals(List.of(), problems);
    }

    @Test
    void theComparisonIsNotVacuousTheScenariosReachBothThemesBothFocusStatesAndBlockedStorage() {
        List<String> all = new ArrayList<>();
        MIGRATED.values().forEach(all::addAll);
        assertTrue(all.stream().anyMatch(s -> s.contains("theme=dark;")) && all.stream().anyMatch(s -> s.contains("theme=light;")), "both themes were shown");
        assertTrue(all.stream().anyMatch(s -> s.contains("fv=true;")) && all.stream().anyMatch(s -> s.contains("fv=false;")), "focus-visible was both matched and not");
        assertTrue(all.stream().anyMatch(s -> s.contains("stored=ERR;")), "storage was blocked");
        assertTrue(all.stream().anyMatch(s -> s.contains("stored=blue;")), "an invalid stored value was read");
        assertTrue(all.stream().map(s -> s.replaceAll(".*;active=([^;]*);.*", "$1")).distinct().count() >= 4, "focus moved across several elements");
        assertEquals(8, scenarios.size());
    }
}
