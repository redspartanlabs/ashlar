package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * CHARACTERIZATION: the ORIGINAL overlay.js, modal.js and drawer.js as they were at 621b881 (byte-for-byte copies, provenance-checked below), served together, on the real
 * Modal, Drawer and component markup, with trusted Tab and Shift+Tab. It records what the Tab trap did: everything the correction keeps ({@link FocusTrapScenarios#SHARED})
 * and every escape it corrects ({@link FocusTrapScenarios#LEGACY}): S6 (a tabindex="-1" control counted, and focus on an element that is not a candidate handed to the
 * browser), S6b (disabled, inert and invisible controls counted), S6c (Shift+Tab from the surface), S6d (a lone Modal ignoring focus left outside it), and a summary
 * that Tab skipped. Those are NOT the new contract (that is {@link FocusTrapBehaviourTest}); they are kept here so the record of what changed, and why, is executable.
 */
class FocusTrapLegacyCharacterizationTest {

    static final String MARKER = "// ==== END OF PROVENANCE HEADER (the original file follows byte for byte) ====\n";
    static final Map<String, String[]> ORIGINALS = Map.of(
            "overlay", new String[] {"c96d93b43a36e8e2cf6310755e61cc32bb88775f", "030a4dc8c6aeac41da0b55d986325723ed89ee2fc0b53a60a560a34131cf759b"},
            "modal", new String[] {"a02de9a9829d7008a086e08d7a2db712ae52d738", "ad321f7b93447afac2ec9371c6d49979b3e7520c0ca83a41673a071d42a647e6"},
            "drawer", new String[] {"a11d164086a9b286fc704efafd375ee5cab0c1d2", "439fd8c686540ea74c6e6501e49f57da036b2d52e52175778293b48404fd4fbd"});

    private static final List<String> SHARED_FAILURES = new ArrayList<>();
    private static final List<String> LEGACY_FAILURES = new ArrayList<>();
    private static final List<String> LEGACY_ESCAPES = new ArrayList<>();

    /** The original script below the provenance header (line endings normalized: a Windows checkout writes CRLF, the original is LF). */
    static String original(String name) throws java.io.IOException {
        String fixture = OverlayBrowser.script("/parity/focus-trap/" + name + "-legacy.js");
        int marker = fixture.indexOf(MARKER);
        if (marker < 0) {
            throw new IllegalStateException(name + "-legacy.js has no provenance marker");
        }
        return fixture.substring(marker + MARKER.length());
    }

    @BeforeAll
    static void run() throws Exception {
        ParitySession session = ParitySession.open("focus-trap-legacy-characterization");
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir());
             DevToolsSession cdp = new DevToolsSession(session.chrome().executable())) {
            OverlayBrowser.viewport(cdp, 1000, 800);
            String url = server.registerRaw(FocusTrapBrowser.scenarioPage(FocusTrapBrowser.legacyScripts(server)));
            SHARED_FAILURES.addAll(FocusTrapScenarios.check(cdp, url, "legacy", FocusTrapScenarios.SHARED, false));
            // With the containment invariant the corrected scripts must meet, kept apart: here it only shows that the legacy ones really broke it.
            for (String f : FocusTrapScenarios.check(cdp, url, "legacy", FocusTrapScenarios.LEGACY, true)) {
                (f.contains("| containment |") ? LEGACY_ESCAPES : LEGACY_FAILURES).add(f);
            }
        }
    }

    @Test
    void theLegacyScriptFixturesAreTheOriginalsByteForByte() throws Exception {
        for (Map.Entry<String, String[]> e : ORIGINALS.entrySet()) {
            String fixture = OverlayBrowser.script("/parity/focus-trap/" + e.getKey() + "-legacy.js");
            String header = fixture.substring(0, fixture.indexOf(MARKER));
            assertTrue(header.contains("621b881") && header.contains(e.getValue()[0]) && header.contains(e.getValue()[1]), e.getKey() + ": the header names the commit, the blob and the hash");
            assertEquals(e.getValue()[1], HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(original(e.getKey()).getBytes(StandardCharsets.UTF_8))),
                    e.getKey() + ": the copy below the marker was edited");
        }
        for (String name : List.of("modal", "drawer")) {
            assertTrue(original(name).contains("const FOCUSABLE_SELECTOR = [\n    \"a[href]\",") && original(name).contains("'[tabindex]:not([tabindex=\"-1\"])',")
                    && original(name).contains("function trapTabKey(event) {"), name + ": it is the script before the S6 correction, with its own selector and trap");
        }
        assertFalse(original("overlay").contains("tabTargets") || original("overlay").contains("trapTab"), "overlay.js before the correction held no Tab trap");
    }

    @Test
    void theLegacyScriptsBehaveAsTheCorrectionKeeps() {
        assertEquals(List.of(), SHARED_FAILURES);
    }

    @Test
    void theLegacyScriptsLetTabEscapeAsRecorded() {
        assertEquals(List.of(), LEGACY_FAILURES, "the recorded legacy Tab trap (its escapes included) no longer reproduces");
    }

    @Test
    void theRecordIsNotVacuousTheLegacyTrapReallyBrokeContainment() {
        assertEquals(FocusTrapScenarios.LEGACY.size(), FocusTrapScenarios.FIXED.size());
        for (int i = 0; i < FocusTrapScenarios.LEGACY.size(); i++) {
            assertEquals("legacy " + FocusTrapScenarios.FIXED.get(i).name(), FocusTrapScenarios.LEGACY.get(i).name());
            assertEquals(FocusTrapScenarios.FIXED.get(i).actions(), FocusTrapScenarios.LEGACY.get(i).actions(), "the same actions for both outcomes");
        }
        // Escapes into the page or onto an element Tab never lands on, in both a Modal and a Drawer.
        assertTrue(LEGACY_ESCAPES.size() >= 20, "expected the legacy trap to break containment at least 20 times, got " + LEGACY_ESCAPES.size() + ": " + LEGACY_ESCAPES);
        assertTrue(LEGACY_ESCAPES.stream().anyMatch(f -> f.contains("| legacy Modal:")) && LEGACY_ESCAPES.stream().anyMatch(f -> f.contains("| legacy Drawer:")),
                String.valueOf(LEGACY_ESCAPES));
    }
}
