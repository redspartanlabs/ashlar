package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * CHARACTERIZATION: the ORIGINAL popover.js (the frozen fixture {@code /parity/floating/popover-legacy.js}, a verbatim copy whose hash {@link FloatingLegacyCharacterizationTest}
 * checks) inside the migrated Modal and Drawer, with trusted input. It records what the script did when a press landed on a part of the Popover that takes no focus (issue 45),
 * so that the corrected script can be required to differ in exactly those places ({@link PopoverPressBehaviourTest}):
 *
 * <ul>
 *   <li>the shared scenarios: the plain-page baseline and every way of leaving the correction must not change;</li>
 *   <li>the defect: in a Modal, a Drawer, a Popover in a Popover in a Modal and the upper of two stacked Modals, a press on the text or the padding (mouse or touch) closed the
 *       Popover, a drag could not select its text, and the Escape that followed closed the whole Modal or Drawer.</li>
 * </ul>
 *
 * <p>The Modal and the Drawer are the migrated ones (their real scripts and stylesheet); the Popover is in its legacy markup with the legacy stylesheet it needs, because the
 * legacy script toggles Tailwind classes. The defect is in what the script does with focus, which neither decides.
 */
class PopoverPressLegacyCharacterizationTest {

    private static final List<String> SHARED_FAILURES = new ArrayList<>();
    private static final List<String> DEFECT_FAILURES = new ArrayList<>();

    @BeforeAll
    static void run() throws Exception {
        ParitySession session = ParitySession.open("popover-press-legacy-characterization");
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir());
             DevToolsSession cdp = new DevToolsSession(session.chrome().executable())) {
            OverlayBrowser.viewport(cdp, 900, 700);
            String scripts = server.registerScriptsOverAshlar(Map.of("popover.js", FloatingLegacyCharacterizationTest.original("popover")));
            String url = server.registerRaw(PopoverPressScenarios.page(true, scripts));
            SHARED_FAILURES.addAll(PopoverPressScenarios.check(cdp, url, "legacy", PopoverPressScenarios.SHARED));
            DEFECT_FAILURES.addAll(PopoverPressScenarios.check(cdp, url, "legacy", PopoverPressScenarios.LEGACY));
        }
    }

    @Test
    void theLegacyScriptStillHasTheHandlerTheDefectLivesIn() throws Exception {
        String original = FloatingLegacyCharacterizationTest.original("popover");
        assertTrue(original.contains("if (opened && movingTo && !root.contains(movingTo)) {"), "the focusout rule that reads focus moving to any outside element as leaving");
        assertTrue(!original.contains("mousedown") && !original.contains("pointerdown"), "the original has no press handling at all");
    }

    @Test
    void theLegacyScriptBehavesAsTheSharedScenariosDescribe() {
        assertEquals(List.of(), SHARED_FAILURES);
    }

    @Test
    void theLegacyScriptClosedAPopoverWhoseTextOrPaddingWasPressedInsideAnOverlay() {
        assertEquals(List.of(), DEFECT_FAILURES, "the recorded legacy defect (issue 45) no longer reproduces");
    }
}
