package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Computed-style parity WITHOUT Tailwind: the cases of {@link ComboboxParityTest}, made with the same trusted input, on a page with no page-wide Tailwind at all: the legacy markup and script
 * on the scoped legacy stylesheet (the legacy component's own utilities, the legacy Icon's, and the few preflight rules they relied on, for their own elements only) against the migrated
 * markup and script on Ashlar's real generated stylesheet alone. That is the proof that the migrated Combobox needs nothing from Tailwind: no utility, no preflight, no theme variable (every
 * palette, radius and width variable it reads has its exact Tailwind value as the fallback).
 *
 * <p>Exact, with the same single documented box-shadow normalization, the same stylesheet comparison as {@link OverlayTailwindFreeTest#comparable} (the STYLE of a border whose width is 0px),
 * and the same approved first-paint error correction kept apart as in {@link ComboboxParityTest}: only the four first-paint error cases may differ from the legacy first paint, only in the
 * input's border colors and focus ring, and the three with a reference must equal the legacy field after its {@code invalid} event. The page's own {@code form} and submit {@code button} are
 * not the component's: they are left out of the comparison (they are raw on both sides). So are the hidden select and its options, in one respect only: the scoped legacy stylesheet leaves
 * them to the browser (no Preflight reset), as the migrated rendering does, so they are compared as the browser's own on both sides; the check of the scoped stylesheet against the full legacy
 * oracle leaves them out, because the full oracle did reset them (they are clipped to a pixel and invisible; this is a limit of "Tailwind removed" for an invisible control, reported as such).
 *
 * <p>Both bare pages carry the showcase's page environment ({@link ParityFrames#environment}), so what the component inherits from the page is the same as on the full Tailwind page. The
 * scoped legacy stylesheet is itself checked: in the same configurations it computes exactly what the full legacy oracle does for every component element, so it is a faithful stand-in.
 */
class ComboboxTailwindFreeTest {

    private static final List<String> FINDINGS = new ArrayList<>();
    private static final List<String> SCOPED_VS_FULL = new ArrayList<>();
    private static final List<String> DOCUMENTED = new ArrayList<>();
    private static final Set<String> DOCUMENTED_CASES = new TreeSet<>();
    private static final List<String> CORRECTION = new ArrayList<>();
    private static final Map<String, Integer> APPLIED = new LinkedHashMap<>();
    private static final Set<String> DOCUMENTED_PROPERTIES = Set.of("border-top-color", "border-right-color", "border-bottom-color", "border-left-color", "box-shadow");
    private static int configurations;
    private static int measuredValues;

    /** The component's own elements only: the page's form and submit button are not part of it, nor are the scripts the page loads inside it (never rendered). */
    private static String component(String measurement, String... also) {
        return measurement.lines().filter(l -> {
            String name = l.split("\t", -1)[0];
            if (name.endsWith(":form") || name.endsWith(":button") || name.endsWith(":script")) {
                return false;
            }
            for (String tag : also) {
                if (name.endsWith(":" + tag)) {
                    return false;
                }
            }
            return true;
        }).collect(Collectors.joining("\n"));
    }

    /** What the migrated rendering is compared on: everything of the component, the hidden select and its options included (the browser's own, on both sides). */
    private static String comparable(String measurement) {
        return OverlayTailwindFreeTest.comparable(component(measurement));
    }

    /**
     * What the scoped legacy stylesheet is checked against the full legacy oracle on: all of it but the hidden select and its options, which the scoped stylesheet leaves to the browser on
     * purpose (the full oracle applied Tailwind's Preflight reset to them; they are clipped to a pixel and invisible).
     */
    private static String standIn(String measurement) {
        return OverlayTailwindFreeTest.comparable(component(measurement, "select", "option"));
    }

    @BeforeAll
    static void run() throws Exception {
        ParitySession session = ParitySession.open("combobox-tailwind-free");
        String environment = ParityFrames.environment(session.generatedDir());
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            String legacyBase = server.registerScriptsOverAshlar(Map.of("combobox.js", ComboboxBrowser.resource("/parity/combobox/combobox-legacy.js")));
            String currentBase = server.ashlarScript("");
            for (ParityConfigs.Config config : ParityConfigs.all()) {
                String scopedUrl = server.registerRaw(ComboboxStates.page(List.of(ParityFrames.generated("combobox-legacy-scoped.css")), config, true, legacyBase, true, environment));
                String ashlarUrl = server.registerRaw(ComboboxStates.page(List.of(ParityFrames.ASHLAR), config, false, currentBase, true, environment));
                String fullUrl = server.registerRaw(ComboboxStates.page(List.of(ParityFrames.generated("combobox-oracle.css")), config, true, legacyBase, true, ""));
                String scoped;
                String ashlar;
                String full;
                try (DevToolsSession cdp = new DevToolsSession(session.chrome().executable())) {
                    OverlayBrowser.viewport(cdp, 1000, 900);
                    scoped = ComboboxParityTest.measure(cdp, scopedUrl);
                    ashlar = ComboboxParityTest.measure(cdp, ashlarUrl);
                    full = ComboboxParityTest.measure(cdp, fullUrl);
                }
                configurations++;
                measuredValues += ashlar.split("\n").length;
                for (int i = 0; i < ComboboxStates.CASES.size(); i++) {
                    ComboboxStates.Case c = ComboboxStates.CASES.get(i);
                    String id = ComboboxStates.id(i) + ":";
                    String where = config.id() + " " + c.key() + " (" + id + ")";
                    String scopedLines = comparable(OverlayBrowser.slice(scoped, id));
                    String ashlarLines = comparable(OverlayBrowser.slice(ashlar, id));
                    SCOPED_VS_FULL.addAll(TextEntryBrowser.differences(where + " scoped vs full", standIn(OverlayBrowser.slice(full, id)), standIn(OverlayBrowser.slice(scoped, id)), new LinkedHashMap<>()));
                    if (c.reference() != null) {
                        int ref = ComboboxStates.indexOf(c.reference());
                        String afterInvalid = comparable(OverlayBrowser.slice(scoped, ComboboxStates.id(ref) + ":")).replace(ComboboxStates.id(ref) + ":", id);
                        CORRECTION.addAll(TextEntryBrowser.differences(where + " == legacy " + c.reference(), afterInvalid, ashlarLines, APPLIED));
                    } else if (c.firstPaintError()) {
                        List<String> found = TextEntryBrowser.differences(where, scopedLines, ashlarLines, APPLIED);
                        DOCUMENTED.addAll(found);
                        if (!found.isEmpty()) {
                            DOCUMENTED_CASES.add(where);
                        }
                    } else {
                        FINDINGS.addAll(TextEntryBrowser.differences(where, scopedLines, ashlarLines, APPLIED));
                    }
                }
            }
        }
    }

    @Test
    void everyCaseComputesTheSameWithoutTailwindInEveryConfiguration() {
        assertEquals(List.of(), FINDINGS.size() > 60 ? FINDINGS.subList(0, 60) : FINDINGS);
    }

    @Test
    void theApprovedFirstPaintErrorCorrectionIsTheSameWithoutTailwind() {
        List<String> elsewhere = DOCUMENTED.stream().filter(line -> {
            String[] parts = line.split(" \\| ");
            return !(parts[1].endsWith(":input") && DOCUMENTED_PROPERTIES.contains(parts[2]));
        }).toList();
        assertEquals(List.of(), elsewhere.size() > 30 ? elsewhere.subList(0, 30) : elsewhere);
        assertEquals(22 * 4, DOCUMENTED_CASES.size(), DOCUMENTED_CASES.toString());
        assertEquals(List.of(), CORRECTION.size() > 30 ? CORRECTION.subList(0, 30) : CORRECTION);
    }

    @Test
    void theScopedLegacyStylesheetIsAFaithfulStandInForTheFullLegacyOracle() {
        assertEquals(List.of(), SCOPED_VS_FULL.size() > 60 ? SCOPED_VS_FULL.subList(0, 60) : SCOPED_VS_FULL);
    }

    @Test
    void allTwentyTwoConfigurationsWereMeasuredAndOnlyTheDocumentedNormalizationApplied() {
        assertEquals(22, configurations);
        assertEquals(30, ComboboxStates.CASES.size());
        assertTrue(measuredValues > 100_000, "measured values: " + measuredValues);
        assertTrue(Set.of("invisible-shadow-layers").containsAll(APPLIED.keySet()), APPLIED.toString());
    }
}
