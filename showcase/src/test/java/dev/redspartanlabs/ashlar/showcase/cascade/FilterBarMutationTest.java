package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * NEGATIVE CONTROLS for the migrated Filter Bar: deliberately broken variants of {@code filter-bar.css} (within the assembled {@code ashlar.css}) and of the template's markup, each measured in a
 * real browser against the frozen rendering exactly as {@link FilterBarTailwindFreeTest} does, in the state the fault is for. Each must be KILLED for the intended reason: a difference in the
 * property it breaks. The unbroken stylesheet and markup, served the same way, must show no difference in any of those states: that is what makes each kill a property of the mutation.
 */
class FilterBarMutationTest {

    record CssMutant(String id, String what, String find, String replace, String property, String state, int width) {
    }

    private static final String RULE_MARGIN = ".ash-filter-bar > .ash-filter-bar__row > * {";
    private static final String RULE_STACKED = ".ash-filter-bar > .ash-filter-bar__row > :not(button) {\n  width: 100%;";
    private static final String RULE_WIDE = ".ash-filter-bar > .ash-filter-bar__row > :not(button) {\n    width: 12rem;";

    static final List<CssMutant> CSS_MUTANTS = List.of(
            new CssMutant("FB1", "the fieldset has a margin", "  margin: 0;\n  border: 0 solid;", "  margin: 1px;\n  border: 0 solid;", "margin-top", "quick", 1280),
            new CssMutant("FB2", "the fieldset has a border", "  margin: 0;\n  border: 0 solid;", "  margin: 0;\n  border: 2px solid;", "border-top-width", "quick", 1280),
            new CssMutant("FB3", "the fieldset has padding", "  padding: 0;\n  min-width: 0;", "  padding: 1rem;\n  min-width: 0;", "padding-top", "quick", 1280),
            new CssMutant("FB4", "the fieldset keeps its own minimum width", "  padding: 0;\n  min-width: 0;\n", "  padding: 0;\n", "min-width", "overflow", 1280),
            new CssMutant("FB5", "the row is not a flex container", ".ash-filter-bar__row {\n  display: flex;", ".ash-filter-bar__row {\n  display: block;", "display", "full-row", 1280),
            new CssMutant("FB6", "the row does not wrap", "  flex-wrap: wrap;", "  flex-wrap: nowrap;", "flex-wrap", "full-row", 375),
            new CssMutant("FB7", "the row is aligned to the top", "  align-items: flex-end;", "  align-items: flex-start;", "align-items", "full-row", 1280),
            new CssMutant("FB8", "the gap is 1rem", "  gap: var(--ash-space-3);", "  gap: var(--ash-space-4);", "column-gap", "full-row", 1280),
            new CssMutant("FB9", "the margin rule is no more specific than nothing", RULE_MARGIN, ":where(.ash-filter-bar > .ash-filter-bar__row) > * {", "margin-bottom", "full-row", 1280),
            new CssMutant("FB10", "a direct child keeps a margin", "  margin-bottom: 0;", "  margin-bottom: 1px;", "margin-bottom", "fields-choice", 1280),
            new CssMutant("FB11", "stacked fields are not the row's width", RULE_STACKED, RULE_STACKED.replace("100%", "auto"), "width", "full-row", 375),
            new CssMutant("FB12", "the column is 11rem", RULE_WIDE, RULE_WIDE.replace("12rem", "11rem"), "width", "full-row", 1280),
            new CssMutant("FB13", "a button is sized like a field", RULE_WIDE, RULE_WIDE.replace(":not(button)", "*"), "width", "full-row", 1280),
            new CssMutant("FB14", "the column starts at 41rem", "@media (min-width: 40rem) {", "@media (min-width: 41rem) {", "width", "quick", 640),
            new CssMutant("FB15", "the column starts at 39rem", "@media (min-width: 40rem) {", "@media (min-width: 39rem) {", "width", "quick", 639));

    record MarkupMutant(String id, String what, UnaryOperator<String> mutate, String property) {
    }

    static final List<MarkupMutant> MARKUP_MUTANTS = List.of(
            new MarkupMutant("FM1", "the row has no class", h -> h.replace("class=\"ash-filter-bar__row\"", "class=\"\""), "display"),
            new MarkupMutant("FM2", "the legend is not hidden", h -> h.replace("<legend class=\"ash-sr-only\">", "<legend>"), "position"),
            // FM3 is judged by the accessibility tree, not by style: a span looks the same hidden, and names nothing.
            new MarkupMutant("FM3", "the name is not a legend", h -> h.replaceAll("<legend ([^>]*)>([^<]*)</legend>", "<span $1>$2</span>"), "group name"));

    private static final Map<String, List<String>> FOUND = new LinkedHashMap<>();
    private static final List<String> CONTROL = new ArrayList<>();
    private static List<String> names;
    private static List<String> brokenNames;

    private static String mutate(String real, String id, String find, String replace) {
        int first = real.indexOf(find);
        if (first < 0 || real.indexOf(find, first + 1) >= 0) {
            throw new IllegalStateException(id + ": the text to replace must occur exactly once: " + find);
        }
        return real.replace(find, replace);
    }

    /** {@link #mutate}, within the Filter Bar's own block of the assembled stylesheet. */
    private static String mutateCss(String real, String id, String find, String replace) {
        int start = real.indexOf("/* ash-filter-bar:");
        if (start < 0) {
            throw new IllegalStateException("the assembled stylesheet does not hold filter-bar.css");
        }
        int end = real.indexOf("\n@layer ", start);
        end = end < 0 ? real.length() : end;
        return real.substring(0, start) + mutate(real.substring(start, end), id, find, replace) + real.substring(end);
    }

