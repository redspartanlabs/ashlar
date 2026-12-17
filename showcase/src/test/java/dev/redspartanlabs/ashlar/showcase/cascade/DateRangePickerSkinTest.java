package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What the wrapper of a Date Range Picker looks like to the ten skins, in all 22 configurations: the legend's, the required marker's, the help's, the error's and the connector's colors and
 * type (five skins style any {@code legend} of their own), and the fieldset's own box, for a range with nothing chosen, a required one, a backwards one with help and an error, and a
 * disabled one. Recorded from the frozen legacy rendering ({@code date-range-picker-skin-baseline.txt}); the frozen and the real rendering must both paint every recorded color, type, margin
 * and display value in every configuration, with no exception.
 *
 * <p>The record's last two fields, the rendered width and height, follow the fonts installed on the machine, so a record made on one machine cannot hold another's: they alone are left out of
 * the comparisons with the record. They are compared, exactly and unrounded, between the frozen and the real rendering made side by side in the same browser.
 *
 * <p>Each color is the computed value normalized to sRGB through a canvas.
 */
class DateRangePickerSkinTest {

    private record Subject(String name, String variant) {
    }

    private static final List<Subject> SUBJECTS = List.of(
            new Subject("empty", "range"),
            new Subject("required", "rangerequired"),
            new Subject("backwards", "rangebackwards"),
            new Subject("disabled", "rangedisabled"));

    private static final String MEASURE = """
            (function () {
              var c = document.createElement('canvas').getContext('2d', { willReadFrequently: true });
              function rgb(v) { c.clearRect(0, 0, 1, 1); c.fillStyle = '#000'; c.fillStyle = v; c.fillRect(0, 0, 1, 1); var d = c.getImageData(0, 0, 1, 1).data; return 'rgba(' + d[0] + ',' + d[1] + ',' + d[2] + ',' + d[3] + ')'; }
              var out = [];
              [].forEach.call(document.querySelectorAll('[data-subject]'), function (s) {
                var f = s.querySelector('[data-date-range-picker]');
                var parts = [['fieldset', f], ['legend', f.querySelector('legend')], ['required', f.querySelector('legend span')], ['help', f.querySelector('[id$="-help"]')],
                  ['error', f.querySelector('[data-date-range-error]')], ['connector', f.querySelector('[data-date-range-start] ~ [aria-hidden="true"] svg')], ['connector-row', f.querySelector('[data-date-range-start] ~ [aria-hidden="true"] svg').parentNode]];
                parts.forEach(function (h) {
                  var e = h[1];
                  if (!e) { out.push(s.dataset.name + ' ' + h[0] + ' absent'); return; }
                  var st = getComputedStyle(e), box = e.getBoundingClientRect();
                  out.push(s.dataset.name + ' ' + h[0] + ' color=' + rgb(st.color) + ' background=' + rgb(st.backgroundColor) + ' border=' + rgb(st.borderTopColor) + ' size=' + st.fontSize + ' weight=' + st.fontWeight
                    + ' family=' + st.fontFamily.replace(/\\s+/g, '_') + ' transform=' + st.textTransform + ' spacing=' + st.letterSpacing + ' line=' + st.lineHeight + ' margin=' + st.marginTop + '/' + st.marginBottom
                    + ' display=' + (box.width > 0 ? st.display : 'none') + ' w=' + box.width + ' h=' + box.height);
                });
              });
              return out.join('\\n');
            })()
            """;

    /** A measured line's rendered width and height: its last two fields, and nothing else. An {@code absent} line has neither. */
    private static final Pattern SIZE = Pattern.compile(" w=[0-9.]+ h=[0-9.]+$");

    private static String recorded;
    private static String actual;
    private static String migrated;

    private static String page(ParityConfigs.Config config, boolean legacy, String base) throws Exception {
        StringBuilder links = new StringBuilder();
        DateRangePickerBrowser.sheets(legacy).forEach(href -> links.append("<link rel=\"stylesheet\" href=\"").append(href).append("\">"));
        if (config.skin() != null) {
            links.append("<link rel=\"stylesheet\" href=\"/css/theme-").append(config.skin()).append(".css\">");
        }
        String skin = config.skin() == null ? "" : " data-skin=\"" + config.skin() + "\"";
        StringBuilder body = new StringBuilder();
        for (int i = 0; i < SUBJECTS.size(); i++) {
            Subject s = SUBJECTS.get(i);
            body.append("<div data-subject=\"k").append(i).append("\" data-name=\"").append(s.name()).append("\" style=\"margin-bottom:24px\">")
                    .append(DateRangePickerBrowser.markup(legacy, s.variant(), "k" + i)).append("</div>");
        }
        return "<!doctype html><html data-theme=\"" + config.theme() + "\"" + skin + "><head><meta charset=\"utf-8\">" + links + "<script>" + DatePickerBrowser.CLOCK + "</script>"
                + "<style>*,*::before,*::after{transition:none !important}</style></head><body style=\"margin:8px;width:700px\">" + OverlayBrowser.withScripts(body.toString(), base) + "</body></html>";
    }

