package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Freezes the Filter Bar as it was before its CSS migration (558271c): the wrapper its template emitted, what a page gets from the controls inside it (recorded in
 * {@code filter-bar-legacy-transcripts.txt}), and what the wrapper does to its direct children. Everything here is the FROZEN rendering: it never calls the real template.
 *
 * <p>The findings named {@code FB-L01} to {@code FB-L04} are recorded as they are, not corrected: the migration must reproduce them. Each was first observed in Chrome on Windows with markup
 * inserted into a page; here they are stated on the harness's page. They say nothing about other browsers.
 */
class FilterBarLegacyCharacterizationTest {

    /** SHA-256 of the frozen wrapper (LF line endings). */
    private static final String FIXTURE_SHA256 = "68929ac5ef1b5d31b9b6bc0dd5052c56565b6f83b50695f10132eb79784e4e2c";

    private static String actual;
    private static String recorded;
    private static final Map<String, String> FACTS = new LinkedHashMap<>();

    private static String sha256(String text) throws Exception {
        StringBuilder sb = new StringBuilder();
        for (byte b : MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8))) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

    /** The row's direct children of the state's first bar, scripts left out, as {@code k}. */
    private static String kids(String state) {
        return "var f=document.querySelector('[data-field=\"" + FilterBarStates.id(FilterBarStates.indexOf(state)) + "\"]'),row=f.querySelector('fieldset > legend + div'),"
                + "k=[].filter.call(row.children,function(e){return e.tagName!=='SCRIPT'}),w=function(e){return Math.round(e.getBoundingClientRect().width)};";
    }

    private static void fact(DevToolsSession cdp, String name, String state, String expression) throws Exception {
        FACTS.put(name, cdp.evaluate("(function(){" + kids(state) + "return String(" + expression + ")})()"));
    }

    @BeforeAll
    static void run() throws Exception {
        ParitySession session = ParitySession.open("filter-bar-legacy-characterization");
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            actual = FilterBarScenarios.transcript(FilterBarScenarios.runAll(session, server, true));
            Files.writeString(session.generatedDir().resolve("filter-bar-legacy-transcripts.actual.txt"), actual);

            String url = server.registerRaw(FilterBarStates.page(FilterBarBrowser.sheets(true), ParityConfigs.get("light/none"), true, server.ashlarScript(""), FilterBarStates.all(), false, "", ""));
            try (DevToolsSession cdp = FilterBarStates.pinned(new DevToolsSession(session.chrome().executable()))) {
                FilterBarStates.load(cdp, url, 1000);
                fact(cdp, "row gap", "full-row", "getComputedStyle(row).columnGap+' '+getComputedStyle(row).rowGap+' '+getComputedStyle(row).flexWrap");
                fact(cdp, "row alignment", "full-row", "getComputedStyle(row).alignItems");
                fact(cdp, "field widths", "full-row", "k.filter(function(e){return e.tagName!=='BUTTON'}).map(w).join(',')");
                fact(cdp, "buttons keep their own width", "full-row", "k.filter(function(e){return e.tagName==='BUTTON'}).every(function(e){return w(e)<192})");
                fact(cdp, "margins of the choice family", "fields-choice", "k.map(function(e){return getComputedStyle(e).marginBottom}).join(',')");
                fact(cdp, "choice widths", "fields-choice", "k.map(w).join(',')");
                fact(cdp, "FB-L01 date range triggers", "fields-choice", "[].map.call(row.querySelectorAll('[data-date-range-picker] [data-date-picker-trigger]'),w).join(',')");
                fact(cdp, "FB-L02 anchor button width", "actions-foreign", "w(row.querySelector('a.ash-btn'))");
                fact(cdp, "a full-width button takes the row", "actions-foreign", "w(k[1])===w(row)");
                fact(cdp, "a plain consumer element", "actions-foreign", "w(k[3])");
                fact(cdp, "an inline width wins", "actions-foreign", "w(k[4])");
                fact(cdp, "FB-L03 help lifts its control", "help-error",
                        "(function(){var b=function(e){return Math.round(e.querySelector('input:not([type=hidden]),button').getBoundingClientRect().bottom)};return b(k[0])<b(k[2])&&b(k[1])<b(k[2])})()");
                fact(cdp, "the fieldset fits a narrow container", "overflow", "w(f.querySelector('fieldset'))+' '+getComputedStyle(f.querySelector('fieldset')).minWidth");
                fact(cdp, "a narrow frame does not stack a wide viewport", "narrow-frame", "k.slice(0,3).map(w).join(',')");
                int popup = FilterBarStates.indexOf("open-popup");
                FilterBarStates.prepare(cdp, popup);
                FilterBarStates.make(cdp, popup);
                FilterBarStates.verify(cdp, popup, 1000);
                fact(cdp, "FB-L04 the calendar is wider than its field", "open-popup",
                        "w(f.querySelector('[data-date-picker-panel]'))+' '+w(k[0])+' '+(Math.round(f.querySelector('[data-date-picker-panel]').getBoundingClientRect().left)===Math.round(k[0].getBoundingClientRect().left))");
                FilterBarStates.undo(cdp);
                for (int width : new int[] {375, 639, 640, 641}) {
                    FilterBarStates.load(cdp, url, width);
                    fact(cdp, "at " + width, "quick", "w(k[0])===w(row)?'full':w(k[0])");
                }
            }
        }
        recorded = SelectBrowser.resource("/parity/filter-bar/filter-bar-legacy-transcripts.txt");
    }

    @Test
    void theFrozenWrapperIsNotEdited() throws Exception {
        assertEquals(FIXTURE_SHA256, sha256(FilterBarBrowser.legacyFixture()));
    }

    @Test
    void theTemplateRendersTheFrozenWrapperWithOnlyItsClassesChanged() throws Exception {
        // In the commit that froze it, the template rendered the wrapper exactly. Since the migration it renders it once its three classes are written back.
        assertEquals(FilterBarBrowser.markup(true, "zz label", "<p>zz content</p>"), new FilterBarLegacyMarkup().rewrite(FilterBarBrowser.markup(false, "zz label", "<p>zz content</p>")));
    }

    @Test
    void theLegacyRenderingProducesTheRecordedTranscripts() {
        assertEquals(recorded, actual);
    }

    @Test
    void theLegacyWrapperArrangesItsDirectChildrenAsRecorded() {
        Map<String, String> expected = new LinkedHashMap<>();
        expected.put("row gap", "12px 12px wrap");
        // Chrome 158 and later read flex-end back as flow-end; the helper accepts exactly that pair.
        AlignmentKeyword.assertSame("flex-end", FACTS.remove("row alignment"), "the row is bottom aligned");
        expected.put("field widths", "192,192,192,192");
        expected.put("buttons keep their own width", "true");
        expected.put("margins of the choice family", "0px,0px,0px,0px,0px,0px");
        expected.put("choice widths", "192,192,192,192,192,192");
        expected.put("FB-L01 date range triggers", "71,71");
        expected.put("FB-L02 anchor button width", "192");
        expected.put("a full-width button takes the row", "true");
        expected.put("a plain consumer element", "192");
        expected.put("an inline width wins", "300");
        expected.put("FB-L03 help lifts its control", "true");
        expected.put("the fieldset fits a narrow container", "200 0px");
        expected.put("a narrow frame does not stack a wide viewport", "192,192,192");
        expected.put("FB-L04 the calendar is wider than its field", "288 192 true");
        expected.put("at 375", "full");
        expected.put("at 639", "full");
        expected.put("at 640", "192");
        expected.put("at 641", "192");
        assertEquals(expected, FACTS);
    }

    @Test
    void theFactsCanTell() throws Exception {
        assertNotEquals(FACTS.get("at 639"), FACTS.get("at 640"), "the boundary is visible to the measurement");
        List<String> states = new ArrayList<>(FilterBarStates.CASES.stream().map(FilterBarStates.Case::key).toList());
        assertEquals(12, states.stream().distinct().count());
        assertTrue(recorded.contains("B8-across-the-boundary"), "the transcripts hold every scenario");
    }
}
