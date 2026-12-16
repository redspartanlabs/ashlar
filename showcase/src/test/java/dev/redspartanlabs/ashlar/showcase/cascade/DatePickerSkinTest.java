package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * The colors of the Date Picker's value text and trigger in all 22 configurations, by how the state was REACHED: rendered by the server (empty, with a value, disabled), or made by the user
 * (a date chosen on an empty picker, a value cleared, chosen and then cleared). Recorded from the legacy rendering before the CSS migration ({@code date-picker-skin-baseline.txt}).
 *
 * <p>The legacy rendering's colors depend on history in dark mode, which is the defect the migration corrects (D-P1). The two server-rendered states, empty and with a value, are the intended
 * appearance; this suite states the legacy history dependence as facts, so the record shows what is wrong and where.
 *
 * <p>The migrated rendering must paint the recorded colors in every state and configuration EXCEPT the D-P1 lines, which it must paint as the equivalent server-rendered state: a date chosen on
 * an empty picker as a date the server rendered (the eleven dark configurations), and, with no skin in dark mode, a cleared value as a picker that never had one. Those twelve lines are the whole
 * approved difference, and the suite fails if there is one more or one fewer. Screenshots state the same in pixels: in the migrated rendering a state looks the same however it was reached.
 *
 * <p>Each color is the computed value normalized to sRGB through a canvas.
 */
class DatePickerSkinTest {

    /** A state: the variant rendered by the server, and the trusted input that follows. */
    private record Subject(String name, String variant, List<String> actions) {
    }

    private static final List<String> CHOOSE = List.of("click|#{i}-trigger", "key|Enter");
    private static final String CLEAR = "click|[data-subject=\"{i}\"] [data-date-picker-clear]";

    private static final List<Subject> SUBJECTS = List.of(
            new Subject("empty", "basic", List.of()),
            new Subject("selected", "selected", List.of()),
            new Subject("chosen-from-empty", "basic", CHOOSE),
            new Subject("cleared", "selected", List.of(CLEAR)),
            new Subject("chosen-then-cleared", "basic", List.of(CHOOSE.get(0), CHOOSE.get(1), CLEAR)),
            new Subject("disabled", "disabled", List.of()),
            new Subject("disabled-selected", "disabledselected", List.of()),
            new Subject("range-empty", "range", List.of()),
            new Subject("range-selected", "rangeselected", List.of()));

    private static final String MEASURE = """
            (function () {
              var c = document.createElement('canvas').getContext('2d', { willReadFrequently: true });
              function rgb(v) { c.clearRect(0, 0, 1, 1); c.fillStyle = '#000'; c.fillStyle = v; c.fillRect(0, 0, 1, 1); var d = c.getImageData(0, 0, 1, 1).data; return 'rgba(' + d[0] + ',' + d[1] + ',' + d[2] + ',' + d[3] + ')'; }
              var out = [];
              [].forEach.call(document.querySelectorAll('[data-subject]'), function (s) {
                [['value', '[data-date-picker-value]'], ['control', '[data-date-picker-trigger]']].forEach(function (h) {
                  [].forEach.call(s.querySelectorAll(h[1]), function (e, i) {
                    var st = getComputedStyle(e);
                    out.push(s.dataset.name + ' ' + h[0] + (i ? '#' + i : '') + ' color=' + rgb(st.color) + ' background=' + rgb(st.backgroundColor) + ' border=' + rgb(st.borderTopColor));
                  });
                });
              });
              return out.join('\\n');
            })()
            """;

    private static String recorded;
    private static String actual;
    private static String migrated;
    /** "config rendering comparison" for every pair of pictures that differ. */
    private static final List<String> UNEQUAL_PICTURES = new ArrayList<>();
    private static int pictureConfigs;

    /** Pairs that must look the same: a state the user made, and the same state as the server renders it. */
    private static final List<Subject> PICTURES = List.of(
            new Subject("today", "today", List.of()),
            new Subject("chosen-today", "basic", List.of("click|#{i}-trigger", "click|#{i}-panel [data-date-picker-today]")),
            new Subject("empty", "basic", List.of()),
            new Subject("cleared", "today", List.of(CLEAR)));
    /** "config subject part" to the measured colors. */
    private static final Map<String, String> VALUES = new LinkedHashMap<>();

    private static String page(ParityConfigs.Config config, List<String> sheets, boolean legacy, String base) throws Exception {
        return page(config, sheets, legacy, base, SUBJECTS);
    }

