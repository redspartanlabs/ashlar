package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * NEGATIVE CONTROLS for the migrated Date Range Picker: deliberately broken variants of {@code date-range-picker.js} and of {@code ashlar.css}, each run in a real browser against the check
 * aimed at its fault, and each of which must FAIL it (be "killed") FOR THE INTENDED REASON, naming the scenario or the state and property aimed at, not merely any failure. The unbroken script
 * and stylesheet, served the same way, must pass the same checks: that is what makes each kill a property of the mutation and not of the harness.
 *
 * <p>SCRIPT variants are the real script with one exact text replacement each (applied exactly once, or the suite fails), run through a scenario of {@link DateRangePickerScenarios}.
 *
 * <p>STYLESHEET variants are the assembled {@code ashlar.css} with one declaration of {@code date-range-picker.css} broken, inlined in a page with no Tailwind, and compared with the scoped
 * legacy rendering exactly as {@link DateRangePickerTailwindFreeTest} does, in the state the declaration is for; each must produce a difference in the property it breaks.
 */
class DateRangePickerMutationTest {

    record Mutant(String id, String what, String find, String replace, String scenario) {
    }

    record CssMutant(String id, String what, String find, String replace, String property, String caseKey, String config, String page) {
    }

    private static final String LIGHT = "light/none";
    private static final String DARK = "dark/none";

    private static final String SAME_DAY = "the-same-day-is-a-valid-range";
    private static final String BACKWARDS = "a-range-that-arrives-backwards-is-reported-and-refused";
    private static final String EMPTY = "an-empty-range-starts-unconstrained";
    private static final String MOVES = "choosing-and-clearing-moves-the-limits";
    private static final String LOG = "a-change-reaches-the-fieldset-after-the-range-has-updated";
    private static final String TWO = "two-ranges-on-a-page-are-independent";
    private static final String EARLY_END = "an-empty-start-with-an-end-before-1970-is-not-reversed";

    /**
     * This suite's own scenario, for the one mutant the behaviour scenarios cannot tell apart: without {@code start &&}, an empty start parses to {@code null}, and {@code end < null} compares
     * the end with 0, so only an end before 1970 is then reported. The end's value is set and announced the way the Date Picker does it, since no real input walks a calendar that far.
     */
    private static final DatePickerScenarios.Scenario EARLY_END_SCENARIO = new DatePickerScenarios.Scenario(EARLY_END, List.of("range"), "page", false, false, List.of(
            new DatePickerScenarios.Step("js|(function(){var i=document.querySelector('[data-date-range-end] [data-date-picker-input]');i.value='1969-07-20';"
                    + "i.dispatchEvent(new Event('change',{bubbles:true}))})()", List.of("2:val=1969-07-20", "val=-", "rangeerr=-"))));

