package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Computed-style parity WITHOUT Tailwind: the states of {@link DateRangePickerParityTest}, made with the same trusted input, on a page with no page-wide Tailwind at all: the frozen legacy
 * wrapper and script on Ashlar's stylesheet and the scoped legacy stylesheet (the legacy wrapper's own utilities, and the few preflight rules they relied on, for their own elements only)
 * against the migrated markup and script on Ashlar's real generated stylesheet alone. That is the proof that the migrated Date Range Picker needs nothing from Tailwind: no utility, no
 * preflight, no theme variable (every palette variable it reads has its exact Tailwind value as the fallback).
 *
 * <p>Exact, with the same single documented box-shadow normalization and the same stylesheet comparison as {@link OverlayTailwindFreeTest#comparable} (the STYLE of a border whose width is
 * 0px). The page's own {@code form} and submit {@code button} are not the component's: they are left out. So is the hidden input, from the check of the scoped stylesheet against the full legacy
 * oracle only: the full oracle reset it (it is clipped to a pixel and invisible), and both sides of the Tailwind-free comparison leave it to the browser.
 *
 * <p>Both bare pages carry the showcase's page environment ({@link ParityFrames#environment}), so what the component inherits from the page is the same as on the full Tailwind page.
 */
class DateRangePickerTailwindFreeTest {

    private static final List<String> FINDINGS = new ArrayList<>();
    private static final List<String> SCOPED_VS_FULL = new ArrayList<>();
    private static final Map<String, Integer> APPLIED = new LinkedHashMap<>();
    private static int configurations;
    private static int measuredValues;
    private static int comparedCases;

    /** What the scoped legacy stylesheet is checked against the full legacy oracle on: the component without its hidden inputs and without the page's wrapper around it. */
    private static String standIn(String measurement, DateRangePickerStates.Case c) {
        String lines = SelectTailwindFreeTest.component(measurement, c.form(), "input");
        if (!DateRangePickerBrowser.VARIANTS.get(c.variant()).before().isEmpty()) {
            // The Filter Bar's wrapper is not the component's: raw on both sides, so the full oracle's page-wide preflight is not what the scoped stylesheet stands in for.
            lines = lines.lines().filter(l -> !l.split("\t", -1)[0].split(":")[1].equals("0")).collect(Collectors.joining("\n"));
        }
        return OverlayTailwindFreeTest.comparable(lines);
    }

    private static String comparable(String measurement, boolean form) {
        return OverlayTailwindFreeTest.comparable(SelectTailwindFreeTest.component(measurement, form));
    }

    @BeforeAll
    static void run() throws Exception {
        ParitySession session = ParitySession.open("date-range-picker-tailwind-free");
        String environment = ParityFrames.environment(session.generatedDir());
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            String legacyBase = server.registerScriptsOverAshlar(Map.of("date-range-picker.js", DateRangePickerBrowser.legacyScript()));
            String currentBase = server.ashlarScript("");
            for (ParityConfigs.Config config : ParityConfigs.all()) {
                String scopedUrl = server.registerRaw(DateRangePickerStates.page(List.of(ParityFrames.ASHLAR, ParityFrames.generated("date-range-picker-legacy-scoped.css")), config, true, legacyBase, true, environment));
                String ashlarUrl = server.registerRaw(DateRangePickerStates.page(List.of(ParityFrames.ASHLAR), config, false, currentBase, true, environment));
                String fullUrl = server.registerRaw(DateRangePickerStates.page(DateRangePickerBrowser.sheets(true), config, true, legacyBase, true, ""));
                String scoped;
                String ashlar;
                String full;
                try (DevToolsSession cdp = DateRangePickerStates.pinned(new DevToolsSession(session.chrome().executable()))) {
                    scoped = DateRangePickerStates.measure(cdp, scopedUrl, config);
                    ashlar = DateRangePickerStates.measure(cdp, ashlarUrl, config);
                    full = DateRangePickerStates.measure(cdp, fullUrl, config);
                }
                configurations++;
                measuredValues += ashlar.split("\n").length;
                for (int i : DateRangePickerStates.casesFor(config)) {
                    comparedCases++;
                    DateRangePickerStates.Case c = DateRangePickerStates.CASES.get(i);
                    String id = DateRangePickerStates.id(i) + ":";
                    String where = config.id() + " " + c.key() + " (" + id + ")";
                    SCOPED_VS_FULL.addAll(TextEntryBrowser.differences(where + " scoped vs full", standIn(OverlayBrowser.slice(full, id), c),
                            standIn(OverlayBrowser.slice(scoped, id), c), new LinkedHashMap<>()));
                    FINDINGS.addAll(TextEntryBrowser.differences(where, comparable(OverlayBrowser.slice(scoped, id), c.form()), comparable(OverlayBrowser.slice(ashlar, id), c.form()), APPLIED));
                }
            }
        }
    }

    @Test
    void everyStateComputesTheSameWithoutTailwindInEveryConfiguration() {
        assertEquals(List.of(), FINDINGS.size() > 60 ? FINDINGS.subList(0, 60) : FINDINGS);
    }

    @Test
    void theScopedLegacyStylesheetIsAFaithfulStandInForTheFullLegacyOracle() {
        assertEquals(List.of(), SCOPED_VS_FULL.size() > 60 ? SCOPED_VS_FULL.subList(0, 60) : SCOPED_VS_FULL);
    }

    @Test
    void allTwentyTwoConfigurationsWereMeasuredAndOnlyTheDocumentedNormalizationApplied() {
        assertEquals(22, configurations);
        long responsive = DateRangePickerStates.CASES.stream().filter(DateRangePickerStates.Case::responsive).count();
        assertEquals(22L * (DateRangePickerStates.CASES.size() - responsive) + 4L * responsive, comparedCases);
        assertTrue(measuredValues > 500_000, "measured values: " + measuredValues);
        assertTrue(Set.of("invisible-shadow-layers").containsAll(APPLIED.keySet()), APPLIED.toString());
    }
}
