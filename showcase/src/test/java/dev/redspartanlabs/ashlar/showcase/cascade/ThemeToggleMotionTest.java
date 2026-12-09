package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Theme Toggle's motion, which the parity page switches off to measure states at rest: on a page that does NOT, the button's computed transition (the properties, the duration, the
 * timing function and the delay) in the legacy rendering and in the migrated one, light and dark, at rest and while the pointer is on it, and the color the button has partway
 * through the hover transition, which has to be strictly between the two ends in both. There was no reduced-motion rule in the legacy classes, so there is none to compare, and the
 * test states that: under {@code prefers-reduced-motion: reduce} the legacy and the migrated button still transition identically.
 */
class ThemeToggleMotionTest {

    private static final List<String> FINDINGS = new ArrayList<>();
    private static String midLegacy;
    private static String midMigrated;
    private static String endLegacy;
    private static String startLegacy;

    private static final String READ = "(function(){var b=document.querySelector('[data-theme-toggle]');var s=getComputedStyle(b);"
            + "return [s.transitionProperty,s.transitionDuration,s.transitionTimingFunction,s.transitionDelay,s.backgroundColor].join('|')})()";

    private static String page(List<String> sheets, String theme, String body) {
        StringBuilder links = new StringBuilder();
        sheets.forEach(href -> links.append("<link rel=\"stylesheet\" href=\"").append(href).append("\">"));
        return "<!doctype html><html data-theme=\"" + theme + "\"><head><meta charset=\"utf-8\">" + links + "</head><body style=\"margin:8px\">" + body + "</body></html>";
    }

    @BeforeAll
    static void run() throws Exception {
        ParitySession session = ParitySession.open("theme-toggle-motion");
        String migrated = ThemeToggleBrowser.serverMarkup("tt");
        String legacy = ThemeToggleBrowser.legacy(migrated, ThemeToggleBrowser.legacyClasses());
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir());
             DevToolsSession cdp = new DevToolsSession(session.chrome().executable())) {
            for (String theme : List.of("light", "dark")) {
                String legacyUrl = server.registerRaw(page(ThemeToggleBrowser.legacySheets(), theme, legacy));
                String migratedUrl = server.registerRaw(page(List.of(ParityFrames.APP), theme, migrated));
                cdp.navigate(legacyUrl);
                String restLegacy = cdp.evaluate(READ);
                cdp.navigate(migratedUrl);
                String restMigrated = cdp.evaluate(READ);
                if (!restLegacy.equals(restMigrated)) {
                    FINDINGS.add(theme + " at rest: " + restLegacy + " -> " + restMigrated);
                }
                if (theme.equals("light")) {
                    startLegacy = restLegacy;
                    midLegacy = midway(cdp, legacyUrl);
                    midMigrated = midway(cdp, migratedUrl);
                    endLegacy = settled(cdp, legacyUrl);
                }
            }
            // Under reduced motion the legacy classes had no rule, so the two must still agree.
            cdp.call("Emulation.setEmulatedMedia", "{\"features\":[{\"name\":\"prefers-reduced-motion\",\"value\":\"reduce\"}]}");
            cdp.navigate(server.registerRaw(page(ThemeToggleBrowser.legacySheets(), "light", legacy)));
            String reducedLegacy = cdp.evaluate(READ);
            cdp.navigate(server.registerRaw(page(List.of(ParityFrames.APP), "light", migrated)));
            String reducedMigrated = cdp.evaluate(READ);
            if (!reducedLegacy.equals(reducedMigrated)) {
                FINDINGS.add("reduced motion: " + reducedLegacy + " -> " + reducedMigrated);
            }
            if (!reducedLegacy.startsWith("color, background-color")) {
                FINDINGS.add("the legacy button keeps its transition under reduced motion (it had no rule for it): " + reducedLegacy);
            }
        }
    }

    private static void moveTo(DevToolsSession cdp, double x, double y) throws Exception {
        cdp.call("Input.dispatchMouseEvent", "{\"type\":\"mouseMoved\",\"x\":" + x + ",\"y\":" + y + ",\"button\":\"none\"}");
    }

    /** The background color a moment into the hover transition, with the pointer really on the button. */
    private static String midway(DevToolsSession cdp, String url) throws Exception {
        cdp.navigate(url);
        String box = cdp.evaluate("(function(){var r=document.querySelector('[data-theme-toggle]').getBoundingClientRect();return (r.left+r.width/2)+','+(r.top+r.height/2)})()");
        moveTo(cdp, Double.parseDouble(box.split(",")[0]), Double.parseDouble(box.split(",")[1]));
        Thread.sleep(60);
        return cdp.evaluate("getComputedStyle(document.querySelector('[data-theme-toggle]')).backgroundColor");
    }

    private static String settled(DevToolsSession cdp, String url) throws Exception {
        cdp.navigate(url);
        String box = cdp.evaluate("(function(){var r=document.querySelector('[data-theme-toggle]').getBoundingClientRect();return (r.left+r.width/2)+','+(r.top+r.height/2)})()");
        moveTo(cdp, Double.parseDouble(box.split(",")[0]), Double.parseDouble(box.split(",")[1]));
        Thread.sleep(600);
        return cdp.evaluate("getComputedStyle(document.querySelector('[data-theme-toggle]')).backgroundColor");
    }

    @Test
    void theTransitionIsTheSameInTheLegacyAndTheMigratedButtonInBothThemesAndUnderReducedMotion() {
        assertEquals(List.of(), FINDINGS);
    }

    @Test
    void theLegacyButtonFadesItsColorsOver150msWithTheStandardEase() {
        String[] p = startLegacy.split("\\|");
        assertTrue(p[0].startsWith("color, background-color, border-color"), p[0]);
        assertEquals("0.15s", p[1]);
        assertEquals("cubic-bezier(0.4, 0, 0.2, 1)", p[2]);
        assertEquals("0s", p[3]);
    }

    @Test
    void aMomentIntoTheHoverTransitionBothButtonsAreBetweenTheTwoColorsNotAtEitherEnd() {
        String rest = startLegacy.split("\\|")[4];
        assertTrue(!midLegacy.equals(rest) && !midLegacy.equals(endLegacy), "legacy is partway: " + rest + " -> " + midLegacy + " -> " + endLegacy);
        assertTrue(!midMigrated.equals(rest) && !midMigrated.equals(endLegacy), "migrated is partway: " + rest + " -> " + midMigrated + " -> " + endLegacy);
    }
}
