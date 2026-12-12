package dev.redspartanlabs.ashlar.showcase.cascade;

import dev.redspartanlabs.ashlar.select.SelectOption;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What the Select suites share: the fixtures (the variants of a Select the suites render), the two renderings of each (the REAL template, rendered in this process, and the FROZEN legacy
 * markup, {@code /parity/select/select-legacy.html}), the pages the scenarios run on, the snapshot that reads a Select's state the same way from either rendering, and trusted browser input.
 *
 * <p>The legacy markup is a fixture, not a rewrite of the real template's output: it is what the template rendered for each variant at commit 2b34f6d, before the migration. Every variant is
 * rendered with the name {@value #TOKEN}; {@link #markup} gives an instance its own name, which the ids of its parts are derived from. Three variants carry the Tailwind wrappers the showcase
 * puts around a Select (the navbar's skin switcher in {@code layout/page.jte} and the Filter Bar's row in {@code filter-bar.jte}), because those arbitrary-variant utilities are what the
 * Select's own rules must keep yielding to. The legacy markup's icons are the current Icon's ({@code ash-icon h-4 w-4}), and {@link IconLegacyMarkup} writes them back to the Tailwind classes
 * the Icon had before it moved, exactly as the other families do.
 *
 * <p>The snapshot never reads a class, or an attribute only one rendering has: a menu is "shown" while it is rendered (it has a layout box), the placeholder look is read from the COMPUTED
 * color of the value (muted against the trigger's own), the clear button and the error paragraph are shown while they are rendered. Colors are otherwise not part of it (the parity and pixel
 * suites own them).
 */
final class SelectBrowser {

    /** The name every variant is rendered with; a page gives each instance its own by replacing it. */
    static final String TOKEN = "zzsel";

    /** The class list the showcase's navbar puts around its skin Select ({@code layout/page.jte}). */
    static final String NAV_WRAPPER = "[&>div]:mb-0 [&_label]:sr-only [&_[data-select-trigger]]:w-auto [&_[data-select-trigger]]:max-w-36";
    /** The class list the Filter Bar puts around its controls ({@code ashlar/utilities/filter-bar.jte}). */
    static final String FILTER_BAR_WRAPPER = "flex flex-wrap items-end gap-3 [&>*]:mb-0 [&>*:not(button)]:w-full sm:[&>*:not(button)]:w-48";

    private SelectBrowser() {
    }

    // ---------------------------------------------------------------- the fixtures

    /** A variant: its parameters, and the markup the showcase puts before and after the Select (empty for most). */
    record Variant(String key, Map<String, Object> params, String before, String after) {
    }

    static final String LONG_LABEL = "Dragon fruit, also known as pitaya, which has an unusually long name for a fruit";

    private static List<SelectOption> basicOptions() {
        return List.of(SelectOption.of("apple", "Apple"), SelectOption.of("apricot", "Apricot"), SelectOption.of("banana", "Banana"),
                SelectOption.of("cherry", "Cherry").disabled(true), SelectOption.of("grape", "Grape"), SelectOption.of("lemon", "Lemon"), SelectOption.of("dragon", LONG_LABEL));
    }

    private static List<SelectOption> scrollOptions() {
        List<SelectOption> options = new ArrayList<>();
        for (int i = 1; i <= 40; i++) {
            options.add(SelectOption.of("o" + i, "Option " + i));
        }
        return options;
    }

    /** The ten skins, as the navbar's switcher lists them. */
    private static List<SelectOption> skinOptions() {
        List<SelectOption> options = new ArrayList<>();
        for (String skin : List.of("axiom", "civic", "fathom", "foundry", "harbor", "keystone", "ledger", "sterling", "summit", "veridian")) {
            options.add(SelectOption.of(skin, Character.toUpperCase(skin.charAt(0)) + skin.substring(1)));
        }
        return options;
    }

    /** Every variant the suites render, in the order the fixture file holds them. */
    static final Map<String, Variant> VARIANTS = new LinkedHashMap<>();

    static {
        add("basic", "", "", "label", "Fruit", "options", basicOptions());
        add("selected", "", "", "label", "Fruit", "options", basicOptions(), "value", "banana");
        add("longselected", "", "", "label", "Fruit", "options", basicOptions(), "value", "dragon");
        add("placeholder", "", "", "label", "Fruit", "options", basicOptions(), "placeholder", "Choose a fruit");
        add("scroll", "", "", "label", "Number", "options", scrollOptions());
        add("disabled", "", "", "label", "Fruit", "options", basicOptions(), "value", "banana", "disabled", true);
        add("disabledempty", "", "", "label", "Fruit", "options", basicOptions(), "disabled", true);
        add("required", "", "", "label", "Fruit", "options", basicOptions(), "required", true);
        add("requiredcustom", "", "", "label", "Fruit", "options", basicOptions(), "required", true, "clearable", true, "requiredMessage", "Pick a fruit from the list.");
        add("clearable", "", "", "label", "Fruit", "options", basicOptions(), "clearable", true);
        add("clearableselected", "", "", "label", "Fruit", "options", basicOptions(), "clearable", true, "value", "banana");
        add("clearabledisabled", "", "", "label", "Fruit", "options", basicOptions(), "clearable", true, "value", "banana", "disabled", true);
        add("nav", "<div class=\"" + NAV_WRAPPER + "\" data-skin-select>", "</div>", "label", "Theme", "options", skinOptions(), "placeholder", "Default");
        add("filterbar", "<div class=\"" + FILTER_BAR_WRAPPER + "\">", "</div>", "label", "Status", "options", basicOptions(), "placeholder", "Any status", "clearable", true);
        add("filterbarselected", "<div class=\"" + FILTER_BAR_WRAPPER + "\">", "</div>", "label", "Status", "options", basicOptions(), "clearable", true, "value", "banana");
    }

    private static void add(String key, String before, String after, Object... params) {
        Map<String, Object> all = OverlayBrowser.o("name", TOKEN);
        for (int i = 0; i < params.length; i += 2) {
            all.put((String) params[i], params[i + 1]);
        }
        VARIANTS.put(key, new Variant(key, all, before, after));
    }

    /** The REAL template's rendering of a variant (name {@value #TOKEN}), script tag included, inside the markup its variant has around it. */
    static String realTemplate(String key) {
        Variant v = VARIANTS.get(key);
        return v.before() + OverlayBrowser.renderComponent("select.jte", v.params()) + v.after();
    }

    private static final Pattern SECTION = Pattern.compile("<!-- ==== variant: ([a-z]+) ==== -->\n");

    /** The frozen legacy fixture text (LF line endings). */
    static String legacyFixture() throws IOException {
        return resource("/parity/select/select-legacy.html");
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

    static String resource(String name) throws IOException {
        try (InputStream in = SelectBrowser.class.getResourceAsStream(name)) {
            if (in == null) {
                throw new IOException(name + " is not on the test classpath");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
        }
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

    /** The stylesheets a rendering is shown with: the legacy markup on Ashlar's own (the Modal, Drawer and Popover around it) and the Select oracle, the real one on the application's. */
    static List<String> sheets(boolean legacyRendering) {
        return legacyRendering ? List.of(ParityFrames.ASHLAR, ParityFrames.generated("select-oracle.css")) : List.of(ParityFrames.APP);
    }

    // ---------------------------------------------------------------- the page

    static List<String> overlays(String host) {
        return switch (host) {
            case "modal" -> List.of("mo");
            case "drawer" -> List.of("dr");
            case "popmodal" -> List.of("pm");
            case "stacked" -> List.of("lo", "up");
            default -> List.of();
        };
    }

    /**
     * The body of a scenario page: a text paragraph outside, the button {@code #before}, the Select {@code c1} (in a form with a submit button, {@code #submit}, when {@code form}), the button
     * {@code #after}, all inside the host (the page itself, a Modal, a Drawer, a Popover inside a Modal, or the upper of two stacked Modals), then a tall filler so the page scrolls.
     */
    static String body(String component, String host, boolean form) {
        String control = form ? "<form id=\"f\" action=\"#\" onsubmit=\"event.preventDefault()\">" + component + "<button id=\"submit\" type=\"submit\">submit</button></form>" : component;
        String region = "<div style=\"min-height:380px\"><p id=\"out\" style=\"margin:0 0 8px\">Plain text outside the component</p><button id=\"before\" type=\"button\">before</button>"
                + "<div style=\"margin:8px 0\">" + control + "</div><button id=\"after\" type=\"button\">after</button></div>";
        StringBuilder b = new StringBuilder("<button id=\"pagebtn\" type=\"button\">page button</button> ");
        switch (host) {
            case "page" -> b.append(region);
            case "modal" -> b.append("<button id=\"open-mo\" type=\"button\" data-modal-open=\"mo\">open</button>").append(OverlayBrowser.modal("mo", "Modal", OverlayBrowser.o(), region, null));
            case "drawer" -> b.append("<button id=\"open-dr\" type=\"button\" data-drawer-open=\"dr\">open</button>").append(OverlayBrowser.drawer("dr", "Drawer", null, region, null));
            case "popmodal" -> {
                String pop = OverlayBrowser.renderComponent("popover.jte", OverlayBrowser.o("trigger", OverlayBrowser.raw("<button id=\"pop-t\" type=\"button\">Pop</button>"),
                        "content", OverlayBrowser.raw(region), "title", "Pop"));
                b.append("<button id=\"open-pm\" type=\"button\" data-modal-open=\"pm\">open</button>")
                        .append(OverlayBrowser.modal("pm", "Modal", OverlayBrowser.o("size", "Large"), "<div style=\"min-height:420px\"><div style=\"display:flex;justify-content:center\">" + pop + "</div></div>", null));
            }
            case "stacked" -> b.append("<button id=\"open-lo\" type=\"button\" data-modal-open=\"lo\">open</button>")
                    .append(OverlayBrowser.modal("lo", "Lower", OverlayBrowser.o(), "<button id=\"open-up\" type=\"button\" data-modal-open=\"up\">open upper</button>", null))
                    .append(OverlayBrowser.modal("up", "Upper", OverlayBrowser.o(), region, null));
            default -> throw new IllegalArgumentException(host);
        }
        b.append("<div style=\"height:1500px\">page</div>");
        return b.toString();
    }

    /** The in-page script: what the snapshot reads, the counters, and where a press lands. */
    static final String SCRIPT = """
            window.__changes = 0; window.__nativeChanges = 0; window.__invalids = 0; window.__errs = 0;
            document.addEventListener('change', function (e) { if (e.target.matches && e.target.matches('[data-select-input]')) { window.__changes++; } else { window.__nativeChanges++; } }, true);
            window.__busy = function () { return document.getAnimations().filter(function (a) { return a.playState === 'running' || a.playState === 'pending'; }).length; };
            document.addEventListener('invalid', function () { window.__invalids++; }, true);
            window.addEventListener('error', function () { window.__errs++; });
            function __shown(e) { return !!e && e.getClientRects().length > 0; }
            function __describe(e) {
              if (!e || e === document.body) { return 'body'; }
              if (e.matches('[data-modal-dialog],[data-drawer-panel]')) { return 'panel:' + e.closest('[data-modal],[data-drawer]').id; }
              if (e.id) { return e.id; }
              if (e.matches('[data-select-input]')) { return 'hidden-select'; }
              if (e.matches('[data-select-clear]')) { return 'clear'; }
              return e.tagName.toLowerCase();
            }
            function __label(o) { return o.querySelector('span').textContent.trim(); }
            function __a11y(root) {
              var trigger = root.querySelector('[data-select-trigger]'), menu = root.querySelector('[data-select-menu]'), p = [];
              var label = root.querySelector('label'), sel = root.querySelector('[data-select-input]'), clear = root.querySelector('[data-select-clear]');
              if (trigger.getAttribute('role') !== 'combobox') { p.push('role'); }
              if (trigger.getAttribute('aria-haspopup') !== 'listbox') { p.push('haspopup'); }
              if (trigger.getAttribute('aria-controls') !== menu.id) { p.push('controls'); }
              if (!label || label.getAttribute('for') !== trigger.id) { p.push('label-for'); }
              if (menu.getAttribute('role') !== 'listbox' || !document.getElementById(menu.getAttribute('aria-labelledby'))) { p.push('listbox'); }
              [].forEach.call(root.querySelectorAll('[data-select-option]'), function (o) {
                if (o.getAttribute('role') !== 'option' || !o.hasAttribute('aria-selected')) { p.push('option:' + o.id); }
              });
              if (sel.getAttribute('aria-hidden') !== 'true' || sel.getAttribute('tabindex') !== '-1') { p.push('hidden-select'); }
              if (root.querySelector('[data-select-status]').getAttribute('aria-live') !== 'polite') { p.push('status'); }
              if (root.querySelector('[data-select-error]').getAttribute('role') !== 'alert') { p.push('error-role'); }
              if (clear && clear.getAttribute('aria-label') !== 'Clear selection') { p.push('clear-label'); }
              return p.length ? p.join(',') : 'ok';
            }
            window.__snap = function () {
              var c = window.__cfg, root = document.querySelector('[data-select]');
              var trigger = root.querySelector('[data-select-trigger]'), menu = root.querySelector('[data-select-menu]'), sel = root.querySelector('[data-select-input]');
              var status = root.querySelector('[data-select-status]'), err = root.querySelector('[data-select-error]'), value = root.querySelector('[data-select-value]');
              var chevron = root.querySelector('[data-select-chevron]'), clear = root.querySelector('[data-select-clear]'), opts = [].slice.call(root.querySelectorAll('[data-select-option]'));
              var ms = getComputedStyle(menu), p = [];
              p.push('exp=' + trigger.getAttribute('aria-expanded'));
              p.push('menu=' + (__shown(menu) ? 'shown' : 'none'));
              p.push('act=' + (opts.filter(function (o) { return o.dataset.active === 'true'; }).map(__label).join('|') || '-'));
              p.push('chk=' + (opts.filter(function (o) { var c = o.querySelectorAll('span')[1]; return !!c && c.getClientRects().length > 0; }).map(__label).join('|') || '-'));
              p.push('sel=' + (opts.filter(function (o) { return o.getAttribute('aria-selected') === 'true'; }).map(__label).join('|') || '-'));
              p.push('val=' + (sel.value || '-'));
              p.push('text=' + (value.textContent.trim() || '-'));
              p.push('ph=' + (getComputedStyle(value).color !== getComputedStyle(trigger).color ? 'muted' : 'normal'));
              p.push('clear=' + (clear ? (__shown(clear) ? 'shown' : '-') : 'none'));
              p.push('err=' + (__shown(err) ? 'shown:' + err.textContent.trim() : '-'));
              p.push('inv=' + (trigger.getAttribute('aria-invalid') || '-'));
              p.push('desc=' + (trigger.getAttribute('aria-describedby') || '-'));
              p.push('ad=' + (trigger.getAttribute('aria-activedescendant') || '-'));
              p.push('disabled=' + trigger.disabled);
              p.push('status=' + (status.textContent.trim() || '-'));
              p.push('look=' + ms.opacity + '/' + ms.scale + '/' + getComputedStyle(chevron).rotate);
              p.push('scrolled=' + (menu.scrollTop > 8 ? 'yes' : 'no'));
              c.overlays.forEach(function (id) {
                var panel = document.getElementById(id).querySelector('[data-modal-dialog],[data-drawer-panel]');
                p.push(id + '=' + (panel.getClientRects().length > 0 ? 'shown' : 'hidden'));
              });
              if (c.pop) { p.push('popover=' + (document.getElementById('pop-t').getAttribute('aria-expanded') === 'true' ? 'open' : 'closed')); }
              p.push('focus=' + __describe(document.activeElement));
              p.push('changes=' + window.__changes);
              p.push('native=' + window.__nativeChanges);
              p.push('invalids=' + window.__invalids);
              p.push('errs=' + window.__errs);
              p.push('a11y=' + __a11y(root));
              return p.join(';');
            };
            window.__pt = function (kind) {
              var root = document.querySelector('[data-select]'), trigger = root.querySelector('[data-select-trigger]'), menu = root.querySelector('[data-select-menu]');
              function centre(r) { return (r.left + r.width / 2) + ',' + (r.top + r.height / 2); }
              var lr = menu.getBoundingClientRect(), ls = getComputedStyle(menu);
              if (kind === 'trigger') { return centre(trigger.getBoundingClientRect()); }
              if (kind === 'out') { return centre(document.getElementById('out').getBoundingClientRect()); }
              if (kind === 'clear') { var cl = root.querySelector('[data-select-clear]'); return cl ? centre(cl.getBoundingClientRect()) : 'na:no clear button'; }
              if (menu.getClientRects().length === 0) { return 'na:the menu is not rendered'; }
              var bl = parseFloat(ls.borderLeftWidth), br = parseFloat(ls.borderRightWidth);
              switch (kind) {
                case 'option': return centre(root.querySelectorAll('[data-select-option]')[1].getBoundingClientRect());
                case 'padTop': { var pt = parseFloat(ls.paddingTop); if (pt < 2) { return 'na:no top padding'; } return (lr.left + lr.width / 2) + ',' + (lr.top + parseFloat(ls.borderTopWidth) + pt / 2); }
                case 'scrollbar': {
                  var w = menu.offsetWidth - menu.clientWidth - bl - br;
                  if (w < 4) { return 'na:no classic scroll bar (' + w + 'px)'; }
                  var onLeft = menu.clientLeft > bl;
                  return (onLeft ? lr.left + bl + w / 2 : lr.right - br - w / 2) + ',' + (lr.top + lr.height * 0.8);
                }
                case 'thumb': {
                  var tw = menu.offsetWidth - menu.clientWidth - bl - br;
                  if (tw < 4) { return 'na:no classic scroll bar (' + tw + 'px)'; }
                  var tl = menu.clientLeft > bl;
                  var arrow = tw, trackLen = menu.clientHeight - 2 * arrow, thumbLen = Math.max(20, trackLen * menu.clientHeight / menu.scrollHeight);
                  return (tl ? lr.left + bl + tw / 2 : lr.right - br - tw / 2) + ',' + (lr.top + parseFloat(ls.borderTopWidth) + arrow + thumbLen / 2);
                }
                default: return 'na:unknown ' + kind;
              }
            };
            """;

    /** The page of one scenario: the host, the Select variant as the instance {@code c1}, the scripts from {@code scriptBase} ("/ashlar/js/" for the real ones). */
    static String page(boolean legacyRendering, String variant, String host, boolean form, boolean rtl, String scriptBase) throws IOException {
        StringBuilder cfg = new StringBuilder("window.__cfg={overlays:[");
        overlays(host).forEach(o -> cfg.append("'").append(o).append("',"));
        cfg.append("],pop:").append(host.equals("popmodal")).append("};");
        StringBuilder links = new StringBuilder();
        sheets(legacyRendering).forEach(href -> links.append("<link rel=\"stylesheet\" href=\"").append(href).append("\">"));
        return "<!doctype html><html data-theme=\"light\"" + (rtl ? " dir=\"rtl\"" : "") + "><head><meta charset=\"utf-8\">" + links
                + "<script>" + cfg + SCRIPT + "</script></head><body style=\"margin:8px\">"
                + OverlayBrowser.withScripts(body(markup(legacyRendering, variant, "c1"), host, form), scriptBase) + "</body></html>";
    }

    // ---------------------------------------------------------------- trusted input

    private record Key(String key, String code, int virtualKey, String text) {
    }

    private static Key key(String name) {
        return switch (name) {
            case "Escape" -> new Key("Escape", "Escape", 27, null);
            case "Tab", "Shift+Tab" -> new Key("Tab", "Tab", 9, null);
            case "Enter" -> new Key("Enter", "Enter", 13, "\r");
            case "Space" -> new Key(" ", "Space", 32, " ");
            case "ArrowDown" -> new Key("ArrowDown", "ArrowDown", 40, null);
            case "ArrowUp" -> new Key("ArrowUp", "ArrowUp", 38, null);
            case "Home" -> new Key("Home", "Home", 36, null);
            case "End" -> new Key("End", "End", 35, null);
            default -> throw new IllegalArgumentException(name);
        };
    }

    static void key(DevToolsSession cdp, String name) throws Exception {
        Key k = key(name);
        int modifiers = name.startsWith("Shift+") ? 8 : 0;
        String common = "\"key\":" + DevToolsSession.quote(k.key()) + ",\"code\":" + DevToolsSession.quote(k.code()) + ",\"windowsVirtualKeyCode\":" + k.virtualKey()
                + ",\"nativeVirtualKeyCode\":" + k.virtualKey() + ",\"modifiers\":" + modifiers;
        cdp.call("Input.dispatchKeyEvent", "{\"type\":\"rawKeyDown\"," + common + "}");
        if (k.text() != null) {
            cdp.call("Input.dispatchKeyEvent", "{\"type\":\"char\",\"text\":" + DevToolsSession.quote(k.text()) + "," + common + "}");
        }
        cdp.call("Input.dispatchKeyEvent", "{\"type\":\"keyUp\"," + common + "}");
    }

    static void type(DevToolsSession cdp, String text) throws Exception {
        for (char c : text.toCharArray()) {
            String t = String.valueOf(c);
            cdp.call("Input.dispatchKeyEvent", "{\"type\":\"keyDown\",\"text\":" + DevToolsSession.quote(t) + ",\"key\":" + DevToolsSession.quote(t) + ",\"unmodifiedText\":" + DevToolsSession.quote(t) + "}");
            cdp.call("Input.dispatchKeyEvent", "{\"type\":\"keyUp\",\"key\":" + DevToolsSession.quote(t) + "}");
            Thread.sleep(15);
        }
    }

    /** Where the centre of the element the selector finds is, once it has stopped moving. */
    static double[] centre(DevToolsSession cdp, String selector) throws Exception {
        String script = "(function(){var e=document.querySelector(" + DevToolsSession.quote(selector) + ");if(!e)return 'none';e.scrollIntoView({block:'nearest'});"
                + "var r=e.getBoundingClientRect();if(r.width===0||r.height===0)return 'invisible';return (r.left+r.width/2)+','+(r.top+r.height/2)})()";
        String c = cdp.evaluate(script);
        for (int i = 0; i < 50 && c.contains(","); i++) {
            Thread.sleep(40);
            String again = cdp.evaluate(script);
            if (again.equals(c)) {
                break;
            }
            c = again;
        }
        if (!c.contains(",")) {
            throw new IllegalStateException("cannot reach " + selector + ": " + c);
        }
        String[] xy = c.split(",");
        return new double[] {Double.parseDouble(xy[0]), Double.parseDouble(xy[1])};
    }

    private static String at(double x, double y) {
        return "\"x\":" + x + ",\"y\":" + y;
    }

    static void move(DevToolsSession cdp, double x, double y) throws Exception {
        cdp.call("Input.dispatchMouseEvent", "{\"type\":\"mouseMoved\"," + at(x, y) + ",\"button\":\"none\"}");
    }

    /** A press at a point: pressed, held for {@code holdMs}, released. */
    static void pressAt(DevToolsSession cdp, double x, double y, int holdMs) throws Exception {
        move(cdp, x, y);
        cdp.call("Input.dispatchMouseEvent", "{\"type\":\"mousePressed\"," + at(x, y) + ",\"button\":\"left\",\"buttons\":1,\"clickCount\":1}");
        if (holdMs > 0) {
            Thread.sleep(holdMs);
        }
        cdp.call("Input.dispatchMouseEvent", "{\"type\":\"mouseReleased\"," + at(x, y) + ",\"button\":\"left\",\"buttons\":0,\"clickCount\":1}");
    }

    /**
     * A person's click on an option: pressed, held for {@value #PERSON_MS}ms (tens of milliseconds is what a person's press takes), released. Pressing an option blurs the trigger, and the Select's
     * {@code focusout} handler closes the menu from a {@code setTimeout(0)}; the click that follows still chooses the option, because the menu stays in the page until its exit has finished. Unlike
     * the Combobox the Select has no revert, so the count of {@code change} events does not depend on the order of the two (it is one either way), and an immediate press ({@code iclick}) is
     * recorded too.
     */
    static void pressOption(DevToolsSession cdp, double x, double y) throws Exception {
        pressAt(cdp, x, y, PERSON_MS);
    }

    static final int PERSON_MS = 60;

    private static double[] point(DevToolsSession cdp, String kind) throws Exception {
        String pt = cdp.evaluate("window.__pt(" + DevToolsSession.quote(kind) + ")");
        if (pt.startsWith("na:")) {
            throw new IllegalStateException("cannot press " + kind + ": " + pt);
        }
        String[] xy = pt.split(",");
        return new double[] {Double.parseDouble(xy[0]), Double.parseDouble(xy[1])};
    }

    /** Presses on the thumb of the scroll bar, drags it {@code distance} pixels down and lets go. */
    static void drag(DevToolsSession cdp, int distance) throws Exception {
        double[] p = point(cdp, "thumb");
        move(cdp, p[0], p[1]);
        cdp.call("Input.dispatchMouseEvent", "{\"type\":\"mousePressed\"," + at(p[0], p[1]) + ",\"button\":\"left\",\"buttons\":1,\"clickCount\":1}");
        for (int step = 1; step <= 6; step++) {
            cdp.call("Input.dispatchMouseEvent", "{\"type\":\"mouseMoved\"," + at(p[0], p[1] + distance * step / 6.0) + ",\"button\":\"left\",\"buttons\":1}");
            Thread.sleep(40);
        }
        cdp.call("Input.dispatchMouseEvent", "{\"type\":\"mouseReleased\"," + at(p[0], p[1] + distance) + ",\"button\":\"left\",\"buttons\":0,\"clickCount\":1}");
    }

    /**
     * Runs one action. Trusted input: {@code click|sel}, {@code hclick|sel} (a person's click: see {@link #pressOption}), {@code iclick|sel} (a press released at once), {@code hover|sel},
     * {@code leave} (the pointer to the page's corner), {@code key|Name}, {@code type|text}, {@code press|kind} and {@code hold|kind|ms} (on the trigger, an option, the menu's top padding, its
     * scroll bar, the clear button or the text outside), {@code drag|px} (the scroll bar's thumb). From the page: {@code focus|id}, {@code blur}, {@code js|code}. {@code wait|ms} waits.
     */
    static void perform(DevToolsSession cdp, String action) throws Exception {
        String[] p = action.split("\\|", 3);
        switch (p[0]) {
            case "click" -> OverlayBrowser.click(cdp, p[1]);
            case "hclick" -> {
                double[] c = centre(cdp, p[1]);
                pressOption(cdp, c[0], c[1]);
            }
            case "iclick" -> {
                double[] c = centre(cdp, p[1]);
                pressAt(cdp, c[0], c[1], 0);
            }
            case "hover" -> {
                double[] c = centre(cdp, p[1]);
                move(cdp, c[0], c[1]);
            }
            case "leave" -> move(cdp, 2, 2);
            case "key" -> key(cdp, p[1]);
            case "type" -> type(cdp, p[1]);
            case "press" -> {
                double[] c = point(cdp, p[1]);
                if (p[1].equals("option")) {
                    pressOption(cdp, c[0], c[1]);
                } else {
                    pressAt(cdp, c[0], c[1], 0);
                }
            }
            case "hold" -> {
                double[] c = point(cdp, p[1]);
                pressAt(cdp, c[0], c[1], Integer.parseInt(p[2]));
            }
            case "drag" -> drag(cdp, Integer.parseInt(p[1]));
            case "focus" -> cdp.evaluate("(function(){document.getElementById(" + DevToolsSession.quote(p[1]) + ").focus();return 'ok'})()");
            case "blur" -> cdp.evaluate("(function(){if(document.activeElement)document.activeElement.blur();return 'ok'})()");
            case "js" -> cdp.evaluate("(function(){" + p[1] + ";return 'ok'})()");
            case "wait" -> Thread.sleep(Long.parseLong(p[1]));
            case "none" -> { }
            default -> throw new IllegalArgumentException(action);
        }
    }

    static String snapshot(DevToolsSession cdp) throws Exception {
        return cdp.evaluate("window.__snap()");
    }

    /** A browser whose scroll bars are the classic ones (the harness's default hides them), for the scenarios that press on one. */
    static DevToolsSession classicScrollbars(java.nio.file.Path chrome) throws Exception {
        return new DevToolsSession(profile -> {
            List<String> command = DevToolsSession.chromeCommand(chrome, profile);
            command.remove("--hide-scrollbars");
            return command;
        }, DevToolsSession.Timing.DEFAULT, Files::readAllLines);
    }

}
