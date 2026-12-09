package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * NEGATIVE CONTROLS: deliberately broken variants of popover.js, each run in a real browser against the checks of {@link PopoverPressBehaviourTest} that target its fault, and
 * each of which must FAIL them (be "killed") FOR THE INTENDED REASON: a failure naming the check aimed at the fault, and what that check saw. The variants are the real script
 * with one exact text replacement each (applied exactly once, or the suite fails), served as a script set over Ashlar's real scripts. The unbroken script, served the same
 * way, must pass the same checks: that is what makes each kill a property of the mutation and not of the harness.
 *
 * <ul>
 *   <li>PP1: a press inside the Popover is not held (the defect itself).</li>
 *   <li>PP2: it is held by the {@code pointerdown} instead of the {@code mousedown}. A mouse press is still held (the flag is raised and the focus moves in the same task as
 *       the {@code mousedown}, and the {@code pointerdown} of a mouse is just before it), but a touch tap is not: the browser moves focus on the {@code mousedown} it makes
 *       after the touch has ended, by when the flag raised by the {@code pointerdown} has been cleared. Only the touch scenarios catch it.</li>
 *   <li>PP3: the hold is never cleared, so a script or a Tab moving focus out later is still read as part of the press.</li>
 *   <li>PP4: the {@code mousedown} is prevented, so that focus does not move at all (the Dropdown Menu's way): the Popover stays open, but text can no longer be selected and a
 *       control inside no longer takes focus from a press.</li>
 *   <li>PP5: focus moving out never closes the Popover (the opposite fault: the correction swallowing the rule). PP8: focus moving to an ancestor of the Popover counts as not
 *       leaving, the blanket rule that was considered and rejected; it also holds a press, which is why only the checks of a script moving focus to the dialog catch it.</li>
 *   <li>PP9: focus going nowhere (a script blurring the focused control) counts as leaving: the {@code movingTo &&} guard that was there before the correction. A press on plain
 *       text also sends focus nowhere on a plain page, but the correction's hold now returns first, so no press scenario can tell this guard from its absence: the checks of
 *       a script blurring the control (K8, K9), run long after any press, are what pin it, and PP1 (no hold) must still pass them.</li>
 *   <li>PP6: the hold is cleared only after 1.5 seconds, not by the next task (the checks move focus out a fraction of a second after the press). PP7: the listener is not in the capture phase, so text whose own handler stops the {@code mousedown}
 *       is not held.</li>
 * </ul>
 *
 * <p>Each mutant also names the checks that must still PASS under it ({@code mustPass}): the ones that show the fault is the one named and not a broken variant failing
 * everything. Not a control, because it would be equivalent: raising the flag for a press anywhere on the page, not only inside the Popover. A press outside is followed by
 * the document's own click handler, which closes the Popover whatever the focus did.
 */
class PopoverPressMutationTest {

    record Mutant(String id, String what, String find, String replace, List<String> scenarios, List<String> mustPass) {
    }

    private static final String MOUSEDOWN = "root.addEventListener(\"mousedown\", () => {";

    static final List<Mutant> MUTANTS = List.of(
            new Mutant("PP1", "a press inside the popover is not held", "if (pressedInside) {", "if (false) {",
                    List.of("B1:", "C1:", "F1:", "F2:", "D1:", "E1:", "H3:", "M1:"), List.of("A1:", "J1:", "K5:", "K8:", "K9:")),
            new Mutant("PP2", "the press is held from the pointerdown, not the mousedown", MOUSEDOWN, "root.addEventListener(\"pointerdown\", () => {",
                    List.of("M1:", "M2:"), List.of("B1:", "C1:", "A1:")),
            new Mutant("PP3", "the hold is never cleared", "        }, 0);", "        }, 1000000000);",
                    List.of("J7:", "K5:", "K6:", "K7:"), List.of("B1:", "A1:")),
            new Mutant("PP4", "the mousedown is prevented", MOUSEDOWN, "root.addEventListener(\"mousedown\", (event) => {\n        event.preventDefault();",
                    List.of("A3:", "A4:", "G1:", "G2:", "F3:"), List.of("I2:", "I3:")),
            new Mutant("PP5", "focus moving out never closes the popover", "if (opened && movingTo && !root.contains(movingTo)) {", "if (false) {",
                    List.of("J1:", "J2:", "J3:", "J4:", "K1:", "K2:"), List.of("B1:", "C1:", "A1:")),
            new Mutant("PP6", "the hold is cleared after 1.5 seconds, not by the next task", "        }, 0);", "        }, 1500);",
                    List.of("K5:", "K6:", "K7:", "J7:"), List.of("B1:", "C1:", "A1:")),
            new Mutant("PP7", "the press is not seen in the capture phase", "    }, true);\n\n    root.addEventListener(\"focusout\"", "    }, false);\n\n    root.addEventListener(\"focusout\"",
                    List.of("F4:"), List.of("B1:", "C1:", "F1:")),
            new Mutant("PP8", "focus moving to an ancestor of the popover counts as not leaving", "if (opened && movingTo && !root.contains(movingTo)) {",
                    "if (opened && movingTo && !root.contains(movingTo) && !movingTo.contains(root)) {", List.of("K3:", "K4:", "K7:"), List.of("B1:", "C1:", "J1:", "J2:")),
            new Mutant("PP9", "focus going nowhere counts as leaving (the guard on a missing destination is dropped)", "if (opened && movingTo && !root.contains(movingTo)) {",
                    "if (opened && !root.contains(movingTo)) {", List.of("K8:", "K9:"), List.of("B1:", "C1:", "A1:", "J1:", "J2:", "K1:")));

    /** The scenario code, then what a failure of it must say (the check, the field, what was expected and what was seen). */
    record Reason(String code, String tail) {
    }

    private static Reason reason(String code, String tail) {
        return new Reason(code, tail);
    }

    static final Map<String, List<Reason>> REASONS = Map.ofEntries(
            Map.entry("PP1", List.of(reason("B1:", " pop:md-t: expected open, was closed"), reason("C1:", " pop:dr-t: expected open, was closed"),
                    reason("F1:", " pop:md-t: expected open, was closed"), reason("D1:", " pop:nt-t: expected open, was closed"), reason("E1:", " pop:st-t: expected open, was closed"),
                    reason("H3:", " pop:md-t: expected open, was closed"), reason("M1:", " pop:md-t: expected open, was closed"))),
            Map.entry("PP2", List.of(reason("M1:", " pop:md-t: expected open, was closed"), reason("M2:", " pop:dr-t: expected open, was closed"))),
            Map.entry("PP3", List.of(reason("K5:", " pop:pg-t: expected closed, was open"), reason("K6:", " pop:md-t: expected closed, was open"),
                    reason("K7:", " pop:md-t: expected closed, was open"), reason("J7:", " pop:md-t: expected closed, was open"))),
            Map.entry("PP4", List.of(reason("A4:", " sel: expected 18, was 0"), reason("G1:", " sel: expected 18, was 0"), reason("G2:", " sel: expected 18, was 0"),
                    reason("A3:", " active: expected pg-btn"), reason("F3:", " active: expected md-btn"))),
            Map.entry("PP5", List.of(reason("J1:", " pop:pg-t: expected closed, was open"), reason("J2:", " pop:md-t: expected closed, was open"),
                    reason("J3:", " pop:dr-t: expected closed, was open"), reason("J4:", " pop:pg-t: expected closed, was open"), reason("K1:", " pop:pg-t: expected closed, was open"),
                    reason("K2:", " pop:md-t: expected closed, was open"))),
            Map.entry("PP6", List.of(reason("K5:", " pop:pg-t: expected closed, was open"), reason("K6:", " pop:md-t: expected closed, was open"),
                    reason("K7:", " pop:md-t: expected closed, was open"), reason("J7:", " pop:md-t: expected closed, was open"))),
            Map.entry("PP7", List.of(reason("F4:", " pop:md-t: expected open, was closed"))),
            Map.entry("PP8", List.of(reason("K3:", " pop:md-t: expected closed, was open"), reason("K4:", " pop:dr-t: expected closed, was open"),
                    reason("K7:", " pop:md-t: expected closed, was open"))),
            Map.entry("PP9", List.of(reason("K8:", " pop:pg-t: expected open, was closed"), reason("K9:", " pop:md-t: expected open, was closed"))));

    private static String real;
    private static final Map<String, List<String>> KILLS = new LinkedHashMap<>();
    private static final List<String> CONTROL = new ArrayList<>();

    private static String mutate(Mutant m) {
        int first = real.indexOf(m.find());
        if (first < 0 || real.indexOf(m.find(), first + 1) >= 0) {
            throw new IllegalStateException(m.id() + ": the text to replace must occur exactly once in popover.js: " + m.find());
        }
        return real.replace(m.find(), m.replace());
    }

    private static List<PopoverPressScenarios.Scenario> all() {
        List<PopoverPressScenarios.Scenario> all = new ArrayList<>(PopoverPressScenarios.SHARED);
        all.addAll(PopoverPressScenarios.FIXED);
        return all;
    }

    /** The chosen scenarios: each code must start exactly one scenario of the shared and corrected lists together. */
    private static List<PopoverPressScenarios.Scenario> scenarios(List<String> codes) {
        List<PopoverPressScenarios.Scenario> chosen = new ArrayList<>();
        for (String code : codes) {
            List<PopoverPressScenarios.Scenario> found = all().stream().filter(s -> s.name().startsWith(code)).toList();
            if (found.size() != 1) {
                throw new IllegalStateException("exactly one scenario must start with '" + code + "', found " + found.size());
            }
            chosen.add(found.get(0));
        }
        return chosen;
    }

    private static List<String> checks(DevToolsSession cdp, CascadeFixtureServer server, String base, String where, List<String> codes) throws Exception {
        return PopoverPressScenarios.check(cdp, server.registerRaw(PopoverPressScenarios.page(false, base)), where, scenarios(codes));
    }

    @BeforeAll
    static void run() throws Exception {
        real = OverlayBrowser.script("/META-INF/resources/ashlar/js/popover.js");
        List<String> everything = MUTANTS.stream().flatMap(m -> java.util.stream.Stream.concat(m.scenarios().stream(), m.mustPass().stream())).distinct().toList();
        ParitySession session = ParitySession.open("popover-press-mutation");
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir());
             DevToolsSession cdp = new DevToolsSession(session.chrome().executable())) {
            OverlayBrowser.viewport(cdp, 900, 700);
            String control = server.registerScriptsOverAshlar(Map.of("popover.js", real));
            CONTROL.addAll(checks(cdp, server, control, "control", everything));
            for (Mutant m : MUTANTS) {
                String base = server.registerScriptsOverAshlar(Map.of("popover.js", mutate(m)));
                List<String> codes = new ArrayList<>(m.scenarios());
                m.mustPass().stream().filter(c -> !codes.contains(c)).forEach(codes::add);
                KILLS.put(m.id(), checks(cdp, server, base, m.id(), codes));
            }
        }
        KILLS.forEach((id, failures) -> {
            System.out.println("POPOVER-PRESS-MUTATION " + id + ": " + (failures.isEmpty() ? "SURVIVED" : "killed by " + failures.size() + " check(s)"));
            failures.forEach(f -> System.out.println("POPOVER-PRESS-MUTATION   " + id + " | " + (f.length() > 300 ? f.substring(0, 300) + "..." : f)));
        });
    }

    private static boolean names(String failure, String code) {
        return failure.contains(" | " + code);
    }

    @Test
    void everyNegativeControlFailsForItsIntendedReason() {
        assertEquals(Set.copyOf(MUTANTS.stream().map(Mutant::id).toList()), REASONS.keySet(), "a reason for every mutant, and no other");
        List<String> wrong = new ArrayList<>();
        for (Mutant m : MUTANTS) {
            for (Reason reason : REASONS.get(m.id())) {
                if (KILLS.get(m.id()).stream().noneMatch(f -> names(f, reason.code()) && f.contains(reason.tail()))) {
                    wrong.add(m.id() + " was not caught by the check aimed at it (" + reason.code() + reason.tail() + "); its failures: " + KILLS.get(m.id()));
                }
            }
        }
        assertEquals(List.of(), wrong);
    }

    @Test
    void everyNegativeControlFailsOnlyWhereItsFaultIs() {
        List<String> wrong = new ArrayList<>();
        for (Mutant m : MUTANTS) {
            for (String code : m.mustPass()) {
                if (!m.scenarios().contains(code) && KILLS.get(m.id()).stream().anyMatch(f -> names(f, code))) {
                    wrong.add(m.id() + " fails " + code + ", which does not depend on its fault: " + KILLS.get(m.id()));
                }
            }
        }
        assertEquals(List.of(), wrong);
    }

    @Test
    void everyMutationAppliesToExactlyOnePlaceInTheRealScript() {
        for (Mutant m : MUTANTS) {
            assertFalse(mutate(m).equals(real), m.id() + " changes the script");
        }
    }

    @Test
    void theUnbrokenScriptServedTheSameWayPassesEveryCheckTheMutantsAreRunAgainst() {
        assertEquals(List.of(), CONTROL);
    }

    @Test
    void everyNegativeControlIsKilled() {
        List<String> survivors = KILLS.entrySet().stream().filter(e -> e.getValue().isEmpty()).map(Map.Entry::getKey).toList();
        assertEquals(List.of(), survivors, "mutants that no check caught");
        assertEquals(MUTANTS.size(), KILLS.size());
        assertTrue(MUTANTS.stream().allMatch(m -> !m.scenarios().isEmpty()), "every mutant has checks aimed at its fault");
        // The four faults the correction is specified against, each with a control of its own.
        assertTrue(Set.of("PP1", "PP2", "PP3", "PP4").stream().allMatch(id -> MUTANTS.stream().anyMatch(m -> m.id().equals(id))));
    }
}
