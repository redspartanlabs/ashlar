package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The REAL showcase application (the packaged boot jar, its own templates, stylesheets and scripts as served) driven with trusted input where a Date Range Picker is used for real, on a clock
 * fixed at Wednesday 16 December 2026:
 *
 * <ul>
 *   <li>the script the Date Range Picker page loads is the library's packaged date-range-picker.js, byte for byte;</li>
 *   <li>on the Date Range Picker page, choosing a start disables the days before it in the end calendar and the days after the end in the start calendar, and a range that arrives backwards
 *       reports it;</li>
 *   <li>the two pickers sit side by side with a connector between them from 640px of viewport and one above the other, with no connector, below it (639, 640 and 641 pixels are measured),
 *       and the end picker is as wide as the start picker either way;</li>
 *   <li>clearing the end removes the start's limit.</li>
 * </ul>
 *
 * <p>Nothing here reads a class or a state attribute, so the suite is the same before and after the Date Range Picker's migration.
 */
class DateRangePickerRealPagesTest {

    private static final List<String> FAILURES = new ArrayList<>();
    private static String served;

    private static String ev(DevToolsSession cdp, String js) throws Exception {
        return cdp.evaluate("(function(){try{return String(" + js + ")}catch(e){return 'ERR '+e}})()");
    }

    private static void expect(String what, String expected, String actual) {
        if (!expected.equals(actual)) {
            FAILURES.add(what + ": expected " + expected + ", was " + actual);
        }
    }

    private static String q(String root, String part) {
        return "document.querySelector('" + root + " [data-date-picker-" + part + "]')";
    }

    private static void settle() throws Exception {
        Thread.sleep(300);
    }

    /** The layout of the first range: the direction of its row, whether the connector shows, and the two pickers' widths. */
    private static String layout() {
        return "(function(){var f=document.querySelector('main [data-date-range-picker]'),s=f.querySelector('[data-date-range-start]'),e=f.querySelector('[data-date-range-end]'),"
                + "c=f.querySelector('[data-date-range-start] ~ [aria-hidden=\"true\"]');return [getComputedStyle(s.parentNode).flexDirection,c.getClientRects().length>0,Math.round(s.getBoundingClientRect().width),"
                + "Math.round(e.getBoundingClientRect().width),Math.round(s.getBoundingClientRect().top)<Math.round(e.getBoundingClientRect().top)].join(' ')})()";
    }

    @BeforeAll
    static void run() throws Exception {
        String bootJar = System.getProperty("ashlar.showcase.jar");
        if (bootJar == null) {
            throw new IllegalStateException("ashlar.showcase.jar must be set; run through Gradle (:showcase:test)");
        }
        ParitySession session = ParitySession.open("date-range-picker-real-pages");
        try (RunningShowcase app = RunningShowcase.start(Path.of(bootJar))) {
            String base = "http://127.0.0.1:" + app.port();
            try (DevToolsSession cdp = new DevToolsSession(session.chrome().executable())) {
                DatePickerBrowser.pin(cdp);
                cdp.call("Page.addScriptToEvaluateOnNewDocument", "{\"source\":" + DevToolsSession.quote(DatePickerBrowser.CLOCK) + "}");
                OverlayBrowser.viewport(cdp, 1280, 900);
                DatePickerBrowser.perform(cdp, "leave");

                cdp.navigate(base + "/ashlar/components/date-range-picker");
                OverlayBrowser.ready(cdp);
                String src = ev(cdp, "document.querySelector('script[type=\"module\"][src$=\"/date-range-picker.js\"]').src");
                HttpResponse<String> r = HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create(src)).build(), HttpResponse.BodyHandlers.ofString());
                String packaged = OverlayBrowser.script("/META-INF/resources/ashlar/js/date-range-picker.js").replace("\r\n", "\n");
                served = r.body().replace("\r\n", "\n").equals(packaged) ? "true" : "differs: " + src + " status " + r.statusCode();

                // ---- the layout at the breakpoint
                for (int width : new int[] {375, 639, 640, 641, 1280}) {
                    OverlayBrowser.viewport(cdp, width, 900);
                    settle();
                    String row = width >= 640 ? "row" : "column";
                    String[] l = ev(cdp, layout()).split(" ");
                    expect("layout at " + width + ": the row's direction", row, l[0]);
                    expect("layout at " + width + ": the connector shows only in a row", String.valueOf(width >= 640), l[1]);
                    expect("layout at " + width + ": the two pickers are as wide as each other", l[2], l[3]);
                    expect("layout at " + width + ": stacked, the start is above the end", String.valueOf(width < 640), l[4]);
                }
                OverlayBrowser.viewport(cdp, 1280, 900);
                settle();

                // ---- the two calendars of the first range
                ev(cdp, "(function(){var r=document.querySelector('main [data-date-range-picker]');r.id='real-range';r.scrollIntoView({block:'center'});return 'ok'})()");
                Thread.sleep(150);
                String start = "#real-range [data-date-range-start]";
                String end = "#real-range [data-date-range-end]";
                OverlayBrowser.click(cdp, start + " [data-date-picker-trigger]");
                settle();
                DatePickerBrowser.perform(cdp, "key|Enter");
                settle();
                expect("range: the start is today", "Dec 16, 2026", ev(cdp, q(start, "value") + ".textContent.trim()"));
                OverlayBrowser.click(cdp, end + " [data-date-picker-trigger]");
                settle();
                expect("range: the end calendar disables the fifteen days before the start", "15", ev(cdp, q(end, "days") + ".querySelectorAll('button:disabled').length"));
                DatePickerBrowser.perform(cdp, "key|Enter");
                settle();
                expect("range: Enter on the first enabled day chooses the start day", "Dec 16, 2026", ev(cdp, q(end, "value") + ".textContent.trim()"));
                expect("range: the same day is a range, so no error shows", "0", ev(cdp, "document.querySelectorAll('#real-range [data-date-range-error]').length>0&&document.querySelector('#real-range [data-date-range-error]').getClientRects().length"));
                OverlayBrowser.click(cdp, start + " [data-date-picker-trigger]");
                settle();
                expect("range: the start calendar disables the fifteen days after the end", "15", ev(cdp, q(start, "days") + ".querySelectorAll('button:disabled').length"));
                OverlayBrowser.press(cdp, "Escape");
                settle();
                OverlayBrowser.click(cdp, end + " [data-date-picker-clear]");
                settle();
                OverlayBrowser.click(cdp, start + " [data-date-picker-trigger]");
                settle();
                expect("range: with the end cleared the start calendar has no disabled day", "0", ev(cdp, q(start, "days") + ".querySelectorAll('button:disabled').length"));
                OverlayBrowser.press(cdp, "Escape");
                settle();

                // ---- a range that arrives backwards
                String backwards = ev(cdp, "(function(){var all=[].slice.call(document.querySelectorAll('main [data-date-range-picker]'));var b=all.filter(function(f){return f.querySelector('[data-date-range-error]').getClientRects().length>0});"
                        + "return b.length+':'+(b[0]?b[0].querySelector('[data-date-range-error]').textContent.trim():'')})()");
                expect("range: a backwards example reports it", "1:End date must be on or after the start date.", backwards);
            }
        }
    }

    @Test
    void thePageLoadsTheLibrarysPackagedScript() {
        assertEquals("true", served);
    }

    @Test
    void theRealRangeWorksEndToEndAndLaysOutAtTheBreakpoint() {
        assertEquals(List.of(), FAILURES);
    }
}