    static final List<Mutant> MUTANTS = List.of(
            new Mutant("RM1", "the end's minimum is not set from the start", "            endRoot.dataset.minDate = startInput.value;", "            void 0;", MOVES),
            new Mutant("RM2", "the start's maximum is not set from the end", "            startRoot.dataset.maxDate = endInput.value;", "            void 0;", MOVES),
            new Mutant("RM3", "the end's minimum is not cleared with the start", "            delete endRoot.dataset.minDate;", "            void 0;", MOVES),
            new Mutant("RM4", "the start's maximum is not cleared with the end", "            delete startRoot.dataset.maxDate;", "            void 0;", MOVES),
            new Mutant("RM5", "the end's minimum is the end's own value", "            endRoot.dataset.minDate = startInput.value;", "            endRoot.dataset.minDate = endInput.value;", MOVES),
            new Mutant("RM6", "the error is never shown", "            errorMessage.hidden = !invalid;", "            errorMessage.hidden = true;", BACKWARDS),
            new Mutant("RM7", "the error is never hidden", "            errorMessage.hidden = !invalid;", "            errorMessage.hidden = false;", EMPTY),
            new Mutant("RM8", "the same day is an invalid range", "        return Boolean(start && end && end < start);", "        return Boolean(start && end && end <= start);", SAME_DAY),
            new Mutant("RM9", "an end after the start is an invalid range", "        return Boolean(start && end && end < start);", "        return Boolean(start && end && end > start);", BACKWARDS),
            new Mutant("RM10", "an empty end is an invalid range", "        return Boolean(start && end && end < start);", "        return Boolean(start && end < start);", LOG),
            new Mutant("RM11", "an empty start is an invalid range", "        return Boolean(start && end && end < start);", "        return Boolean(end && end < start);", EARLY_END),
            new Mutant("RM12", "a refused submit does not focus the end", "                endRoot.querySelector(\"[data-date-picker-trigger]\").focus();", "                void 0;", BACKWARDS),
            new Mutant("RM13", "a refused submit focuses the start", "                endRoot.querySelector(\"[data-date-picker-trigger]\").focus();",
                    "                startRoot.querySelector(\"[data-date-picker-trigger]\").focus();", BACKWARDS),
            new Mutant("RM14", "the range is not read at load", "    handleChange();\n}\n\ndocument.addEventListener", "}\n\ndocument.addEventListener", BACKWARDS),
            new Mutant("RM15", "a change of the start is not heard", "    startInput.addEventListener(\"change\", handleChange);", "    void 0;", MOVES),
            new Mutant("RM16", "a change of the end is not heard", "    endInput.addEventListener(\"change\", handleChange);", "    void 0;", MOVES),
            new Mutant("RM17", "only the first range on a page works", "forEach(initDateRangePicker);", "forEach((range, i) => i === 0 && initDateRangePicker(range));", TWO),
            new Mutant("RM18", "the ranges share their limits", "    const startRoot = root.querySelector(\"[data-date-range-start] [data-date-picker]\");",
                    "    const startRoot = document.querySelector(\"[data-date-range-start] [data-date-picker]\");", TWO));

    private static CssMutant css(String id, String what, String find, String replace, String property, String caseKey, String config) {
        return new CssMutant(id, what, find, replace, property, caseKey, config, "");
    }

    /**
     * The page's own row of a Filter Bar, as a narrow flex container: the only place a fieldset's minimum width can be seen (an ordinary block's {@code min-width: auto} computes to 0px). The
     * page's wrapper is raw on both sides (it carries no class), so the row is stated here, for both.
     */
    private static final String NARROW_ROW = "[data-field=\"" + DateRangePickerStates.id(DateRangePickerStates.indexOf("rest-filterbar")) + "\"] > [data-parity=\"raw\"]{display:flex;flex-wrap:nowrap;width:200px}";