    private static List<String> compare(DevToolsSession cdp, String referenceUrl, String currentUrl, String where, int state, int width) throws Exception {
        String reference = FilterBarStates.measure(cdp, referenceUrl, width, List.of(state));
        String current = FilterBarStates.measure(cdp, currentUrl, width, List.of(state));
        return TextEntryBrowser.differences(where, withoutBorderStyle(FilterBarStates.clipLines(reference, false)), withoutBorderStyle(FilterBarStates.clipLines(current, false)),
                new LinkedHashMap<>());
    }

    /**
     * {@code border-top-style} is left out of BOTH sides: it paints nothing without a width, which is compared. {@link OverlayTailwindFreeTest#comparable} leaves it out of each side by that side's own
     * width, so a mutant that adds a border would be reported as a different line count and not as the width it broke.
     */
    private static String withoutBorderStyle(String measurement) {
        return measurement.lines().filter(l -> !l.contains("\tborder-top-style\t")).collect(java.util.stream.Collectors.joining("\n"));
    }

    private static List<String> groupNames(DevToolsSession cdp, String url) throws Exception {
        FilterBarStates.load(cdp, url, 1280);
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"role\":\\{\"type\":\"role\",\"value\":\"group\"\\}.{0,300}?\"name\":\\{\"type\":\"computedString\",\"value\":\"([^\"]*)\"")
                .matcher(cdp.call("Accessibility.getFullAXTree", "{}"));
        List<String> found = new ArrayList<>();
        while (m.find()) {
            found.add(m.group(1));
        }
        return found;
    }

    @BeforeAll
    static void run() throws Exception {
        ParitySession session = ParitySession.open("filter-bar-mutations");
        String realCss = Files.readString(Path.of(System.getProperty("ashlar.css.generated")), StandardCharsets.UTF_8).replace("\r\n", "\n");
        String environment = ParityFrames.environment(session.generatedDir());
        ParityConfigs.Config config = ParityConfigs.get("light/none");
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            String scripts = server.ashlarScript("");
            List<String> scoped = List.of(ParityFrames.ASHLAR, ParityFrames.generated("filter-bar-legacy-scoped.css"));
            try (DevToolsSession cdp = FilterBarStates.pinned(new DevToolsSession(session.chrome().executable()))) {
                for (CssMutant mutant : CSS_MUTANTS) {
                    int state = FilterBarStates.indexOf(mutant.state());
                    String reference = server.registerRaw(FilterBarStates.page(scoped, config, true, scripts, List.of(state), true, environment, ""));
                    String unbroken = server.registerRaw(FilterBarStates.page(List.of(), config, false, scripts, List.of(state), false, environment, realCss));
                    String broken = server.registerRaw(FilterBarStates.page(List.of(), config, false, scripts, List.of(state), false, environment,
                            mutateCss(realCss, mutant.id(), mutant.find(), mutant.replace())));
                    CONTROL.addAll(compare(cdp, reference, unbroken, mutant.id() + " control", state, mutant.width()));
                    FOUND.put(mutant.id(), compare(cdp, reference, broken, mutant.id(), state, mutant.width()));
                }
                int quick = FilterBarStates.indexOf("quick");
                String reference = server.registerRaw(FilterBarStates.page(scoped, config, true, scripts, List.of(quick), true, environment, ""));
                String realPage = FilterBarStates.page(List.of(ParityFrames.ASHLAR), config, false, scripts, List.of(quick), false, environment, "");
                names = groupNames(cdp, server.registerRaw(realPage));
                for (MarkupMutant mutant : MARKUP_MUTANTS) {
                    String html = mutant.mutate().apply(realPage);
                    if (html.equals(realPage)) {
                        throw new IllegalStateException(mutant.id() + " changed nothing");
                    }
                    String url = server.registerRaw(html);
                    if (mutant.id().equals("FM3")) {
                        brokenNames = groupNames(cdp, url);
                    } else {
                        FOUND.put(mutant.id(), compare(cdp, reference, url, mutant.id(), quick, 1280));
                    }
                }
            }
        }
    }

    @Test
    void theUnbrokenStylesheetShowsNoDifference() {
        assertEquals(List.of(), CONTROL);
    }

    @Test
    void everyStylesheetMutantIsKilledForTheIntendedReason() {
        List<String> survivors = new ArrayList<>();
        for (CssMutant mutant : CSS_MUTANTS) {
            if (FOUND.get(mutant.id()).stream().noneMatch(f -> f.contains("| " + mutant.property() + " |"))) {
                survivors.add(mutant.id() + " " + mutant.what() + ": " + FOUND.get(mutant.id()).stream().limit(4).toList());
            }
        }
        assertEquals(List.of(), survivors);
    }

    @Test
    void everyMarkupMutantIsKilledForTheIntendedReason() {
        for (MarkupMutant mutant : MARKUP_MUTANTS) {
            if (mutant.id().equals("FM3")) {
                assertEquals(List.of("Quick filters"), names, "the real markup names its group");
                assertEquals(List.of(), brokenNames.stream().filter("Quick filters"::equals).toList(), mutant.what());
            } else {
                assertTrue(FOUND.get(mutant.id()).stream().anyMatch(f -> f.contains("| " + mutant.property() + " |")), mutant.id() + " " + mutant.what() + ": " + FOUND.get(mutant.id()).stream().limit(4).toList());
            }
        }
    }

    @Test
    void thereAreEighteenMutants() {
        assertEquals(15, CSS_MUTANTS.size());
        assertEquals(3, MARKUP_MUTANTS.size());
        assertEquals(17, FOUND.size());
    }
}
