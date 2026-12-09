package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * ACCEPTANCE: Escape inside a Toast that is shown while a Modal or Drawer is open, on the REAL scripts (served from {@code /ashlar/js/}, as the application serves them), with
 * trusted input.
 *
 * <p>The defect this covers: toast.js dismissed a toast on Escape without stopping the event, so the same keydown reached overlay.js's document listener and closed the containing
 * Modal or Drawer too. The rule now: an Escape a toast handles (focus inside a toast that has a close button) is that toast's alone; an Escape it does not handle (a toast without a
 * close button, or focus anywhere else) still reaches the overlay.
 *
 * <p>Each scenario runs on a fresh page. A toast control is focused the way a person focuses it without activating it: press on it, drag the pointer off it, release. After every
 * Escape the page is allowed to settle (no animation running, no toast mid-exit) before it is read, so a late second dismissal cannot be missed, and nothing waits a fixed time.
 * Every read records each toast's {@code data-toast-state}, whether the overlay is shown, the active element, and where the keydown went: whether it reached the toast region (the
 * toast's own parent) and the document (where overlay.js listens), whether it was already default-prevented when it got there, and whether it ended up default-prevented (the overlay prevents the Escape it handles itself).
 */
class ToastEscapeBehaviourTest {

    private static final List<String> FAILURES = new ArrayList<>();

    private static final String SCRIPT = """
            window.__esc = null;
            window.addEventListener('keydown', function (e) { if (e.key === 'Escape') { window.__esc = {target: describe(e.target), region: 'no', doc: 'no', event: e}; } }, true);
            document.addEventListener('DOMContentLoaded', function () {
              var region = document.querySelector('[data-toast-region]');
              if (region) { region.addEventListener('keydown', function (e) { if (e.key === 'Escape') { window.__esc.region = 'yes'; } }); }
            });
            document.addEventListener('keydown', function (e) { if (e.key === 'Escape') { window.__esc.doc = e.defaultPrevented ? 'yes/prevented' : 'yes/not-prevented'; } });
            function describe(e) {
              if (!e || e === document.body) { return 'body'; }
              if (e.matches && e.matches('[data-modal-dialog],[data-drawer-panel]')) { return 'overlay-panel'; }
              if (e.getAttribute && e.getAttribute('aria-label') === 'Close') { return 'overlay-close'; }
              if (e.matches && e.matches('[data-toast-close]')) { return e.closest('[data-toast]').id.replace('t-', '') + ':close'; }
              return e.id || e.tagName.toLowerCase();
            }
            window.__snap = function () {
              var toasts = Array.prototype.map.call(document.querySelectorAll('[data-toast]'), function (t) { return t.id.replace('t-', '') + ':' + t.dataset.toastState; }).join(',');
              var o = document.querySelector('[data-modal],[data-drawer]');
              var overlay = o ? (o.querySelector('[data-modal-dialog],[data-drawer-panel]').getClientRects().length > 0 ? 'shown' : 'hidden') : 'none';
              var esc = window.__esc ? window.__esc.target + ' region=' + window.__esc.region + ' doc=' + window.__esc.doc + ' final=' + (window.__esc.event.defaultPrevented ? 'prevented' : 'not-prevented') : '-';
              return 'toasts=' + toasts + ';overlay=' + overlay + ';active=' + describe(document.activeElement) + ';esc=' + esc;
            };
            // Settled: no toast is mid-exit and nothing is animating (read twice, 60ms apart).
            window.__settled = function () {
              return !document.querySelector('[data-toast][data-toast-state="closed"]') && document.getAnimations().length === 0;
            };
            """;

    private static final String ALL_OPEN = "persist:open,timed:open,nc:open,act:open";

