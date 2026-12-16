package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The rewrite the runtime comparison relies on ({@link DatePickerLegacyMarkup}): what it leaves alone, what it does with the script tag, and that it refuses markup it does not know. */
class DatePickerLegacyMarkupTest {

    @Test
    void markupWithoutADatePickerIsUntouched() throws Exception {
        String html = "<div class=\"ash-field ash-select\" data-select></div><script type=\"module\" src=\"/ashlar/js/date-picker.js\"></script>";
        assertEquals(html, new DatePickerLegacyMarkup().rewrite(html));
    }

    @Test
    void theScriptTagBecomesTheFrozenScriptOnce() throws Exception {
        String two = DatePickerBrowser.realTemplate("basic") + DatePickerBrowser.realTemplate("selected").replace(DatePickerBrowser.TOKEN, "other");
        String rewritten = new DatePickerLegacyMarkup().rewrite(two);
        assertFalse(rewritten.matches("(?s).*<script[^>]*src=\"[^\"]*/date-picker\\.js.*"), "no tag for the migrated script is left");
        int first = rewritten.indexOf("function styleGridButton");
        assertTrue(first > 0 && rewritten.indexOf("function styleGridButton", first + 1) < 0, "the frozen script is inlined exactly once");
        assertTrue(rewritten.contains("data-date-picker-error-classes") && rewritten.contains("rounded-md border border-slate-300"), "the legacy classes are written back");
    }

    @Test
    void aDatePickerWithAPartThatIsNotKnownIsRefused() throws Exception {
        DatePickerLegacyMarkup legacy = new DatePickerLegacyMarkup();
        String unknown = DatePickerBrowser.realTemplate("basic").replace("class=\"ash-date-picker__today\"", "class=\"ash-date-picker__today ash-date-picker__today--new\"");
        assertThrows(IllegalStateException.class, () -> legacy.rewrite(unknown));
    }
}
