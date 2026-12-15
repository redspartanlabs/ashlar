package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Behavior and accessibility parity of the Date Picker: the SAME sequence of trusted browser input (real key events, real mouse moves, presses and releases) on a fixed clock is run against
 * (a) the legacy Tailwind markup with the FROZEN legacy {@code date-picker.js} and (b) the rendering of the real template with the REAL {@code date-picker.js} the showcase serves, and the
 * observable result must be identical after every step: whether the calendar is rendered, its view, title, navigation labels and columns, which cells exist, are disabled, selected, current and
 * reachable by Tab (with their accessible names), the Today button, the submitted value, the trigger's text and whether it looks like a placeholder, the clear button, the error and its ARIA
 * state, the status announcement, the limits, which overlay and popover is open, which element has focus, how many {@code change} and {@code invalid} events fired and how many errors the page
 * threw. Beside the equality the steps carry expectations, which both renderings must meet.
 */
class DatePickerBehaviourTest {

    private static Map<String, List<String>> legacy;
    private static Map<String, List<String>> current;
    private static List<DatePickerScenarios.Scenario> scenarios;

    @BeforeAll
    static void run() throws Exception {
        ParitySession session = ParitySession.open("date-picker-behaviour");
        scenarios = DatePickerScenarios.all();
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            legacy = DatePickerScenarios.runAll(session, server, true, scenarios, false);
            current = DatePickerScenarios.runAll(session, server, false, scenarios, false);
        }
    }

    @Test
    void afterEveryStepOfEveryScenarioTheObservableBehaviorIsIdenticalInTheLegacyAndTheCurrentRendering() {
        List<String> differences = new ArrayList<>();
        int steps = 0;
        for (DatePickerScenarios.Scenario scenario : scenarios) {
            List<String> before = legacy.get(scenario.name());
            List<String> after = current.get(scenario.name());
            assertEquals(scenario.steps().size() + 1, before.size(), scenario.name());
            assertEquals(scenario.steps().size() + 1, after.size(), scenario.name());
            for (int i = 0; i < before.size(); i++) {
                steps++;
                if (!before.get(i).equals(after.get(i))) {
                    differences.add(scenario.name() + " | step #" + (i - 1) + " " + (i == 0 ? "load" : scenario.steps().get(i - 1).action()) + "\n  legacy snapshot:  " + before.get(i)
                            + "\n  current snapshot: " + after.get(i));
                }
            }
        }
        assertEquals(STEPS, steps, "steps compared");
        assertTrue(differences.isEmpty(), differences.size() + " of " + steps + " steps differ:\n" + String.join("\n", differences));
    }

    /** The number of snapshots the scenarios take: one after load and one after every step. */
    private static final int STEPS = 240;

    @Test
    void bothRenderingsMeetEveryExpectationTheStepsState() {
        List<String> problems = new ArrayList<>();
        for (DatePickerScenarios.Scenario scenario : scenarios) {
            problems.addAll(DatePickerScenarios.unmet("legacy", scenario, legacy.get(scenario.name())));
            problems.addAll(DatePickerScenarios.unmet("current", scenario, current.get(scenario.name())));
        }
        assertEquals(List.of(), problems);
    }

    @Test
    void theComparisonIsNotVacuousTheScenariosReachEveryStateOfTheComponent() {
        List<String> all = new ArrayList<>();
        current.values().forEach(all::addAll);
        for (String state : List.of("exp=true", "exp=false", "panel=shown", "panel=none", "cols=7", "cols=3", "week=shown", "week=none", "tdis=true", "todaybtn=disabled", "~err=shown:",
                "inv=true", "disabled=true", "popover=open", "popover=closed", "mo=shown", "mo=hidden", "dr=shown", "dr=hidden", "up=shown", "status=Date cleared", "white=10", "off=1-31",
                "invalids=1", "invalids=2", "clear=shown", "clear=-", "ph=muted", "ph=normal", "changes=2")) {
            boolean seen = state.startsWith("~") ? all.stream().anyMatch(s -> s.contains(state.substring(1))) : all.stream().anyMatch(s -> List.of(s.split(";")).contains(state));
            assertTrue(seen, "a snapshot with " + state + " was seen");
        }
        assertTrue(all.stream().allMatch(s -> List.of(s.split(";")).contains("errs=0")), "the page threw no error");
        assertTrue(all.stream().allMatch(s -> List.of(s.split(";")).contains("a11y=ok")), "the ARIA wiring is whole after every step");
        assertEquals(SCENARIOS, scenarios.size());
    }

    private static final int SCENARIOS = 38;
}
