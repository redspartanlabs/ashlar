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
 * NEGATIVE CONTROLS for the migrated Combobox: deliberately broken variants of {@code combobox.js} and of {@code ashlar.css}, each run in a real browser against the checks that target its
 * fault, and each of which must FAIL them (be "killed") FOR THE INTENDED REASON, naming the scenario or the state aimed at the fault, not merely any failure. The unbroken script and the
 * unbroken stylesheet, served the same way, must pass the same checks: that is what makes each kill a property of the mutation and not of the harness.
 *
 * <p>SCRIPT variants are the real script with one exact text replacement each (applied exactly once, or the suite fails), served as a script set over Ashlar's real scripts and run through the
 * scenarios of {@link ComboboxScenarios} (the expectations each step states, on the migrated markup, with trusted input): CM1 an Escape is not stopped at the root, CM2 it does not revert the
 * text, CM3 the chevron is not turned, CM4 the list is not given its open state, CM5 it is not hidden at the end of its exit, CM6 the error is not shown, CM7 a choice does not clear it, CM8 the
 * error is not described, CM9 aria-invalid is not set (the one thing the invalid look is drawn from now), CM10 the empty row is not shown, CM11 Enter does not choose, CM12 leaving does not revert,
 * CM13 an outside click does not close, CM14 the scroll-bar press guard is gone, CM15 a disabled option can be chosen, CM16 a choice does not tell the hidden select, CM17 the
 * arrows do not wrap.
 *
 * <p>STYLESHEET variants are the assembled {@code ashlar.css} with one rule of {@code listbox.css} or {@code combobox.css} broken, inlined in a page with no Tailwind, and compared (in light and in
 * dark) with the scoped legacy rendering exactly as {@link ComboboxTailwindFreeTest} does; each must produce a difference in the property it breaks, in the state it breaks. The unbroken
 * stylesheet, inlined the same way, must produce none. (The states of the approved first-paint correction are not compared here; {@link ComboboxParityTest} holds them.) The motion of the
 * stylesheet is not here: the parity page switches it off, and {@link ComboboxMotionTest} measures it.
 *
 * <p>The scroll-bar press guard's own text is also mutated and pinned by {@link PickerScrollbarPressTest} (P1 to P6); CM14 here shows the Combobox's own scenarios notice it as well.
 */
class ComboboxMutationTest {

    record Mutant(String id, String what, String find, String replace, List<String> scenarios) {
    }

    record CssMutant(String id, String what, String find, String replace, String property, String caseKey, List<String> configs) {
    }

    private static final List<String> LIGHT = List.of("light/none");
    private static final List<String> DARK = List.of("dark/none");
    private static final List<String> BOTH = List.of("light/none", "dark/none");