    /** Four toasts: persistent (close button), timed (close button), timed without a close button (one action), timed with a close button and one action. */
    private static String toasts(boolean all) {
        String persist = OverlayBrowser.renderComponent("toast.jte", OverlayBrowser.o("id", "t-persist", "variant", "Danger", "title", "Save failed", "message", "Persistent: no duration, close button forced."));
        if (!all) {
            return persist;
        }
        // 600000ms: the timer is pending (so the toast is "auto-dismiss") but cannot fire during a run.
        return persist
                + OverlayBrowser.renderComponent("toast.jte", OverlayBrowser.o("id", "t-timed", "variant", "Info", "title", "Timed", "message", "Auto-dismiss pending.", "duration", 600000))
                + OverlayBrowser.renderComponent("toast.jte", OverlayBrowser.o("id", "t-nc", "variant", "Neutral", "title", "No close", "message", "Timed, no close button, one action.", "duration", 600000,
                        "dismissible", false, "action", OverlayBrowser.raw("<button id=\"act-nc\" type=\"button\" data-toast-dismiss>Undo</button>")))
                + OverlayBrowser.renderComponent("toast.jte", OverlayBrowser.o("id", "t-act", "variant", "Success", "title", "With action", "message", "Timed, close button and one action.", "duration", 600000,
                        "action", OverlayBrowser.raw("<button id=\"act-c\" type=\"button\" data-toast-dismiss>Undo</button>")));
    }

    private static String page(String overlay, boolean allToasts) {
        String region = OverlayBrowser.renderComponent("toast-region.jte", OverlayBrowser.o("toasts", OverlayBrowser.raw(toasts(allToasts))));
        String inside = "<button id=\"in-overlay\" type=\"button\">inside the overlay</button>";
        String body = "<button id=\"pagebtn\" type=\"button\">page button</button> " + switch (overlay) {
            case "modal" -> "<button id=\"open-overlay\" type=\"button\" data-modal-open=\"ov\">open</button>" + OverlayBrowser.modal("ov", "Modal", OverlayBrowser.o(), inside, null);
            // Left, so the drawer does not sit under the toast region (top right).
            case "drawer" -> "<button id=\"open-overlay\" type=\"button\" data-drawer-open=\"ov\">open</button>" + OverlayBrowser.drawer("ov", "Drawer", "Left", inside, null);
            default -> "";
        };
        return "<!doctype html><html data-theme=\"light\"><head><meta charset=\"utf-8\"><link rel=\"stylesheet\" href=\"" + ParityFrames.APP + "\"><script>" + SCRIPT + "</script></head>"
                + "<body style=\"margin:8px\">" + OverlayBrowser.withScripts(body + region, "/ashlar/js/") + "</body></html>";
    }

    // ---------------------------------------------------------------- input

    private static void settle(DevToolsSession cdp) throws Exception {
        int stable = 0;
        for (int i = 0; i < 100 && stable < 2; i++) {
            stable = cdp.evaluate("String(window.__settled())").equals("true") ? stable + 1 : 0;
            Thread.sleep(60);
        }
        if (stable < 2) {
            throw new IllegalStateException("the page did not settle: " + cdp.evaluate("window.__snap()"));
        }
    }

