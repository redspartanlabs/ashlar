package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The translation the migrated Filter Bar is compared through. No browser. */
class FilterBarLegacyMarkupTest {

    private final FilterBarLegacyMarkup legacy = new FilterBarLegacyMarkup();

    @Test
    void theRealTemplateIsTheFrozenWrapperOnceItsThreeClassesAreWrittenBack() throws Exception {
        for (String content : new String[] {"", "<p>zz content</p>", "<span class=\"ash-sr-only\">a control's own</span>"}) {
            String migrated = FilterBarBrowser.realTemplate("zz label", content);
            assertTrue(migrated.contains("ash-filter-bar__row") && !migrated.contains("flex-wrap"), migrated);
            assertEquals(FilterBarBrowser.markup(true, "zz label", content), legacy.rewrite(migrated));
        }
    }

    @Test
    void markupOfAnyOtherShapeIsRefused() {
        String migrated = FilterBarBrowser.realTemplate("x", "y");
        assertThrows(IllegalStateException.class, () -> legacy.rewrite(migrated.replace("ash-filter-bar__row", "ash-filter-bar__row extra")));
        assertThrows(IllegalStateException.class, () -> legacy.rewrite(migrated.replace("<fieldset class=\"ash-filter-bar\">", "<fieldset class=\"ash-filter-bar\" id=\"a\">")));
        assertThrows(IllegalStateException.class, () -> legacy.rewrite(migrated.replace("ash-sr-only", "sr-only")));
        assertThrows(IllegalStateException.class, () -> legacy.rewrite("<div></div>"));
    }
}