    static final List<Mutant> MUTANTS = List.of(
            new Mutant("CM1", "an Escape is not stopped at the root", "                    event.stopPropagation();\n                    closeMenu();\n                    revertToCommitted();",
                    "                    closeMenu();\n                    revertToCommitted();", List.of("escape-closes-the-list-then-the-popover-then-the-modal", "inside-")),
            new Mutant("CM2", "an Escape does not revert the text", "                    closeMenu();\n                    revertToCommitted();\n                }\n                return;\n            default:",
                    "                    closeMenu();\n                }\n                return;\n            default:", List.of("escape-discards-what-was-typed")),
            new Mutant("CM3", "the chevron is not turned", "        chevron.dataset.state = \"open\";", "        chevron.dataset.state = \"closed\";", List.of("open-by-click")),
            new Mutant("CM4", "the list is not given its open state", "        listbox.dataset.state = \"open\";", "        listbox.dataset.state = \"closed\";", List.of("open-by-click")),
            new Mutant("CM5", "the list is not hidden at the end of its exit", "            listbox.hidden = true;\n            isClosing = false;", "            isClosing = false;", List.of("open-by-click")),
            new Mutant("CM6", "the error is not shown", "            errorMessage.hidden = false;", "            errorMessage.hidden = true;", List.of("required-error-appears-and-clears")),
            new Mutant("CM7", "a choice does not clear the invalid state", "        input.removeAttribute(\"aria-invalid\");", "        void 0;", List.of("required-error-appears-and-clears")),
            new Mutant("CM8", "the error is not described", "            applyDescribedBy(true);", "            applyDescribedBy(false);", List.of("required-error-appears-and-clears")),
            new Mutant("CM9", "aria-invalid is not set", "        input.setAttribute(\"aria-invalid\", \"true\");", "        void 0;", List.of("required-error-appears-and-clears")),
            new Mutant("CM10", "the empty row is not shown", "        emptyMessage.hidden = anyVisible;", "        emptyMessage.hidden = true;", List.of("no-match-shows-the-empty-row")),
            new Mutant("CM11", "Enter does not choose", "                    event.preventDefault();\n                    commit(activeOption);", "                    event.preventDefault();", List.of("keyboard-selection")),
            new Mutant("CM12", "leaving does not revert", "                    closeMenu();\n                }\n                revertToCommitted();\n            }\n        }, 0);",
                    "                    closeMenu();\n                }\n            }\n        }, 0);", List.of("leaving-with-text-typed-reverts")),
            new Mutant("CM13", "an outside click does not close", "if (isOpen() && !event.composedPath().includes(root)) {", "if (false) {",
                    List.of("an-outside-click-closes-the-list-though-its-press-does-not-take-focus")),
            new Mutant("CM14", "the scroll-bar press guard is gone", "if (isOpen() && !isClosing && isScrollbarPress(event, listbox)) {", "if (false) {",
                    List.of("scroll-bar-press-in-", "a-press-on-the-list-padding-is-judged-as-before")),
            new Mutant("CM15", "a disabled option can be chosen", "if (!option || option.getAttribute(\"aria-disabled\") === \"true\") {", "if (!option) {", List.of("a-disabled-option-cannot-be-chosen")),
            new Mutant("CM16", "a choice does not tell the hidden select", "        hiddenSelect.dispatchEvent(new Event(\"change\", { bubbles: true }));\n        input.value = optionLabel(option);",
                    "        input.value = optionLabel(option);", List.of("mouse-selection-of-an-option")),
            new Mutant("CM17", "the arrows do not wrap", ": (currentIndex + offset + visible.length) % visible.length;", ": Math.max(0, Math.min(visible.length - 1, currentIndex + offset));",
                    List.of("keyboard-selection", "the-scrolling-list-follows-the-active-option")));

