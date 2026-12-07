package dev.redspartanlabs.ashlar.showcase.cascade;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Who owns an Escape while a Dropdown Menu is open (S5), across the places a menu can be: on the page, in a Popover, in a Modal, in a Drawer, in a Popover in a Modal, in a
 * Drawer over a Modal, and next to or inside another menu. A page of its own, so that the page of {@link DropdownMenuBrowser} and its scenarios stay as they were. The two
 * S5 behaviors that were recorded on that page are corrected there ({@link DropdownMenuScenarios#LEGACY_FIXED} and {@link DropdownMenuScenarios#FIXED}).
 *
 * <p>Three lists, run by the same three suites as the other Dropdown Menu scenarios: {@link #SHARED}, which the frozen legacy script and the migrated one both meet (the
 * controls: what the correction must not change, and the one limitation it leaves); {@link #LEGACY}, what the legacy script did where it was defective; and {@link #FIXED},
 * the same sequences, or ones that only the correction makes meaningful, with what the migrated script does.
 *
 * <p>User actions are trusted input. A script is used only for what a person cannot do: moving focus away or to a given element, hiding a container, activating a trigger
 * without focusing it, and, where several things must happen before a Modal or Drawer finishes closing, doing them in one task.
 */
final class DropdownMenuEscapeScenarios {

    private DropdownMenuEscapeScenarios() {
    }

    // ---------------------------------------------------------------- the page

    private static String at(int left, int top, String html) {
        return "<div style=\"position:absolute;left:" + left + "px;top:" + top + "px\">" + html + "</div>";
    }

    private static String dd(String id, String html) {
        return "<div data-dd=\"" + id + "\">" + html + "</div>";
    }

    private static String menu(String id, String label) {
        return dd(id, DropdownMenuBrowser.menu(label, null, DropdownMenuBrowser.ACTIONS));
    }

    private static String space(int height) {
        return "<div style=\"height:" + height + "px\"></div>";
    }

    private static String opener(String kind, String target) {
        return "<button id=\"open" + target + "\" type=\"button\" data-" + kind + "-open=\"" + target + "\">" + target + "</button>";
    }

    private static String popover(String triggerId, String content) {
        return OverlayBrowser.renderComponent("popover.jte", OverlayBrowser.o("trigger", OverlayBrowser.raw("<button id=\"" + triggerId + "\" type=\"button\">Pop</button>"),
                "content", OverlayBrowser.raw(content)));
    }

    private static final Pattern LIST_TAG = Pattern.compile("<div\\b[^>]*data-dropdown-menu-list[^>]*>");

    /** A menu ("no") whose list holds a focusable wrapper (#wrap) around a second menu ("ni"): the only way two menus are open at once through clicks. */
    private static String nested() {
        String outer = DropdownMenuBrowser.menu("Outer", null, "Outer one|#o1");
        String inner = "<div id=\"wrap\" tabindex=\"-1\">" + dd("ni", DropdownMenuBrowser.menu("Inner", null, "Inner one|#i1")) + "</div>";
        Matcher list = LIST_TAG.matcher(outer);
        if (!list.find()) {
            throw new IllegalStateException("no menu in " + outer);
        }
        return dd("no", outer.substring(0, list.end()) + inner + outer.substring(list.end()));
    }

    /**
     * At 1000 x 800. The first element is a Modal that is never opened and holds no menu, so that the Modal's script, and the one it shares with the Drawer, are loaded
     * before dropdown-menu.js: what the menu does about an Escape must not depend on which of them was loaded first (on {@link DropdownMenuBrowser}'s page the menu's is).
     * The Modal "up" comes before the Modal "low" in the document, so that the one opened over the other is not the later one.
     */
    static String body() {
        StringBuilder b = new StringBuilder();
        b.append(OverlayBrowser.modal("first", "Never opened", OverlayBrowser.o(), "<p>Nothing</p>", null));
        b.append(at(20, 40, menu("sa", "Standalone A")));
        b.append(at(230, 40, menu("sb", "Standalone B")));
        b.append(at(540, 40, popover("ppt", menu("pm", "In a popover"))));
        b.append(at(800, 40, "<div id=\"box\">" + menu("hb", "Boxed") + "</div>"));
        b.append(at(20, 300, nested()));
        b.append(at(700, 560, "<p id=\"text\" style=\"margin:0;padding:20px\">Plain text</p>"));
        b.append(at(20, 720, opener("modal", "one") + opener("drawer", "dr1") + opener("modal", "two") + opener("modal", "pmo") + opener("modal", "low") + opener("modal", "nce")
                + "<button id=\"pageafter\" type=\"button\">Page after</button>"));
        b.append(OverlayBrowser.modal("one", "A menu", OverlayBrowser.o("size", "Large"), "<button id=\"ofirst\" type=\"button\">First</button>" + menu("mo1", "In a modal") + space(220), null));
        b.append(OverlayBrowser.drawer("dr1", "A menu", null, "<button id=\"dfirst1\" type=\"button\">First</button>" + menu("dr", "In a drawer"), null));
        b.append(OverlayBrowser.modal("two", "Two menus", OverlayBrowser.o("size", "Large"),
                "<button id=\"tfirst\" type=\"button\">First</button>" + menu("ta", "Menu A") + space(150) + menu("tb", "Menu B") + space(150), null));
        b.append(OverlayBrowser.modal("pmo", "A menu in a popover", OverlayBrowser.o("size", "Large"),
                space(150) + "<div style=\"margin-left:300px\">" + popover("inpop", "<p style=\"margin:0 0 8px\">Popover text</p>" + menu("pim", "Deep menu")) + "</div>" + space(260), null));
        b.append(OverlayBrowser.modal("up", "Upper, earlier in the document", OverlayBrowser.o(), "<button id=\"ufirst\" type=\"button\">Upper</button>", null));
        b.append(OverlayBrowser.modal("low", "Lower", OverlayBrowser.o("size", "Large"),
                opener("drawer", "sdr") + opener("modal", "up") + menu("lm", "Lower menu") + space(200), null));
        b.append(OverlayBrowser.drawer("sdr", "Over the lower modal", null, menu("sd", "In the upper drawer"), null));
        b.append(OverlayBrowser.modal("nce", "Does not close on Escape", OverlayBrowser.o("size", "Large", "closeOnEscape", false), menu("nm", "Stays") + space(200), null));
        return b.toString();
    }

    /**
     * Before the components' scripts: a listener on the window that prevents an Escape or a Tab when the page asks it to (an application's own listener, ahead of the
     * menu's), a record of the Escapes that reach the document, and the snapshot. A menu is "open" while its trigger says aria-expanded="true" and its list is on screen,
     * "hidden" while the trigger says so and the list is not.
     */
    private static final String SNAPSHOT = """
            window.addEventListener('keydown', function (e) {
              if ((window.__veto && e.key === 'Escape') || (window.__holdTab && e.key === 'Tab')) { e.preventDefault(); }
            }, true);
            window.__seen = [];
            document.addEventListener('keydown', function (e) { if (e.key === 'Escape') { window.__seen.push(String(e.defaultPrevented)); } });
            window.__dsnap = function () {
              function onScreen(e) { return e.getClientRects().length > 0; }
              function describe(e) {
                if (!e || e === document.body) { return 'body'; }
                var dd = e.closest('[data-dd]');
                if (e.matches('[data-dropdown-menu-trigger]')) { return 'trigger:' + dd.dataset.dd; }
                if (e.matches('[data-dropdown-menu-item]')) { return 'item:' + dd.dataset.dd + ':' + e.textContent.trim(); }
                if (e.matches('[data-modal-dialog],[data-drawer-panel]')) { return 'panel:' + e.closest('[data-modal],[data-drawer]').id; }
                if (e.matches('[data-modal-close],[data-drawer-close]')) { return 'close:' + e.closest('[data-modal],[data-drawer]').id; }
                return e.id || e.tagName.toLowerCase();
              }
              var parts = [];
              document.querySelectorAll('[data-dd]').forEach(function (w) {
                var expanded = w.querySelector('[data-dropdown-menu-trigger]').getAttribute('aria-expanded') === 'true';
                var shown = onScreen(w.querySelector('[data-dropdown-menu-list]'));
                parts.push('dd:' + w.dataset.dd + '=' + (expanded ? (shown ? 'open' : 'hidden') : (shown ? 'closing' : 'closed')));
              });
              document.querySelectorAll('[data-modal],[data-drawer]').forEach(function (r) {
                parts.push('ov:' + r.id + '=' + (onScreen(r.querySelector('[data-modal-dialog],[data-drawer-panel]')) ? (r.dataset.state === 'closed' ? 'closing' : 'shown') : 'hidden'));
              });
              ['ppt', 'inpop'].forEach(function (id) { parts.push('pop:' + id + '=' + (document.getElementById(id).getAttribute('aria-expanded') === 'true' ? 'open' : 'closed')); });
              parts.push('active=' + describe(document.activeElement));
              parts.push('scroll=' + Math.round(window.scrollY));
              parts.push('note=' + (window.__note || '-'));
              parts.push('seen=' + (window.__seen.join(',') || 'none'));
              window.__seen = [];
              return parts.join(';');
            };
            """;

    /** The page with the given script set ("/ashlar/js/" for the real scripts), in the migrated or the legacy rendering of the menus. */
    static String page(boolean legacyRendering, String scriptBase) throws IOException {
        String body = body();
        if (legacyRendering) {
            body = DropdownMenuBrowser.legacy(body);
        }
        StringBuilder links = new StringBuilder();
        DropdownMenuBrowser.sheets(legacyRendering).forEach(href -> links.append("<link rel=\"stylesheet\" href=\"").append(href).append("\">"));
        return "<!doctype html><html data-theme=\"light\"><head><meta charset=\"utf-8\">" + links + "<script>" + SNAPSHOT + "</script></head>"
                + "<body style=\"margin:0;font-family:Arial,Helvetica,sans-serif;font-size:16px\">" + OverlayBrowser.withScripts(body, scriptBase) + "</body></html>";
    }

    // ---------------------------------------------------------------- building scenarios

    private static OverlayScenarios.Expect e(int step, String field, String value) {
        return new OverlayScenarios.Expect(step, field, value);
    }

    private static DropdownMenuScenarios.Scenario s(String name, List<String> actions, OverlayScenarios.Expect... expects) {
        return new DropdownMenuScenarios.Scenario(name, actions, List.of(expects));
    }

    /** The actions of {@code first}, then {@code then}. */
    private static List<String> then(List<String> first, String... then) {
        List<String> all = new ArrayList<>(first);
        all.addAll(List.of(then));
        return all;
    }

    private static String script(String dd) {
        return "js:document.querySelector('[data-dd=\"" + dd + "\"] [data-dropdown-menu-trigger]').click()";
    }

    private static String focusDialog(String overlay) {
        return "js:document.querySelector('#" + overlay + " [data-modal-dialog]').focus()";
    }

    private static final String ESCAPE_ON_BODY = "document.body.dispatchEvent(new KeyboardEvent('keydown',{key:'Escape',bubbles:true,cancelable:true}));";

    private static String trigger(String dd) {
        return "var t=document.querySelector('[data-dd=\"" + dd + "\"] [data-dropdown-menu-trigger]');";
    }

    /** In one task: close the overlay by its close button, and, while it is still on screen, open the lower Modal's menu, take focus away and press Escape. */
    private static String whileClosing(String closeButton) {
        return "js:document.querySelector('" + closeButton + "').click();" + trigger("lm") + "t.click();document.activeElement.blur();" + ESCAPE_ON_BODY
                + "window.__note=t.getAttribute('aria-expanded')";
    }

    // Openings, observed once settled. Each is four actions: steps 0 to 3.
    private static final List<String> MODAL = List.of("click:#openone", "wait:400", "ctrig:mo1", "wait:250");
    private static final List<String> MODAL_KEYBOARD = List.of("click:#openone", "wait:400", "ftrig:mo1", "key:Enter", "wait:250");
    private static final List<String> DRAWER = List.of("click:#opendr1", "wait:400", "ctrig:dr", "wait:250");
    private static final List<String> PAGE_POPOVER = List.of("click:#ppt", "wait:250", "ctrig:pm", "wait:250");
    // Six actions: steps 0 to 5.
    private static final List<String> STACKED = List.of("click:#openlow", "wait:400", "click:#opensdr", "wait:400", "ctrig:sd", "wait:250");
    private static final List<String> DEEP = List.of("click:#openpmo", "wait:400", "click:#inpop", "wait:250", "ctrig:pim", "wait:250");

    private static final String[] THREE_ESCAPES = {"key:Escape", "settle", "key:Escape", "settle", "key:Escape", "settle"};
    private static final String[] TWO_ESCAPES = {"key:Escape", "settle", "key:Escape", "settle"};

    // ---------------------------------------------------------------- shared: controls, the same for the legacy and the migrated script

    static final List<DropdownMenuScenarios.Scenario> SHARED = List.of(
            s("control: with focus in the menu, a Drawer over a Modal closes menu, Drawer and Modal, one on each Escape (keyboard)",
                    then(List.of("click:#openlow", "wait:400", "click:#opensdr", "wait:400", "ftrig:sd", "key:Enter", "wait:250"), THREE_ESCAPES),
                    e(6, "dd:sd", "open"), e(8, "dd:sd", "closed"), e(8, "ov:sdr", "shown"), e(8, "ov:low", "shown"), e(8, "seen", "none"), e(10, "ov:sdr", "hidden"),
                    e(10, "ov:low", "shown"), e(12, "ov:low", "hidden")),
            s("control: with focus in the menu, a Popover in a Modal closes menu, Popover and Modal, one on each Escape",
                    then(DEEP, THREE_ESCAPES),
                    e(5, "dd:pim", "open"), e(7, "dd:pim", "closed"), e(7, "pop:inpop", "open"), e(7, "ov:pmo", "shown"), e(7, "seen", "none"), e(9, "pop:inpop", "closed"),
                    e(9, "ov:pmo", "shown"), e(11, "ov:pmo", "hidden")),
            s("control: from the menu's dialog surface, Shift+Tab to its own trigger keeps the menu open, and Escape closes it",
                    then(MODAL, focusDialog("one"), "wait:100", "key:Shift+Tab", "settle", "key:Escape", "settle"),
                    e(7, "dd:mo1", "open"), e(7, "active", "trigger:mo1"), e(9, "dd:mo1", "closed"), e(9, "ov:one", "shown")),
            s("control: a closed menu takes no Escape: with focus taken away, the next one closes the Modal",
                    then(MODAL, "key:Escape", "settle", "blur", "key:Escape", "settle"),
                    e(5, "dd:mo1", "closed"), e(8, "ov:one", "hidden")),
            s("control: a closing menu takes no Escape either (closed, focus taken away and Escape in one task)",
                    then(MODAL, "js:" + trigger("mo1") + "t.click();document.activeElement.blur();" + ESCAPE_ON_BODY, "settle"),
                    e(3, "dd:mo1", "open"), e(5, "dd:mo1", "closed"), e(5, "ov:one", "hidden")),
            s("control: an Escape the application has already prevented is left alone",
                    then(MODAL, "blur", "js:window.__veto=true", "key:Escape", "settle"),
                    e(7, "dd:mo1", "open"), e(7, "ov:one", "shown")),
            s("control: a menu behind an upper Modal leaves the Escape to it, wherever that Modal is in the document",
                    List.of("click:#openlow", "wait:400", "click:#openup", "wait:400", script("lm"), "wait:250", "blur", "wait:100", "key:Escape", "settle"),
                    e(7, "dd:lm", "open"), e(7, "active", "body"), e(9, "ov:up", "hidden"), e(9, "ov:low", "shown")),
            s("control: a menu behind an upper Drawer leaves the Escape to it",
                    List.of("click:#openlow", "wait:400", "click:#opensdr", "wait:400", script("lm"), "wait:250", "blur", "wait:100", "key:Escape", "settle"),
                    e(7, "dd:lm", "open"), e(7, "active", "body"), e(9, "ov:sdr", "hidden"), e(9, "ov:low", "shown")),
            s("control: a menu behind a Modal that is still closing leaves the Escape alone, as the Modal keeps the keyboard until it is hidden",
                    List.of("click:#openlow", "wait:400", "click:#openup", "wait:400", whileClosing("#up [data-modal-close]"), "settle"),
                    e(4, "note", "true"), e(5, "ov:up", "hidden"), e(5, "ov:low", "shown")),
            s("known limitation (S5): a menu opened by a script while focus stays on another control does not get the Escape, and its Modal leaves it to the menu",
                    List.of("click:#openone", "wait:400", script("mo1"), "wait:250", "key:Escape", "settle"),
                    e(3, "dd:mo1", "open"), e(3, "active", "close:one"), e(5, "dd:mo1", "open"), e(5, "ov:one", "shown")));

    // ---------------------------------------------------------------- the legacy outcomes

    static final List<DropdownMenuScenarios.Scenario> LEGACY = List.of(
            s("legacy (S5): in a Drawer, after a press on the menu's padding, Escape closes neither", then(DRAWER, "cpad:dr", "wait:100", "key:Escape", "settle", "key:Escape", "settle"),
                    e(5, "active", "panel:dr1"), e(9, "dd:dr", "open"), e(9, "ov:dr1", "shown")),
            s("legacy (S5): in a Modal, after a keyboard open and a press on the padding, Escape closes neither",
                    then(MODAL_KEYBOARD, "cpad:mo1", "wait:100", "key:Escape", "settle", "key:Escape", "settle"),
                    e(6, "active", "panel:one"), e(10, "dd:mo1", "open"), e(10, "ov:one", "shown")),
            s("legacy (S5): in a Drawer over a Modal, after a press on the padding, Escape closes nothing",
                    then(STACKED, "cpad:sd", "wait:100", "key:Escape", "settle", "key:Escape", "settle", "key:Escape", "settle"),
                    e(13, "dd:sd", "open"), e(13, "ov:sdr", "shown"), e(13, "ov:low", "shown")),
            s("legacy (S5): in a page Popover, after a press on the padding, Escape closes the Popover around the menu first",
                    then(PAGE_POPOVER, "cpad:pm", "wait:100", "key:Escape", "settle"),
                    e(5, "active", "body"), e(7, "pop:ppt", "closed"), e(7, "dd:pm", "hidden")),
            // The legacy menu does not hold the press, so focus goes to the dialog around the Popover. That press used to close the Popover as well (popover.js read the
            // focus moving to the dialog as leaving, issue #45); the Popover now stays open, and the first Escape closes it instead. What this scenario is for is unchanged: the
            // legacy menu is left expanded, off screen, and the Modal leaves it the Escape, so the Modal ignores them.
            s("legacy (S5): in a Popover in a Modal, a press on the padding leaves focus on the dialog, the first Escape closes the Popover and strands the menu, and the Modal then ignores Escape with no menu on screen",
                    then(DEEP, "cpad:pim", "wait:250", "key:Escape", "settle", "key:Escape", "settle"),
                    e(7, "pop:inpop", "open"), e(7, "dd:pim", "open"), e(7, "active", "panel:pmo"), e(9, "pop:inpop", "closed"), e(9, "dd:pim", "hidden"),
                    e(11, "dd:pim", "hidden"), e(11, "ov:pmo", "shown")),
            s("legacy (S5): in a Modal, after a press on the padding, Tab leaves the menu open and Escape dead",
                    then(MODAL, "cpad:mo1", "wait:100", "key:Tab", "settle", "key:Escape", "settle"),
                    e(7, "dd:mo1", "open"), e(9, "dd:mo1", "open"), e(9, "ov:one", "shown")),
            s("legacy (S5): on the page, with focus taken away, Escape leaves the menu open", List.of("ctrig:sa", "wait:250", "blur", "key:Escape", "settle"),
                    e(4, "dd:sa", "open")),
            s("legacy (S5): in a Drawer, with focus taken away, Escape closes neither", then(DRAWER, "blur", "wait:100", "key:Escape", "settle"),
                    e(7, "dd:dr", "open"), e(7, "ov:dr1", "shown")),
            s("legacy (S5): in a page Popover, with focus taken away, Escape closes the Popover around the menu first", then(PAGE_POPOVER, "blur", "wait:100", "key:Escape", "settle"),
                    e(7, "pop:ppt", "closed"), e(7, "dd:pm", "hidden")),
            s("legacy (S5): in a Popover in a Modal, with focus taken away, the Popover closes first and the Modal then ignores Escape",
                    then(DEEP, "blur", "wait:100", "key:Escape", "settle", "key:Escape", "settle"),
                    e(9, "pop:inpop", "closed"), e(9, "dd:pim", "hidden"), e(11, "ov:pmo", "shown")),
            s("legacy (S5): in a Drawer over a Modal, with focus taken away, Escape closes nothing", then(STACKED, "blur", "wait:100", "key:Escape", "settle"),
                    e(9, "dd:sd", "open"), e(9, "ov:sdr", "shown")),
            s("legacy (S5): with focus moved to another control by a script, the menu stays open and Escape is dead", then(MODAL, "focus:ofirst", "settle", "key:Escape", "settle"),
                    e(5, "dd:mo1", "open"), e(7, "ov:one", "shown")),
            s("legacy (S5): on the page, focus moved to another control leaves the menu open", List.of("ctrig:sa", "wait:250", "focus:pageafter", "settle"),
                    e(3, "dd:sa", "open"), e(3, "active", "pageafter")),
            s("legacy (S5): two menus in a Modal can both be open, and Escape then stops at the first",
                    then(List.of("click:#opentwo", "wait:400", "ctrig:ta", "wait:250"), focusDialog("two"), "key:Shift+Tab", "settle", "key:Enter", "wait:250", "key:Escape", "settle",
                            "key:Escape", "settle"),
                    e(8, "dd:ta", "open"), e(8, "dd:tb", "open"), e(12, "dd:ta", "open"), e(12, "ov:two", "shown")),
            s("legacy (S5): after the Popover around a menu has closed, the Modal still leaves the Escape to the menu nobody can see",
                    then(DEEP, focusDialog("pmo"), "settle", "key:Escape", "settle"),
                    e(7, "pop:inpop", "closed"), e(7, "dd:pim", "hidden"), e(9, "dd:pim", "hidden"), e(9, "ov:pmo", "shown")),
            s("legacy (S5): a menu in a hidden container stays expanded after an Escape", List.of("ctrig:hb", "wait:250", "blur", "js:document.getElementById('box').hidden=true",
                    "wait:100", "key:Escape", "settle"), e(6, "dd:hb", "hidden")),
            s("legacy (S5): a menu in a Modal does nothing with an Escape while a Drawer over it is closing",
                    List.of("click:#openlow", "wait:400", "click:#opensdr", "wait:400", whileClosing("#sdr [data-drawer-close]"), "settle"), e(4, "note", "true")),
            s("legacy (S5): a menu opened by a script while focus is nowhere does not get the Escape",
                    List.of("click:#openone", "wait:400", "blur", script("mo1"), "wait:250", "key:Escape", "settle"), e(6, "dd:mo1", "open"), e(6, "ov:one", "shown")),
            s("legacy (S5): in a Modal that does not close on Escape, with focus taken away, the menu cannot be closed by Escape",
                    List.of("click:#opennce", "wait:400", "ctrig:nm", "wait:250", "blur", "key:Escape", "settle"), e(6, "dd:nm", "open")),
            s("legacy (S5): two page menus opened without a click reaching the page both stay open through Escape",
                    List.of("ctrig:sa", "wait:250", "blur", "js:document.querySelector('[data-dd=\"sb\"] [data-dropdown-menu-trigger]').dispatchEvent(new MouseEvent('click'))",
                            "wait:250", "key:Escape", "settle"), e(6, "dd:sa", "open"), e(6, "dd:sb", "open")));

    // ---------------------------------------------------------------- the correction

    private static String quietClick(String dd) {
        return "js:document.querySelector('[data-dd=\"" + dd + "\"] [data-dropdown-menu-trigger]').dispatchEvent(new MouseEvent('click'))";
    }

    static final List<DropdownMenuScenarios.Scenario> FIXED = List.of(
            // C6: a press on a part of the menu that takes no focus leaves focus where it was.
            s("S5: in a Drawer, a press on the menu's padding leaves focus on the trigger, and Escape closes the menu, then the Drawer",
                    then(DRAWER, "cpad:dr", "wait:100", "key:Escape", "settle", "key:Escape", "settle"),
                    e(5, "active", "trigger:dr"), e(5, "dd:dr", "open"), e(7, "dd:dr", "closed"), e(7, "ov:dr1", "shown"), e(9, "ov:dr1", "hidden")),
            s("S5: in a Modal, after a keyboard open, a press on the padding leaves focus on the entry, and Escape closes the menu, then the Modal",
                    then(MODAL_KEYBOARD, "cpad:mo1", "wait:100", "key:Escape", "settle", "key:Escape", "settle"),
                    e(6, "active", "item:mo1:Edit"), e(8, "dd:mo1", "closed"), e(8, "active", "trigger:mo1"), e(8, "ov:one", "shown"), e(10, "ov:one", "hidden")),
            s("S5: a press on the menu's bottom padding is held the same way", then(MODAL, "cpadb:mo1", "wait:100", "key:Escape", "settle", "key:Escape", "settle"),
                    e(5, "active", "trigger:mo1"), e(5, "dd:mo1", "open"), e(7, "dd:mo1", "closed"), e(7, "ov:one", "shown"), e(9, "ov:one", "hidden")),
            s("S5: in a Drawer over a Modal, after a press on the padding, each Escape closes one layer",
                    then(STACKED, "cpad:sd", "wait:100", "key:Escape", "settle", "key:Escape", "settle", "key:Escape", "settle"),
                    e(7, "active", "trigger:sd"), e(9, "dd:sd", "closed"), e(9, "ov:sdr", "shown"), e(11, "ov:sdr", "hidden"), e(11, "ov:low", "shown"), e(13, "ov:low", "hidden")),
            s("S5: in a page Popover, a press on the padding keeps both open, and Escape closes the menu, then the Popover",
                    then(PAGE_POPOVER, "cpad:pm", "wait:100", "key:Escape", "settle", "key:Escape", "settle"),
                    e(5, "active", "trigger:pm"), e(5, "pop:ppt", "open"), e(7, "dd:pm", "closed"), e(7, "pop:ppt", "open"), e(9, "pop:ppt", "closed")),
            s("S5: in a Popover in a Modal, a press on the padding keeps all three, and each Escape closes one",
                    then(DEEP, "cpad:pim", "wait:250", "key:Escape", "settle", "key:Escape", "settle", "key:Escape", "settle"),
                    e(7, "pop:inpop", "open"), e(7, "dd:pim", "open"), e(7, "active", "trigger:pim"), e(9, "dd:pim", "closed"), e(9, "pop:inpop", "open"), e(11, "pop:inpop", "closed"),
                    e(11, "ov:pmo", "shown"), e(13, "ov:pmo", "hidden")),
            s("S5: in a Modal, after a press on the padding, Tab closes the menu as from its trigger, and Escape closes the Modal",
                    then(MODAL, "cpad:mo1", "wait:100", "key:Tab", "settle", "key:Escape", "settle"),
                    e(7, "dd:mo1", "closed"), e(7, "active", "close:one"), e(9, "ov:one", "hidden")),
            s("S5: in a Modal, after a press on the padding, Shift+Tab closes the menu as from its trigger, and Escape closes the Modal",
                    then(MODAL, "cpad:mo1", "wait:100", "key:Shift+Tab", "settle", "key:Escape", "settle"),
                    e(7, "dd:mo1", "closed"), e(7, "active", "ofirst"), e(9, "ov:one", "hidden")),
            // C2 and C8: focus parked around the menu.
            s("S5: on the page, with focus taken away, Escape closes the menu, gives focus back to the trigger and goes no further",
                    List.of("ctrig:sa", "wait:250", "blur", "key:Escape", "settle"),
                    e(2, "active", "body"), e(2, "dd:sa", "open"), e(3, "seen", "none"), e(4, "dd:sa", "closed"), e(4, "active", "trigger:sa")),
            s("S5: in a Drawer, with focus taken away, the first Escape closes only the menu and the second the Drawer",
                    then(DRAWER, "blur", "wait:100", "key:Escape", "settle", "key:Escape", "settle"),
                    e(7, "dd:dr", "closed"), e(7, "ov:dr1", "shown"), e(7, "active", "trigger:dr"), e(9, "ov:dr1", "hidden")),
            s("S5: in a page Popover, with focus taken away, the first Escape closes only the menu and the second the Popover",
                    then(PAGE_POPOVER, "blur", "wait:100", "key:Escape", "settle", "key:Escape", "settle"),
                    e(7, "dd:pm", "closed"), e(7, "pop:ppt", "open"), e(7, "active", "trigger:pm"), e(9, "pop:ppt", "closed")),
            s("S5: in a Popover in a Modal, with focus taken away, each Escape closes one: menu, Popover, Modal",
                    then(DEEP, "blur", "wait:100", "key:Escape", "settle", "key:Escape", "settle", "key:Escape", "settle"),
                    e(9, "dd:pim", "closed"), e(9, "pop:inpop", "open"), e(9, "ov:pmo", "shown"), e(11, "pop:inpop", "closed"), e(11, "ov:pmo", "shown"), e(13, "ov:pmo", "hidden")),
            s("S5: in a Drawer over a Modal, with focus taken away, each Escape closes one: menu, Drawer, Modal",
                    then(STACKED, "blur", "wait:100", "key:Escape", "settle", "key:Escape", "settle", "key:Escape", "settle"),
                    e(9, "dd:sd", "closed"), e(9, "ov:sdr", "shown"), e(11, "ov:sdr", "hidden"), e(11, "ov:low", "shown"), e(13, "ov:low", "hidden")),
            s("S5: in a Modal that does not close on Escape, with focus taken away, Escape closes the menu and the Modal stays",
                    List.of("click:#opennce", "wait:400", "ctrig:nm", "wait:250", "blur", "key:Escape", "settle", "key:Escape", "settle"),
                    e(6, "dd:nm", "closed"), e(6, "ov:nce", "shown"), e(8, "ov:nce", "shown")),
            // C5 and C4: around the menu is not away from it; anywhere else is.
            s("S5: focus moved to the dialog around the menu leaves it open, and Escape closes it first",
                    then(MODAL, focusDialog("one"), "wait:100", "key:Escape", "settle"),
                    e(5, "active", "panel:one"), e(5, "dd:mo1", "open"), e(7, "dd:mo1", "closed"), e(7, "ov:one", "shown"), e(7, "active", "trigger:mo1")),
            s("S5: focus moved to another control closes the menu and stays there, and Escape closes the Modal", then(MODAL, "focus:ofirst", "settle", "key:Escape", "settle"),
                    e(5, "dd:mo1", "closed"), e(5, "active", "ofirst"), e(7, "ov:one", "hidden")),
            s("S5: on the page, focus moved to another control closes the menu and stays there", List.of("ctrig:sa", "wait:250", "focus:pageafter", "settle"),
                    e(3, "dd:sa", "closed"), e(3, "active", "pageafter")),
            s("S5: from a dialog with focus taken away, Tab to another control closes the menu, and Escape closes the Modal",
                    then(MODAL, "blur", "wait:100", "key:Tab", "settle", "key:Escape", "settle"),
                    e(7, "dd:mo1", "closed"), e(7, "active", "close:one"), e(9, "ov:one", "hidden")),
            s("S5: in a Modal, opening a second menu from the keyboard closes the first, and each Escape closes one layer",
                    then(List.of("click:#opentwo", "wait:400", "ctrig:ta", "wait:250"), focusDialog("two"), "key:Shift+Tab", "settle", "key:Enter", "wait:250", "key:Escape", "settle",
                            "key:Escape", "settle"),
                    e(6, "dd:ta", "closed"), e(6, "active", "trigger:tb"), e(8, "dd:tb", "open"), e(10, "dd:tb", "closed"), e(10, "ov:two", "shown"), e(12, "ov:two", "hidden")),
            // C7: a menu that is not on screen owns nothing.
            s("S5: after the Popover around a menu has closed, the next Escape drops the menu's open state and closes the Modal",
                    then(DEEP, focusDialog("pmo"), "settle", "key:Escape", "settle"),
                    e(7, "pop:inpop", "closed"), e(7, "dd:pim", "hidden"), e(9, "dd:pim", "closed"), e(9, "ov:pmo", "hidden")),
            s("S5: a menu in a hidden container is dropped on the next Escape, which is neither used up nor prevented, and focus is not moved",
                    List.of("ctrig:hb", "wait:250", "blur", "js:document.getElementById('box').hidden=true", "wait:100", "key:Escape", "settle"),
                    e(4, "dd:hb", "hidden"), e(5, "seen", "false"), e(6, "dd:hb", "closed"), e(6, "active", "body")),
            // C3: only the Modal or Drawer on top.
            s("S5: a menu in a Modal takes the Escape while a Drawer over it is closing, as that Drawer has given up the keyboard",
                    List.of("click:#openlow", "wait:400", "click:#opensdr", "wait:400", whileClosing("#sdr [data-drawer-close]"), "settle"),
                    e(4, "note", "false"), e(5, "dd:lm", "closed"), e(5, "ov:low", "shown"), e(5, "ov:sdr", "hidden")),
            s("S5: a menu behind an upper Modal closes when that Modal gives focus back below",
                    List.of("click:#openlow", "wait:400", "click:#openup", "wait:400", script("lm"), "wait:250", "blur", "wait:100", "key:Escape", "settle"),
                    e(9, "ov:up", "hidden"), e(9, "dd:lm", "closed")),
            s("S5: a menu opened by a script while focus is nowhere gets the Escape",
                    List.of("click:#openone", "wait:400", "blur", script("mo1"), "wait:250", "key:Escape", "settle"), e(6, "dd:mo1", "closed"), e(6, "ov:one", "shown")),
            // C2: no scrolling.
            s("S5: giving focus back after such an Escape does not scroll the page",
                    List.of("ctrig:sa", "wait:250", "blur", "js:document.body.insertAdjacentHTML('beforeend','<div style=\"height:3000px\"></div>');window.scrollTo(0,400)", "wait:100",
                            "key:Escape", "settle"),
                    e(4, "scroll", "400"), e(6, "dd:sa", "closed"), e(6, "active", "trigger:sa"), e(6, "scroll", "400")),
            // C8: several menus.
            s("S5: of two menus with focus around both, one Escape closes only the one opened last, and the next the other",
                    List.of("ctrig:sa", "wait:250", "blur", quietClick("sb"), "wait:250", "key:Escape", "settle", "key:Escape", "settle"),
                    e(4, "dd:sa", "open"), e(4, "dd:sb", "open"), e(6, "dd:sb", "closed"), e(6, "dd:sa", "open"), e(6, "active", "body"), e(8, "dd:sa", "closed"),
                    e(8, "active", "trigger:sa")),
            s("S5: the order is that of opening, not of the document",
                    List.of("ctrig:sb", "wait:250", "blur", quietClick("sa"), "wait:250", "key:Escape", "settle", "key:Escape", "settle"),
                    e(6, "dd:sa", "closed"), e(6, "dd:sb", "open"), e(8, "dd:sb", "closed"), e(8, "active", "trigger:sb")),
            s("S5: of a menu inside another, with focus taken away, the inner one closes first and then the outer",
                    List.of("ctrig:no", "wait:250", "ctrig:ni", "wait:250", "blur", "key:Escape", "settle", "key:Escape", "settle"),
                    e(3, "dd:no", "open"), e(3, "dd:ni", "open"), e(6, "dd:ni", "closed"), e(6, "dd:no", "open"), e(6, "active", "trigger:ni"), e(8, "dd:no", "closed"),
                    e(8, "active", "trigger:no")),
            s("S5: with focus inside the outer menu but around the inner one, the Escape is the outer menu's",
                    List.of("ctrig:no", "wait:250", "ctrig:ni", "wait:250", "focus:wrap", "wait:100", "key:Escape", "settle"),
                    e(5, "dd:ni", "open"), e(7, "dd:no", "closed"), e(7, "active", "trigger:no")),
            // S3's own handler, apart from what a focus move now does as well.
            s("S3 on its own: a Tab keydown on the trigger closes the menu even when focus does not move",
                    List.of("ctrig:sa", "wait:250", "js:window.__holdTab=true", "key:Tab", "settle"), e(4, "dd:sa", "closed"), e(4, "active", "trigger:sa")),
            s("S3 on its own: in a Modal, a Tab keydown on a menu's trigger closes it even when focus does not move",
                    List.of("click:#opentwo", "wait:400", "ctrig:ta", "wait:250", "js:window.__holdTab=true", "key:Tab", "settle"),
                    e(6, "dd:ta", "closed"), e(6, "active", "trigger:ta"), e(6, "ov:two", "shown")));
}
