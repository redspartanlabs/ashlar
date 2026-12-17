package dev.redspartanlabs.ashlar.showcase.cascade;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

/**
 * The states the Date Range Picker parity and pixel suites compare, and the page that holds them: one wrapper per case ({@code data-field="s0"}, {@code "s1"}, ...), each with its own range
 * (the instance name is the wrapper's, so the fieldset is {@code s3}, its start trigger {@code #s3s-trigger} and its end trigger {@code #s3e-trigger}). Every state is made with TRUSTED browser
 * input, or with the page's own {@code focus()} for a focused control, never by forcing a pseudo-class or by writing a class or an attribute. The clock is fixed and transitions are off.
 *
 * <p>Each case has a viewport width: the range lays out in a column below 40rem (640px) and in a row from it, so the widths 639, 640 and 641 pixels are measured, as are a phone and a wide desktop.
 * The page is as wide as its viewport, so the width reaches the layout the way it does on a real page. The cases made at the default width are measured in all 22 configurations; the responsive
 * ones in the four of {@link ParityConfigs#reduced()}.
 *
 * <p>There is a rest case for each variant because each changes a different part of the wrapper (legend, required mark, help, error, disabled fieldset, long labels, the Filter Bar's row), and
 * hover, focus, open-calendar and invalid cases because the pickers then sit inside that wrapper: a popup is positioned from its cell, and an error changes the height of the row the connector
 * is centered in. The Date Picker's own states (its calendar's views, its day tones) are {@link DatePickerStates}'s, and are not repeated here.
 */
final class DateRangePickerStates {

    private DateRangePickerStates() {
    }

    static final int DESKTOP = 1000;

    /** A state: the variant, the viewport width, whether it sits in a form with a submit button, and the input that makes the state. */
    record Case(String key, String variant, int width, boolean form, List<String> actions) {
        boolean responsive() {
            return width != DESKTOP;
        }
    }

    private static Case c(String key, String variant, boolean form, String... actions) {
        return new Case(key, variant, DESKTOP, form, List.of(actions));
    }

    private static Case at(int width, String variant, String... actions) {
        return new Case((actions.length == 0 ? "rest-" : "open-") + variant + "-" + width, variant, width, false, List.of(actions));
    }

    private static final String OPEN_START = "click|#{i}s-trigger";
    private static final String OPEN_END = "click|#{i}e-trigger";

    private static String day(String picker, int n) {
        return "hover|#{i}" + picker + "-panel [data-date-picker-days] > button:nth-of-type(" + n + ")";
    }

    static final List<Case> CASES = build();

    private static List<Case> build() {
        List<Case> cases = new ArrayList<>(List.of(
                c("rest-empty", "range", false),
                c("rest-selected", "rangeselected", false),
                c("rest-required", "rangerequired", true),
                c("rest-backwards", "rangebackwards", false),
                c("rest-help", "rangehelp", false),
                c("rest-sameday", "rangesameday", false),
                c("rest-disabled", "rangedisabled", false),
                c("rest-disabled-selected", "rangedisabledselected", false),
                c("rest-minmax", "rangeminmax", false),
                c("rest-minmax-selected", "rangeminmaxselected", false),
                c("rest-server-error", "rangeservererror", false),
                c("rest-error-default", "rangeerrordefault", false),
                c("rest-long", "rangelong", false),
                c("rest-filterbar", "rangefilterbar", false),
                c("hover-start", "range", false, "hover|#{i}s-trigger"),
                c("hover-end-selected", "rangeselected", false, "hover|#{i}e-trigger"),
                c("hover-disabled", "rangedisabled", false, "hover|#{i}s-trigger"),
                c("focus-start", "range", false, "focus|{i}s-trigger"),
                c("focus-end", "rangeselected", false, "focus|{i}e-trigger"),
                c("focus-end-backwards", "rangebackwards", false, "focus|{i}e-trigger"),
                c("open-start-selected", "rangeselected", false, OPEN_START),
                c("open-end-selected", "rangeselected", false, OPEN_END),
                c("open-end-empty", "range", false, OPEN_END),
                c("open-start-backwards", "rangebackwards", false, OPEN_START),
                c("open-end-minmax-selected", "rangeminmaxselected", false, OPEN_END),
                c("open-end-hover-day", "rangeselected", false, OPEN_END, day("e", 8)),
                c("open-start-hover-day", "rangeselected", false, OPEN_START, day("s", 25)),
                c("invalid-after-submit", "rangerequired", true, "click|#{i}-submit"),
                c("invalid-open-end", "rangerequired", true, "click|#{i}-submit", OPEN_END)));
        for (int width : new int[] {375, 639, 640, 641, 1280}) {
            for (String variant : new String[] {"range", "rangeselected", "rangebackwards", "rangelong", "rangerequired", "rangefilterbar"}) {
                cases.add(at(width, variant));
            }
        }
        for (int width : new int[] {375, 639, 641}) {
            cases.add(at(width, "rangeselected", OPEN_END));
        }
        return List.copyOf(cases);
    }