    static final List<CssMutant> CSS_MUTANTS = List.of(
            new CssMutant("CC1", "an invalid field's dark hover is red-600, not the legacy red-400",
                    // The Select's rule (select.css) carries the same declaration, so the Combobox's is found by its selector.
                    ".ash-combobox__input:where([data-theme=\"dark\"], [data-theme=\"dark\"] *)[aria-invalid=\"true\"]:hover {\n    border-color: var(--ash-field-invalid-hover, var(--color-red-400, oklch(70.4% 0.191 22.216)));",
                    ".ash-combobox__input:where([data-theme=\"dark\"], [data-theme=\"dark\"] *)[aria-invalid=\"true\"]:hover {\n    border-color: var(--ash-field-invalid-hover, var(--color-red-600, oklch(57.7% 0.245 27.325)));", "border-top-color", "invalid-server-hover", DARK),
            new CssMutant("CC2", "the input's room for the chevron is 2.25rem", ".ash-combobox__input {\n  padding-right: 2rem;", ".ash-combobox__input {\n  padding-right: 2.25rem;", "padding-right", "rest-basic", LIGHT),
            new CssMutant("CC3", "the chevron is not turned over", ".ash-combobox__chevron[data-state=\"open\"] {\n  rotate: 180deg;", ".ash-combobox__chevron[data-state=\"open\"] {\n  rotate: 0deg;", "rotate", "open-basic", LIGHT),
            new CssMutant("CC4", "the open list is not opaque", ".ash-listbox[data-state=\"open\"] {\n  opacity: 1;", ".ash-listbox[data-state=\"open\"] {\n  opacity: 0.9;", "opacity", "open-basic", LIGHT),
            new CssMutant("CC5", "the closed list is displayed", ".ash-listbox[hidden] {\n  display: none;", ".ash-listbox[hidden] {\n  display: block;", "display", "rest-basic", LIGHT),
            new CssMutant("CC6", "the list is shorter", "  max-height: 16rem;\n  overflow: auto;\n  list-style: none;", "  max-height: 15rem;\n  overflow: auto;\n  list-style: none;", "max-height", "open-scroll-last", LIGHT),
            new CssMutant("CC7", "a hovering pointer no longer changes an option", "    background-color: var(--ash-listbox-option-bg-hover);", "    background-color: transparent;", "background-color", "open-hover-option-then-key", LIGHT),
            new CssMutant("CC8", "a disabled option does not say not-allowed", "  cursor: not-allowed;\n  --ash-listbox-option-fg: var(--color-slate-300", "  cursor: pointer;\n  --ash-listbox-option-fg: var(--color-slate-300", "cursor",
                    "open-hover-disabled-option", LIGHT),
            new CssMutant("CC9", "the selected option is not semibold", "  font-weight: var(--font-weight-semibold, 600);\n}\n\n.ash-listbox__option[data-active", "  font-weight: 400;\n}\n\n.ash-listbox__option[data-active", "font-weight",
                    "open-selected", LIGHT),
            new CssMutant("CC10", "the check mark is not shown on the selected option", ".ash-listbox__option[aria-selected=\"true\"] .ash-listbox__check {\n  display: inline-flex;",
                    ".ash-listbox__option[aria-selected=\"true\"] .ash-listbox__check {\n  display: none;", "display", "open-selected", LIGHT),
            new CssMutant("CC11", "the active option has no background", ".ash-listbox__option[data-active=\"true\"] {\n  background-color: var(--ash-listbox-option-bg-active);",
                    ".ash-listbox__option[data-active=\"true\"] {\n  background-color: transparent;", "background-color", "open-basic", LIGHT),
            new CssMutant("CC12", "an option's dark text is the light one", ".ash-listbox__option:where([data-theme=\"dark\"], [data-theme=\"dark\"] *) {\n  --ash-listbox-option-fg: var(--color-slate-200, oklch(92.9% 0.013 255.508));",
                    ".ash-listbox__option:where([data-theme=\"dark\"], [data-theme=\"dark\"] *) {\n  --ash-listbox-option-fg: var(--color-slate-700, oklch(37.2% 0.044 257.287));", "color", "open-basic", DARK),
            new CssMutant("CC13", "the hidden empty row is displayed", ".ash-listbox__empty[hidden] {\n  display: none;", ".ash-listbox__empty[hidden] {\n  display: block;", "display", "open-basic", LIGHT),
            new CssMutant("CC14", "the empty row's text is slate-400", "  color: var(--color-slate-500, oklch(55.4% 0.046 257.417));\n}\n\n.ash-listbox__empty:where", "  color: var(--color-slate-400, oklch(70.4% 0.04 256.788));\n}\n\n.ash-listbox__empty:where",
                    "color", "open-no-match", LIGHT),
            new CssMutant("CC15", "the list has no ring", "  box-shadow: 0 0 0 1px var(--ash-listbox-ring), var(--ash-listbox-shadow);", "  box-shadow: var(--ash-listbox-shadow);", "box-shadow", "open-basic", LIGHT),
            new CssMutant("CC16", "the list's dark background is darker", "  --ash-listbox-bg: var(--color-slate-800, oklch(27.9% 0.041 260.031));", "  --ash-listbox-bg: var(--color-slate-900, oklch(20.8% 0.042 265.755));",
                    "background-color", "open-basic", DARK),
            new CssMutant("CC17", "the list is below the overlay band's neighbors", "  position: absolute;\n  z-index: 10;\n  margin: 0;", "  position: absolute;\n  z-index: 5;\n  margin: 0;", "z-index", "open-basic", LIGHT),
            new CssMutant("CC18", "a long label wraps instead of being truncated", "  text-overflow: ellipsis;\n  white-space: nowrap;\n}\n\n.ash-listbox__check", "  text-overflow: ellipsis;\n  white-space: normal;\n}\n\n.ash-listbox__check",
                    "white-space", "open-scroll-last", LIGHT),
            new CssMutant("CC19", "the hidden error paragraph is displayed", ".ash-combobox .ash-field__error[hidden] {\n  display: none;", ".ash-combobox .ash-field__error[hidden] {\n  display: block;", "display", "rest-required", LIGHT));

