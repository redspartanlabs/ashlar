package dev.redspartanlabs.ashlar.showcase.cascade;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The behavior scenarios of Toast and Toast Region, shared by {@link ToastBehaviourTest} (legacy markup with the frozen legacy script against the migrated markup with the real script),
 * {@link ToastLegacyCharacterizationTest} (what the frozen legacy script did, written down before the migration) and {@link ToastMutationTest} (each rule of the script broken on purpose).
 *
 * <p>A page is what the showcase gives a Toast: a Toast Region (rendered by the real template, with a pre-rendered toast for each name the scenario lists, and the five templates
 * {@code showToast()} clones), a row of {@code data-toast-trigger} buttons that create toasts the way the showcase's own buttons do, a {@code data-toast-show} button for a pre-rendered
 * hidden toast, a button before the region and one after it, and {@code toast.js} as a module. Time is the real clock (the timers are the script's own): every wait leaves a wide margin
 * either side of the moment it is waiting for. Input is TRUSTED (real key events, real mouse moves, presses and releases at element centers).
 *
 * <p>A snapshot is read after every step: for every toast in document order, {@code id=state/TMX/x/style} (T, M and X say the title, the message and the close button are there and displayed; x
 * is the distance of its left edge from the right edge of the viewport (the region is anchored there), {@code ~} while a transition runs, which is when no position is a fact, or {@code -} for a toast that is not displayed; style is the toast's own inline style, which is what a swipe writes), what the two
 * announcers hold, which element has focus, and how many errors the page threw.
 */
final class ToastScenarios {

    private ToastScenarios() {
    }

    /** One input and the fragments of the snapshot it must produce (written from what a toast is for, not from either rendering's output). */
    record Step(String action, String... fragments) {
    }

    /** A scenario: the pre-rendered toasts on the page (by name), the emulated reduced-motion preference, and the steps. */
    record Scenario(String name, List<String> toasts, boolean reducedMotion, List<Step> steps) {
    }

    private static Step step(String action, String... fragments) {
        return new Step(action, fragments);
    }

    static final String ACT = "<button type=\"button\" id=\"act\" data-toast-dismiss>Undo</button>";

    /** The pre-rendered toasts a scenario can ask for. */
    static String toast(String name) {
        return switch (name) {
            case "persist" -> ToastBrowser.toast("persist", new ToastBrowser.Spec("danger", "Save failed", "Persistent: no duration, close button forced.", true, true, null, null));
            case "persist2" -> ToastBrowser.toast("persist2", new ToastBrowser.Spec("warning", "Second", "Also persistent.", true, true, 0, null));
            case "timed" -> ToastBrowser.toast("timed", new ToastBrowser.Spec("info", "Timed", "Dismisses itself.", true, true, 1400, null));
            case "long" -> ToastBrowser.toast("long", new ToastBrowser.Spec("info", "Long", "Dismisses itself, later.", true, true, 2500, null));
            case "mid" -> ToastBrowser.toast("mid", new ToastBrowser.Spec("info", "Mid", "Dismisses itself after two seconds.", true, true, 2000, null));
            case "noclose" -> ToastBrowser.toast("noclose", new ToastBrowser.Spec("neutral", "No close", "Timed, no close button, one action.", true, false, 600000, ACT));
            case "latent" -> ToastBrowser.toast("latent", new ToastBrowser.Spec("success", "Latent", "Shown by a button.", false, true, 700, null));
            default -> throw new IllegalArgumentException(name);
        };
    }

    private static final String TRIGGERS = "<button type=\"button\" id=\"trig-full\" data-toast-trigger data-toast-variant=\"success\" data-toast-title=\"Saved\" data-toast-message=\"Your changes were saved.\" data-toast-duration=\"700\">full</button> "
            + "<button type=\"button\" id=\"trig-title\" data-toast-trigger data-toast-variant=\"info\" data-toast-title=\"Only a title\" data-toast-duration=\"600000\">title</button> "
            + "<button type=\"button\" id=\"trig-message\" data-toast-trigger data-toast-variant=\"danger\" data-toast-message=\"Only a message.\">message</button> "
            + "<button type=\"button\" id=\"trig-nodismiss\" data-toast-trigger data-toast-variant=\"neutral\" data-toast-title=\"Fixed\" data-toast-message=\"No close button.\" data-toast-duration=\"600000\" data-toast-dismissible=\"false\">fixed</button> "
            + "<button type=\"button\" id=\"trig-error\" data-toast-trigger data-toast-variant=\"danger\" data-toast-title=\"Failed\" data-toast-message=\"It broke\">error</button> "
            + "<button type=\"button\" id=\"show-latent\" data-toast-show=\"latent\">show</button>";

    static List<Scenario> all() {
        List<Scenario> s = new ArrayList<>();
        s.add(new Scenario("a timed toast dismisses itself after its duration and a persistent one stays", List.of("persist", "timed"), false, List.of(
                step("none", "persist=open/TMX", "timed=open/TMX", "errs=0;"),
                step("wait|250", "timed=open/TMX"),
                step("wait|1500", "persist=open/TMX", "timed=hidden/TMX"),
                step("settle", "persist=open/TMX", "timed=hidden/"))));
        s.add(new Scenario("hovering pauses the timer and leaving it resumes for at least a second", List.of("long"), false, List.of(
                step("hover|#long", "long=open/TMX"),
                step("wait|3000", "long=open/TMX"),
                step("unhover", "long=open/TMX"),
                step("wait|600", "long=open/TMX"),
                step("wait|2000", "long=hidden/"))));
        s.add(new Scenario("keyboard focus pauses the timer and leaving it resumes", List.of("long"), false, List.of(
                step("focus|#long [data-toast-close]", "long:close;"),
                step("wait|3000", "long=open/TMX", "active=long:close;"),
                step("blur", "active=body;"),
                step("wait|600", "long=open/TMX"),
                step("wait|2000", "long=hidden/"))));
        s.add(new Scenario("the close button dismisses the toast and focus moves to the next open toast's button", List.of("persist", "persist2"), false, List.of(
                step("focus|#persist [data-toast-close]", "active=persist:close;"),
                step("click|#persist [data-toast-close]", "persist=closed/", "active=persist2:close;"),
                step("settle", "persist=hidden/", "persist2=open/TMX", "active=persist2:close;"))));
        s.add(new Scenario("Escape dismisses a toast that has a close button and leaves one that has none", List.of("persist", "noclose"), false, List.of(
                step("focus|#persist [data-toast-close]", "active=persist:close;"),
                step("key|Escape", "persist=closed/"),
                step("settle", "persist=hidden/", "noclose=open/TM-"),
                step("focus|#act", "active=noclose:act;"),
                step("key|Escape", "noclose=open/TM-"),
                step("wait|300", "noclose=open/TM-"),
                step("click|#act", "noclose=closed/"),
                step("settle", "noclose=hidden/"))));
        s.add(new Scenario("a toast raised by a trigger is created, announced and removed after its timer", List.of(), false, List.of(
                step("none", "toasts=;", "ann=P[]A[]"),
                step("click|#trig-full", "#1=open/TMX", "ann=P[Success: Saved. Your changes were saved.]A[]"),
                step("wait|1500", "toasts=;"),
                step("settle", "toasts=;", "errs=0;"))));
        s.add(new Scenario("an empty title or message of a created toast is not displayed", List.of(), false, List.of(
                step("click|#trig-title", "#1=open/T-X"),
                step("click|#trig-message", "#1=open/T-X", "#2=open/-MX", "ann=P[Information: Only a title.]A[Error: Only a message.]"))));
        s.add(new Scenario("a created toast that is not dismissible has no close button unless it persists", List.of(), false, List.of(
                step("click|#trig-nodismiss", "#1=open/TM-"),
                step("click|#trig-message", "#1=open/TM-", "#2=open/-MX"))));
        s.add(new Scenario("a hidden pre-rendered toast is shown by its button, joins the end of the stack and goes again", List.of("latent", "persist"), false, List.of(
                step("none", "latent=hidden/", "persist=open/TMX"),
                step("click|#show-latent", "/,latent=open/TMX/", "persist=open/TMX", "ann=P[Success: Latent. Shown by a button.]"),
                step("wait|1500", "latent=hidden/"),
                step("settle", "/,latent=hidden/TMX/", "persist=open/TMX"))));
        s.add(new Scenario("swiping past the distance throws the toast away", List.of("persist"), false, List.of(
                step("press|#persist", "persist=open/TMX"),
                step("move|60|0", "translateX(60px)", "opacity: 0.59"),
                step("wait|300", "translateX(60px)"),
                step("move|120|0", "translateX(120px)", "opacity: 0.4", "transition: none"),
                step("release", "persist=closed/", "translateX("),
                step("settle", "persist=hidden/TMX/", "errs=0;"))));
        s.add(new Scenario("swiping leftward past the distance throws the toast away to the left", List.of("persist"), false, List.of(
                step("press|#persist", "persist=open/TMX"),
                step("move|-130|0", "translateX(-130px)"),
                step("release", "persist=closed/", "translateX(-"),
                step("settle", "persist=hidden/"))));
        s.add(new Scenario("a short slow swipe springs back and the toast stays", List.of("persist"), false, List.of(
                step("press|#persist", "persist=open/TMX"),
                step("wait|300", "persist=open/TMX"),
                step("move|40|0", "translateX(40px)"),
                step("release", "persist=open/TMX"),
                step("wait|400", "persist=open/TMX"))));
        s.add(new Scenario("a short fast flick dismisses the toast", List.of("persist"), false, List.of(
                step("press|#persist", "persist=open/TMX"),
                step("move|60|0", "translateX(60px)"),
                step("release", "persist=closed/", "translateX("),
                step("settle", "persist=hidden/"))));
        s.add(new Scenario("a vertical drag does nothing to the toast", List.of("persist"), false, List.of(
                step("press|#persist", "persist=open/TMX"),
                step("move|2|60", "persist=open/TMX/400/transition: none; user-select: none;;ann="),
                step("move|2|120", "persist=open/TMX/400/transition: none; user-select: none;;ann="),
                step("release", "persist=open/TMX"))));
        s.add(new Scenario("a press on the close button is a click and never a drag", List.of("persist"), false, List.of(
                step("press|#persist [data-toast-close]", "persist=open/TMX"),
                step("move|-130|0", "persist=open/TMX"),
                step("release", "persist=open/TMX"))));
        s.add(new Scenario("with reduced motion a dismissed toast goes at once", List.of("persist", "persist2"), true, List.of(
                step("click|#persist [data-toast-close]", "persist=hidden/"),
                step("click|#trig-full", "#3=open/TMX"),
                step("press|#persist2", "persist2=open/TMX"),
                step("move|130|0", "translateX(130px)"),
                step("release", "persist2=hidden/"))));
        s.add(new Scenario("a polite and an assertive toast are announced in their own live regions, repeats included", List.of(), false, List.of(
                step("click|#trig-full", "ann=P[Success: Saved. Your changes were saved.]A[]"),
                step("click|#trig-error", "ann=P[Success: Saved. Your changes were saved.]A[Error: Failed. It broke.]"),
                step("click|#trig-full", "ann=P[Success: Saved. Your changes were saved.|Success: Saved. Your changes were saved.]A[Error: Failed. It broke.]"))));
        s.add(new Scenario("toasts already open when the page loads are announced shortly after", List.of("long", "persist"), false, List.of(
                step("none", "long=open/TMX", "persist=open/TMX"),
                step("wait|600", "ann=P[Information: Long. Dismisses itself, later.]A[Error: Save failed. Persistent: no duration, close button forced.]"))));
        s.add(new Scenario("a toast hovered late still gets a full second after the pointer leaves", List.of("mid"), false, List.of(
                step("wait|1000", "mid=open/TMX"),
                step("hover|#mid", "mid=open/TMX"),
                step("unhover", "mid=open/TMX"),
                step("wait|700", "mid=open/TMX"),
                step("wait|1500", "mid=hidden/"))));
        return s;
    }

    // ---------------------------------------------------------------- the page

    private static final String SNAPSHOT = """
            window.__errors = 0;
            window.addEventListener('error', function () { window.__errors++; });
            window.__describe = function (e) {
              if (!e || e === document.body) { return 'body'; }
              var t = e.closest && e.closest('[data-toast]');
              if (t) { return (t.id || '#') + ':' + (e.hasAttribute('data-toast-close') ? 'close' : (e.id || e.tagName.toLowerCase())); }
              return e.id || e.tagName.toLowerCase();
            };
            window.__snap = function () {
              var shown = function (e) { return !!e && getComputedStyle(e).display !== 'none'; };
              var all = document.querySelectorAll('[data-toast]');
              var toasts = Array.prototype.map.call(all, function (t, i) {
                var r = t.getBoundingClientRect();
                var moving = document.getAnimations().some(function (a) { return a.effect && a.effect.target === t; });
                return (t.id || '#' + (i + 1)) + '=' + t.dataset.toastState + '/' + (shown(t.querySelector('[data-toast-title]')) ? 'T' : '-') + (shown(t.querySelector('[data-toast-message]')) ? 'M' : '-')
                  + (shown(t.querySelector('[data-toast-close]')) ? 'X' : '-') + '/' + (t.dataset.toastState === 'hidden' ? '-' : moving ? '~' : Math.round(innerWidth - r.left)) + '/' + (t.getAttribute('style') || '').replace(/\\s+/g, ' ');
              }).join(',');
              var ann = function (p) {
                var a = document.querySelector('[data-toast-announcer="' + p + '"]');
                return Array.prototype.map.call(a.children, function (c) { return c.textContent; }).join('|');
              };
              return 'toasts=' + toasts + ';ann=P[' + ann('polite') + ']A[' + ann('assertive') + '];active=' + window.__describe(document.activeElement) + ';errs=' + window.__errors + ';';
            };
            window.__settled = function () {
              return !document.querySelector('[data-toast][data-toast-state="closed"]') && document.getAnimations().length === 0;
            };
            """;

    /** A page for a scenario, in the legacy rendering (Tailwind classes on the oracle) or the migrated one (Ashlar's stylesheet with the showcase's), loading the script at {@code scriptUrl}. */
    static String page(boolean legacyRendering, String scriptUrl, Scenario scenario) throws IOException {
        StringBuilder toasts = new StringBuilder();
        scenario.toasts().forEach(name -> toasts.append(toast(name)));
        String body = "<button type=\"button\" id=\"before\">Before</button> " + TRIGGERS + ToastBrowser.region(toasts.toString()) + " <button type=\"button\" id=\"after\">After</button>";
        if (legacyRendering) {
            body = new ToastLegacyMarkup().rewriteKeepingIconClasses(body);
        }
        List<String> sheets = legacyRendering ? ToastBrowser.legacySheets() : List.of(ParityFrames.APP);
        StringBuilder links = new StringBuilder();
        sheets.forEach(href -> links.append("<link rel=\"stylesheet\" href=\"").append(href).append("\">"));
        return "<!doctype html><html data-theme=\"light\"><head><meta charset=\"utf-8\">" + links + "</head>"
                + "<body style=\"margin:8px;font-family:Arial,Helvetica,sans-serif\">" + body
                + "<script>" + SNAPSHOT + "</script><script type=\"module\" src=\"" + scriptUrl + "\"></script></body></html>";
    }

    // ---------------------------------------------------------------- running

    private static void waitUntilSettled(DevToolsSession cdp) throws Exception {
        int stable = 0;
        for (int i = 0; i < 100 && stable < 2; i++) {
            stable = cdp.evaluate("String(window.__settled())").equals("true") ? stable + 1 : 0;
            Thread.sleep(60);
        }
        if (stable < 2) {
            throw new IllegalStateException("the page did not settle: " + cdp.evaluate("window.__snap()"));
        }
    }

    private static double[] centerOf(DevToolsSession cdp, String selector) throws Exception {
        String at = cdp.evaluate("(function(){var e=document.querySelector(" + OverlayBrowser.js(selector) + ");if(!e)return 'none';var r=e.getBoundingClientRect();return (r.left+r.width/2)+','+(r.top+r.height/2)})()");
        if (!at.contains(",")) {
            throw new IllegalStateException("no " + selector + ": " + at);
        }
        String[] p = at.split(",");
        return new double[]{Double.parseDouble(p[0]), Double.parseDouble(p[1])};
    }

    private static void mouse(DevToolsSession cdp, String type, double x, double y, String button, int buttons) throws Exception {
        cdp.call("Input.dispatchMouseEvent", "{\"type\":\"" + type + "\",\"x\":" + x + ",\"y\":" + y + ",\"button\":\"" + button + "\",\"buttons\":" + buttons + ",\"clickCount\":" + (type.equals("mouseMoved") ? 0 : 1) + "}");
    }

    /** Performs one input; {@code pointer} holds where a drag started and where the pointer is now. */
    static void perform(DevToolsSession cdp, String action, double[] pointer) throws Exception {
        String[] p = action.split("\\|");
        switch (p[0]) {
            case "none" -> { }
            case "wait" -> Thread.sleep(Long.parseLong(p[1]));
            case "settle" -> waitUntilSettled(cdp);
            case "click" -> OverlayBrowser.click(cdp, p[1]);
            case "focus" -> cdp.evaluate("(function(){document.querySelector(" + OverlayBrowser.js(p[1]) + ").focus();return 'ok'})()");
            case "blur" -> cdp.evaluate("(function(){document.activeElement.blur();return 'ok'})()");
            case "key" -> OverlayBrowser.press(cdp, p[1]);
            case "hover" -> {
                double[] c = centerOf(cdp, p[1]);
                mouse(cdp, "mouseMoved", c[0], c[1], "none", 0);
            }
            case "unhover" -> mouse(cdp, "mouseMoved", 4, 560, "none", 0);
            case "press" -> {
                double[] c = centerOf(cdp, p[1]);
                pointer[0] = c[0];
                pointer[1] = c[1];
                mouse(cdp, "mouseMoved", c[0], c[1], "none", 0);
                mouse(cdp, "mousePressed", c[0], c[1], "left", 1);
            }
            case "move" -> {
                pointer[2] = pointer[0] + Double.parseDouble(p[1]);
                pointer[3] = pointer[1] + Double.parseDouble(p[2]);
                mouse(cdp, "mouseMoved", pointer[2], pointer[3], "left", 1);
            }
            case "release" -> mouse(cdp, "mouseReleased", pointer[2] == 0 ? pointer[0] : pointer[2], pointer[3] == 0 ? pointer[1] : pointer[3], "left", 0);
            default -> throw new IllegalArgumentException(action);
        }
    }

    /**
     * Loads the scenario's page in this browser (which must be a fresh one: a browser remembers how the last interaction happened) and returns the snapshot after every step.
     */
    static List<String> run(DevToolsSession cdp, String url, Scenario scenario) throws Exception {
        // The page behaves as the focused one: without this a script focus() in a background window sets activeElement but fires no focus event, and a toast never pauses for it.
        cdp.call("Emulation.setFocusEmulationEnabled", "{\"enabled\":true}");
        OverlayBrowser.reducedMotion(cdp, scenario.reducedMotion());
        cdp.navigate(url);
        OverlayBrowser.ready(cdp);
        if (!scenario.toasts().isEmpty()) {
            // The script announces a toast that is open at load 250ms after it: read the page once that has happened, so no snapshot is taken at the instant it does.
            Thread.sleep(450);
        }
        double[] pointer = new double[4];
        List<String> transcript = new ArrayList<>();
        for (Step step : scenario.steps()) {
            try {
                perform(cdp, step.action(), pointer);
            } catch (IllegalStateException e) {
                // An input that cannot be made (a control that is not there any more) is a result of a step like any other: it is written down, not thrown, so what the earlier steps saw is kept.
                transcript.add("the step could not be performed: " + e.getMessage());
                continue;
            }
            transcript.add(cdp.evaluate("window.__snap()"));
        }
        return transcript;
    }

    /** Fragments each step required that its snapshot does not contain. */
    static List<String> unmet(String label, Scenario scenario, List<String> transcript) {
        List<String> problems = new ArrayList<>();
        for (int i = 0; i < scenario.steps().size(); i++) {
            for (String fragment : scenario.steps().get(i).fragments()) {
                if (!fragment.isEmpty() && !transcript.get(i).contains(fragment)) {
                    problems.add(label + " | " + scenario.name() + " | step #" + i + " " + scenario.steps().get(i).action() + ": missing " + fragment + " in " + transcript.get(i));
                }
            }
        }
        return problems;
    }

    /** The legacy renderer's script, for tests that need it by name. */
    static Map<String, String> legacyScripts() throws IOException {
        return Map.of("toast.js", OverlayBrowser.script("/parity/toast/toast-legacy.js"));
    }
}
