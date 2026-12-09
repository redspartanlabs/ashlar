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
 * NEGATIVE CONTROLS for Theme Toggle: deliberately broken variants of {@code theme.js} and of {@code ashlar.css}, each run in a real browser against the checks that target its fault, and
 * each of which must FAIL them (be "killed") FOR THE INTENDED REASON. Every variant is the real file with one exact text replacement (applied exactly once, or the suite fails). The
 * unbroken file, served the same way, must pass the same checks: that is what makes each kill a property of the mutation and not of the harness.
 *
 * <p>SCRIPT variants run the scenarios of {@link ThemeToggleScenarios} (S1 click, S2 keyboard, S3 stored dark, S4 system scheme followed live, S5 stored choice beats the system, S6 invalid
 * stored value, S7 blocked storage, S8 clicks on the label and icons) served as a script set over Ashlar's real scripts. Each names the scenarios that must catch it, the fragment of the
 * failure that shows the intended reason, and the scenarios that must still PASS under it (the ones that show the fault is the one named, not a variant failing everything).
 *
 * <p>STYLESHEET variants are the assembled {@code ashlar.css} with one rule of {@code theme-toggle.css} broken, inlined in a page with no Tailwind, and compared (in light and in dark) with
 * the scoped legacy rendering exactly as {@link ThemeToggleTailwindFreeTest} does; each must produce a difference in the property it breaks, in the state it breaks. The unbroken stylesheet,
 * inlined the same way, must produce none.
 *
 * <p>Two things are NOT controls, and why. (1) Removing {@code .ash-theme-toggle__icon[hidden] { display: none }} changes nothing observable: it restates the browser's own {@code [hidden]}
 * rule, as the other components' stylesheets do, so no state can tell the two apart (an equivalent mutant). (2) The nine skins' shadow rules are not mutated here: leaving any one out
 * is caught by {@link ThemeToggleParityTest} in the configuration of that skin (that is how their need was found: 216 differences, one property, the button's {@code box-shadow}, in exactly
 * those nine skins).
 */
class ThemeToggleMutationTest {

    record Mutant(String id, String what, String find, String replace, List<String> scenarios, String seen, List<String> mustPass) {
    }

    /** A scenario's number, counting from 1, in {@link ThemeToggleScenarios#all()}. */
    private static final List<String> ALL = List.of("S1", "S2", "S3", "S4", "S5", "S6", "S7", "S8");

    static final List<Mutant> SCRIPT_MUTANTS = List.of(
            new Mutant("TM1", "the light icon is never hidden", "lightIcon.hidden = isDark;", "lightIcon.hidden = false;",
                    List.of("S1", "S3", "S4"), "a=true|Dark|shown|shown;", List.of()),
            new Mutant("TM2", "the dark icon is never hidden", "darkIcon.hidden = !isDark;", "darkIcon.hidden = false;",
                    List.of("S1", "S2"), "a=false|Light|shown|shown;", List.of()),
            new Mutant("TM3", "aria-pressed is never true", "button.setAttribute(\"aria-pressed\", String(isDark));", "button.setAttribute(\"aria-pressed\", \"false\");",
                    List.of("S1", "S2"), "a=false|Dark|hidden|shown;", List.of()),
            new Mutant("TM4", "the word never says Dark", "label.textContent = isDark ? \"Dark\" : \"Light\";", "label.textContent = \"Light\";",
                    List.of("S1", "S2"), "a=true|Light|hidden|shown;", List.of()),
            new Mutant("TM5", "the choice is not stored", "storeTheme(theme);", "",
                    List.of("S1", "S3", "S4", "S5"), "stored=null;", List.of("S7")),
            new Mutant("TM6", "a system change overrides an explicit choice", "if (getStoredTheme() === null) {", "if (true) {",
                    List.of("S5", "S4"), "theme=dark;stored=light;", List.of("S1", "S2", "S3", "S8")),
            new Mutant("TM7", "a system change is never followed", "if (getStoredTheme() === null) {", "if (false) {",
                    List.of("S4", "S6", "S7"), "theme=dark;stored=null;", List.of("S1", "S2", "S3", "S5", "S8")),
            new Mutant("TM8", "a click does nothing", "button.addEventListener(\"click\", toggleTheme);", "",
                    List.of("S1", "S2", "S8"), "theme=light;stored=null;", List.of()),
            new Mutant("TM9", "the toggles are not brought in line at load", "// in line with whatever that already is.\n    document.querySelectorAll(\"[data-theme-toggle]\").forEach(updateToggleButton);",
                    "// in line with whatever that already is.", List.of("S3", "S4", "S6"), "theme=dark;stored=dark;a=false|Light|shown|hidden;", List.of("S1", "S2", "S5", "S7", "S8")),
            new Mutant("TM10", "a stored value that is not a theme is accepted", "return VALID_THEMES.includes(value) ? value : null;", "return value;",
                    List.of("S6"), "theme=dark;stored=blue;", List.of("S1", "S2", "S3", "S4", "S5", "S7", "S8")),
            new Mutant("TM11", "blocked storage makes the system-scheme listener throw", "        // storage, sandboxed iframe, etc.) - behave as if nothing is stored.\n        return null;",
                    "        throw error;", List.of("S7"), "theme=light;stored=ERR;", List.of("S1", "S2", "S3", "S4", "S5", "S6", "S8")),
            new Mutant("TM12", "a click always chooses dark", "setExplicitTheme(currentTheme() === \"dark\" ? \"light\" : \"dark\");", "setExplicitTheme(\"dark\");",
                    List.of("S1", "S2", "S3", "S4", "S7", "S8"), "step #2 click:#tt-a: missing theme=light;", List.of("S5", "S6")),
            new Mutant("TM13", "only the first toggle on the page follows the theme",
                    "document.documentElement.setAttribute(\"data-theme\", theme);\n    document.querySelectorAll(\"[data-theme-toggle]\").forEach(updateToggleButton);",
                    "document.documentElement.setAttribute(\"data-theme\", theme);\n    updateToggleButton(document.querySelector(\"[data-theme-toggle]\"));",
                    List.of("S1", "S3"), "a=true|Dark|hidden|shown;b=false|Light|shown|hidden;", List.of()));

