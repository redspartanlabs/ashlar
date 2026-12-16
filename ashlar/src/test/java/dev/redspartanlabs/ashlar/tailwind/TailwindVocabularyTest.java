package dev.redspartanlabs.ashlar.tailwind;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The generated class vocabulary is how a consumer's Tailwind build learns
 * about classes that live in Ashlar's Java and JavaScript instead of its
 * templates. It only works if the file is packaged under the {@code ashlar/}
 * prefix (the part of the jar a consumer already unpacks) and is not lossy,
 * so this checks both, using classes that exist nowhere else.
 */
class TailwindVocabularyTest {

    private static final String RESOURCE = "/ashlar/tailwind/classes.txt";

    private static List<String> lines;

    @BeforeAll
    static void load() throws IOException {
        try (InputStream in = TailwindVocabularyTest.class.getResourceAsStream(RESOURCE)) {
            assertNotNull(in, RESOURCE + " must be on the classpath, i.e. packaged in the jar under ashlar/");
            lines = new ArrayList<>(List.of(new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n", -1)));
        }
    }

    @Test
    void isNotEmptyAndEndsWithANewline() {
        assertTrue(lines.size() > 100, "expected a few hundred tokens, got " + lines.size());
        assertEquals("", lines.get(lines.size() - 1), "file should end with a newline");
    }

    @Test
    void isSortedAndFreeOfDuplicatesAndBlankLines() {
        List<String> tokens = lines.subList(0, lines.size() - 1);
        Set<String> sorted = new TreeSet<>(tokens);
        assertEquals(sorted.size(), tokens.size(), "tokens must be unique");
        assertEquals(new ArrayList<>(sorted), tokens, "tokens must be sorted so output is deterministic");
        assertFalse(tokens.contains(""), "no blank lines");
    }

    /** A state variant held only in Java, which a templates-only scan loses: checked on the test-only fixtures, so it does not depend on which component still holds such a class. */
    @ParameterizedTest(name = "Java-held class {0}")
    @ValueSource(strings = {
            "hover:bg-teal-700",
    })
    void capturesJavaHeldClasses(String token) throws IOException {
        assertTrue(fixtureVocabulary().contains(token), token + " is missing from the fixture vocabulary");
    }

    @Test
    void thePublishedVocabularyScansTheLibrarysJava() {
        // ButtonStyles builds its variant classes from these; no script holds them.
        assertTrue(lines.contains("ash-btn--xs"), "the published vocabulary does not hold the Java sources' string literals");
    }

    /**
     * A class that only a script writes is checked on test-only fixtures ({@code src/test/tailwind-vocabulary}) run through the SAME extraction function as the published vocabulary, so the
     * check does not depend on which component's script still writes classes.
     */
    @ParameterizedTest(name = "script-held class {0}")
    @ValueSource(strings = {
            "ring-sky-400",                     // double-quoted, assigned to className
            "hover:bg-sky-50",                  // the same string, under a variant
            "fixture-single:ring-sky-400",      // single-quoted, added to classList
    })
    void capturesScriptHeldClasses(String token) throws IOException {
        assertTrue(fixtureVocabulary().contains(token), token + " is missing from the fixture vocabulary");
    }

    /** The control for the check above: the fixture vocabulary is what stands in strings, not every word of the file, so finding a class in it means it was found in a string. */
    @Test
    void aClassLikeWordThatStandsInNoStringIsNotCaptured() throws IOException {
        assertFalse(fixtureVocabulary().contains("fixture-outside-a-string:bg-sky-50"), "a word outside every string was captured");
    }

    @Test
    void thePublishedVocabularyScansTheLibrarysScripts() {
        // Every component script waits for this event, and no Java source names it: without the scripts in the published scan it would not be there.
        assertTrue(lines.contains("DOMContentLoaded"), "the published vocabulary does not hold the scripts' string literals");
    }

    /**
     * Negative utilities are exactly what a "looks like a class" filter dropped in an earlier attempt. No library source
     * holds one any more (TooltipStyles held the last), so they are checked on test-only fixtures
     * ({@code src/test/tailwind-vocabulary}) run through the SAME extraction function the published vocabulary is built
     * with (ashlar/build.gradle.kts): every string form of both languages, plain and under a variant.
     */
    @ParameterizedTest(name = "negative utility {0}")
    @ValueSource(strings = {
            "-translate-x-1/2",                    // Java string literal, with a fraction
            "-mt-2",                               // Java string literal
            "hover:-translate-y-px",               // Java string literal, under a variant
            "data-[state=open]:-translate-x-full", // Java text block, under a data variant
            "-top-[3px]",                          // Java text block, arbitrary value
            "-translate-y-1/2",                    // JavaScript double-quoted string
            "-ml-4",                               // JavaScript double-quoted string
            "focus:-rotate-45",                    // JavaScript single-quoted string, under a variant
            "-inset-x-2",                          // JavaScript backtick string, first line
            "sm:-bottom-1",                        // JavaScript backtick string, second line, under a variant
    })
    void capturesNegativeUtilitiesInEveryStringForm(String token) throws IOException {
        assertTrue(fixtureVocabulary().contains(token), token + " is missing from the fixture vocabulary");
    }

    @Test
    void theFixtureVocabularyIsATestResourceAndNeverPartOfThePublishedOne() throws IOException {
        // The fixture tokens that no library source holds must not leak into the published vocabulary.
        for (String token : List.of("-mt-2", "hover:-translate-y-px", "data-[state=open]:-translate-x-full", "-top-[3px]", "-ml-4", "focus:-rotate-45", "-inset-x-2", "sm:-bottom-1", "fixture-single:ring-sky-400", "hover:bg-teal-700")) {
            assertFalse(lines.contains(token), token + " is a fixture token and must not be in the published vocabulary");
        }
        assertEquals(null, TailwindVocabularyTest.class.getResource("/ashlar/tailwind-vocabulary-fixture/classes.txt"), "the fixture output is not under ashlar/");
    }

    private static List<String> fixtureVocabulary() throws IOException {
        try (InputStream in = TailwindVocabularyTest.class.getResourceAsStream("/tailwind-vocabulary-fixture/classes.txt")) {
            assertNotNull(in, "the fixture vocabulary must be generated into the test resources (generateTailwindVocabularyFixture)");
            return List.of(new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n"));
        }
    }

    @Test
    void preservesDataVariantsContainingEqualsSigns() throws IOException {
        // ToastStyles held the last library one (data-[toast-state=...]:...), so this is checked on the test-only fixtures, run through the same extraction function.
        assertTrue(fixtureVocabulary().stream().anyMatch(t -> t.startsWith("data-[state=") && t.endsWith("]:-translate-x-full")),
                "data-[...=...] variants must survive extraction untouched");
    }
}
