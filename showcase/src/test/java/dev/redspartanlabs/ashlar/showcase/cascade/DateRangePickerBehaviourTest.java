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
 * Behavior parity: every scenario of {@link DateRangePickerScenarios} run, with the same trusted input, on the frozen legacy rendering (the frozen script on the frozen markup) and on the
 * real template with the real script. Every expectation must hold in both, and every snapshot, after every step, must be equal: the same ranges, the same limits, the same errors, the same
 * focus, the same events. The legacy limitations recorded by the {@code legacy-limitation-*} scenarios are reproduced, not corrected.
 */
class DateRangePickerBehaviourTest {

    private static Map<String, List<String>> legacy;
    private static Map<String, List<String>> current;

    @BeforeAll
    static void run() throws Exception {
        ParitySession session = ParitySession.open("date-range-picker-behaviour");
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            legacy = DateRangePickerBrowser.runAll(session, server, true, DateRangePickerScenarios.all());
            current = DateRangePickerBrowser.runAll(session, server, false, DateRangePickerScenarios.all());
        }
    }

    @Test
    void bothRenderingsMeetEveryExpectation() {
        List<String> problems = new ArrayList<>();
        for (DatePickerScenarios.Scenario scenario : DateRangePickerScenarios.all()) {
            problems.addAll(DatePickerScenarios.unmet("legacy", scenario, legacy.get(scenario.name())));
            problems.addAll(DatePickerScenarios.unmet("current", scenario, current.get(scenario.name())));
        }
        assertEquals(List.of(), problems);
    }

    @Test
    void everySnapshotAfterEveryStepIsTheSame() {
        Map<String, List<String>> differing = new LinkedHashMap<>();
        for (DatePickerScenarios.Scenario scenario : DateRangePickerScenarios.all()) {
            if (!legacy.get(scenario.name()).equals(current.get(scenario.name()))) {
                differing.put(scenario.name(), current.get(scenario.name()));
            }
        }
        assertTrue(differing.isEmpty(), "the two renderings differ in " + differing.keySet());
    }

    @Test
    void theScenariosAreNotVacuous() {
        assertEquals(DateRangePickerScenarios.all().size(), legacy.size());
        int steps = DateRangePickerScenarios.all().stream().mapToInt(s -> s.steps().size()).sum();
        assertTrue(steps >= 60, "steps: " + steps);
        long limitations = DateRangePickerScenarios.all().stream().filter(s -> s.name().startsWith("legacy-limitation-")).count();
        assertEquals(7, limitations);
    }
}
