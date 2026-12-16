package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The REAL showcase application (the packaged boot jar, its own templates, stylesheets and scripts as served) driven with trusted input where a Date Picker is used for real, on a clock fixed
 * at Wednesday 16 December 2026:
 *
 * <ul>
 *   <li>the script the Date Picker page loads is the library's packaged date-picker.js, byte for byte;</li>
 *   <li>every calendar on the Date Picker, Date Range Picker and Filter Bar pages is rendered closed;</li>
 *   <li>on the Date Picker page a calendar opens, chooses and clears with real input;</li>
 *   <li>on the Date Range Picker page choosing a start date disables the days before it in the end calendar;</li>
 *   <li>in the Filter Bar the row's arbitrary variants (no bottom margin, 12rem wide) still win, and the calendar opens, chooses and clears.</li>
 * </ul>
 *
 * <p>Nothing here reads a class or a state attribute, so the suite is the same before and after the Date Picker's migration.
 */
class DatePickerRealPagesTest {

    private static final List<String> FAILURES = new ArrayList<>();
    private static final Map<String, String> CLOSED = new LinkedHashMap<>();
    private static String served;

    private static String ev(DevToolsSession cdp, String js) throws Exception {
        return cdp.evaluate("(function(){try{return String(" + js + ")}catch(e){return 'ERR '+e}})()");
    }

    private static void expect(String what, String expected, String actual) {
        if (!expected.equals(actual)) {
            FAILURES.add(what + ": expected " + expected + ", was " + actual);
        }
    }

    private static final String ALL_CLOSED = "(function(){var r=[].slice.call(document.querySelectorAll('[data-date-picker]'));var bad=r.filter(function(x){"
            + "return x.querySelector('[data-date-picker-panel]').getClientRects().length>0||x.querySelector('[data-date-picker-trigger]').getAttribute('aria-expanded')!=='false'});"
            + "return r.length+' pickers, '+bad.length+' not closed'})()";

    private static String q(String root, String part) {
        return "document.querySelector('" + root + " [data-date-picker-" + part + "]')";
    }

    private static String shown(String root) {
        return "(" + q(root, "panel") + ".getClientRects().length>0)";
    }

    private static String text(String root) {
        return q(root, "value") + ".textContent.trim()";
    }

    private static String muted(String root) {
        return "(getComputedStyle(" + q(root, "value") + ").color!==getComputedStyle(" + q(root, "trigger") + ").color)";
    }

    private static void settle() throws Exception {
        Thread.sleep(300);
    }

    /** Gives an id to the first picker the expression finds and scrolls it into view. */
    private static String pick(DevToolsSession cdp, String id, String expression) throws Exception {
        ev(cdp, "(function(){var r=" + expression + ";r.id='" + id + "';r.scrollIntoView({block:'center'});return 'ok'})()");
        Thread.sleep(150);
        return "#" + id;
    }

