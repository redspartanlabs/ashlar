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
 * The contract of the browser {@link TablePixelTest} captures with (issue #34): it has partial rasterization switched off, no other suite's browser does, and the switch reaches the browser
 * that is started. These tests say what the browser is asked for; they cannot say that a future Chrome still honors the switch.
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
    void noOtherSuiteAsksForAStartupFlagOrBorrowsTheTablePixelBrowser() throws IOException {
        try (Stream<Path> files = Files.walk(SOURCES)) {
            List<String> users = files.filter(f -> f.toString().endsWith(".java"))
                    .filter(f -> Stream.of("withStartupFlag(", "pixelBrowser(", "disable-partial-raster").anyMatch(read(f)::contains))
                    .map(f -> f.getFileName().toString()).sorted().toList();
            assertEquals(List.of("DevToolsSession.java", "TablePixelBrowserTest.java", "TablePixelTest.java"), users);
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
        try (DevToolsSession pixel = TablePixelTest.pixelBrowser(chrome.get()); DevToolsSession plain = new DevToolsSession(chrome.get())) {
            List<String> pixelSwitches = switches(pixel);
            List<String> plainSwitches = switches(plain);
            // A switch both have shows that what was read is the command line, so the absence below means something.
            assertTrue(pixelSwitches.contains("--hide-scrollbars") && plainSwitches.contains("--hide-scrollbars"), pixelSwitches + " / " + plainSwitches);
            assertTrue(pixelSwitches.contains(FLAG), "the Table pixel browser was started with the flag: " + pixelSwitches);
            assertFalse(plainSwitches.contains(FLAG), "a default browser was not: " + plainSwitches);
        }
    }

    /** The command line as the running browser itself reports it, on its {@code chrome://version} page, split at white space. */
    private static List<String> switches(DevToolsSession cdp) throws Exception {
        cdp.navigate("chrome://version");
        return List.of(cdp.evaluate("document.getElementById('command_line').textContent").trim().split("\\s+"));
    }

    private static String read(Path file) {
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
