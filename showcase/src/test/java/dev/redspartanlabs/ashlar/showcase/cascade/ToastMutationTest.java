package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * NEGATIVE CONTROLS for Toast and Toast Region: deliberately broken variants of {@code toast.js} and of {@code ashlar.css}, each run in a real browser against the checks that target its fault, and
 * each of which must FAIL them (be "killed") FOR THE INTENDED REASON. Every variant is the real file with one exact text replacement (applied exactly once, or the suite fails). The unbroken
 * file, served the same way, must pass the same checks: that is what makes each kill a property of the mutation and not of the harness.
 *
 * <p>SCRIPT variants run the scenarios of {@link ToastScenarios} (S1 timer, S2 hover, S3 focus, S4 close button, S5 Escape, S6 created toast, S7 empty title and message, S8 not dismissible, S9 shown by
 * a button, S10 and S11 swipe past the distance, S12 short slow swipe, S13 fast flick, S14 vertical drag, S15 press on the close button, S16 reduced motion, S17 announcements, S18 announcements at load,
 * S19 late hover) served as a script set over Ashlar's real scripts. Each names the scenarios that must catch it, the fragment of the failure that shows the intended reason, and the scenarios that
 * must still PASS under it (the ones that show the fault is the one named, not a variant failing everything).
 *
 * <p>STYLESHEET variants are the assembled {@code ashlar.css} with one rule of {@code toast.css} broken, inlined in a page with no Tailwind, and compared (in light and in dark) with the scoped
 * legacy rendering exactly as {@link ToastTailwindFreeTest} does; each must produce a difference in the property it breaks, in the state it breaks. The unbroken stylesheet, inlined the same way,
 * must produce none. The motion of the stylesheet (the duration and the transitioned properties) is not here: the parity page switches it off, and {@link ToastMotionTest} measures it.
 *
 * <p>The skins' box-shadow and border rules are not mutated here: leaving one out is caught by {@link ToastParityTest} in the configuration of that skin.
 */
class ToastMutationTest {

    record Mutant(String id, String what, String find, String replace, List<String> scenarios, String seen, List<String> mustPass) {
    }

    private static final List<String> ALL = List.of("S1", "S2", "S3", "S4", "S5", "S6", "S7", "S8", "S9", "S10", "S11", "S12", "S13", "S14", "S15", "S16", "S17", "S18", "S19");

