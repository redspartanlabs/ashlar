package dev.redspartanlabs.ashlar.showcase.cascade;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The behavior scenarios of Theme Toggle, shared by {@link ThemeToggleBehaviourTest} (legacy markup with the frozen legacy script against the migrated markup with the real script),
 * {@link ThemeToggleLegacyCharacterizationTest} (what the frozen legacy script did, written down before the migration) and {@link ThemeToggleMutationTest} (each rule of the script
 * broken on purpose).
 *
 * <p>A page is what the showcase's layout gives a Theme Toggle: the page's own bootstrap in the head (it sets {@code data-theme} on the root from {@code localStorage}, then from
 * {@code prefers-color-scheme}, then light, before anything paints; copied from {@code layout/page.jte}), two toggles (so "every toggle follows the one theme" is observable), a button before
 * them and one after them (so Tab has somewhere to come from and go to), and {@code theme.js} as a module. Storage is preset (or made to throw) by a script ahead of the bootstrap, and the
 * operating system's color scheme is emulated, so a scenario is the same every time.
 *
 * <p>Input is TRUSTED (real key events, real mouse clicks at the center of an element, the emulated system color scheme changing under the page).
 */
final class ThemeToggleScenarios {

    private ThemeToggleScenarios() {
    }

    /** One input and the fragments of the snapshot it must produce (written from what a theme toggle is for, not from either rendering's output). */
    record Step(String action, String... fragments) {
    }

    /**
     * A scenario: what is in storage before the page loads ({@code null} for nothing), whether storage throws on access, the system color scheme the page loads with, and the steps. A
     * first step {@code none} reads the page as it loads.
     */
    record Scenario(String name, String stored, boolean storageBlocked, String media, List<Step> steps) {
    }

    private static final String LIGHT_A = "a=false|Light|shown|hidden;";
    private static final String DARK_A = "a=true|Dark|hidden|shown;";
    private static final String LIGHT_B = "b=false|Light|shown|hidden;";
    private static final String DARK_B = "b=true|Dark|hidden|shown;";

    private static Step step(String action, String... fragments) {
        return new Step(action, fragments);
    }

    /** Both toggles show the light theme and the root says so. */
    private static Step light(String action, String stored, String... more) {
        List<String> all = new ArrayList<>(List.of("theme=light;", "stored=" + stored + ";", LIGHT_A, LIGHT_B));
        all.addAll(List.of(more));
        return new Step(action, all.toArray(String[]::new));
    }

    private static Step dark(String action, String stored, String... more) {
        List<String> all = new ArrayList<>(List.of("theme=dark;", "stored=" + stored + ";", DARK_A, DARK_B));
        all.addAll(List.of(more));
        return new Step(action, all.toArray(String[]::new));
    }

