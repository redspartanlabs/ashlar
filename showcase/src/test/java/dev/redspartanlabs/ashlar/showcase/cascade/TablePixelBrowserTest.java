package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The contract of the browsers {@link TablePixelTest}, {@link ThemeTogglePixelTest}, {@link ComboboxPixelTest}, {@link SelectPixelTest}, {@link DatePickerPixelTest} (which {@link DatePickerSkinTest} and
 * {@link DateRangeCompositionTest} borrow) and {@link DateRangePickerPixelTest} capture with (issue #34 for Table; the others are the same switch for the same reason): they have partial rasterization switched off, no other suite's browser does, and the switch reaches the browser that is started. These tests say what the browsers are asked for; they cannot say
 * that a future Chrome still honors the switch.
 */
class TablePixelBrowserTest {

    private static final String FLAG = "--disable-partial-raster";
    private static final Path CHROME = Path.of("some", "chrome");
    private static final Path PROFILE = Path.of("some", "profile");
    private static final Path SOURCES = Path.of("src/test/java");

    /** The command every other suite's browser is started with, stated in full: a change to it is a change to all of them. */
    private static List<String> defaultCommand() {
        List<String> command = new ArrayList<>(List.of(CHROME.toString(), "--headless=new", "--disable-gpu", "--no-first-run", "--no-default-browser-check",
                "--user-data-dir=" + PROFILE, "--remote-debugging-port=0", "--remote-allow-origins=*", "--hide-scrollbars",
                "--blink-settings=primaryHoverType=2,availableHoverTypes=2", "about:blank"));
        if (System.getenv("CI") != null) {
            command.add("--no-sandbox");
        }
        return command;
    }

    @Test
    void theDefaultBrowserCommandIsUnchangedAndDoesNotHaveTheFlag() {
        assertEquals(defaultCommand(), DevToolsSession.chromeCommand(CHROME, PROFILE));
        assertFalse(defaultCommand().contains(FLAG));
    }

    @Test
    void theTablePixelFlagIsAddedBeforeTheFirstPageAndNothingElseChanges() {
        assertEquals(FLAG, TablePixelTest.RASTER_FLAG);
        List<String> expected = defaultCommand();
        expected.add(expected.indexOf("about:blank"), FLAG);
        assertEquals(expected, DevToolsSession.chromeCommand(CHROME, PROFILE, TablePixelTest.RASTER_FLAG));
    }

    @Test
    void tablePixelTestAndItsRetryControlsOpenNoDefaultBrowser() {
        for (String file : List.of("TablePixelTest.java", "TablePixelRetryMechanismTest.java")) {
            String source = read(SOURCES.resolve("dev/redspartanlabs/ashlar/showcase/cascade/" + file));
            assertFalse(source.contains("new DevToolsSession("), file + " must open its browsers through TablePixelTest.pixelBrowser");
        }
    }

    @Test
    void theThemeTogglePixelFlagIsTheSameSwitchAndIsAddedTheSameWay() {
        assertEquals(FLAG, ThemeTogglePixelTest.RASTER_FLAG);
        assertEquals(TablePixelTest.RASTER_FLAG, ThemeTogglePixelTest.RASTER_FLAG);
        List<String> expected = defaultCommand();
        expected.add(expected.indexOf("about:blank"), FLAG);
        assertEquals(expected, DevToolsSession.chromeCommand(CHROME, PROFILE, ThemeTogglePixelTest.RASTER_FLAG));
    }

    @Test
    void themeTogglePixelTestOpensNoDefaultBrowserAndKeepsItsComparisonExact() {
        String source = read(SOURCES.resolve("dev/redspartanlabs/ashlar/showcase/cascade/ThemeTogglePixelTest.java"));
        assertFalse(source.contains("new DevToolsSession("), "ThemeTogglePixelTest must open its browsers through ThemeTogglePixelTest.pixelBrowser");
        assertEquals(3, occurrences(source, "pixelBrowser(session.chrome().executable())"), "the two comparisons and the controls each open their browser through pixelBrowser");
        // The picture comparison is still byte for byte: the switch is the only change, so no tolerance, noise envelope or retry has been added to this suite.
        assertTrue(source.contains("!legacy.get(id).equals(migrated.get(id))"), "the pictures are compared for equal bytes");
        for (String tolerance : List.of("PixelPolicy", "TablePixelRetry", "TablePixelNoiseEnvelopes", "Tolerance")) {
            assertFalse(source.contains(tolerance), "ThemeTogglePixelTest must not use " + tolerance);
        }
    }

    @Test
    void theComboboxPixelFlagIsTheSameSwitchAndIsAddedTheSameWay() {
        assertEquals(FLAG, ComboboxPixelTest.RASTER_FLAG);
        assertEquals(TablePixelTest.RASTER_FLAG, ComboboxPixelTest.RASTER_FLAG);
        List<String> expected = defaultCommand();
        expected.add(expected.indexOf("about:blank"), FLAG);
        assertEquals(expected, DevToolsSession.chromeCommand(CHROME, PROFILE, ComboboxPixelTest.RASTER_FLAG));
    }

    @Test
    void comboboxPixelTestOpensNoDefaultBrowserAndKeepsItsComparisonExact() {
        String source = read(SOURCES.resolve("dev/redspartanlabs/ashlar/showcase/cascade/ComboboxPixelTest.java"));
        assertFalse(source.contains("new DevToolsSession("), "ComboboxPixelTest must open its browsers through ComboboxPixelTest.pixelBrowser");
        assertEquals(1, occurrences(source, "pixelBrowser(session.chrome().executable())"), "the comparison and its control share the one browser it opens through pixelBrowser");
        // The picture comparison is still byte for byte: the switch is the only change, so no tolerance, noise envelope or retry has been added to this suite.
        assertTrue(source.contains("!e.getValue().equals(current.get(e.getKey()))"), "the pictures are compared for equal bytes");
        for (String tolerance : List.of("PixelPolicy", "TablePixelRetry", "TablePixelNoiseEnvelopes", "Tolerance")) {
            assertFalse(source.contains(tolerance), "ComboboxPixelTest must not use " + tolerance);
        }
    }

    @Test
    void theSelectPixelFlagIsTheSameSwitchAndIsAddedTheSameWay() {
        assertEquals(FLAG, SelectPixelTest.RASTER_FLAG);
        assertEquals(TablePixelTest.RASTER_FLAG, SelectPixelTest.RASTER_FLAG);
        List<String> expected = defaultCommand();
        expected.add(expected.indexOf("about:blank"), FLAG);
        assertEquals(expected, DevToolsSession.chromeCommand(CHROME, PROFILE, SelectPixelTest.RASTER_FLAG));
    }

    @Test
    void selectPixelTestOpensNoDefaultBrowserAndKeepsItsComparisonExact() {
        String source = read(SOURCES.resolve("dev/redspartanlabs/ashlar/showcase/cascade/SelectPixelTest.java"));
        assertFalse(source.contains("new DevToolsSession("), "SelectPixelTest must open its browsers through SelectPixelTest.pixelBrowser");
        assertEquals(1, occurrences(source, "pixelBrowser(session.chrome().executable())"), "the comparison and its control share the one browser it opens through pixelBrowser");
        // The picture comparison is still byte for byte: the switch is the only change, so no tolerance, noise envelope or retry has been added to this suite.
        assertTrue(source.contains("!e.getValue().equals(current.get(e.getKey()))"), "the pictures are compared for equal bytes");
        for (String tolerance : List.of("PixelPolicy", "TablePixelRetry", "TablePixelNoiseEnvelopes", "Tolerance")) {
            assertFalse(source.contains(tolerance), "SelectPixelTest must not use " + tolerance);
        }
    }

    @Test
    void theDatePickerPixelFlagIsTheSameSwitchAndIsAddedTheSameWay() {
        assertEquals(FLAG, DatePickerPixelTest.RASTER_FLAG);
        assertEquals(TablePixelTest.RASTER_FLAG, DatePickerPixelTest.RASTER_FLAG);
        List<String> expected = defaultCommand();
        expected.add(expected.indexOf("about:blank"), FLAG);
        assertEquals(expected, DevToolsSession.chromeCommand(CHROME, PROFILE, DatePickerPixelTest.RASTER_FLAG));
    }

    @Test
    void theDatePickerPixelSuitesOpenNoDefaultBrowserAndKeepTheirComparisonsExact() {
        String pixel = read(SOURCES.resolve("dev/redspartanlabs/ashlar/showcase/cascade/DatePickerPixelTest.java"));
        assertFalse(pixel.contains("new DevToolsSession("), "DatePickerPixelTest must open its browsers through DatePickerPixelTest.pixelBrowser");
        assertEquals(1, occurrences(pixel, "pixelBrowser(session.chrome().executable())"), "the comparison and its control share the one browser it opens through pixelBrowser");
        // The picture comparison is still byte for byte: the switch is the only change, so no tolerance, noise envelope or retry has been added to this suite.
        assertTrue(pixel.contains("!e.getValue().equals(current.get(e.getKey()))"), "the pictures are compared for equal bytes");
        for (String name : List.of("DatePickerPixelTest", "DatePickerSkinTest", "DateRangeCompositionTest")) {
            String source = read(SOURCES.resolve("dev/redspartanlabs/ashlar/showcase/cascade/" + name + ".java"));
            assertFalse(source.contains("new DevToolsSession("), name + " must open its browsers through DatePickerPixelTest.pixelBrowser");
            for (String tolerance : List.of("PixelPolicy", "TablePixelRetry", "TablePixelNoiseEnvelopes", "Tolerance")) {
                assertFalse(source.contains(tolerance), name + " must not use " + tolerance);
            }
        }
        for (String name : List.of("DatePickerSkinTest", "DateRangeCompositionTest")) {
            String source = read(SOURCES.resolve("dev/redspartanlabs/ashlar/showcase/cascade/" + name + ".java"));
            assertEquals(1, occurrences(source, "DatePickerPixelTest.pixelBrowser(session.chrome().executable())"), name + " opens its one browser through DatePickerPixelTest.pixelBrowser");
        }
    }

    @Test
    void theDateRangePickerPixelSuiteBorrowsTheDatePickersBrowserAndKeepsItsComparisonExact() {
        String pixel = read(SOURCES.resolve("dev/redspartanlabs/ashlar/showcase/cascade/DateRangePickerPixelTest.java"));
        assertFalse(pixel.contains("new DevToolsSession("), "DateRangePickerPixelTest must open its browsers through DateRangePickerPixelTest.pixelBrowser");
        assertEquals(1, occurrences(pixel, "return DatePickerPixelTest.pixelBrowser(chrome);"), "its one browser factory is the Date Picker's, the same switch");
        assertEquals(1, occurrences(pixel, "pixelBrowser(session.chrome().executable())"), "the comparison and its controls share the one browser it opens through pixelBrowser");
        // The picture comparison is still byte for byte: the switch is the only change, so no tolerance, noise envelope or retry has been added to this suite.
        assertTrue(pixel.contains("!e.getValue().equals(current.get(e.getKey()))"), "the pictures are compared for equal bytes");
        for (String tolerance : List.of("PixelPolicy", "TablePixelRetry", "TablePixelNoiseEnvelopes", "Tolerance")) {
            assertFalse(pixel.contains(tolerance), "DateRangePickerPixelTest must not use " + tolerance);
        }
        // The pictures of the other Date Range Picker suites are not pixel captures: none of them asks for a startup flag or a pixel browser.
        for (String name : List.of("DateRangePickerSkinTest", "DateRangePickerParityTest", "DateRangePickerBehaviourTest", "DateRangePickerRealPagesTest", "DateRangePickerBrowser", "DateRangePickerStates")) {
            String source = read(SOURCES.resolve("dev/redspartanlabs/ashlar/showcase/cascade/" + name + ".java"));
            assertFalse(source.contains("withStartupFlag(") || source.contains("pixelBrowser(") || source.contains("disable-partial-raster"), name + " asks for no startup flag");
        }
    }

    @Test
    void onlyTheTableThemeToggleComboboxSelectDatePickerAndDateRangePickerPixelSuitesAskForAStartupFlagOrBorrowAPixelBrowser() throws IOException {
        try (Stream<Path> files = Files.walk(SOURCES)) {
            List<String> users = files.filter(f -> f.toString().endsWith(".java"))
                    .filter(f -> Stream.of("withStartupFlag(", "pixelBrowser(", "disable-partial-raster").anyMatch(read(f)::contains))
                    .map(f -> f.getFileName().toString()).sorted().toList();
            assertEquals(List.of("ComboboxPixelTest.java", "DatePickerPixelTest.java", "DatePickerSkinTest.java", "DateRangeCompositionTest.java", "DateRangePickerPixelTest.java", "DevToolsSession.java", "SelectPixelTest.java", "TablePixelBrowserTest.java", "TablePixelTest.java", "ThemeTogglePixelTest.java"), users);
        }
    }

    @Test
    @Timeout(120)
    void theBrowserThatIsStartedReallyHasTheFlagAndADefaultBrowserDoesNot() throws Exception {
        var chrome = HeadlessChrome.find();
        if (chrome.isEmpty()) {
            if (System.getenv("CI") != null || "true".equalsIgnoreCase(System.getenv("ASHLAR_REQUIRE_BROWSER"))) {
                throw new IllegalStateException("Chrome is required (CI or ASHLAR_REQUIRE_BROWSER set) but was not found.");
            }
            Assumptions.abort("Chrome not found; the real-browser command line was not tested");
        }
        try (DevToolsSession pixel = TablePixelTest.pixelBrowser(chrome.get()); DevToolsSession toggle = ThemeTogglePixelTest.pixelBrowser(chrome.get());
                DevToolsSession combobox = ComboboxPixelTest.pixelBrowser(chrome.get()); DevToolsSession select = SelectPixelTest.pixelBrowser(chrome.get());
                DevToolsSession datePicker = DatePickerPixelTest.pixelBrowser(chrome.get()); DevToolsSession dateRange = DateRangePickerPixelTest.pixelBrowser(chrome.get());
                DevToolsSession plain = new DevToolsSession(chrome.get())) {
            List<String> pixelSwitches = switches(pixel);
            List<String> toggleSwitches = switches(toggle);
            List<String> comboboxSwitches = switches(combobox);
            List<String> selectSwitches = switches(select);
            List<String> datePickerSwitches = switches(datePicker);
            List<String> dateRangeSwitches = switches(dateRange);
            List<String> plainSwitches = switches(plain);
            // A switch all of them have shows that what was read is the command line, so the absence below means something.
            assertTrue(pixelSwitches.contains("--hide-scrollbars") && toggleSwitches.contains("--hide-scrollbars") && comboboxSwitches.contains("--hide-scrollbars")
                    && selectSwitches.contains("--hide-scrollbars") && datePickerSwitches.contains("--hide-scrollbars") && plainSwitches.contains("--hide-scrollbars"),
                    pixelSwitches + " / " + toggleSwitches + " / " + comboboxSwitches + " / " + selectSwitches + " / " + datePickerSwitches + " / " + plainSwitches);
            assertTrue(pixelSwitches.contains(FLAG), "the Table pixel browser was started with the flag: " + pixelSwitches);
            assertTrue(toggleSwitches.contains(FLAG), "the Theme Toggle pixel browser was started with the flag: " + toggleSwitches);
            assertTrue(comboboxSwitches.contains(FLAG), "the Combobox pixel browser was started with the flag: " + comboboxSwitches);
            assertTrue(selectSwitches.contains(FLAG), "the Select pixel browser was started with the flag: " + selectSwitches);
            assertTrue(datePickerSwitches.contains(FLAG), "the Date Picker pixel browser was started with the flag: " + datePickerSwitches);
            assertTrue(dateRangeSwitches.contains(FLAG) && dateRangeSwitches.contains("--hide-scrollbars"), "the Date Range Picker pixel browser was started with the flag: " + dateRangeSwitches);
            assertFalse(plainSwitches.contains(FLAG), "a default browser was not: " + plainSwitches);
        }
    }

    /** The command line as the running browser itself reports it, on its {@code chrome://version} page, split at white space. */
    private static List<String> switches(DevToolsSession cdp) throws Exception {
        cdp.navigate("chrome://version");
        return List.of(cdp.evaluate("document.getElementById('command_line').textContent").trim().split("\\s+"));
    }

    private static int occurrences(String text, String part) {
        int count = 0;
        for (int at = text.indexOf(part); at >= 0; at = text.indexOf(part, at + part.length())) {
            count++;
        }
        return count;
    }

    private static String read(Path file) {
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
