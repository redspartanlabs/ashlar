package dev.redspartanlabs.ashlar.showcase.cascade;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * How a computed alignment keyword is compared in a test that anchors on a literal ({@code flex-start}, {@code flex-end}).
 *
 * <p>Chrome 158 serializes the <em>computed</em> value of {@code flex-start} as {@code flow-start} and of {@code flex-end} as {@code flow-end}, where Chrome 157 and earlier
 * return {@code flex-start} and {@code flex-end}. The rendering did not change: the same CSS places the same box at the same position, and what a stylesheet or an inline
 * style reads back is unchanged. {@link AlignmentKeywordBrowserTest} measures that, on whichever browser runs the tests, and fails if it ever stops being true.
 *
 * <p>This is deliberately not a normalizer. It knows exactly two pairs and nothing else: {@code flex-start} with {@code flow-start}, and {@code flex-end} with
 * {@code flow-end}. {@code start}, {@code end}, {@code center}, {@code space-between} and every other keyword must match exactly, a start keyword never matches an end keyword,
 * and the comparison is case-sensitive with no trimming. In particular {@code flow-end} is <em>not</em> {@code end}: in a reversed flex container they place a box at opposite
 * ends. The parity comparisons between the legacy and the migrated rendering read both from the same browser and compare the strings as they are; they do not use this class.
 */
final class AlignmentKeyword {

    private AlignmentKeyword() {
    }

    /** True when {@code actual} is {@code expected}, or the one other spelling the same flex alignment has in some browsers. */
    static boolean same(String expected, String actual) {
        if (expected == null || actual == null) {
            return false;
        }
        return expected.equals(actual) || (alias(expected) != null && alias(expected).equals(actual));
    }

    /** Fails, naming the real expected and actual values, unless {@link #same} holds. */
    static void assertSame(String expected, String actual, String message) {
        if (!same(expected, actual)) {
            assertEquals(expected, actual, message);
            fail(message + ": a null alignment keyword is never a match");
        }
    }

    /** The other spelling of {@code keyword}, or null when it has none. */
    private static String alias(String keyword) {
        return switch (keyword) {
            case "flex-start" -> "flow-start";
            case "flow-start" -> "flex-start";
            case "flex-end" -> "flow-end";
            case "flow-end" -> "flex-end";
            default -> null;
        };
    }
}
