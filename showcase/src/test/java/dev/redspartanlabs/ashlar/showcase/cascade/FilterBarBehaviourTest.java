package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The scenarios of {@link FilterBarScenarios} in both renderings, snapshot by snapshot, and the accessibility tree's answer to what the group is called, which is what a screen reader hears of the
 * hidden legend.
 */
class FilterBarBehaviourTest {

    private static final Pattern GROUP = Pattern.compile("\"role\":\\{\"type\":\"role\",\"value\":\"group\"\\}.{0,300}?\"name\":\\{\"type\":\"computedString\",\"value\":\"([^\"]*)\"");

    private static Map<String, List<String>> legacy;
    private static Map<String, List<String>> current;
    private static final Map<Boolean, List<String>> GROUPS = new LinkedHashMap<>();

    @BeforeAll
    static void run() throws Exception {
        ParitySession session = ParitySession.open("filter-bar-behaviour");
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            legacy = FilterBarScenarios.runAll(session, server, true);
            current = FilterBarScenarios.runAll(session, server, false);
            for (boolean legacyRendering : new boolean[] {true, false}) {
                StringBuilder links = new StringBuilder();
                FilterBarBrowser.sheets(legacyRendering).forEach(href -> links.append("<link rel=\"stylesheet\" href=\"").append(href).append("\">"));
                String url = server.registerRaw("<!doctype html><html data-theme=\"light\"><head><meta charset=\"utf-8\">" + links + "</head><body>"
                        + FilterBarBrowser.markup(legacyRendering, "Quick filters", "<button type=\"button\">One</button>")
                        + FilterBarBrowser.markup(legacyRendering, "Date filters", "<button type=\"button\">Two</button>") + "</body></html>");
                try (DevToolsSession cdp = new DevToolsSession(session.chrome().executable())) {
                    FilterBarStates.load(cdp, url, 1000);
                    Matcher m = GROUP.matcher(cdp.call("Accessibility.getFullAXTree", "{}"));
                    List<String> names = new ArrayList<>();
                    while (m.find()) {
                        names.add(m.group(1));
                    }
                    GROUPS.put(legacyRendering, names);
                }
            }
        }
    }

    @Test
    void bothRenderingsMeetEveryExpectation() {
        List<String> problems = new ArrayList<>(FilterBarScenarios.unmet("legacy", legacy));
        problems.addAll(FilterBarScenarios.unmet("current", current));
        assertEquals(List.of(), problems);
    }

    @Test
    void everySnapshotAfterEveryStepIsTheSame() {
        assertEquals(FilterBarScenarios.transcript(legacy), FilterBarScenarios.transcript(current));
    }

    @Test
    void eachBarIsAGroupNamedByItsHiddenLegend() {
        assertEquals(List.of("Quick filters", "Date filters"), GROUPS.get(true));
        assertEquals(List.of("Quick filters", "Date filters"), GROUPS.get(false));
    }

    @Test
    void theScenariosAreNotVacuous() {
        assertEquals(8, FilterBarScenarios.all().size());
        assertEquals(8, legacy.size());
        int steps = FilterBarScenarios.all().stream().mapToInt(s -> s.steps().size()).sum();
        assertTrue(steps >= 30, "steps: " + steps);
    }
}
