package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The template contract of the Date Range Picker, rendered without a browser: the parameter set and its defaults, the ids and ARIA wiring derived from them, and the hooks the script and the
 * page's tests find it by. Nothing here reads a class or how the error is hidden, so it is the same before and after the CSS migration; what the migration changes is stated by
 * {@code DateRangePickerLegacyMarkupTest} and the Tailwind-free suite.
 */
class DateRangePickerRenderTest {

    private static String render(Object... params) {
        Map<String, Object> all = OverlayBrowser.o("startName", "from", "endName", "to", "label", "Stay");
        for (int i = 0; i < params.length; i += 2) {
            all.put((String) params[i], params[i + 1]);
        }
        return OverlayBrowser.renderComponent("date-range-picker.jte", all).replace("\r\n", "\n");
    }

    private static String fieldset(String html) {
        Matcher m = Pattern.compile("<fieldset\\b[^>]*>").matcher(html);
        assertTrue(m.find(), "a fieldset");
        return m.group();
    }

    private static String attribute(String tag, String name) {
        Matcher m = Pattern.compile("[\\s]" + Pattern.quote(name) + "(?:=\"([^\"]*)\")?(?=[\\s>])").matcher(tag);
        return m.find() ? (m.group(1) == null ? "" : m.group(1)) : null;
    }

    private static int count(String text, String part) {
        int n = 0;
        for (int at = text.indexOf(part); at >= 0; at = text.indexOf(part, at + part.length())) {
            n++;
        }
        return n;
    }

    @Test
    void theParametersAndTheirDefaultsAreTheTemplatesContract() throws Exception {
        String template = java.nio.file.Files.readString(java.nio.file.Path.of("..", "ashlar", "src", "main", "jte", "ashlar", "components", "date-range-picker.jte")).replace("\r\n", "\n");
        List<String> params = template.lines().filter(l -> l.startsWith("@param ")).map(l -> l.substring(7)).toList();
        assertEquals(List.of("String startName", "String endName", "String label", "String startLabel = \"Start Date\"", "String endLabel = \"End Date\"", "String startValue = \"\"",
                "String endValue = \"\"", "String startPlaceholder = \"Select a date\"", "String endPlaceholder = \"Select a date\"", "String minDate = \"\"", "String maxDate = \"\"",
                "boolean required = false", "boolean disabled = false", "String id = \"\"", "String helpText = \"\"", "boolean error = false", "String errorMessage = \"\""), params);
    }

    @Test
    void withTheDefaultsItIsAFieldsetOfTwoDatePickersAndAHiddenError() {
        String html = render();
        String tag = fieldset(html);
        assertEquals("", attribute(tag, "data-date-range-picker"));
        assertEquals(null, attribute(tag, "disabled"), "enabled");
        assertEquals(null, attribute(tag, "aria-describedby"), "described by nothing when there is no help and no error to show");
        assertEquals(1, count(html, "<legend"));
        assertTrue(html.replaceAll("\\s+", " ").contains("Stay"), "the legend holds the label");
        assertEquals(2, Pattern.compile("data-date-picker(?=[\\s>])").matcher(html).results().count(), "two Date Pickers");
        assertEquals(1, count(html, "data-date-range-start"));
        assertEquals(1, count(html, "data-date-range-end"));
        assertTrue(html.contains("name=\"from\"") && html.contains("name=\"to\""), "the two hidden inputs");
        assertTrue(html.contains("Start Date") && html.contains("End Date"), "the default labels");
        assertTrue(count(html, "Select a date") >= 2, "the default placeholders");
        assertTrue(Pattern.compile("<div[^>]*aria-hidden=\"true\"").matcher(html).find(), "the connector is hidden from assistive technology");
        assertEquals(1, count(html, "data-date-range-error"));
        assertTrue(html.contains("id=\"from-to-error\"") && html.contains("role=\"alert\""), "the error is an alert with the derived id");
        assertTrue(html.contains("End date must be on or after the start date."), "the default message is rendered, for the script to show");
        assertFalse(html.contains("-help\""), "no help");
        assertFalse(html.contains(" *</span>"), "no required marker");
        assertEquals(1, count(html, "date-range-picker.js\""), "the script is loaded once, as a module");
        assertTrue(html.contains("<script type=\"module\""), "a module script");
    }

    @Test
    void theIdIsDerivedFromTheNamesUnlessGiven() {
        assertTrue(render().contains("id=\"from-to-error\""));
        String own = render("id", "trip", "helpText", "Both days count.");
        assertTrue(own.contains("id=\"trip-error\"") && own.contains("id=\"trip-help\""));
        assertEquals("trip-help", attribute(fieldset(own), "aria-describedby"));
    }

    @Test
    void theFieldsetIsDescribedByTheHelpAndByTheErrorOnlyWhenTheServerFlagsOneWithAMessage() {
        assertEquals("from-to-help", attribute(fieldset(render("helpText", "Help")), "aria-describedby"));
        assertEquals("from-to-error", attribute(fieldset(render("error", true, "errorMessage", "Bad")), "aria-describedby"));
        assertEquals("from-to-help from-to-error", attribute(fieldset(render("helpText", "Help", "error", true, "errorMessage", "Bad")), "aria-describedby"));
        assertEquals(null, attribute(fieldset(render("error", true)), "aria-describedby"), "a flag without a message describes nothing (D2/D4: recorded, not corrected)");
        assertEquals(null, attribute(fieldset(render("errorMessage", "Bad")), "aria-describedby"), "a message without the flag describes nothing");
        assertTrue(render("error", true, "errorMessage", "Bad").contains(">Bad</p>"), "the message is rendered");
        assertTrue(render("error", true).contains(">End date must be on or after the start date.</p>"), "the default message is rendered");
    }

    @Test
    void everyOptionReachesTheDatePickersItWrapsAndTheFieldset() {
        String html = render("startLabel", "Check-in", "endLabel", "Check-out", "startValue", "2026-12-08", "endValue", "2026-12-18", "startPlaceholder", "Pick in", "endPlaceholder", "Pick out",
                "minDate", "2026-12-05", "maxDate", "2026-12-20", "required", true, "disabled", true, "helpText", "Help");
        assertEquals("", attribute(fieldset(html), "disabled"));
        assertTrue(html.contains("Check-in") && html.contains("Check-out") && html.contains("Pick in") && html.contains("Pick out"));
        assertTrue(html.contains("value=\"2026-12-08\"") && html.contains("value=\"2026-12-18\""), "the values");
        assertEquals(2, count(html, "data-min-date=\"2026-12-05\""), "the minimum reaches both pickers");
        assertEquals(2, count(html, "data-max-date=\"2026-12-20\""), "the maximum reaches both pickers");
        assertEquals(2, count(html, "aria-required=\"true\""), "both pickers are required");
        assertTrue(html.contains(" *</span>"), "and the legend says so");
        assertTrue(html.replaceAll("\\s+", " ").contains("2026-12-08") && html.contains("Dec 8, 2026"), "the start is formatted for the trigger");
    }
}