    /** What each script mutant must be caught FOR: text that at least one of its failures contains, naming a scenario aimed at its fault. */
    static final Map<String, List<String>> REASONS = Map.ofEntries(
            Map.entry("CM1", List.of("CM1 | escape-closes-the-list-then-the-popover-then-the-modal")),
            Map.entry("CM2", List.of("CM2 | escape-discards-what-was-typed")),
            Map.entry("CM3", List.of("CM3 | open-by-click")),
            Map.entry("CM4", List.of("CM4 | open-by-click")),
            Map.entry("CM5", List.of("CM5 | open-by-click")),
            Map.entry("CM6", List.of("CM6 | required-error-appears-and-clears")),
            Map.entry("CM7", List.of("CM7 | required-error-appears-and-clears")),
            Map.entry("CM8", List.of("CM8 | required-error-appears-and-clears")),
            Map.entry("CM9", List.of("CM9 | required-error-appears-and-clears")),
            Map.entry("CM10", List.of("CM10 | no-match-shows-the-empty-row")),
            Map.entry("CM11", List.of("CM11 | keyboard-selection")),
            Map.entry("CM12", List.of("CM12 | leaving-with-text-typed-reverts")),
            Map.entry("CM13", List.of("CM13 | an-outside-click-closes-the-list-though-its-press-does-not-take-focus")),
            Map.entry("CM14", List.of("CM14 | scroll-bar-press-in-")),
            Map.entry("CM15", List.of("CM15 | a-disabled-option-cannot-be-chosen")),
            Map.entry("CM16", List.of("CM16 | mouse-selection-of-an-option")),
            Map.entry("CM17", List.of("CM17 | keyboard-selection")));

    /**
     * Scenarios the shared ones do not hold, run here only (the frozen legacy transcripts and the 230 steps are Commit 1's, and stay as they were): each is run against the frozen legacy
     * script and markup as well, as a control, so what the mutants are held to is what the legacy did.
     *
     * <p>The outside-click listener on the document is redundant whenever the press moves focus out of the Combobox (the focusout handler closes it and reverts it just the same), so a
     * click outside is only the listener's own work when the page's press does NOT take focus: an element whose mousedown is prevented, as a menu item or a toolbar button often does.
     */
    static final List<ComboboxScenarios.Scenario> EXTRA = List.of(
            new ComboboxScenarios.Scenario("an-outside-click-closes-the-list-though-its-press-does-not-take-focus", "basic", "page", false, false, false, List.of(
                    new ComboboxScenarios.Step("click|#c1-input", List.of("exp=true", "list=shown", "focus=c1-input")),
                    new ComboboxScenarios.Step("js|document.getElementById('pagebtn').addEventListener('mousedown',function(e){e.preventDefault()})", List.of("exp=true", "list=shown")),
                    new ComboboxScenarios.Step("type|gr", List.of("text=gr", "exp=true", "~opts=Grape")),
                    new ComboboxScenarios.Step("click|#pagebtn", List.of("exp=false", "list=none", "focus=c1-input", "text=-", "val=-", "act=-")))));

    private static String realScript;
    private static String realCss;
    private static final Map<String, List<String>> SCRIPT_PROBLEMS = new LinkedHashMap<>();
    private static final List<String> SCRIPT_CONTROL = new ArrayList<>();
    private static final List<String> LEGACY_CONTROL = new ArrayList<>();
    private static final Map<String, List<String>> CSS_DIFFERENCES = new LinkedHashMap<>();
    private static final List<String> CSS_CONTROL = new ArrayList<>();

    private static String mutate(String real, String id, String find, String replace) {
        int first = real.indexOf(find);
        if (first < 0 || real.indexOf(find, first + 1) >= 0) {
            throw new IllegalStateException(id + ": the text to replace must occur exactly once: " + find);
        }
        return real.replace(find, replace);
    }

    /** The chosen scenarios: each prefix must name at least one scenario. */
    private static List<ComboboxScenarios.Scenario> scenarios(List<String> prefixes) {
        List<ComboboxScenarios.Scenario> chosen = new ArrayList<>();
        List<ComboboxScenarios.Scenario> known = new ArrayList<>(ComboboxScenarios.everything());
        known.addAll(EXTRA);
        for (String prefix : prefixes) {
            List<ComboboxScenarios.Scenario> found = known.stream().filter(s -> s.name().startsWith(prefix)).toList();
            if (found.isEmpty()) {
                throw new IllegalStateException("a scenario must start with '" + prefix + "'");
            }
            found.stream().filter(s -> !chosen.contains(s)).forEach(chosen::add);
        }
        return chosen;
    }

    /** The problems of the given scenarios, each in a fresh browser (the one with classic scroll bars where the scenario wants it), with the page loading the script set at {@code base}. */
    private static List<String> scriptChecks(ParitySession session, CascadeFixtureServer server, String base, String label, List<ComboboxScenarios.Scenario> scenarios) throws Exception {
        return scriptChecks(session, server, base, label, scenarios, false);
    }

