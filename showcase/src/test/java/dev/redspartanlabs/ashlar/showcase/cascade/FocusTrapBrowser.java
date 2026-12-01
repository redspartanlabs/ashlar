package dev.redspartanlabs.ashlar.showcase.cascade;

import dev.redspartanlabs.ashlar.select.SelectOption;
import dev.redspartanlabs.ashlar.tabs.Tab;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The page the Modal and Drawer Tab-trap suites run ({@link FocusTrapScenarios}): one Modal and one Drawer per fixture, each rendered by the REAL templates (Modal, Drawer
 * and, where a fixture holds one, the real Select, Combobox, Date Picker, Tabs or Dropdown Menu), each opened by its own page button {@code #open-<overlay>}. A Modal's id
 * is {@code m-<fixture>} and a Drawer's {@code d-<fixture>}; the controls a fixture adds are {@code <overlay>-a}, {@code <overlay>-b} and {@code <overlay>-x} (the one under
 * test). The page has a tabbable element before the overlays (the openers) and after them ({@code #pageafter}, {@code #pageafter2}), so focus that leaves an overlay has
 * somewhere to go.
 *
 * <p>The snapshot ({@code window.__snap}) records, after every action: which overlays are shown ({@code open}), the focused element ({@code active}: an id, or
 * {@code <overlay>:close}, {@code :surface}, {@code :menu-trigger}, {@code :menu-entry}, or {@code <overlay>:<first data- attribute>}), which overlay holds it ({@code in}:
 * an overlay id or {@code page}), whether it is an element Tab may land on by the definition the trap must meet ({@code tab}: yes or no; a natively focusable element or
 * one with a tabindex of 0 or more, enabled, rendered, visible, neither inert nor aria-hidden), and the Dropdown Menu state in the open overlay ({@code menu}).
 */
final class FocusTrapBrowser {

    private FocusTrapBrowser() {
    }

    /** One fixture: its key, and whether its Modal is rendered without a close button. */
    record Fixture(String key, boolean modalWithoutClose, boolean modalOnly) {
    }

    static final List<Fixture> FIXTURES = List.of(
            new Fixture("base", false, false),
            new Fixture("trail-link", false, false),
            new Fixture("lead-link", true, false),
            new Fixture("trail-button", false, false),
            new Fixture("fieldset", false, false),
            new Fixture("inert", false, false),
            new Fixture("invisible", false, false),
            new Fixture("aria-hidden", false, false),
            new Fixture("display-none", false, false),
            new Fixture("hidden-ancestor", false, false),
            new Fixture("summary", false, false),
            new Fixture("surface", false, false),
            new Fixture("select", false, false),
            new Fixture("combobox", false, false),
            new Fixture("date", false, false),
            new Fixture("tabs", false, false),
            new Fixture("menu", false, false),
            new Fixture("menu-middle", false, false),
            // A Modal with one control and no close button; a Modal with nothing to focus (its Drawer twin has its close button alone: a Drawer always renders one).
            new Fixture("one", true, true),
            new Fixture("zero", true, false),
            new Fixture("backdrop", false, true),
            new Fixture("nest", false, false));

    private static String buttons(String p) {
        return "<button id=\"" + p + "-a\" type=\"button\">A</button> <button id=\"" + p + "-b\" type=\"button\">B</button>";
    }

    private static String menu(String p, String label) {
        gg.jte.Content items = out -> {
            OverlayBrowser.renderInto("dropdown-menu-item.jte", OverlayBrowser.o("label", "Edit", "href", "#" + p + "-edit"), out);
            OverlayBrowser.renderInto("dropdown-menu-item.jte", OverlayBrowser.o("label", "Delete", "href", "#" + p + "-delete"), out);
        };
        return "<div id=\"" + p + "-menu\">" + OverlayBrowser.renderComponent("dropdown-menu.jte", OverlayBrowser.o("label", label, "items", items)) + "</div>";
    }

    private static final List<SelectOption> OPTIONS = List.of(SelectOption.of("a", "Alpha"), SelectOption.of("b", "Beta"));

    /** The body of fixture {@code key} for overlay {@code p}. */
    static String body(String key, String p) {
        String ab = buttons(p);
        return switch (key) {
            case "base", "backdrop" -> ab;
            case "trail-link" -> ab + " <a id=\"" + p + "-x\" href=\"#" + p + "-x\" tabindex=\"-1\">Not in the Tab order</a>";
            case "lead-link" -> "<a id=\"" + p + "-x\" href=\"#" + p + "-x\" tabindex=\"-1\">Not in the Tab order</a> " + ab;
            case "trail-button" -> ab + " <button id=\"" + p + "-x\" type=\"button\" tabindex=\"-1\">Not in the Tab order</button>";
            case "fieldset" -> ab + " <fieldset disabled><button id=\"" + p + "-x\" type=\"button\">In a disabled fieldset</button></fieldset>";
            case "inert" -> ab + " <div inert><button id=\"" + p + "-x\" type=\"button\">Inert</button></div>";
            case "invisible" -> ab + " <button id=\"" + p + "-x\" type=\"button\" style=\"visibility:hidden\">Invisible</button>";
            case "aria-hidden" -> ab + " <button id=\"" + p + "-x\" type=\"button\" aria-hidden=\"true\">Hidden from assistive technology</button>";
            case "display-none" -> ab + " <button id=\"" + p + "-x\" type=\"button\" style=\"display:none\">Not displayed</button>";
            case "hidden-ancestor" -> ab + " <div hidden><button id=\"" + p + "-x\" type=\"button\">Under a hidden ancestor</button></div>";
            case "summary" -> ab + " <details><summary id=\"" + p + "-x\">More</summary><p>Details.</p></details>";
            case "surface" -> "<p id=\"" + p + "-text\">Plain text, not a control.</p> " + ab;
            case "select" -> ab + OverlayBrowser.renderComponent("select.jte", OverlayBrowser.o("name", p + "-sel", "label", "Pick", "options", OPTIONS));
            case "combobox" -> ab + OverlayBrowser.renderComponent("combobox.jte", OverlayBrowser.o("name", p + "-cb", "label", "Find", "options", OPTIONS));
            case "date" -> ab + OverlayBrowser.renderComponent("date-picker.jte", OverlayBrowser.o("name", p + "-dp", "label", "When"));
            // The tab list alone as the overlay's last content (its panels live elsewhere): the inactive tab (tabindex="-1") is then the last candidate.
            case "tabs" -> ab + OverlayBrowser.renderComponent("tabs.jte", OverlayBrowser.o("id", p + "-tabs", "tabs", List.of(Tab.of("one", "One"), Tab.of("two", "Two")),
                    "activeTab", "one", "ariaLabel", "Sections"));
            case "menu" -> ab + menu(p, "Actions");
            case "menu-middle" -> "<button id=\"" + p + "-a\" type=\"button\">A</button>" + menu(p, "Actions") + "<button id=\"" + p + "-b\" type=\"button\">B</button>";
            case "one" -> "<button id=\"" + p + "-only\" type=\"button\">Only</button>";
            case "zero" -> "<p id=\"" + p + "-text\">Nothing to focus here.</p>";
            case "nest" -> p.startsWith("m-")
                    ? ab + " <button id=\"" + p + "-open\" type=\"button\" data-drawer-open=\"d-nest\">Open the drawer</button>"
                    : ab + " <a id=\"" + p + "-x\" href=\"#" + p + "-x\" tabindex=\"-1\">Not in the Tab order</a>";
            default -> throw new IllegalArgumentException(key);
        };
    }

    /** The page body: the openers, every overlay, and the page content after them. Script tags as the templates wrote them. */
    static String scenarioBody() {
        StringBuilder openers = new StringBuilder("<a id=\"pagebefore\" href=\"#pb\">page before</a>");
        StringBuilder overlays = new StringBuilder();
        for (Fixture f : FIXTURES) {
            String m = "m-" + f.key();
            openers.append(" <button id=\"open-").append(m).append("\" type=\"button\" data-modal-open=\"").append(m).append("\">").append(m).append("</button>");
            Map<String, Object> options = new LinkedHashMap<>();
            if (f.modalWithoutClose()) {
                options.put("showCloseButton", false);
            }
            if (f.key().equals("backdrop")) {
                options.put("closeOnBackdrop", false);
            }
            overlays.append(OverlayBrowser.modal(m, "Modal " + f.key(), options, body(f.key(), m), null));
            if (!f.modalOnly()) {
                String d = "d-" + f.key();
                openers.append(" <button id=\"open-").append(d).append("\" type=\"button\" data-drawer-open=\"").append(d).append("\">").append(d).append("</button>");
                overlays.append(OverlayBrowser.drawer(d, "Drawer " + f.key(), null, body(f.key(), d), null));
            }
        }
        return openers + overlays.toString() + "<p><a id=\"pageafter\" href=\"#pa\">page after</a> <button id=\"pageafter2\" type=\"button\">page after 2</button></p>";
    }

    private static final String SNAPSHOT = """
            window.__snap = function () {
              var roots = [].slice.call(document.querySelectorAll('[data-modal],[data-drawer]'));
              var open = roots.filter(function (r) { return getComputedStyle(r).display !== 'none'; }).map(function (r) { return r.id; });
              var a = document.activeElement;
              var holder = a && a.closest ? a.closest('[data-modal-dialog],[data-drawer-panel]') : null;
              var owner = holder ? holder.closest('[data-modal],[data-drawer]').id : 'page';
              var name;
              if (!a || a === document.body) { name = 'body'; }
              else if (a.matches('[data-modal-dialog],[data-drawer-panel]')) { name = owner + ':surface'; }
              else if (a.getAttribute('aria-label') === 'Close' && holder) { name = owner + ':close'; }
              else if (a.matches('[data-dropdown-menu-trigger]')) { name = owner + ':menu-trigger'; }
              else if (a.matches('[data-dropdown-menu-item]')) { name = owner + ':menu-entry'; }
              else if (a.id) { name = a.id; }
              else {
                var hook = [].map.call(a.attributes, function (x) { return x.name; }).filter(function (n) { return n.indexOf('data-') === 0; })[0];
                name = owner + ':' + (hook || a.tagName.toLowerCase());
              }
              var tab = !!a && a !== document.body && a.tabIndex >= 0 && !a.matches(':disabled') && !a.closest('[inert],[aria-hidden="true"]')
                  && a.getClientRects().length > 0 && getComputedStyle(a).visibility === 'visible';
              var top = open.length ? document.getElementById(open[open.length - 1]) : null;
              var trigger = top ? top.querySelector('[data-dropdown-menu-trigger]') : null;
              var menu = trigger ? (trigger.getAttribute('aria-expanded') === 'true' ? 'open' : 'closed') : '-';
              return ['open=' + (open.join(',') || '-'), 'active=' + name, 'in=' + owner, 'tab=' + (tab ? 'yes' : 'no'), 'menu=' + menu].join(';');
            };
            """;

    /** The scenario page with its scripts served from {@code base} ("/ashlar/js/" for the real scripts, or a registered set). Ashlar's own stylesheet only. */
    static String scenarioPage(String base) {
        // The real Select, Combobox and Date Picker are not migrated yet: their Tailwind classes need the application stylesheet (which carries Ashlar's too).
        return "<!doctype html><html data-theme=\"light\"><head><meta charset=\"utf-8\"><link rel=\"stylesheet\" href=\"" + ParityFrames.APP + "\">"
                + "<script>" + SNAPSHOT + "</script></head><body style=\"margin:8px\">" + OverlayBrowser.withScripts(scenarioBody(), base) + "</body></html>";
    }

    /** The frozen originals (621b881) of the three overlay scripts, served together so modal.js and drawer.js import the frozen overlay.js; every other script is Ashlar's. */
    static String legacyScripts(CascadeFixtureServer server) throws IOException {
        return server.registerScriptsOverAshlar(Map.of("overlay.js", FocusTrapLegacyCharacterizationTest.original("overlay"),
                "modal.js", FocusTrapLegacyCharacterizationTest.original("modal"), "drawer.js", FocusTrapLegacyCharacterizationTest.original("drawer")));
    }

    /** Focuses an overlay's close button from the page. */
    static String focusClose(String overlay) {
        return "js:document.querySelector('#" + overlay + " [aria-label=\"Close\"]').focus()";
    }

    /** Focuses the first element the selector finds, from the page. */
    static String focusOn(String selector) {
        return "js:document.querySelector(" + OverlayBrowser.js(selector) + ").focus()";
    }
}