    static final List<CssMutant> CSS_MUTANTS = List.of(
            css("RC1", "the fieldset has a border", ".ash-date-range-picker {\n  border: 0 solid;", ".ash-date-range-picker {\n  border: 2px solid;", "border-top-width", "rest-empty", LIGHT),
            css("RC2", "the fieldset has padding", "  padding: 0;\n  min-width: 0;\n}\n\n.ash-date-range-picker__legend", "  padding: 1rem;\n  min-width: 0;\n}\n\n.ash-date-range-picker__legend", "padding-top", "rest-empty", LIGHT),
            new CssMutant("RC3", "the fieldset has its own minimum width (in a narrow row)", "  padding: 0;\n  min-width: 0;\n}\n\n.ash-date-range-picker__legend", "  padding: 0;\n  min-width: auto;\n}\n\n.ash-date-range-picker__legend", "min-width", "rest-filterbar", LIGHT, NARROW_ROW),
            css("RC34", "the fieldset has a style and a color of border of its own", "  border: 0 solid;", "  border-width: 0;", "border-top-color", "rest-empty", LIGHT),
            css("RC4", "the legend has padding", ".ash-date-range-picker__legend {\n  padding: 0;", ".ash-date-range-picker__legend {\n  padding: 2px;", "padding-left", "rest-empty", LIGHT),
            css("RC5", "the pickers are 0.75rem apart in a row", "  gap: var(--ash-space-4);", "  gap: var(--ash-space-3);", "column-gap", "rest-empty", LIGHT),
            css("RC6", "the pickers are 0.75rem apart in a column", "  gap: var(--ash-space-4);", "  gap: var(--ash-space-3);", "row-gap", "rest-range-375", LIGHT),
            css("RC7", "the row is not a flex container", ".ash-date-range-picker__row {\n  display: flex;", ".ash-date-range-picker__row {\n  display: block;", "display", "rest-empty", LIGHT),
            css("RC8", "the stacked row is a row", "  display: flex;\n  flex-direction: column;\n  gap:", "  display: flex;\n  flex-direction: row;\n  gap:", "flex-direction", "rest-range-375", LIGHT),
            css("RC9", "the row starts at 41rem", "@media (min-width: 40rem) {", "@media (min-width: 41rem) {", "flex-direction", "rest-range-640", LIGHT),
            css("RC10", "the row starts at 39rem", "@media (min-width: 40rem) {", "@media (min-width: 39rem) {", "flex-direction", "rest-range-639", LIGHT),
            css("RC11", "the wide row is a column", "    flex-direction: row;", "    flex-direction: column;", "flex-direction", "rest-empty", LIGHT),
            css("RC12", "the cells do not share the row", "    flex: 1;", "    flex: none;", "flex-grow", "rest-empty", LIGHT),
            css("RC13", "a cell has its own minimum width", ".ash-date-range-picker__cell {\n  min-width: 0;", ".ash-date-range-picker__cell {\n  min-width: auto;", "min-width", "rest-empty", LIGHT),
            css("RC14", "the connector shows when stacked", ".ash-date-range-picker__connector {\n  display: none;", ".ash-date-range-picker__connector {\n  display: flex;", "display", "rest-range-375", LIGHT),
            css("RC15", "the connector is a block in a row", "  .ash-date-range-picker__connector {\n    display: flex;", "  .ash-date-range-picker__connector {\n    display: block;", "display", "rest-empty", LIGHT),
            css("RC16", "the connector may shrink", "  display: none;\n  flex-shrink: 0;", "  display: none;\n  flex-shrink: 1;", "flex-shrink", "rest-empty", LIGHT),
            css("RC17", "the connector lays its parts out in a row", "  flex-shrink: 0;\n  flex-direction: column;", "  flex-shrink: 0;\n  flex-direction: row;", "flex-direction", "rest-empty", LIGHT),
            css("RC18", "the spacer shows", "  display: block;\n  visibility: hidden;", "  display: block;\n  visibility: visible;", "visibility", "rest-empty", LIGHT),
            css("RC19", "the spacer's margin", "  margin-bottom: var(--ash-space-2);\n  font-size: 0.875rem;", "  margin-bottom: var(--ash-space-3);\n  font-size: 0.875rem;", "margin-bottom", "rest-empty", LIGHT),
            css("RC20", "the spacer's type size", "  margin-bottom: var(--ash-space-2);\n  font-size: 0.875rem;", "  margin-bottom: var(--ash-space-2);\n  font-size: 1rem;", "font-size", "rest-empty", LIGHT),
            css("RC21", "the spacer's line height", "  line-height: var(--ash-field-leading);", "  line-height: 1.5;", "line-height", "rest-empty", LIGHT),
            css("RC22", "the arrow's row is a block", ".ash-date-range-picker__connector-row {\n  display: flex;", ".ash-date-range-picker__connector-row {\n  display: block;", "display", "rest-empty", LIGHT),
            css("RC23", "the arrow is at the top of its row", "  align-items: center;\n  justify-content: center;", "  align-items: flex-start;\n  justify-content: center;", "align-items", "rest-empty", LIGHT),
            css("RC24", "the arrow is at the left of its row", "  align-items: center;\n  justify-content: center;", "  align-items: center;\n  justify-content: flex-start;", "justify-content", "rest-empty", LIGHT),
            css("RC25", "the arrow's row has a thicker border", "  border: 1px solid transparent;", "  border: 2px solid transparent;", "border-top-width", "rest-empty", LIGHT),
            css("RC26", "the arrow's row has less padding", "  padding-block: var(--ash-space-2);", "  padding-block: 0.25rem;", "padding-top", "rest-empty", LIGHT),
            css("RC27", "the arrow's color in light mode", "  color: var(--color-slate-400, oklch(70.4% 0.04 256.788));\n}", "  color: var(--color-slate-600, oklch(44.6% 0.043 257.281));\n}", "color", "rest-empty", LIGHT),
            css("RC28", "the arrow's color in dark mode", "  color: var(--color-slate-500, oklch(55.4% 0.046 257.417));\n}", "  color: var(--color-slate-300, oklch(86.9% 0.022 252.894));\n}", "color", "rest-empty", DARK),
            css("RC29", "the measure shows", ".ash-date-range-picker__connector-measure {\n  visibility: hidden;", ".ash-date-range-picker__connector-measure {\n  visibility: visible;", "visibility", "rest-empty", LIGHT),
            css("RC30", "the measure has width", "  width: 0;\n  overflow: hidden;", "  width: 1rem;\n  overflow: hidden;", "width", "rest-empty", LIGHT),
            css("RC31", "the measure overflows", "  width: 0;\n  overflow: hidden;", "  width: 0;\n  overflow: visible;", "overflow-x", "rest-empty", LIGHT),
            css("RC32", "the measure's type size", "  font-size: 1rem;\n  line-height: 1.5;\n}", "  font-size: 0.875rem;\n  line-height: 1.5;\n}", "font-size", "rest-empty", LIGHT),
            css("RC33", "the measure's line height", "  font-size: 1rem;\n  line-height: 1.5;\n}", "  font-size: 1rem;\n  line-height: 1;\n}", "line-height", "rest-empty", LIGHT));

