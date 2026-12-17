package dev.redspartanlabs.ashlar.showcase.cascade;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

/**
 * The eight behaviour scenarios of the Filter Bar. The Filter Bar has no script and no events of its own, so they record what a page gets from the controls INSIDE it: the group's name, keyboard
 * order across wrapped rows, what the page's own form submits and resets, a calendar opening and closing in the row, two bars on one page, and the layout across the 40rem boundary. Every step is
 * trusted input, and after each one the same snapshot is taken. The snapshot holds no text-dependent size: a field's width (which the bar states), a button by name only, and each item's row by
 * the order of the rows' bottom edges.
 */
final class FilterBarScenarios {

    private FilterBarScenarios() {
    }

    /** A step: an action of {@link DatePickerBrowser#perform}, or {@code width|N}, and what the snapshot after it must contain. */
    record Step(String action, List<String> expects) {
    }

    /** A scenario: the viewport width, the bars' contents (each bar in a form of its own, {@code host} a container style around it), and the steps. */
    record Scenario(String name, int width, String host, List<String> bars, List<Step> steps) {
    }

    private static Step s(String action, String... expects) {
        return new Step(action, List.of(expects));
    }

    private static String filters() {
        return String.join("\n", FilterBarBrowser.search("q"), FilterBarBrowser.select("status", "Status"), FilterBarBrowser.date("after", "Created after"), FilterBarBrowser.apply(), FilterBarBrowser.clear());
    }

    private static final String FOCUS_SEARCH = "js|document.querySelector('[data-bar] [data-search-input] input').focus()";
    private static final String DATE_TRIGGER = "click|[data-bar] [data-date-picker-trigger]";
    private static final String TAB = "key|Tab";

    static List<Scenario> all() {
        List<Step> fill = List.of(
                s(FOCUS_SEARCH), s("type|acme", "data=q=acme"),
                s("click|[data-bar] [data-select-trigger]"), s("click|[data-bar] [data-select-option]", "status=active"),
                s(DATE_TRIGGER, "calendar=1"), s("key|Enter", "after=2026-12-16", "calendar=0"));
        List<Step> reset = new ArrayList<>(fill);
        reset.add(s("click|[data-bar] button[type=reset]", "submits=0"));
        return List.of(
                new Scenario("B1-structure", 1000, "", List.of(filters()), List.of(s("none", "1:name=Quick filters", "submits=0", "errs=0"))),
                new Scenario("B2-tab-order-across-rows", 1000, "max-width:420px", List.of(filters()), List.of(
                        s("js|document.getElementById('before').focus()", "focus=button#before"), s(TAB, "focus=input"), s(TAB), s(TAB), s(TAB, "Apply"), s(TAB, "Clear"), s(TAB, "focus=button#after"))),
                new Scenario("B3-form-serialization", 1000, "", List.of(filters()), fill),
                new Scenario("B4-native-reset", 1000, "", List.of(filters()), reset),
                new Scenario("B5-enter-submits", 1000, "", List.of(filters()), List.of(s(FOCUS_SEARCH), s("type|x"), s("key|Enter", "submits=1"))),
                new Scenario("B6-calendar-in-the-row", 1000, "", List.of(filters()), List.of(
                        s(DATE_TRIGGER, "calendar=1"), s("key|Escape", "calendar=0"), s(DATE_TRIGGER, "calendar=1"), s("key|Enter", "calendar=0", "after=2026-12-16"))),
                new Scenario("B7-two-bars", 1000, "", List.of(filters(), String.join("\n", FilterBarBrowser.search("q2"), FilterBarBrowser.date("after2", "Created after"), FilterBarBrowser.apply())),
                        List.of(s(FOCUS_SEARCH), s("type|acme", "1:data=q=acme", "2:data=q2=&"), s("click|[data-bar=\"2\"] [data-date-picker-trigger]", "1:calendar=0", "2:calendar=1"),
                                s("key|Enter", "2:data=q2=&after2=2026-12-16", "1:data=q=acme&status=&after=;"), s("click|[data-bar=\"2\"] button[type=submit]", "submits=1"))),
                new Scenario("B8-across-the-boundary", 1000, "", List.of(filters()), List.of(
                        s("width|641", "192@r0"), s("width|640", "192@r0"), s("width|639", "623@r0"), s("width|375", "359@r0"), s("width|1280", "192@r0"))));
    }

