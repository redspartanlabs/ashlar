package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The Filter Bar template's public contract: its two parameters, its default, and its structure. No browser. */
class FilterBarRenderTest {

    private static int count(String text, String part) {
        int n = 0;
        for (int at = text.indexOf(part); at >= 0; at = text.indexOf(part, at + part.length())) {
            n++;
        }
        return n;
    }

    @Test
    void theParametersAndTheirDefaultsAreTheTemplatesContract() throws Exception {
        String template = Files.readString(Path.of("..", "ashlar", "src", "main", "jte", "ashlar", "utilities", "filter-bar.jte")).replace("\r\n", "\n");
        assertEquals(List.of("gg.jte.Content content", "String label = \"Filters\""), template.lines().filter(l -> l.startsWith("@param ")).map(l -> l.substring(7)).toList());
    }

    @Test
    void itIsOneFieldsetWithALegendAndOneRowHoldingTheContent() {
        String html = FilterBarBrowser.realTemplate("Quick filters", "<input name=\"a\"><button type=\"submit\">Go</button>");
        // An attribute value may hold a ">", so a tag is matched as its quoted values and everything else.
        String attributes = "(?:\"[^\"]*\"|[^>\"])*";
        assertTrue(html.matches("(?s)<fieldset" + attributes + ">\\s*<legend" + attributes + ">Quick filters</legend>\\s*<div" + attributes + ">\\s*<input name=\"a\"><button type=\"submit\">Go</button>\\s*</div>\\s*</fieldset>"), html);
        assertEquals(1, count(html, "<fieldset"));
        assertEquals(1, count(html, "<div"));
        assertFalse(html.contains("data-"), "it has no data hook");
        assertFalse(html.contains("<script"), "it has no script");
    }

    @Test
    void theLabelDefaultsToFilters() {
        String html = FilterBarBrowser.render(OverlayBrowser.o("content", OverlayBrowser.raw("")));
        assertTrue(html.contains(">Filters</legend>"), html);
    }

    @Test
    void theLabelIsEscapedAndTheContentIsNot() {
        String html = FilterBarBrowser.realTemplate("<b> & more", "<b>bold</b>");
        assertTrue(html.contains("&lt;b> &amp; more</legend>") || html.contains("&lt;b&gt; &amp; more</legend>"), html);
        assertTrue(html.contains("<b>bold</b>"), html);
    }
}