    record CssMutant(String id, String what, String find, String replace, String property, String caseKey) {
    }

    static final List<CssMutant> CSS_MUTANTS = List.of(
            new CssMutant("TC1", "dark mode no longer recolors the button", ".ash-theme-toggle:where([data-theme=\"dark\"], [data-theme=\"dark\"] *) {", ".ash-theme-toggle:where([data-never]) {",
                    "background-color", "dark"),
            new CssMutant("TC2", "a hovering pointer no longer changes the background", ".ash-theme-toggle:hover {", ".ash-theme-toggle[data-never]:hover {", "background-color", "light hover"),
            new CssMutant("TC3", "dark mode's hover color is the light one", "--ash-theme-toggle-bg-hover: var(--color-slate-700, oklch(37.2% 0.044 257.287));",
                    "--ash-theme-toggle-bg-hover: var(--color-slate-50, oklch(98.4% 0.003 247.858));", "background-color", "dark hover"),
            new CssMutant("TC4", "the keyboard focus ring is gone", ".ash-theme-toggle:focus-visible {", ".ash-theme-toggle[data-never]:focus-visible {", "box-shadow", "light focus-visible"),
            new CssMutant("TC5", "the browser's own focus outline is no longer removed", ".ash-theme-toggle:focus {", ".ash-theme-toggle[data-never]:focus {", "outline-style", "light focus-visible"),
            new CssMutant("TC6", "the drop shadow is gone", "box-shadow: var(--ash-theme-toggle-shadow);", "box-shadow: none;", "box-shadow", "light"),
            new CssMutant("TC7", "the padding is narrower", "  padding: 0.5rem 0.75rem;\n  font: inherit;", "  padding: 0.5rem 0.5rem;\n  font: inherit;", "padding-left", "light"),
            new CssMutant("TC8", "the corners are square", "  border-radius: var(--ash-radius-md);\n  background-color: var(--ash-theme-toggle-bg);", "  border-radius: 0;\n  background-color: var(--ash-theme-toggle-bg);",
                    "border-top-left-radius", "light"),
            new CssMutant("TC9", "the gap between icon and word is gone", "  gap: 0.5rem;\n  margin: 0;\n  border: 1px solid var(--ash-theme-toggle-border);",
                    "  gap: 0;\n  margin: 0;\n  border: 1px solid var(--ash-theme-toggle-border);", "column-gap", "light"));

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

    private static ThemeToggleScenarios.Scenario scenario(String code) {
        return ThemeToggleScenarios.all().get(Integer.parseInt(code.substring(1)) - 1);
    }

    /** The problems of the given scenarios, each in a fresh browser, with the page loading the script set at {@code base}. */
    private static List<String> scriptChecks(ParitySession session, CascadeFixtureServer server, String base, String label, List<String> codes) throws Exception {
        List<String> problems = new ArrayList<>();
        for (String code : codes) {
            ThemeToggleScenarios.Scenario s = scenario(code);
            String url = server.registerRaw(ThemeToggleScenarios.page(false, base + "theme.js", s));
            try (DevToolsSession cdp = new DevToolsSession(session.chrome().executable())) {
                problems.addAll(ThemeToggleScenarios.unmet(label + " " + code, s, ThemeToggleScenarios.run(cdp, url, s)));
            }
        }
        return problems;
    }

