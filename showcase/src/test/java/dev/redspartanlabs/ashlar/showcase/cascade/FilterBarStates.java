package dev.redspartanlabs.ashlar.showcase.cascade;

import java.io.IOException;
import java.util.List;
import java.util.function.IntFunction;

/**
 * The twelve states the Filter Bar parity, pixel and Tailwind-free suites compare, and the page that holds them: one wrapper per state ({@code data-field="s0"} ...). The states are chosen for
 * what the FILTER BAR does (its group box, the hidden legend, the wrapping row, the margin it takes from direct children and the width it gives all of them but a {@code <button>}); the controls'
 * own states belong to their own suites.
 *
 * <p>A state is made with TRUSTED browser input (Tab for keyboard focus, a click to open a calendar), never by forcing a pseudo-class or writing a class. The clock is fixed and transitions are
 * off. The viewport width is the page's: the Filter Bar's one boundary is 40rem.
 */
final class FilterBarStates {

    private FilterBarStates() {
    }

    static final int HEIGHT = 900;

    /** The widths every state is measured at in the four configurations of {@link ParityConfigs#reduced()}. */
    static final List<Integer> WIDTHS = List.of(375, 639, 640, 1280);

    /** The states measured again in the other eighteen configurations, at {@link #SWEEP_WIDTHS}. */
    static final List<String> SWEPT = List.of("full-row", "fields-choice");
    static final List<Integer> SWEEP_WIDTHS = List.of(375, 1280);

    /** A state: its wrapper's extra style, the bars inside it (given the state's index, each a label and a content), and the input that makes it ({@code {f}} is the wrapper). */
    record Case(String key, String style, IntFunction<List<Bar>> bars, List<String> actions) {
    }

    record Bar(String label, String content) {
    }

    private static Case c(String key, String style, IntFunction<List<Bar>> bars, String... actions) {
        return new Case(key, style, bars, List.of(actions));
    }

    private static List<Bar> one(String... controls) {
        return List.of(new Bar("Quick filters", String.join("\n", controls)));
    }

    private static final String TAB_FROM_LAST_SELECT = "js|var t=document.querySelectorAll('{f} [data-select-trigger]');t[t.length-1].focus()";

    static final List<Case> CASES = List.of(
            c("quick", "", i -> one(FilterBarBrowser.search("q" + i), FilterBarBrowser.apply())),
            c("full-row", "", i -> one(FilterBarBrowser.search("q" + i), FilterBarBrowser.select("st" + i, "Status"), FilterBarBrowser.select("ty" + i, "Type"),
                    FilterBarBrowser.date("d" + i, "Created after"), FilterBarBrowser.apply(), FilterBarBrowser.clear())),
            c("fields-text", "", i -> one(FilterBarBrowser.text("o" + i), FilterBarBrowser.number("n" + i), FilterBarBrowser.textarea("nt" + i), FilterBarBrowser.fileUpload("u" + i),
                    FilterBarBrowser.formField("ff" + i))),
            c("fields-choice", "", i -> one(FilterBarBrowser.checkbox("ar" + i), FilterBarBrowser.toggle("mi" + i), FilterBarBrowser.radios("k" + i), FilterBarBrowser.combobox("rg" + i),
                    FilterBarBrowser.dropdown(), FilterBarBrowser.dateRange("p" + i))),
            c("actions-foreign", "", i -> one(FilterBarBrowser.search("q" + i), FilterBarBrowser.button("Apply everything", "Primary", "submit", true), FilterBarBrowser.anchorButton(),
                    "<div>A consumer element</div>", "<div style=\"width:300px\">Its own inline width</div>")),
            c("help-error", "", i -> one(FilterBarBrowser.text("o" + i, "helpText", "Full name."), FilterBarBrowser.search("q" + i, "error", true, "errorMessage", "Too short."),
                    FilterBarBrowser.select("st" + i, "Status"), FilterBarBrowser.apply())),
            c("narrow-frame", "max-width:360px", i -> one(FilterBarBrowser.search("q" + i), FilterBarBrowser.select("st" + i, "Status"), FilterBarBrowser.date("d" + i, "Created after"),
                    FilterBarBrowser.button("Apply", "Primary", "submit", true))),
            c("overflow", "width:200px", i -> one("<div style=\"width:300px\">A consumer element wider than the bar</div>", FilterBarBrowser.apply())),
            c("empty", "", i -> one()),
            c("two-bars", "", i -> List.of(new Bar("Quick filters", FilterBarBrowser.search("q" + i) + "\n" + FilterBarBrowser.apply()),
                    new Bar("Date filters", FilterBarBrowser.date("d" + i, "Created after") + "\n" + FilterBarBrowser.apply()))),
            c("focus", "max-width:640px", i -> one(FilterBarBrowser.search("q" + i), FilterBarBrowser.select("st" + i, "Status"), FilterBarBrowser.select("ty" + i, "Type"),
                    FilterBarBrowser.date("d" + i, "Created after"), FilterBarBrowser.apply()), TAB_FROM_LAST_SELECT, "key|Tab"),
            c("open-popup", "max-width:640px;min-height:520px", i -> one(FilterBarBrowser.date("d" + i, "Created after"), FilterBarBrowser.search("q" + i), FilterBarBrowser.select("st" + i, "Status"),
                    FilterBarBrowser.select("ty" + i, "Type"), FilterBarBrowser.apply()), "click|{f} [data-date-picker-trigger]"));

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

