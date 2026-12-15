package dev.redspartanlabs.ashlar.showcase.cascade;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What the Date Picker suites share: the fixtures (the variants of a Date Picker and of a Date Range Picker the suites render), the two renderings of each (the REAL template, rendered in this
 * process, and the FROZEN legacy markup, {@code /parity/date-picker/date-picker-legacy.html}), the pinned clock, locale and time zone, the pages the scenarios run on, the snapshot that reads a
 * picker's state the same way from either rendering, and trusted browser input.
 *
 * <p>The legacy markup is a fixture, not a rewrite of the real template's output: it is what the templates rendered for each variant at commit 185acc3, before the migration. Every variant is
 * rendered with the name {@value #TOKEN}; {@link #markup} gives an instance its own name, which the ids of its parts are derived from. Two variants carry the Filter Bar's Tailwind row.
 *
 * <p>The snapshot never reads a class, or an attribute only one rendering has: a part is "shown" while it has a layout box, a grid cell's tone is read from its COMPUTED color and weight
 * (the selected cell is white text, the current one semibold), and whether the value looks like a placeholder from its computed color against the trigger's.
 */
final class DatePickerBrowser {

    /** The name every variant is rendered with; a page gives each instance its own by replacing it. */
    static final String TOKEN = "zzdp";

    /** Wednesday 16 December 2026, noon, local time: what {@code new Date()} and {@code Date.now()} answer on every page of these suites. December 2026 starts on a Tuesday. */
    static final String CLOCK = "(function(){var R=Date,NOW=new R(2026,11,16,12,0,0).getTime();function F(){if(!new.target){return new R(NOW).toString();}"
            + "return arguments.length===0?new R(NOW):Reflect.construct(R,arguments);}F.prototype=R.prototype;F.now=function(){return NOW};F.parse=R.parse;F.UTC=R.UTC;window.Date=F;})();";

    static final String LONG_PLACEHOLDER = "Whenever it suits you best, any day at all";

    private DatePickerBrowser() {
    }

    // ---------------------------------------------------------------- the fixtures

    /** A variant: its template, its parameters, and the markup the showcase puts before and after it (empty for most). */
    record Variant(String key, String template, Map<String, Object> params, String before, String after) {
    }

    /** Every variant the suites render, in the order the fixture file holds them. */
    static final Map<String, Variant> VARIANTS = new LinkedHashMap<>();

    static {
        add("basic", "label", "Date");
        add("selected", "label", "Date", "value", "2026-12-10");
        add("today", "label", "Date", "value", "2026-12-16");
        add("long", "label", "Date", "value", "2026-09-28", "format", "MMMM d, yyyy");
        add("ddmm", "label", "Date", "value", "2026-12-10", "format", "dd/MM/yyyy");
        add("mmdd", "label", "Date", "value", "2026-12-10", "format", "MM/dd/yyyy");
        add("iso", "label", "Date", "value", "2026-12-10", "format", "yyyy-MM-dd");
        add("placeholder", "label", "Date", "placeholder", LONG_PLACEHOLDER);
        add("disabled", "label", "Date", "disabled", true);
        add("disabledselected", "label", "Date", "value", "2026-12-10", "disabled", true);
        add("required", "label", "Date", "required", true);
        add("requiredcustom", "label", "Date", "required", true, "requiredMessage", "Pick the day you leave.");
        add("minmax", "label", "Date", "minDate", "2026-12-05", "maxDate", "2026-12-20");
        add("minmaxselected", "label", "Date", "value", "2026-12-10", "minDate", "2026-12-05", "maxDate", "2026-12-20");
        add("outofrange", "label", "Date", "value", "2026-12-01", "minDate", "2026-12-05", "maxDate", "2026-12-20");
        add("futuremin", "label", "Date", "minDate", "2027-03-10");
        add("baddate", "label", "Date", "value", "2026-02-30");
        put("filterbar", "date-picker.jte", "<div class=\"" + SelectBrowser.FILTER_BAR_WRAPPER + "\">", "</div>", "label", "Due", "placeholder", "Any date");
        put("filterbarselected", "date-picker.jte", "<div class=\"" + SelectBrowser.FILTER_BAR_WRAPPER + "\">", "</div>", "label", "Due", "value", "2026-12-10");
        range("range");
        range("rangeselected", "startValue", "2026-12-08", "endValue", "2026-12-18");
        range("rangerequired", "required", true);
        range("rangebackwards", "startValue", "2026-12-18", "endValue", "2026-12-08", "helpText", "Both days count.");
    }

    private static void add(String key, Object... params) {
        put(key, "date-picker.jte", "", "", params);
    }

    private static void put(String key, String template, String before, String after, Object... params) {
        Map<String, Object> all = OverlayBrowser.o("name", TOKEN);
        for (int i = 0; i < params.length; i += 2) {
            all.put((String) params[i], params[i + 1]);
        }
        VARIANTS.put(key, new Variant(key, template, all, before, after));
    }

    private static void range(String key, Object... params) {
        Map<String, Object> all = OverlayBrowser.o("startName", TOKEN + "s", "endName", TOKEN + "e", "label", "Trip", "id", TOKEN);
        for (int i = 0; i < params.length; i += 2) {
            all.put((String) params[i], params[i + 1]);
        }
        VARIANTS.put(key, new Variant(key, "date-range-picker.jte", all, "", ""));
    }

    /** The REAL template's rendering of a variant (name {@value #TOKEN}), script tags included, inside the markup its variant has around it. */
    static String realTemplate(String key) {
        Variant v = VARIANTS.get(key);
        return v.before() + OverlayBrowser.renderComponent(v.template(), v.params()) + v.after();
    }

    private static final Pattern SECTION = Pattern.compile("<!-- ==== variant: ([a-z]+) ==== -->\n");

    /** The frozen legacy fixture text (LF line endings). */
    static String legacyFixture() throws IOException {
        return SelectBrowser.resource("/parity/date-picker/date-picker-legacy.html");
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

    static String legacyScript() throws IOException {
        return SelectBrowser.resource("/parity/date-picker/date-picker-legacy.js");
    }

    /** The markup of a variant as an instance called {@code instance}: the legacy rendering (fixture, then the Icon's own legacy classes) or the real template's. */
    static String markup(boolean legacyRendering, String key, String instance) throws IOException {
        String html;
        if (legacyRendering) {
            String fixture = legacyMarkups().get(key);
            if (fixture == null) {
                throw new IllegalArgumentException("no legacy fixture for " + key);
            }
            html = new IconLegacyMarkup().rewrite(fixture);
        } else {
            html = realTemplate(key);
        }
        return html.replace(TOKEN, instance);
    }

    /** The stylesheets a rendering is shown with: the legacy markup on Ashlar's own (the Modal, Drawer and Popover around it) and the Date Picker oracle, the real one on the application's. */
    static List<String> sheets(boolean legacyRendering) {
        return legacyRendering ? List.of(ParityFrames.ASHLAR, ParityFrames.generated("date-picker-oracle.css")) : List.of(ParityFrames.APP);
    }

    // ---------------------------------------------------------------- the pinned environment

    /** Fixes the locale and time zone of a browser session (once per session, before the first navigation). The clock is fixed by {@link #CLOCK} in the page. */
    static void pin(DevToolsSession cdp) throws Exception {
        cdp.call("Emulation.setLocaleOverride", "{\"locale\":\"en-US\"}");
        cdp.call("Emulation.setTimezoneOverride", "{\"timezoneId\":\"America/New_York\"}");
    }

    // ---------------------------------------------------------------- the page

    /** The in-page script: what the snapshot reads and the counters. */
    static final String SCRIPT = """
            window.__changes = 0; window.__invalids = 0; window.__errs = 0;
            document.addEventListener('change', function (e) { if (e.target.matches && e.target.matches('[data-date-picker-input]')) { window.__changes++; } }, true);
            document.addEventListener('invalid', function () { window.__invalids++; }, true);
            window.addEventListener('error', function () { window.__errs++; });
            window.__busy = function () { return document.getAnimations().filter(function (a) { return a.playState === 'running' || a.playState === 'pending'; }).length; };
            function __shown(e) { return !!e && e.getClientRects().length > 0; }
            function __all(root, s) { return [].slice.call(root.querySelectorAll(s)); }
            function __text(e) { return e.textContent.trim(); }
            function __ranges(numbers) {
              var out = [], i = 0;
              while (i < numbers.length) {
                var j = i;
                while (j + 1 < numbers.length && numbers[j + 1] === numbers[j] + 1) { j++; }
                out.push(j > i ? numbers[i] + '-' + numbers[j] : String(numbers[i]));
                i = j + 1;
              }
              return out.join(',') || '-';
            }
            function __describe(e) {
              if (!e || e === document.body) { return 'body'; }
              if (e.matches('[data-modal-dialog],[data-drawer-panel]')) { return 'panel:' + e.closest('[data-modal],[data-drawer]').id; }
              if (e.id) { return e.id; }
              var root = e.closest('[data-date-picker]');
              if (root) {
                var n = __all(document, '[data-date-picker]').indexOf(root) + 1;
                if (e.matches('[data-date-picker-days] > button')) { return n + ':cell:' + __text(e); }
                var parts = ['clear', 'prev', 'next', 'title', 'today', 'input'];
                for (var k = 0; k < parts.length; k++) { if (e.matches('[data-date-picker-' + parts[k] + ']')) { return n + ':' + parts[k]; } }
              }
              return e.tagName.toLowerCase();
            }
            function __a11y(root) {
              var p = [], trigger = root.querySelector('[data-date-picker-trigger]'), panel = root.querySelector('[data-date-picker-panel]');
              var label = root.querySelector('label'), input = root.querySelector('[data-date-picker-input]'), clear = root.querySelector('[data-date-picker-clear]');
              if (trigger.getAttribute('aria-haspopup') !== 'dialog') { p.push('haspopup'); }
              if (trigger.getAttribute('aria-controls') !== panel.id) { p.push('controls'); }
              if (!label || label.getAttribute('for') !== trigger.id) { p.push('label-for'); }
              if (panel.getAttribute('role') !== 'dialog' || panel.getAttribute('aria-modal') !== 'false' || panel.getAttribute('aria-label') !== 'Choose date') { p.push('dialog'); }
              if (input.getAttribute('aria-hidden') !== 'true' || input.getAttribute('tabindex') !== '-1') { p.push('input'); }
              if (root.querySelector('[data-date-picker-status]').getAttribute('aria-live') !== 'polite') { p.push('status'); }
              if (root.querySelector('[data-date-picker-title]').getAttribute('aria-live') !== 'polite') { p.push('title-live'); }
              if (root.querySelector('[data-date-picker-error]').getAttribute('role') !== 'alert') { p.push('error-role'); }
              if (clear.getAttribute('aria-label') !== 'Clear date') { p.push('clear-label'); }
              if (__all(root, '[data-date-picker-days] > button[tabindex="0"]').length > 1) { p.push('roving'); }
              return p.length ? p.join(',') : 'ok';
            }
            function __picker(root, pre) {
              var trigger = root.querySelector('[data-date-picker-trigger]'), panel = root.querySelector('[data-date-picker-panel]'), input = root.querySelector('[data-date-picker-input]');
              var value = root.querySelector('[data-date-picker-value]'), clear = root.querySelector('[data-date-picker-clear]'), err = root.querySelector('[data-date-picker-error]');
              var title = root.querySelector('[data-date-picker-title]'), grid = root.querySelector('[data-date-picker-days]'), today = root.querySelector('[data-date-picker-today]');
              var p = [], open = __shown(panel), cells = __all(grid, ':scope > button');
              p.push('exp=' + trigger.getAttribute('aria-expanded'));
              p.push('panel=' + (open ? 'shown' : 'none'));
              if (open) {
                var numbered = cells.map(function (c, i) { return { c: c, n: i + 1, s: getComputedStyle(c) }; });
                p.push('title=' + __text(title));
                p.push('tdis=' + title.disabled);
                p.push('tlabel=' + (title.getAttribute('aria-label') || '-'));
                p.push('nav=' + root.querySelector('[data-date-picker-prev]').getAttribute('aria-label') + '/' + root.querySelector('[data-date-picker-next]').getAttribute('aria-label'));
                p.push('week=' + (__shown(root.querySelector('[data-date-picker-weekdays]')) ? 'shown' : 'none'));
                p.push('cols=' + getComputedStyle(grid).gridTemplateColumns.split(' ').length);
                p.push('blanks=' + (grid.children.length - cells.length));
                p.push('cells=' + cells.length + ':' + (cells.length ? __text(cells[0]) + '..' + __text(cells[cells.length - 1]) : ''));
                p.push('off=' + __ranges(numbered.filter(function (x) { return x.c.disabled; }).map(function (x) { return x.n; })));
                p.push('white=' + (numbered.filter(function (x) { return x.s.color === 'rgb(255, 255, 255)'; }).map(function (x) { return __text(x.c); }).join('|') || '-'));
                p.push('bold=' + (numbered.filter(function (x) { return x.s.fontWeight === '600'; }).map(function (x) { return __text(x.c); }).join('|') || '-'));
                p.push('tab=' + (numbered.filter(function (x) { return x.c.tabIndex === 0; }).map(function (x) { return x.c.getAttribute('aria-label'); }).join('|') || '-'));
                p.push('todaybtn=' + (today.disabled ? 'disabled' : 'enabled'));
              }
              p.push('val=' + (input.value || '-'));
              p.push('text=' + (value.textContent.trim() || '-'));
              p.push('ph=' + (getComputedStyle(value).color !== getComputedStyle(trigger).color ? 'muted' : 'normal'));
              p.push('clear=' + (__shown(clear) ? 'shown' : '-'));
              p.push('err=' + (__shown(err) ? 'shown:' + err.textContent.trim() : '-'));
              p.push('inv=' + (trigger.getAttribute('aria-invalid') || '-'));
              p.push('desc=' + (trigger.getAttribute('aria-describedby') || '-'));
              p.push('disabled=' + trigger.disabled);
              p.push('status=' + (root.querySelector('[data-date-picker-status]').textContent.trim() || '-'));
              p.push('min=' + (root.dataset.minDate || '-'));
              p.push('max=' + (root.dataset.maxDate || '-'));
              p.push('a11y=' + __a11y(root));
              return p.map(function (x) { return pre + x; }).join(';');
            }
            window.__snap = function () {
              var c = window.__cfg, roots = __all(document, '[data-date-picker]'), p = [];
              roots.forEach(function (r, i) { p.push(__picker(r, i ? (i + 1) + ':' : '')); });
              var range = document.querySelector('[data-date-range-error]');
              if (range) { p.push('rangeerr=' + (__shown(range) ? 'shown:' + range.textContent.trim() : '-')); }
              c.overlays.forEach(function (id) {
                var panel = document.getElementById(id).querySelector('[data-modal-dialog],[data-drawer-panel]');
                p.push(id + '=' + (panel.getClientRects().length > 0 ? 'shown' : 'hidden'));
              });
              if (c.pop) { p.push('popover=' + (document.getElementById('pop-t').getAttribute('aria-expanded') === 'true' ? 'open' : 'closed')); }
              p.push('focus=' + __describe(document.activeElement));
              p.push('changes=' + window.__changes);
              p.push('invalids=' + window.__invalids);
              p.push('errs=' + window.__errs);
              return p.join(';');
            };
            """;

    /** The page of one scenario: the host, the variants as instances {@code c1}, {@code c2}, ..., the scripts from {@code scriptBase} ("/ashlar/js/" for the real ones). */
    static String page(boolean legacyRendering, List<String> variants, String host, boolean form, boolean rtl, String scriptBase) throws IOException {
        StringBuilder cfg = new StringBuilder("window.__cfg={overlays:[");
        SelectBrowser.overlays(host).forEach(o -> cfg.append("'").append(o).append("',"));
        cfg.append("],pop:").append(host.equals("popmodal")).append("};");
        StringBuilder links = new StringBuilder();
        sheets(legacyRendering).forEach(href -> links.append("<link rel=\"stylesheet\" href=\"").append(href).append("\">"));
        StringBuilder component = new StringBuilder();
        for (int i = 0; i < variants.size(); i++) {
            component.append(markup(legacyRendering, variants.get(i), "c" + (i + 1)));
        }
        return "<!doctype html><html data-theme=\"light\"" + (rtl ? " dir=\"rtl\"" : "") + "><head><meta charset=\"utf-8\">" + links
                + "<script>" + CLOCK + cfg + SCRIPT + "</script></head><body style=\"margin:8px\">"
                + OverlayBrowser.withScripts(SelectBrowser.body(component.toString(), host, form), scriptBase) + "</body></html>";
    }

    // ---------------------------------------------------------------- trusted input

    private static void key(DevToolsSession cdp, String name) throws Exception {
        String k = name.startsWith("Shift+") ? name.substring(6) : name;
        int virtualKey = switch (k) {
            case "Escape" -> 27;
            case "Tab" -> 9;
            case "Enter" -> 13;
            case "Space" -> 32;
            case "PageUp" -> 33;
            case "PageDown" -> 34;
            case "End" -> 35;
            case "Home" -> 36;
            case "ArrowLeft" -> 37;
            case "ArrowUp" -> 38;
            case "ArrowRight" -> 39;
            case "ArrowDown" -> 40;
            default -> throw new IllegalArgumentException(name);
        };
        String text = k.equals("Enter") ? "\r" : k.equals("Space") ? " " : null;
        String common = "\"key\":" + DevToolsSession.quote(k.equals("Space") ? " " : k) + ",\"code\":" + DevToolsSession.quote(k) + ",\"windowsVirtualKeyCode\":" + virtualKey
                + ",\"nativeVirtualKeyCode\":" + virtualKey + ",\"modifiers\":" + (name.startsWith("Shift+") ? 8 : 0);
        cdp.call("Input.dispatchKeyEvent", "{\"type\":\"rawKeyDown\"," + common + "}");
        if (text != null) {
            cdp.call("Input.dispatchKeyEvent", "{\"type\":\"char\",\"text\":" + DevToolsSession.quote(text) + "," + common + "}");
        }
        cdp.call("Input.dispatchKeyEvent", "{\"type\":\"keyUp\"," + common + "}");
    }

    /** {@link SelectBrowser#perform}'s actions, with this suite's own keys (a calendar needs Left, Right and more). */
    static void perform(DevToolsSession cdp, String action) throws Exception {
        if (action.startsWith("key|")) {
            key(cdp, action.substring(4));
        } else {
            SelectBrowser.perform(cdp, action);
        }
    }

    static String snapshot(DevToolsSession cdp) throws Exception {
        return cdp.evaluate("window.__snap()");
    }

}
