package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The Filter Bar's style contract in all 22 configurations, at 375 and 1280 pixels, against a record made from the frozen rendering ({@code filter-bar-skin-baseline.txt}).
 *
 * <p>The record holds only what does not depend on the machine's fonts: computed styles, and the widths the Filter Bar itself states (the legend's one pixel, 12rem or the row's full width on a
 * field). No text-dependent size and no button size is in it, so a record made on one platform holds another's. Sizes are compared instead between the frozen and the real rendering made side by
 * side in the same browser, exactly and unrounded.
 */
class FilterBarSkinTest {

    private static final String MEASURE = """
            (function () {
              var c = document.createElement('canvas').getContext('2d', { willReadFrequently: true });
              function rgb(v) { c.clearRect(0, 0, 1, 1); c.fillStyle = '#000'; c.fillStyle = v; c.fillRect(0, 0, 1, 1); var d = c.getImageData(0, 0, 1, 1).data; return 'rgba(' + d[0] + ',' + d[1] + ',' + d[2] + ',' + d[3] + ')'; }
              var f = document.querySelector('fieldset'), legend = f.querySelector(':scope > legend'), row = legend.nextElementSibling;
              var kids = [].filter.call(row.children, function (k) { return k.tagName !== 'SCRIPT'; });
              var record = [], sizes = [];
              [['fieldset', f, false], ['legend', legend, true], ['row', row, false], ['field', kids[0], true], ['choice', kids[1], true], ['button', kids[2], false]].forEach(function (h) {
                var e = h[1], s = getComputedStyle(e), box = e.getBoundingClientRect();
                record.push(h[0] + ' display=' + s.display + ' position=' + s.position + ' wrap=' + s.flexWrap + ' align=' + s.alignItems + ' gap=' + s.rowGap + '/' + s.columnGap
                  + ' margin=' + s.marginTop + '/' + s.marginRight + '/' + s.marginBottom + '/' + s.marginLeft + ' padding=' + s.paddingTop + '/' + s.paddingRight + '/' + s.paddingBottom + '/' + s.paddingLeft
                  + ' border=' + s.borderTopWidth + ' ' + s.borderTopStyle + ' min=' + s.minWidth + ' overflow=' + s.overflowX + ' clip-path=' + s.clipPath + ' color=' + rgb(s.color)
                  + ' size=' + s.fontSize + ' weight=' + s.fontWeight + ' family=' + s.fontFamily.replace(/\\s+/g, '_') + (h[2] ? ' width=' + s.width : ''));
                sizes.push(h[0] + ' x=' + box.x + ' y=' + box.y + ' w=' + box.width + ' h=' + box.height);
              });
              return record.join('\\n') + '\\n====\\n' + sizes.join('\\n');
            })()
            """;

    private static String recorded;
    private static String frozen;
    private static String real;
    private static String frozenSizes;
    private static String realSizes;