    private static String page(ParityConfigs.Config config, List<String> sheets, boolean legacy, String base, List<Subject> subjects) throws Exception {
        StringBuilder links = new StringBuilder();
        sheets.forEach(href -> links.append("<link rel=\"stylesheet\" href=\"").append(href).append("\">"));
        if (config.skin() != null) {
            links.append("<link rel=\"stylesheet\" href=\"/css/theme-").append(config.skin()).append(".css\">");
        }
        String skin = config.skin() == null ? "" : " data-skin=\"" + config.skin() + "\"";
        StringBuilder body = new StringBuilder();
        for (int i = 0; i < subjects.size(); i++) {
            Subject s = subjects.get(i);
            body.append("<div data-subject=\"k").append(i).append("\" data-name=\"").append(s.name()).append("\" style=\"margin-bottom:24px\">")
                    .append(DatePickerBrowser.markup(legacy, s.variant(), "k" + i)).append("</div>");
        }
        return "<!doctype html><html data-theme=\"" + config.theme() + "\"" + skin + "><head><meta charset=\"utf-8\">" + links + "<script>" + DatePickerBrowser.CLOCK + "</script>"
                + "<style>*,*::before,*::after{transition:none !important}</style></head><body style=\"margin:8px;width:600px\">" + OverlayBrowser.withScripts(body.toString(), base) + "</body></html>";
    }

    private static String measure(DevToolsSession cdp, String url) throws Exception {
        DatePickerStates.load(cdp, url);
        for (int i = 0; i < SUBJECTS.size(); i++) {
            for (String action : SUBJECTS.get(i).actions()) {
                DatePickerBrowser.perform(cdp, action.replace("{i}", "k" + i));
            }
            DatePickerStates.undo(cdp);
        }
        DatePickerStates.settle(cdp);
        return cdp.evaluate(MEASURE);
    }

    /** A screenshot of each of the four pictured subjects, after its input, by name. */
    private static Map<String, String> pictures(DevToolsSession cdp, String url) throws Exception {
        DatePickerStates.load(cdp, url);
        Map<String, String> out = new LinkedHashMap<>();
        for (int i = 0; i < PICTURES.size(); i++) {
            cdp.evaluate("(function(){document.querySelector('[data-subject=\"k" + i + "\"]').scrollIntoView({block:'center'});return 'ok'})()");
            for (String action : PICTURES.get(i).actions()) {
                DatePickerBrowser.perform(cdp, action.replace("{i}", "k" + i));
            }
            DatePickerStates.undo(cdp);
            DatePickerStates.settle(cdp);
            String box = cdp.evaluate("(function(){var b=document.querySelector('[data-subject=\"k" + i + "\"]').getBoundingClientRect();return JSON.stringify({x:b.x+scrollX-4,y:b.y+scrollY-4,width:b.width+8,height:b.height+8})})()");
            String response = cdp.call("Page.captureScreenshot", "{\"clip\":" + box.replace("}", ",\"scale\":1}") + "}");
            int at = response.indexOf("\"data\":\"");
            out.put(PICTURES.get(i).name(), response.substring(at + 8, response.indexOf('"', at + 8)));
        }
        return out;
    }

    private static void compare(ParityConfigs.Config config, String rendering, Map<String, String> pictures) {
        for (String[] pair : new String[][] {{"chosen-today", "today"}, {"cleared", "empty"}}) {
            if (!pictures.get(pair[0]).equals(pictures.get(pair[1]))) {
                UNEQUAL_PICTURES.add(config.id() + " " + rendering + " " + pair[0]);
            }
        }
    }

