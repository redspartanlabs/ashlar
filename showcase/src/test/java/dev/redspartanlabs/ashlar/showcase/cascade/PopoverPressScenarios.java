package dev.redspartanlabs.ashlar.showcase.cascade;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * What a press inside an open Popover does when the Popover is on a plain page, in a Modal, in a Drawer, nested in another Popover in a Modal, and in the upper of two
 * stacked Modals. A page of its own, so that the page of {@link FloatingBrowser} and its scenarios stay as they were.
 *
 * <p>The defect (issue 45): a press on a part of the Popover that takes no focus (its text, its padding) makes the browser focus the nearest focusable ancestor. On a plain page
 * there is none, focus goes nowhere and the Popover stays open. The Modal's dialog and the Drawer's panel have {@code tabindex="-1"}, so focus goes there, outside the
 * Popover's root, and popover.js read that as focus leaving and closed the Popover in the middle of the press: the text could not be selected, and the next Escape closed
 * the Modal or Drawer instead of the Popover.
 *
 * <p>Three lists, run by three suites: {@link #SHARED}, which the frozen legacy script and the migrated one both meet (the plain-page baseline and every way of leaving
 * that the correction must not change); {@link #LEGACY}, what the legacy script did in a Modal, a Drawer and the rest (the defect); and {@link #FIXED}, the same sequences
 * with what the migrated script does. {@link PopoverPressLegacyCharacterizationTest} runs the first two, {@link PopoverPressBehaviourTest} the first and the third, and
 * {@link PopoverPressMutationTest} the first and the third against deliberately broken variants.
 *
 * <p>The legacy script is run inside the migrated Modal and Drawer (their real scripts and stylesheet), on the legacy markup of the Popover and the legacy stylesheet that
 * markup needs: the legacy script toggles Tailwind classes, so it cannot show or hide the migrated markup. What it does with focus does not depend on either.
 *
 * <p>User actions are trusted input (mouse, touch and keyboard through the DevTools input domain). A script is used only for what a person cannot do: moving focus to a given
 * element.
 */
final class PopoverPressScenarios {

    private PopoverPressScenarios() {
    }

    record Scenario(String name, List<String> actions, List<OverlayScenarios.Expect> expects) {
    }

    // ---------------------------------------------------------------- the page

    /** The words the drag selects, and so the number of characters it must select. */
    static final String TEXT = "Popover plain text";

    private static String popover(String prefix, String content) {
        return OverlayBrowser.renderComponent("popover.jte", OverlayBrowser.o("trigger", OverlayBrowser.raw("<button id=\"" + prefix + "-t\" type=\"button\">Pop</button>"),
                "content", OverlayBrowser.raw(content), "title", "Pop"));
    }

    /** The Popover's content: plain text, a control, and, in the Modal's, text whose own mousedown handler stops the event (a press the Popover can see only in the capture phase). */
    private static String inside(String prefix) {
        String stopper = prefix.equals("md") ? "<p id=\"md-stop\" onmousedown=\"event.stopPropagation()\">Text that stops the press</p>" : "";
        return "<p id=\"" + prefix + "-text\">" + TEXT + "</p>" + stopper + "<button id=\"" + prefix + "-btn\" type=\"button\">Inside button</button>";
    }

    /**
     * A region with the Popover in the middle, centered, so its surface is not clipped by a short dialog or a narrow panel: plain text above it ({@code -out}), a control before
     * ({@code -before}) and one after ({@code -after}). The ids of one region start with its prefix.
     */
    private static String region(String prefix, String popoverMarkup) {
        return "<div style=\"min-height:420px\"><p id=\"" + prefix + "-out\" style=\"margin:0 0 8px\">Plain text outside the popover</p>"
                + "<button id=\"" + prefix + "-before\" type=\"button\">before</button><div style=\"display:flex;justify-content:center\">" + popoverMarkup + "</div>"
                + "<button id=\"" + prefix + "-after\" type=\"button\">after</button></div>";
    }

    private static String opener(String kind, String target) {
        return "<button id=\"open-" + target + "\" type=\"button\" data-" + kind + "-open=\"" + target + "\">" + target + "</button>";
    }

    /** The region as the page or an overlay holds it, in the legacy markup of the Popover when {@code legacy} (the Modal and the Drawer around it stay migrated). */
    private static String region(boolean legacy, String prefix, String popoverMarkup) {
        String html = region(prefix, popoverMarkup);
        try {
            return legacy ? FloatingBrowser.legacy(html) : html;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * At 900 x 700. The ids: pg (plain page), md (Modal), dr (Drawer), nt (Popover nested in a Popover, in a Modal; its inner trigger is nt-it, its text nt-itext and its
     * control nt-ibtn), lo (the lower of two Modals) and up (the upper one, holding the Popover st). Each region's Popover trigger is {@code <prefix>-t}, its plain text
     * {@code <prefix>-text} and its control {@code <prefix>-btn}.
     */
    static String body(boolean legacy) {
        StringBuilder b = new StringBuilder();
        b.append("<div style=\"padding:8px 16px\">").append(region(legacy, "pg", popover("pg", inside("pg")))).append("</div>");
        b.append("<div style=\"padding:0 16px\">").append(opener("modal", "md")).append(opener("drawer", "dr")).append(opener("modal", "nt")).append(opener("modal", "lo"))
                .append("</div>");
        b.append(OverlayBrowser.modal("md", "Modal", OverlayBrowser.o(), region(legacy, "md", popover("md", inside("md"))), null));
        b.append(OverlayBrowser.drawer("dr", "Drawer", null, region(legacy, "dr", popover("dr", inside("dr"))), null));
        String nested = popover("nt", "<p id=\"nt-text\">Outer text</p>" + popover("nt-i", "<p id=\"nt-itext\">Inner text</p><button id=\"nt-ibtn\" type=\"button\">Inner button</button>"));
        b.append(OverlayBrowser.modal("nt", "Nested", OverlayBrowser.o(), region(legacy, "nt", nested), null));
        b.append(OverlayBrowser.modal("lo", "Lower", OverlayBrowser.o(), opener("modal", "up"), null));
        b.append(OverlayBrowser.modal("up", "Upper", OverlayBrowser.o(), region(legacy, "st", popover("st", inside("st"))), null));
        return b.toString();
    }

    /** The snapshot: each Popover by its trigger's aria-expanded, each overlay, the focused element, and how much text is selected. */
    private static final String SNAPSHOT = """
            window.__psnap = function () {
              function onScreen(e) { return e.getClientRects().length > 0; }
              function describe(e) {
                if (!e || e === document.body) { return 'body'; }
                if (e.matches('[data-modal-dialog],[data-drawer-panel]')) { return 'panel:' + e.closest('[data-modal],[data-drawer]').id; }
                if (e.getAttribute('aria-label') === 'Close') { return 'close:' + e.closest('[data-modal],[data-drawer]').id; }
                return e.id || e.tagName.toLowerCase();
              }
              var parts = [];
              ['pg-t', 'md-t', 'dr-t', 'nt-t', 'nt-i-t', 'st-t'].forEach(function (id) {
                parts.push('pop:' + id + '=' + (document.getElementById(id).getAttribute('aria-expanded') === 'true' ? 'open' : 'closed'));
              });
              ['md', 'dr', 'nt', 'lo', 'up'].forEach(function (id) {
                var root = document.getElementById(id);
                var panel = root.querySelector('[data-modal-dialog],[data-drawer-panel]');
                parts.push('ov:' + id + '=' + (onScreen(panel) ? (root.dataset.state === 'closed' ? 'closing' : 'shown') : 'hidden'));
              });
              parts.push('active=' + describe(document.activeElement));
              parts.push('sel=' + String(getSelection()).length);
              return parts.join(';');
            };
            """;

    /** The page with the given script set ("/ashlar/js/" for the real scripts), with the Popover in its migrated or its legacy markup. */
    static String page(boolean legacyPopover, String scriptBase) {
        List<String> sheets = legacyPopover ? List.of(ParityFrames.generated("floating-oracle.css"), ParityFrames.ASHLAR) : List.of(ParityFrames.ASHLAR);
        StringBuilder links = new StringBuilder();
        sheets.forEach(href -> links.append("<link rel=\"stylesheet\" href=\"").append(href).append("\">"));
        return "<!doctype html><html data-theme=\"light\"><head><meta charset=\"utf-8\">" + links + "<script>" + SNAPSHOT + "</script></head>"
                + "<body style=\"margin:0;font-family:Arial,Helvetica,sans-serif;font-size:16px\">" + OverlayBrowser.withScripts(body(legacyPopover), scriptBase) + "</body></html>";
    }

    // ---------------------------------------------------------------- building scenarios

    private static OverlayScenarios.Expect e(int step, String field, String value) {
        return new OverlayScenarios.Expect(step, field, value);
    }

    private static Scenario s(String name, List<String> actions, OverlayScenarios.Expect... expects) {
        return new Scenario(name, actions, List.of(expects));
    }

    /** The actions of {@code first}, then {@code then}. */
    private static List<String> then(List<String> first, String... then) {
        List<String> all = new ArrayList<>(first);
        all.addAll(List.of(then));
        return all;
    }

    // Openings, observed once settled: the Popover is open after the last step.
    private static final List<String> PAGE = List.of("click:#pg-t", "wait:250");
    private static final List<String> MODAL = List.of("click:#open-md", "wait:400", "click:#md-t", "wait:250");
    private static final List<String> DRAWER = List.of("click:#open-dr", "wait:400", "click:#dr-t", "wait:250");
    private static final List<String> NESTED = List.of("click:#open-nt", "wait:400", "click:#nt-t", "wait:250", "click:#nt-i-t", "wait:250");
    private static final List<String> STACKED = List.of("click:#open-lo", "wait:400", "click:#open-up", "wait:400", "click:#st-t", "wait:250");

    private static String dialog(String overlay) {
        return "js:document.querySelector('#" + overlay + " [data-modal-dialog],#" + overlay + " [data-drawer-panel]').focus()";
    }

    // ---------------------------------------------------------------- shared: the same for the legacy script and the migrated one

    static final List<Scenario> SHARED = List.of(
            // A: the plain page, where there is no focusable ancestor and so nothing to read as leaving.
            s("A1: on a plain page, a press on the popover's plain text keeps it open",
                    then(PAGE, "click:#pg-text", "wait:200"), e(1, "pop:pg-t", "open"), e(3, "pop:pg-t", "open"), e(3, "active", "body")),
            s("A2: on a plain page, a press on the popover's own padding keeps it open", then(PAGE, "pad:pg-t", "wait:200"), e(3, "pop:pg-t", "open"), e(3, "active", "body")),
            s("A3: on a plain page, a press on a control inside keeps it open and focuses the control", then(PAGE, "click:#pg-btn", "wait:200"),
                    e(3, "pop:pg-t", "open"), e(3, "active", "pg-btn")),
            s("A4: on a plain page, a drag across the popover's text selects it and keeps it open", then(PAGE, "drag:#pg-text", "wait:200"),
                    e(3, "pop:pg-t", "open"), e(3, "sel", "" + TEXT.length())),
            s("A5: on a plain page, a touch tap on the popover's text keeps it open", then(PAGE, "tap:#pg-text", "wait:200"), e(3, "pop:pg-t", "open")),
            s("A6: on a plain page, after a press on the text Escape closes the popover and gives focus back to its trigger",
                    then(PAGE, "click:#pg-text", "wait:100", "key:Escape", "settle"), e(3, "pop:pg-t", "open"), e(5, "pop:pg-t", "closed"), e(5, "active", "pg-t")),
            // N: where focus is after a press, and what Tab does from there. On a plain page it is nowhere, and the keyboard goes on from the press.
            s("N1: on a plain page, after a press on the text, Tab goes on to the control after it, inside the popover, which stays open",
                    then(PAGE, "click:#pg-text", "wait:100", "key:Tab", "settle"), e(3, "active", "body"), e(5, "active", "pg-btn"), e(5, "pop:pg-t", "open")),
            s("N2: on a plain page, after a press on the text, Shift+Tab goes back to the trigger, inside the popover, which stays open",
                    then(PAGE, "click:#pg-text", "wait:100", "key:Shift+Tab", "settle"), e(5, "active", "pg-t"), e(5, "pop:pg-t", "open")),
            // H: Escape ownership, the first Escape the popover's and the second the overlay's.
            s("H1: in a Modal, with focus inside the popover, the first Escape closes the popover and the second the Modal",
                    then(MODAL, "click:#md-btn", "wait:100", "key:Escape", "settle", "key:Escape", "settle"),
                    e(5, "active", "md-btn"), e(7, "pop:md-t", "closed"), e(7, "ov:md", "shown"), e(7, "active", "md-t"), e(9, "ov:md", "hidden")),
            s("H2: in a Drawer, with focus inside the popover, the first Escape closes the popover and the second the Drawer",
                    then(DRAWER, "click:#dr-btn", "wait:100", "key:Escape", "settle", "key:Escape", "settle"),
                    e(5, "active", "dr-btn"), e(7, "pop:dr-t", "closed"), e(7, "ov:dr", "shown"), e(7, "active", "dr-t"), e(9, "ov:dr", "hidden")),
            // I: a press outside the popover.
            s("I1: on a plain page, a press on text outside closes the popover", then(PAGE, "click:#pg-out", "settle"), e(1, "pop:pg-t", "open"), e(3, "pop:pg-t", "closed")),
            s("I2: in a Modal, a press on text outside the popover closes it and leaves the Modal", then(MODAL, "click:#md-out", "settle"),
                    e(3, "pop:md-t", "open"), e(5, "pop:md-t", "closed"), e(5, "ov:md", "shown")),
            s("I3: in a Drawer, a press on text outside the popover closes it and leaves the Drawer", then(DRAWER, "click:#dr-out", "settle"),
                    e(3, "pop:dr-t", "open"), e(5, "pop:dr-t", "closed"), e(5, "ov:dr", "shown")),
            // J: the keyboard leaving, forward and backward.
            s("J1: on a plain page, Tab out of the popover's last control closes it", then(PAGE, "click:#pg-btn", "wait:100", "key:Tab", "settle"),
                    e(5, "pop:pg-t", "closed"), e(5, "active", "pg-after")),
            s("J2: in a Modal, Tab out of the popover's last control closes it", then(MODAL, "click:#md-btn", "wait:100", "key:Tab", "settle"),
                    e(7, "pop:md-t", "closed"), e(7, "active", "md-after"), e(7, "ov:md", "shown")),
            s("J3: in a Drawer, Tab out of the popover's last control closes it", then(DRAWER, "click:#dr-btn", "wait:100", "key:Tab", "settle"),
                    e(7, "pop:dr-t", "closed"), e(7, "active", "dr-after"), e(7, "ov:dr", "shown")),
            s("J4: on a plain page, Shift+Tab from the trigger closes the popover", then(PAGE, "focus:pg-t", "key:Shift+Tab", "settle"),
                    e(2, "pop:pg-t", "open"), e(4, "pop:pg-t", "closed"), e(4, "active", "pg-before")),
            s("J5: in a Modal, Shift+Tab from the trigger closes the popover", then(MODAL, "focus:md-t", "key:Shift+Tab", "settle"),
                    e(4, "pop:md-t", "open"), e(6, "pop:md-t", "closed"), e(6, "active", "md-before"), e(6, "ov:md", "shown")),
            s("J6: in a Drawer, Shift+Tab from the trigger closes the popover", then(DRAWER, "focus:dr-t", "key:Shift+Tab", "settle"),
                    e(4, "pop:dr-t", "open"), e(6, "pop:dr-t", "closed"), e(6, "active", "dr-before"), e(6, "ov:dr", "shown")),
            // K: focus moved by a script, outside any press.
            s("K1: on a plain page, a script moving focus to a control outside closes the popover", then(PAGE, "focus:pg-after", "settle"),
                    e(2, "pop:pg-t", "closed"), e(2, "active", "pg-after")),
            s("K2: in a Modal, a script moving focus to a control outside closes the popover", then(MODAL, "focus:md-after", "settle"),
                    e(4, "pop:md-t", "closed"), e(4, "active", "md-after"), e(4, "ov:md", "shown")),
            s("K3: in a Modal, a script moving focus to the dialog around the popover closes it (no press: not the case the correction covers)",
                    then(MODAL, dialog("md"), "settle"), e(5, "pop:md-t", "closed"), e(5, "active", "panel:md"), e(5, "ov:md", "shown")),
            s("K4: in a Drawer, a script moving focus to the panel around the popover closes it (no press: not the case the correction covers)",
                    then(DRAWER, dialog("dr"), "settle"), e(5, "pop:dr-t", "closed"), e(5, "active", "panel:dr"), e(5, "ov:dr", "shown")),
            s("K5: on a plain page, a script moving focus out of the popover a moment after a press inside still closes it",
                    then(PAGE, "click:#pg-text", "wait:100", "focus:pg-btn", "focus:pg-after", "settle"),
                    e(4, "pop:pg-t", "open"), e(6, "pop:pg-t", "closed"), e(6, "active", "pg-after")),
            // K8, K9: focus going nowhere, by a script, long after any press. The press hold is down, so only the rule that focus with nowhere to go is not a departure
            // (the `movingTo &&` of the focusout handler) keeps the popover open: these are the checks of that guard, independent of the correction.
            s("K8: on a plain page, a script taking focus away from the popover's control (focus goes nowhere) keeps the popover open",
                    then(PAGE, "focus:pg-btn", "wait:100", "js:document.activeElement.blur()", "wait:250"),
                    e(2, "active", "pg-btn"), e(3, "pop:pg-t", "open"), e(5, "active", "body"), e(5, "pop:pg-t", "open")),
            s("K9: in a Modal, a script taking focus away from the popover's control (focus goes nowhere) keeps the popover open",
                    then(MODAL, "focus:md-btn", "wait:100", "js:document.activeElement.blur()", "wait:250"),
                    e(4, "active", "md-btn"), e(5, "pop:md-t", "open"), e(7, "active", "body"), e(7, "pop:md-t", "open"), e(7, "ov:md", "shown")),
            // L: the trigger.
            s("L1: on a plain page, the trigger opens the popover and closes it, and opens it again", then(PAGE, "click:#pg-t", "settle", "click:#pg-t", "wait:250"),
                    e(1, "pop:pg-t", "open"), e(3, "pop:pg-t", "closed"), e(3, "active", "pg-t"), e(5, "pop:pg-t", "open")),
            s("L2: in a Modal, the trigger opens the popover and closes it, and opens it again", then(MODAL, "click:#md-t", "settle", "click:#md-t", "wait:250"),
                    e(3, "pop:md-t", "open"), e(5, "pop:md-t", "closed"), e(5, "active", "md-t"), e(5, "ov:md", "shown"), e(7, "pop:md-t", "open")),
            s("L3: in a Drawer, the trigger opens the popover and closes it, and opens it again", then(DRAWER, "click:#dr-t", "settle", "click:#dr-t", "wait:250"),
                    e(3, "pop:dr-t", "open"), e(5, "pop:dr-t", "closed"), e(5, "active", "dr-t"), e(5, "ov:dr", "shown"), e(7, "pop:dr-t", "open")));

    // ---------------------------------------------------------------- the legacy outcomes: the defect

    static final List<Scenario> LEGACY = List.of(
            s("legacy B1: in a Modal, a press on the popover's plain text closes it, focus going to the dialog",
                    then(MODAL, "click:#md-text", "wait:200"), e(3, "pop:md-t", "open"), e(5, "pop:md-t", "closed"), e(5, "ov:md", "shown"), e(5, "active", "panel:md")),
            s("legacy C1: in a Drawer, a press on the popover's plain text closes it, focus going to the panel",
                    then(DRAWER, "click:#dr-text", "wait:200"), e(3, "pop:dr-t", "open"), e(5, "pop:dr-t", "closed"), e(5, "ov:dr", "shown"), e(5, "active", "panel:dr")),
            s("legacy F1: in a Modal, a press on the popover's own padding closes it", then(MODAL, "pad:md-t", "wait:200"),
                    e(3, "pop:md-t", "open"), e(5, "pop:md-t", "closed"), e(5, "active", "panel:md")),
            s("legacy F2: in a Drawer, a press on the popover's own padding closes it", then(DRAWER, "pad:dr-t", "wait:200"),
                    e(3, "pop:dr-t", "open"), e(5, "pop:dr-t", "closed"), e(5, "active", "panel:dr")),
            s("legacy D1: in a Popover nested in a Popover in a Modal, a press on the outer text closes the outer popover as well as the inner one",
                    then(NESTED, "click:#nt-text", "wait:200"),
                    e(5, "pop:nt-t", "open"), e(5, "pop:nt-i-t", "open"), e(7, "pop:nt-t", "closed"), e(7, "pop:nt-i-t", "closed"), e(7, "ov:nt", "shown")),
            s("legacy D2: in a Popover nested in a Popover in a Modal, a press on the inner text closes both", then(NESTED, "click:#nt-itext", "wait:200"),
                    e(7, "pop:nt-t", "closed"), e(7, "pop:nt-i-t", "closed"), e(7, "ov:nt", "shown")),
            s("legacy E1: in the upper of two stacked Modals, a press on the popover's plain text closes it", then(STACKED, "click:#st-text", "wait:200"),
                    e(5, "pop:st-t", "open"), e(7, "pop:st-t", "closed"), e(7, "ov:up", "shown"), e(7, "ov:lo", "shown"), e(7, "active", "panel:up")),
            s("legacy G1: in a Modal, a drag across the popover's text closes it and selects nothing", then(MODAL, "drag:#md-text", "wait:200"),
                    e(5, "pop:md-t", "closed"), e(5, "sel", "0")),
            s("legacy G2: in a Drawer, a drag across the popover's text closes it and selects nothing", then(DRAWER, "drag:#dr-text", "wait:200"),
                    e(5, "pop:dr-t", "closed"), e(5, "sel", "0")),
            s("legacy H3: in a Modal, after a press on the text, the next Escape closes the whole Modal", then(MODAL, "click:#md-text", "wait:100", "key:Escape", "settle"),
                    e(5, "pop:md-t", "closed"), e(5, "ov:md", "shown"), e(7, "ov:md", "hidden")),
            s("legacy H4: in a Drawer, after a press on the text, the next Escape closes the whole Drawer", then(DRAWER, "click:#dr-text", "wait:100", "key:Escape", "settle"),
                    e(5, "pop:dr-t", "closed"), e(5, "ov:dr", "shown"), e(7, "ov:dr", "hidden")),
            s("legacy M1: in a Modal, a touch tap on the popover's plain text closes it", then(MODAL, "tap:#md-text", "wait:200"), e(5, "pop:md-t", "closed"), e(5, "ov:md", "shown")),
            s("legacy M2: in a Drawer, a touch tap on the popover's plain text closes it", then(DRAWER, "tap:#dr-text", "wait:200"), e(5, "pop:dr-t", "closed"), e(5, "ov:dr", "shown")));

    // ---------------------------------------------------------------- the correction

    static final List<Scenario> FIXED = List.of(
            // B, C, F: a press on text or padding inside a Modal or a Drawer.
            s("B1: in a Modal, a press on the popover's plain text keeps it open, focus going to the dialog",
                    then(MODAL, "click:#md-text", "wait:200"), e(3, "pop:md-t", "open"), e(5, "pop:md-t", "open"), e(5, "ov:md", "shown"), e(5, "active", "panel:md")),
            s("C1: in a Drawer, a press on the popover's plain text keeps it open, focus going to the panel",
                    then(DRAWER, "click:#dr-text", "wait:200"), e(3, "pop:dr-t", "open"), e(5, "pop:dr-t", "open"), e(5, "ov:dr", "shown"), e(5, "active", "panel:dr")),
            s("F1: in a Modal, a press on the popover's own padding keeps it open", then(MODAL, "pad:md-t", "wait:200"), e(5, "pop:md-t", "open"), e(5, "ov:md", "shown"),
                    e(5, "active", "panel:md")),
            s("F2: in a Drawer, a press on the popover's own padding keeps it open", then(DRAWER, "pad:dr-t", "wait:200"), e(5, "pop:dr-t", "open"), e(5, "ov:dr", "shown"),
                    e(5, "active", "panel:dr")),
            s("F3: in a Modal, a press on a control inside still keeps it open and focuses the control", then(MODAL, "click:#md-btn", "wait:200"),
                    e(5, "pop:md-t", "open"), e(5, "active", "md-btn")),
            s("F4: in a Modal, a press on text whose own mousedown handler stops the event still keeps the popover open", then(MODAL, "click:#md-stop", "wait:200"),
                    e(5, "pop:md-t", "open"), e(5, "ov:md", "shown"), e(5, "active", "panel:md")),
            // D: a Popover in a Popover, in a Modal.
            s("D1: in a Popover nested in a Popover in a Modal, a press on the outer text keeps the outer popover open and, being outside it, closes the inner one",
                    then(NESTED, "click:#nt-text", "wait:200"),
                    e(5, "pop:nt-t", "open"), e(5, "pop:nt-i-t", "open"), e(7, "pop:nt-t", "open"), e(7, "pop:nt-i-t", "closed"), e(7, "ov:nt", "shown")),
            s("D2: in a Popover nested in a Popover in a Modal, a press on the inner text keeps both open", then(NESTED, "click:#nt-itext", "wait:200"),
                    e(7, "pop:nt-t", "open"), e(7, "pop:nt-i-t", "open"), e(7, "ov:nt", "shown")),
            s("D3: in a Popover nested in a Popover in a Modal, a press on the inner popover's padding keeps both open", then(NESTED, "pad:nt-i-t", "wait:200"),
                    e(7, "pop:nt-t", "open"), e(7, "pop:nt-i-t", "open"), e(7, "ov:nt", "shown")),
            s("D4: in a Popover nested in a Popover in a Modal, after a press on the inner text one Escape closes the popovers and the next the Modal",
                    then(NESTED, "click:#nt-itext", "wait:100", "key:Escape", "settle", "key:Escape", "settle"),
                    e(7, "pop:nt-i-t", "open"), e(9, "pop:nt-i-t", "closed"), e(9, "pop:nt-t", "closed"), e(9, "ov:nt", "shown"), e(11, "ov:nt", "hidden")),
            // E: the upper of two stacked Modals.
            s("E1: in the upper of two stacked Modals, a press on the popover's plain text keeps it open and both Modals stay",
                    then(STACKED, "click:#st-text", "wait:200"), e(7, "pop:st-t", "open"), e(7, "ov:up", "shown"), e(7, "ov:lo", "shown"), e(7, "active", "panel:up")),
            s("E2: in the upper of two stacked Modals, after a press on the text each Escape closes one layer: the popover, the upper Modal, the lower Modal",
                    then(STACKED, "click:#st-text", "wait:100", "key:Escape", "settle", "key:Escape", "settle", "key:Escape", "settle"),
                    e(9, "pop:st-t", "closed"), e(9, "ov:up", "shown"), e(9, "ov:lo", "shown"), e(9, "active", "st-t"), e(11, "ov:up", "hidden"), e(11, "ov:lo", "shown"),
                    e(13, "ov:lo", "hidden")),
            // G: selecting text.
            s("G1: in a Modal, a drag across the popover's text selects it and keeps it open", then(MODAL, "drag:#md-text", "wait:200"),
                    e(5, "pop:md-t", "open"), e(5, "sel", "" + TEXT.length()), e(5, "ov:md", "shown")),
            s("G2: in a Drawer, a drag across the popover's text selects it and keeps it open", then(DRAWER, "drag:#dr-text", "wait:200"),
                    e(5, "pop:dr-t", "open"), e(5, "sel", "" + TEXT.length()), e(5, "ov:dr", "shown")),
            // H: Escape after a press.
            s("H3: in a Modal, after a press on the text, the first Escape closes the popover, focus going to its trigger, and the second the Modal",
                    then(MODAL, "click:#md-text", "wait:100", "key:Escape", "settle", "key:Escape", "settle"),
                    e(5, "pop:md-t", "open"), e(7, "pop:md-t", "closed"), e(7, "ov:md", "shown"), e(7, "active", "md-t"), e(9, "ov:md", "hidden")),
            s("H4: in a Drawer, after a press on the text, the first Escape closes the popover, focus going to its trigger, and the second the Drawer",
                    then(DRAWER, "click:#dr-text", "wait:100", "key:Escape", "settle", "key:Escape", "settle"),
                    e(5, "pop:dr-t", "open"), e(7, "pop:dr-t", "closed"), e(7, "ov:dr", "shown"), e(7, "active", "dr-t"), e(9, "ov:dr", "hidden")),
            // I: after a press inside, a press outside still closes it.
            s("I4: in a Modal, after a press on the popover's text, a press on text outside closes it and leaves the Modal",
                    then(MODAL, "click:#md-text", "wait:100", "click:#md-out", "settle"), e(5, "pop:md-t", "open"), e(7, "pop:md-t", "closed"), e(7, "ov:md", "shown")),
            // J and K: after a press inside, leaving by keyboard or script is judged as before.
            s("J7: in a Modal, after presses on the popover's text and on its control, Tab out of the control closes the popover, as without the presses",
                    then(MODAL, "click:#md-text", "click:#md-btn", "wait:100", "key:Tab", "settle"),
                    e(6, "pop:md-t", "open"), e(8, "pop:md-t", "closed"), e(8, "active", "md-after"), e(8, "ov:md", "shown")),
            s("K6: in a Modal, a script moving focus out of the popover a moment after a press on its text closes it",
                    then(MODAL, "click:#md-text", "wait:100", "focus:md-btn", "focus:md-after", "settle"),
                    e(6, "pop:md-t", "open"), e(8, "pop:md-t", "closed"), e(8, "active", "md-after"), e(8, "ov:md", "shown")),
            s("K7: in a Modal, a script moving focus from the popover to the dialog a moment after a press on its text closes it",
                    then(MODAL, "click:#md-text", "wait:100", "focus:md-btn", dialog("md"), "settle"),
                    e(6, "pop:md-t", "open"), e(8, "pop:md-t", "closed"), e(8, "active", "panel:md")),
            // L: the trigger after a press inside.
            s("L4: in a Modal, after a press on the popover's text, the trigger closes it, and again opens it",
                    then(MODAL, "click:#md-text", "wait:100", "click:#md-t", "settle", "click:#md-t", "wait:250"),
                    e(5, "pop:md-t", "open"), e(7, "pop:md-t", "closed"), e(7, "active", "md-t"), e(9, "pop:md-t", "open")),
            // N: after a press in a Modal or Drawer, focus is on the dialog or panel, and the overlay's own Tab handling takes it from there (overlay.js, unchanged).
            s("N3: in a Modal, after a press on the popover's text, Tab goes to the Modal's first Tab stop and the popover stays open until it is dismissed",
                    then(MODAL, "click:#md-text", "wait:100", "key:Tab", "settle"),
                    e(5, "active", "panel:md"), e(7, "active", "close:md"), e(7, "pop:md-t", "open"), e(7, "ov:md", "shown")),
            s("N4: in a Modal, after a press on the text, Shift+Tab goes to the Modal's last Tab stop and the popover stays open",
                    then(MODAL, "click:#md-text", "wait:100", "key:Shift+Tab", "settle"), e(7, "active", "md-after"), e(7, "pop:md-t", "open"), e(7, "ov:md", "shown")),
            s("N5: in a Modal, after a press on the text, repeated Tab walks through the Modal in order, into the popover and out of it, which closes it; no trap",
                    then(MODAL, "click:#md-text", "wait:100", "key:Tab", "key:Tab", "key:Tab", "key:Tab", "key:Tab", "settle"),
                    e(6, "active", "close:md"), e(7, "active", "md-before"), e(8, "active", "md-t"), e(8, "pop:md-t", "open"), e(9, "active", "md-btn"), e(9, "pop:md-t", "open"),
                    e(10, "active", "md-after"), e(10, "pop:md-t", "closed"), e(10, "ov:md", "shown")),
            s("N6: in a Modal, after a press on the text and a Tab away, the first Escape closes the popover and gives focus to its trigger, and the second closes the Modal",
                    then(MODAL, "click:#md-text", "wait:100", "key:Tab", "key:Escape", "settle", "key:Escape", "settle"),
                    e(6, "active", "close:md"), e(6, "pop:md-t", "open"), e(8, "pop:md-t", "closed"), e(8, "active", "md-t"), e(8, "ov:md", "shown"), e(10, "ov:md", "hidden")),
            s("N7: in a Drawer, after a press on the popover's text, Tab goes to the Drawer's first Tab stop and the popover stays open until it is dismissed",
                    then(DRAWER, "click:#dr-text", "wait:100", "key:Tab", "settle"),
                    e(5, "active", "panel:dr"), e(7, "active", "close:dr"), e(7, "pop:dr-t", "open"), e(7, "ov:dr", "shown")),
            // M: touch.
            s("M1: in a Modal, a touch tap on the popover's plain text keeps it open", then(MODAL, "tap:#md-text", "wait:200"),
                    e(5, "pop:md-t", "open"), e(5, "ov:md", "shown"), e(5, "active", "panel:md")),
            s("M2: in a Drawer, a touch tap on the popover's plain text keeps it open", then(DRAWER, "tap:#dr-text", "wait:200"),
                    e(5, "pop:dr-t", "open"), e(5, "ov:dr", "shown"), e(5, "active", "panel:dr")));

    // ---------------------------------------------------------------- running

    /** A trusted press at a point of the popover's own surface (not on its text or a control), found from the trigger's id. */
    private static void pressPadding(DevToolsSession cdp, String trigger) throws Exception {
        String point = cdp.evaluate("(function(){var s=document.getElementById(" + OverlayBrowser.js(trigger) + ").closest('[data-popover]').querySelector(':scope > [data-popover-surface]');"
                + "var r=s.getBoundingClientRect();var pts=[[r.left+4,r.top+4],[r.right-4,r.top+4],[r.left+4,r.bottom-4],[r.right-4,r.bottom-4]];"
                + "for(var i=0;i<pts.length;i++){if(document.elementFromPoint(pts[i][0],pts[i][1])===s)return pts[i][0]+','+pts[i][1]}return 'none'})()");
        if (!point.contains(",")) {
            throw new IllegalStateException("no point of the surface of " + trigger + " itself is visible: " + point);
        }
        String[] xy = point.split(",");
        OverlayBrowser.clickAt(cdp, Double.parseDouble(xy[0]), Double.parseDouble(xy[1]));
    }

    /** A trusted press at the left of the element's first line, a drag to its right end and a release: the text of one line is selected. */
    private static void drag(DevToolsSession cdp, String selector) throws Exception {
        String span = cdp.evaluate("(function(){var r=document.querySelector(" + OverlayBrowser.js(selector) + ").getBoundingClientRect();"
                + "return (r.left+2)+','+(r.right-3)+','+(r.top+r.height/2)})()");
        String[] xy = span.split(",");
        String y = ",\"y\":" + xy[2];
        cdp.call("Input.dispatchMouseEvent", "{\"type\":\"mouseMoved\",\"x\":" + xy[0] + y + ",\"button\":\"none\"}");
        cdp.call("Input.dispatchMouseEvent", "{\"type\":\"mousePressed\",\"x\":" + xy[0] + y + ",\"button\":\"left\",\"buttons\":1,\"clickCount\":1}");
        cdp.call("Input.dispatchMouseEvent", "{\"type\":\"mouseMoved\",\"x\":" + xy[1] + y + ",\"button\":\"left\",\"buttons\":1}");
        cdp.call("Input.dispatchMouseEvent", "{\"type\":\"mouseReleased\",\"x\":" + xy[1] + y + ",\"button\":\"left\",\"buttons\":0,\"clickCount\":1}");
    }

    /**
     * A touch tap near the left of the element's top edge (a tap on a line of text is adjusted by the browser to a control right beside it, so the point is kept away from one), through the browser's touch emulation (touch events, and the mouse events a touch makes after them). The point is taken once
     * the element has stopped moving with emulation on (two readings 60ms apart agree), as {@link OverlayBrowser#click} does for a click.
     */
    private static void tap(DevToolsSession cdp, String selector) throws Exception {
        cdp.call("Emulation.setTouchEmulationEnabled", "{\"enabled\":true,\"maxTouchPoints\":1}");
        try {
            String script = "(function(){var r=document.querySelector(" + OverlayBrowser.js(selector) + ").getBoundingClientRect();return (r.left+10)+','+(r.top+3)})()";
            String point = cdp.evaluate(script);
            for (int i = 0; i < 30; i++) {
                Thread.sleep(60);
                String again = cdp.evaluate(script);
                if (again.equals(point)) {
                    break;
                }
                point = again;
            }
            String[] xy = point.split(",");
            cdp.call("Input.dispatchTouchEvent", "{\"type\":\"touchStart\",\"touchPoints\":[{\"x\":" + xy[0] + ",\"y\":" + xy[1] + ",\"radiusX\":1,\"radiusY\":1}]}");
            cdp.call("Input.dispatchTouchEvent", "{\"type\":\"touchEnd\",\"touchPoints\":[]}");
            Thread.sleep(300);
        } finally {
            cdp.call("Emulation.setTouchEmulationEnabled", "{\"enabled\":false}");
        }
    }

    /**
     * Runs one action: {@code pad:trigger} (a press on the padding of that trigger's popover), {@code drag:sel}, {@code tap:sel}, and everything else is
     * {@link OverlayBrowser#perform} ({@code click:}, {@code key:}, {@code focus:}, {@code wait:}, {@code js:}; {@code settle} waits out any exit).
     */
    static void perform(DevToolsSession cdp, String action) throws Exception {
        String[] p = action.split(":", 2);
        switch (p[0]) {
            case "pad" -> pressPadding(cdp, p[1]);
            case "drag" -> drag(cdp, p[1]);
            case "tap" -> tap(cdp, p[1]);
            default -> OverlayBrowser.perform(cdp, action);
        }
    }

    /** Loads the page and gives it focus the way a person's first interaction would: a trusted click on an empty corner. */
    static void load(DevToolsSession cdp, String url) throws Exception {
        cdp.navigate(url);
        OverlayBrowser.ready(cdp);
        OverlayBrowser.clickAt(cdp, 895, 695);
    }

    /** The scenarios of the shared and corrected lists whose names start with the given codes: each code must start exactly one. */
    static List<Scenario> named(List<String> codes) {
        List<Scenario> all = new ArrayList<>(SHARED);
        all.addAll(FIXED);
        List<Scenario> chosen = new ArrayList<>();
        for (String code : codes) {
            List<Scenario> found = all.stream().filter(s -> s.name().startsWith(code)).toList();
            if (found.size() != 1) {
                throw new IllegalStateException("exactly one scenario must start with '" + code + "', found " + found.size());
            }
            chosen.add(found.get(0));
        }
        return chosen;
    }

    /** Runs every scenario on a fresh load of the page and returns the failures. */
    static List<String> check(DevToolsSession cdp, String url, String where, List<Scenario> scenarios) throws Exception {
        List<String> found = new ArrayList<>();
        for (Scenario s : scenarios) {
            List<String> transcript = new ArrayList<>();
            try {
                load(cdp, url);
                for (String action : s.actions()) {
                    perform(cdp, action);
                    transcript.add(action + " -> " + cdp.evaluate("window.__psnap()"));
                }
            } catch (IllegalStateException e) {
                found.add(where + " | " + s.name() + " | step " + transcript.size() + " (" + s.actions().get(transcript.size()) + ") could not be performed: " + e.getMessage());
                continue;
            }
            for (OverlayScenarios.Expect x : s.expects()) {
                String actual = OverlayBrowser.field(transcript.get(x.step()), x.field());
                if (!actual.equals(x.value())) {
                    found.add(where + " | " + s.name() + " | step " + x.step() + " (" + s.actions().get(x.step()) + ") " + x.field() + ": expected " + x.value() + ", was " + actual
                            + " | " + transcript.get(x.step()));
                }
            }
        }
        return found;
    }
}