    /** Press on the control and release over its own toast's title: the press focuses a button, the release is not a click on it. */
    private static void focusWithoutActivating(DevToolsSession cdp, String selector) throws Exception {
        String pts = cdp.evaluate("(function(){var e=document.querySelector(" + OverlayBrowser.js(selector) + ");if(!e)return 'none';var r=e.getBoundingClientRect();"
                + "var h=document.elementFromPoint(r.left+r.width/2,r.top+r.height/2);if(!h||!(e===h||e.contains(h)))return 'covered';"
                + "var t=e.closest('[data-toast]').querySelector('[data-toast-title]').getBoundingClientRect();"
                + "return (r.left+r.width/2)+','+(r.top+r.height/2)+','+(t.left+t.width/2)+','+(t.top+t.height/2)})()");
        if (!pts.contains(",")) {
            throw new IllegalStateException("cannot press " + selector + ": " + pts);
        }
        String[] p = pts.split(",");
        cdp.call("Input.dispatchMouseEvent", "{\"type\":\"mouseMoved\",\"x\":" + p[0] + ",\"y\":" + p[1] + ",\"button\":\"none\"}");
        cdp.call("Input.dispatchMouseEvent", "{\"type\":\"mousePressed\",\"x\":" + p[0] + ",\"y\":" + p[1] + ",\"button\":\"left\",\"buttons\":1,\"clickCount\":1}");
        cdp.call("Input.dispatchMouseEvent", "{\"type\":\"mouseMoved\",\"x\":" + p[2] + ",\"y\":" + p[3] + ",\"button\":\"left\",\"buttons\":1}");
        cdp.call("Input.dispatchMouseEvent", "{\"type\":\"mouseReleased\",\"x\":" + p[2] + ",\"y\":" + p[3] + ",\"button\":\"left\",\"buttons\":0,\"clickCount\":1}");
    }

    private static String active(DevToolsSession cdp) throws Exception {
        String snap = cdp.evaluate("window.__snap()");
        return OverlayBrowser.field("x -> " + snap, "active");
    }

    /** One scenario: a fresh page, the overlay opened (if any), a control focused, then Escape pressed once per expectation; each read must equal its expectation. */
    private static void scenario(DevToolsSession cdp, CascadeFixtureServer server, String name, String overlay, boolean allToasts, String focus, String... expectedAfterEachEscape) {
        try {
            cdp.navigate(server.registerRaw(page(overlay, allToasts)));
            OverlayBrowser.ready(cdp);
            if (!overlay.equals("none")) {
                OverlayBrowser.click(cdp, "#open-overlay");
                settle(cdp);
            }
            String before = active(cdp);
            if (focus.startsWith("press:")) {
                focusWithoutActivating(cdp, focus.substring("press:".length()));
            } else if (focus.startsWith("focus:")) {
                cdp.evaluate("(function(){document.querySelector(" + OverlayBrowser.js(focus.substring("focus:".length())) + ").focus();return 'ok'})()");
            }
            for (int i = 0; i < expectedAfterEachEscape.length; i++) {
                OverlayBrowser.press(cdp, "Escape");
                settle(cdp);
                String expected = expectedAfterEachEscape[i].replace("<before>", before);
                String actual = cdp.evaluate("window.__snap()");
                if (!expected.equals(actual)) {
                    FAILURES.add(name + ", Escape " + (i + 1) + ":\n  expected " + expected + "\n  actual   " + actual);
                    return;
                }
            }
        } catch (Exception e) {
            FAILURES.add(name + ": " + e);
        }
    }

    private static final String HANDLED = "region=no doc=no final=prevented";
    private static final String UNHANDLED_IN_REGION = "region=yes doc=yes/not-prevented final=prevented";
    // Nothing handles it: not the toast, and there is no overlay to close.
    private static final String UNHANDLED_NO_OVERLAY = "region=yes doc=yes/not-prevented final=not-prevented";
    private static final String UNHANDLED_OUTSIDE_REGION = "region=no doc=yes/not-prevented final=prevented";