    @BeforeAll
    static void run() throws Exception {
        recorded = SelectBrowser.resource("/parity/date-picker/date-picker-skin-baseline.txt");
        ParitySession session = ParitySession.open("date-picker-skins");
        StringBuilder all = new StringBuilder();
        StringBuilder current = new StringBuilder();
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            String base = server.registerScriptsOverAshlar(Map.of("date-picker.js", DatePickerBrowser.legacyScript()));
            String currentBase = server.ashlarScript("");
            try (DevToolsSession cdp = DatePickerStates.pinned(DatePickerPixelTest.pixelBrowser(session.chrome().executable()))) {
                OverlayBrowser.viewport(cdp, 1000, 1400);
                for (ParityConfigs.Config config : ParityConfigs.all()) {
                    String measured = measure(cdp, server.registerRaw(page(config, List.of(ParityFrames.generated("date-picker-oracle.css")), true, base)));
                    for (String line : measured.split("\n")) {
                        all.append(config.id()).append(' ').append(line).append('\n');
                        String[] p = line.split(" ", 3);
                        VALUES.put(config.id() + " " + p[0] + " " + p[1], p[2]);
                    }
                    for (String line : measure(cdp, server.registerRaw(page(config, List.of(ParityFrames.APP), false, currentBase))).split("\n")) {
                        current.append(config.id()).append(' ').append(line).append('\n');
                    }
                    compare(config, "legacy", pictures(cdp, server.registerRaw(page(config, List.of(ParityFrames.generated("date-picker-oracle.css")), true, base, PICTURES))));
                    compare(config, "migrated", pictures(cdp, server.registerRaw(page(config, List.of(ParityFrames.APP), false, currentBase, PICTURES))));
                    pictureConfigs++;
                }
            }
        }
        actual = all.toString();
        migrated = current.toString();
        Files.writeString(session.generatedDir().resolve("date-picker-skin-migrated.actual.txt"), migrated);
        Files.writeString(session.generatedDir().resolve("date-picker-skin-baseline.actual.txt"), actual);
    }

    @Test
    void theLegacyRenderingPaintsTheRecordedColors() {
        List<String> differences = new ArrayList<>();
        String[] a = actual.split("\n");
        String[] r = recorded.split("\n");
        if (a.length != r.length) {
            differences.add("lines: recorded " + r.length + ", actual " + a.length);
        }
        for (int i = 0; i < Math.min(a.length, r.length) && differences.size() < 20; i++) {
            if (!a[i].equals(r[i])) {
                differences.add("line " + (i + 1) + "\n  recorded: " + r[i] + "\n  actual:   " + a[i]);
            }
        }
        assertEquals(List.of(), differences);
    }

    /** The recorded line that starts with {@code prefix}, without it. */
    private static String recordedFor(String prefix) {
        return java.util.Arrays.stream(recorded.split("\n")).filter(l -> l.startsWith(prefix + " ")).map(l -> l.substring(prefix.length() + 1)).findFirst().orElseThrow();
    }

    @Test
    void theMigratedRenderingDiffersFromTheRecordInTheApprovedLinesOnly() {
        List<String> expected = new ArrayList<>();
        List<String> approved = new ArrayList<>();
        for (String line : recorded.split("\n")) {
            String[] p = line.split(" ", 4);
            boolean dark = p[0].startsWith("dark/");
            String intended = line;
            if (dark && p[1].equals("chosen-from-empty") && p[2].equals("value")) {
                intended = p[0] + " chosen-from-empty value " + recordedFor(p[0] + " selected value");
            } else if (p[0].equals("dark/none") && p[1].equals("cleared") && p[2].equals("value")) {
                intended = p[0] + " cleared value " + recordedFor(p[0] + " empty value");
            }
            if (!intended.equals(line)) {
                approved.add(p[0] + " " + p[1]);
            }
            expected.add(intended);
        }
        assertEquals(12, approved.size(), "eleven dark configurations' chosen-from-empty and dark/none's cleared: " + approved);
        assertEquals(String.join("\n", expected), String.join("\n", migrated.split("\n")));
    }

    @Test
    void inTheMigratedRenderingAStateLooksTheSameHoweverItWasReached() {
        assertEquals(22, pictureConfigs);
        List<String> expected = new ArrayList<>();
        for (ParityConfigs.Config config : ParityConfigs.all()) {
            // The legacy differences, which show that the comparison can tell: none of the migrated ones may be there.
            if (config.theme().equals("dark")) {
                expected.add(config.id() + " legacy chosen-today");
                if (config.skin() == null) {
                    expected.add(config.id() + " legacy cleared");
                }
            }
        }
        assertEquals(expected, UNEQUAL_PICTURES);
    }

    private static String color(String config, String subject) {
        return VALUES.get(config + " " + subject + " value").split(" ")[0];
    }

    @Test
    void theLegacyColorsDependOnHistoryInDarkModeAndNotInLightMode() {
        assertEquals(22, ParityConfigs.all().size());
        for (ParityConfigs.Config config : ParityConfigs.all()) {
            String id = config.id();
            boolean dark = config.theme().equals("dark");
            assertNotEquals(color(id, "empty"), color(id, "selected"), id + ": the server tells a placeholder from a value");
            if (dark) {
                // The script only adds and removes text-slate-400; the server's dark:text-slate-500 stays on the element.
                assertNotEquals(color(id, "selected"), color(id, "chosen-from-empty"), id + ": a date chosen on an empty picker stays muted");
            } else {
                assertEquals(color(id, "selected"), color(id, "chosen-from-empty"), id);
            }
            if (dark && config.skin() == null) {
                assertNotEquals(color(id, "empty"), color(id, "cleared"), id + ": a cleared value is a lighter gray than a picker that never had one");
            } else {
                assertEquals(color(id, "empty"), color(id, "cleared"), id);
            }
            assertEquals(color(id, "empty"), color(id, "chosen-then-cleared"), id);
        }
    }
}
