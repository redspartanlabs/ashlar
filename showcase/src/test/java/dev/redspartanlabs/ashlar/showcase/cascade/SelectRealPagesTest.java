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
 * The REAL showcase application (the packaged boot jar, its own templates, stylesheets and scripts as served) driven with trusted input where a Select is used for real:
 *
 * <ul>
 *   <li>the script the Select page loads is the library's packaged select.js, byte for byte;</li>
 *   <li>every Select on the home, Select, Filter Bar and Table pages is rendered closed (its menu has no box and its trigger says it is collapsed);</li>
 *   <li>the navbar's skin Select (layout/page.jte, with {@code skin-select.js}): it starts at its placeholder with no skin, a real keyboard choice applies the skin to {@code <html>} and
 *       stores it, a reload comes back with that skin chosen, a real click on another option switches it, and the Tailwind arbitrary variants around it (no bottom margin, a visually hidden
 *       label, an automatic width no wider than 9rem) still win over the component's own rules;</li>
 *   <li>a Select in the Filter Bar: the row's arbitrary variants (no bottom margin, 12rem wide) still win, it opens, chooses and clears with real input, and its menu is as wide as it is;</li>
 *   <li>a Select on the Select page and one on the home page open, choose and clear with real input.</li>
 * </ul>
 *
 * <p>Nothing here reads a class or a state attribute, so the suite is the same before and after the Select's migration.
 */
class SelectRealPagesTest {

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

    private static void within(String what, double expected, double tolerance, String actual) {
        try {
            if (Math.abs(Double.parseDouble(actual) - expected) > tolerance) {
                FAILURES.add(what + ": expected " + expected + " (+-" + tolerance + "), was " + actual);
            }
        } catch (NumberFormatException e) {
            FAILURES.add(what + ": expected a number near " + expected + ", was " + actual);
        }
    }

    private static final String ALL_CLOSED = "(function(){var r=[].slice.call(document.querySelectorAll('[data-select]'));var bad=r.filter(function(x){"
            + "return x.querySelector('[data-select-menu]').getClientRects().length>0||x.querySelector('[data-select-trigger]').getAttribute('aria-expanded')!=='false'});"
            + "return r.length+' selects, '+bad.length+' not closed'})()";

    private static String sel(String root) {
        return root + " [data-select-trigger]";
    }

    private static String shown(String root) {
        return "(" + "document.querySelector('" + root + " [data-select-menu]').getClientRects().length>0)";
    }

    private static String text(String root) {
        return "document.querySelector('" + root + " [data-select-value]').textContent.trim()";
    }

    private static String muted(String root) {
        return "(getComputedStyle(document.querySelector('" + root + " [data-select-value]')).color!==getComputedStyle(document.querySelector('" + root + " [data-select-trigger]')).color)";
    }

    private static void settle() throws Exception {
        Thread.sleep(350);
    }

