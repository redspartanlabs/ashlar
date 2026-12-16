package dev.redspartanlabs.ashlar.showcase.cascade;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What the Date Range Picker suites share: the variants of a Date Range Picker they render, the two renderings of each, the pages the scenarios run on, and the snapshot extension that reads the
 * range's own state. Everything about a single Date Picker (the pinned clock, locale and time zone, trusted input, the snapshot of a picker, the scenario runner) is {@link DatePickerBrowser}'s
 * and {@link DatePickerScenarios}'s, used as they are.
 *
 * <p>The two renderings are:
 *
 * <ul>
 *   <li>the FROZEN legacy one: {@code date-range-picker-legacy.html}, which is what the real template rendered for each variant at commit 117d4ed (the Date Range Picker's Tailwind wrapper around
 *       two Date Pickers that were already migrated), with the frozen copy of {@code date-range-picker.js}, on Ashlar's stylesheet and the Date Range Picker oracle (the Tailwind the wrapper's
 *       classes compiled to);</li>
 *   <li>the REAL one: the real template, rendered in this process, with the real script, on the application's stylesheet.</li>
 * </ul>
 *
 * <p>In both, the Date Pickers inside are the real ones: this migration changes the wrapper only. Every variant is rendered with the instance name {@value DatePickerBrowser#TOKEN} (the start
 * field is {@code <name>s}, the end field {@code <name>e}); {@link #markup} gives an instance its own name.
 */
final class DateRangePickerBrowser {

    private DateRangePickerBrowser() {
    }

    /** A variant: its parameters, and the markup a page puts before and after it (empty for most). */
    record Variant(String key, Map<String, Object> params, String before, String after) {
    }

    /** Every variant the suites render, in the order the fixture file holds them. The key is lower-case letters only (the fixture's section marker). */
    static final Map<String, Variant> VARIANTS = new LinkedHashMap<>();

    static {
        range("range");
        range("rangeselected", "startValue", "2026-12-08", "endValue", "2026-12-18");
        range("rangerequired", "required", true);
        range("rangebackwards", "startValue", "2026-12-18", "endValue", "2026-12-08", "helpText", "Both days count.");
        range("rangehelp", "startValue", "2026-12-08", "endValue", "2026-12-18", "helpText", "Both days count.");
        range("rangesameday", "startValue", "2026-12-10", "endValue", "2026-12-10");
        range("rangedisabled", "disabled", true);
        range("rangedisabledselected", "startValue", "2026-12-08", "endValue", "2026-12-18", "disabled", true);
        range("rangeminmax", "minDate", "2026-12-05", "maxDate", "2026-12-20");
        range("rangeminmaxselected", "startValue", "2026-12-08", "endValue", "2026-12-18", "minDate", "2026-12-05", "maxDate", "2026-12-20");
        range("rangeservererror", "startValue", "2026-12-08", "endValue", "2026-12-18", "error", true, "errorMessage", "Choose dates inside the booking window.");
        range("rangeerrordefault", "startValue", "2026-12-18", "endValue", "2026-12-08", "error", true);
        range("rangelong", "startLabel", "The first day of the whole stay, whenever that is", "endLabel", "The last day of the whole stay, whenever that is",
                "startPlaceholder", DatePickerBrowser.LONG_PLACEHOLDER, "endPlaceholder", DatePickerBrowser.LONG_PLACEHOLDER, "helpText", "Both days count, and the end can be the start.");
        put("rangefilterbar", "<div class=\"" + SelectBrowser.FILTER_BAR_WRAPPER + "\">", "</div>", "startValue", "2026-12-08", "endValue", "2026-12-18");
    }

    private static void range(String key, Object... params) {
        put(key, "", "", params);
    }

    private static void put(String key, String before, String after, Object... params) {
        Map<String, Object> all = OverlayBrowser.o("startName", DatePickerBrowser.TOKEN + "s", "endName", DatePickerBrowser.TOKEN + "e", "label", "Trip", "id", DatePickerBrowser.TOKEN);
        for (int i = 0; i < params.length; i += 2) {
            all.put((String) params[i], params[i + 1]);
        }
        VARIANTS.put(key, new Variant(key, all, before, after));
    }

    /** The REAL template's rendering of a variant (name {@value DatePickerBrowser#TOKEN}), script tags included, inside the markup its variant has around it. */
    static String realTemplate(String key) {
        Variant v = VARIANTS.get(key);
        return v.before() + OverlayBrowser.renderComponent("date-range-picker.jte", v.params()) + v.after();
    }

    private static final Pattern SECTION = Pattern.compile("<!-- ==== variant: ([a-z]+) ==== -->\n");

    /** The frozen legacy fixture text (LF line endings). */
    static String legacyFixture() throws IOException {
        return SelectBrowser.resource("/parity/date-range-picker/date-range-picker-legacy.html");
    }

    /** The frozen legacy markup of every variant, by key, exactly as the fixture holds it. */
    static Map<String, String> legacyMarkups() throws IOException {
        String text = legacyFixture();
        Matcher m = SECTION.matcher(text);
        Map<String, String> out = new LinkedHashMap<>();
        String key = null;
        int from = 0;
        while (m.find()) {
            if (key != null) {
                out.put(key, text.substring(from, m.start()));
            }
            key = m.group(1);
            from = m.end();
        }
        if (key != null) {
            out.put(key, text.substring(from));
        }
        return out;
    }

    /** The frozen copy of date-range-picker.js (a provenance header, then the original byte for byte). */
    static String legacyScript() throws IOException {
        return SelectBrowser.resource("/parity/date-range-picker/date-range-picker-legacy.js");
    }

    /** The markup of a variant as an instance called {@code instance}: the frozen legacy rendering (the fixture exactly) or the real template's. */
    static String markup(boolean legacyRendering, String key, String instance) throws IOException {
        String html;
        if (legacyRendering) {
            html = legacyMarkups().get(key);
            if (html == null) {
                throw new IllegalArgumentException("no legacy fixture for " + key);
            }
        } else {
            html = realTemplate(key);
        }
        return html.replace(DatePickerBrowser.TOKEN, instance);
    }

    /** The stylesheets a rendering is shown with: the legacy one on Ashlar's own and the Date Range Picker oracle, the real one on the application's. */
    static List<String> sheets(boolean legacyRendering) {
        return legacyRendering ? List.of(ParityFrames.ASHLAR, ParityFrames.generated("date-range-picker-oracle.css")) : List.of(ParityFrames.APP);
    }

    /**
     * Adds what the Date Picker snapshot does not read: for each range, what its fieldset says it is described by, whether it is disabled, its legend and its help text, whether its error shows,
     * and the order in which things happened to a {@code change} listener on the fieldset (installed by the action {@code js|window.__watch()}). Nothing here reads a class or an attribute only
     * one rendering has.
     */
    static final String SNAPSHOT_EXTENSION = """
            (function () {
              var base = window.__snap;
              window.__log = [];
              window.__watch = function () {
                [].forEach.call(document.querySelectorAll('[data-date-range-picker]'), function (f, i) {
                  f.addEventListener('change', function (e) {
                    var err = f.querySelector('[data-date-range-error]');
                    var end = f.querySelector('[data-date-range-end] [data-date-picker]');
                    window.__log.push((i + 1) + ':' + e.target.name + '=' + (e.target.value || '-') + '/err=' + (err.getClientRects().length > 0 ? 'shown' : 'none') + '/min=' + (end.dataset.minDate || '-'));
                  });
                });
              };
              window.__snap = function () {
                var s = base(), parts = [];
                [].forEach.call(document.querySelectorAll('[data-date-range-picker]'), function (f, i) {
                  var pre = (i + 1) + 'r:', err = f.querySelector('[data-date-range-error]'), help = f.querySelector('[id$="-help"]');
                  parts.push(pre + 'desc=' + (f.getAttribute('aria-describedby') || '-'));
                  parts.push(pre + 'disabled=' + f.disabled);
                  parts.push(pre + 'legend=' + f.querySelector('legend').textContent.replace(/\\s+/g, ' ').trim());
                  parts.push(pre + 'help=' + (help ? help.textContent.trim() : '-'));
                  parts.push(pre + 'err=' + (err.getClientRects().length > 0 ? 'shown:' + err.textContent.trim() : '-'));
                  parts.push(pre + 'role=' + err.getAttribute('role'));
                });
                parts.push('log=' + (window.__log.join('|') || '-'));
                return s + ';' + parts.join(';');
              };
            })();
            """;

    /** The page of one scenario: the host, the variants as instances {@code c1}, {@code c2}, ..., the scripts from {@code scriptBase} ("/ashlar/js/" for the real ones). */
    static String page(boolean legacyRendering, List<String> variants, String host, boolean form, String scriptBase) throws IOException {
        StringBuilder cfg = new StringBuilder("window.__cfg={overlays:[");
        SelectBrowser.overlays(host).forEach(o -> cfg.append("'").append(o).append("',"));
        cfg.append("],pop:").append(host.equals("popmodal")).append("};");
        StringBuilder links = new StringBuilder();
        sheets(legacyRendering).forEach(href -> links.append("<link rel=\"stylesheet\" href=\"").append(href).append("\">"));
        StringBuilder component = new StringBuilder();
        for (int i = 0; i < variants.size(); i++) {
            component.append(markup(legacyRendering, variants.get(i), "c" + (i + 1)));
        }
        return "<!doctype html><html data-theme=\"light\"><head><meta charset=\"utf-8\">" + links + "<script>" + DatePickerBrowser.CLOCK + cfg + DatePickerBrowser.SCRIPT + SNAPSHOT_EXTENSION
                + "</script></head><body style=\"margin:8px\">" + OverlayBrowser.withScripts(SelectBrowser.body(component.toString(), host, form), scriptBase) + "</body></html>";
    }

    /** Every scenario in its own fresh browser, once per rendering: the legacy markup with the frozen legacy script, or the real template's markup with the real script. */
    static Map<String, List<String>> runAll(ParitySession session, CascadeFixtureServer server, boolean legacyRendering, List<DatePickerScenarios.Scenario> scenarios) throws Exception {
        String base = legacyRendering ? server.registerScriptsOverAshlar(Map.of("date-range-picker.js", legacyScript())) : server.ashlarScript("");
        Map<String, List<String>> out = new LinkedHashMap<>();
        for (DatePickerScenarios.Scenario scenario : scenarios) {
            String url = server.registerRaw(page(legacyRendering, scenario.variants(), scenario.host(), scenario.form(), base));
            try (DevToolsSession cdp = DatePickerScenarios.open(session.chrome().executable())) {
                out.put(scenario.name(), DatePickerScenarios.run(cdp, url, scenario, false));
            } catch (IllegalStateException e) {
                throw new IllegalStateException(scenario.name() + " could not run: " + e.getMessage(), e);
            }
        }
        return out;
    }
}