    @BeforeAll
    static void run() throws Exception {
        ParitySession session = ParitySession.open("toast-escape-behaviour");
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir());
             DevToolsSession cdp = new DevToolsSession(session.chrome().executable())) {
            OverlayBrowser.viewport(cdp, 1400, 900);
            for (String overlay : List.of("modal", "drawer")) {
                String o = overlay;
                // 1, 2, 3 (and 8 for the Drawer): the toast takes the Escape and the overlay stays. Focus moves to the next open toast's first control, as without an overlay.
                scenario(cdp, server, o + ": persistent toast, close button focused", o, true, "press:#t-persist [data-toast-close]",
                        "toasts=persist:hidden,timed:open,nc:open,act:open;overlay=shown;active=timed:close;esc=persist:close " + HANDLED);
                scenario(cdp, server, o + ": timed toast, close button focused", o, true, "press:#t-timed [data-toast-close]",
                        "toasts=persist:open,timed:hidden,nc:open,act:open;overlay=shown;active=act-nc;esc=timed:close " + HANDLED);
                scenario(cdp, server, o + ": action in a toast that has a close button", o, true, "press:#act-c",
                        "toasts=persist:open,timed:open,nc:open,act:hidden;overlay=shown;active=act-nc;esc=act-c " + HANDLED);
                // 4: the toast does not handle it, so the overlay does (focus returns to the opener, as before).
                scenario(cdp, server, o + ": action in a toast WITHOUT a close button", o, true, "press:#act-nc",
                        "toasts=" + ALL_OPEN + ";overlay=hidden;active=open-overlay;esc=act-nc " + UNHANDLED_IN_REGION);
                // 5: a control in the overlay with toasts present.
                scenario(cdp, server, o + ": the overlay's own control, toasts present", o, true, "focus:#in-overlay",
                        "toasts=" + ALL_OPEN + ";overlay=hidden;active=open-overlay;esc=in-overlay " + UNHANDLED_OUTSIDE_REGION);
                // 7: with nothing to hand focus to, it returns to where it was (inside the overlay), and the second Escape is the overlay's.
                scenario(cdp, server, o + ": a lone toast, then a second Escape", o, false, "press:#t-persist [data-toast-close]",
                        "toasts=persist:hidden;overlay=shown;active=<before>;esc=persist:close " + HANDLED,
                        "toasts=persist:hidden;overlay=hidden;active=open-overlay;esc=<before> " + UNHANDLED_OUTSIDE_REGION);
            }
            // 6: no overlay: the existing behavior, unchanged.
            scenario(cdp, server, "no overlay: persistent close button, then the next toast's", "none", true, "press:#t-persist [data-toast-close]",
                    "toasts=persist:hidden,timed:open,nc:open,act:open;overlay=none;active=timed:close;esc=persist:close " + HANDLED,
                    "toasts=persist:hidden,timed:hidden,nc:open,act:open;overlay=none;active=act-nc;esc=timed:close " + HANDLED);
            scenario(cdp, server, "no overlay: action in a toast without a close button", "none", true, "press:#act-nc",
                    "toasts=" + ALL_OPEN + ";overlay=none;active=act-nc;esc=act-nc " + UNHANDLED_NO_OVERLAY,
                    "toasts=" + ALL_OPEN + ";overlay=none;active=act-nc;esc=act-nc " + UNHANDLED_NO_OVERLAY);
            scenario(cdp, server, "no overlay: action in a toast that has a close button", "none", true, "press:#act-c",
                    "toasts=persist:open,timed:open,nc:open,act:hidden;overlay=none;active=act-nc;esc=act-c " + HANDLED);
        }
    }

    @Test
    void anEscapeAToastHandlesIsTheToastsAloneInAModalAndInADrawer() {
        assertEquals(List.of(), FAILURES.stream().filter(f -> !f.startsWith("no overlay") && (f.contains("close button focused") || f.contains("has a close button"))).toList());
    }

    @Test
    void anEscapeAToastDoesNotHandleStillReachesTheOverlay() {
        assertEquals(List.of(), FAILURES.stream().filter(f -> f.contains("WITHOUT") || f.contains("overlay's own control")).toList());
    }

    @Test
    void aLoneToastReturnsFocusIntoTheOverlayAndTheSecondEscapeClosesTheOverlay() {
        assertEquals(List.of(), FAILURES.stream().filter(f -> f.contains("lone toast")).toList());
    }

    @Test
    void withoutAnOverlayEscapeBehavesAsBefore() {
        assertEquals(List.of(), FAILURES.stream().filter(f -> f.startsWith("no overlay")).toList());
    }
}
