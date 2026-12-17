package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The live Filter Bars of the running application (the component's page and the home page), at 375, 639, 640, 641 and 1280 pixels: every direct child but a button is the row's full width below
 * 40rem and 12rem from it, no direct child has a bottom margin, and the gap is 0.75rem. The Data Table page shows the Filter Bar only as a code sample.
 */
class FilterBarRealPagesTest {

    private static final List<String> FAILURES = new ArrayList<>();
    private static final Map<String, String> COUNTS = new LinkedHashMap<>();

    /** Every bar on the page: how many direct children it checked, and each one that is not as stated. */
    private static final String CHECK = """
            (function () {
              var bars = [].filter.call(document.querySelectorAll('main fieldset > legend + div'), function (d) {
                return !d.parentNode.matches('[data-date-range-picker], .ash-radio-group');
              });
              var checked = 0, wrong = [], aligned = [];
              bars.forEach(function (row, b) {
                var s = getComputedStyle(row), wide = window.innerWidth >= 640;
                aligned.push(s.alignItems);
                if (s.display !== 'flex' || s.flexWrap !== 'wrap' || s.columnGap !== '12px' || s.rowGap !== '12px') { wrong.push('bar ' + b + ' row ' + [s.display, s.flexWrap, s.alignItems, s.rowGap, s.columnGap].join(' ')); }
                [].forEach.call(row.children, function (k) {
                  if (k.tagName === 'SCRIPT') { return; }
                  checked++;
                  var st = getComputedStyle(k), w = k.getBoundingClientRect().width, full = row.getBoundingClientRect().width;
                  if (st.marginBottom !== '0px') { wrong.push('bar ' + b + ' ' + k.tagName + ' margin ' + st.marginBottom); }
                  if (k.tagName !== 'BUTTON') {
                    var want = wide ? 192 : full;
                    if (Math.abs(w - want) > 0.01) { wrong.push('bar ' + b + ' ' + k.tagName + ' width ' + w + ', want ' + want); }
                  } else if (!k.classList.contains('ash-btn--block') && w >= 192) { wrong.push('bar ' + b + ' button width ' + w); }
                });
              });
              return bars.length + '|' + checked + '|' + aligned.join(',') + '|' + wrong.join('; ');
            })()
            """;

    @BeforeAll
    static void run() throws Exception {
        String bootJar = System.getProperty("ashlar.showcase.jar");
        if (bootJar == null) {
            throw new IllegalStateException("ashlar.showcase.jar must be set; run through Gradle (:showcase:test)");
        }
        ParitySession session = ParitySession.open("filter-bar-real-pages");
        try (RunningShowcase app = RunningShowcase.start(Path.of(bootJar))) {
            String base = "http://127.0.0.1:" + app.port() + "/ashlar";
            try (DevToolsSession cdp = FilterBarStates.pinned(new DevToolsSession(session.chrome().executable()))) {
                for (String page : List.of("/components/filter-bar", "/", "/components/data-table")) {
                    for (int width : new int[] {375, 639, 640, 641, 1280}) {
                        OverlayBrowser.viewport(cdp, width, 900);
                        cdp.navigate(base + page);
                        OverlayBrowser.ready(cdp);
                        String[] result = cdp.evaluate(CHECK).split("\\|", 4);
                        COUNTS.put(page + " " + width, result[0] + " bars, " + result[1] + " children");
                        if (!result[3].isEmpty()) {
                            FAILURES.add(page + " at " + width + ": " + result[3]);
                        }
                        for (String alignment : result[2].split(",")) {
                            if (!alignment.isEmpty() && !AlignmentKeyword.same("flex-end", alignment)) {
                                FAILURES.add(page + " at " + width + ": a row is aligned " + alignment);
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    void everyLiveBarArrangesItsChildrenAsStated() {
        assertEquals(List.of(), FAILURES);
    }

    @Test
    void theLiveBarsWereFound() {
        for (int width : new int[] {375, 639, 640, 641, 1280}) {
            assertEquals("6 bars", COUNTS.get("/components/filter-bar " + width).split(",")[0]);
            assertEquals("1 bars, 4 children", COUNTS.get("/ " + width));
            assertEquals("0 bars, 0 children", COUNTS.get("/components/data-table " + width));
        }
    }
}
