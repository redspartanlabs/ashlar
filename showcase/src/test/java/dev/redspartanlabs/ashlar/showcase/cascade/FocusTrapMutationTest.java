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
 * NEGATIVE CONTROLS for the Tab trap: each mutant breaks ONE rule of the corrected overlay.js, modal.js or drawer.js (one replacement, at a place that occurs exactly once),
 * is served the same way as the real scripts (the other two are Ashlar's own), and must fail the scenarios aimed at that rule FOR THE REASON NAMED in {@link #REASONS}: a
 * check on where focus actually is. The unbroken scripts, served the same way, must pass the same checks: that is what makes each kill a property of the mutation and not
 * of the harness.
 *
 * <p>What a Tab may land on: F1 a tabindex of -1 counts (S6, the defect itself); F2 a disabled control counts (a disabled fieldset); F3 an inert subtree counts; F4 an
 * aria-hidden control counts; F5 visibility: hidden counts; F6 a control with no boxes counts (display: none). Where focus goes: F7 an element inside that is not a target
 * is left to the browser (a Dropdown Menu entry, the surface); F8 the naive first-or-last rule for such an element instead of the nearest target in document order; F9
 * Shift+Tab from the first target wraps to the wrong end; F10 with a single target, it is not wrapped onto itself. Who has the trap: F11 the Drawer bypasses the shared
 * helper and keeps its pre-correction trap; F12 the Modal ignores focus left outside it again (S6d). With nothing to focus: F13 focus left outside is not brought to the
 * surface; F14 Tab is not stopped at all.
 */
class FocusTrapMutationTest {

    record Mutant(String id, String what, String file, String find, String replace, List<String> scenarios) {
    }

    private static final String NON_LISTED = """
                } else if (event.shiftKey) {
                    target = previousTarget(targets, active) || last;
                } else {
                    target = nextTarget(targets, active) || first;
                }
            """;

    // The Drawer's trap exactly as it was before the correction (its own selector and rendered filter), inlined in place of the shared helper.
    private static final String DRAWER_OWN_TRAP = "const own = Array.from(panel.querySelectorAll('a[href], button:not([disabled]), input:not([disabled]), select:not([disabled]), "
            + "textarea:not([disabled]), [tabindex]:not([tabindex=\"-1\"])')).filter((el) => el.getClientRects().length > 0);"
            + " if (own.length === 0) { event.preventDefault(); return; }"
            + " if (event.shiftKey && document.activeElement === own[0]) { event.preventDefault(); own[own.length - 1].focus(); }"
            + " else if (!event.shiftKey && document.activeElement === own[own.length - 1]) { event.preventDefault(); own[0].focus(); }"
            + " else if (!panel.contains(document.activeElement)) { event.preventDefault(); own[0].focus(); }";

    static final List<Mutant> MUTANTS = List.of(
            new Mutant("F1", "a tabindex of -1 counts", "overlay", "element.tabIndex < 0 || ", "",
                    // Not a real Select: its hidden select is aria-hidden as well as tabindex="-1", so the aria-hidden rule alone keeps it out. The unselected tab is not.
                    List.of("Modal: Tab from the last control wraps past a trailing tabindex=-1 link", "Drawer: Tab from the last control wraps past a trailing tabindex=-1 link",
                            "Modal: a real tab list last")),
            new Mutant("F2", "a disabled control counts", "overlay", "element.matches(\":disabled\") || ", "",
                    List.of("Modal: a trailing button in a disabled fieldset", "Drawer: a trailing button in a disabled fieldset")),
            new Mutant("F3", "an inert subtree counts", "overlay", "element.closest('[inert], [aria-hidden=\"true\"]')", "element.closest('[aria-hidden=\"true\"]')",
                    List.of("Modal: a trailing button in an inert subtree", "Drawer: a trailing button in an inert subtree")),
            new Mutant("F4", "an aria-hidden control counts", "overlay", "element.closest('[inert], [aria-hidden=\"true\"]')", "element.closest('[inert]')",
                    List.of("Modal: a trailing aria-hidden button", "Drawer: a trailing aria-hidden button")),
            new Mutant("F5", "visibility: hidden counts", "overlay", " && getComputedStyle(element).visibility === \"visible\"", "",
                    List.of("Modal: a trailing button with visibility:hidden", "Drawer: a trailing button with visibility:hidden")),
            new Mutant("F6", "a control with no boxes counts", "overlay", "element.getClientRects().length > 0 && ", "",
                    List.of("Modal: a trailing control with display:none", "Drawer: a trailing control under a hidden ancestor")),
            new Mutant("F7", "an element inside that is not a target is left to the browser", "overlay", NON_LISTED, "    }\n",
                    List.of("Modal: an open Dropdown Menu last: Tab from one of its entries", "Drawer: Shift+Tab from the surface itself")),
            new Mutant("F8", "an element inside that is not a target goes to the first or the last target", "overlay", NON_LISTED,
                    NON_LISTED.replace("previousTarget(targets, active) || last", "last").replace("nextTarget(targets, active) || first", "first"),
                    List.of("Modal: Tab from an entry of an open Dropdown Menu in the middle", "Drawer: Shift+Tab from an entry of an open Dropdown Menu in the middle")),
            new Mutant("F9", "Shift+Tab from the first target wraps to the wrong end", "overlay", "if (event.shiftKey && active === first) {\n            target = last;",
                    "if (event.shiftKey && active === first) {\n            target = first;", List.of("Modal: the close button takes focus", "Drawer: the close button takes focus")),
            new Mutant("F10", "a single target is not wrapped onto itself", "overlay", "const last = targets[targets.length - 1];",
                    "const last = targets.length > 1 ? targets[targets.length - 1] : null;", List.of("Modal: with one control and no close button", "Drawer: with its close button alone")),
            new Mutant("F11", "the Drawer bypasses the shared helper and keeps its own trap", "drawer", "trapTab(event, panel);", DRAWER_OWN_TRAP,
                    List.of("Drawer: Tab from the last control wraps past a trailing tabindex=-1 link", "Drawer: a real Select last")),
            new Mutant("F12", "the Modal ignores focus left outside it", "modal", "trapTab(event, dialog);",
                    "if (dialog.contains(document.activeElement)) { trapTab(event, dialog); }",
                    List.of("Modal: focus left outside is brought back to the first control by Tab", "Modal: after a click on a backdrop that does not close it, Shift+Tab")),
            new Mutant("F13", "with nothing to focus, focus left outside is not brought to the surface", "overlay",
                    "        if (!container.contains(active)) {\n            container.focus();\n        }\n", "", List.of("Modal: with nothing to focus, focus left outside")),
            new Mutant("F14", "with nothing to focus, Tab is not stopped", "overlay", "    if (targets.length === 0) {\n        event.preventDefault();",
                    "    if (targets.length === 0) {", List.of("Modal: with nothing to focus, the surface holds focus")));

    /** What each mutant must be caught FOR: for each entry, text that at least one of its failures contains, naming a check on where focus is. Every entry must be met. */
    static final Map<String, List<String>> REASONS = Map.ofEntries(
            Map.entry("F1", List.of("Modal: Tab from the last control wraps past a trailing tabindex=-1 link, and Shift+Tab from the first never lands on it | step 2 (key:Tab) active: expected m-trail-link:close",
                    "Modal: a real tab list last: Tab from its selected tab wraps, Shift+Tab never lands on the unselected one | step 2 (key:Tab) active: expected m-tabs:close")),
            Map.entry("F2", List.of("Modal: a trailing button in a disabled fieldset is not a Tab stop | step 2 (key:Tab) active: expected m-fieldset:close",
                    "Drawer: a trailing button in a disabled fieldset is not a Tab stop | step 2 (key:Tab) active: expected d-fieldset:close")),
            Map.entry("F3", List.of("Modal: a trailing button in an inert subtree is not a Tab stop | step 2 (key:Tab) active: expected m-inert:close")),
            Map.entry("F4", List.of("Drawer: a trailing aria-hidden button is never where Tab or Shift+Tab lands | step 2 (key:Tab) active: expected d-aria-hidden:close")),
            Map.entry("F5", List.of("Modal: a trailing button with visibility:hidden is not a Tab stop | step 2 (key:Tab) active: expected m-invisible:close")),
            Map.entry("F6", List.of("Modal: a trailing control with display:none is not a Tab stop | step 2 (key:Tab) active: expected m-display-none:close",
                    "Drawer: a trailing control under a hidden ancestor is not a Tab stop | step 2 (key:Tab) active: expected d-hidden-ancestor:close")),
            Map.entry("F7", List.of("Modal: an open Dropdown Menu last: Tab from one of its entries closes the menu and wraps | step 4 (key:Tab) active: expected m-menu:close",
                    "Drawer: Shift+Tab from the surface itself (text was clicked) goes to its last control | step 2 (key:Shift+Tab) active: expected d-surface-b")),
            Map.entry("F8", List.of("Modal: Tab from an entry of an open Dropdown Menu in the middle goes on to the next control and closes the menu | step 4 (key:Tab) active: expected m-menu-middle-b",
                    "Drawer: Shift+Tab from an entry of an open Dropdown Menu in the middle goes back to its trigger and closes the menu | step 4 (key:Shift+Tab) active: expected d-menu-middle:menu-trigger")),
            Map.entry("F9", List.of("Modal: the close button takes focus, Tab wraps from the last control to it and Shift+Tab back | step 3 (key:Shift+Tab) active: expected m-base-b",
                    "Drawer: the close button takes focus, Tab wraps from the last control to it and Shift+Tab back | step 3 (key:Shift+Tab) active: expected d-base-b")),
            Map.entry("F10", List.of("Modal: with one control and no close button, Tab and Shift+Tab stay on it | step 1 (key:Tab) active: expected m-one-only",
                    "Drawer: with its close button alone, Tab and Shift+Tab stay on it | step 1 (key:Tab) active: expected d-zero:close")),
            Map.entry("F11", List.of("Drawer: Tab from the last control wraps past a trailing tabindex=-1 link, and Shift+Tab from the first never lands on it | step 2 (key:Tab) active: expected d-trail-link:close",
                    "Drawer: a real Select last: Tab from its button wraps, Shift+Tab never lands on its hidden select | step 4 (key:Shift+Tab) active: expected d-select-sel-trigger")),
            Map.entry("F12", List.of("Modal: focus left outside is brought back to the first control by Tab | step 2 (key:Tab) active: expected m-base:close",
                    "Modal: after a click on a backdrop that does not close it, Shift+Tab brings focus back to the first control | step 3 (key:Shift+Tab) active: expected m-backdrop:close")),
            Map.entry("F13", List.of("Modal: with nothing to focus, focus left outside goes to the surface on Tab | step 2 (key:Tab) active: expected m-zero:surface")),
            Map.entry("F14", List.of("Modal: with nothing to focus, the surface holds focus through Tab and Shift+Tab | step 1 (key:Tab) active: expected m-zero:surface")));

    private static final Map<String, String> REAL = new LinkedHashMap<>();
    private static final Map<String, List<String>> KILLS = new LinkedHashMap<>();
    private static final List<String> CONTROL = new ArrayList<>();

    private static String mutate(Mutant m) {
        String real = REAL.get(m.file());
        int first = real.indexOf(m.find());
        if (first < 0 || real.indexOf(m.find(), first + 1) >= 0) {
            throw new IllegalStateException(m.id() + ": the text to replace must occur exactly once in " + m.file() + ".js: " + m.find());
        }
        return real.replace(m.find(), m.replace());
    }

    private static List<OverlayScenarios.Scenario> scenarios(List<String> prefixes) {
        List<OverlayScenarios.Scenario> all = new ArrayList<>(FocusTrapScenarios.SHARED);
        all.addAll(FocusTrapScenarios.FIXED);
        List<OverlayScenarios.Scenario> chosen = new ArrayList<>();
        for (String prefix : prefixes) {
            List<OverlayScenarios.Scenario> found = all.stream().filter(s -> s.name().startsWith(prefix)).toList();
            if (found.size() != 1) {
                throw new IllegalStateException("exactly one scenario must start with '" + prefix + "', found " + found.size());
            }
            chosen.add(found.get(0));
        }
        return chosen;
    }

    @BeforeAll
    static void run() throws Exception {
        for (String name : List.of("overlay", "modal", "drawer")) {
            REAL.put(name, OverlayBrowser.script("/META-INF/resources/ashlar/js/" + name + ".js"));
        }
        List<String> allPrefixes = MUTANTS.stream().flatMap(m -> m.scenarios().stream()).distinct().toList();
        ParitySession session = ParitySession.open("focus-trap-mutation");
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir());
             DevToolsSession cdp = new DevToolsSession(session.chrome().executable())) {
            OverlayBrowser.viewport(cdp, 1000, 800);
            String control = server.registerScriptsOverAshlar(Map.of("overlay.js", REAL.get("overlay"), "modal.js", REAL.get("modal"), "drawer.js", REAL.get("drawer")));
            CONTROL.addAll(FocusTrapScenarios.check(cdp, server.registerRaw(FocusTrapBrowser.scenarioPage(control)), "control", scenarios(allPrefixes), true));
            for (Mutant m : MUTANTS) {
                String base = server.registerScriptsOverAshlar(Map.of(m.file() + ".js", mutate(m)));
                KILLS.put(m.id(), FocusTrapScenarios.check(cdp, server.registerRaw(FocusTrapBrowser.scenarioPage(base)), m.id(), scenarios(m.scenarios()), true));
            }
        }
        KILLS.forEach((id, failures) -> {
            System.out.println("FOCUS-TRAP-MUTATION " + id + ": " + (failures.isEmpty() ? "SURVIVED" : "killed by " + failures.size() + " check(s)"));
            failures.forEach(f -> System.out.println("FOCUS-TRAP-MUTATION   " + id + " | " + (f.length() > 300 ? f.substring(0, 300) + "..." : f)));
        });
    }

    @Test
    void everyNegativeControlFailsForItsIntendedReason() {
        assertEquals(Set.copyOf(MUTANTS.stream().map(Mutant::id).toList()), REASONS.keySet(), "a reason for every mutant, and no other");
        List<String> wrong = new ArrayList<>();
        for (Mutant m : MUTANTS) {
            for (String reason : REASONS.get(m.id())) {
                if (KILLS.get(m.id()).stream().noneMatch(f -> f.contains(reason))) {
                    wrong.add(m.id() + " was not caught by the check aimed at it (" + reason + "); its failures: " + KILLS.get(m.id()));
                }
            }
        }
        assertEquals(List.of(), wrong);
    }

    @Test
    void everyMutationChangesExactlyOnePlaceInTheRealScript() {
        for (Mutant m : MUTANTS) {
            assertFalse(mutate(m).equals(REAL.get(m.file())), m.id() + " changes the script");
        }
    }

    @Test
    void theUnbrokenScriptsServedTheSameWayPassEveryCheckTheMutantsAreRunAgainst() {
        assertEquals(List.of(), CONTROL);
    }

    @Test
    void everyNegativeControlIsKilled() {
        List<String> survivors = KILLS.entrySet().stream().filter(e -> e.getValue().isEmpty()).map(Map.Entry::getKey).toList();
        assertEquals(List.of(), survivors, "mutants that no check caught");
        assertEquals(MUTANTS.size(), KILLS.size());
        assertTrue(MUTANTS.stream().allMatch(m -> !m.scenarios().isEmpty()), "every mutant has checks aimed at its fault");
    }
}
