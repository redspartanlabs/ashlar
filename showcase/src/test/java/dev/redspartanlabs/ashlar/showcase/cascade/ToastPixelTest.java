package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Toast's and Toast Region's painting, compared in PIXELS, in the same browser. Computed styles say what each element is; the picture says what they add up to (the drop shadow, the accent
 * edge, the rounded corners, the icon, the text, the close button's colors and focus ring): this takes a screenshot of every Toast field (and of the region around two toasts) in the legacy
 * rendering and in the migrated rendering, in one browser process, in all 22 configurations, and requires identical bytes.
 *
 * <p>No golden image is stored: painting differs by operating system and browser version, so only a rendering of the same page in the same browser is a fair reference. Unlike the Theme
 * Toggle's, this suite does NOT force pseudo-classes through the DevTools protocol: the close button's hover, keyboard focus, plain focus and pressed states are made by TRUSTED INPUT, the
 * pointer moved onto the button, a real Tab key from a button in front of it, a real click and a real press, so what is painted is what a person gets and nothing depends on a forced
 * state being applied before the screenshot. The page has no script (a press on the close button is never a dismissal here) and switches transitions off, so a state is painted at rest.
 * Also compared, in five configurations, is the migrated toast with Ashlar's stylesheet ALONE against the legacy toast with only its own utilities (no Tailwind page reset), both with the
 * showcase's own page environment.
 */
class ToastPixelTest {

    private static final List<String> MISMATCHES = new ArrayList<>();
    private static final List<String> FREE_MISMATCHES = new ArrayList<>();
    private static final Set<String> DISTINCT_LIGHT = new HashSet<>();
    private static final Set<String> DISTINCT_DARK = new HashSet<>();
    private static int compared;
    private static int freeCompared;
    private static String controlOriginal;
    private static String controlBrokenBackground;
    private static String controlFlatShadow;
    private static String controlNoAccent;
    private static String controlNoRing;

    /** Waits for two animation frames, so a state made a moment ago (and the scroll that brought the field into view) has been laid out and painted before the picture is taken. */
    private static void settle(DevToolsSession cdp) throws Exception {
        cdp.call("Runtime.evaluate", "{\"expression\":\"new Promise(function(r){requestAnimationFrame(function(){requestAnimationFrame(function(){r('ok')})})})\",\"awaitPromise\":true,\"returnByValue\":true}");
    }

    private static String clip(DevToolsSession cdp, String box) throws Exception {
        String response = cdp.call("Page.captureScreenshot", "{\"clip\":" + box.replace("}", ",\"scale\":1}") + "}");
        int at = response.indexOf("\"data\":\"");
        assertTrue(at > 0, response);
        return response.substring(at + 8, response.indexOf('"', at + 8));
    }

    private static String shot(DevToolsSession cdp, String fieldId) throws Exception {
        settle(cdp);
        String box = cdp.evaluate("(function(){var b=document.querySelector('[data-field=\"" + fieldId + "\"]').getBoundingClientRect();return JSON.stringify({x:b.x+scrollX-6,y:b.y+scrollY-6,width:b.width+12,height:b.height+12})})()");
        return clip(cdp, box);
    }

    private static void mouse(DevToolsSession cdp, String type, double x, double y, String button, int buttons) throws Exception {
        cdp.call("Input.dispatchMouseEvent", "{\"type\":\"" + type + "\",\"x\":" + x + ",\"y\":" + y + ",\"button\":\"" + button + "\",\"buttons\":" + buttons + ",\"clickCount\":" + (type.equals("mouseMoved") ? 0 : 1) + "}");
    }

    private static double[] center(DevToolsSession cdp, String selector) throws Exception {
        String at = cdp.evaluate("(function(){var e=document.querySelector(" + OverlayBrowser.js(selector) + ");var r=e.getBoundingClientRect();return (r.left+r.width/2)+','+(r.top+r.height/2)})()");
        String[] p = at.split(",");
        return new double[]{Double.parseDouble(p[0]), Double.parseDouble(p[1])};
    }

    /** Makes the state of the case with real input and returns what undoes it. */
    private static Runnable[] make(DevToolsSession cdp, int index) throws Exception {
        ToastBrowser.Case c = ToastBrowser.CASES.get(index);
        String close = ToastBrowser.closeTarget(index);
        Runnable none = () -> { };
        if (c.pseudo().isEmpty()) {
            return new Runnable[]{none};
        }
        double[] at = center(cdp, close);
        if (c.pseudo().equals(List.of("hover"))) {
            mouse(cdp, "mouseMoved", at[0], at[1], "none", 0);
        } else if (c.pseudo().equals(List.of("focus", "focus-visible"))) {
            // A button in front of the toast takes focus from a script, then a REAL Tab key moves it to the close button: a keyboard focus, which is what :focus-visible is.
            cdp.evaluate("(function(){document.getElementById('anchor-" + ToastBrowser.idOf(index) + "').focus();return 'ok'})()");
            OverlayBrowser.press(cdp, "Tab");
        } else if (c.pseudo().equals(List.of("focus"))) {
            // A real click: a mouse focus, which is a :focus and not a :focus-visible. The pointer then leaves, so the picture is the focus alone.
            mouse(cdp, "mouseMoved", at[0], at[1], "none", 0);
            mouse(cdp, "mousePressed", at[0], at[1], "left", 1);
            mouse(cdp, "mouseReleased", at[0], at[1], "left", 0);
            mouse(cdp, "mouseMoved", 2, 2, "none", 0);
        } else if (c.pseudo().equals(List.of("active"))) {
            mouse(cdp, "mouseMoved", at[0], at[1], "none", 0);
            mouse(cdp, "mousePressed", at[0], at[1], "left", 1);
            return new Runnable[]{() -> {
                try {
                    mouse(cdp, "mouseReleased", at[0], at[1], "left", 0);
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            }};
        } else {
            throw new IllegalArgumentException(c.pseudo().toString());
        }
        return new Runnable[]{none};
    }

    /** The state the case asks for is the state the close button is really in; if the input did not make it, the picture would be of another state, so that is a failure of the suite, not a result. */
    private static void verify(DevToolsSession cdp, int index) throws Exception {
        ToastBrowser.Case c = ToastBrowser.CASES.get(index);
        if (c.pseudo().isEmpty()) {
            return;
        }
        String test = switch (String.join("+", c.pseudo())) {
            case "hover" -> "b.matches(':hover') && document.activeElement!==b";
            case "focus+focus-visible" -> "document.activeElement===b && b.matches(':focus-visible')";
            case "focus" -> "document.activeElement===b && !b.matches(':focus-visible') && !b.matches(':hover')";
            case "active" -> "b.matches(':active') && b.matches(':hover')";
            default -> throw new IllegalArgumentException(c.pseudo().toString());
        };
        String made = cdp.evaluate("(function(){var b=document.querySelector(" + OverlayBrowser.js(ToastBrowser.closeTarget(index)) + ");return String(" + test + ")})()");
        if (!made.equals("true")) {
            throw new IllegalStateException("the real input did not make the state " + c.pseudo() + " of " + c.key() + " - infrastructure failure, not a pixel result");
        }
    }

    /** Every case's picture from one page, with its state made by real input while it is taken. */
    private static Map<String, String> capture(DevToolsSession cdp, String url) throws Exception {
        cdp.navigate(url);
        Map<String, String> pictures = new LinkedHashMap<>();
        for (int i = 0; i < ToastBrowser.CASES.size(); i++) {
            String id = ToastBrowser.idOf(i);
            mouse(cdp, "mouseMoved", 2, 2, "none", 0);
            cdp.evaluate("(function(){if(document.activeElement)document.activeElement.blur();document.querySelector('[data-field=\"" + id + "\"]').scrollIntoView({block:\"center\"});return 'ok'})()");
            settle(cdp);
            Runnable[] undo = make(cdp, i);
            verify(cdp, i);
            pictures.put(id, shot(cdp, id));
            undo[0].run();
            mouse(cdp, "mouseMoved", 2, 2, "none", 0);
        }
        return pictures;
    }

    /** The picture of the region around two toasts, at a wide and at a narrow viewport. */
    private static Map<String, String> captureRegion(DevToolsSession cdp, String url) throws Exception {
        Map<String, String> pictures = new LinkedHashMap<>();
        for (int width : List.of(1000, 400)) {
            cdp.navigate(url);
            OverlayBrowser.viewport(cdp, width, 500);
            settle(cdp);
            String box = cdp.evaluate("(function(){var b=document.querySelector('[data-toast-region]').getBoundingClientRect();return JSON.stringify({x:Math.max(0,b.x-6),y:Math.max(0,b.y-6),width:Math.min(innerWidth,b.width+12),height:b.height+12})})()");
            pictures.put("region-" + width, clip(cdp, box));
        }
        return pictures;
    }

    private static void compare(String where, Map<String, String> legacy, Map<String, String> migrated, List<String> into) {
        for (Map.Entry<String, String> e : legacy.entrySet()) {
            if (!e.getValue().equals(migrated.get(e.getKey()))) {
                into.add(where + " " + e.getKey());
            }
        }
    }

    /** The page's body for the pixel suite: every case's field with, in front of it, the button a keyboard focus comes from. */
    private static String[] bodies(ToastLegacyMarkup legacy) {
        StringBuilder migrated = new StringBuilder();
        for (int i = 0; i < ToastBrowser.CASES.size(); i++) {
            migrated.append("<button type=\"button\" id=\"anchor-").append(ToastBrowser.idOf(i)).append("\" style=\"display:block;margin:0;padding:0;width:4px;height:4px;border:0;opacity:0\"></button>").append(ToastBrowser.field(i));
        }
        return new String[]{ToastBrowser.marked("<main style=\"padding:8px\">" + migrated + "</main>"),
                ToastBrowser.marked("<main style=\"padding:8px\">" + legacy.rewriteKeepingIconClasses(migrated.toString()) + "</main>")};
    }

    @BeforeAll
    static void run() throws Exception {
        ParitySession session = ParitySession.open("toast-pixels");
        ToastLegacyMarkup legacyMarkup = new ToastLegacyMarkup();
        String[] bodies = bodies(legacyMarkup);
        String[] regions = ToastBrowser.regionBodies(legacyMarkup);
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            for (ParityConfigs.Config config : ParityConfigs.all()) {
                String legacyUrl = server.registerRaw(ToastBrowser.page(ToastBrowser.legacySheets(), config, bodies[1]));
                String migratedUrl = server.registerRaw(ToastBrowser.page(List.of(ParityFrames.APP), config, bodies[0]));
                String legacyRegionUrl = server.registerRaw(ToastBrowser.page(ToastBrowser.legacySheets(), config, regions[1]));
                String migratedRegionUrl = server.registerRaw(ToastBrowser.page(List.of(ParityFrames.APP), config, regions[0]));
                Map<String, String> legacy;
                Map<String, String> migrated;
                Map<String, String> legacyRegion;
                Map<String, String> migratedRegion;
                // One browser holds BOTH renderings: the comparison is always between two pictures taken by the same browser process.
                try (DevToolsSession cdp = new DevToolsSession(session.chrome().executable())) {
                    legacy = capture(cdp, legacyUrl);
                    migrated = capture(cdp, migratedUrl);
                    legacyRegion = captureRegion(cdp, legacyRegionUrl);
                    migratedRegion = captureRegion(cdp, migratedRegionUrl);
                }
                compared += ToastBrowser.CASES.size() + 2;
                compare(config.id(), legacy, migrated, MISMATCHES);
                compare(config.id(), legacyRegion, migratedRegion, MISMATCHES);
                if (config.id().equals("light/none")) {
                    DISTINCT_LIGHT.addAll(legacy.values());
                }
                if (config.id().equals("dark/none")) {
                    DISTINCT_DARK.addAll(legacy.values());
                }
            }
            // Without Tailwind: the scoped legacy rendering against the migrated one with Ashlar's stylesheet alone, both with the same page environment.
            String environment = ParityFrames.environment(session.generatedDir());
            for (String id : List.of("light/none", "dark/none", "light/ledger", "dark/axiom", "dark/foundry")) {
                ParityConfigs.Config config = ParityConfigs.get(id);
                String legacyUrl = server.registerRaw(ToastBrowser.page(ToastBrowser.scopedSheets(), config, bodies[1]).replace("</head>", "<style>" + environment + "</style></head>"));
                String migratedUrl = server.registerRaw(ToastBrowser.page(List.of(ParityFrames.ASHLAR), config, bodies[0]).replace("</head>", "<style>" + environment + "</style></head>"));
                Map<String, String> legacy;
                Map<String, String> migrated;
                try (DevToolsSession cdp = new DevToolsSession(session.chrome().executable())) {
                    legacy = capture(cdp, legacyUrl);
                    migrated = capture(cdp, migratedUrl);
                }
                freeCompared += ToastBrowser.CASES.size();
                compare(id, legacy, migrated, FREE_MISMATCHES);
            }
            // Controls: the comparison can fail. The info toast, then the same toast with one thing wrong; and the close button's keyboard ring against the plain one.
            ParityConfigs.Config light = ParityConfigs.get("light/none");
            int info = ToastBrowser.indexOf("info");
            int ring = ToastBrowser.indexOf("close focus-visible");
            String single = ToastBrowser.marked("<main style=\"padding:8px\">" + ToastBrowser.field(info) + "<button type=\"button\" id=\"anchor-" + ToastBrowser.idOf(ring)
                    + "\" style=\"display:block;margin:0;padding:0;width:4px;height:4px;border:0;opacity:0\"></button>" + ToastBrowser.field(ring) + "</main>");
            try (DevToolsSession cdp = new DevToolsSession(session.chrome().executable())) {
                String page = ToastBrowser.page(List.of(ParityFrames.APP), light, single);
                cdp.navigate(server.registerRaw(page));
                controlOriginal = shot(cdp, ToastBrowser.idOf(info));
                cdp.navigate(server.registerRaw(page.replace("</head>", "<style>.ash-toast{background-color:rgb(220,38,38) !important}</style></head>")));
                controlBrokenBackground = shot(cdp, ToastBrowser.idOf(info));
                cdp.navigate(server.registerRaw(page.replace("</head>", "<style>.ash-toast{--ash-toast-shadow:0 0 #0000 !important}</style></head>")));
                controlFlatShadow = shot(cdp, ToastBrowser.idOf(info));
                cdp.navigate(server.registerRaw(page.replace("</head>", "<style>.ash-toast{border-left-color:var(--ash-toast-border) !important}</style></head>")));
                controlNoAccent = shot(cdp, ToastBrowser.idOf(info));
                // the keyboard ring: a real Tab to the close button against the same toast unfocused
                cdp.navigate(server.registerRaw(page));
                String before = shot(cdp, ToastBrowser.idOf(ring));
                cdp.evaluate("(function(){document.getElementById('anchor-" + ToastBrowser.idOf(ring) + "').focus();return 'ok'})()");
                OverlayBrowser.press(cdp, "Tab");
                controlNoRing = before + "|" + shot(cdp, ToastBrowser.idOf(ring));
            }
        }
    }

    @Test
    void everyFieldIsTheSamePictureInTheLegacyAndTheMigratedRenderingInAll22Configurations() {
        assertEquals(22 * (ToastBrowser.CASES.size() + 2), compared);
        assertEquals(List.of(), MISMATCHES.stream().limit(40).toList(), MISMATCHES.size() + " of " + compared + " fields differ");
    }

    @Test
    void withoutTailwindEveryFieldIsStillTheSamePictureAsTheLegacyFieldWithoutPageWideTailwind() {
        assertEquals(5 * ToastBrowser.CASES.size(), freeCompared);
        assertEquals(List.of(), FREE_MISMATCHES.stream().limit(40).toList(), FREE_MISMATCHES.size() + " of " + freeCompared + " fields differ");
    }

    @Test
    void theComparisonIsNotVacuousTheStatesLookDifferentFromEachOther() {
        // sixteen states: five variants, two with an action, a title only, a message only, closed, hidden, a long message and four close-button states. Equal pictures are expected only where
        // a state paints nothing different (a variant's dark accent is the light one for four of the five, the hidden state paints the empty page).
        assertTrue(DISTINCT_LIGHT.size() >= 12, "distinct pictures in light: " + DISTINCT_LIGHT.size());
        assertTrue(DISTINCT_DARK.size() >= 12, "distinct pictures in dark: " + DISTINCT_DARK.size());
    }

    @Test
    void aWrongBackgroundOrAMissingShadowOrAccentEdgeOrAKeyboardRingWouldBeCaught() {
        assertNotEquals(controlOriginal, controlBrokenBackground, "the picture changes when the background does");
        assertNotEquals(controlOriginal, controlFlatShadow, "a flat toast is a different picture from one with its shadow, so every skin's own shadow is really compared");
        assertNotEquals(controlOriginal, controlNoAccent, "the accent edge is visible in the picture");
        String[] ring = controlNoRing.split("\\|");
        assertNotEquals(ring[0], ring[1], "the keyboard focus ring is visible in the picture, made by a real Tab key");
    }
}
