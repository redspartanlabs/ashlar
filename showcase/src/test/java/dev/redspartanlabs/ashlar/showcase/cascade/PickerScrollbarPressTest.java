package dev.redspartanlabs.ashlar.showcase.cascade;

import dev.redspartanlabs.ashlar.select.SelectOption;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A press on the scroll bar of a Select's or a Combobox's listbox, in a real browser with classic scroll bars and trusted input, on a plain page and inside a Modal, a Drawer, a Popover
 * in a Modal and the upper of two stacked Modals.
 *
 * <p>The defect this guards: on a plain page the press moves no focus and the listbox stays open; inside an overlay the browser's default action for the same {@code mousedown}
 * focuses the overlay's {@code tabindex="-1"} dialog, outside the component, and the component's {@code focusout} handler read that as the focus leaving and closed the listbox
 * under the pointer (a Combobox also reverted its text, which fires a {@code change}). The press produces no {@code click}, so the outside-click listener never saw it. The fix
 * cancels the browser's focus change for a press on the listbox's own scroll bar, and for nothing else, so focus stays on the trigger or input and the keyboard keeps working.
 *
 * <p>What it requires, in every context: after the press the listbox is open, focus is on the trigger or input, nothing was committed, no {@code change} fired, no overlay closed, and
 * the scroll bar still scrolls (by a press on its track and by dragging its thumb) and the keys still reach the control (an arrow moves the highlight, one Escape closes only the listbox). A Combobox keeps its typed text, its filtering and its caret. Every other press
 * keeps doing what it did (the padding, plain text outside, an option); a focus move after the press still closes the listbox; a
 * right-to-left page, whose scroll bar is on the left, is handled the same.
 *
 * <p>NEGATIVE CONTROLS: deliberately broken variants of the real scripts, each with one exact text replacement (applied once, or the suite fails), must fail the checks that target
 * their fault, and the unbroken scripts, served the same way, must pass the same checks.
 */
class PickerScrollbarPressTest {

    static final List<String> COMPONENTS = List.of("select", "combobox");
    static final List<String> CONTEXTS = List.of("page", "modal", "drawer", "popmodal", "stacked");

    private static final List<SelectOption> OPTIONS = new ArrayList<>();

    static {
        for (int i = 1; i <= 12; i++) {
            OPTIONS.add(SelectOption.of("o" + i, "Option " + i));
        }
    }

    record Mutant(String id, String what, String script, String find, String replace, List<String> componentsAffected, String scenario) {
    }

    static final List<Mutant> MUTANTS = List.of(
            new Mutant("P1", "the press on the scroll bar is not cancelled, so the browser moves focus to the dialog (select.js)", "select.js",
                    "            event.preventDefault();\n        }\n    });\n\n    root.addEventListener(\"focusout\"", "            void event;\n        }\n    });\n\n    root.addEventListener(\"focusout\"", List.of("select"), "scrollbar press"),
            new Mutant("P2", "the press on the scroll bar is not cancelled, so the browser moves focus to the dialog (combobox.js)", "combobox.js",
                    "            event.preventDefault();\n        }\n    });\n\n    root.addEventListener(\"focusout\"", "            void event;\n        }\n    });\n\n    root.addEventListener(\"focusout\"", List.of("combobox"), "scrollbar press"),
            new Mutant("P3", "the padding counts as the scroll bar, so a press on it no longer closes the listbox (select.js)", "select.js",
                    "    return inPadding && !inContent;", "    return inPadding;", List.of("select"), "other presses"),
            new Mutant("P4", "the padding counts as the scroll bar, so a press on it no longer closes the listbox (combobox.js)", "combobox.js",
                    "    return inPadding && !inContent;", "    return inPadding;", List.of("combobox"), "other presses"),
            new Mutant("P5", "a scroll bar on the left (right-to-left) is not recognized (select.js)", "select.js",
                    "    const left = scroller.clientLeft - parseFloat(style.borderLeftWidth);", "    const left = 0;", List.of("select"), "scrollbar press"),
            new Mutant("P6", "a scroll bar on the left (right-to-left) is not recognized (combobox.js)", "combobox.js",
                    "    const left = scroller.clientLeft - parseFloat(style.borderLeftWidth);", "    const left = 0;", List.of("combobox"), "scrollbar press"));