    /**
     * Stylesheet mutants the harness itself catches before it can measure: it checks that the real input made the state a case asks for, and a case at a width states which way the row runs
     * there, so a stylesheet that changes which way it runs fails that check, naming it. Such a kill counts when its message names the check.
     */
    private static final java.util.Set<String> STATE_KILLS = java.util.Set.of("RC8", "RC9", "RC10", "RC11");

    /**
     * A border of a visible width is what brings the border-top-style lines of the fieldset back into the measurement (the comparison leaves them out while the width is 0px, as every
     * Tailwind-free suite does), so the one difference a visible border makes is that the two measurements no longer have the same number of lines.
     */
    private static final Map<String, String> ALSO_KILLED_BY = Map.of("RC1", "#lines");

    private static String realScript;
    private static String realCss;
    private static final Map<String, List<String>> SCRIPT_PROBLEMS = new LinkedHashMap<>();
    private static final List<String> SCRIPT_CONTROL = new ArrayList<>();
    private static final Map<String, List<String>> STYLE_DIFFERENCES = new LinkedHashMap<>();
    private static final List<String> STYLE_CONTROL = new ArrayList<>();

    private static String mutate(String real, String id, String find, String replace) {
        int first = real.indexOf(find);
        if (first < 0 || real.indexOf(find, first + 1) >= 0) {
            throw new IllegalStateException(id + ": the text to replace must occur exactly once: " + find);
        }
        return real.replace(find, replace);
    }

    /** {@link #mutate}, within the Date Range Picker's own block of the assembled stylesheet: other components' rules hold some of the same text. */
    private static String mutateCss(String real, String id, String find, String replace) {
        int start = real.indexOf("/* ash-date-range-picker:");
        if (start < 0) {
            throw new IllegalStateException("the assembled stylesheet does not hold date-range-picker.css");
        }
        int end = real.indexOf("\n@layer ", start);
        end = end < 0 ? real.length() : end;
        return real.substring(0, start) + mutate(real.substring(start, end), id, find, replace) + real.substring(end);
    }

    private static DatePickerScenarios.Scenario scenario(String name) {
        if (name.equals(EARLY_END)) {
            return EARLY_END_SCENARIO;
        }
        return DateRangePickerScenarios.all().stream().filter(s -> s.name().equals(name)).findFirst().orElseThrow(() -> new IllegalStateException("no scenario " + name));
    }

