package dev.redspartanlabs.ashlar.showcase.cascade;

import java.io.IOException;
import java.util.List;

/**
 * The states the Date Picker parity and pixel suites compare, and the page that holds them: one wrapper per case ({@code data-field="s0"}, {@code "s1"}, ...), each with its own instance of one
 * variant (the instance name is the wrapper's), so one page per configuration and rendering holds every case. Every state is made with TRUSTED browser input (a real click, a real pointer move,
 * real keys), or with the page's own {@code focus()} for a focused control, never by forcing a pseudo-class or by writing a class or an attribute. The page's clock is fixed
 * ({@link DatePickerBrowser#CLOCK}) and its transitions are off.
 *
 * <p>An action's {@code {f}} is the case's wrapper selector ({@code [data-field="s3"]}) and {@code {i}} its instance name.
 *
 * <p>No state is made after choosing or clearing a date: those differ on purpose in dark mode (D-P1), and {@code DatePickerSkinTest} owns them.
 */
final class DatePickerStates {

    private DatePickerStates() {
    }

    /** A state: the variant, whether it sits in a form with a submit button, and the input that makes the state. */
    record Case(String key, String variant, boolean form, List<String> actions) {
    }

    private static Case c(String key, String variant, boolean form, String... actions) {
        return new Case(key, variant, form, List.of(actions));
    }

    private static final String OPEN = "click|#{i}-trigger";
    private static final String HOVER_TRIGGER = "hover|#{i}-trigger";
    private static final String PANEL = "#{i}-panel ";
    private static final String CLEAR = "{f} [data-date-picker-clear]";
    private static final String TITLE = "click|" + PANEL + "[data-date-picker-title]";

    private static String day(int n) {
        return "hover|" + PANEL + "[data-date-picker-days] > button:nth-of-type(" + n + ")";
    }

    private static String part(String hook) {
        return "hover|" + PANEL + "[data-date-picker-" + hook + "]";
    }

    static final List<Case> CASES = List.of(
            c("rest-empty", "basic", false),
            c("rest-selected", "selected", false),
            c("rest-long", "long", false),
            c("rest-ddmm", "ddmm", false),
            c("rest-iso", "iso", false),
            c("rest-long-placeholder", "placeholder", false),
            c("rest-disabled", "disabled", false),
            c("rest-disabled-selected", "disabledselected", false),
            c("rest-required", "required", true),
            c("rest-bad-date", "baddate", false),
            c("rest-filterbar", "filterbar", false),
            c("rest-filterbar-selected", "filterbarselected", false),
            c("hover-trigger", "basic", false, HOVER_TRIGGER),
            c("hover-selected", "selected", false, HOVER_TRIGGER),
            c("hover-disabled", "disabled", false, HOVER_TRIGGER),
            c("hover-clear", "selected", false, "hover|" + CLEAR),
            c("hover-disabled-clear", "disabledselected", false, "hover|" + CLEAR),
            c("focus-trigger", "basic", false, "focus|{i}-trigger"),
            c("focus-clear", "selected", false, "focus|{i}-trigger", "key|Tab"),
            c("open-empty", "basic", false, OPEN),
            c("open-selected", "selected", false, OPEN),
            c("open-today-selected", "today", false, OPEN),
            c("open-current-not-focused", "basic", false, OPEN, "key|ArrowLeft"),
            c("open-selected-not-focused", "selected", false, OPEN, "key|ArrowRight"),
            c("open-hover-day", "basic", false, OPEN, day(8)),
            c("open-hover-current", "basic", false, OPEN, "key|ArrowLeft", day(16)),
            c("open-hover-selected", "selected", false, OPEN, day(10)),
            c("open-minmax", "minmax", false, OPEN),
            c("open-minmax-hover-disabled", "minmax", false, OPEN, day(2)),
            c("open-minmax-selected", "minmaxselected", false, OPEN),
            c("open-out-of-range", "outofrange", false, OPEN),
            c("open-out-of-range-hover-selected", "outofrange", false, OPEN, day(1)),
            c("open-future-minimum", "futuremin", false, OPEN),
            c("open-future-minimum-hover-current", "futuremin", false, OPEN, day(16)),
            c("open-future-minimum-hover-today", "futuremin", false, OPEN, part("today")),
            c("open-next-month", "basic", false, OPEN, "click|" + PANEL + "[data-date-picker-next]"),
            c("open-hover-prev", "basic", false, OPEN, part("prev")),
            c("open-hover-next", "basic", false, OPEN, part("next")),
            c("open-hover-title", "basic", false, OPEN, part("title")),
            c("open-hover-today", "basic", false, OPEN, part("today")),
            c("open-focus-today", "basic", false, OPEN, "key|Tab"),
            c("open-focus-next", "basic", false, OPEN, "key|Shift+Tab"),
            c("open-focus-title", "basic", false, OPEN, "key|Shift+Tab", "key|Shift+Tab"),
            c("open-focus-prev", "basic", false, OPEN, "key|Shift+Tab", "key|Shift+Tab", "key|Shift+Tab"),
            c("open-filterbar", "filterbar", false, OPEN),
            c("month-view", "basic", false, OPEN, TITLE),
            c("month-view-hover", "basic", false, OPEN, TITLE, day(3)),
            c("month-view-selected", "selected", false, OPEN, TITLE),
            c("month-view-minmax", "minmax", false, OPEN, TITLE),
            c("year-view", "basic", false, OPEN, TITLE, TITLE),
            c("year-view-selected", "selected", false, OPEN, TITLE, TITLE),
            c("year-view-hover", "basic", false, OPEN, TITLE, TITLE, day(3)),
            c("year-view-minmax", "minmax", false, OPEN, TITLE, TITLE),
            c("year-view-hover-disabled-title", "basic", false, OPEN, TITLE, TITLE, part("title")),
            c("invalid-after-submit", "required", true, "click|#{i}-submit"),
            c("invalid-hover", "required", true, "click|#{i}-submit", HOVER_TRIGGER),
            c("invalid-focus", "required", true, "click|#{i}-submit", "focus|{i}-trigger"),
            c("invalid-open", "required", true, "click|#{i}-submit", OPEN),
            c("invalid-custom-message", "requiredcustom", true, "click|#{i}-submit"));