    // ------------------------------------------------------------------ the page

    static final String SCRIPT = """
            window.__changes = 0;
            document.addEventListener('change', function () { window.__changes++; }, true);
            function describe(e) {
              if (!e || e === document.body) { return 'body'; }
              if (e.matches('[data-modal-dialog],[data-drawer-panel]')) { return 'panel:' + e.closest('[data-modal],[data-drawer]').id; }
              if (e.id) { return e.id; }
              return e.tagName.toLowerCase();
            }
            window.__snap = function () {
              var c = window.__cfg, root = document.querySelector(c.root), trig = root.querySelector(c.trig), list = root.querySelector(c.list), value = root.querySelector(c.value);
              var p = [];
              p.push('expanded=' + trig.getAttribute('aria-expanded'));
              p.push('list=' + (list.hidden || list.classList.contains('hidden') ? 'hidden' : 'shown'));
              c.overlays.forEach(function (id) {
                var panel = document.getElementById(id).querySelector('[data-modal-dialog],[data-drawer-panel]');
                p.push(id + '=' + (panel.getClientRects().length > 0 ? 'shown' : 'hidden'));
              });
              if (c.pop) { p.push('popover=' + (document.getElementById('pop-t').getAttribute('aria-expanded') === 'true' ? 'open' : 'closed')); }
              p.push('active=' + describe(document.activeElement));
              p.push('activedescendant=' + (trig.getAttribute('aria-activedescendant') || '-'));
              p.push('value=' + (value.value || '-'));
              p.push('changes=' + window.__changes);
              if (trig.tagName === 'INPUT') { p.push('text=' + trig.value); p.push('caret=' + trig.selectionStart + '-' + trig.selectionEnd); }
              return p.join(';');
            };
            window.__pt = function (kind) {
              var c = window.__cfg, root = document.querySelector(c.root), trig = root.querySelector(c.trig), list = root.querySelector(c.list);
              function centre(r) { return (r.left + r.width / 2) + ',' + (r.top + r.height / 2); }
              var lr = list.getBoundingClientRect(), ls = getComputedStyle(list);
              if (kind === 'trigger') { return centre(trig.getBoundingClientRect()); }
              if (kind === 'out') { return centre(document.getElementById('out').getBoundingClientRect()); }
              if (list.getClientRects().length === 0) { return 'na:the listbox is not rendered'; }
              var bl = parseFloat(ls.borderLeftWidth), br = parseFloat(ls.borderRightWidth);
              switch (kind) {
                case 'option': return centre(root.querySelectorAll(c.option)[1].getBoundingClientRect());
                case 'padTop': { var pt = parseFloat(ls.paddingTop); if (pt < 2) { return 'na:no top padding'; } return (lr.left + lr.width / 2) + ',' + (lr.top + parseFloat(ls.borderTopWidth) + pt / 2); }
                case 'scrollbar': {
                  var w = list.offsetWidth - list.clientWidth - bl - br;
                  if (w < 4) { return 'na:no classic scroll bar (' + w + 'px)'; }
                  var onLeft = list.clientLeft > bl;
                  return (onLeft ? lr.left + bl + w / 2 : lr.right - br - w / 2) + ',' + (lr.top + lr.height * 0.8);
                }
                case 'thumb': {
                  var tw = list.offsetWidth - list.clientWidth - bl - br;
                  if (tw < 4) { return 'na:no classic scroll bar (' + tw + 'px)'; }
                  var tl = list.clientLeft > bl;
                  var arrow = tw, trackLen = list.clientHeight - 2 * arrow, thumbLen = Math.max(20, trackLen * list.clientHeight / list.scrollHeight);
                  return (tl ? lr.left + bl + tw / 2 : lr.right - br - tw / 2) + ',' + (lr.top + parseFloat(ls.borderTopWidth) + arrow + thumbLen / 2);
                }
                default: return 'na:unknown ' + kind;
              }
            };
            window.__scrollTop = function () { var c = window.__cfg; return String(document.querySelector(c.root).querySelector(c.list).scrollTop); };
            window.__scrollbarSide = function () {
              var c = window.__cfg, list = document.querySelector(c.root).querySelector(c.list), ls = getComputedStyle(list);
              return list.clientLeft > parseFloat(ls.borderLeftWidth) ? 'left' : 'right';
            };
            """;