    @BeforeAll
    static void run() throws Exception {
        String bootJar = System.getProperty("ashlar.showcase.jar");
        if (bootJar == null) {
            throw new IllegalStateException("ashlar.showcase.jar must be set; run through Gradle (:showcase:test)");
        }
        ParitySession session = ParitySession.open("select-real-pages");
        try (RunningShowcase app = RunningShowcase.start(Path.of(bootJar))) {
            String base = "http://127.0.0.1:" + app.port();
            try (DevToolsSession cdp = new DevToolsSession(session.chrome().executable())) {
                OverlayBrowser.viewport(cdp, 1280, 900);
                SelectBrowser.perform(cdp, "leave");

                // ---- the script served, and every Select on every page that has one rendered closed
                for (String path : List.of("/ashlar/", "/ashlar/components/select", "/ashlar/components/filter-bar", "/ashlar/components/table")) {
                    cdp.navigate(base + path);
                    OverlayBrowser.ready(cdp);
                    CLOSED.put(path, ev(cdp, ALL_CLOSED));
                    if (path.equals("/ashlar/components/select")) {
                        String src = ev(cdp, "document.querySelector('script[type=\"module\"][src$=\"/select.js\"]').src");
                        HttpResponse<String> r = HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create(src)).build(), HttpResponse.BodyHandlers.ofString());
                        String packaged = OverlayBrowser.script("/META-INF/resources/ashlar/js/select.js");
                        served = r.body().replace("\r\n", "\n").equals(packaged) ? "true" : "differs: " + src + " status " + r.statusCode();
                    }
                }

                // ---- the navbar's skin Select
                cdp.navigate(base + "/ashlar/components/table");
                OverlayBrowser.ready(cdp);
                ev(cdp, "(function(){localStorage.removeItem('skin');return 'ok'})()");
                cdp.navigate(base + "/ashlar/components/table");
                OverlayBrowser.ready(cdp);
                String nav = "[data-skin-select]";
                expect("nav: no skin is applied at first", "null", ev(cdp, "document.documentElement.getAttribute('data-skin')"));
                expect("nav: it shows its placeholder", "Default", ev(cdp, text(nav)));
                expect("nav: the placeholder looks like one", "true", ev(cdp, muted(nav)));
                expect("nav: the bottom margin of its root is removed by the navbar's wrapper", "0px", ev(cdp, "getComputedStyle(document.querySelector('" + nav + " [data-select]')).marginBottom"));
                expect("nav: its label is visually hidden", "true", ev(cdp, "document.querySelector('" + nav + " label').getBoundingClientRect().width<=1.5"));
                expect("nav: its trigger is narrower than the 24rem a Select is otherwise", "true", ev(cdp, "document.querySelector('" + sel(nav) + "').getBoundingClientRect().width<=144.5"));
                OverlayBrowser.click(cdp, sel(nav));
                settle();
                expect("nav: a click opens the menu", "true", ev(cdp, shown(nav)));
                expect("nav: ten skins are listed", "10", ev(cdp, "document.querySelectorAll('" + nav + " [data-select-option]').length"));
                for (int i = 0; i < 3; i++) {
                    SelectBrowser.perform(cdp, "key|ArrowDown");
                }
                SelectBrowser.perform(cdp, "key|Enter");
                settle();
                expect("nav: Enter chose the fourth skin and applied it to the page", "foundry", ev(cdp, "document.documentElement.getAttribute('data-skin')"));
                expect("nav: and stored it", "foundry", ev(cdp, "localStorage.getItem('skin')"));
                expect("nav: the trigger names it", "Foundry", ev(cdp, text(nav)));
                expect("nav: it no longer looks like a placeholder", "false", ev(cdp, muted(nav)));
                expect("nav: the menu is closed again", "false", ev(cdp, shown(nav)));
                cdp.navigate(base + "/ashlar/components/table");
                OverlayBrowser.ready(cdp);
                expect("nav: after a reload the skin is still applied", "foundry", ev(cdp, "document.documentElement.getAttribute('data-skin')"));
                expect("nav: and the Select shows it chosen", "Foundry", ev(cdp, text(nav)));
                expect("nav: with its option selected", "foundry", ev(cdp, "document.querySelector('" + nav + " [data-select-option][aria-selected=true]').dataset.selectOptionValue"));
                expect("nav: and the hidden select holding it", "foundry", ev(cdp, "document.querySelector('" + nav + " [data-select-input]').value"));
                OverlayBrowser.click(cdp, sel(nav));
                settle();
                expect("nav: reopened, the chosen skin is highlighted", "foundry", ev(cdp, "document.querySelector('" + nav + " [data-select-option][data-active=true]').dataset.selectOptionValue"));
                OverlayBrowser.click(cdp, nav + " [data-select-option][data-select-option-value=\"axiom\"]");
                settle();
                expect("nav: a click on another skin switches to it", "axiom", ev(cdp, "document.documentElement.getAttribute('data-skin')"));
                expect("nav: and stores it", "axiom", ev(cdp, "localStorage.getItem('skin')"));
                expect("nav: and the trigger names it", "Axiom", ev(cdp, text(nav)));
                ev(cdp, "(function(){localStorage.removeItem('skin');document.documentElement.removeAttribute('data-skin');return 'ok'})()");

                // ---- a Select in the Filter Bar
                cdp.navigate(base + "/ashlar/components/filter-bar");
                OverlayBrowser.ready(cdp);
                ev(cdp, "(function(){var r=document.querySelector('main fieldset [data-select]');r.id='real-fb';r.scrollIntoView({block:'center'});return 'ok'})()");
                Thread.sleep(150);
                String fb = "#real-fb";
                expect("filter bar: the first Select starts at its placeholder", "Any status", ev(cdp, text(fb)));
                expect("filter bar: its bottom margin is removed by the row", "0px", ev(cdp, "getComputedStyle(document.querySelector('" + fb + "')).marginBottom"));
                within("filter bar: it is 12rem wide at this width (sm:w-48)", 192, 1, ev(cdp, "document.querySelector('" + fb + "').getBoundingClientRect().width"));
                expect("filter bar: its clear button is not shown", "false", ev(cdp, "(function(){var c=document.querySelector('" + fb + " [data-select-clear]');return c.getClientRects().length>0})()"));
                OverlayBrowser.click(cdp, sel(fb));
                settle();
                expect("filter bar: a click opens it", "true", ev(cdp, shown(fb)));
                within("filter bar: its menu is as wide as it is", 192, 1, ev(cdp, "document.querySelector('" + fb + " [data-select-menu]').getBoundingClientRect().width"));
                SelectBrowser.perform(cdp, "key|ArrowDown");
                SelectBrowser.perform(cdp, "key|Enter");
                settle();
                String chosen = ev(cdp, text(fb));
                expect("filter bar: a choice closes it", "false", ev(cdp, shown(fb)));
                expect("filter bar: and the trigger names the second option", ev(cdp, "document.querySelectorAll('" + fb + " [data-select-option]')[1].querySelector('span').textContent.trim()"), chosen);
                expect("filter bar: and the clear button appears", "true", ev(cdp, "document.querySelector('" + fb + " [data-select-clear]').getClientRects().length>0"));
                OverlayBrowser.click(cdp, fb + " [data-select-clear]");
                settle();
                expect("filter bar: clearing brings the placeholder back", "Any status", ev(cdp, text(fb)));
                expect("filter bar: and hides the clear button again", "false", ev(cdp, "document.querySelector('" + fb + " [data-select-clear]').getClientRects().length>0"));
                expect("filter bar: and leaves its hidden select empty", "", ev(cdp, "document.querySelector('" + fb + " [data-select-input]').value"));

                // ---- a Select on the Select page, and a clearable one on the Data Table page
                for (String path : List.of("/ashlar/components/select", "/ashlar/")) {
                    cdp.navigate(base + path);
                    OverlayBrowser.ready(cdp);
                    ev(cdp, "(function(){var r=document.querySelector('main [data-select]');r.id='real-sel';r.scrollIntoView({block:'center'});return 'ok'})()");
                    Thread.sleep(150);
                    String root = "#real-sel";
                    OverlayBrowser.click(cdp, sel(root));
                    settle();
                    expect(path + ": a click opens it", "true", ev(cdp, shown(root)));
                    expect(path + ": its trigger controls the menu", "true", ev(cdp, "document.querySelector('" + sel(root) + "').getAttribute('aria-controls')===document.querySelector('" + root + " [data-select-menu]').id"));
                    SelectBrowser.perform(cdp, "key|ArrowDown");
                    SelectBrowser.perform(cdp, "key|ArrowDown");
                    String active = ev(cdp, "document.querySelector('" + root + " [data-select-option][data-active=true] span').textContent.trim()");
                    SelectBrowser.perform(cdp, "key|Enter");
                    settle();
                    expect(path + ": Enter chooses the highlighted option", active, ev(cdp, text(root)));
                    expect(path + ": and closes the menu", "false", ev(cdp, shown(root)));
                    expect(path + ": with focus back on the trigger", "true", ev(cdp, "document.activeElement===document.querySelector('" + sel(root) + "')"));
                    SelectBrowser.perform(cdp, "key|Enter");
                    settle();
                    expect(path + ": Enter reopens it", "true", ev(cdp, shown(root)));
                    OverlayBrowser.press(cdp, "Escape");
                    settle();
                    expect(path + ": Escape closes it", "false", ev(cdp, shown(root)));
                    if (ev(cdp, "!!document.querySelector('" + root + " [data-select-clear]')").equals("true")) {
                        expect(path + ": a chosen value shows the clear button", "true", ev(cdp, "document.querySelector('" + root + " [data-select-clear]').getClientRects().length>0"));
                        OverlayBrowser.click(cdp, root + " [data-select-clear]");
                        settle();
                        expect(path + ": clearing empties the hidden select", "", ev(cdp, "document.querySelector('" + root + " [data-select-input]').value"));
                        expect(path + ": and shows the placeholder", "true", ev(cdp, muted(root)));
                    }
                }
            }
        }
    }

    @Test
    void thePageLoadsTheLibrarysPackagedScript() {
        assertEquals("true", served);
    }

    @Test
    void everySelectOnEveryPageIsRenderedClosed() {
        assertEquals(4, CLOSED.size());
        CLOSED.forEach((path, state) -> assertTrue(state.matches("[1-9][0-9]* selects, 0 not closed"), path + ": " + state));
        assertTrue(CLOSED.get("/ashlar/components/select").matches("(1[0-9]|[2-9][0-9]) selects, 0 not closed"), CLOSED.toString());
    }

    @Test
    void theRealSelectsWorkEndToEnd() {
        assertEquals(List.of(), FAILURES);
    }
}
