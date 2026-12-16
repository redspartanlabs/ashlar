package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The Date Picker does not move: the legacy one had no transition and no animation, and the migrated one has none. Measured with the page's own transitions left on, with and without
 * {@code prefers-reduced-motion}: opening the calendar, going through its views, choosing and clearing start no animation, and no element of the component has a transition or an animation.
 */
class DatePickerMotionTest {

    /** Every element of the component: its transition and animation, and how many animations the document is running. */
    private static final String MOTION = """
            (function () {
              var out = [];
              [].forEach.call(document.querySelectorAll('[data-date-picker], [data-date-picker] *'), function (e) {
                var s = getComputedStyle(e);
                if (s.transitionDuration.split(',').some(function (d) { return parseFloat(d) !== 0; }) || s.animationName !== 'none') {
                  out.push(e.tagName + ' ' + s.transitionProperty + ' ' + s.transitionDuration + ' ' + s.animationName);
                }
              });
              return document.getAnimations().length + '|' + out.join(';');
            })()
            """;

    private static final List<String> ACTIONS = List.of("click|#c1-trigger", "click|#c1-panel [data-date-picker-title]", "click|#c1-panel [data-date-picker-title]", "key|Escape",
            "click|#c1-trigger", "key|Enter", "click|#c1-trigger ~ [data-date-picker-clear]");

    private static final List<String> MOVING = new ArrayList<>();
    private static int readings;
    private static String control;

    @BeforeAll
    static void run() throws Exception {
        ParitySession session = ParitySession.open("date-picker-motion");
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            String legacyBase = server.registerScriptsOverAshlar(Map.of("date-picker.js", DatePickerBrowser.legacyScript()));
            String currentBase = server.ashlarScript("");
            for (boolean legacy : new boolean[] {true, false}) {
                for (boolean reduced : new boolean[] {false, true}) {
                    String url = server.registerRaw(DatePickerBrowser.page(legacy, List.of("basic"), "page", false, false, legacy ? legacyBase : currentBase));
                    try (DevToolsSession cdp = DatePickerScenarios.open(session.chrome().executable())) {
                        OverlayBrowser.viewport(cdp, 1000, 900);
                        OverlayBrowser.reducedMotion(cdp, reduced);
                        DatePickerStates.load(cdp, url);
                        for (String action : ACTIONS) {
                            DatePickerBrowser.perform(cdp, action);
                            String m = cdp.evaluate(MOTION);
                            readings++;
                            if (!m.equals("0|")) {
                                MOVING.add((legacy ? "legacy " : "migrated ") + (reduced ? "reduced " : "") + action + ": " + m);
                            }
                        }
                    }
                }
            }
            // The control: the reading does see a transition when there is one.
            String html = DatePickerBrowser.page(false, List.of("basic"), "page", false, false, currentBase).replace("</head>", "<style>[data-date-picker-trigger]{transition:opacity 5s}</style></head>");
            try (DevToolsSession cdp = DatePickerScenarios.open(session.chrome().executable())) {
                DatePickerStates.load(cdp, server.registerRaw(html));
                control = cdp.evaluate(MOTION);
            }
        }
    }

    @Test
    void nothingMovesInEitherRenderingWithOrWithoutReducedMotion() {
        assertEquals(List.of(), MOVING);
        assertEquals(4 * ACTIONS.size(), readings);
    }

    @Test
    void theReadingSeesATransitionWhenThereIsOne() {
        assertTrue(control.contains("BUTTON opacity 5s"), control);
    }

    @Test
    void theStylesheetDeclaresNoMotion() throws Exception {
        String css = SelectBrowser.resource("/META-INF/resources/ashlar/css/ashlar.css");
        int at = css.indexOf(".ash-date-picker__trigger {");
        assertTrue(at > 0, "the assembled stylesheet holds the Date Picker");
        String section = css.substring(at, css.indexOf(".ash-date-picker__today:where([data-theme=\"dark\"], [data-theme=\"dark\"] *):disabled", at));
        assertFalse(section.contains("transition") || section.contains("animation"), "date-picker.css declares a transition or an animation");
    }
}
