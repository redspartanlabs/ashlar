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
 * The rewrite from migrated Toast and Toast Region markup back to the legacy markup, on the real templates: every part gets exactly the class strings the pre-migration templates wrote (read
 * from the fixture), the {@code hidden} attribute of an empty title or message becomes the {@code hidden} class the legacy script toggled, the variant of a container reaches its own icon,
 * and nothing else changes, wherever in a page the toast sits.
 */
class ToastLegacyMarkupTest {

    private static final Pattern CLASS_ATTRIBUTE = Pattern.compile("(?<![\\w-])class=\"([^\"]*)\"");

    private static List<String> classes(String html) {
        List<String> all = new ArrayList<>();
        Matcher m = CLASS_ATTRIBUTE.matcher(html);
        while (m.find()) {
            all.add(m.group(1));
        }
        return all;
    }

    @Test
    void aToastBecomesThePreMigrationTemplatesOwnMarkupPartByPart() throws Exception {
        ToastLegacyMarkup legacy = new ToastLegacyMarkup();
        String action = "<button type=\"button\" data-toast-dismiss>Undo</button>";
        String out = legacy.rewrite(ToastBrowser.toast("t", new ToastBrowser.Spec("warning", "Title", "", true, true, 5000, action)));
        // In document order: the container, the icon (its classes follow ash-icon, for IconLegacyMarkup), the content, the label, the title (visible: an empty visibility), the message (hidden), the
        // actions, the action's own button (carries no class), the close button and its icon (left to IconLegacyMarkup).
        assertEquals(List.of(legacy.classes("container-warning"), "ash-icon " + legacy.classes("icon-warning"), legacy.classes("content"), legacy.classes("label"),
                " " + legacy.classes("title"), legacy.classes("hidden") + " " + legacy.classes("message"), legacy.classes("actions"), legacy.classes("close"), "ash-icon ash-icon--sm"), classes(out));
        assertFalse(out.contains("ash-toast"), "no migrated class is left");
        assertFalse(Pattern.compile("\\shidden(?=[\\s>])").matcher(CLASS_ATTRIBUTE.matcher(out).replaceAll("")).find(), "the hidden attribute is migrated markup; the legacy toast said it with a class");
        assertTrue(Pattern.compile("\\sdata-toast\\s").matcher(out).find(), "kept: data-toast");
        for (String hook : List.of("data-toast-politeness=\"polite\"", "data-toast-duration=\"5000\"", "data-toast-state=\"open\"", "data-toast-label", "data-toast-title", "data-toast-message",
                "data-toast-dismiss", "data-toast-close", "id=\"t\"", "aria-label=\"Dismiss notification: Title\"")) {
            assertTrue(out.contains(hook), "kept: " + hook);
        }
    }

    @Test
    void everyVariantsIconGetsItsOwnVariantsClasses() throws Exception {
        ToastLegacyMarkup legacy = new ToastLegacyMarkup();
        for (String variant : ToastBrowser.VARIANTS) {
            String out = legacy.rewrite(ToastBrowser.toast("t", new ToastBrowser.Spec(variant, "T", "M")));
            assertTrue(classes(out).contains(legacy.classes("container-" + variant)), variant);
            assertTrue(classes(out).contains("ash-icon " + legacy.classes("icon-" + variant)), variant);
        }
        assertTrue(legacy.classes("icon-neutral").contains("text-slate-500") && legacy.classes("container-neutral").contains("border-l-slate-400 dark:border-l-slate-500"));
    }

    @Test
    void theRegionAndItsAnnouncersAndTemplatesAreRewrittenAndTheTemplatesToastsAreHiddenWithTheClass() throws Exception {
        ToastLegacyMarkup legacy = new ToastLegacyMarkup();
        String out = legacy.rewrite(ToastBrowser.region("") + "<script type=\"module\" src=\"/ashlar/js/toast.js?v=3\"></script>");
        assertTrue(out.contains("class=\"" + legacy.classes("region") + "\""));
        assertEquals(2, out.split("data-toast-announcer=\"[a-z]+\" class=\"sr-only\"", -1).length - 1);
        assertEquals(5, out.split("<template data-toast-template=", -1).length - 1);
        // A template's toast has an empty title and an empty message: both carry the hidden class.
        assertEquals(10, out.split("class=\"hidden ", -1).length - 1, "five templates, each with a hidden title and a hidden message");
        assertFalse(out.contains("src=\"/ashlar/js/toast.js"), "the migrated script is not loaded");
        assertTrue(out.contains("classList.toggle(\"hidden\"") && out.contains("<script type=\"module\">"), "the frozen original, which toggles the hidden class, is inline");
        assertFalse(legacy.rewrite(ToastBrowser.region("")).contains("<script"), "no script is added to markup that had none");
    }