    static final List<Mutant> SCRIPT_MUTANTS = List.of(
            new Mutant("TM1", "an empty title is displayed", "titleElement.hidden = !title;", "titleElement.hidden = false;",
                    List.of("S7"), "missing #2=open/-MX", List.of("S6")),
            new Mutant("TM2", "an empty message is displayed", "messageElement.hidden = !message;", "messageElement.hidden = false;",
                    List.of("S7"), "missing #1=open/T-X", List.of("S6")),
            new Mutant("TM3", "a timed toast never dismisses itself", "timerId = window.setTimeout(dismiss, remaining);", "timerId = window.setTimeout(() => {}, remaining);",
                    List.of("S1", "S6"), "missing timed=hidden/TMX in toasts=persist=open/TMX/400/,timed=open", List.of("S4", "S5")),
            new Mutant("TM4", "hovering does not pause the timer", "isHovered = true;\n        pauseTimer();", "isHovered = true;",
                    List.of("S2", "S19"), "missing long=open/TMX in toasts=long=hidden/TMX", List.of("S1", "S4")),
            new Mutant("TM5", "leaving does not resume the timer", "isHovered = false;\n        startTimer();", "isHovered = false;",
                    List.of("S2", "S19"), "missing long=hidden/ in toasts=long=open/TMX", List.of("S1", "S4")),
            new Mutant("TM6", "a late pause resumes for less than a second", "remaining = Math.max(remaining - (Date.now() - timerStartedAt), MINIMUM_RESUME_MS);",
                    "remaining = Math.max(remaining - (Date.now() - timerStartedAt), 0);", List.of("S19"), "missing mid=open/TMX in toasts=mid=", List.of("S1", "S2")),
            new Mutant("TM7", "focus does not pause the timer", "isFocused = true;\n        pauseTimer();", "isFocused = true;",
                    List.of("S3"), "missing long=open/TMX in toasts=long=hidden/TMX", List.of("S1", "S2")),
            new Mutant("TM8", "Escape does not dismiss", "event.stopPropagation();\n            dismiss();", "event.stopPropagation();",
                    List.of("S5"), "missing persist=closed/ in toasts=persist=open", List.of("S1", "S4")),
            new Mutant("TM9", "a dismiss control does nothing", "if (event.target.closest(\"[data-toast-dismiss]\")) {\n            dismiss();", "if (false) {\n            dismiss();",
                    List.of("S4", "S5"), "missing persist=closed/ in toasts=persist=open", List.of("S1", "S2")),
            new Mutant("TM10", "focus is not moved to the next toast", "target.focus();\n                return;", "return;",
                    List.of("S4"), "missing active=persist2:close;", List.of("S1", "S2")),
            new Mutant("TM11", "a swipe past the distance does not dismiss", "const pastDistance = Math.abs(dx) >= SWIPE_DISTANCE_PX;", "const pastDistance = false;",
                    List.of("S10"), "missing persist=closed/ in toasts=persist=open", List.of("S13", "S1")),
            new Mutant("TM12", "a fast flick does not dismiss", "const flicked = Math.abs(dx) >= SWIPE_MIN_FLICK_DISTANCE_PX && Math.abs(dragVelocity) >= SWIPE_VELOCITY_PX_PER_MS;", "const flicked = false;",
                    List.of("S13"), "missing persist=closed/ in toasts=persist=open", List.of("S10", "S1")),
            new Mutant("TM13", "a vertical drag moves the toast", "if (dragAxis === \"vertical\") {\n            return;\n        }", "",
                    List.of("S14"), "missing persist=open/TMX/400/transition: none; user-select: none;;ann=", List.of("S10", "S1")),
            new Mutant("TM14", "the toast does not follow the pointer", "toast.style.transform = `translateX(${dx}px)`;", "",
                    List.of("S10"), "missing translateX(60px)", List.of("S1", "S4")),
            new Mutant("TM15", "nothing is announced", "announcer.appendChild(line);", "",
                    List.of("S6", "S17"), "missing ann=P[Success: Saved. Your changes were saved.]", List.of("S1", "S4")),
            new Mutant("TM16", "an assertive toast is announced politely", "const politeness = toast.dataset.toastPoliteness === \"assertive\" ? \"assertive\" : \"polite\";", "const politeness = \"polite\";",
                    List.of("S17"), "missing ann=P[Success: Saved. Your changes were saved.]A[Error: Failed. It broke.]", List.of("S1", "S4")),
            new Mutant("TM17", "a created toast is hidden but never removed", "toast.remove();", "toast.dataset.toastState = \"hidden\";",
                    List.of("S6"), "missing toasts=; in toasts=#1=hidden", List.of("S1", "S4")),
            new Mutant("TM18", "a shown toast keeps its place in the stack", "toast.parentElement?.appendChild(toast);", "",
                    List.of("S9"), "missing /,latent=open/TMX/ in toasts=latent=", List.of("S1", "S4")),
            new Mutant("TM19", "reduced motion is ignored when a toast goes", "if (prefersReducedMotion()) {\n        callback();\n        return;\n    }", "if (false) {\n        callback();\n        return;\n    }",
                    List.of("S16"), "missing persist=hidden/ in toasts=persist=closed", List.of("S1", "S4")),
            new Mutant("TM20", "a toast that is not dismissible keeps its close button", "closeButton.remove();", "",
                    List.of("S8"), "missing #1=open/TM- in toasts=#1=open/TMX", List.of("S1", "S4")),
            new Mutant("TM21", "a press on the close button starts a drag", "if (state() !== \"open\" || event.target.closest(\"button, a[href]\")) {", "if (state() !== \"open\") {",
                    List.of("S15", "S4"), "missing persist=open/TMX in toasts=persist=closed", List.of("S1", "S2")),
            new Mutant("TM22", "a swipe to the left leaves to the right", "const direction = dx < 0 ? -1 : 1;", "const direction = 1;",
                    List.of("S11"), "missing translateX(- in toasts=persist=closed", List.of("S10", "S1")),
            new Mutant("TM23", "Escape dismisses a toast that has no close button", "if (event.key === \"Escape\" && toast.querySelector(\"[data-toast-close]\")) {", "if (event.key === \"Escape\") {",
                    List.of("S5"), "missing noclose=open/TM-", List.of("S1", "S4")));

