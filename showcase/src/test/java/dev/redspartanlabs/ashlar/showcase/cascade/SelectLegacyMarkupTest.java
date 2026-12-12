package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The rewrite from migrated Select markup back to the legacy markup, on the real template: for every variant, the rewritten markup is exactly the frozen legacy markup (whitespace aside), so the
 * runtime suite's baseline is the Select as it was and not an approximation of it; Markup that carries no Select comes back unchanged; and a Select part that is not known fails loudly.
 */
class SelectLegacyMarkupTest {

    private static final Pattern SCRIPT = Pattern.compile("<script[^>]*>.*?</script>", Pattern.DOTALL);

    private static String normal(String html) throws Exception {
        String withoutScripts = SCRIPT.matcher(html).replaceAll("");
        return new IconLegacyMarkup().rewrite(withoutScripts).replaceAll("\\s+", " ").replace("> <", "><").replace(" >", ">").trim();
    }

    @Test
    void everyVariantBecomesExactlyTheFrozenLegacyMarkup() throws Exception {
        SelectLegacyMarkup legacy = new SelectLegacyMarkup();
        Map<String, String> frozen = SelectBrowser.legacyMarkups();
        for (String key : SelectBrowser.VARIANTS.keySet()) {
            String rewritten = legacy.rewrite(SelectBrowser.realTemplate(key), true);
            assertEquals(normal(frozen.get(key)), normal(rewritten), "variant " + key);
            for (String left : new String[] {"ash-field", "ash-listbox", "ash-select", "ash-sr-only", "data-state"}) {
                assertFalse(rewritten.contains(left), key + ": no migrated class or state attribute is left (the Icon's own is IconLegacyMarkup's): " + left);
            }
        }
    }

    @Test
    void theScriptTagBecomesTheFrozenOriginalScriptInline() throws Exception {
        SelectLegacyMarkup legacy = new SelectLegacyMarkup();
        String out = legacy.rewrite(SelectBrowser.realTemplate("basic") + SelectBrowser.realTemplate("selected"));
        assertEquals(1, out.split("<script type=\"module\">", -1).length - 1, "one inline script, however many Selects there are");
        assertTrue(out.contains("function isScrollbarPress") && out.contains("selectErrorClasses"), "it is the original script");
        assertFalse(out.contains("src=\"/ashlar/js/select.js\""), "the migrated tag is gone");
    }

    @Test
    void markupWithoutASelectIsReturnedUnchangedAndAnUnknownPartFailsLoudly() throws Exception {
        SelectLegacyMarkup legacy = new SelectLegacyMarkup();
        String other = "<div class=\"ash-field\"><label class=\"ash-field__label\">Name</label></div>";
        assertEquals(other, legacy.rewrite(other));
        assertThrows(IllegalStateException.class, () -> legacy.rewrite("<div class=\"ash-field ash-select\"><span class=\"ash-select__mystery\"></span></div>"));
    }
}
