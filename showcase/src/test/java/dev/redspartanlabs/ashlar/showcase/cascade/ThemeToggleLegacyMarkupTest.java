package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The rewrite from migrated Theme Toggle markup back to the legacy markup, on the real template: the button, the dark wrapper and the icons get exactly the class strings the
 * pre-migration template wrote (read from the fixture), the light wrapper and the label have none, the {@code hidden} attribute becomes the {@code hidden} class the legacy script
 * toggled, and nothing else changes, wherever in a page the toggle sits.
 */
class ThemeToggleLegacyMarkupTest {

    private static final Pattern CLASS_ATTRIBUTE = Pattern.compile("(?<![\\w-])class=\"([^\"]*)\"");

    /** Every class value, in document order. */
    private static List<String> classes(String html) {
        List<String> all = new ArrayList<>();
        Matcher m = CLASS_ATTRIBUTE.matcher(html);
        while (m.find()) {
            all.add(m.group(1));
        }
        return all;
    }

    @Test
    void theLightToggleBecomesThePreMigrationTemplatesOwnMarkupPartByPart() throws Exception {
        ThemeToggleLegacyMarkup legacy = new ThemeToggleLegacyMarkup();
        String out = legacy.rewrite(ThemeToggleBrowser.serverMarkup("t"));
        // In document order: the button, the light icon (left to IconLegacyMarkup), the dark wrapper (hidden), the dark icon. The light wrapper and the label carried no class.
        assertEquals(List.of(legacy.classes("button"), "ash-icon ash-icon--sm", legacy.classes("icon-hidden"), "ash-icon ash-icon--sm"), classes(out));
        assertFalse(out.contains("ash-theme-toggle"), "no migrated class is left");
        String attributes = CLASS_ATTRIBUTE.matcher(out).replaceAll("");
        assertFalse(Pattern.compile("\\shidden(?=[\\s>])").matcher(attributes).find(), "the hidden attribute is migrated markup; the legacy toggle said it with a class");
        for (String hook : List.of("data-theme-toggle", "data-theme-toggle-icon-light", "data-theme-toggle-icon-dark", "data-theme-toggle-label", "aria-pressed=\"false\"", "type=\"button\"")) {
            assertTrue(out.contains(hook), "kept: " + hook);
        }
    }

    @Test
    void theDarkToggleSwapsTheHiddenClassBetweenTheWrappersAsTheLegacyScriptDid() throws Exception {
        ThemeToggleLegacyMarkup legacy = new ThemeToggleLegacyMarkup();
        String out = legacy.rewrite(ThemeToggleBrowser.asDark(ThemeToggleBrowser.serverMarkup("t")));
        // In document order: the button, the light wrapper (now the hidden one), the light icon, the dark icon. The dark wrapper and the label carry no class.
        assertEquals(List.of(legacy.classes("button"), legacy.classes("icon-hidden"), "ash-icon ash-icon--sm", "ash-icon ash-icon--sm"), classes(out));
        // The light wrapper is the one that carries the class now: it comes before the dark wrapper in the document.
        int light = out.indexOf("data-theme-toggle-icon-light");
        int dark = out.indexOf("data-theme-toggle-icon-dark");
        assertTrue(out.substring(light, dark).contains("class=\"" + legacy.classes("icon-hidden") + "\""), "the light wrapper is hidden by the class");
        assertFalse(out.substring(dark, out.indexOf("data-theme-toggle-label")).contains("class=\"" + legacy.classes("icon-hidden") + "\""), "the dark wrapper is shown");
        assertTrue(out.contains("aria-pressed=\"true\"") && out.contains(">Dark</span>"));
    }

    @Test
    void theFullLegacyRenderingAlsoWritesTheIconsBackAsThePreMigrationTemplateDid() throws Exception {
        String out = new IconLegacyMarkup().rewrite(new ThemeToggleLegacyMarkup().rewrite(ThemeToggleBrowser.serverMarkup("t")));
        assertFalse(out.contains("ash-"), "no Ashlar class is left at all: " + out);
        assertEquals(new IconLegacyMarkup().legacyFor("ash-icon h-4 w-4"), new IconLegacyMarkup().legacyFor("ash-icon ash-icon--sm"));
    }

    @Test
    void aToggleInsideAPageIsRewrittenAndTheRestOfThePageIsUntouched() throws Exception {
        ThemeToggleLegacyMarkup legacy = new ThemeToggleLegacyMarkup();
        String before = "<header class=\"flex items-center gap-3\"><a class=\"ash-card\" href=\"/\">Home</a>";
        String after = "<span class=\"ash-popover__body\">x</span></header>";
        String out = legacy.rewrite(before + ThemeToggleBrowser.serverMarkup("t") + after);
        assertTrue(out.startsWith(before) && out.endsWith(after), out);
        assertTrue(out.contains("class=\"" + legacy.classes("button") + "\""));
    }

    @Test
    void thePageScriptTagBecomesTheFrozenLegacyScriptInlineAndOnlyWhenThePageHasOne() throws Exception {
        ThemeToggleLegacyMarkup legacy = new ThemeToggleLegacyMarkup();
        String tag = "<script type=\"module\" src=\"/ashlar/js/theme.js?v=3\"></script>";
        String out = legacy.rewrite(ThemeToggleBrowser.serverMarkup("t") + tag);
        assertFalse(out.contains("src=\"/ashlar/js/theme.js"), "the migrated script is not loaded");
        assertTrue(out.contains("classList.toggle(\"hidden\"") && out.contains("<script type=\"module\">"), "the frozen original, which toggles the hidden class, is inline");
        assertFalse(legacy.rewrite(ThemeToggleBrowser.serverMarkup("t")).contains("<script"), "no script is added to markup that had none");
    }

    @Test
    void markupWithoutAThemeToggleIsUntouchedAndAnUnknownOrIncompleteOneFails() throws Exception {
        ThemeToggleLegacyMarkup legacy = new ThemeToggleLegacyMarkup();
        String plain = "<div class=\"ash-card\"><p class=\"x\">text</p><span class=\"ash-dropdown-menu__list\"></span></div>";
        assertEquals(plain, legacy.rewrite(plain));
        assertThrows(IllegalStateException.class, () -> legacy.rewrite("<div class=\"ash-theme-toggle__unknown\"></div>"));
        assertThrows(IllegalStateException.class, () -> legacy.rewrite("<span class=\"ash-theme-toggle__icon\"></span>"), "a wrapper that is not one of the two");
    }

    @Test
    void theFixtureDefinesEveryRoleOnceAndItsTokensAreTheLegacyUtilities() throws Exception {
        ThemeToggleLegacyMarkup legacy = new ThemeToggleLegacyMarkup();
        assertEquals(ThemeToggleBrowser.ROLES.size(), ThemeToggleBrowser.legacyClasses().size());
        assertTrue(List.of(legacy.classes("button").split("\\s+")).containsAll(List.of("inline-flex", "gap-2", "px-3", "py-2", "text-sm", "shadow-sm", "focus-visible:ring-2", "dark:bg-slate-800")));
        assertEquals("hidden", legacy.classes("icon-hidden"));
        assertEquals("h-4 w-4", legacy.classes("icon"));
        assertThrows(IllegalStateException.class, () -> legacy.classes("nope"));
    }
}
