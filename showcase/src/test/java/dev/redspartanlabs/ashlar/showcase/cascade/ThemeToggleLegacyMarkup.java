package dev.redspartanlabs.ashlar.showcase.cascade;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The rewrite that turns migrated Theme Toggle markup, wherever it sits in a page, back into the markup the template rendered before the migration. The class strings come from
 * {@code /parity/theme-toggle/theme-toggle-legacy.html} (read by {@link ThemeToggleBrowser#legacyClasses()}, the one source of truth for what "legacy" means).
 *
 * <p>The migrated markup says which icon is shown with the {@code hidden} attribute on the icon's wrapper. The legacy markup said it with Tailwind's {@code hidden} class, which the
 * legacy script toggled on both wrappers, so a wrapper that carries the attribute gets the class and a wrapper that does not gets no class at all (the light wrapper never had one
 * while shown). The button gets its legacy utilities and the label loses the class it did not have. The two icons are left to {@link IconLegacyMarkup}, which writes the migrated
 * {@code ash-icon ash-icon--sm} back exactly as it writes the {@code ash-icon h-4 w-4} the template passed before. Markup that carries no Theme Toggle class comes back unchanged; a
 * Theme Toggle class on anything else, or a toggle that is not whole, fails loudly.
 *
 * <p>The legacy rendering also runs the script it ran: when the page carries the module script tag for {@code theme.js}, the tag is replaced by the frozen original script, inline
 * (the migrated script sets the {@code hidden} attribute, which the legacy markup does not use).
 */
final class ThemeToggleLegacyMarkup {

    private static final Pattern BUTTON = Pattern.compile("class=\"ash-theme-toggle\"");
    private static final Pattern WRAPPER = Pattern.compile("(data-theme-toggle-icon-(?:light|dark)) class=\"ash-theme-toggle__icon\"( hidden)?");
    private static final Pattern LABEL = Pattern.compile("(data-theme-toggle-label) class=\"ash-theme-toggle__label\"");
    private static final Pattern SCRIPT_TAG = Pattern.compile("<script type=\"module\" src=\"[^\"]*/theme\\.js[^\"]*\"></script>");
    private static final Pattern ANY_OWN_CLASS = Pattern.compile("ash-theme-toggle");

    private final Map<String, String> classes;
    private final String legacyScript;

    ThemeToggleLegacyMarkup() throws IOException {
        this.classes = ThemeToggleBrowser.legacyClasses();
        try (InputStream in = ThemeToggleLegacyMarkup.class.getResourceAsStream("/parity/theme-toggle/theme-toggle-legacy.js")) {
            if (in == null) {
                throw new IOException("missing /parity/theme-toggle/theme-toggle-legacy.js");
            }
            this.legacyScript = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    String classes(String role) {
        String found = classes.get(role);
        if (found == null) {
            throw new IllegalStateException("no legacy classes for " + role);
        }
        return found;
    }

    /** Rewrites every migrated Theme Toggle in {@code html} to its legacy classes and icon visibility. Everything else is untouched. */
    String rewrite(String html) {
        if (!ANY_OWN_CLASS.matcher(html).find()) {
            return html;
        }
        String out = BUTTON.matcher(html).replaceAll(Matcher.quoteReplacement("class=\"" + classes("button") + "\""));
        Matcher wrappers = WRAPPER.matcher(out);
        StringBuilder written = new StringBuilder();
        int cursor = 0;
        while (wrappers.find()) {
            written.append(out, cursor, wrappers.start()).append(wrappers.group(1))
                    .append(wrappers.group(2) == null ? "" : " class=\"" + classes("icon-hidden") + "\"");
            cursor = wrappers.end();
        }
        out = written.append(out.substring(cursor)).toString();
        out = LABEL.matcher(out).replaceAll("$1");
        out = SCRIPT_TAG.matcher(out).replaceAll(Matcher.quoteReplacement("<script type=\"module\">" + legacyScript + "</script>"));
        if (ANY_OWN_CLASS.matcher(out).find()) {
            throw new IllegalStateException("a class value that carries a Theme Toggle class but is not a known part, or a toggle that is not whole: " + out);
        }
        return out;
    }
}