    static String component(String comp) {
        return switch (comp) {
            case "select" -> OverlayBrowser.renderComponent("select.jte", OverlayBrowser.o("name", "f-sel", "label", "Pick one", "options", OPTIONS));
            default -> OverlayBrowser.renderComponent("combobox.jte", OverlayBrowser.o("name", "f-cb", "label", "Find one", "options", OPTIONS));
        };
    }

    static Map<String, String> selectors(String comp) {
        Map<String, String> m = new LinkedHashMap<>();
        boolean select = comp.equals("select");
        m.put("root", select ? "[data-select]" : "[data-combobox]");
        m.put("trig", select ? "[data-select-trigger]" : "[data-combobox-input]");
        m.put("list", select ? "[data-select-menu]" : "[data-combobox-listbox]");
        m.put("value", select ? "[data-select-input]" : "[data-combobox-value]");
        m.put("option", select ? "[data-select-option]" : "[data-combobox-option]");
        return m;
    }

    static List<String> overlays(String ctx) {
        return switch (ctx) {
            case "modal" -> List.of("mo");
            case "drawer" -> List.of("dr");
            case "popmodal" -> List.of("pm");
            case "stacked" -> List.of("lo", "up");
            default -> List.of();
        };
    }

    static String body(String comp, String ctx) {
        String region = "<div style=\"min-height:380px\"><p id=\"out\" style=\"margin:0 0 8px\">Plain text outside the component</p><button id=\"before\" type=\"button\">before</button>"
                + "<div style=\"margin:8px 0\">" + component(comp) + "</div><button id=\"after\" type=\"button\">after</button></div>";
        StringBuilder b = new StringBuilder("<button id=\"pagebtn\" type=\"button\">page button</button> ");
        switch (ctx) {
            case "page" -> b.append(region);
            case "modal" -> b.append("<button id=\"open-mo\" type=\"button\" data-modal-open=\"mo\">open</button>").append(OverlayBrowser.modal("mo", "Modal", OverlayBrowser.o(), region, null));
            case "drawer" -> b.append("<button id=\"open-dr\" type=\"button\" data-drawer-open=\"dr\">open</button>").append(OverlayBrowser.drawer("dr", "Drawer", null, region, null));
            case "popmodal" -> {
                String pop = OverlayBrowser.renderComponent("popover.jte", OverlayBrowser.o("trigger", OverlayBrowser.raw("<button id=\"pop-t\" type=\"button\">Pop</button>"),
                        "content", OverlayBrowser.raw(region), "title", "Pop"));
                b.append("<button id=\"open-pm\" type=\"button\" data-modal-open=\"pm\">open</button>")
                        .append(OverlayBrowser.modal("pm", "Modal", OverlayBrowser.o("size", "Large"), "<div style=\"min-height:420px\"><div style=\"display:flex;justify-content:center\">" + pop + "</div></div>", null));
            }
            default -> b.append("<button id=\"open-lo\" type=\"button\" data-modal-open=\"lo\">open</button>")
                    .append(OverlayBrowser.modal("lo", "Lower", OverlayBrowser.o(), "<button id=\"open-up\" type=\"button\" data-modal-open=\"up\">open upper</button>", null))
                    .append(OverlayBrowser.modal("up", "Upper", OverlayBrowser.o(), region, null));
        }
        b.append("<div style=\"height:1500px\">page</div>");
        return b.toString();
    }

    static String page(String comp, String ctx, String scriptsBase, boolean rtl) {
        StringBuilder cfg = new StringBuilder("window.__cfg={");
        selectors(comp).forEach((k, v) -> cfg.append(k).append(":").append(DevToolsSession.quote(v)).append(","));
        cfg.append("overlays:[");
        overlays(ctx).forEach(o -> cfg.append("'").append(o).append("',"));
        cfg.append("],pop:").append(ctx.equals("popmodal")).append("};");
        return "<!doctype html><html data-theme=\"light\"" + (rtl ? " dir=\"rtl\"" : "") + "><head><meta charset=\"utf-8\"><link rel=\"stylesheet\" href=\"" + ParityFrames.APP + "\">"
                + "<script>" + cfg + SCRIPT + "</script></head><body style=\"margin:8px\">" + OverlayBrowser.withScripts(body(comp, ctx), scriptsBase) + "</body></html>";
    }

