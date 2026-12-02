package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.Test;
import org.opentest4j.AssertionFailedError;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link AlignmentKeyword}: it accepts exactly two pairs of spellings and nothing else. Every case that must be refused is a negative control for the helper itself: a
 * helper that accepted it would let a genuine alignment regression through.
 */
class AlignmentKeywordTest {

    @Test
    void anExactMatchIsAlwaysAccepted() {
        for (String keyword : List.of("flex-start", "flex-end", "flow-start", "flow-end", "start", "end", "center", "space-between", "stretch", "baseline", "normal")) {
            assertTrue(AlignmentKeyword.same(keyword, keyword), keyword);
        }
    }

    @Test
    void theTwoFlexKeywordsAreAcceptedUnderTheirFlowSpelling() {
        assertTrue(AlignmentKeyword.same("flex-start", "flow-start"));
        assertTrue(AlignmentKeyword.same("flex-end", "flow-end"));
        assertTrue(AlignmentKeyword.same("flow-start", "flex-start"));
        assertTrue(AlignmentKeyword.same("flow-end", "flex-end"));
        assertDoesNotThrow(() -> AlignmentKeyword.assertSame("flex-end", "flow-end", "x"));
        assertDoesNotThrow(() -> AlignmentKeyword.assertSame("flex-start", "flow-start", "x"));
    }

    @Test
    void aStartKeywordIsNeverAnEndKeyword() {
        for (String expected : List.of("flex-start", "flow-start")) {
            for (String actual : List.of("flex-end", "flow-end", "end")) {
                assertFalse(AlignmentKeyword.same(expected, actual), expected + " vs " + actual);
                assertFalse(AlignmentKeyword.same(actual, expected), actual + " vs " + expected);
            }
        }
    }

    @Test
    void flowEndIsNotTheLogicalEndKeywordAndFlowStartIsNotTheLogicalStartKeyword() {
        // In a reversed flex container "end" and "flex-end" place a box at opposite ends, so these must never be treated as one value.
        assertFalse(AlignmentKeyword.same("flex-end", "end"));
        assertFalse(AlignmentKeyword.same("flow-end", "end"));
        assertFalse(AlignmentKeyword.same("end", "flow-end"));
        assertFalse(AlignmentKeyword.same("flex-start", "start"));
        assertFalse(AlignmentKeyword.same("flow-start", "start"));
        assertFalse(AlignmentKeyword.same("start", "flow-start"));
    }

    @Test
    void noOtherKeywordGainsAnAlias() {
        List<String> others = List.of("start", "end", "center", "space-between", "space-around", "space-evenly", "stretch", "baseline", "normal", "left", "right", "self-start", "self-end",
                "safe center", "unsafe flex-end");
        for (String a : others) {
            for (String b : others) {
                assertTrue(AlignmentKeyword.same(a, b) == a.equals(b), a + " vs " + b);
            }
            for (String flex : List.of("flex-start", "flex-end", "flow-start", "flow-end")) {
                assertFalse(AlignmentKeyword.same(a, flex), a + " vs " + flex);
                assertFalse(AlignmentKeyword.same(flex, a), flex + " vs " + a);
            }
        }
    }

    @Test
    void theComparisonIsCaseSensitiveAndDoesNotTrimOrAcceptNearMisses() {
        for (String near : List.of("FLOW-END", "Flow-End", " flow-end", "flow-end ", "flow-end\n", "flow--end", "flow_end", "flowend", "flow-ends", "flow", "flex", "flow-end flow-end",
                "safe flow-end", "", "flow-center")) {
            assertFalse(AlignmentKeyword.same("flex-end", near), "'" + near + "'");
        }
        assertFalse(AlignmentKeyword.same("FLEX-END", "flow-end"));
        assertFalse(AlignmentKeyword.same("flex-end ", "flow-end"));
        assertFalse(AlignmentKeyword.same("flex-start", "flow-end"));
    }

    @Test
    void aNullIsNeverAMatchNotEvenForANull() {
        assertFalse(AlignmentKeyword.same(null, null));
        assertFalse(AlignmentKeyword.same("flex-end", null));
        assertFalse(AlignmentKeyword.same(null, "flex-end"));
        assertThrows(AssertionFailedError.class, () -> AlignmentKeyword.assertSame(null, null, "x"));
        assertThrows(AssertionFailedError.class, () -> AlignmentKeyword.assertSame("flex-end", null, "x"));
    }

    @Test
    void aRefusalFailsWithTheRealValuesAndTheCallersMessage() {
        AssertionFailedError failure = assertThrows(AssertionFailedError.class, () -> AlignmentKeyword.assertSame("flex-end", "flow-start", "at 900"));
        assertTrue(failure.getMessage().contains("at 900"), failure.getMessage());
        assertTrue(failure.getMessage().contains("flex-end") && failure.getMessage().contains("flow-start"), failure.getMessage());
        assertThrows(AssertionFailedError.class, () -> AlignmentKeyword.assertSame("center", "flow-end", "x"));
        assertThrows(AssertionFailedError.class, () -> AlignmentKeyword.assertSame("space-between", "flow-start", "x"));
    }

    // ---- the browser guard's own judgment: each premise broken in turn, and the judgment must say so ----