    private static List<String> scriptChecks(ParitySession session, CascadeFixtureServer server, String base, String label, List<ComboboxScenarios.Scenario> scenarios, boolean legacyRendering)
            throws Exception {
        List<String> problems = new ArrayList<>();
        for (ComboboxScenarios.Scenario s : scenarios) {
            String url = server.registerRaw(ComboboxBrowser.page(legacyRendering, s.variant(), s.host(), s.form(), s.rtl(), base));
            try (DevToolsSession cdp = ComboboxScenarios.open(s.classic(), session.chrome().executable())) {
                problems.addAll(ComboboxScenarios.unmet(label, s, ComboboxScenarios.run(cdp, url, s, false)));
            } catch (IllegalStateException e) {
                // The input could not be driven at all (a step's target was not there): the scenario failed, and says so by name.
                problems.add(label + " | " + s.name() + " | the scenario could not run: " + e.getMessage());
            }
        }
        return problems;
    }

    /** Differences between the scoped legacy rendering and the migrated one whose stylesheet is {@code css}, inlined, in one configuration (not the approved first-paint states). */
    private static List<String> cssDifferences(DevToolsSession cdp, CascadeFixtureServer server, String environment, String css, String configId, String legacyBase, String currentBase)
            throws Exception {
        ParityConfigs.Config config = ParityConfigs.get(configId);
        String legacy = ComboboxParityTest.measure(cdp, server.registerRaw(ComboboxStates.page(List.of(ParityFrames.generated("combobox-legacy-scoped.css")), config, true, legacyBase, true, environment)));
        String migrated;
        List<String> found = new ArrayList<>();
        try {
            migrated = ComboboxParityTest.measure(cdp, server.registerRaw(ComboboxStates.page(List.of(), config, false, currentBase, true, css + "\n" + environment)));
        } catch (IllegalStateException e) {
            // The harness checks, before it measures, that its input made the state a case asks for. A stylesheet that draws the closed list stops that (the list is rendered while the
            // input says it is closed): that IS the difference, in the display of the list, and is reported as one.
            String message = String.valueOf(e.getMessage());
            int at = message.indexOf("state of ");
            if (at < 0 || !message.contains("\"open\":true")) {
                throw e;
            }
            found.add(configId + " " + message.substring(at + 9, message.indexOf(':', at)) + " | display | the list is drawn although the input says it is closed: " + message);
            return found;
        }
        for (int i = 0; i < ComboboxStates.CASES.size(); i++) {
            ComboboxStates.Case c = ComboboxStates.CASES.get(i);
            if (c.firstPaintError()) {
                continue;
            }
            String id = ComboboxStates.id(i) + ":";
            found.addAll(TextEntryBrowser.differences(configId + " " + c.key(), OverlayTailwindFreeTest.comparable(OverlayBrowser.slice(legacy, id)),
                    OverlayTailwindFreeTest.comparable(OverlayBrowser.slice(migrated, id)), new LinkedHashMap<>()));
        }
        return found;
    }