    /** Differences between the scoped legacy rendering and the migrated one whose stylesheet is {@code css}, inlined, in one configuration. */
    private static List<String> cssDifferences(DevToolsSession cdp, CascadeFixtureServer server, String environment, String css, String configId, String[] bodies) throws Exception {
        ParityConfigs.Config config = ParityConfigs.get(configId);
        String legacy = ThemeToggleParityTest.measure(cdp, server.registerRaw(ThemeToggleBrowser.page(ThemeToggleBrowser.scopedSheets(), config, bodies[1]).replace("</head>", "<style>" + environment + "</style></head>")));
        String migrated = ThemeToggleParityTest.measure(cdp, server.registerRaw(ThemeToggleBrowser.page(List.of(), config, bodies[0]).replace("</head>", "<style>" + css + "\n" + environment + "</style></head>")));
        List<String> found = new ArrayList<>();
        for (int i = 0; i < ThemeToggleBrowser.CASES.size(); i++) {
            String id = ThemeToggleBrowser.idOf(i);
            found.addAll(TextEntryBrowser.differences(configId + " " + ThemeToggleBrowser.CASES.get(i).key(), ThemeToggleParityTest.slice(legacy, id + ":"), ThemeToggleParityTest.slice(migrated, id + ":"), new LinkedHashMap<>()));
        }
        // Border style and color of a zero-width border are not compared (see ThemeToggleTailwindFreeTest); nothing here has one that matters to the property each variant breaks.
        return found.stream().filter(f -> !f.contains(" | border-top-style |") && !f.matches(".* \\| border-(?:top|right|bottom|left)-color \\| .*") && !f.contains(" | box-sizing | ")).toList();
    }

    @BeforeAll
    static void run() throws Exception {
        realScript = OverlayBrowser.script("/META-INF/resources/ashlar/js/theme.js");
        realCss = Files.readString(Path.of(System.getProperty("ashlar.css.generated"))).replace("\r\n", "\n");
        ParitySession session = ParitySession.open("theme-toggle-mutation");
        String[] bodies = ThemeToggleBrowser.bodies(ThemeToggleBrowser.legacyClasses());
        String environment = ParityFrames.environment(session.generatedDir());
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            String control = server.registerScriptsOverAshlar(Map.of("theme.js", realScript));
            SCRIPT_CONTROL.addAll(scriptChecks(session, server, control, "control", ALL));
            for (Mutant m : SCRIPT_MUTANTS) {
                String base = server.registerScriptsOverAshlar(Map.of("theme.js", mutate(realScript, m.id(), m.find(), m.replace())));
                List<String> codes = new ArrayList<>(m.scenarios());
                m.mustPass().stream().filter(c -> !codes.contains(c)).forEach(codes::add);
                SCRIPT_PROBLEMS.put(m.id(), scriptChecks(session, server, base, m.id(), codes));
            }
            try (DevToolsSession cdp = new DevToolsSession(session.chrome().executable())) {
                for (String configId : List.of("light/none", "dark/none")) {
                    CSS_CONTROL.addAll(cssDifferences(cdp, server, environment, realCss, configId, bodies));
                }
                for (CssMutant m : CSS_MUTANTS) {
                    String broken = mutate(realCss, m.id(), m.find(), m.replace());
                    List<String> found = new ArrayList<>();
                    for (String configId : List.of("light/none", "dark/none")) {
                        found.addAll(cssDifferences(cdp, server, environment, broken, configId, bodies));
                    }
                    CSS_DIFFERENCES.put(m.id(), found);
                }
            }
        }
        SCRIPT_PROBLEMS.forEach((id, problems) -> System.out.println("THEME-TOGGLE-MUTATION " + id + ": " + (problems.isEmpty() ? "SURVIVED" : "killed by " + problems.size() + " check(s)")));
        CSS_DIFFERENCES.forEach((id, found) -> System.out.println("THEME-TOGGLE-MUTATION " + id + ": " + (found.isEmpty() ? "SURVIVED" : "killed by " + found.size() + " difference(s)")));
    }

    private static boolean names(String problem, String code) {
        return problem.contains(" " + code + " | ");
    }

    @Test
    void theUnbrokenScriptServedTheSameWayPassesEveryScenarioTheMutantsAreRunAgainst() {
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
    void nothingSurvivesAndEverySettingOfTheScriptsAndStylesheetsRulesIsCovered() {
        assertEquals(List.of(), SCRIPT_PROBLEMS.entrySet().stream().filter(e -> e.getValue().isEmpty()).map(Map.Entry::getKey).toList(), "script mutants that no check caught");
        assertEquals(List.of(), CSS_DIFFERENCES.entrySet().stream().filter(e -> e.getValue().isEmpty()).map(Map.Entry::getKey).toList(), "stylesheet mutants that no check caught");
        assertEquals(13, SCRIPT_MUTANTS.size());
        assertEquals(9, CSS_MUTANTS.size());
        assertTrue(Set.copyOf(ALL).size() == 8 && ThemeToggleScenarios.all().size() == 8, "the scenario codes S1..S8 are the eight scenarios");
    }
}