    static String id(int index) {
        return "s" + index;
    }

    static int indexOf(String key) {
        for (int i = 0; i < CASES.size(); i++) {
            if (CASES.get(i).key().equals(key)) {
                return i;
            }
        }
        throw new IllegalArgumentException(key);
    }

    /** The cases measured in a configuration: all of them in the 22 configurations for the desktop width, the responsive ones in the reduced four only. */
    static List<Integer> casesFor(ParityConfigs.Config config) {
        boolean reduced = ParityConfigs.reduced().stream().anyMatch(r -> r.id().equals(config.id()));
        return IntStream.range(0, CASES.size()).filter(i -> !CASES.get(i).responsive() || reduced).boxed().toList();
    }

    /**
     * Every element of the markup marked {@code data-parity} (what the scoped legacy stylesheet's resets are keyed on), except the hidden inputs and the script tags; the form and the submit
     * button around it are marked raw.
     */
    private static String mark(String markup) {
        return java.util.regex.Pattern.compile("<((?!script|input)[a-z][a-z0-9]*)(?=[\\s>])").matcher(markup).replaceAll(m -> "<" + m.group(1) + " data-parity=\"p\"");
    }

    /** The classes of the Filter Bar's row are the PAGE's own Tailwind, not the component's: on a page with no Tailwind they do nothing, so they are taken off on both sides of that comparison. */
    private static String withoutPageUtilities(String markup) {
        return markup.replace(" class=\"" + SelectBrowser.FILTER_BAR_WRAPPER + "\"", " data-page-wrapper");
    }

    static String page(List<String> sheets, ParityConfigs.Config config, boolean legacyRendering, String scriptBase) throws IOException {
        return page(sheets, config, legacyRendering, scriptBase, false, "");
    }

    /** The page: every case of {@link #casesFor} in the rendering asked for, with the skin and theme of {@code config}. {@code scriptBase} is where the scripts come from (it ends in "/"). */
    static String page(List<String> sheets, ParityConfigs.Config config, boolean legacyRendering, String scriptBase, boolean mark, String environment) throws IOException {
        StringBuilder links = new StringBuilder();
        sheets.forEach(href -> links.append("<link rel=\"stylesheet\" href=\"").append(href).append("\">"));
        if (config.skin() != null) {
            links.append("<link rel=\"stylesheet\" href=\"/css/theme-").append(config.skin()).append(".css\">");
        }
        String skin = config.skin() == null ? "" : " data-skin=\"" + config.skin() + "\"";
        StringBuilder body = new StringBuilder();
        for (int i : casesFor(config)) {
            Case c = CASES.get(i);
            String markup = DateRangePickerBrowser.markup(legacyRendering, c.variant(), id(i));
            if (mark) {
                markup = mark(withoutPageUtilities(markup)).replace("data-parity=\"p\" data-page-wrapper", "data-parity=\"raw\"");
            }
            String raw = mark ? " data-parity=\"raw\"" : "";
            body.append("<div data-field=\"").append(id(i)).append("\" data-parity=\"raw\" style=\"height:560px;position:relative;margin-bottom:24px\">");
            body.append(c.form() ? "<form" + raw + " onsubmit=\"event.preventDefault()\" action=\"#\">" + markup + "<button" + raw + " id=\"" + id(i) + "-submit\" type=\"submit\">submit</button></form>" : markup);
            body.append("</div>");
        }
        return "<!doctype html><html data-theme=\"" + config.theme() + "\"" + skin + "><head><meta charset=\"utf-8\">" + links + "<script>" + DatePickerBrowser.CLOCK + "</script>"
                + "<style>*,*::before,*::after{transition:none !important;animation-play-state:paused !important}</style>" + (environment.isEmpty() ? "" : "<style>" + environment + "</style>")
                + "</head><body style=\"margin:8px\"><div style=\"font-family:Arial,Helvetica,sans-serif;color:rgb(15, 23, 42)\">"
                + OverlayBrowser.withScripts(body + "<div data-parity=\"raw\" style=\"height:900px\"></div>", scriptBase) + "</div></body></html>";
    }