    static List<Scenario> all() {
        List<Scenario> s = new ArrayList<>();
        s.add(new Scenario("a mouse click flips the theme, stores it, and every toggle follows", null, false, "light", List.of(
                light("none", "null", "active=body;"),
                dark("click:#tt-a", "dark", "active=tt-a;", "fv=false;"),
                light("click:#tt-a", "light", "active=tt-a;", "fv=false;"),
                dark("click:#tt-b", "dark", "active=tt-b;"),
                light("click:#tt-a", "light"))));
        s.add(new Scenario("the keyboard: Tab reaches each toggle with a visible focus, Enter and Space flip the theme and focus stays", null, false, "light", List.of(
                light("none", "null"),
                step("focus:before", "active=before;"),
                light("key:Tab", "null", "active=tt-a;", "fv=true;"),
                dark("key:Enter", "dark", "active=tt-a;", "fv=true;"),
                light("key:Space", "light", "active=tt-a;", "fv=true;"),
                light("key:Tab", "light", "active=tt-b;", "fv=true;"),
                dark("key:Space", "dark", "active=tt-b;"),
                dark("key:Tab", "dark", "active=after;"),
                dark("key:Shift+Tab", "dark", "active=tt-b;"),
                light("key:Enter", "light", "active=tt-b;"))));
        s.add(new Scenario("a stored dark theme is shown by every toggle at load", "dark", false, "light", List.of(
                dark("none", "dark", "active=body;"),
                light("click:#tt-b", "light"),
                dark("click:#tt-a", "dark"))));
        s.add(new Scenario("with nothing stored the toggles show the system's dark scheme and follow it live", null, false, "dark", List.of(
                dark("none", "null"),
                light("media:light", "null"),
                dark("media:dark", "null"),
                light("click:#tt-a", "light"),
                light("media:light", "light"),
                light("media:dark", "light"))));
        s.add(new Scenario("an explicit stored choice beats the system scheme, at load and afterwards", "light", false, "dark", List.of(
                light("none", "light"),
                light("media:light", "light"),
                light("media:dark", "light"),
                dark("click:#tt-b", "dark"),
                dark("media:light", "dark"))));
        s.add(new Scenario("a stored value that is not a theme is ignored, so the system scheme decides", "blue", false, "dark", List.of(
                dark("none", "blue"),
                light("media:light", "blue"),
                dark("click:#tt-a", "dark"),
                dark("media:light", "dark"))));
        s.add(new Scenario("blocked storage never breaks the page: toggling works, nothing is kept, the system scheme is still followed", null, true, "light", List.of(
                light("none", "ERR"),
                dark("click:#tt-a", "ERR", "active=tt-a;"),
                light("key:Space", "ERR"),
                dark("media:dark", "ERR"),
                light("media:light", "ERR"))));
        s.add(new Scenario("a click on the label text or on the icon is a click on the button", null, false, "light", List.of(
                light("none", "null"),
                dark("click:#tt-a [data-theme-toggle-label]", "dark", "active=tt-a;"),
                light("click:#tt-a [data-theme-toggle-icon-dark] svg", "light", "active=tt-a;"),
                dark("click:#tt-a [data-theme-toggle-icon-light] svg", "dark"),
                light("click:#tt-b [data-theme-toggle-icon-dark]", "light"))));
        return s;
    }

    // ---------------------------------------------------------------- the page

    /** The inline snapshot: everything a person can observe of the toggles and the theme. */
    private static final String SNAPSHOT = """
            window.__snap = function () {
              var root = document.documentElement;
              var stored;
              try { stored = String(window.localStorage.getItem('theme')); } catch (e) { stored = 'ERR'; }
              var show = function (el) { return getComputedStyle(el).display === 'none' ? 'hidden' : 'shown'; };
              var toggle = function (id) {
                var b = document.getElementById(id);
                return b.getAttribute('aria-pressed') + '|' + b.querySelector('[data-theme-toggle-label]').textContent
                  + '|' + show(b.querySelector('[data-theme-toggle-icon-light]')) + '|' + show(b.querySelector('[data-theme-toggle-icon-dark]'));
              };
              var ae = document.activeElement;
              return 'theme=' + root.getAttribute('data-theme') + ';stored=' + stored + ';a=' + toggle('tt-a') + ';b=' + toggle('tt-b')
                + ';active=' + (ae.id || ae.tagName.toLowerCase()) + ';fv=' + (ae.matches ? ae.matches(':focus-visible') : false) + ';';
            };
            """;

    /** The page's own bootstrap, as {@code layout/page.jte} writes it (the theme part). */
    private static final String BOOTSTRAP = """
            (function () {
              var VALID_THEMES = ["light", "dark"];
              var theme = "light";
              try {
                var stored = window.localStorage.getItem("theme");
                if (VALID_THEMES.indexOf(stored) !== -1) {
                  theme = stored;
                } else if (window.matchMedia && window.matchMedia("(prefers-color-scheme: dark)").matches) {
                  theme = "dark";
                }
              } catch (error) {
                theme = "light";
              }
              document.documentElement.setAttribute("data-theme", theme);
            })();
            """;

