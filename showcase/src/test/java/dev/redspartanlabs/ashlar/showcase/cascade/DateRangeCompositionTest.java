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
 * The Date Range Picker is two Date Pickers, so what changes in the Date Picker shows there, and its own wrapper was migrated after them. This suite, frozen before either migration, holds the
 * whole range to what it did then:
 *
 * <ul>
 *   <li>behavior: each calendar's limits follow the other's value, the range error shows for a range that arrives backwards, submit is refused with focus on the end trigger;</li>
 *   <li>alignment and painting: in all 22 configurations, the positions of the labels, triggers, connector icon, error and open calendar, and a byte-exact screenshot, of the legacy rendering
 *       (frozen markup and scripts on the oracle stylesheet) against the current one; and the connector icon is centered on the triggers.</li>
 * </ul>
 */
class DateRangeCompositionTest {

    private static DatePickerScenarios.Step s(String action, String... expect) {
        return new DatePickerScenarios.Step(action, List.of(expect));
    }

    private static DatePickerScenarios.Scenario sc(String name, String variant, boolean form, DatePickerScenarios.Step... steps) {
        return new DatePickerScenarios.Scenario(name, List.of(variant), "page", form, false, List.of(steps));
    }

    private static final String START = "#c1s-trigger";
    private static final String END = "#c1e-trigger";

    private static String cell(String picker, int n) {
        return "#c1" + picker + "-panel [data-date-picker-days] > button:nth-of-type(" + n + ")";
    }

    private static final List<DatePickerScenarios.Scenario> SCENARIOS = List.of(
            sc("each-calendar-is-limited-by-the-other-value", "rangeselected", false,
                    s("click|" + START, "panel=shown", "off=19-31", "2:panel=none", "rangeerr=-"),
                    s("key|Escape", "panel=none"),
                    s("click|" + END, "2:panel=shown", "2:off=1-7", "panel=none")),
            sc("choosing-and-clearing-moves-the-limits", "range", false,
                    s("click|" + START, "off=-"),
                    s("click|" + cell("s", 10), "val=2026-12-10", "2:min=2026-12-10", "changes=1"),
                    s("click|" + END, "2:off=1-9"),
                    s("hclick|" + cell("e", 12), "2:val=2026-12-12", "max=2026-12-12", "rangeerr=-"),
                    s("click|" + START, "off=13-31"),
                    s("key|Escape"),
                    s("click|#c1e-trigger ~ [data-date-picker-clear]", "2:val=-", "max=-"),
                    s("click|" + START, "off=-")),
            sc("a-required-range-reports-each-picker", "rangerequired", true,
                    s("click|#submit", "err=shown:Please select a date.", "2:err=shown:Please select a date.", "inv=true", "2:inv=true", "rangeerr=-"),
                    s("click|" + START),
                    s("key|Enter", "val=2026-12-16", "err=-", "2:err=shown:Please select a date.")),
            sc("a-range-that-arrives-backwards-is-reported-and-refused", "rangebackwards", true,
                    s("none", "rangeerr=shown:End date must be on or after the start date.", "val=2026-12-18", "2:val=2026-12-08"),
                    s("click|#submit", "rangeerr=shown:End date must be on or after the start date.", "focus=c1e-trigger"),
                    s("click|#c1e-trigger ~ [data-date-picker-clear]", "rangeerr=-", "2:val=-")));

    /** A picture: the variant, and the input that makes the state. */
    private record Shot(String key, String variant, List<String> actions) {
    }

    private static final List<Shot> SHOTS = List.of(
            new Shot("empty", "range", List.of()),
            new Shot("selected", "rangeselected", List.of()),
            new Shot("backwards-with-help", "rangebackwards", List.of()),
            new Shot("end-calendar-open", "rangeselected", List.of("click|" + END)),
            new Shot("start-calendar-open", "range", List.of("click|" + START)));

    /** The boxes of the parts, in document order, and how far the connector icon's center is from each trigger's center. */
    private static final String GEOMETRY = """
            (function () {
              function box(e) { var r = e.getBoundingClientRect(); return [r.x, r.y, r.width, r.height].map(function (v) { return Math.round(v * 100) / 100; }).join(','); }
              var root = document.querySelector('[data-date-range-picker]');
              var out = [].map.call(root.querySelectorAll('legend,label,[data-date-picker-trigger],[data-date-picker-value],[data-date-picker-clear],[data-date-picker-panel],[data-date-range-error],p,svg'),
                function (e) { return e.tagName.toLowerCase() + ':' + box(e); });
              var t = root.querySelectorAll('[data-date-picker-trigger]');
              var icon = root.querySelector('[data-date-range-start] + div svg').getBoundingClientRect();
              var offsets = [].map.call(t, function (e) { var r = e.getBoundingClientRect(); return Math.abs((icon.y + icon.height / 2) - (r.y + r.height / 2)) < 0.51; });
              return out.join(';') + '|centered=' + offsets.join(',');
            })()
            """;

    private static Map<String, List<String>> legacy;
    private static Map<String, List<String>> current;
    private static final List<String> GEOMETRY_DIFFERENCES = new ArrayList<>();
    private static final List<String> PIXEL_DIFFERENCES = new ArrayList<>();
    private static final List<String> OFF_CENTER = new ArrayList<>();
    private static int pictures;

