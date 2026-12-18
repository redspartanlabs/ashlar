package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Computed-style and box parity WITHOUT Tailwind: the twelve states of {@link FilterBarStates} at 375 and 1280 pixels in the four configurations of {@link ParityConfigs#reduced()}, the frozen
 * wrapper on Ashlar's stylesheet and the scoped legacy stylesheet (the wrapper's own utilities and the few preflight rules they relied on) against the real template on Ashlar's stylesheet alone.
 * That is the proof that the migrated Filter Bar needs nothing from Tailwind. The scoped stylesheet is checked against the full legacy oracle on everything it stands in for: the wrapper's three
 * elements, and each direct child's margin and size.
 */
class FilterBarTailwindFreeTest {

    private static final List<String> FINDINGS = new ArrayList<>();
    private static final List<String> CLIP_FINDINGS = new ArrayList<>();
    private static final List<String> SCOPED_VS_FULL = new ArrayList<>();
    private static final Map<String, Integer> APPLIED = new LinkedHashMap<>();
    private static int comparisons;
    private static int standInLines;

    /** What the scoped stylesheet stands in for: the wrapper's elements in full, and the margin and box of each direct child. */
    private static final String STAND_IN = """
            (function () {
              var out = [];
              [].forEach.call(document.querySelectorAll('[data-field] fieldset:not([data-date-range-picker]):not(.ash-radio-group)'), function (f, b) {
                var legend = f.querySelector(':scope > legend'), row = legend.nextElementSibling;
                [['fieldset', f], ['legend', legend], ['row', row]].forEach(function (p) {
                  var s = getComputedStyle(p[1]), r = p[1].getBoundingClientRect();
                  ['display', 'position', 'flex-wrap', 'align-items', 'row-gap', 'column-gap', 'margin-top', 'margin-right', 'margin-bottom', 'margin-left', 'padding-top', 'padding-right', 'padding-bottom',
                    'padding-left', 'border-top-width', 'min-width', 'width', 'height', 'clip-path', 'overflow-x', 'white-space'].forEach(function (n) { out.push(b + ' ' + p[0] + ' ' + n + ' ' + s.getPropertyValue(n)); });
                  out.push(b + ' ' + p[0] + ' box ' + [r.x, r.y, r.width, r.height].join(','));
                });
                [].filter.call(row.children, function (k) { return k.tagName !== 'SCRIPT'; }).forEach(function (k, n) {
                  var s = getComputedStyle(k), r = k.getBoundingClientRect();
                  out.push(b + ' child' + n + ' ' + [s.marginTop, s.marginBottom, s.width, r.x, r.y, r.width, r.height].join(' '));
                });
              });
              return out.join('\\n');
            })()
            """;

    private static String standIn(DevToolsSession cdp, String url, int width) throws Exception {
        FilterBarStates.load(cdp, url, width);
        DatePickerStates.settle(cdp);
        return cdp.evaluate(STAND_IN);
    }

    @BeforeAll
    static void run() throws Exception {
        ParitySession session = ParitySession.open("filter-bar-tailwind-free");
        String environment = ParityFrames.environment(session.generatedDir());
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            String scripts = server.ashlarScript("");
            List<Integer> states = FilterBarStates.all();
            for (ParityConfigs.Config config : ParityConfigs.reduced()) {
                List<String> scopedSheets = List.of(ParityFrames.ASHLAR, ParityFrames.generated("filter-bar-legacy-scoped.css"));
                String scopedUrl = server.registerRaw(FilterBarStates.page(scopedSheets, config, true, scripts, states, true, environment, ""));
                String ashlarUrl = server.registerRaw(FilterBarStates.page(List.of(ParityFrames.ASHLAR), config, false, scripts, states, false, environment, ""));
                // The stand-in check is made on one page environment for both: the full oracle brings its own.
                String fullUrl = server.registerRaw(FilterBarStates.page(FilterBarBrowser.sheets(true), config, true, scripts, states, true, environment, ""));
                try (DevToolsSession cdp = FilterBarStates.pinned(new DevToolsSession(session.chrome().executable()))) {
                    for (int width : FilterBarStates.SWEEP_WIDTHS) {
                        String full = standIn(cdp, fullUrl, width);
                        String narrow = standIn(cdp, scopedUrl, width);
                        standInLines += (int) narrow.lines().count();
                        if (!full.equals(narrow)) {
                            List<String> a = full.lines().toList();
                            List<String> b = narrow.lines().toList();
                            for (int i = 0; i < Math.max(a.size(), b.size()) && SCOPED_VS_FULL.size() < 40; i++) {
                                String x = i < a.size() ? a.get(i) : "-";
                                String y = i < b.size() ? b.get(i) : "-";
                                if (!x.equals(y)) {
                                    SCOPED_VS_FULL.add(config.id() + " " + width + " full: " + x + " | scoped: " + y);
                                }
                            }
                        }
                        String scoped = FilterBarStates.measure(cdp, scopedUrl, width, states);
                        String ashlar = FilterBarStates.measure(cdp, ashlarUrl, width, states);
                        for (int i : states) {
                            comparisons++;
                            String where = config.id() + " " + width + " " + FilterBarStates.CASES.get(i).key();
                            String l = OverlayBrowser.slice(scoped, FilterBarStates.id(i) + ":");
                            String c = OverlayBrowser.slice(ashlar, FilterBarStates.id(i) + ":");
                            FINDINGS.addAll(TextEntryBrowser.differences(where, OverlayTailwindFreeTest.comparable(FilterBarStates.clipLines(l, false)),
                                    OverlayTailwindFreeTest.comparable(FilterBarStates.clipLines(c, false)), APPLIED));
                            CLIP_FINDINGS.addAll(FilterBarParityTest.clipDifferences(where, FilterBarStates.clipLines(l, true), FilterBarStates.clipLines(c, true)));
                        }
                    }
                }
            }
        }
    }

    @Test
    void everyStateComputesTheSameWithoutTailwind() {
        assertEquals(List.of(), FINDINGS.size() > 60 ? FINDINGS.subList(0, 60) : FINDINGS);
        assertEquals(List.of(), CLIP_FINDINGS);
    }

    @Test
    void theScopedLegacyStylesheetIsAFaithfulStandInForTheFullLegacyOracle() {
        assertEquals(List.of(), SCOPED_VS_FULL);
        assertTrue(standInLines > 2000, "compared lines: " + standInLines);
    }

    @Test
    void theComparisonIsNotVacuous() {
        assertEquals(4 * 12 * 2, comparisons);
        assertTrue(Set.of("invisible-shadow-layers").containsAll(APPLIED.keySet()), APPLIED.toString());
    }
}
