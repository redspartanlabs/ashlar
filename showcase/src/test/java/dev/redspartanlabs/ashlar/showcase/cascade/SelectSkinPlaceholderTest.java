package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What the ten skins do to the "nothing chosen yet" text and to the field around it, recorded BEFORE the Select's migration (select-skin-baseline.txt) and required to be the same after it.
 *
 * <p>Every skin reads the Select's placeholder state through one selector that it shares with the Date Picker and the Date Range Picker (the value of each, while it shows its placeholder, is
 * lifted from slate-400 to slate-500 for contrast), and the Select's state used to be a Tailwind class. This suite renders the REAL templates (the Select in four states, the Date Picker empty,
 * with a value and disabled, and the Date Range Picker empty and with values) on the application's own stylesheet in all 22 configurations and records, for the value text and the control around
 * it, the computed {@code color}, {@code background-color} and {@code border-top-color}, each normalized to sRGB through a canvas (so the record does not depend on how a browser prints a
 * color function). It changes when a skin's placeholder, disabled or field color changes for ANY of those controls, which is how a change to the shared selector would be noticed on the Date
 * Picker and the Date Range Picker as well as on the Select.
 */
class SelectSkinPlaceholderTest {

    private static String actual;
    private static String recorded;
    private static final List<String> LINES = new ArrayList<>();

    private static String body() throws java.io.IOException {
        StringBuilder b = new StringBuilder();
        b.append(field("select-empty", SelectBrowser.markup(false, "basic", "k0")));
        b.append(field("select-selected", SelectBrowser.markup(false, "selected", "k1")));
        b.append(field("select-disabled", SelectBrowser.markup(false, "disabled", "k2")));
        b.append(field("select-disabled-empty", SelectBrowser.markup(false, "disabledempty", "k3")));
        b.append(field("date-picker-empty", OverlayBrowser.renderComponent("date-picker.jte", OverlayBrowser.o("name", "d0", "label", "When"))));
        b.append(field("date-picker-selected", OverlayBrowser.renderComponent("date-picker.jte", OverlayBrowser.o("name", "d1", "label", "When", "value", "2024-01-15"))));
        b.append(field("date-picker-disabled", OverlayBrowser.renderComponent("date-picker.jte", OverlayBrowser.o("name", "d2", "label", "When", "disabled", true))));
        b.append(field("date-range-empty", OverlayBrowser.renderComponent("date-range-picker.jte", OverlayBrowser.o("startName", "r0s", "endName", "r0e", "label", "Dates"))));
        b.append(field("date-range-selected", OverlayBrowser.renderComponent("date-range-picker.jte",
                OverlayBrowser.o("startName", "r1s", "endName", "r1e", "label", "Dates", "startValue", "2024-01-15", "endValue", "2024-01-20"))));
        return b.toString();
    }

    private static String field(String id, String markup) {
        return "<div data-subject=\"" + id + "\" style=\"margin-bottom:24px\">" + markup + "</div>";
    }

    /** Per subject: every value text and control the skins reach, measured. */
    private static final String MEASURE = """
            (function () {
              var c = document.createElement('canvas').getContext('2d', { willReadFrequently: true });
              function rgb(v) { c.clearRect(0, 0, 1, 1); c.fillStyle = '#000'; c.fillStyle = v; c.fillRect(0, 0, 1, 1); var d = c.getImageData(0, 0, 1, 1).data; return 'rgba(' + d[0] + ',' + d[1] + ',' + d[2] + ',' + d[3] + ')'; }
              var hooks = [['value', '[data-select-value],[data-date-picker-value]'], ['control', '[data-select-trigger],[data-date-picker-trigger]']];
              var out = [];
              [].forEach.call(document.querySelectorAll('[data-subject]'), function (s) {
                hooks.forEach(function (h) {
                  [].forEach.call(s.querySelectorAll(h[1]), function (e, i) {
                    var st = getComputedStyle(e);
                    out.push(s.dataset.subject + ' ' + h[0] + (i ? '#' + i : '') + ' color=' + rgb(st.color) + ' background=' + rgb(st.backgroundColor) + ' border=' + rgb(st.borderTopColor));
                  });
                });
              });
              return out.join('\\n');
            })()
            """;

    @BeforeAll
    static void run() throws Exception {
        recorded = SelectBrowser.resource("/parity/select/select-skin-baseline.txt");
        ParitySession session = ParitySession.open("select-skin-placeholder");
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            String base = server.ashlarScript("");
            StringBuilder all = new StringBuilder();
            try (DevToolsSession cdp = new DevToolsSession(session.chrome().executable())) {
                OverlayBrowser.viewport(cdp, 1000, 900);
                for (ParityConfigs.Config config : ParityConfigs.all()) {
                    StringBuilder links = new StringBuilder("<link rel=\"stylesheet\" href=\"" + ParityFrames.APP + "\">");
                    if (config.skin() != null) {
                        links.append("<link rel=\"stylesheet\" href=\"/css/theme-").append(config.skin()).append(".css\">");
                    }
                    String skin = config.skin() == null ? "" : " data-skin=\"" + config.skin() + "\"";
                    String html = "<!doctype html><html data-theme=\"" + config.theme() + "\"" + skin + "><head><meta charset=\"utf-8\">" + links
                            + "<style>*,*::before,*::after{transition:none !important}</style></head><body style=\"margin:8px;width:600px\">" + OverlayBrowser.withScripts(body(), base) + "</body></html>";
                    cdp.navigate(server.registerRaw(html));
                    OverlayBrowser.ready(cdp);
                    SelectStates.settle(cdp);
                    String measured = cdp.evaluate(MEASURE);
                    for (String line : measured.split("\n")) {
                        all.append(config.id()).append(' ').append(line).append('\n');
                        LINES.add(config.id() + " " + line);
                    }
                }
            }
            actual = all.toString();
            Files.writeString(session.generatedDir().resolve("select-skin-baseline.actual.txt"), actual);
        }
    }

    @Test
    void theSkinsPaintThePlaceholderTheDisabledStateAndTheFieldOfTheSelectTheDatePickerAndTheDateRangePickerAsRecorded() {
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

    @Test
    void theRecordIsNotVacuousEverySubjectAndConfigurationIsThereAndThePlaceholderIsMutedInEachSkin() {
        Set<String> configs = new LinkedHashSet<>();
        Set<String> subjects = new LinkedHashSet<>();
        for (String line : LINES) {
            String[] parts = line.split(" ");
            configs.add(parts[0]);
            subjects.add(parts[1] + " " + parts[2]);
        }
        assertEquals(22, configs.size());
        assertTrue(subjects.containsAll(List.of("select-empty value", "select-empty control", "select-selected value", "select-disabled control", "date-picker-empty value",
                "date-picker-empty control", "date-range-empty value", "date-range-empty value#1", "date-range-selected value")), subjects.toString());
        for (String config : configs) {
            String empty = pick(config, "select-empty value");
            String chosen = pick(config, "select-selected value");
            assertTrue(!empty.equals(chosen), config + ": the placeholder is told from a chosen value: " + empty + " vs " + chosen);
        }
    }

    private static String pick(String config, String subject) {
        return LINES.stream().filter(l -> l.startsWith(config + " " + subject + " ")).map(l -> l.substring((config + " " + subject + " ").length()).split(" ")[0]).findFirst().orElseThrow();
    }
}
