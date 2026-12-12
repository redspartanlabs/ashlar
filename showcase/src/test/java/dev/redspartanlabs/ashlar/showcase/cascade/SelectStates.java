package dev.redspartanlabs.ashlar.showcase.cascade;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * The states the Select parity and pixel suites compare, and the page that holds them: one wrapper per case ({@code data-field="s0"}, {@code "s1"}, ...), each with its own instance of one
 * variant (the instance name is the wrapper's), so one page per configuration and rendering holds every case. Every state is made with TRUSTED browser input (a real click, a real pointer move,
 * real keys), or with the page's own {@code focus()} for a focused control, never by forcing a pseudo-class or by writing a class or an attribute, so what is measured and painted is what a
 * person gets. The page switches transitions off, so a state is measured at rest; the script's own timers still run (the menu is hidden when its close has "finished", which is why a measured
 * state is never a closing menu).
 *
 * <p>An action's {@code {f}} is the case's wrapper selector ({@code [data-field="s3"]}) and {@code {i}} its instance name.
 */
final class SelectStates {

    private SelectStates() {
    }

    /** A state: the variant, whether it sits in a form with a submit button, and the input that makes the state. */
    record Case(String key, String variant, boolean form, List<String> actions) {
    }

    private static Case c(String key, String variant, boolean form, String... actions) {
        return new Case(key, variant, form, List.of(actions));
    }

    static final String TRIGGER = "#{i}-trigger";
    private static final String OPTION3 = "{f} [data-select-option]:nth-of-type(3)";
    private static final String OPTION5 = "{f} [data-select-option]:nth-of-type(5)";
    private static final String CLEAR = "{f} [data-select-clear]";