    private static List<String> scriptCheck(ParitySession session, CascadeFixtureServer server, String base, String label, DatePickerScenarios.Scenario s) throws Exception {
        String url = server.registerRaw(DateRangePickerBrowser.page(false, s.variants(), s.host(), s.form(), base));
        try (DevToolsSession cdp = DatePickerScenarios.open(session.chrome().executable())) {
            return DatePickerScenarios.unmet(label, s, DatePickerScenarios.run(cdp, url, s, false));
        } catch (IllegalStateException e) {
            // A step could not be driven at all (its target was not there): the scenario failed, and says so by name.
            return List.of(label + " | " + s.name() + " | the scenario could not run: " + e.getMessage());
        }
    }

    /** The legacy measurement of one state in one configuration on the scoped legacy stylesheet, taken once. */
    private static final class Legacy {
        private final Map<String, String> measured = new LinkedHashMap<>();
        private final DevToolsSession cdp;
        private final CascadeFixtureServer server;
        private final String environment;
        private final String base;

        Legacy(DevToolsSession cdp, CascadeFixtureServer server, String environment, String base) {
            this.cdp = cdp;
            this.server = server;
            this.environment = environment;
            this.base = base;
        }

        String of(String config, String caseKey, String page) throws Exception {
            String key = config + " " + caseKey + " " + page;
            if (!measured.containsKey(key)) {
                String url = server.registerRaw(DateRangePickerStates.page(List.of(ParityFrames.ASHLAR, ParityFrames.generated("date-range-picker-legacy-scoped.css")), ParityConfigs.get(config), true, base,
                        true, page + "\n" + environment));
                measured.put(key, DateRangePickerStates.measure(cdp, url, List.of(DateRangePickerStates.indexOf(caseKey))));
            }
            return measured.get(key);
        }
    }

    /** Differences in one state between the scoped legacy rendering and the migrated one with the given stylesheet inlined and the script set at {@code currentBase}. */
    private static List<String> differences(DevToolsSession cdp, CascadeFixtureServer server, Legacy legacy, String environment, String css, String config, String caseKey, String page,
            String currentBase) throws Exception {
        int index = DateRangePickerStates.indexOf(caseKey);
        String url = server.registerRaw(DateRangePickerStates.page(List.of(), ParityConfigs.get(config), false, currentBase, true, css + "\n" + page + "\n" + environment));
        String migrated;
        try {
            migrated = DateRangePickerStates.measure(cdp, url, List.of(index));
        } catch (IllegalStateException e) {
            // The harness checks, before it measures, that its input made the state the case asks for: a mutation that stops that is a difference too, and names itself.
            return List.of(config + " " + caseKey + " | state | " + e.getMessage());
        }
        boolean form = DateRangePickerStates.CASES.get(index).form();
        String id = DateRangePickerStates.id(index) + ":";
        return TextEntryBrowser.differences(config + " " + caseKey, OverlayTailwindFreeTest.comparable(SelectTailwindFreeTest.component(OverlayBrowser.slice(legacy.of(config, caseKey, page), id), form)),
                OverlayTailwindFreeTest.comparable(SelectTailwindFreeTest.component(OverlayBrowser.slice(migrated, id), form)), new LinkedHashMap<>());
    }