    record CssMutant(String id, String what, String find, String replace, String property, String caseKey) {
    }

    static final List<CssMutant> CSS_MUTANTS = List.of(
            new CssMutant("TC1", "dark mode no longer recolors the card", ".ash-toast:where([data-theme=\"dark\"], [data-theme=\"dark\"] *) {", ".ash-toast:where([data-never]) {", "background-color", "info"),
            new CssMutant("TC2", "the variant no longer sets the accent edge", "border-left-color: var(--ash-toast-accent);", "border-left-color: var(--ash-toast-border);", "border-left-color", "success"),
            new CssMutant("TC3", "the icon is not colored by its variant", "  color: var(--ash-toast-icon);", "  color: inherit;", "color", "danger"),
            new CssMutant("TC4", "the hidden state is displayed", ".ash-toast[data-toast-state=\"hidden\"] {\n  display: none;\n}", ".ash-toast[data-toast-state=\"hidden\"] {\n  display: flex;\n}", "display", "hidden"),
            new CssMutant("TC5", "the closed state is not offset", "  translate: 1rem 0;\n  opacity: 0;", "  translate: 0 0;\n  opacity: 0;", "translate", "closed"),
            new CssMutant("TC6", "the open state is not opaque", "  translate: 0 0;\n  opacity: 1;", "  translate: 0 0;\n  opacity: 0.9;", "opacity", "info"),
            new CssMutant("TC7", "an empty title is displayed", ".ash-toast__title[hidden],\n.ash-toast__message[hidden] {\n  display: none;\n}", ".ash-toast__title[hidden],\n.ash-toast__message[hidden] {\n  display: block;\n}",
                    "display", "message only"),
            new CssMutant("TC8", "the drop shadow is gone", "  box-shadow: var(--ash-toast-shadow);", "  box-shadow: none;", "box-shadow", "info"),
            new CssMutant("TC9", "the padding is narrower", "  padding: 1rem;\n  box-shadow", "  padding: 0.75rem;\n  box-shadow", "padding-top", "info"),
            new CssMutant("TC10", "the gap between icon and text is narrower", "  gap: 0.75rem;\n  width: 100%;", "  gap: 0.5rem;\n  width: 100%;", "column-gap", "info"),
            new CssMutant("TC11", "a long word no longer wraps", "  line-height: var(--ash-toast-leading);\n  overflow-wrap: break-word;", "  line-height: var(--ash-toast-leading);\n  overflow-wrap: normal;", "overflow-wrap", "long message"),
            new CssMutant("TC12", "a hovering pointer no longer changes the close button", "    background-color: var(--ash-toast-close-bg-hover);", "    background-color: transparent;", "background-color", "close hover"),
            new CssMutant("TC13", "the close button's focus ring is gone", "  box-shadow: 0 0 0 2px var(--ash-toast-ring);", "  box-shadow: none;", "box-shadow", "close focus-visible"),
            new CssMutant("TC14", "the browser's own focus outline is no longer removed", ".ash-toast__close:focus {\n  outline-style: none;", ".ash-toast__close:focus {\n  outline-style: auto;", "outline-style", "close focus-visible"),
            new CssMutant("TC15", "the close button's dark colors are the light ones", "  --ash-toast-close: var(--color-slate-500, oklch(55.4% 0.046 257.417));", "  --ash-toast-close: var(--color-slate-400, oklch(70.4% 0.04 256.788));", "color", "info"),
            new CssMutant("TC16", "the region is narrower", "    width: 24rem;", "    width: 20rem;", "width", "region-1000"),
            new CssMutant("TC17", "the region is below the overlay band", "  top: 1rem;\n  z-index: 50;", "  top: 1rem;\n  z-index: 40;", "z-index", "region-1000"),
            new CssMutant("TC18", "the region intercepts clicks", "  gap: 0.75rem;\n  pointer-events: none;", "  gap: 0.75rem;\n  pointer-events: auto;", "pointer-events", "region-1000"),
            new CssMutant("TC19", "the toast does not take clicks back from the region", "  pointer-events: auto;\n  display: flex;", "  pointer-events: none;\n  display: flex;", "pointer-events", "info"),
            new CssMutant("TC20", "a swipe is no longer left to the horizontal axis", "  touch-action: pan-y;", "  touch-action: auto;", "touch-action", "info"));