    /*
     * The one approved difference among these states (D-P1). The value of "rest-bad-date" (30 February) cannot be formatted by the server, which renders the placeholder's look; the script then
     * reads it as 2 March and shows it. The legacy script only took away the light placeholder class, so in dark mode the date stayed muted; the migrated script says it is chosen, so it is
     * drawn like any date, as it already was in light mode. Only the value's text color differs, and what follows the text color.
     */
    static final String APPROVED_CASE = "rest-bad-date";
    private static final List<String> APPROVED_PROPERTIES = List.of("border-bottom-color", "border-left-color", "border-right-color", "border-top-color", "color", "outline-color");

    /** Whether a difference line of the computed-style suites is the approved one: a dark configuration, that case, the value span, one of those properties. */
    static boolean approved(String finding) {
        String[] p = finding.split(" \\| ");
        return p.length >= 3 && p[0].startsWith("dark/") && p[0].split(" ")[1].equals(APPROVED_CASE) && p[1].endsWith(":4:span") && APPROVED_PROPERTIES.contains(p[2]);
    }

    /** "config property" of an approved difference line, and the whole list of them that must appear: every property in each of the eleven dark configurations. */
    static List<String> approvedKeys(List<String> findings) {
        return findings.stream().map(f -> f.split(" ")[0] + " " + f.split(" \\| ")[2]).sorted().toList();
    }

    static List<String> expectedApprovedKeys() {
        return ParityConfigs.all().stream().filter(c -> c.theme().equals("dark")).flatMap(c -> APPROVED_PROPERTIES.stream().map(p -> c.id() + " " + p)).sorted().toList();
    }

    static int indexOf(String key) {
        for (int i = 0; i < CASES.size(); i++) {
            if (CASES.get(i).key().equals(key)) {
                return i;
            }
        }
        throw new IllegalArgumentException(key);
    }

    static String id(int index) {
        return "s" + index;
    }

    /** The page: every case's wrapper in the rendering asked for, with the skin and theme of {@code config}. {@code scriptBase} is where the scripts come from (it ends in "/"). */
    static String page(List<String> sheets, ParityConfigs.Config config, boolean legacyRendering, String scriptBase) throws IOException {
        return page(sheets, config, legacyRendering, scriptBase, false, "");
    }

    /**
     * Every element of the component's markup marked {@code data-parity} (what the scoped legacy stylesheet's resets are keyed on), except the hidden input, which the browser styles on both
     * sides; the form and the submit button around it are marked raw.
     */
    private static String mark(String markup) {
        return java.util.regex.Pattern.compile("<((?!script|input)[a-z][a-z0-9]*)(?=[\\s>])").matcher(markup).replaceAll(m -> "<" + m.group(1) + " data-parity=\"p\"");
    }