    @Test
    void theFullLegacyRenderingAlsoWritesTheIconsBackAsThePreMigrationTemplateDid() throws Exception {
        ToastLegacyMarkup legacy = new ToastLegacyMarkup();
        IconLegacyMarkup icons = new IconLegacyMarkup();
        String out = icons.rewrite(legacy.rewrite(ToastBrowser.toast("t", new ToastBrowser.Spec("success", "T", "M"))));
        assertFalse(out.contains("ash-"), "no Ashlar class is left at all: " + out);
        assertTrue(out.contains("class=\"inline-block shrink-0 mt-0.5 h-5 w-5 text-green-600 dark:text-green-400\""), out);
        assertTrue(out.contains("class=\"" + icons.legacyFor("ash-icon h-4 w-4") + "\"") || out.contains("inline-block shrink-0 h-4 w-4"), out);
    }

    @Test
    void aToastInsideAPageIsRewrittenAndTheRestOfThePageIsUntouched() throws Exception {
        ToastLegacyMarkup legacy = new ToastLegacyMarkup();
        String before = "<header class=\"flex items-center gap-3\"><a class=\"ash-card\" href=\"/\">Home</a>";
        String after = "<span class=\"ash-popover__body\">x</span></header>";
        String out = legacy.rewrite(before + ToastBrowser.toast("t", new ToastBrowser.Spec("info", "T", "M")) + after);
        assertTrue(out.startsWith(before) && out.endsWith(after), out);
        assertTrue(out.contains("class=\"" + legacy.classes("container-info") + "\""));
    }

    @Test
    void markupWithoutAToastIsUntouchedAndAnUnknownOrIncompleteOneFails() throws Exception {
        ToastLegacyMarkup legacy = new ToastLegacyMarkup();
        String plain = "<div class=\"ash-card\"><p class=\"x\">text</p><span class=\"ash-sr-only\"></span></div>";
        assertEquals(plain, legacy.rewrite(plain));
        assertThrows(IllegalStateException.class, () -> legacy.rewrite("<div class=\"ash-toast__unknown\"></div>"));
        assertThrows(IllegalStateException.class, () -> legacy.rewrite("<svg class=\"ash-icon ash-toast__icon\"></svg>"), "an icon outside a toast");
        assertThrows(IllegalStateException.class, () -> legacy.rewrite("<div class=\"ash-toast ash-toast--loud\"></div>"), "a variant with no legacy classes");
    }

    @Test
    void theFixtureDefinesEveryRoleOnceAndItsTokensAreTheLegacyUtilities() throws Exception {
        ToastLegacyMarkup legacy = new ToastLegacyMarkup();
        assertEquals(ToastBrowser.ROLES.size(), ToastBrowser.legacyClasses().size());
        assertTrue(List.of(legacy.classes("container-info").split("\\s+")).containsAll(List.of("pointer-events-auto", "flex", "w-full", "gap-3", "rounded-lg", "border-l-4", "shadow-lg", "translate-x-4",
                "duration-200", "ease-out", "motion-reduce:transition-none", "touch-pan-y", "data-[toast-state=hidden]:hidden", "dark:bg-slate-800", "border-l-sky-500")));
        assertTrue(List.of(legacy.classes("region").split("\\s+")).containsAll(List.of("pointer-events-none", "fixed", "inset-x-4", "top-4", "z-50", "sm:left-auto", "sm:w-96")));
        assertEquals("hidden", legacy.classes("hidden"));
        assertEquals("sr-only", legacy.classes("label"));
        assertEquals("h-4 w-4", legacy.classes("close-icon"));
        assertThrows(IllegalStateException.class, () -> legacy.classes("nope"));
    }
}
