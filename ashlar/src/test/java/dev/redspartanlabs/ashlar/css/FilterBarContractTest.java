package dev.redspartanlabs.ashlar.css;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pins the source contract of the Filter Bar: its parameters and native structure, only Ashlar's classes in the template, and a stylesheet that is scoped to its own two classes, reaches into a
 * direct child only for margin and width, and is imported into {@code ash.components}. The rendered result is measured in a real browser by the showcase's {@code FilterBarParityTest}.
 */
class FilterBarContractTest {

    private static Path module;
    private static String generatedCss;

    @BeforeAll
    static void locate() throws IOException {
        String generated = System.getProperty("ashlar.css.generated");
        assertNotNull(generated, "ashlar.css.generated must be set by the Gradle test task");
        generatedCss = Files.readString(Path.of(generated), StandardCharsets.UTF_8).replace("\r\n", "\n");
        for (Path p = Path.of(generated).toAbsolutePath(); p != null; p = p.getParent()) {
            if (Files.isRegularFile(p.resolve("src/main/css/ashlar.css"))) {
                module = p;
                break;
            }
        }
        assertNotNull(module, "could not find the ashlar module above " + generated);
    }

    private static String read(String relative) throws IOException {
        return Files.readString(module.resolve(relative), StandardCharsets.UTF_8).replace("\r\n", "\n");
    }

    private static String template() throws IOException {
        return read("src/main/jte/ashlar/utilities/filter-bar.jte");
    }

    private static String stylesheet() throws IOException {
        return read("src/main/css/components/filter-bar.css").replaceAll("(?s)/\\*.*?\\*/", "");
    }

    @Test
    void theTemplateKeepsItsParametersAndItsNativeStructure() throws IOException {
        assertEquals(List.of("@param gg.jte.Content content", "@param String label = \"Filters\""), template().lines().filter(l -> l.startsWith("@param ")).toList());
        String markup = template().replaceAll("(?s)<%--.*?--%>", "").replaceAll("(?m)^@param .*$", "").replaceAll("\\s+", " ").trim();
        assertEquals("<fieldset class=\"ash-filter-bar\"> <legend class=\"ash-sr-only\">${label}</legend> <div class=\"ash-filter-bar__row\"> ${content} </div> </fieldset>", markup);
    }

    @Test
    void theStylesheetIsScopedToItsOwnClasses() throws IOException {
        List<String> selectors = CssScanner.flatRules(stylesheet()).stream().map(CssScanner.Rule::selector).toList();
        assertEquals(List.of(".ash-filter-bar", ".ash-filter-bar__row", ".ash-filter-bar > .ash-filter-bar__row > *", ".ash-filter-bar > .ash-filter-bar__row > :not(button)",
                ".ash-filter-bar > .ash-filter-bar__row > :not(button)"), selectors);
        assertFalse(stylesheet().contains("!important"));
        assertFalse(stylesheet().contains("@import") || stylesheet().contains("@layer") || stylesheet().contains("@apply") || stylesheet().contains("theme("), "the entry file assigns the layer");
        assertFalse(Pattern.compile("var\\(--(?!ash-)").matcher(stylesheet()).find(), "it reads no variable but Ashlar's own");
    }

    @Test
    void itReachesIntoADirectChildOnlyForItsMarginAndItsWidth() throws IOException {
        for (CssScanner.Rule rule : CssScanner.flatRules(stylesheet())) {
            if (rule.selector().contains("__row > ")) {
                assertTrue(List.of("margin-bottom", "width").containsAll(CssScanner.declarations(rule.block()).keySet()), rule.selector() + " " + rule.block());
            }
        }
    }

    @Test
    void theEntryFileImportsItIntoAshComponents() throws IOException {
        assertTrue(read("src/main/css/ashlar.css").contains("@import \"components/filter-bar.css\" layer(ash.components);"));
        assertTrue(generatedCss.contains(".ash-filter-bar__row"), "the assembled stylesheet holds it");
    }
}
