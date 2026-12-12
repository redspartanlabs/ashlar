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
 * Computed-style parity WITHOUT Tailwind: the cases of {@link SelectParityTest}, made with the same trusted input, on a page with no page-wide Tailwind at all: the legacy markup and script on
 * the scoped legacy stylesheet (the legacy component's own utilities, the legacy Icon's, and the few preflight rules they relied on, for their own elements only) against the migrated markup
 * and script on Ashlar's real generated stylesheet alone. That is the proof that the migrated Select needs nothing from Tailwind: no utility, no preflight, no theme variable (every palette,
 * radius and width variable it reads has its exact Tailwind value as the fallback).
 *
 * <p>Exact, with the same single documented box-shadow normalization and the same stylesheet comparison as {@link OverlayTailwindFreeTest#comparable} (the STYLE of a border whose width is 0px).
 * The page's own {@code form} and submit {@code button} are not the component's: they are left out of the comparison (they are raw on both sides). So are the hidden select and its options, in
 * one respect only: the scoped legacy stylesheet leaves them to the browser (no Preflight reset), as the migrated rendering does, so they are compared as the browser's own on both sides; the
 * check of the scoped stylesheet against the full legacy oracle leaves them out, because the full oracle did reset them (they are clipped to a pixel and invisible; this is a limit of
 * "Tailwind removed" for an invisible control, reported as such).
 *
 * <p>Both bare pages carry the showcase's page environment ({@link ParityFrames#environment}), so what the component inherits from the page is the same as on the full Tailwind page. The
 * scoped legacy stylesheet is itself checked: in the same configurations it computes exactly what the full legacy oracle does for every component element, so it is a faithful stand-in.
 */
class SelectTailwindFreeTest {

    private static final List<String> FINDINGS = new ArrayList<>();
    private static final List<String> SCOPED_VS_FULL = new ArrayList<>();
    private static final Map<String, Integer> APPLIED = new LinkedHashMap<>();
    private static int configurations;
    private static int measuredValues;

    /**
     * The component's own elements only: the page's form, its submit button (the last element of a form case; the trigger is also a button, so the position tells them apart) and the scripts
     * the page loads inside it (never rendered) are not part of it, nor are the tags in {@code also}.
     */
    static String component(String measurement, boolean form, String... also) {
        List<String> lines = measurement.lines().toList();
        int last = lines.stream().mapToInt(l -> Integer.parseInt(l.split("\t", -1)[0].split(":")[1])).max().orElse(-1);
        return lines.stream().filter(l -> {
            String[] name = l.split("\t", -1)[0].split(":");
            String tag = name[2];
            if (tag.equals("form") || tag.equals("script") || (form && Integer.parseInt(name[1]) == last)) {
                return false;
            }
            return !List.of(also).contains(tag);
        }).collect(Collectors.joining("\n"));
    }

    /** What the migrated rendering is compared on: everything of the component, the hidden select and its options included (the browser's own, on both sides). */
    private static String comparable(String measurement, boolean form) {
        return OverlayTailwindFreeTest.comparable(component(measurement, form));
    }

    /**
     * What the scoped legacy stylesheet is checked against the full legacy oracle on: all of it but the hidden select and its options, which the scoped stylesheet leaves to the browser on
     * purpose (the full oracle applied Tailwind's Preflight reset to them; they are clipped to a pixel and invisible).
     */
    private static String standIn(String measurement, SelectStates.Case c) {
        String lines = component(measurement, c.form(), "select", "option");
        if (!SelectBrowser.VARIANTS.get(c.variant()).before().isEmpty()) {
            // The page's wrapper (the navbar's, the Filter Bar's) is not the component's: raw on both sides, so the full oracle's page-wide preflight is not what the scoped stylesheet stands in for.
            lines = lines.lines().filter(l -> !l.split("\t", -1)[0].split(":")[1].equals("0")).collect(Collectors.joining("\n"));
        }
        return OverlayTailwindFreeTest.comparable(lines);
    }

    @BeforeAll
    static void run() throws Exception {
        ParitySession session = ParitySession.open("select-tailwind-free");
        String environment = ParityFrames.environment(session.generatedDir());
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            String legacyBase = server.registerScriptsOverAshlar(Map.of("select.js", SelectBrowser.resource("/parity/select/select-legacy.js")));
            String currentBase = server.ashlarScript("");
            for (ParityConfigs.Config config : ParityConfigs.all()) {
                String scopedUrl = server.registerRaw(SelectStates.page(List.of(ParityFrames.generated("select-legacy-scoped.css")), config, true, legacyBase, true, environment));
                String ashlarUrl = server.registerRaw(SelectStates.page(List.of(ParityFrames.ASHLAR), config, false, currentBase, true, environment));
                String fullUrl = server.registerRaw(SelectStates.page(List.of(ParityFrames.generated("select-oracle.css")), config, true, legacyBase, true, ""));
                String scoped;
                String ashlar;
                String full;
                try (DevToolsSession cdp = new DevToolsSession(session.chrome().executable())) {
                    OverlayBrowser.viewport(cdp, 1000, 900);
                    scoped = SelectParityTest.measure(cdp, scopedUrl);
                    ashlar = SelectParityTest.measure(cdp, ashlarUrl);
                    full = SelectParityTest.measure(cdp, fullUrl);
                }
                configurations++;
                measuredValues += ashlar.split("\n").length;
                for (int i = 0; i < SelectStates.CASES.size(); i++) {
                    SelectStates.Case c = SelectStates.CASES.get(i);
                    String id = SelectStates.id(i) + ":";
                    String where = config.id() + " " + c.key() + " (" + id + ")";
                    SCOPED_VS_FULL.addAll(TextEntryBrowser.differences(where + " scoped vs full", standIn(OverlayBrowser.slice(full, id), c),
                            standIn(OverlayBrowser.slice(scoped, id), c), new LinkedHashMap<>()));
                    FINDINGS.addAll(TextEntryBrowser.differences(where, comparable(OverlayBrowser.slice(scoped, id), c.form()), comparable(OverlayBrowser.slice(ashlar, id), c.form()), APPLIED));
                }
            }
        }
    }

    @Test
    void everyCaseComputesTheSameWithoutTailwindInEveryConfiguration() {
        assertEquals(List.of(), FINDINGS.size() > 60 ? FINDINGS.subList(0, 60) : FINDINGS);
    }

    @Test
    void theScopedLegacyStylesheetIsAFaithfulStandInForTheFullLegacyOracle() {
        assertEquals(List.of(), SCOPED_VS_FULL.size() > 60 ? SCOPED_VS_FULL.subList(0, 60) : SCOPED_VS_FULL);
    }

    @Test
    void allTwentyTwoConfigurationsWereMeasuredAndOnlyTheDocumentedNormalizationApplied() {
        assertEquals(22, configurations);
        assertEquals(37, SelectStates.CASES.size());
        assertTrue(measuredValues > 100_000, "measured values: " + measuredValues);
        assertTrue(Set.of("invisible-shadow-layers").containsAll(APPLIED.keySet()), APPLIED.toString());
    }
}