    @BeforeAll
    static void run() throws Exception {
        realScript = OverlayBrowser.script("/META-INF/resources/ashlar/js/date-range-picker.js").replace("\r\n", "\n");
        realCss = Files.readString(Path.of(System.getProperty("ashlar.css.generated"))).replace("\r\n", "\n");
        ParitySession session = ParitySession.open("date-range-picker-mutation");
        String environment = ParityFrames.environment(session.generatedDir());
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            String control = server.registerScriptsOverAshlar(Map.of("date-range-picker.js", realScript));
            for (String name : MUTANTS.stream().map(Mutant::scenario).distinct().toList()) {
                SCRIPT_CONTROL.addAll(scriptCheck(session, server, control, "control", scenario(name)));
            }
            for (Mutant m : MUTANTS) {
                String base = server.registerScriptsOverAshlar(Map.of("date-range-picker.js", mutate(realScript, m.id(), m.find(), m.replace())));
                SCRIPT_PROBLEMS.put(m.id(), scriptCheck(session, server, base, m.id(), scenario(m.scenario())));
            }
            String legacyBase = server.registerScriptsOverAshlar(Map.of("date-range-picker.js", DateRangePickerBrowser.legacyScript()));
            String currentBase = server.ashlarScript("");
            try (DevToolsSession cdp = DateRangePickerStates.pinned(new DevToolsSession(session.chrome().executable()))) {
                Legacy legacy = new Legacy(cdp, server, environment, legacyBase);
                List<String> targets = new ArrayList<>();
                CSS_MUTANTS.forEach(m -> targets.add(m.config() + " " + m.caseKey() + (m.page().isEmpty() ? "" : " " + m.page())));
                for (String target : targets.stream().distinct().collect(Collectors.toList())) {
                    String[] t = target.split(" ", 3);
                    STYLE_CONTROL.addAll(differences(cdp, server, legacy, environment, realCss, t[0], t[1], t.length > 2 ? t[2] : "", currentBase));
                }
                for (CssMutant m : CSS_MUTANTS) {
                    STYLE_DIFFERENCES.put(m.id(), differences(cdp, server, legacy, environment, mutateCss(realCss, m.id(), m.find(), m.replace()), m.config(), m.caseKey(), m.page(), currentBase));
                }
            }
        }
        SCRIPT_PROBLEMS.forEach((id, p) -> System.out.println("DATE-RANGE-PICKER-MUTATION " + id + ": " + (p.isEmpty() ? "SURVIVED" : "killed by " + p.size() + " check(s)")));
        STYLE_DIFFERENCES.forEach((id, f) -> System.out.println("DATE-RANGE-PICKER-MUTATION " + id + ": " + (f.isEmpty() ? "SURVIVED" : "killed by " + f.size() + " difference(s)")));
    }

    @Test
    void everyScriptMutantFailsTheScenarioAimedAtIt() {
        List<String> survivors = new ArrayList<>();
        for (Mutant m : MUTANTS) {
            if (SCRIPT_PROBLEMS.get(m.id()).stream().noneMatch(f -> f.startsWith(m.id() + " | " + m.scenario() + " | "))) {
                survivors.add(m.id() + " (" + m.what() + ") was not caught by " + m.scenario());
            }
        }
        assertEquals(List.of(), survivors);
        assertEquals(MUTANTS.size(), SCRIPT_PROBLEMS.size());
    }

    @Test
    void theUnbrokenScriptServedTheSameWayPassesEveryScenarioTheMutantsAreRunAgainst() {
        assertEquals(List.of(), SCRIPT_CONTROL);
    }

    @Test
    void everyStylesheetMutantBreaksTheMeasuredPropertyInTheStateAimedAt() {
        List<String> wrong = new ArrayList<>();
        for (CssMutant m : CSS_MUTANTS) {
            if (STYLE_DIFFERENCES.get(m.id()).stream().noneMatch(f -> f.contains(" | " + m.property() + " | ")
                    || (STATE_KILLS.contains(m.id()) && f.contains(" | state | ") && f.contains("row-direction"))
                    || (ALSO_KILLED_BY.containsKey(m.id()) && f.contains(" | " + ALSO_KILLED_BY.get(m.id()) + " | ")))) {
                wrong.add(m.id() + " (" + m.what() + ") did not change " + m.property() + "; it changed: "
                        + STYLE_DIFFERENCES.get(m.id()).stream().map(f -> f.length() > 160 ? f.substring(0, 160) : f).limit(6).toList());
            }
        }
        assertEquals(List.of(), wrong);
    }

    @Test
    void theUnbrokenStylesheetInlinedTheSameWayDiffersFromTheLegacyRenderingNowhere() {
        assertEquals(List.of(), STYLE_CONTROL.size() > 30 ? STYLE_CONTROL.subList(0, 30) : STYLE_CONTROL);
    }

    @Test
    void everyMutationAppliesToExactlyOnePlace() {
        for (Mutant m : MUTANTS) {
            assertFalse(mutate(realScript, m.id(), m.find(), m.replace()).equals(realScript), m.id());
        }
        for (CssMutant m : CSS_MUTANTS) {
            assertFalse(mutateCss(realCss, m.id(), m.find(), m.replace()).equals(realCss), m.id());
        }
        assertTrue(MUTANTS.size() >= 18 && CSS_MUTANTS.size() >= 34);
    }
}