    @BeforeAll
    static void run() throws Exception {
        String bootJar = System.getProperty("ashlar.showcase.jar");
        if (bootJar == null) {
            throw new IllegalStateException("ashlar.showcase.jar must be set; run through Gradle (:showcase:test)");
        }
        ParitySession session = ParitySession.open("date-picker-real-pages");
        try (RunningShowcase app = RunningShowcase.start(Path.of(bootJar))) {
            String base = "http://127.0.0.1:" + app.port();
            try (DevToolsSession cdp = new DevToolsSession(session.chrome().executable())) {
                DatePickerBrowser.pin(cdp);
                cdp.call("Page.addScriptToEvaluateOnNewDocument", "{\"source\":" + DevToolsSession.quote(DatePickerBrowser.CLOCK) + "}");
                OverlayBrowser.viewport(cdp, 1280, 900);
                DatePickerBrowser.perform(cdp, "leave");

                // ---- the script served, and every calendar rendered closed
                for (String path : List.of("/ashlar/components/date-picker", "/ashlar/components/date-range-picker", "/ashlar/components/filter-bar")) {
                    cdp.navigate(base + path);
                    OverlayBrowser.ready(cdp);
                    CLOSED.put(path, ev(cdp, ALL_CLOSED));
                    if (path.endsWith("/date-picker")) {
                        String src = ev(cdp, "document.querySelector('script[type=\"module\"][src$=\"/date-picker.js\"]').src");
                        HttpResponse<String> r = HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create(src)).build(), HttpResponse.BodyHandlers.ofString());
                        String packaged = OverlayBrowser.script("/META-INF/resources/ashlar/js/date-picker.js").replace("\r\n", "\n");
                        served = r.body().replace("\r\n", "\n").equals(packaged) ? "true" : "differs: " + src + " status " + r.statusCode();
                    }
                }

                // ---- a calendar on the Date Picker page
                cdp.navigate(base + "/ashlar/components/date-picker");
                OverlayBrowser.ready(cdp);
                String dp = pick(cdp, "real-dp", "document.querySelector('main [data-date-picker]')");
                expect("date picker: it starts at its placeholder", "Select a date", ev(cdp, text(dp)));
                expect("date picker: the placeholder looks like one", "true", ev(cdp, muted(dp)));
                OverlayBrowser.click(cdp, dp + " [data-date-picker-trigger]");
                settle();
                expect("date picker: a click opens the calendar", "true", ev(cdp, shown(dp)));
                expect("date picker: on the month of the clock", "December 2026", ev(cdp, q(dp, "title") + ".textContent.trim()"));
                expect("date picker: with thirty-one days", "31", ev(cdp, q(dp, "days") + ".querySelectorAll('button').length"));
                expect("date picker: a week is seven columns", "7", ev(cdp, "getComputedStyle(" + q(dp, "days") + ").gridTemplateColumns.split(' ').length"));
                DatePickerBrowser.perform(cdp, "key|Enter");
                settle();
                expect("date picker: Enter chooses today", "Dec 16, 2026", ev(cdp, text(dp)));
                expect("date picker: and submits the ISO form", "2026-12-16", ev(cdp, q(dp, "input") + ".value"));
                expect("date picker: and closes", "false", ev(cdp, shown(dp)));
                expect("date picker: the clear button appears", "true", ev(cdp, q(dp, "clear") + ".getClientRects().length>0"));
                OverlayBrowser.click(cdp, dp + " [data-date-picker-clear]");
                settle();
                expect("date picker: clearing empties it", "", ev(cdp, q(dp, "input") + ".value"));
                expect("date picker: and brings the placeholder back", "Select a date", ev(cdp, text(dp)));
                expect("date picker: and hides the clear button", "false", ev(cdp, q(dp, "clear") + ".getClientRects().length>0"));

                // ---- the two calendars of a range
                cdp.navigate(base + "/ashlar/components/date-range-picker");
                OverlayBrowser.ready(cdp);
                pick(cdp, "real-range", "document.querySelector('main [data-date-range-picker]')");
                String start = "#real-range [data-date-range-start]";
                String end = "#real-range [data-date-range-end]";
                OverlayBrowser.click(cdp, start + " [data-date-picker-trigger]");
                settle();
                DatePickerBrowser.perform(cdp, "key|Enter");
                settle();
                expect("range: the start is today", "Dec 16, 2026", ev(cdp, text(start)));
                OverlayBrowser.click(cdp, end + " [data-date-picker-trigger]");
                settle();
                expect("range: the end calendar disables the fifteen days before the start", "15", ev(cdp, q(end, "days") + ".querySelectorAll('button:disabled').length"));
                OverlayBrowser.press(cdp, "Escape");
                settle();
                expect("range: Escape closes it", "false", ev(cdp, shown(end)));

                // ---- in the Filter Bar
                cdp.navigate(base + "/ashlar/components/filter-bar");
                OverlayBrowser.ready(cdp);
                String fb = pick(cdp, "real-fb", "document.querySelector('main fieldset [data-date-picker]')");
                expect("filter bar: it starts at its placeholder", "Any date", ev(cdp, text(fb)));
                expect("filter bar: its bottom margin is removed by the row", "0px", ev(cdp, "getComputedStyle(document.querySelector('" + fb + "')).marginBottom"));
                expect("filter bar: it is 12rem wide at this width (sm:w-48)", "192", ev(cdp, "Math.round(document.querySelector('" + fb + "').getBoundingClientRect().width)"));
                OverlayBrowser.click(cdp, fb + " [data-date-picker-trigger]");
                settle();
                expect("filter bar: a click opens the calendar", "true", ev(cdp, shown(fb)));
                expect("filter bar: the calendar is 18rem wide, wider than the picker", "288", ev(cdp, "Math.round(" + q(fb, "panel") + ".getBoundingClientRect().width)"));
                DatePickerBrowser.perform(cdp, "key|Enter");
                settle();
                expect("filter bar: a choice closes it", "false", ev(cdp, shown(fb)));
                expect("filter bar: and the trigger names the date", "Dec 16, 2026", ev(cdp, text(fb)));
                OverlayBrowser.click(cdp, fb + " [data-date-picker-clear]");
                settle();
                expect("filter bar: clearing brings the placeholder back", "Any date", ev(cdp, text(fb)));
            }
        }
    }

    @Test
    void thePageLoadsTheLibrarysPackagedScript() {
        assertEquals("true", served);
    }

    @Test
    void everyCalendarOnEveryPageIsRenderedClosed() {
        assertEquals(3, CLOSED.size());
        CLOSED.forEach((path, state) -> assertTrue(state.matches("[1-9][0-9]* pickers, 0 not closed"), path + ": " + state));
    }

    @Test
    void theRealCalendarsWorkEndToEnd() {
        assertEquals(List.of(), FAILURES);
    }
}
