package dev.redspartanlabs.ashlar.showcase.cascade;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What the Theme Toggle suites share: the migrated markup, which is the real {@code theme-toggle.jte} rendered (its script tag removed, so a page decides which script runs), the
 * markup the template rendered before the migration (the migrated markup rewritten to the Tailwind classes read from {@code /parity/theme-toggle/theme-toggle-legacy.html}, the one
 * source of truth for what "legacy" means), the states every parity suite measures, and the in-page measurement ({@link ToggleBrowser#measureScript}).
 *
 * <p>The button is rendered the way the server renders it, in the light state. A dark state is that markup as {@code theme.js} leaves it (aria-pressed true, the two icons swapped, the
 * word "Dark"), so the parity suites compare what the person sees in each theme without depending on a script. The script's own behavior is {@link ThemeToggleBehaviourTest}'s.
 */
final class ThemeToggleBrowser {

    private ThemeToggleBrowser() {
    }

    static final List<String> ROLES = List.of("button", "icon-hidden", "icon");

    private static final Pattern LEGACY = Pattern.compile("data-legacy-role=\"([a-z-]+)\" class=\"([^\"]+)\"");

    /** The legacy class strings by role, read from the fixture. */
    static Map<String, String> legacyClasses() throws IOException {
        String html;
        try (InputStream in = ThemeToggleBrowser.class.getResourceAsStream("/parity/theme-toggle/theme-toggle-legacy.html")) {
            if (in == null) {
                throw new IOException("missing /parity/theme-toggle/theme-toggle-legacy.html");
            }
            html = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        Map<String, String> byRole = new LinkedHashMap<>();
        Matcher m = LEGACY.matcher(html);
        while (m.find()) {
            if (byRole.put(m.group(1), m.group(2)) != null) {
                throw new IllegalStateException("theme-toggle-legacy.html defines " + m.group(1) + " twice");
            }
        }
        if (!byRole.keySet().equals(java.util.Set.copyOf(ROLES))) {
            throw new IllegalStateException("theme-toggle-legacy.html must define exactly " + ROLES + ", found " + byRole.keySet());
        }
        return byRole;
    }

    // ---------------------------------------------------------------- the markup

    /** The Theme Toggle as the server renders it (light state), without its script tag. */
    static String serverMarkup(String id) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("id", id);
        String html = OverlayBrowser.renderComponent("theme-toggle.jte", params);
        return html.replaceAll("<script[^>]*></script>", "").strip();
    }

    private static String replaceOnce(String html, String from, String to) {
        int at = html.indexOf(from);
        if (at < 0 || html.indexOf(from, at + 1) >= 0) {
            throw new IllegalStateException("expected exactly one occurrence of: " + from);
        }
        return html.replace(from, to);
    }

    /** The markup after {@code theme.js} has made the toggle show the dark theme. */
    static String asDark(String light) {
        String html = replaceOnce(light, "aria-pressed=\"false\"", "aria-pressed=\"true\"");
        html = replaceOnce(html, "data-theme-toggle-icon-light class=\"ash-theme-toggle__icon\">", "data-theme-toggle-icon-light class=\"ash-theme-toggle__icon\" hidden>");
        html = replaceOnce(html, "data-theme-toggle-icon-dark class=\"ash-theme-toggle__icon\" hidden>", "data-theme-toggle-icon-dark class=\"ash-theme-toggle__icon\">");
        return replaceOnce(html, ">Light</span>", ">Dark</span>");
    }

    private static final Pattern WRAPPER = Pattern.compile("(data-theme-toggle-icon-(?:light|dark)) class=\"ash-theme-toggle__icon\"( hidden)?");

    /** The markup the template rendered before the migration: every migrated part rewritten to its legacy classes. */
    static String legacy(String migrated, Map<String, String> classes) {
        String html = replaceOnce(migrated, "class=\"ash-theme-toggle\"", "class=\"" + classes.get("button") + "\"");
        Matcher m = WRAPPER.matcher(html);
        StringBuilder out = new StringBuilder();
        int cursor = 0;
        int wrappers = 0;
        while (m.find()) {
            wrappers++;
            out.append(html, cursor, m.start()).append(m.group(1)).append(m.group(2) == null ? "" : " class=\"" + classes.get("icon-hidden") + "\"");
            cursor = m.end();
        }
        if (wrappers != 2) {
            throw new IllegalStateException("expected the two icon wrappers, found " + wrappers);
        }
        html = out.append(html.substring(cursor)).toString();
        html = replaceOnce(html, "data-theme-toggle-label class=\"ash-theme-toggle__label\"", "data-theme-toggle-label");
        html = html.replace("class=\"ash-icon ash-icon--sm\"", "class=\"ash-icon " + classes.get("icon") + "\"");
        if (html.contains("ash-theme-toggle") || html.contains("ash-icon--sm")) {
            throw new IllegalStateException("a migrated class is left after the rewrite: " + html);
        }
        return html;
    }

    // ---------------------------------------------------------------- the parity fixtures

    /** A state: whether the toggle shows the dark theme, whether it sits in the page's masthead, and the pseudo-classes forced on the button while it is measured. */
    record Case(String key, boolean dark, boolean masthead, List<String> pseudo) {
    }

    static final List<Case> CASES = new ArrayList<>();

    static {
        Object[][] states = {
                {"light", false, false, List.of()}, {"dark", true, false, List.of()},
                {"light hover", false, false, List.of("hover")}, {"dark hover", true, false, List.of("hover")},
                {"light focus-visible", false, false, List.of("focus", "focus-visible")}, {"dark focus-visible", true, false, List.of("focus", "focus-visible")},
                {"light focus only", false, false, List.of("focus")}, {"light active", false, false, List.of("active")},
                {"masthead light", false, true, List.of()}, {"masthead dark", true, true, List.of()},
                {"masthead hover", false, true, List.of("hover")}, {"masthead focus-visible", false, true, List.of("focus", "focus-visible")}};
        for (Object[] c : states) {
            @SuppressWarnings("unchecked") List<String> pseudo = (List<String>) c[3];
            CASES.add(new Case((String) c[0], (Boolean) c[1], (Boolean) c[2], pseudo));
        }
    }

    static String idOf(int index) {
        return "tt" + (index + 1);
    }

    /** One case's toggle in a measurable wrapper (ToggleBrowser's measurement reads {@code [data-field]}). */
    static String field(Case c, String id) {
        String toggle = serverMarkup(id);
        return "<div data-field=\"" + id + "\" style=\"margin:0 0 12px\">" + (c.dark() ? asDark(toggle) : toggle) + "</div>";
    }

    private static final Pattern TAG_START = Pattern.compile("<(header|main|div|span|button|svg)(?=[\\s>])");

    /** Marks every element of the page with data-parity so the scoped legacy stylesheet can address exactly those (ChoiceBrowser's marker does not know button or svg). */
    static String marked(String html) {
        Matcher m = TAG_START.matcher(html);
        StringBuilder out = new StringBuilder();
        int at = 0;
        while (m.find()) {
            out.append(html, at, m.end());
            if (!html.substring(m.end(), html.indexOf('>', m.end())).contains("data-parity")) {
                out.append(" data-parity");
            }
            at = m.end();
        }
        return out.append(html.substring(at)).toString();
    }

    /** The body of a parity page: the masthead cases inside a {@code <header>} that is a direct child of the body (what the Civic skin's masthead rules select), the others after it. */
    static String[] bodies(Map<String, String> classes) {
        StringBuilder[] mast = {new StringBuilder(), new StringBuilder()};
        StringBuilder[] plain = {new StringBuilder(), new StringBuilder()};
        for (int i = 0; i < CASES.size(); i++) {
            String migrated = field(CASES.get(i), idOf(i));
            StringBuilder[] into = CASES.get(i).masthead() ? mast : plain;
            into[0].append(migrated);
            into[1].append(legacy(migrated, classes));
        }
        String[] bodies = new String[2];
        for (int side = 0; side < 2; side++) {
            // <main> first: Ledger gives the site header a 2px bottom border width and no style, which only Tailwind's Preflight turns into a visible border, so with Tailwind
            // removed the header is 2px shorter. That is the page's masthead, not the toggle, and nothing measured may sit below it. It is still a direct child of the body.
            bodies[side] = marked("<main style=\"padding:8px\">" + plain[side] + "</main><header style=\"padding:8px\">" + mast[side] + "</header>");
        }
        return bodies;
    }

    /** A parity page: the sheets, the configuration's theme and skin, and the body as it is (the masthead is a direct child of the body). */
    static String page(List<String> sheets, ParityConfigs.Config config, String body) {
        StringBuilder links = new StringBuilder();
        sheets.forEach(href -> links.append("<link rel=\"stylesheet\" href=\"").append(href).append("\">"));
        if (config.skin() != null) {
            links.append("<link rel=\"stylesheet\" href=\"/css/theme-").append(config.skin()).append(".css\">");
        }
        String skin = config.skin() == null ? "" : " data-skin=\"" + config.skin() + "\"";
        return "<!doctype html><html data-theme=\"" + config.theme() + "\"" + skin + "><head><meta charset=\"utf-8\">" + links
                + "<style>*,*::before,*::after{transition:none !important;animation-play-state:paused !important}</style></head><body style=\"margin:8px;width:600px;"
                + "font-family:Arial,Helvetica,sans-serif;color:rgb(15, 23, 42)\">" + body + "</body></html>";
    }

    /** The stylesheets of the legacy rendering: Ashlar's own (the Icon inside the button was already Ashlar's, and it is the same on both sides), then the Theme Toggle oracle. */
    static List<String> legacySheets() {
        return List.of(ParityFrames.ASHLAR, ParityFrames.generated("theme-toggle-oracle.css"));
    }

    /** The stylesheets of the scoped legacy rendering (the Tailwind-removed comparison): Ashlar's own, then only the utilities the legacy toggle itself used. */
    static List<String> scopedSheets() {
        return List.of(ParityFrames.ASHLAR, ParityFrames.generated("theme-toggle-legacy-scoped.css"));
    }

    /** One measured value of a case (see {@link ToggleBrowser#measureScript}): the {@code nth} element with this tag in the case's field, and its computed property (or box value). */
    static String value(Map<String, String> measured, String caseKey, String tag, int nth, String property) {
        String field = idOf(indexOf(caseKey));
        int seen = 0;
        for (Map.Entry<String, String> e : measured.entrySet()) {
            if (e.getKey().startsWith(field + ":") && e.getKey().contains(":" + tag + "|") && e.getKey().endsWith("|" + property) && seen++ == nth) {
                return e.getValue();
            }
        }
        throw new AssertionError("no " + property + " of " + tag + "#" + nth + " in " + caseKey);
    }

    static int indexOf(String caseKey) {
        for (int i = 0; i < CASES.size(); i++) {
            if (CASES.get(i).key().equals(caseKey)) {
                return i;
            }
        }
        throw new AssertionError("no case " + caseKey);
    }

    /** The measured lines of one rendering as a map from {@code element|property} to value. */
    static Map<String, String> toMap(String measured) {
        Map<String, String> map = new LinkedHashMap<>();
        for (String line : measured.split("\n")) {
            String[] p = line.split("\t", -1);
            if (p.length == 3) {
                map.put(p[0] + "|" + p[1], p[2]);
            }
        }
        return map;
    }

    /** The forced-pseudo target: the button itself. */
    static String target(String id) {
        return "#" + id;
    }
}
