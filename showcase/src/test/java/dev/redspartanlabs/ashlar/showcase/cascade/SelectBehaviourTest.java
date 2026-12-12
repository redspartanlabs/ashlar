package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Behavior parity of the Select: the SAME sequence of trusted browser input (real key events, real typing, real mouse moves, presses and releases, and the real clock) is run against
 * (a) the legacy Tailwind markup with the FROZEN legacy {@code select.js} (a verbatim copy of the script as it was before the migration and after the scrollbar-press correction of #52, see
 * {@code select-legacy.js}) and (b) the rendering of the real template with the REAL {@code select.js} the showcase serves, and the observable result must be identical after every step:
 * whether the menu is rendered, which option is highlighted, selected and checked, the hidden select's value, the trigger's text and whether it looks like a placeholder, whether the clear
 * button is shown, the error and its ARIA state, the status announcement, which overlay and popover is open, which element has focus, how many {@code change} events the hidden select fired and
 * how many {@code invalid} ones, and how many errors the page threw.
 *
 * <p>EACH RENDERING RUNS IN ITS OWN FRESH BROWSER, one scenario at a time. Beside the equality the steps carry expectations written from what a Select is for, not from either rendering's
 * output, so both renderings must meet them: it opens on a click and on Enter, Space and the arrows, the arrows skip a disabled option and wrap, Home and End go to the ends, type-ahead
 * opens it and moves the highlight, Enter and a click choose, a disabled option cannot be chosen, Escape closes only the menu (a Modal, Drawer or Popover around it closes on the next
 * one), Tab and a click outside close it, the clear button empties it, a required field reports itself natively and the error clears when a choice is made, a press on the menu's scroll
 * bar keeps it open, and the ARIA wiring is whole after every step.
 */
class SelectBehaviourTest {

    private static Map<String, List<String>> legacy;
    private static Map<String, List<String>> current;
    private static List<SelectScenarios.Scenario> scenarios;

    @BeforeAll
    static void run() throws Exception {
        ParitySession session = ParitySession.open("select-behaviour");
        scenarios = SelectScenarios.everything();
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            legacy = SelectScenarios.runAll(session, server, true, scenarios, false);
            current = SelectScenarios.runAll(session, server, false, scenarios, false);
        }
    }

    @Test
    void afterEveryStepOfEveryScenarioTheObservableBehaviorIsIdenticalInTheLegacyAndTheCurrentRendering() {
        List<String> differences = new ArrayList<>();
        int steps = 0;
        for (SelectScenarios.Scenario scenario : scenarios) {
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
    private static final int STEPS = 275;

    @Test
    void bothRenderingsMeetEveryExpectationWrittenFromWhatASelectIsFor() {
        List<String> problems = new ArrayList<>();
        for (SelectScenarios.Scenario scenario : scenarios) {
            problems.addAll(SelectScenarios.unmet("legacy", scenario, legacy.get(scenario.name())));
            problems.addAll(SelectScenarios.unmet("current", scenario, current.get(scenario.name())));
        }
        assertEquals(List.of(), problems);
    }

    private static String tokenOf(String snapshot, String key) {
        for (String token : snapshot.split(";")) {
            if (token.startsWith(key + "=")) {
                return token.substring(key.length() + 1);
            }
        }
        throw new IllegalStateException(key + " is not in " + snapshot);
    }

    @Test
    void theComparisonIsNotVacuousTheScenariosReachEveryStateOfTheComponent() {
        List<String> all = new ArrayList<>();
        current.values().forEach(all::addAll);
        for (String state : List.of("exp=true", "exp=false", "menu=shown", "menu=none", "~err=shown:", "inv=true", "scrolled=yes", "disabled=true", "popover=open", "popover=closed",
                "mo=shown", "mo=hidden", "dr=shown", "dr=hidden", "up=shown", "status=Apricot selected", "status=Selection cleared", "chk=Banana", "invalids=1", "invalids=2", "clear=shown", "clear=-",
                "ph=muted", "ph=normal", "native=0")) {
            boolean seen = state.startsWith("~") ? all.stream().anyMatch(s -> s.contains(state.substring(1))) : all.stream().anyMatch(s -> List.of(s.split(";")).contains(state));
            assertTrue(seen, "a snapshot with " + state + " was seen");
        }
        assertTrue(all.stream().map(s -> tokenOf(s, "focus")).distinct().count() >= 6, "focus moved across several elements");
        assertTrue(all.stream().map(s -> tokenOf(s, "look")).distinct().count() >= 2, "the menu was seen both closed and open");
        assertTrue(all.stream().allMatch(s -> tokenOf(s, "errs").equals("0")), "the page threw no error");
        assertTrue(all.stream().allMatch(s -> tokenOf(s, "a11y").equals("ok")), "the ARIA wiring is whole after every step");
        assertEquals(SCENARIOS, scenarios.size());
    }

    private static final int SCENARIOS = 44;
}