    private static final String SNAPSHOT = """
            window.__submits = 0; window.__errs = 0;
            window.addEventListener('error', function () { window.__errs++; });
            document.addEventListener('submit', function (e) { window.__submits++; e.preventDefault(); }, true);
            window.__snap = function () {
              var out = [];
              [].forEach.call(document.querySelectorAll('[data-bar]'), function (bar) {
                var n = bar.getAttribute('data-bar'), f = bar.firstElementChild, legend = f.querySelector(':scope > legend'), row = legend.nextElementSibling;
                var kids = [].filter.call(row.children, function (k) { return k.tagName !== 'SCRIPT'; });
                var bottoms = [];
                kids.forEach(function (k) { var b = Math.round(k.getBoundingClientRect().bottom); if (bottoms.indexOf(b) < 0) { bottoms.push(b); } });
                bottoms.sort(function (a, b) { return a - b; });
                out.push(n + ':name=' + legend.textContent.trim());
                out.push(n + ':items=' + kids.map(function (k) { return (k.tagName === 'BUTTON' ? k.textContent.trim() : Math.round(k.getBoundingClientRect().width)) + '@r' + bottoms.indexOf(Math.round(k.getBoundingClientRect().bottom)); }).join(','));
                out.push(n + ':data=' + Array.from(new FormData(bar.closest('form'))).map(function (p) { return p[0] + '=' + p[1]; }).join('&'));
                out.push(n + ':calendar=' + [].filter.call(bar.querySelectorAll('[data-date-picker-panel]'), function (p) { return p.getClientRects().length > 0; }).length);
              });
              var a = document.activeElement;
              out.push('focus=' + (!a || a === document.body ? 'body' : a.tagName.toLowerCase() + '#' + a.id + ':' + (a.name || a.textContent.replace(/\\s+/g, ' ').trim()).slice(0, 24)));
              out.push('submits=' + window.__submits);
              out.push('errs=' + window.__errs);
              return out.join(';');
            };
            """;

    private static String page(boolean legacyRendering, Scenario scenario, String scriptBase) throws IOException {
        StringBuilder links = new StringBuilder();
        FilterBarBrowser.sheets(legacyRendering).forEach(href -> links.append("<link rel=\"stylesheet\" href=\"").append(href).append("\">"));
        StringBuilder body = new StringBuilder("<button id=\"before\" type=\"button\">before</button>");
        for (int i = 0; i < scenario.bars().size(); i++) {
            body.append("<form action=\"#\" style=\"").append(scenario.host()).append("\"><div data-bar=\"").append(i + 1).append("\">")
                    .append(FilterBarBrowser.markup(legacyRendering, i == 0 ? "Quick filters" : "Date filters", scenario.bars().get(i))).append("</div></form>");
        }
        body.append("<button id=\"after\" type=\"button\">after</button><div style=\"height:900px\"></div>");
        return "<!doctype html><html data-theme=\"light\"><head><meta charset=\"utf-8\">" + links + "<script>" + DatePickerBrowser.CLOCK + SNAPSHOT + "</script>"
                + "<style>*,*::before,*::after{transition:none !important;animation:none !important}</style></head><body style=\"margin:8px\">" + OverlayBrowser.withScripts(body.toString(), scriptBase) + "</body></html>";
    }

    /** Every scenario in its own fresh browser: the snapshot at load and after every step. */
    static Map<String, List<String>> runAll(ParitySession session, CascadeFixtureServer server, boolean legacyRendering) throws Exception {
        String scripts = server.ashlarScript("");
        Map<String, List<String>> out = new LinkedHashMap<>();
        for (Scenario scenario : all()) {
            String url = server.registerRaw(page(legacyRendering, scenario, scripts));
            try (DevToolsSession cdp = FilterBarStates.pinned(new DevToolsSession(session.chrome().executable()))) {
                FilterBarStates.load(cdp, url, scenario.width());
                List<String> lines = new ArrayList<>();
                lines.add(cdp.evaluate("window.__snap()"));
                for (Step step : scenario.steps()) {
                    if (step.action().startsWith("width|")) {
                        OverlayBrowser.viewport(cdp, Integer.parseInt(step.action().substring(6)), FilterBarStates.HEIGHT);
                    } else {
                        DatePickerBrowser.perform(cdp, step.action());
                    }
                    DatePickerStates.settle(cdp);
                    lines.add(cdp.evaluate("window.__snap()"));
                }
                out.put(scenario.name(), lines);
            } catch (IllegalStateException e) {
                throw new IllegalStateException(scenario.name() + " could not run: " + e.getMessage(), e);
            }
        }
        return out;
    }

    static String transcript(Map<String, List<String>> run) {
        StringBuilder out = new StringBuilder();
        for (Scenario scenario : all()) {
            List<String> lines = run.get(scenario.name());
            out.append(scenario.name()).append(" | load | ").append(lines.get(0)).append('\n');
            for (int i = 0; i < scenario.steps().size(); i++) {
                out.append(scenario.name()).append(" | ").append(i + 1).append(' ').append(scenario.steps().get(i).action()).append(" | ").append(lines.get(i + 1)).append('\n');
            }
        }
        return out.toString();
    }

    /** The expectations a run does not meet. */
    static List<String> unmet(String which, Map<String, List<String>> run) {
        List<String> problems = new ArrayList<>();
        for (Scenario scenario : all()) {
            List<String> lines = run.get(scenario.name());
            for (int i = 0; i < scenario.steps().size(); i++) {
                for (String expected : scenario.steps().get(i).expects()) {
                    if (!(lines.get(i + 1) + ";").contains(expected)) {
                        problems.add(which + " " + scenario.name() + " step " + (i + 1) + ": expected " + expected + " in " + lines.get(i + 1));
                    }
                }
            }
        }
        return problems;
    }
}