    @BeforeAll
    static void run() throws Exception {
        realScript = OverlayBrowser.script("/META-INF/resources/ashlar/js/combobox.js");
        realCss = Files.readString(Path.of(System.getProperty("ashlar.css.generated"))).replace("\r\n", "\n");
        List<ComboboxScenarios.Scenario> all = scenarios(MUTANTS.stream().flatMap(m -> m.scenarios().stream()).distinct().toList());
        ParitySession session = ParitySession.open("combobox-mutation");
        String environment = ParityFrames.environment(session.generatedDir());
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            String control = server.registerScriptsOverAshlar(Map.of("combobox.js", realScript));
            SCRIPT_CONTROL.addAll(scriptChecks(session, server, control, "control", all));
            // The same scenarios of the frozen legacy script on the frozen legacy markup, as a control of what they ask for: the legacy met them too.
            String legacyScript = server.registerScriptsOverAshlar(Map.of("combobox.js", ComboboxBrowser.resource("/parity/combobox/combobox-legacy.js")));
            LEGACY_CONTROL.addAll(scriptChecks(session, server, legacyScript, "legacy control", EXTRA, true));
            for (Mutant m : MUTANTS) {
                String base = server.registerScriptsOverAshlar(Map.of("combobox.js", mutate(realScript, m.id(), m.find(), m.replace())));
                SCRIPT_PROBLEMS.put(m.id(), scriptChecks(session, server, base, m.id(), scenarios(m.scenarios())));
            }
            String legacyBase = server.registerScriptsOverAshlar(Map.of("combobox.js", ComboboxBrowser.resource("/parity/combobox/combobox-legacy.js")));
            String currentBase = server.ashlarScript("");
            try (DevToolsSession cdp = new DevToolsSession(session.chrome().executable())) {
                OverlayBrowser.viewport(cdp, 1000, 900);
                for (String configId : BOTH) {
                    CSS_CONTROL.addAll(cssDifferences(cdp, server, environment, realCss, configId, legacyBase, currentBase));
                }
                for (CssMutant m : CSS_MUTANTS) {
                    String broken = mutate(realCss, m.id(), m.find(), m.replace());
                    List<String> found = new ArrayList<>();
                    for (String configId : m.configs()) {
                        found.addAll(cssDifferences(cdp, server, environment, broken, configId, legacyBase, currentBase));
                    }
                    CSS_DIFFERENCES.put(m.id(), found);
                }
            }
        }
        SCRIPT_PROBLEMS.forEach((id, problems) -> System.out.println("COMBOBOX-MUTATION " + id + ": " + (problems.isEmpty() ? "SURVIVED" : "killed by " + problems.size() + " check(s)")));
        CSS_DIFFERENCES.forEach((id, found) -> System.out.println("COMBOBOX-MUTATION " + id + ": " + (found.isEmpty() ? "SURVIVED" : "killed by " + found.size() + " difference(s)")));
    }

    @Test
    void everyScriptMutantFailsForItsIntendedReason() {
        assertEquals(Set.copyOf(MUTANTS.stream().map(Mutant::id).toList()), REASONS.keySet(), "a reason for every mutant, and no other");
        List<String> wrong = new ArrayList<>();
        for (Mutant m : MUTANTS) {
            for (String reason : REASONS.get(m.id())) {
                if (SCRIPT_PROBLEMS.get(m.id()).stream().noneMatch(f -> f.contains(reason))) {
                    wrong.add(m.id() + " was not caught by the scenario aimed at it (" + reason + "); its failures: " + SCRIPT_PROBLEMS.get(m.id()).stream().map(f -> f.lines().findFirst().orElse("")).toList());
                }
            }
        }
        assertEquals(List.of(), wrong);
    }

    @Test
    void everyScriptMutantIsKilled() {
        List<String> survivors = SCRIPT_PROBLEMS.entrySet().stream().filter(e -> e.getValue().isEmpty()).map(Map.Entry::getKey).toList();
        assertEquals(List.of(), survivors, "script mutants that no scenario caught");
        assertEquals(MUTANTS.size(), SCRIPT_PROBLEMS.size());
    }

    @Test
    void theUnbrokenScriptServedTheSameWayPassesEveryScenarioTheMutantsAreRunAgainst() {
        assertEquals(List.of(), SCRIPT_CONTROL);
    }

    @Test
    void theScenariosOfThisSuiteAreMetByTheFrozenLegacyToo() {
        assertEquals(List.of(), LEGACY_CONTROL);
    }

    @Test
    void everyStylesheetMutantBreaksTheMeasuredPropertyInTheStateItBreaks() {
        List<String> wrong = new ArrayList<>();
        for (CssMutant m : CSS_MUTANTS) {
            String needle = " " + m.caseKey() + " | ";
            boolean met = CSS_DIFFERENCES.get(m.id()).stream().anyMatch(f -> f.contains(m.caseKey()) && f.contains(" | " + m.property() + " | "));
            if (!met) {
                wrong.add(m.id() + " (" + m.what() + ") did not change " + m.property() + " in " + m.caseKey() + "; it changed: "
                        + CSS_DIFFERENCES.get(m.id()).stream().map(f -> f.length() > 160 ? f.substring(0, 160) : f).limit(6).toList());
            }
        }
        assertEquals(List.of(), wrong);
    }

    @Test
    void theUnbrokenStylesheetInlinedTheSameWayDiffersFromTheLegacyRenderingNowhere() {
        assertEquals(List.of(), CSS_CONTROL.size() > 30 ? CSS_CONTROL.subList(0, 30) : CSS_CONTROL);
    }

    @Test
    void everyMutationAppliesToExactlyOnePlace() {
        for (Mutant m : MUTANTS) {
            assertFalse(mutate(realScript, m.id(), m.find(), m.replace()).equals(realScript), m.id());
        }
        for (CssMutant m : CSS_MUTANTS) {
            assertFalse(mutate(realCss, m.id(), m.find(), m.replace()).equals(realCss), m.id());
        }
        assertTrue(CSS_MUTANTS.size() >= 19 && MUTANTS.size() >= 17);
    }
}