    private static final Map<String, List<String>> SCRIPT_PROBLEMS = new LinkedHashMap<>();
    private static final List<String> SCRIPT_CONTROL = new ArrayList<>();
    private static final Map<String, List<String>> CSS_DIFFERENCES = new LinkedHashMap<>();
    private static final List<String> CSS_CONTROL = new ArrayList<>();
    private static String realScript;
    private static String realCss;

    private static String mutate(String real, String id, String find, String replace) {
        int first = real.indexOf(find);
        if (first < 0 || real.indexOf(find, first + 1) >= 0) {
            throw new IllegalStateException(id + ": the text to replace must occur exactly once: " + find);
        }
        return real.replace(find, replace);
    }

    private static ToastScenarios.Scenario scenario(String code) {
        return ToastScenarios.all().get(Integer.parseInt(code.substring(1)) - 1);
    }

    /** The problems of the given scenarios, each in a fresh browser, with the page loading the script set at {@code base}. */
    private static List<String> scriptChecks(ParitySession session, CascadeFixtureServer server, String base, String label, List<String> codes) throws Exception {
        List<String> problems = new ArrayList<>();
        for (String code : codes) {
            ToastScenarios.Scenario s = scenario(code);
            String url = server.registerRaw(ToastScenarios.page(false, base + "toast.js", s));
            try (DevToolsSession cdp = new DevToolsSession(session.chrome().executable())) {
                problems.addAll(ToastScenarios.unmet(label + " " + code, s, ToastScenarios.run(cdp, url, s)));
            }
        }
        return problems;
    }

