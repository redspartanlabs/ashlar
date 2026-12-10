package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Toast's motion, which the parity page switches off to measure states at rest: on a page that does NOT, the toast's computed transition (the properties, the duration, the timing function and
 * the delay) in the legacy rendering and in the migrated one, light and dark, and under {@code prefers-reduced-motion: reduce}; the opacity and the offset a moment into the entry, which have
 * to be strictly between the two ends in both; the swipe's inline {@code transform}, which has to ADD to the state's own offset (the individual {@code translate} property) in both, in the open
 * state and in the closed one; and the exit slide of a swiped toast, which is a transition of that inline {@code transform} and so needs {@code transform} among the transitioned properties.
 * The 200ms has to match {@code TRANSITION_DURATION_MS} in {@code toast.js}, which waits that long for the exit.
 */
class ToastMotionTest {

    private static final List<String> FINDINGS = new ArrayList<>();
    private static String legacyRest;
    private static String legacyEntry;
    private static String migratedEntry;
    private static String legacyEnd;
    private static String legacyReduced;
    private static String legacyCompose;
    private static String migratedCompose;
    private static String legacyExit;
    private static String migratedExit;

    private static final String READ = "(function(){var s=getComputedStyle(document.getElementById('m'));return [s.transitionProperty,s.transitionDuration,s.transitionTimingFunction,s.transitionDelay].join('|')})()";
    private static final String STATE = "(function(){var s=getComputedStyle(document.getElementById('m'));return s.opacity+'|'+s.translate})()";

    private static String page(List<String> sheets, String theme, String body) {
        StringBuilder links = new StringBuilder();
        sheets.forEach(href -> links.append("<link rel=\"stylesheet\" href=\"").append(href).append("\">"));
        return "<!doctype html><html data-theme=\"" + theme + "\"><head><meta charset=\"utf-8\">" + links + "</head><body style=\"margin:8px;width:600px\">" + body + "</body></html>";
    }

