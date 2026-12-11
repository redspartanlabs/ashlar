package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Behavior parity of the Combobox: the SAME sequence of trusted browser input (real key events, real typing, real mouse moves, presses and releases, and the real clock) is run against
 * (a) the legacy Tailwind markup with the FROZEN legacy {@code combobox.js} (a verbatim copy of the script as it was before the migration and after the scrollbar-press correction of #52,
 * see {@code combobox-legacy.js}) and (b) the rendering of the real template with the REAL {@code combobox.js} the showcase serves, and the observable result must be identical after
 * every step: whether the list is rendered, which options are, which is highlighted, selected and checked, the hidden select's value, the input's text and caret, the empty row, the error
 * and its ARIA state, the status announcement, which overlay and popover is open, which element has focus, how many {@code change} events the hidden select fired and how many
 * {@code invalid} ones, and how many errors the page threw.
 *
 * <p>EACH RENDERING RUNS IN ITS OWN FRESH BROWSER, one scenario at a time. Beside the equality the steps carry expectations written from what a Combobox is for, not from either rendering's
 * output, so both renderings must meet them: it opens on a click, on focus and on an arrow, typing filters it, Enter and a click choose, a disabled option cannot be chosen, Escape closes only
 * the list (a Modal, Drawer or Popover around it closes on the next one) and discards what was typed, leaving reverts to the last choice, an emptied input clears the value, a required field
 * reports itself natively and the error clears when a choice is made, a press on the list's scroll bar keeps it open, and the ARIA wiring is whole after every step.
 */
class ComboboxBehaviourTest {

    private static Map<String, List<String>> legacy;
    private static Map<String, List<String>> current;
    private static List<ComboboxScenarios.Scenario> scenarios;
    private static final List<String> LEGACY_IMMEDIATE = new ArrayList<>();
    private static final List<String> CURRENT_IMMEDIATE = new ArrayList<>();

    @BeforeAll
    static void run() throws Exception {
        ParitySession session = ParitySession.open("combobox-behaviour");
        scenarios = ComboboxScenarios.everything();
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            legacy = ComboboxScenarios.runAll(session, server, true, scenarios, false);
            current = ComboboxScenarios.runAll(session, server, false, scenarios, false);
            immediatePresses(session, server, true, LEGACY_IMMEDIATE);
            immediatePresses(session, server, false, CURRENT_IMMEDIATE);
        }
    }

    /**
     * A press on an option released at once: the one path whose {@code change} count is not deterministic (the focusout timer may or may not run before the click, see
     * {@link ComboboxBrowser#pressOption}). Twelve of them in one browser, each in a fresh page; what is recorded is everything but the count, and the count.
     */
    private static void immediatePresses(ParitySession session, CascadeFixtureServer server, boolean legacyRendering, List<String> into) throws Exception {
        String base = legacyRendering ? server.registerScriptsOverAshlar(Map.of("combobox.js", ComboboxBrowser.resource("/parity/combobox/combobox-legacy.js"))) : server.ashlarScript("");
        String url = server.registerRaw(ComboboxBrowser.page(legacyRendering, "basic", "page", false, false, base));
        try (DevToolsSession cdp = new DevToolsSession(session.chrome().executable())) {
            OverlayBrowser.viewport(cdp, 1000, 1100);
            for (int i = 0; i < 12; i++) {
                cdp.navigate(url);
                OverlayBrowser.ready(cdp);
                ComboboxBrowser.perform(cdp, "leave");
                ComboboxBrowser.perform(cdp, "click|#c1-input");
                ComboboxScenarios.settled(cdp);
                ComboboxBrowser.perform(cdp, "iclick|[data-combobox-option]:nth-of-type(2)");
                into.add(ComboboxScenarios.settled(cdp));
            }
        }
    }

    @Test
    void afterEveryStepOfEveryScenarioTheObservableBehaviorIsIdenticalInTheLegacyAndTheCurrentRendering() {
        List<String> differences = new ArrayList<>();
        int steps = 0;
        for (ComboboxScenarios.Scenario scenario : scenarios) {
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
        assertEquals(230, steps, "steps compared");
        assertTrue(differences.isEmpty(), differences.size() + " of " + steps + " steps differ:\n" + String.join("\n", differences));
    }

    @Test
    void bothRenderingsMeetEveryExpectationWrittenFromWhatAComboboxIsFor() {
        List<String> problems = new ArrayList<>();
        for (ComboboxScenarios.Scenario scenario : scenarios) {
            problems.addAll(ComboboxScenarios.unmet("legacy", scenario, legacy.get(scenario.name())));
            problems.addAll(ComboboxScenarios.unmet("current", scenario, current.get(scenario.name())));
        }
        assertEquals(List.of(), problems);
    }

    @Test
    void anImmediatePressOnAnOptionAlwaysChoosesItAndCountsOneOrTwoChangesInBothRenderings() {
        for (List<String> runs : List.of(LEGACY_IMMEDIATE, CURRENT_IMMEDIATE)) {
            assertEquals(12, runs.size());
            Set<String> outcomes = new LinkedHashSet<>();
            for (String snapshot : runs) {
                String changes = tokenOf(snapshot, "changes");
                assertTrue(changes.equals("1") || changes.equals("2"), "the change count of an immediate press is 1 or 2, not " + changes + ": " + snapshot);
                outcomes.add(snapshot.replace("changes=" + changes, "changes=N"));
            }
            assertEquals(1, outcomes.size(), "every immediate press ends in the same state, whatever its change count: " + outcomes);
            String outcome = outcomes.iterator().next();
            assertTrue(outcome.contains("sel=Apricot") && outcome.contains("val=apricot") && outcome.contains("text=Apricot") && outcome.contains("exp=false") && outcome.contains("list=none")
                    && outcome.contains("focus=c1-input"), outcome);
        }
        assertEquals(LEGACY_IMMEDIATE.get(0).replaceAll("changes=\\d", "changes=N"), CURRENT_IMMEDIATE.get(0).replaceAll("changes=\\d", "changes=N"));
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
        for (String state : List.of("exp=true", "exp=false", "list=shown", "list=none", "empty=shown", "~err=shown:", "inv=true", "scrolled=yes", "disabled=true", "popover=open", "popover=closed",
                "mo=shown", "mo=hidden", "dr=shown", "dr=hidden", "up=shown", "status=Apricot selected", "chk=Banana", "invalids=1", "native=1")) {
            boolean seen = state.startsWith("~") ? all.stream().anyMatch(s -> s.contains(state.substring(1))) : all.stream().anyMatch(s -> List.of(s.split(";")).contains(state));
            assertTrue(seen, "a snapshot with " + state + " was seen");
        }
        assertTrue(all.stream().map(s -> tokenOf(s, "focus")).distinct().count() >= 6, "focus moved across several elements");
        assertTrue(all.stream().map(s -> tokenOf(s, "look")).distinct().count() >= 2, "the list was seen both closed and open");
        assertTrue(all.stream().allMatch(s -> tokenOf(s, "errs").equals("0")), "the page threw no error");
        assertTrue(all.stream().allMatch(s -> tokenOf(s, "a11y").equals("ok")), "the ARIA wiring is whole after every step");
        assertEquals(35, scenarios.size());
    }
}