    static List<Integer> all() {
        return java.util.stream.IntStream.range(0, CASES.size()).boxed().toList();
    }

    static List<Integer> swept() {
        return SWEPT.stream().map(FilterBarStates::indexOf).toList();
    }

    static boolean reduced(ParityConfigs.Config config) {
        return ParityConfigs.reduced().stream().anyMatch(r -> r.id().equals(config.id()));
    }

    /** The wrapper's three elements are what the scoped legacy stylesheet's resets are keyed on; the controls are not marked. */
    private static String mark(String markup) {
        return markup.replaceFirst("<fieldset ", "<fieldset data-parity=\"p\" ").replaceFirst("<legend ", "<legend data-parity=\"p\" ")
                .replaceFirst("(</legend>\\s*<div)", "$1 data-parity=\"p\"");
    }

    /** The page of the given states in the rendering asked for. {@code scriptBase} is where the scripts come from (it ends in "/"), the same for both renderings. */
    static String page(List<String> sheets, ParityConfigs.Config config, boolean legacyRendering, String scriptBase, List<Integer> states, boolean mark, String environment, String extraCss)
            throws IOException {
        StringBuilder links = new StringBuilder();
        sheets.forEach(href -> links.append("<link rel=\"stylesheet\" href=\"").append(href).append("\">"));
        if (config.skin() != null) {
            links.append("<link rel=\"stylesheet\" href=\"/css/theme-").append(config.skin()).append(".css\">");
        }
        String skin = config.skin() == null ? "" : " data-skin=\"" + config.skin() + "\"";
        StringBuilder body = new StringBuilder();
        for (int i : states) {
            Case c = CASES.get(i);
            body.append("<div data-field=\"").append(id(i)).append("\" data-parity=\"raw\" style=\"position:relative;margin-bottom:24px;").append(c.style()).append("\">");
            for (Bar bar : c.bars().apply(i)) {
                String markup = FilterBarBrowser.markup(legacyRendering, bar.label(), bar.content());
                body.append(mark && legacyRendering ? mark(markup) : markup);
            }
            body.append("</div>");
        }
        return "<!doctype html><html data-theme=\"" + config.theme() + "\"" + skin + "><head><meta charset=\"utf-8\">" + links + "<script>" + DatePickerBrowser.CLOCK + "</script>"
                + "<style>*,*::before,*::after{transition:none !important;animation-play-state:paused !important}</style>" + (environment.isEmpty() ? "" : "<style>" + environment + "</style>")
                + (extraCss.isEmpty() ? "" : "<style>" + extraCss + "</style>") + "</head><body style=\"margin:8px\"><div style=\"font-family:Arial,Helvetica,sans-serif;color:rgb(15, 23, 42)\">"
                + OverlayBrowser.withScripts(body + "<div data-parity=\"raw\" style=\"height:900px\"></div>", scriptBase) + "</div></body></html>";
    }

