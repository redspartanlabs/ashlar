package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What the Theme Toggle template renders, with no browser: the contract the script, the stylesheet, the skins and the host page rely on. The class names are Ashlar's only (no Tailwind
 * utility is left in the markup), every {@code data-*} hook and the ARIA state are where they were, the dark icon's wrapper is the one element rendered {@code hidden} (the script sets and
 * clears the attribute), the {@code id} parameter still decides whether the button has an id, and the module script tag is still written next to the button.
 */
class ThemeToggleMarkupTest {

    private static final Pattern CLASS_ATTRIBUTE = Pattern.compile("class=\"([^\"]*)\"");

    private static String render(String id) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("id", id);
        return OverlayBrowser.renderComponent("theme-toggle.jte", params);
    }

    private static int count(String text, String fragment) {
        int n = 0;
        for (int at = text.indexOf(fragment); at >= 0; at = text.indexOf(fragment, at + 1)) {
            n++;
        }
        return n;
    }

    @Test
    void everyClassOnTheButtonItsWrappersAndItsIconsIsAnAshlarClass() {
        List<String> tokens = new ArrayList<>();
        Matcher m = CLASS_ATTRIBUTE.matcher(render("t"));
        while (m.find()) {
            for (String token : m.group(1).trim().split("\\s+")) {
                tokens.add(token);
            }
        }
        assertTrue(tokens.size() >= 6, "the classes found: " + tokens);
        assertEquals(List.of(), tokens.stream().filter(token -> !token.startsWith("ash-")).toList(), "no Tailwind utility is left in the markup");
        assertTrue(tokens.containsAll(List.of("ash-theme-toggle", "ash-theme-toggle__icon", "ash-theme-toggle__label", "ash-icon", "ash-icon--sm")), tokens.toString());
    }

    @Test
    void theHooksAndTheAriaStateAreWhereTheyWere() {
        String html = render("t");
        assertTrue(html.matches("(?s).*<button\\s[^>]*type=\"button\"[^>]*>.*"), "a plain button, so it never submits a form");
        assertTrue(html.matches("(?s).*<button\\s[^>]*data-theme-toggle[\\s>][^>]*>.*") || html.matches("(?s).*<button\\s[^>]*\\sdata-theme-toggle\\s[^>]*>.*"), "the button carries data-theme-toggle");
        assertTrue(html.contains("aria-pressed=\"false\""), "rendered in the light state; the script corrects it at load");
        assertEquals(1, count(html, "data-theme-toggle-icon-light"));
        assertEquals(1, count(html, "data-theme-toggle-icon-dark"));
        assertEquals(1, count(html, "data-theme-toggle-label"));
        assertTrue(html.matches("(?s).*data-theme-toggle-label[^>]*>Light</span>.*"), "the visible word, with no hidden text beside it");
        assertEquals(2, count(html, "<svg"), "one decorative icon for each theme");
    }

    @Test
    void onlyTheDarkIconsWrapperIsRenderedHiddenAndNeitherIsAClass() {
        String html = render("t");
        assertEquals(1, count(html, " hidden"), "exactly one hidden attribute: " + html);
        assertTrue(html.matches("(?s).*data-theme-toggle-icon-dark[^>]*\\shidden[^>]*>.*"), "it is the dark icon's wrapper");
        assertFalse(html.matches("(?s).*data-theme-toggle-icon-light[^>]*\\shidden[^>]*>.*"));
        assertFalse(html.contains("class=\"hidden\"") || html.contains(" hidden\"") || html.contains("\"hidden "), "hidden is an attribute, not a class");
    }

    @Test
    void theIdParameterStillDecidesWhetherTheButtonHasAnId() {
        assertTrue(render("my-toggle").contains(" id=\"my-toggle\""));
        assertFalse(render("").contains(" id="), "an empty id writes no id attribute");
    }

    @Test
    void theModuleScriptTagIsStillWrittenNextToTheButton() {
        String html = render("t");
        assertEquals(1, count(html, "<script type=\"module\""));
        assertTrue(html.matches("(?s).*<script type=\"module\" src=\"[^\"]*theme\\.js[^\"]*\"></script>.*"), html);
    }
}