    /** Differences between the scoped legacy rendering and the migrated one whose stylesheet is {@code css}, inlined, in one configuration. */
    private static List<String> cssDifferences(DevToolsSession cdp, CascadeFixtureServer server, String environment, String css, String configId, String[] bodies, String[] regions) throws Exception {
        ParityConfigs.Config config = ParityConfigs.get(configId);
        String legacy = ToastParityTest.measure(cdp, server.registerRaw(ToastBrowser.page(ToastBrowser.scopedSheets(), config, bodies[1]).replace("</head>", "<style>" + environment + "</style></head>")));
        String migrated = ToastParityTest.measure(cdp, server.registerRaw(ToastBrowser.page(List.of(), config, bodies[0]).replace("</head>", "<style>" + css + "\n" + environment + "</style></head>")));
        List<String> found = new ArrayList<>();
        for (int i = 0; i < ToastBrowser.CASES.size(); i++) {
            String id = ToastBrowser.idOf(i);
            found.addAll(TextEntryBrowser.differences(configId + " " + ToastBrowser.CASES.get(i).key(), ToastParityTest.slice(legacy, id + ":"), ToastParityTest.slice(migrated, id + ":"), new LinkedHashMap<>()));
        }
        String legacyRegion = ToastParityTest.measureRegion(cdp, server.registerRaw(ToastBrowser.page(ToastBrowser.scopedSheets(), config, regions[1]).replace("</head>", "<style>" + environment + "</style></head>")), 1000);
        String migratedRegion = ToastParityTest.measureRegion(cdp, server.registerRaw(ToastBrowser.page(List.of(), config, regions[0]).replace("</head>", "<style>" + css + "\n" + environment + "</style></head>")), 1000);
        found.addAll(TextEntryBrowser.differences(configId + " region-1000", legacyRegion, migratedRegion, new LinkedHashMap<>()));
        // What the Tailwind-free suite does not compare (see ToastTailwindFreeTest): the style of a border, the color of a zero-width border (only the card's own matter here), box-sizing, and the
        // invisible shadow layers (differences() already sets those aside).
        return found.stream().filter(f -> !f.contains(" | border-top-style |") && !f.contains(" | border-left-style |") && !f.contains(" | box-sizing | ")
                && !(f.matches(".* \\| border-(?:top|right|bottom|left)-color \\| .*") && !f.matches(".* \\| to\\d+:1:div \\| .*"))).toList();
    }