    // ------------------------------------------------------------------ input

    static void setup(DevToolsSession cdp, String ctx) throws Exception {
        switch (ctx) {
            case "modal" -> OverlayBrowser.click(cdp, "#open-mo");
            case "drawer" -> OverlayBrowser.click(cdp, "#open-dr");
            case "popmodal" -> {
                OverlayBrowser.click(cdp, "#open-pm");
                Thread.sleep(450);
                OverlayBrowser.click(cdp, "#pop-t");
            }
            case "stacked" -> {
                OverlayBrowser.click(cdp, "#open-lo");
                Thread.sleep(450);
                OverlayBrowser.click(cdp, "#open-up");
            }
            default -> {
            }
        }
        Thread.sleep(450);
    }

    static double[] point(DevToolsSession cdp, String kind) throws Exception {
        String pt = cdp.evaluate("window.__pt(" + OverlayBrowser.js(kind) + ")");
        assertFalse(pt.startsWith("na:"), "cannot press " + kind + ": " + pt);
        String[] xy = pt.split(",");
        return new double[]{Double.parseDouble(xy[0]), Double.parseDouble(xy[1])};
    }

    static void press(DevToolsSession cdp, String kind) throws Exception {
        double[] p = point(cdp, kind);
        OverlayBrowser.clickAt(cdp, p[0], p[1]);
        Thread.sleep(300);
    }

    static void hold(DevToolsSession cdp, String kind, int ms) throws Exception {
        double[] p = point(cdp, kind);
        String at = "\"x\":" + p[0] + ",\"y\":" + p[1];
        cdp.call("Input.dispatchMouseEvent", "{\"type\":\"mouseMoved\"," + at + ",\"button\":\"none\"}");
        cdp.call("Input.dispatchMouseEvent", "{\"type\":\"mousePressed\"," + at + ",\"button\":\"left\",\"buttons\":1,\"clickCount\":1}");
        Thread.sleep(ms);
        cdp.call("Input.dispatchMouseEvent", "{\"type\":\"mouseReleased\"," + at + ",\"button\":\"left\",\"buttons\":0,\"clickCount\":1}");
        Thread.sleep(400);
    }

    /** Presses on the scroll bar's thumb, drags it {@code distance} pixels down and lets go, as a person does. */
    static void drag(DevToolsSession cdp, String kind, int distance) throws Exception {
        double[] p = point(cdp, kind);
        String at = "\"x\":" + p[0] + ",\"y\":";
        cdp.call("Input.dispatchMouseEvent", "{\"type\":\"mouseMoved\"," + at + p[1] + ",\"button\":\"none\"}");
        cdp.call("Input.dispatchMouseEvent", "{\"type\":\"mousePressed\"," + at + p[1] + ",\"button\":\"left\",\"buttons\":1,\"clickCount\":1}");
        for (int step = 1; step <= 6; step++) {
            cdp.call("Input.dispatchMouseEvent", "{\"type\":\"mouseMoved\"," + at + (p[1] + distance * step / 6.0) + ",\"button\":\"left\",\"buttons\":1}");
            Thread.sleep(40);
        }
        cdp.call("Input.dispatchMouseEvent", "{\"type\":\"mouseReleased\"," + at + (p[1] + distance) + ",\"button\":\"left\",\"buttons\":0,\"clickCount\":1}");
        Thread.sleep(400);
    }

    static double scrollTop(DevToolsSession cdp) throws Exception {
        return Double.parseDouble(cdp.evaluate("window.__scrollTop()"));
    }

    static void key(DevToolsSession cdp, String name) throws Exception {
        OverlayBrowser.press(cdp, name);
        Thread.sleep(300);
    }

