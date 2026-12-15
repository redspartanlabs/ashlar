package dev.redspartanlabs.ashlar.datepicker;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DateDisplayFormatTest {

    @Test
    void theFormatsAreTheFiveDocumentedPatterns() {
        assertEquals(List.of("yyyy-MM-dd", "MM/dd/yyyy", "dd/MM/yyyy", "MMMM d, yyyy", "MMM d, yyyy"),
                Arrays.stream(DateDisplayFormat.values()).map(DateDisplayFormat::pattern).toList());
    }

    @ParameterizedTest
    @EnumSource(DateDisplayFormat.class)
    void everyPatternFindsItsOwnFormat(DateDisplayFormat format) {
        assertEquals(format, DateDisplayFormat.fromPattern(format.pattern()));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "MM/yyyy", "mmm d, yyyy", " MMM d, yyyy"})
    void anUnrecognizedPatternFallsBackToMedium(String pattern) {
        assertEquals(DateDisplayFormat.MEDIUM, DateDisplayFormat.fromPattern(pattern));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "ISO|2026-09-05|2026-09-05",
            "US_SLASH|2026-09-05|09/05/2026",
            "EUROPEAN_SLASH|2026-09-05|05/09/2026",
            "LONG|2026-09-05|September 5, 2026",
            "MEDIUM|2026-09-05|Sep 5, 2026",
            "MEDIUM|2024-02-29|Feb 29, 2024",
            "LONG|2026-12-31|December 31, 2026"})
    void anIsoDateIsFormattedInEnglish(DateDisplayFormat format, String iso, String expected) {
        assertEquals(expected, DateDisplayFormat.formatIso(iso, format));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   ", "2026-02-30", "2026-02-29", "2026-13-01", "2026-9-5", "05/09/2026", "tomorrow"})
    void aBlankOrImpossibleDateFormatsAsNothing(String iso) {
        assertEquals("", DateDisplayFormat.formatIso(iso, DateDisplayFormat.MEDIUM));
    }
}
