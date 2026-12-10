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
 * Behavior parity of Toast and Toast Region: the SAME sequence of trusted browser input (real key events, real mouse moves, presses and releases, and the real clock) is run against (a) the
 * legacy Tailwind markup with the FROZEN legacy {@code toast.js} (a verbatim copy of the script as it was before the migration and after the Escape correction of #49, see
 * {@code toast-legacy.js}) and (b) the migrated markup with the REAL {@code toast.js} the showcase serves, and the observable result must be identical after every step: each toast's state,
 * which of its title, message and close button are displayed, where it is, its inline style (what a swipe writes), what the two announcers hold, which element has focus, and how many errors
 * the page threw.
 *
 * <p>EACH RENDERING RUNS IN ITS OWN FRESH BROWSER, one scenario at a time. Beside the equality the steps carry expectations written from what a toast is for, not from either rendering's output,
 * so both renderings must meet them: a timer dismisses, hover and focus pause it and leaving gives at least a second, the close button and Escape dismiss, focus moves to a neighbor, a swipe past
 * the distance or a fast flick throws the toast away, a short slow swipe and a vertical drag do not, a press on the close button is a click, reduced motion removes the toast at once, and
 * every toast is announced in the live region its urgency asks for.
 */
class ToastBehaviourTest {

    private static final Map<String, List<String>> LEGACY = new LinkedHashMap<>();
    private static final Map<String, List<String>> MIGRATED = new LinkedHashMap<>();
    private static List<ToastScenarios.Scenario> scenarios;

    @BeforeAll
    static void run() throws Exception {
        ParitySession session = ParitySession.open("toast-behaviour");
        scenarios = ToastScenarios.all();
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            String legacyBase = server.registerScripts(ToastScenarios.legacyScripts());
            for (ToastScenarios.Scenario scenario : scenarios) {
                String legacyUrl = server.registerRaw(ToastScenarios.page(true, legacyBase + "toast.js", scenario));
                String migratedUrl = server.registerRaw(ToastScenarios.page(false, server.ashlarScript("toast.js"), scenario));
                try (DevToolsSession cdp = new DevToolsSession(session.chrome().executable())) {
                    LEGACY.put(scenario.name(), ToastScenarios.run(cdp, legacyUrl, scenario));
                }
                try (DevToolsSession cdp = new DevToolsSession(session.chrome().executable())) {
                    MIGRATED.put(scenario.name(), ToastScenarios.run(cdp, migratedUrl, scenario));
                }
            }
        }
    }

    @Test
    void afterEveryStepOfEveryScenarioTheObservableBehaviorIsIdenticalInTheLegacyAndTheMigratedRendering() {
        List<String> differences = new ArrayList<>();
        int steps = 0;
        for (ToastScenarios.Scenario scenario : scenarios) {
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
        assertTrue(steps >= 60, "steps compared: " + steps);
        assertTrue(differences.isEmpty(), differences.size() + " of " + steps + " steps differ:\n" + String.join("\n", differences));
    }

    @Test
    void bothRenderingsMeetEveryExpectationWrittenFromWhatAToastIsFor() {
        List<String> problems = new ArrayList<>();
        for (ToastScenarios.Scenario scenario : scenarios) {
            problems.addAll(ToastScenarios.unmet("legacy", scenario, LEGACY.get(scenario.name())));
            problems.addAll(ToastScenarios.unmet("migrated", scenario, MIGRATED.get(scenario.name())));
        }
        assertEquals(List.of(), problems);
    }

    @Test
    void theComparisonIsNotVacuousTheScenariosReachEveryStateAnimationAndAnnouncement() {
        List<String> all = new ArrayList<>();
        MIGRATED.values().forEach(all::addAll);
        for (String state : List.of("=open/", "=closed/", "=hidden/")) {
            assertTrue(all.stream().anyMatch(s -> s.contains(state)), "a toast was seen " + state);
        }
        assertTrue(all.stream().anyMatch(s -> s.contains("translateX(") && s.contains("opacity:")), "a swipe wrote its inline transform and opacity");
        assertTrue(all.stream().anyMatch(s -> s.contains("/~/")), "a toast was seen mid-transition");
        assertTrue(all.stream().anyMatch(s -> s.contains("A[Error:")) && all.stream().anyMatch(s -> s.contains("P[Success:")), "both live regions were used");
        assertTrue(all.stream().anyMatch(s -> s.contains("#1=open/T-X")) && all.stream().anyMatch(s -> s.contains("/-MX")), "an empty title and an empty message were both not displayed");
        assertTrue(all.stream().anyMatch(s -> s.contains("/TM-/")), "a toast without a close button was seen");
        assertTrue(all.stream().map(s -> s.replaceAll(".*;active=([^;]*);.*", "$1")).distinct().count() >= 5, "focus moved across several elements");
        assertEquals(19, scenarios.size());
    }
}