    static Map<String, String> snap(DevToolsSession cdp) throws Exception {
        Map<String, String> m = new LinkedHashMap<>();
        for (String part : cdp.evaluate("window.__snap()").split(";")) {
            int eq = part.indexOf('=');
            m.put(part.substring(0, eq), part.substring(eq + 1));
        }
        return m;
    }

    static String trigId(String comp) {
        return comp.equals("select") ? "f-sel-trigger" : "f-cb-input";
    }

    /** Opens the picker as a person does (a click on it), with the page ready and the overlays open. A Combobox gets some text typed first, when asked, so there is something to keep. */
    static Map<String, String> open(DevToolsSession cdp, String url, String comp, String ctx, String typed) throws Exception {
        cdp.navigate(url);
        OverlayBrowser.ready(cdp);
        setup(cdp, ctx);
        double[] t = point(cdp, "trigger");
        OverlayBrowser.clickAt(cdp, t[0], t[1]);
        Thread.sleep(300);
        if (typed != null) {
            cdp.call("Input.insertText", "{\"text\":" + DevToolsSession.quote(typed) + "}");
            Thread.sleep(300);
        }
        return snap(cdp);
    }

    static boolean overlaysShown(Map<String, String> s, String ctx) {
        return overlays(ctx).stream().allMatch(id -> s.get(id).equals("shown"));
    }

    // ------------------------------------------------------------------ the checks

    /** Every failure of the checks that apply to one component in one context, on the scripts served from {@code scripts}. Empty when it all holds. */
    static List<String> check(DevToolsSession cdp, CascadeFixtureServer server, String comp, String ctx, String scripts, boolean rtl, List<String> only) throws Exception {
        List<String> found = new ArrayList<>();
        String where = comp + " / " + ctx + (rtl ? " / rtl" : "");
        String url = server.registerRaw(page(comp, ctx, scripts, rtl));
        String trigger = trigId(comp);
        boolean wants = only.isEmpty();

        if (wants || only.contains("scrollbar press")) {
            Map<String, String> before = open(cdp, url, comp, ctx, null);
            expect(found, where, "opens", "true/shown", before.get("expanded") + "/" + before.get("list"));
            if (rtl) {
                expect(found, where, "the scroll bar is on the left", "left", cdp.evaluate("window.__scrollbarSide()"));
            }
            press(cdp, "scrollbar");
            Map<String, String> after = snap(cdp);
            expect(found, where, "the press still scrolls the listbox", "true", String.valueOf(scrollTop(cdp) > 0));
            expect(found, where, "a press on the scroll bar leaves the listbox open", "true/shown", after.get("expanded") + "/" + after.get("list"));
            expect(found, where, "focus stays on the " + (comp.equals("select") ? "trigger" : "input"), trigger, after.get("active"));
            expect(found, where, "nothing was committed", before.get("value"), after.get("value"));
            expect(found, where, "no change event fired", before.get("changes"), after.get("changes"));
            expect(found, where, "no overlay closed", "true", String.valueOf(overlaysShown(after, ctx)));
            if (ctx.equals("popmodal")) {
                expect(found, where, "the Popover stayed open", "open", after.get("popover"));
            }
        }

        if (wants || only.contains("scrollbar drag")) {
            Map<String, String> before = open(cdp, url, comp, ctx, null);
            drag(cdp, "thumb", 60);
            Map<String, String> after = snap(cdp);
            expect(found, where, "dragging the thumb still scrolls the listbox", "true", String.valueOf(scrollTop(cdp) > 0));
            expect(found, where, "...and leaves it open with focus on the control", "true/shown/" + trigger, after.get("expanded") + "/" + after.get("list") + "/" + after.get("active"));
            expect(found, where, "...and no change event fired", before.get("changes"), after.get("changes"));
            expect(found, where, "...and no overlay closed", "true", String.valueOf(overlaysShown(after, ctx)));
        }

        if (wants || only.contains("keys after")) {
            open(cdp, url, comp, ctx, null);
            press(cdp, "scrollbar");
            String first = snap(cdp).get("activedescendant");
            key(cdp, "ArrowDown");
            Map<String, String> moved = snap(cdp);
            expect(found, where, "an arrow key still reaches the control after the press (the highlight moves)", "true", String.valueOf(!moved.get("activedescendant").equals(first)));
            key(cdp, "Escape");
            Map<String, String> escaped = snap(cdp);
            expect(found, where, "one Escape closes only the listbox", "false/hidden", escaped.get("expanded") + "/" + escaped.get("list"));
            expect(found, where, "...and no overlay with it", "true", String.valueOf(overlaysShown(escaped, ctx)));
            expect(found, where, "...and focus is on the control", trigger, escaped.get("active"));
        }

        if (wants || only.contains("focus moves after")) {
            open(cdp, url, comp, ctx, null);
            press(cdp, "scrollbar");
            cdp.evaluate("(function(){document.getElementById('after').focus();return 'ok'})()");
            Thread.sleep(400);
            Map<String, String> s = snap(cdp);
            expect(found, where, "after the press, moving focus to a control beside it still closes the listbox", "false/hidden", s.get("expanded") + "/" + s.get("list"));
        }

        if (comp.equals("combobox") && (wants || only.contains("combobox text"))) {
            Map<String, String> typed = open(cdp, url, comp, ctx, "Opt");
            press(cdp, "scrollbar");
            Map<String, String> s = snap(cdp);
            expect(found, where, "the typed text is kept", typed.get("text"), s.get("text"));
            expect(found, where, "the caret is not moved or the text selected", typed.get("caret"), s.get("caret"));
            expect(found, where, "the listbox is still open", "true/shown", s.get("expanded") + "/" + s.get("list"));
            expect(found, where, "no change event fired", typed.get("changes"), s.get("changes"));
        }

        if (wants || only.contains("other presses")) {
            // Presses that are not on the scroll bar keep closing the listbox (the padding and plain text outside), and an option is still chosen.
            for (String kind : List.of("padTop", "out")) {
                open(cdp, url, comp, ctx, null);
                press(cdp, kind);
                Map<String, String> s = snap(cdp);
                expect(found, where, "a press on " + kind + " still closes the listbox", "false/hidden", s.get("expanded") + "/" + s.get("list"));
            }
            open(cdp, url, comp, ctx, null);
            press(cdp, "option");
            Map<String, String> s = snap(cdp);
            expect(found, where, "a press on an option still chooses it", "o2", s.get("value"));
            expect(found, where, "...and closes the listbox", "false/hidden", s.get("expanded") + "/" + s.get("list"));
            expect(found, where, "...and focus returns to the control", trigger, s.get("active"));
        }
        return found;
    }