    @BeforeAll
    static void run() throws Exception {
        ParitySession session = ParitySession.open("toast-motion");
        ToastLegacyMarkup legacyMarkup = new ToastLegacyMarkup();
        String migrated = ToastBrowser.toast("m", new ToastBrowser.Spec("info", "Motion", "A moment into the entry."));
        String legacy = legacyMarkup.rewriteKeepingIconClasses(migrated);
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir());
             DevToolsSession cdp = new DevToolsSession(session.chrome().executable())) {
            for (String theme : List.of("light", "dark")) {
                String legacyUrl = server.registerRaw(page(ToastBrowser.legacySheets(), theme, legacy));
                String migratedUrl = server.registerRaw(page(List.of(ParityFrames.APP), theme, migrated));
                cdp.navigate(legacyUrl);
                String restLegacy = cdp.evaluate(READ);
                cdp.navigate(migratedUrl);
                String restMigrated = cdp.evaluate(READ);
                if (!restLegacy.equals(restMigrated)) {
                    FINDINGS.add(theme + " at rest: " + restLegacy + " -> " + restMigrated);
                }
                if (theme.equals("light")) {
                    legacyRest = restLegacy;
                    legacyEntry = entry(cdp, legacyUrl);
                    migratedEntry = entry(cdp, migratedUrl);
                    cdp.navigate(legacyUrl);
                    Thread.sleep(500);
                    legacyEnd = cdp.evaluate(STATE);
                    legacyCompose = compose(cdp, legacyUrl);
                    migratedCompose = compose(cdp, migratedUrl);
                    legacyExit = exit(cdp, legacyUrl);
                    migratedExit = exit(cdp, migratedUrl);
                }
            }
            // The legacy classes carried motion-reduce:transition-none, so the two must agree here too.
            OverlayBrowser.reducedMotion(cdp, true);
            cdp.navigate(server.registerRaw(page(ToastBrowser.legacySheets(), "light", legacy)));
            legacyReduced = cdp.evaluate(READ);
            cdp.navigate(server.registerRaw(page(List.of(ParityFrames.APP), "light", migrated)));
            String reducedMigrated = cdp.evaluate(READ);
            if (!legacyReduced.equals(reducedMigrated)) {
                FINDINGS.add("reduced motion: " + legacyReduced + " -> " + reducedMigrated);
            }
        }
    }

    /** The opacity and the offset 100ms into the entry (closed, then open, as toast.js does it). */
    private static String entry(DevToolsSession cdp, String url) throws Exception {
        cdp.navigate(url);
        cdp.evaluate("(function(){var t=document.getElementById('m');t.dataset.toastState='closed';t.style.transition='none';void t.offsetWidth;t.style.transition='';t.dataset.toastState='open';return 'ok'})()");
        Thread.sleep(100);
        return cdp.evaluate(STATE);
    }

    /** How far the toast is from its open resting place with a swipe's inline transform, and with the closed state, and with both, the transition off as it is while a pointer drags. */
    private static String compose(DevToolsSession cdp, String url) throws Exception {
        cdp.navigate(url);
        Thread.sleep(300);
        return cdp.evaluate("(function(){var t=document.getElementById('m');t.style.transition='none';var base=t.getBoundingClientRect().left;var out=[];"
                + "var at=function(){void t.offsetWidth;out.push(String(Math.round((t.getBoundingClientRect().left-base)*10)/10))};"
                + "t.style.transform='translateX(60px)';at();"
                + "t.style.transform='';t.dataset.toastState='closed';at();"
                + "t.style.transform='translateX(60px)';at();"
                + "return out.join('|')})()");
    }

    /** How far the swiped toast has slid 100ms into the exit and after it, with the transition on (it is a transition of the inline transform). */
    private static String exit(DevToolsSession cdp, String url) throws Exception {
        cdp.navigate(url);
        Thread.sleep(300);
        cdp.evaluate("(function(){var t=document.getElementById('m');t.dataset.__x=String(t.getBoundingClientRect().left);t.style.transform='translateX(400px)';t.style.opacity='0';return 'ok'})()");
        Thread.sleep(100);
        String mid = cdp.evaluate("(function(){var t=document.getElementById('m');return String(Math.round((t.getBoundingClientRect().left-Number(t.dataset.__x))))})()");
        Thread.sleep(400);
        String end = cdp.evaluate("(function(){var t=document.getElementById('m');return String(Math.round((t.getBoundingClientRect().left-Number(t.dataset.__x))))+'|'+getComputedStyle(t).opacity})()");
        return mid + "|" + end;
    }

    @Test
    void theTransitionIsTheSameInTheLegacyAndTheMigratedToastInBothThemesAndUnderReducedMotion() {
        assertEquals(List.of(), FINDINGS);
    }

    @Test
    void theLegacyToastSlidesAndFadesOver200msWithEaseOutAndTransitionsTheSwipesTransformToo() {
        String[] p = legacyRest.split("\\|");
        assertTrue(p[0].contains("opacity") && p[0].contains("translate") && p[0].contains("transform"), p[0]);
        assertEquals("0.2s", p[1].split(", ")[0]);
        assertTrue(p[1].chars().filter(c -> c == ',').count() == p[0].chars().filter(c -> c == ',').count() || !p[1].contains(","), "one duration for every property: " + p[1]);
        assertEquals("cubic-bezier(0, 0, 0.2, 1)", p[2].split("\\), ")[0].endsWith(")") ? p[2].split("\\), ")[0] : p[2].split("\\), ")[0] + ")");
        assertEquals("0s", p[3].split(", ")[0]);
        assertTrue(legacyReduced.startsWith("none|"), "reduced motion removes the transition: " + legacyReduced);
    }

    @Test
    void aMomentIntoTheEntryBothToastsAreBetweenTheClosedAndTheOpenState() {
        for (String entry : List.of(legacyEntry, migratedEntry)) {
            String[] p = entry.split("\\|");
            double opacity = Double.parseDouble(p[0]);
            double offset = Double.parseDouble(p[1].replace("px", "").split(" ")[0]);
            assertTrue(opacity > 0 && opacity < 1, "partway through the fade: " + entry);
            assertTrue(offset > 0 && offset < 16, "partway through the slide: " + entry);
        }
        assertEquals("1|0px", legacyEnd, "the open state at rest");
    }

    @Test
    void theSwipesInlineTransformAddsToTheStatesOwnOffsetInBothToasts() {
        assertEquals(legacyCompose, migratedCompose);
        // open and swiped: 60 (the swipe); closed: 16 (the state's offset, the individual translate property); closed and swiped: 76 (both)
        assertEquals("60|16|76", legacyCompose);
    }

    @Test
    void theExitSlideOfASwipedToastIsATransitionOfTheInlineTransformInBothToasts() {
        for (String exit : List.of(legacyExit, migratedExit)) {
            String[] p = exit.split("\\|");
            int mid = Integer.parseInt(p[0]);
            assertTrue(mid > 0 && mid < 400, "partway through the exit slide (where exactly depends on the clock): " + exit);
            assertEquals("400", p[1], "at the end of the exit slide: " + exit);
            assertEquals("0", p[2], "faded out: " + exit);
        }
    }
}