    /** The classes of the Filter Bar's row are the PAGE's own Tailwind, not the component's: on a page with no Tailwind they do nothing, so they are taken off on both sides of that comparison. */
    private static String withoutPageUtilities(String markup) {
        return markup.replace(" class=\"" + SelectBrowser.FILTER_BAR_WRAPPER + "\"", " data-page-wrapper");
    }

    static String page(List<String> sheets, ParityConfigs.Config config, boolean legacyRendering, String scriptBase, boolean mark, String environment) throws IOException {
        StringBuilder links = new StringBuilder();
        sheets.forEach(href -> links.append("<link rel=\"stylesheet\" href=\"").append(href).append("\">"));
        if (config.skin() != null) {
            links.append("<link rel=\"stylesheet\" href=\"/css/theme-").append(config.skin()).append(".css\">");
        }
        String skin = config.skin() == null ? "" : " data-skin=\"" + config.skin() + "\"";
        StringBuilder body = new StringBuilder();
        for (int i = 0; i < CASES.size(); i++) {
            Case c = CASES.get(i);
            String markup = DatePickerBrowser.markup(legacyRendering, c.variant(), id(i));
            if (mark) {
                markup = mark(withoutPageUtilities(markup)).replace("data-parity=\"p\" data-page-wrapper", "data-parity=\"raw\"");
            }
            String raw = mark ? " data-parity=\"raw\"" : "";
            body.append("<div data-field=\"").append(id(i)).append("\" data-parity=\"raw\" style=\"height:560px;position:relative;margin-bottom:24px\">");
            body.append(c.form() ? "<form" + raw + " onsubmit=\"event.preventDefault()\" action=\"#\">" + markup + "<button" + raw + " id=\"" + id(i) + "-submit\" type=\"submit\">submit</button></form>" : markup);
            body.append("</div>");
        }
        return "<!doctype html><html data-theme=\"" + config.theme() + "\"" + skin + "><head><meta charset=\"utf-8\">" + links + "<script>" + DatePickerBrowser.CLOCK + "</script>"
                + "<style>*,*::before,*::after{transition:none !important;animation-play-state:paused !important}</style>" + (environment.isEmpty() ? "" : "<style>" + environment + "</style>") + "</head><body style=\"margin:8px;width:600px\">"
                + "<div style=\"font-family:Arial,Helvetica,sans-serif;color:rgb(15, 23, 42)\">" + OverlayBrowser.withScripts(body + "<div data-parity=\"raw\" style=\"height:900px\"></div>", scriptBase) + "</div></body></html>";
    }

    /** A browser for these pages: the harness's (or one the caller built), with the locale and time zone fixed. */
    static DevToolsSession pinned(DevToolsSession cdp) throws Exception {
        DatePickerBrowser.pin(cdp);
        OverlayBrowser.viewport(cdp, 1000, 900);
        return cdp;
    }

    /** Scrolls a case's wrapper to the middle of the viewport, takes focus and the pointer away from whatever the last case left, and lets the page settle. */
    static void prepare(DevToolsSession cdp, int index) throws Exception {
        cdp.evaluate("(function(){if(document.activeElement&&document.activeElement!==document.body)document.activeElement.blur();document.querySelector('[data-field=\"" + id(index)
                + "\"]').scrollIntoView({block:'center'});return 'ok'})()");
        DatePickerBrowser.perform(cdp, "leave");
        settle(cdp);
    }

    /** Makes the state of the case with real input. */
    static void make(DevToolsSession cdp, int index) throws Exception {
        String field = "[data-field=\"" + id(index) + "\"]";
        for (String action : CASES.get(index).actions()) {
            DatePickerBrowser.perform(cdp, action.replace("{f}", field).replace("{i}", id(index)));
        }
        settle(cdp);
    }

    /** What undoes a case: focus goes away, the pointer leaves, and a click outside closes a calendar that never took focus. */
    static void undo(DevToolsSession cdp) throws Exception {
        cdp.evaluate("(function(){if(document.activeElement&&document.activeElement!==document.body)document.activeElement.blur();document.body.click();return 'ok'})()");
        DatePickerBrowser.perform(cdp, "leave");
    }

    /**
     * A barrier, not a wait: a zero-delay timer queued after the input (so the script's own zero-delay timer, which closes the calendar when focus leaves, has run), then two animation frames,
     * so what was just made has been laid out and painted. The page has no transitions or animations to wait for.
     */
    static void settle(DevToolsSession cdp) throws Exception {
        cdp.call("Runtime.evaluate", "{\"expression\":\"new Promise(function(r){setTimeout(function(){requestAnimationFrame(function(){requestAnimationFrame(function(){r('ok')})})},0)})\",\"awaitPromise\":true,\"returnByValue\":true}");
    }