    static final List<Case> CASES = List.of(
            c("rest-basic", "basic", false),
            c("rest-selected", "selected", false),
            c("rest-long-selected", "longselected", false),
            c("rest-placeholder", "placeholder", false),
            c("rest-disabled", "disabled", false),
            c("rest-disabled-empty", "disabledempty", false),
            c("rest-required", "required", true),
            c("rest-scroll", "scroll", false),
            c("rest-clearable-empty", "clearable", false),
            c("rest-clearable-selected", "clearableselected", false),
            c("rest-clearable-disabled", "clearabledisabled", false),
            c("rest-nav", "nav", false),
            c("rest-filterbar", "filterbar", false),
            c("rest-filterbar-selected", "filterbarselected", false),
            c("hover-trigger", "basic", false, "hover|" + TRIGGER),
            c("hover-selected", "selected", false, "hover|" + TRIGGER),
            c("hover-disabled", "disabled", false, "hover|" + TRIGGER),
            c("hover-clear", "clearableselected", false, "hover|" + CLEAR),
            c("focus-trigger", "basic", false, "focus|{i}-trigger"),
            c("focus-clear", "clearableselected", false, "focus|{i}-trigger", "key|Tab"),
            c("open-basic", "basic", false, "click|" + TRIGGER),
            c("open-hover-option", "basic", false, "click|" + TRIGGER, "hover|" + OPTION3),
            c("open-hover-disabled-option", "basic", false, "click|" + TRIGGER, "hover|{f} [data-select-option][aria-disabled=true]"),
            // The pointer rests on an option and the keyboard moves the highlight on: the option under the pointer is hovered but not active, the one state in which the hover
            // background itself (and not the active one that every mouseenter sets) is what shows.
            c("open-hover-option-then-key", "basic", false, "click|" + TRIGGER, "hover|" + OPTION3, "key|ArrowDown"),
            c("open-selected", "selected", false, "click|" + TRIGGER),
            c("open-selected-hover-other", "selected", false, "click|" + TRIGGER, "hover|" + OPTION5),
            c("open-long-selected", "longselected", false, "click|" + TRIGGER),
            c("open-scroll-last", "scroll", false, "click|" + TRIGGER, "key|ArrowUp"),
            c("open-clearable-selected", "clearableselected", false, "click|" + TRIGGER),
            c("open-nav", "nav", false, "click|" + TRIGGER),
            c("open-nav-last", "nav", false, "click|" + TRIGGER, "key|End"),
            c("open-filterbar", "filterbar", false, "click|" + TRIGGER),
            c("invalid-after-submit", "required", true, "click|#{i}-submit"),
            c("invalid-hover", "required", true, "click|#{i}-submit", "hover|" + TRIGGER),
            c("invalid-focus", "required", true, "click|#{i}-submit", "focus|{i}-trigger"),
            c("invalid-open", "required", true, "click|#{i}-submit", "click|" + TRIGGER),
            c("invalid-custom-message", "requiredcustom", true, "click|#{i}-submit"));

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
     * Every element of the component's markup marked {@code data-parity} (what the scoped legacy stylesheet's resets are keyed on); the form and the submit button around it are marked raw,
     * and so are the hidden select and its options: they are clipped to a pixel and invisible, and the Tailwind-free suite compares them as the browser's own, unreset form control on both sides.
     */
    private static String mark(String markup) {
        return java.util.regex.Pattern.compile("<((?!script)[a-z][a-z0-9]*)(?=[\\s>])").matcher(markup)
                .replaceAll(m -> "<" + m.group(1) + (m.group(1).equals("select") || m.group(1).equals("option") ? " data-parity=\"raw\"" : " data-parity=\"p\""));
    }

    /**
     * The classes of the wrappers the navbar and the Filter Bar put around a Select are the PAGE's own Tailwind (arbitrary-variant utilities), not the component's: on a page with no Tailwind
     * they do nothing, and the scoped legacy stylesheet compiles every class of the frozen markup, so they are taken off on both sides of the Tailwind-free comparison (the wrapper element stays,
     * marked raw).
     */
    private static String withoutPageUtilities(String markup) {
        return markup.replace(" class=\"" + SelectBrowser.NAV_WRAPPER + "\"", " data-page-wrapper").replace(" class=\"" + SelectBrowser.FILTER_BAR_WRAPPER + "\"", " data-page-wrapper");
    }

    /**
     * As {@link #page(List, ParityConfigs.Config, boolean, String)}, with {@code mark} the component's elements marked for the Tailwind-free suite and {@code environment} the showcase's page
     * environment (a stylesheet's text, inserted into the head) so both bare pages inherit the same things from the page.
     */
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
            String markup = SelectBrowser.markup(legacyRendering, c.variant(), id(i));
            if (mark) {
                // The page's wrapper is the page's own element: raw, unstyled on both sides, like the form and the submit button around a case.
                markup = mark(withoutPageUtilities(markup)).replace("data-parity=\"p\" data-page-wrapper", "data-parity=\"raw\"");
            }
            String raw = mark ? " data-parity=\"raw\"" : "";
            body.append("<div data-field=\"").append(id(i)).append("\" data-parity=\"raw\" style=\"height:400px;position:relative;margin-bottom:24px\">");
            body.append(c.form() ? "<form" + raw + " onsubmit=\"event.preventDefault()\" action=\"#\">" + markup + "<button" + raw + " id=\"" + id(i) + "-submit\" type=\"submit\">submit</button></form>" : markup);
            body.append("</div>");
        }
        return "<!doctype html><html data-theme=\"" + config.theme() + "\"" + skin + "><head><meta charset=\"utf-8\">" + links
                + "<style>*,*::before,*::after{transition:none !important;animation-play-state:paused !important}</style>" + (environment.isEmpty() ? "" : "<style>" + environment + "</style>") + "</head><body style=\"margin:8px;width:600px\">"
                + "<div style=\"font-family:Arial,Helvetica,sans-serif;color:rgb(15, 23, 42)\">" + OverlayBrowser.withScripts(body + "<div data-parity=\"raw\" style=\"height:900px\"></div>", scriptBase) + "</div></body></html>";
    }

    /** Scrolls a case's wrapper to the middle of the viewport, takes focus and the pointer away from whatever the last case left, and lets the page settle. */
    static void prepare(DevToolsSession cdp, int index) throws Exception {
        cdp.evaluate("(function(){if(document.activeElement&&document.activeElement!==document.body)document.activeElement.blur();document.querySelector('[data-field=\"" + id(index)
                + "\"]').scrollIntoView({block:'center'});return 'ok'})()");
        SelectBrowser.perform(cdp, "leave");
        settle(cdp);
    }

    /** Makes the state of the case with real input. */
    static void make(DevToolsSession cdp, int index) throws Exception {
        String field = "[data-field=\"" + id(index) + "\"]";
        for (String action : CASES.get(index).actions()) {
            SelectBrowser.perform(cdp, action.replace("{f}", field).replace("{i}", id(index)));
        }
        settle(cdp);
    }

    /** What undoes a case: focus goes away (the menu closes), and the pointer leaves. */
    static void undo(DevToolsSession cdp) throws Exception {
        cdp.evaluate("(function(){if(document.activeElement&&document.activeElement!==document.body)document.activeElement.blur();return 'ok'})()");
        SelectBrowser.perform(cdp, "leave");
    }

    /** Two animation frames and a short wait, so what was just made has been laid out and painted, and the script's timers (the focusout and the close) have run. */
    static void settle(DevToolsSession cdp) throws Exception {
        Thread.sleep(120);
        cdp.call("Runtime.evaluate", "{\"expression\":\"new Promise(function(r){requestAnimationFrame(function(){requestAnimationFrame(function(){r('ok')})})})\",\"awaitPromise\":true,\"returnByValue\":true}");
    }

    /** The state really is the one the case asks for (the input did what it was meant to), or the suite fails: a picture of another state would be an infrastructure result, not a parity one. */
    static void verify(DevToolsSession cdp, int index) throws Exception {
        Case c = CASES.get(index);
        String f = "[data-field=\"" + id(index) + "\"]";
        boolean open = c.actions().contains("click|" + TRIGGER);
        boolean hoverTrigger = c.actions().stream().anyMatch(a -> a.equals("hover|" + TRIGGER));
        boolean hoverClear = c.actions().stream().anyMatch(a -> a.equals("hover|" + CLEAR));
        boolean focusTrigger = c.actions().contains("focus|{i}-trigger") && c.actions().size() == 1;
        boolean focusClear = c.actions().contains("key|Tab");
        String check = "(function(){var r=document.querySelector('" + f + "'),t=r.querySelector('[data-select-trigger]'),m=r.querySelector('[data-select-menu]'),cl=r.querySelector('[data-select-clear]');"
                + "return JSON.stringify({open:m.getClientRects().length>0,expanded:t.getAttribute('aria-expanded'),hover:t.matches(':hover'),clearHover:!!cl&&cl.matches(':hover'),"
                + "focus:document.activeElement===t,clearFocus:!!cl&&document.activeElement===cl,invalid:t.getAttribute('aria-invalid')})})()";
        String state = cdp.evaluate(check);
        boolean menuShown = state.contains("\"open\":true");
        if (open != menuShown) {
            throw new IllegalStateException("the real input did not make the state of " + c.key() + ": " + state + " - infrastructure failure, not a result");
        }
        if (hoverTrigger && !state.contains("\"hover\":true")) {
            throw new IllegalStateException("the pointer is not on the trigger in " + c.key() + ": " + state);
        }
        if (hoverClear && !state.contains("\"clearHover\":true")) {
            throw new IllegalStateException("the pointer is not on the clear button in " + c.key() + ": " + state);
        }
        if (focusTrigger && !state.contains("\"focus\":true")) {
            throw new IllegalStateException("the trigger is not focused in " + c.key() + ": " + state);
        }
        if (focusClear && !state.contains("\"clearFocus\":true")) {
            throw new IllegalStateException("the clear button is not focused in " + c.key() + ": " + state);
        }
        if (c.actions().stream().anyMatch(a -> a.contains("submit")) && !state.contains("\"invalid\":\"true\"")) {
            throw new IllegalStateException("the submit did not make the field invalid in " + c.key() + ": " + state);
        }
    }

    /** All the ids of the cases, in order (for a failure message). */
    static List<String> keys() {
        List<String> keys = new ArrayList<>();
        CASES.forEach(c -> keys.add(c.key()));
        return keys;
    }
}