    private static String measure(DevToolsSession cdp, String url) throws Exception {
        DatePickerStates.load(cdp, url);
        DatePickerStates.settle(cdp);
        return cdp.evaluate(MEASURE);
    }

    @BeforeAll
    static void run() throws Exception {
        recorded = SelectBrowser.resource("/parity/date-range-picker/date-range-picker-skin-baseline.txt");
        ParitySession session = ParitySession.open("date-range-picker-skins");
        StringBuilder all = new StringBuilder();
        StringBuilder current = new StringBuilder();
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            String legacyBase = server.registerScriptsOverAshlar(Map.of("date-range-picker.js", DateRangePickerBrowser.legacyScript()));
            String currentBase = server.ashlarScript("");
            try (DevToolsSession cdp = DatePickerStates.pinned(new DevToolsSession(session.chrome().executable()))) {
                OverlayBrowser.viewport(cdp, 1000, 1400);
                for (ParityConfigs.Config config : ParityConfigs.all()) {
                    for (String line : measure(cdp, server.registerRaw(page(config, true, legacyBase))).split("\n")) {
                        all.append(config.id()).append(' ').append(line).append('\n');
                    }
                    for (String line : measure(cdp, server.registerRaw(page(config, false, currentBase))).split("\n")) {
                        current.append(config.id()).append(' ').append(line).append('\n');
                    }
                }
            }
        }
        actual = all.toString();
        migrated = current.toString();
        Files.writeString(session.generatedDir().resolve("date-range-picker-skin-migrated.actual.txt"), migrated);
        Files.writeString(session.generatedDir().resolve("date-range-picker-skin-baseline.actual.txt"), actual);
    }

    private static String withoutSize(String line) {
        return SIZE.matcher(line).replaceFirst("");
    }

    /** Every line that differs once {@code compared} has been applied to both sides, reported as it was measured. None is left out, so one run shows all there is. */
    private static List<String> differences(String expected, String got, UnaryOperator<String> compared) {
        List<String> differences = new ArrayList<>();
        String[] r = expected.split("\n");
        String[] a = got.split("\n");
        if (a.length != r.length) {
            differences.add("lines: expected " + r.length + ", actual " + a.length);
        }
        for (int i = 0; i < Math.min(a.length, r.length); i++) {
            if (!compared.apply(a[i]).equals(compared.apply(r[i]))) {
                differences.add("line " + (i + 1) + "\n  expected: " + r[i] + "\n  actual:   " + a[i]);
            }
        }
        return differences;
    }

    @Test
    void theFrozenLegacyRenderingPaintsTheRecordedColorsAndType() {
        assertEquals(List.of(), differences(recorded, actual, DateRangePickerSkinTest::withoutSize));
    }

    @Test
    void theRealRenderingPaintsTheRecordedColorsAndTypeInEveryConfiguration() {
        assertEquals(List.of(), differences(recorded, migrated, DateRangePickerSkinTest::withoutSize));
    }

    @Test
    void theRealRenderingIsTheFrozenOneInThisBrowserSizesIncluded() {
        assertEquals(22 * SUBJECTS.size() * 7, actual.split("\n").length);
        assertEquals(List.of(), differences(actual, migrated, UnaryOperator.identity()));
    }

    @Test
    void theRecordCoversEveryConfigurationAndPartAndTheSkinsReachTheLegend() {
        assertEquals(22 * SUBJECTS.size() * 7, recorded.split("\n").length);
        for (ParityConfigs.Config config : ParityConfigs.all()) {
            assertTrue(recorded.contains(config.id() + " empty legend color="), config.id());
        }
        // A skin that styles legends makes its legend look different from the unskinned one; the record must be able to tell.
        assertTrue(java.util.Arrays.stream(recorded.split("\n")).filter(l -> l.contains(" empty legend ")).map(l -> withoutSize(l.substring(l.indexOf(' ')))).distinct().count() >= 4, "the skins differ in their legends");
    }
}