    /** The state really is the one the case asks for (the input did what it was meant to), or the suite fails: a picture of another state would be an infrastructure result, not a parity one. */
    static void verify(DevToolsSession cdp, int index) throws Exception {
        Case c = CASES.get(index);
        boolean open = c.actions().contains(OPEN);
        long titles = c.actions().stream().filter(TITLE::equals).count();
        boolean invalid = c.actions().stream().anyMatch(a -> a.contains("-submit"));
        String last = c.actions().isEmpty() ? "" : c.actions().get(c.actions().size() - 1);
        String hovered = last.startsWith("hover|") ? last.substring(6).replace("{f}", "[data-field=\"" + id(index) + "\"]").replace("{i}", id(index)) : "";
        String check = "(function(){var r=document.querySelector('[data-field=\"" + id(index) + "\"]'),t=r.querySelector('[data-date-picker-trigger]'),p=r.querySelector('[data-date-picker-panel]'),"
                + "g=r.querySelector('[data-date-picker-days]'),ti=r.querySelector('[data-date-picker-title]');var h=" + (hovered.isEmpty() ? "null" : "document.querySelector(" + DevToolsSession.quote(hovered) + ")") + ";"
                + "return [p.getClientRects().length>0,getComputedStyle(g).gridTemplateColumns.split(' ').length,ti.disabled,t.getAttribute('aria-invalid')==='true',!h||h.matches(':hover'),"
                + "document.activeElement===t].join(' ')})()";
        String[] s = cdp.evaluate(check).split(" ");
        String state = String.join(" ", s);
        if (open != Boolean.parseBoolean(s[0]) || (open && titles > 0 && !s[1].equals("3")) || (open && titles == 2 && !s[2].equals("true")) || invalid != Boolean.parseBoolean(s[3])
                || !Boolean.parseBoolean(s[4]) || (c.actions().equals(List.of("focus|{i}-trigger")) && !Boolean.parseBoolean(s[5]))) {
            throw new IllegalStateException("the real input did not make the state of " + c.key() + ": [shown columns title-disabled invalid hovered trigger-focused] = " + state
                    + " - infrastructure failure, not a result");
        }
    }

    /** The properties of the calendar that the shared property list does not hold: the grid's tracks and the value's ellipsis, as extra lines of the case (negative positions, never an element's). */
    static String extraScript(String fieldId) {
        return "(function(){var root=document.querySelector('[data-field=\"" + fieldId + "\"]');var out=[];[].slice.call(root.querySelectorAll('[data-date-picker-value],[data-date-picker-weekdays],[data-date-picker-days]'))"
                + ".forEach(function(e,k){['grid-template-columns','text-overflow'].forEach(function(p){out.push(['" + fieldId + ":-'+(k+1)+':'+e.tagName.toLowerCase(),p,getComputedStyle(e).getPropertyValue(p)].join('\\t'))})});return out.join('\\n')})()";
    }

    /** Navigates, then makes every case's state in turn and measures it. */
    static String measure(DevToolsSession cdp, String url) throws Exception {
        return measure(cdp, url, java.util.stream.IntStream.range(0, CASES.size()).boxed().toList());
    }

    /** As {@link #measure(DevToolsSession, String)}, for the given cases of the page only. */
    static String measure(DevToolsSession cdp, String url, List<Integer> cases) throws Exception {
        load(cdp, url);
        StringBuilder all = new StringBuilder();
        for (int i : cases) {
            prepare(cdp, i);
            make(cdp, i);
            verify(cdp, i);
            all.append(cdp.evaluate(OverlayBrowser.measureScript(id(i)))).append('\n');
            all.append(cdp.evaluate(extraScript(id(i)))).append('\n');
            undo(cdp);
        }
        return all.toString();
    }

    static void load(DevToolsSession cdp, String url) throws Exception {
        cdp.navigate(url);
        OverlayBrowser.ready(cdp);
        String sheets = cdp.evaluate("(function(){var ok=[].every.call(document.styleSheets,function(s){try{return s.cssRules.length>0}catch(e){return false}});return document.styleSheets.length+':'+ok})()");
        if (!sheets.endsWith(":true") || sheets.startsWith("0:")) {
            throw new IllegalStateException("every stylesheet must have loaded - infrastructure failure, not a parity result: " + sheets);
        }
    }
}
