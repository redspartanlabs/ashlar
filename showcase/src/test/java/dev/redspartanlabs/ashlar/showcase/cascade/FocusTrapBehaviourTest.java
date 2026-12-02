package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ACCEPTANCE: the corrected Tab trap (overlay.js's tabTargets and trapTab, used by modal.js and drawer.js), the real scripts on the real Modal, Drawer and component
 * markup, with trusted Tab and Shift+Tab, in a Modal and in a Drawer:
 *
 * <ul>
 *   <li>everything the legacy trap did that the correction keeps ({@link FocusTrapScenarios#SHARED}: wrapping, controls that are not displayed, controls added or disabled
 *       while open, one control and none, a Dropdown Menu closed and in the middle, a stacked Drawer, focus restoration after Escape, the close button and the backdrop);</li>
 *   <li>every correction ({@link FocusTrapScenarios#FIXED}): S6 (tabindex="-1" links and buttons, the hidden form controls of a real Select, Combobox and Date Picker, the
 *       unselected tab of a real tab list, an open Dropdown Menu's trigger and entries), S6b (a disabled fieldset, an inert subtree, visibility: hidden), S6c (the surface),
 *       S6d (focus left outside a lone Modal, a backdrop that does not close it), and a summary as a Tab stop;</li>
 *   <li>the containment invariant on EVERY Tab and Shift+Tab of all of them: focus ends in the topmost open overlay, on an element Tab may land on (or on the surface of a
 *       Modal with nothing to focus).</li>
 * </ul>
 */
class FocusTrapBehaviourTest {

    private static final List<String> SHARED_FAILURES = new ArrayList<>();
    private static final List<String> FIXED_FAILURES = new ArrayList<>();

    @BeforeAll
    static void run() throws Exception {
        ParitySession session = ParitySession.open("focus-trap-behaviour");
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir());
             DevToolsSession cdp = new DevToolsSession(session.chrome().executable())) {
            OverlayBrowser.viewport(cdp, 1000, 800);
            String url = server.registerRaw(FocusTrapBrowser.scenarioPage("/ashlar/js/"));
            SHARED_FAILURES.addAll(FocusTrapScenarios.check(cdp, url, "corrected", FocusTrapScenarios.SHARED, true));
            FIXED_FAILURES.addAll(FocusTrapScenarios.check(cdp, url, "corrected", FocusTrapScenarios.FIXED, true));
        }
    }

    @Test
    void whatTheTrapAlreadyDidIsKept() {
        assertEquals(List.of(), SHARED_FAILURES);
    }

    @Test
    void tabStaysInsideTheModalOrDrawerInEveryCorrectedCase() {
        assertEquals(List.of(), FIXED_FAILURES);
    }

    @Test
    void theScenariosAreNotVacuous() {
        int tabs = FocusTrapScenarios.tabSteps(FocusTrapScenarios.SHARED) + FocusTrapScenarios.tabSteps(FocusTrapScenarios.FIXED);
        assertTrue(tabs >= 90, "expected at least 90 Tab and Shift+Tab presses, got " + tabs);
        for (String kind : List.of("Modal: ", "Drawer: ")) {
            assertTrue(FocusTrapScenarios.FIXED.stream().filter(s -> s.name().startsWith(kind)).count() >= 14, kind + "every correction is tested in it");
            for (String key : List.of("Tab", "Shift+Tab")) {
                assertTrue(FocusTrapScenarios.FIXED.stream().filter(s -> s.name().startsWith(kind)).anyMatch(s -> s.actions().contains("key:" + key)), kind + key);
            }
        }
        assertTrue(FocusTrapBrowser.FIXTURES.size() >= 20);
    }
}