    /** A page for a scenario, in the legacy rendering (Tailwind classes on the oracle) or the migrated one (Ashlar's stylesheet with the showcase's), loading the script at {@code scriptUrl}. */
    static String page(boolean legacyRendering, String scriptUrl, Scenario scenario) throws IOException {
        String a = ThemeToggleBrowser.serverMarkup("tt-a");
        String b = ThemeToggleBrowser.serverMarkup("tt-b");
        if (legacyRendering) {
            Map<String, String> classes = ThemeToggleBrowser.legacyClasses();
            a = ThemeToggleBrowser.legacy(a, classes);
            b = ThemeToggleBrowser.legacy(b, classes);
        }
        List<String> sheets = legacyRendering ? ThemeToggleBrowser.legacySheets() : List.of(ParityFrames.APP);
        StringBuilder links = new StringBuilder();
        sheets.forEach(href -> links.append("<link rel=\"stylesheet\" href=\"").append(href).append("\">"));
        String storage = (scenario.storageBlocked()
                ? "Object.defineProperty(window,'localStorage',{configurable:true,get:function(){throw new DOMException('blocked','SecurityError');}});"
                : "") + "try{window.localStorage.clear();" + (scenario.stored() == null ? "" : "window.localStorage.setItem('theme','" + scenario.stored() + "');") + "}catch(e){}";
        return "<!doctype html><html><head><meta charset=\"utf-8\">" + links + "<script>" + storage + "</script><script>" + BOOTSTRAP + "</script>"
                + "<style>*,*::before,*::after{transition:none !important}</style></head>"
                + "<body style=\"margin:8px;font-family:Arial,Helvetica,sans-serif\"><button type=\"button\" id=\"before\">Before</button> " + a + " " + b + " <button type=\"button\" id=\"after\">After</button>"
                + "<script>" + SNAPSHOT + "</script><script type=\"module\" src=\"" + scriptUrl + "\"></script></body></html>";
    }

    // ---------------------------------------------------------------- running

    /** Performs one input: the browser's own, plus changing the emulated system color scheme. */
    static void perform(DevToolsSession cdp, String action) throws Exception {
        if (action.startsWith("media:")) {
            setMedia(cdp, action.substring("media:".length()));
            Thread.sleep(80);
            return;
        }
        ChoiceBrowser.perform(cdp, action);
    }

    static void setMedia(DevToolsSession cdp, String scheme) throws Exception {
        cdp.call("Emulation.setEmulatedMedia", "{\"features\":[{\"name\":\"prefers-color-scheme\",\"value\":\"" + scheme + "\"}]}");
    }

    /**
     * Loads the scenario's page in this browser (which must be a fresh one: a browser remembers how the last interaction happened, and that decides what a script-focused element
     * matches for {@code :focus-visible}) and returns the snapshot after every step.
     */
    static List<String> run(DevToolsSession cdp, String url, Scenario scenario) throws Exception {
        setMedia(cdp, scenario.media());
        cdp.navigate(url);
        List<String> transcript = new ArrayList<>();
        for (Step step : scenario.steps()) {
            perform(cdp, step.action());
            transcript.add(cdp.evaluate("window.__snap()"));
        }
        return transcript;
    }

    /** Fragments each step required that its snapshot does not contain. */
    static List<String> unmet(String label, Scenario scenario, List<String> transcript) {
        List<String> problems = new ArrayList<>();
        for (int i = 0; i < scenario.steps().size(); i++) {
            for (String fragment : scenario.steps().get(i).fragments()) {
                if (!transcript.get(i).contains(fragment)) {
                    problems.add(label + " | " + scenario.name() + " | step #" + i + " " + scenario.steps().get(i).action() + ": missing " + fragment + " in " + transcript.get(i));
                }
            }
        }
        return problems;
    }
}
