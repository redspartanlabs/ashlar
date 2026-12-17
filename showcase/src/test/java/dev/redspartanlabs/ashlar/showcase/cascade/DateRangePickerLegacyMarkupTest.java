package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The rewrite the runtime comparison relies on ({@link DateRangePickerLegacyMarkup}): what it leaves alone, what it does with the script tag, and that it refuses markup it does not know. */
class DateRangePickerLegacyMarkupTest {

    @Test
    void theRewriteReproducesTheRequiredWithHelpFixture() throws Exception {
        java.util.Map<String, Object> params = new java.util.LinkedHashMap<>(DateRangePickerBrowser.VARIANTS.get("rangerequired").params());
        params.put("helpText", "Both days count.");
        String rewritten = new DateRangePickerLegacyMarkup().rewrite(OverlayBrowser.renderComponent("date-range-picker.jte", params), true);
        assertEquals(lines(SelectBrowser.resource("/parity/date-range-picker/date-range-picker-legacy-required-help.html")), lines(rewritten));
    }

    private static String lines(String html) {
        return html.replace("\r\n", "\n").replaceAll("\\s*\\n+\\s*", "\n").strip();
    }

    @Test
    void markupWithoutADateRangePickerIsUntouched() throws Exception {
        String html = "<div class=\"ash-field ash-select\" data-select></div><script type=\"module\" src=\"/ashlar/js/date-range-picker.js\"></script>";
        assertEquals(html, new DateRangePickerLegacyMarkup().rewrite(html));
    }

    @Test
    void theScriptTagBecomesTheFrozenScriptOnce() throws Exception {
        String two = DateRangePickerBrowser.realTemplate("range") + DateRangePickerBrowser.realTemplate("rangeselected").replace(DatePickerBrowser.TOKEN, "other");
        String rewritten = new DateRangePickerLegacyMarkup().rewrite(two);
        assertFalse(rewritten.matches("(?s).*<script[^>]*src=\"[^\"]*/date-range-picker\\.js.*"), "no tag for the migrated script is left");
        int first = rewritten.indexOf("function syncConstraints");
        assertTrue(first > 0 && rewritten.indexOf("function syncConstraints", first + 1) < 0, "the frozen script is inlined exactly once");
        assertTrue(rewritten.contains("sm:flex-row") && rewritten.contains("mt-1 hidden text-sm"), "the legacy classes are written back");
    }

    @Test
    void theDatePickersInsideAreLeftAsTheyAre() throws Exception {
        String migrated = DateRangePickerBrowser.realTemplate("rangerequired").replace("\r\n", "\n");
        String rewritten = new DateRangePickerLegacyMarkup().rewrite(migrated, true);
        assertEquals(migrated.split("class=\"ash-date-picker\"", -1).length, rewritten.split("class=\"ash-date-picker\"", -1).length, "the same pickers");
        assertTrue(rewritten.contains("ash-field__required") && rewritten.contains("text-red-600 dark:text-red-400"), "the pickers' own asterisks stay, the legend's is the legacy one");
        assertTrue(rewritten.contains("class=\"ash-icon h-4 w-4\""), "the connector's icon is written back");
    }

    @Test
    void aRangeWithAPartThatIsNotKnownIsRefused() throws Exception {
        DateRangePickerLegacyMarkup legacy = new DateRangePickerLegacyMarkup();
        String unknown = DateRangePickerBrowser.realTemplate("range").replace("class=\"ash-date-range-picker__row\"", "class=\"ash-date-range-picker__row ash-date-range-picker__row--new\"");
        assertThrows(IllegalStateException.class, () -> legacy.rewrite(unknown));
        String twice = DateRangePickerBrowser.realTemplate("range").replace("class=\"ash-field__help\"", "class=\"ash-field__help\"").replace("<p id=", "<p class=\"ash-date-range-picker__x\" id=");
        assertThrows(IllegalStateException.class, () -> legacy.rewrite(twice));
    }
}