    /** A report of a browser that serializes flex-start/flex-end as flow-*, understands flow-*, and places both spellings alike (Chrome 158's behavior), with the given changes. */
    private static String report(java.util.function.UnaryOperator<List<String>> change) {
        List<String> lines = new java.util.ArrayList<>();
        lines.add("BROWSER\tTest/1");
        for (String p : AlignmentKeywordBrowserTest.PROPERTIES) {
            lines.add(cell(p, "flex-start", 1, "flow-start", 1, 1, "flow-start", 1));
            lines.add(cell(p, "flex-end", 1, "flow-end", 1, 1, "flow-end", 1));
        }
        lines.add("CONTROL\tbogus\t0\t0");
        lines.add("CONTROL\tendDiffersFromFlexEnd\t12");
        lines.add("CONTROL\tstartDiffersFromFlexStart\t12");
        for (String p : AlignmentKeywordBrowserTest.PROPERTIES) {
            lines.add("CONTROL\tendsDiffer\t" + p + "\t5");
        }
        return String.join("\n", change.apply(lines));
    }

    private static String cell(String property, String flex, int flexAccepted, String flexComputed, int flowAccepted, int flowSupported, String flowComputed, int sameGeometry) {
        String flow = flex.replace("flex-", "flow-");
        return String.join("\t", "CELL", "flex-row | ltr | horizontal-tb | " + property, flex, "" + flexAccepted, flexComputed, flow, "" + flowAccepted, "" + flowSupported, flowComputed,
                "" + sameGeometry, "0,0,60,30,200,100", sameGeometry == 1 ? "0,0,60,30,200,100" : "140,0,60,30,200,100");
    }

    private static List<String> withFirstCell(List<String> lines, String replacement) {
        List<String> copy = new java.util.ArrayList<>(lines);
        copy.set(1, replacement);
        return copy;
    }

    private static void assertRefused(String report, String reason) {
        List<String> problems = AlignmentKeywordBrowserTest.problems(report);
        assertFalse(problems.isEmpty(), "the guard accepted a report that should have been refused: " + reason);
        assertTrue(problems.stream().anyMatch(p -> p.contains(reason)), "refused, but not for '" + reason + "': " + problems);
    }

    @Test
    void theGuardAcceptsAReportOfABrowserThatSerializesAndPlacesBothSpellingsAlike() {
        assertTrue(AlignmentKeywordBrowserTest.problems(report(l -> l)).isEmpty());
    }

    @Test
    void theGuardAcceptsABrowserThatNeverHeardOfFlowAndReportsFlexAsFlex() {
        // Chrome 157 and earlier: flex-* computed as flex-*, the flow-* spelling refused. Nothing is compared and nothing is claimed.
        List<String> old = new java.util.ArrayList<>();
        old.add("BROWSER\tTest/0");
        for (String p : AlignmentKeywordBrowserTest.PROPERTIES) {
            old.add(cell(p, "flex-start", 1, "flex-start", 0, 0, "", 0));
            old.add(cell(p, "flex-end", 1, "flex-end", 0, 0, "", 0));
        }
        old.addAll(report(l -> l).lines().filter(l -> l.startsWith("CONTROL")).toList());
        assertTrue(AlignmentKeywordBrowserTest.problems(String.join("\n", old)).isEmpty());
    }

    @Test
    void theGuardRefusesWhenTheTwoSpellingsAreMeasuredAtDifferentPositions() {
        assertRefused(report(l -> withFirstCell(l, cell("justify-content", "flex-start", 1, "flow-start", 1, 1, "flow-start", 0))), "is at [0,0,60,30,200,100] but flow-start is at [140,0,60,30,200,100]");
    }

    @Test
    void theGuardRefusesAnUnsupportedValueThatHappensToLandWhereTheOtherOneDoes() {
        // flow-start dropped (not read back, CSS.supports false), the box fell back to the start: its geometry equals flex-start's, but the browser REPORTS flow-start for flex-start.
        assertRefused(report(l -> withFirstCell(l, cell("justify-content", "flex-start", 1, "flow-start", 0, 0, "", 1))), "reports flow-start as the computed value but does not accept it");
    }

    @Test
    void theGuardRefusesAnAcceptanceTheBrowserDoesNotAgreeWith() {
        assertRefused(report(l -> withFirstCell(l, cell("justify-content", "flex-start", 1, "flow-start", 1, 0, "flow-start", 1))), "CSS.supports says false");
    }

    @Test
    void theGuardRefusesAComputedValueThatIsNeitherSpelling() {
        assertRefused(report(l -> withFirstCell(l, cell("justify-content", "flex-start", 1, "start", 1, 1, "flow-start", 1))), "neither flex-start nor its flow spelling");
        assertRefused(report(l -> withFirstCell(l, cell("justify-content", "flex-start", 1, "flow-start", 1, 1, "flow-end", 1))), "computed value of flow-start is 'flow-end'");
    }

    @Test
    void theGuardRefusesWhenItsOwnInstrumentsCannotTellEqualFromDifferent() {
        assertRefused(report(l -> l.stream().map(x -> x.equals("CONTROL\tbogus\t0\t0") ? "CONTROL\tbogus\t1\t1" : x).toList()), "made-up keyword");
        assertRefused(report(l -> l.stream().map(x -> x.startsWith("CONTROL\tendDiffersFromFlexEnd") ? "CONTROL\tendDiffersFromFlexEnd\t0" : x).toList()), "'end' was never placed differently");
        assertRefused(report(l -> l.stream().map(x -> x.startsWith("CONTROL\tendsDiffer\talign-self") ? "CONTROL\tendsDiffer\talign-self\t0" : x).toList()), "never placed differently for align-self");
    }

    @Test
    void theGuardRefusesAReportWithNothingInIt() {
        assertRefused(report(l -> l.stream().filter(x -> !x.startsWith("CELL")).toList()), "no cells were measured");
    }
}