    static void expect(List<String> into, String where, String what, String expected, String actual) {
        if (!expected.equals(actual)) {
            into.add(where + ": " + what + " (expected " + expected + ", got " + actual + ")");
        }
    }

    // ------------------------------------------------------------------ run

    private static final List<String> CONTROL = new ArrayList<>();
    private static final Map<String, List<String>> FAILURES = new LinkedHashMap<>();
    private static final Map<String, List<String>> KILLS = new LinkedHashMap<>();
    private static final List<String> RTL = new ArrayList<>();
    private static final List<String> SLOW = new ArrayList<>();

    private static String mutate(Mutant m, String source) {
        int first = source.indexOf(m.find());
        assertTrue(first >= 0, m.id() + ": the text to replace is not in " + m.script());
        assertEquals(first, source.lastIndexOf(m.find()), m.id() + ": the text to replace must occur exactly once in " + m.script());
        return source.replace(m.find(), m.replace());
    }

    @BeforeAll
    static void run() throws Exception {
        String select = OverlayBrowser.script("/META-INF/resources/ashlar/js/select.js").replace("\r\n", "\n");
        String combobox = OverlayBrowser.script("/META-INF/resources/ashlar/js/combobox.js").replace("\r\n", "\n");
        Path generated = Path.of(System.getProperty("ashlar.cascade.dir"));
        Path chrome = HeadlessChrome.find().orElseThrow();
        try (CascadeFixtureServer server = new CascadeFixtureServer(generated);
             // Classic scroll bars: headless Chrome hides them by default, and a press on a scroll bar needs one to press.
             DevToolsSession cdp = new DevToolsSession(profile -> {
                 List<String> c = DevToolsSession.chromeCommand(chrome, profile);
                 c.remove("--hide-scrollbars");
                 return c;
             }, DevToolsSession.Timing.DEFAULT, Files::readAllLines)) {
            OverlayBrowser.viewport(cdp, 1000, 1100);
            for (String comp : COMPONENTS) {
                for (String ctx : CONTEXTS) {
                    FAILURES.put(comp + " / " + ctx, check(cdp, server, comp, ctx, "/ashlar/js/", false, List.of()));
                }
                // A right-to-left page puts the scroll bar on the left; the overlay that needs the fix is a Modal.
                RTL.addAll(check(cdp, server, comp, "modal", "/ashlar/js/", true, List.of("scrollbar press", "keys after")));
            }
            // Not the fix's business, and left exactly as it was: a press HELD on an option closes the listbox before it is released, so nothing is chosen (a separate, known defect).
            for (String comp : COMPONENTS) {
                for (String ctx : List.of("page", "modal")) {
                    open(cdp, server.registerRaw(page(comp, ctx, "/ashlar/js/", false)), comp, ctx, null);
                    hold(cdp, "option", 400);
                    Map<String, String> s = snap(cdp);
                    SLOW.add(comp + " / " + ctx + ": " + s.get("expanded") + "/" + s.get("list") + " value=" + s.get("value"));
                }
            }
            // The unbroken scripts, served as the mutants are, must pass the mutants' checks: that is what makes a kill a property of the mutation.
            String control = server.registerScriptsOverAshlar(Map.of("select.js", select, "combobox.js", combobox));
            for (String comp : COMPONENTS) {
                CONTROL.addAll(check(cdp, server, comp, "modal", control, false, List.of()));
                CONTROL.addAll(check(cdp, server, comp, "modal", control, true, List.of("scrollbar press", "keys after")));
            }
            for (Mutant m : MUTANTS) {
                Map<String, String> files = new LinkedHashMap<>(Map.of("select.js", select, "combobox.js", combobox));
                files.put(m.script(), mutate(m, m.script().equals("select.js") ? select : combobox));
                String base = server.registerScriptsOverAshlar(files);
                List<String> failures = new ArrayList<>();
                for (String comp : m.componentsAffected()) {
                    failures.addAll(check(cdp, server, comp, "modal", base, m.id().equals("P5") || m.id().equals("P6"), List.of(m.scenario())));
                }
                KILLS.put(m.id(), failures);
            }
        }
        KILLS.forEach((id, failures) -> {
            System.out.println("PICKER-SCROLLBAR-MUTATION " + id + ": " + (failures.isEmpty() ? "SURVIVED" : "killed by " + failures.size() + " check(s)"));
            failures.stream().limit(3).forEach(f -> System.out.println("PICKER-SCROLLBAR-MUTATION   " + id + " | " + f));
        });
    }