    @BeforeAll
    static void run() throws Exception {
        ParitySession session = ParitySession.open("filter-bar-skins");
        StringBuilder a = new StringBuilder();
        StringBuilder b = new StringBuilder();
        StringBuilder as = new StringBuilder();
        StringBuilder bs = new StringBuilder();
        String content = String.join("\n", FilterBarBrowser.search("q"), FilterBarBrowser.checkbox("archived"), FilterBarBrowser.apply());
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            try (DevToolsSession cdp = FilterBarStates.pinned(new DevToolsSession(session.chrome().executable()))) {
                for (ParityConfigs.Config config : ParityConfigs.all()) {
                    for (boolean legacy : new boolean[] {true, false}) {
                        StringBuilder links = new StringBuilder();
                        FilterBarBrowser.sheets(legacy).forEach(href -> links.append("<link rel=\"stylesheet\" href=\"").append(href).append("\">"));
                        if (config.skin() != null) {
                            links.append("<link rel=\"stylesheet\" href=\"/css/theme-").append(config.skin()).append(".css\">");
                        }
                        String skin = config.skin() == null ? "" : " data-skin=\"" + config.skin() + "\"";
                        String url = server.registerRaw("<!doctype html><html data-theme=\"" + config.theme() + "\"" + skin + "><head><meta charset=\"utf-8\">" + links
                                + "</head><body style=\"margin:8px\">" + OverlayBrowser.withoutScripts(FilterBarBrowser.markup(legacy, "Quick filters", content)) + "</body></html>");
                        for (int width : new int[] {375, 1280}) {
                            FilterBarStates.load(cdp, url, width);
                            DatePickerStates.settle(cdp);
                            String[] measured = cdp.evaluate(MEASURE).split("\n====\n");
                            for (String line : measured[0].split("\n")) {
                                (legacy ? a : b).append(config.id()).append(' ').append(width).append(' ').append(line).append('\n');
                            }
                            (legacy ? as : bs).append(config.id()).append(' ').append(width).append('\n').append(measured[1]).append('\n');
                        }
                    }
                }
            }
        }
        frozen = a.toString();
        real = b.toString();
        frozenSizes = as.toString();
        realSizes = bs.toString();
        Files.writeString(session.generatedDir().resolve("filter-bar-skin-baseline.actual.txt"), frozen);
        Files.writeString(session.generatedDir().resolve("filter-bar-skin-migrated.actual.txt"), real);
        recorded = SelectBrowser.resource("/parity/filter-bar/filter-bar-skin-baseline.txt");
    }

    private static final Pattern ALIGN = Pattern.compile(" align=([a-z-]+)");

    /** Equal, but for the one spelling difference {@link AlignmentKeyword} knows: the record may have been made on a browser that reads flex-end back as flow-end, and be held by one that does not. */
    private static boolean sameLine(String expected, String actual) {
        Matcher e = ALIGN.matcher(expected);
        Matcher a = ALIGN.matcher(actual);
        if (!e.find() || !a.find()) {
            return expected.equals(actual);
        }
        return AlignmentKeyword.same(e.group(1), a.group(1)) && e.replaceFirst("").equals(a.replaceFirst(""));
    }

    private static List<String> differences(String expected, String got) {
        List<String> differences = new ArrayList<>();
        String[] r = expected.split("\n");
        String[] a = got.split("\n");
        if (a.length != r.length) {
            differences.add("lines: expected " + r.length + ", actual " + a.length);
        }
        for (int i = 0; i < Math.min(a.length, r.length) && differences.size() < 30; i++) {
            if (!sameLine(r[i], a[i])) {
                differences.add("line " + (i + 1) + "\n  expected: " + r[i] + "\n  actual:   " + a[i]);
            }
        }
        return differences;
    }

    @Test
    void theFrozenRenderingKeepsTheRecordedStyleContract() {
        assertEquals(List.of(), differences(recorded, frozen));
    }

    @Test
    void theRealRenderingKeepsTheRecordedStyleContractInEveryConfiguration() {
        assertEquals(List.of(), differences(recorded, real));
    }

    @Test
    void theRealRenderingHasTheFrozenOnesSizesInThisBrowser() {
        assertEquals(List.of(), differences(frozenSizes, realSizes));
    }

    @Test
    void theRecordCoversEveryConfigurationWidthAndPartAndHoldsNoTextSize() {
        assertEquals(22 * 2 * 6, recorded.split("\n").length);
        for (ParityConfigs.Config config : ParityConfigs.all()) {
            for (int width : new int[] {375, 1280}) {
                assertTrue(recorded.contains(config.id() + " " + width + " button display="), config.id() + " " + width);
            }
        }
        assertTrue(recorded.lines().filter(l -> l.contains(" button ")).noneMatch(l -> l.contains(" width=")), "no button size is recorded");
        // A skin that styles legends makes its legend differ from the unskinned one; the record must be able to tell.
        assertTrue(recorded.lines().filter(l -> l.contains(" 1280 legend ")).map(l -> l.substring(l.indexOf(" display="))).distinct().count() >= 2, "the skins differ in their legends");
    }
}