    static DevToolsSession pinned(DevToolsSession cdp) throws Exception {
        DatePickerBrowser.pin(cdp);
        return cdp;
    }

    static void load(DevToolsSession cdp, String url, int width) throws Exception {
        OverlayBrowser.viewport(cdp, width, HEIGHT);
        DatePickerStates.load(cdp, url);
    }

    static void prepare(DevToolsSession cdp, int index) throws Exception {
        cdp.evaluate("(function(){if(document.activeElement&&document.activeElement!==document.body)document.activeElement.blur();document.querySelector('[data-field=\"" + id(index)
                + "\"]').scrollIntoView({block:'center'});return 'ok'})()");
        DatePickerBrowser.perform(cdp, "leave");
        DatePickerStates.settle(cdp);
    }

    static void make(DevToolsSession cdp, int index) throws Exception {
        for (String action : CASES.get(index).actions()) {
            DatePickerBrowser.perform(cdp, action.replace("{f}", "[data-field=\"" + id(index) + "\"]"));
        }
        DatePickerStates.settle(cdp);
    }

    static void undo(DevToolsSession cdp) throws Exception {
        DatePickerStates.undo(cdp);
    }

    /** The state really is the one the case asks for, the viewport is the width asked for, and the whole state fits in it (so its picture is complete). */
    static void verify(DevToolsSession cdp, int index, int width) throws Exception {
        Case c = CASES.get(index);
        String s = cdp.evaluate("(function(){var r=document.querySelector('[data-field=\"" + id(index) + "\"]'),a=document.activeElement,b=r.getBoundingClientRect();"
                + "var p=[].filter.call(r.querySelectorAll('[data-date-picker-panel]'),function(x){return x.getClientRects().length>0}).length;"
                + "var f=r.contains(a)&&a.matches(':focus-visible')&&a.matches('[data-date-picker-trigger]');"
                + "return [p,f,window.innerWidth,b.top>=0&&b.bottom<=window.innerHeight].join(' ')})()");
        String expected = (c.key().equals("open-popup") ? 1 : 0) + " " + c.key().equals("focus") + " " + width + " true";
        if (!expected.equals(s)) {
            throw new IllegalStateException("the state of " + c.key() + " at " + width + " was not made: [calendars-shown keyboard-focus-on-date viewport-width fits] expected " + expected
                    + ", was " + s + " - infrastructure failure, not a result");
        }
    }

    /** What the shared measurement does not read about the hidden legend: how it is clipped. One line per bar, in the measurement's own format. */
    private static String legends(DevToolsSession cdp, int index) throws Exception {
        return cdp.evaluate("(function(){return [].map.call(document.querySelectorAll('[data-field=\"" + id(index) + "\"] fieldset:not([data-date-range-picker]):not(.ash-radio-group) > legend'),function(l,n){"
                + "var s=getComputedStyle(l);return '" + id(index) + ":legend'+n+':legend\\t@clip\\t'+s.clip+' '+s.clipPath}).join('\\n')})()");
    }

    /** Loads the page at the width and makes, measures and undoes each state in turn. */
    static String measure(DevToolsSession cdp, String url, int width, List<Integer> states) throws Exception {
        load(cdp, url, width);
        StringBuilder all = new StringBuilder();
        for (int i : states) {
            prepare(cdp, i);
            make(cdp, i);
            verify(cdp, i, width);
            all.append(cdp.evaluate(OverlayBrowser.measureScript(id(i)))).append('\n');
            all.append(legends(cdp, i)).append('\n');
            undo(cdp);
        }
        return all.toString();
    }

    /** The lines of a state's slice that are (or are not) the legend's clipping. */
    static String clipLines(String slice, boolean clip) {
        return slice.lines().filter(l -> !l.isEmpty() && l.contains("\t@clip\t") == clip).collect(java.util.stream.Collectors.joining("\n"));
    }
}