    @Test
    void aScrollBarPressKeepsEveryPickerOpenInEveryContext() {
        FAILURES.forEach((where, failures) -> assertEquals(List.of(), failures, where));
        assertEquals(COMPONENTS.size() * CONTEXTS.size(), FAILURES.size());
    }

    @Test
    void aScrollBarOnTheLeftOfARightToLeftPageIsRecognizedToo() {
        assertEquals(List.of(), RTL);
    }

    @Test
    void aHeldPressOnAnOptionIsUnchangedByThisFix() {
        // The pre-existing, separate defect, pinned so this change cannot be mistaken for touching it: held for 400ms, an option press closes the listbox without choosing, with
        // or without an overlay. When that defect is corrected on its own, this expectation changes with it.
        assertEquals(List.of(
                "select / page: false/hidden value=-", "select / modal: false/hidden value=-",
                "combobox / page: false/hidden value=-", "combobox / modal: false/hidden value=-"), SLOW);
    }

    @Test
    void theUnbrokenScriptsPassTheChecksTheMutantsAreHeldTo() {
        assertEquals(List.of(), CONTROL);
    }

    @Test
    void everyMutantIsKilledByTheCheckThatTargetsIt() {
        assertEquals(MUTANTS.size(), KILLS.size());
        MUTANTS.forEach(m -> assertFalse(KILLS.get(m.id()).isEmpty(), m.id() + " survived: " + m.what()));
    }
}