    @BeforeAll
    static void run() throws Exception {
        realScript = OverlayBrowser.script("/META-INF/resources/ashlar/js/toast.js");
        realCss = Files.readString(Path.of(System.getProperty("ashlar.css.generated"))).replace("\r\n", "\n");
        ParitySession session = ParitySession.open("toast-mutation");
        ToastLegacyMarkup legacyMarkup = new ToastLegacyMarkup();
        String[] bodies = ToastBrowser.bodies(legacyMarkup);
        String[] regions = ToastBrowser.regionBodies(legacyMarkup);
        String environment = ParityFrames.environment(session.generatedDir());
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            String control = server.registerScriptsOverAshlar(Map.of("toast.js", realScript));
            SCRIPT_CONTROL.addAll(scriptChecks(session, server, control, "control", ALL));
            for (Mutant m : SCRIPT_MUTANTS) {
                String base = server.registerScriptsOverAshlar(Map.of("toast.js", mutate(realScript, m.id(), m.find(), m.replace())));
                List<String> codes = new ArrayList<>(m.scenarios());
                m.mustPass().stream().filter(c -> !codes.contains(c)).forEach(codes::add);
                SCRIPT_PROBLEMS.put(m.id(), scriptChecks(session, server, base, m.id(), codes));
            }
            try (DevToolsSession cdp = new DevToolsSession(session.chrome().executable())) {
                for (String configId : List.of("light/none", "dark/none")) {
                    CSS_CONTROL.addAll(cssDifferences(cdp, server, environment, realCss, configId, bodies, regions));
                }
                for (CssMutant m : CSS_MUTANTS) {
                    String broken = mutate(realCss, m.id(), m.find(), m.replace());
                    List<String> found = new ArrayList<>();
                    for (String configId : List.of("light/none", "dark/none")) {
                        found.addAll(cssDifferences(cdp, server, environment, broken, configId, bodies, regions));
                    }
                    CSS_DIFFERENCES.put(m.id(), found);
                }
            }
        }
        SCRIPT_PROBLEMS.forEach((id, problems) -> System.out.println("TOAST-MUTATION " + id + ": " + (problems.isEmpty() ? "SURVIVED" : "killed by " + problems.size() + " check(s)")));
        CSS_DIFFERENCES.forEach((id, found) -> System.out.println("TOAST-MUTATION " + id + ": " + (found.isEmpty() ? "SURVIVED" : "killed by " + found.size() + " difference(s)")));
    }

    private static boolean names(String problem, String code) {
        return problem.contains(" " + code + " | ");
    }

    @Test
    void theUnbrokenScriptServedTheSameWayPassesEveryScenario() {
        assertEquals(List.of(), SCRIPT_CONTROL);
    }

    @Test
    void theUnbrokenStylesheetInlinedTheSameWayHasNoDifferenceFromTheLegacyRendering() {
        assertEquals(List.of(), CSS_CONTROL.stream().limit(20).toList());
    }

    @Test
    void everyScriptMutantIsKilledByTheScenariosAimedAtItForItsIntendedReason() {
        List<String> wrong = new ArrayList<>();
        for (Mutant m : SCRIPT_MUTANTS) {
            List<String> problems = SCRIPT_PROBLEMS.get(m.id());
            for (String code : m.scenarios()) {
                if (problems.stream().noneMatch(p -> names(p, code))) {
                    wrong.add(m.id() + " (" + m.what() + ") was not caught by " + code);
                }
            }
            String first = m.scenarios().get(0);
            if (problems.stream().noneMatch(p -> names(p, first) && p.contains(m.seen()))) {
                wrong.add(m.id() + " was caught by " + first + ", but not for the intended reason (expected the failure to show " + m.seen() + "); failures: " + problems.stream().filter(p -> names(p, first)).toList());
            }
        }
        assertEquals(List.of(), wrong);
    }

    @Test
    void everyScriptMutantFailsOnlyWhereItsFaultIs() {
        List<String> wrong = new ArrayList<>();
        for (Mutant m : SCRIPT_MUTANTS) {
            for (String code : m.mustPass()) {
                if (!m.scenarios().contains(code) && SCRIPT_PROBLEMS.get(m.id()).stream().anyMatch(p -> names(p, code))) {
                    wrong.add(m.id() + " fails " + code + ", which does not depend on its fault: " + SCRIPT_PROBLEMS.get(m.id()));
                }
            }
        }
        assertEquals(List.of(), wrong);
    }

    @Test
    void everyStylesheetMutantProducesADifferenceInThePropertyAndStateItBreaks() {
        List<String> wrong = new ArrayList<>();
        for (CssMutant m : CSS_MUTANTS) {
            List<String> found = CSS_DIFFERENCES.get(m.id());
            if (found.stream().noneMatch(f -> f.contains(" " + m.caseKey() + " |") && f.contains(" | " + m.property() + " | "))) {
                wrong.add(m.id() + " (" + m.what() + ") shows no difference in " + m.property() + " for " + m.caseKey() + "; differences: " + found.stream().limit(6).toList());
            }
        }
        assertEquals(List.of(), wrong);
    }

    @Test
    void everyMutationAppliesToExactlyOnePlaceAndChangesTheFile() {
        for (Mutant m : SCRIPT_MUTANTS) {
            assertFalse(mutate(realScript, m.id(), m.find(), m.replace()).equals(realScript), m.id());
        }
        for (CssMutant m : CSS_MUTANTS) {
            assertFalse(mutate(realCss, m.id(), m.find(), m.replace()).equals(realCss), m.id());
        }
    }

    @Test
    void nothingSurvivesAndEveryScenarioCodeIsOneOfTheScenarios() {
        assertEquals(List.of(), SCRIPT_PROBLEMS.entrySet().stream().filter(e -> e.getValue().isEmpty()).map(Map.Entry::getKey).toList(), "script mutants that no check caught");
        assertEquals(List.of(), CSS_DIFFERENCES.entrySet().stream().filter(e -> e.getValue().isEmpty()).map(Map.Entry::getKey).toList(), "stylesheet mutants that no check caught");
        assertEquals(23, SCRIPT_MUTANTS.size());
        assertEquals(20, CSS_MUTANTS.size());
        assertTrue(Set.copyOf(ALL).size() == 19 && ToastScenarios.all().size() == 19, "the scenario codes S1..S19 are the nineteen scenarios");
    }
}