    private static String page(ParityConfigs.Config config, List<String> sheets, boolean legacyRendering, String variant, String base) throws Exception {
        StringBuilder links = new StringBuilder();
        sheets.forEach(href -> links.append("<link rel=\"stylesheet\" href=\"").append(href).append("\">"));
        if (config.skin() != null) {
            links.append("<link rel=\"stylesheet\" href=\"/css/theme-").append(config.skin()).append(".css\">");
        }
        String skin = config.skin() == null ? "" : " data-skin=\"" + config.skin() + "\"";
        return "<!doctype html><html data-theme=\"" + config.theme() + "\"" + skin + "><head><meta charset=\"utf-8\">" + links + "<script>" + DatePickerBrowser.CLOCK + "</script>"
                + "<style>*,*::before,*::after{transition:none !important}</style></head><body style=\"margin:8px;width:700px\"><div data-shot style=\"height:620px;padding:6px\">"
                + OverlayBrowser.withScripts(DatePickerBrowser.markup(legacyRendering, variant, "c1"), base) + "</div></body></html>";
    }

    /** The geometry and the picture of one state. */
    private static String[] take(DevToolsSession cdp, String url, Shot shot) throws Exception {
        DatePickerStates.load(cdp, url);
        DatePickerBrowser.perform(cdp, "leave");
        for (String action : shot.actions()) {
            DatePickerBrowser.perform(cdp, action);
        }
        DatePickerBrowser.perform(cdp, "leave");
        DatePickerStates.settle(cdp);
        String geometry = cdp.evaluate(GEOMETRY);
        String box = cdp.evaluate("(function(){var b=document.querySelector('[data-shot]').getBoundingClientRect();return JSON.stringify({x:b.x,y:b.y,width:b.width,height:b.height})})()");
        String response = cdp.call("Page.captureScreenshot", "{\"clip\":" + box.replace("}", ",\"scale\":1}") + "}");
        int at = response.indexOf("\"data\":\"");
        return new String[] {geometry, response.substring(at + 8, response.indexOf('"', at + 8))};
    }

    @BeforeAll
    static void run() throws Exception {
        ParitySession session = ParitySession.open("date-range-composition");
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            legacy = DatePickerScenarios.runAll(session, server, true, SCENARIOS, false);
            current = DatePickerScenarios.runAll(session, server, false, SCENARIOS, false);
            String legacyBase = server.registerScriptsOverAshlar(Map.of("date-picker.js", DatePickerBrowser.legacyScript(), "date-range-picker.js", DateRangePickerBrowser.legacyScript()));
            String currentBase = server.ashlarScript("");
            try (DevToolsSession cdp = DatePickerStates.pinned(DatePickerPixelTest.pixelBrowser(session.chrome().executable()))) {
                for (ParityConfigs.Config config : ParityConfigs.all()) {
                    for (Shot shot : SHOTS) {
                        String[] before = take(cdp, server.registerRaw(page(config, List.of(ParityFrames.generated("date-picker-oracle.css")), true, shot.variant(), legacyBase)), shot);
                        String[] after = take(cdp, server.registerRaw(page(config, List.of(ParityFrames.APP), false, shot.variant(), currentBase)), shot);
                        pictures++;
                        String where = config.id() + " " + shot.key();
                        if (!before[0].equals(after[0])) {
                            GEOMETRY_DIFFERENCES.add(where + "\n  legacy:  " + before[0] + "\n  current: " + after[0]);
                        }
                        if (!before[1].equals(after[1])) {
                            PIXEL_DIFFERENCES.add(where);
                        }
                        if (!before[0].endsWith("|centered=true,true") || !after[0].endsWith("|centered=true,true")) {
                            OFF_CENTER.add(where);
                        }
                    }
                }
            }
        }
    }

    @Test
    void theRangeBehavesAsItDidBefore() {
        List<String> problems = new ArrayList<>();
        Map<String, List<String>> differing = new LinkedHashMap<>();
        for (DatePickerScenarios.Scenario scenario : SCENARIOS) {
            problems.addAll(DatePickerScenarios.unmet("legacy", scenario, legacy.get(scenario.name())));
            problems.addAll(DatePickerScenarios.unmet("current", scenario, current.get(scenario.name())));
            if (!legacy.get(scenario.name()).equals(current.get(scenario.name()))) {
                differing.put(scenario.name(), current.get(scenario.name()));
            }
        }
        assertEquals(List.of(), problems);
        assertTrue(differing.isEmpty(), "the two renderings differ in " + differing);
    }

    @Test
    void thePartsOfTheRangeAreWhereTheyWereAndTheConnectorIsCentered() {
        assertEquals(List.of(), GEOMETRY_DIFFERENCES);
        assertEquals(List.of(), OFF_CENTER);
        assertEquals(22 * SHOTS.size(), pictures);
    }

    @Test
    void theRangeIsPaintedByteForByteAsItWas() {
        assertEquals(List.of(), PIXEL_DIFFERENCES);
    }
}