    /** A browser for these pages: the harness's (or one the caller built), with the locale and time zone fixed. */
    static DevToolsSession pinned(DevToolsSession cdp) throws Exception {
        DatePickerBrowser.pin(cdp);
        OverlayBrowser.viewport(cdp, DESKTOP, 900);
        return cdp;
    }

    /** Scrolls a case's wrapper to the middle of the viewport, sets the case's width, takes focus and the pointer away from whatever the last case left, and lets the page settle. */
    static void prepare(DevToolsSession cdp, int index) throws Exception {
        OverlayBrowser.viewport(cdp, CASES.get(index).width(), 900);
        cdp.evaluate("(function(){if(document.activeElement&&document.activeElement!==document.body)document.activeElement.blur();document.querySelector('[data-field=\"" + id(index)
                + "\"]').scrollIntoView({block:'center'});return 'ok'})()");
        DatePickerBrowser.perform(cdp, "leave");
        DatePickerStates.settle(cdp);
    }

    /** Makes the state of the case with real input. */
    static void make(DevToolsSession cdp, int index) throws Exception {
        String field = "[data-field=\"" + id(index) + "\"]";
        for (String action : CASES.get(index).actions()) {
            DatePickerBrowser.perform(cdp, action.replace("{f}", field).replace("{i}", id(index)));
        }
        DatePickerStates.settle(cdp);
    }

    /** What undoes a case: focus goes away, the pointer leaves, and a click outside closes a calendar that never took focus. */
    static void undo(DevToolsSession cdp) throws Exception {
        DatePickerStates.undo(cdp);
    }

    /** The state really is the one the case asks for, or the suite fails: a picture of another state would be an infrastructure result, not a parity one. */
    static void verify(DevToolsSession cdp, int index) throws Exception {
        Case c = CASES.get(index);
        boolean open = c.actions().stream().anyMatch(a -> a.startsWith("click|#{i}s-trigger") || a.startsWith("click|#{i}e-trigger"));
        boolean invalid = c.actions().stream().anyMatch(a -> a.contains("-submit"));
        String last = c.actions().isEmpty() ? "" : c.actions().get(c.actions().size() - 1);
        String hovered = last.startsWith("hover|") ? last.substring(6).replace("{i}", id(index)) : "";
        String check = "(function(){var r=document.querySelector('[data-field=\"" + id(index) + "\"]'),f=r.querySelector('[data-date-range-picker]'),p=[].slice.call(r.querySelectorAll('[data-date-picker-panel]')),"
                + "t=[].slice.call(r.querySelectorAll('[data-date-picker-trigger]'));var h=" + (hovered.isEmpty() ? "null" : "document.querySelector(" + DevToolsSession.quote(hovered) + ")") + ";"
                + "return [p.filter(function(x){return x.getClientRects().length>0}).length,t.filter(function(x){return x.getAttribute('aria-invalid')==='true'}).length,!h||h.matches(':hover'),"
                + "window.innerWidth,getComputedStyle(f.querySelector('[data-date-range-start]').parentNode).flexDirection].join(' ')})()";
        String[] s = cdp.evaluate(check).split(" ");
        String state = String.join(" ", s);
        String direction = c.width() >= 640 ? "row" : "column";
        if ((open ? 1 : 0) != Integer.parseInt(s[0]) || invalid != Integer.parseInt(s[1]) > 0 || !Boolean.parseBoolean(s[2]) || Integer.parseInt(s[3]) != c.width() || !s[4].equals(direction)) {
            throw new IllegalStateException("the real input did not make the state of " + c.key() + ": [calendars-shown invalid-triggers hovered viewport-width row-direction] = " + state
                    + " - infrastructure failure, not a result");
        }
    }

    /** The grid's tracks and the value's ellipsis of the two pickers, as extra lines of the case. */
    static String extraScript(String fieldId) {
        return DatePickerStates.extraScript(fieldId);
    }

    /** Navigates, then makes every case's state in turn and measures it (the cases of {@link #casesFor}). */
    static String measure(DevToolsSession cdp, String url, ParityConfigs.Config config) throws Exception {
        return measure(cdp, url, casesFor(config));
    }

    /** As {@link #measure(DevToolsSession, String, ParityConfigs.Config)}, for the given cases of the page only. */
    static String measure(DevToolsSession cdp, String url, List<Integer> cases) throws Exception {
        DatePickerStates.load(cdp, url);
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
}
