package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * ACCEPTANCE: a press inside an open Popover (issue 45), on the REAL scripts (served from {@code /ashlar/js/}, as the application serves them), with trusted input.
 *
 * <ul>
 *   <li>What the correction must not change ({@link PopoverPressScenarios#SHARED}, the scenarios {@link PopoverPressLegacyCharacterizationTest} runs on the legacy script): the
 *       plain-page baseline, a press outside, Tab and Shift+Tab out of the Popover, a script moving focus out (also a moment after a press inside), the trigger, and the first
 *       Escape being the Popover's and the second the Modal's or Drawer's.</li>
 *   <li>The correction ({@link PopoverPressScenarios#FIXED}): a press on the plain text or the padding of a Popover in a Modal, a Drawer, a Popover in a Popover and the upper of
 *       two stacked Modals leaves it open, text can be selected, a touch tap does the same, and the Escape that follows closes the Popover first.</li>
 * </ul>
 */
class PopoverPressBehaviourTest {

    private static final List<String> SHARED_FAILURES = new ArrayList<>();
    private static final List<String> FIXED_FAILURES = new ArrayList<>();

    @BeforeAll
    static void run() throws Exception {
        ParitySession session = ParitySession.open("popover-press-behaviour");
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir());
             DevToolsSession cdp = new DevToolsSession(session.chrome().executable())) {
            OverlayBrowser.viewport(cdp, 900, 700);
            String url = server.registerRaw(PopoverPressScenarios.page(false, "/ashlar/js/"));
            SHARED_FAILURES.addAll(PopoverPressScenarios.check(cdp, url, "migrated", PopoverPressScenarios.SHARED));
            FIXED_FAILURES.addAll(PopoverPressScenarios.check(cdp, url, "migrated", PopoverPressScenarios.FIXED));
        }
    }

    @Test
    void theMigratedScriptKeepsEveryWayOfLeavingAndTheBaselineOnAPlainPage() {
        assertEquals(List.of(), SHARED_FAILURES);
    }

    @Test
    void aPressInsideAPopoverInAnOverlayLeavesItOpenAndTheNextEscapeClosesItFirst() {
        assertEquals(List.of(), FIXED_FAILURES);
    }
}
