package dev.redspartanlabs.ashlar.showcase.cascade;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The rewrite that turns migrated Toast and Toast Region markup, wherever it sits in a page, back into the markup the templates rendered before the migration. The class strings come from
 * {@code /parity/toast/toast-legacy.html} (read by {@link ToastBrowser#legacyClasses()}, the one source of truth for what "legacy" means).
 *
 * <p>A toast container carries {@code ash-toast ash-toast--<variant>}; the legacy container was one shared Tailwind string plus the variant's accent, so the rewrite writes the
 * variant's legacy container and remembers the variant, because the toast's own icon (the next {@code ash-toast__icon}) was given {@code mt-0.5 h-5 w-5} and the variant's text colors.
 * The icon's own classes are left to {@link IconLegacyMarkup}, which writes {@code ash-icon <classes>} back as {@code inline-block shrink-0 <classes>} exactly as the legacy Icon did,
 * and which writes the close button's {@code ash-icon ash-icon--sm} back as {@code h-4 w-4}. A migrated title or message that carries the {@code hidden} attribute gets Tailwind's
 * {@code hidden} class in front of its classes (and loses the attribute); one that does not gets the empty visibility the legacy template wrote. The severity label and the two
 * announcers get {@code sr-only}. Markup that carries no Toast class comes back unchanged; a Toast class on anything else, or a toast that is not whole, fails loudly.
 *
 * <p>The legacy rendering also runs the script it ran: when the page carries the module script tag for {@code toast.js}, the tag is replaced by the frozen original script, inline
 * (the migrated script sets the {@code hidden} attribute on a title or message, which the legacy markup does not use).
 */
final class ToastLegacyMarkup {

    private static final Pattern CONTAINER = Pattern.compile("class=\"ash-toast ash-toast--([a-z]+)\"");
    private static final Pattern ICON = Pattern.compile("class=\"ash-icon ash-toast__icon\"");
    private static final Pattern CONTENT = Pattern.compile("class=\"ash-toast__content\"");
    private static final Pattern LABEL = Pattern.compile("class=\"ash-sr-only\" data-toast-label");
    private static final Pattern ANNOUNCER = Pattern.compile("(data-toast-announcer=\"[a-z]+\") class=\"ash-sr-only\"");
    private static final Pattern TITLE = Pattern.compile("(data-toast-title) class=\"ash-toast__title\"( hidden)?");
    private static final Pattern MESSAGE = Pattern.compile("(data-toast-message) class=\"ash-toast__message\"( hidden)?");
    private static final Pattern ACTIONS = Pattern.compile("class=\"ash-toast__actions\"");
    private static final Pattern CLOSE = Pattern.compile("class=\"ash-toast__close\"");
    private static final Pattern REGION = Pattern.compile("class=\"ash-toast-region\"");
    private static final Pattern SCRIPT_TAG = Pattern.compile("<script type=\"module\" src=\"[^\"]*/toast\\.js[^\"]*\"></script>");
    private static final Pattern ANY_OWN_CLASS = Pattern.compile("ash-toast");

    /** Everything that is rewritten, in the order it can appear: one alternation, so the variant of the container in front of an icon is known when the icon is reached. */
    private static final Pattern PART = Pattern.compile(String.join("|", CONTAINER.pattern(), ICON.pattern(), CONTENT.pattern(), LABEL.pattern(), ANNOUNCER.pattern(), TITLE.pattern(),
            MESSAGE.pattern(), ACTIONS.pattern(), CLOSE.pattern(), REGION.pattern()));

    private final Map<String, String> classes;
    private final String legacyScript;

    ToastLegacyMarkup() throws IOException {
        this.classes = ToastBrowser.legacyClasses();
        try (InputStream in = ToastLegacyMarkup.class.getResourceAsStream("/parity/toast/toast-legacy.js")) {
            if (in == null) {
                throw new IOException("missing /parity/toast/toast-legacy.js");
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

    /** The frozen legacy script (provenance header included), as it is inlined into a legacy page. */
    String legacyScript() {
        return legacyScript;
    }

    /** Rewrites every migrated Toast and Toast Region in {@code html} to its legacy classes. The icons are left to {@link IconLegacyMarkup}. Everything else is untouched. */
    String rewrite(String html) {
        if (!ANY_OWN_CLASS.matcher(html).find()) {
            return html;
        }
        Matcher m = PART.matcher(html);
        StringBuilder out = new StringBuilder();
        int cursor = 0;
        String variant = null;
        while (m.find()) {
            out.append(html, cursor, m.start());
            String part = m.group();
            if (CONTAINER.matcher(part).matches()) {
                variant = CONTAINER.matcher(part).replaceFirst("$1");
                out.append("class=\"").append(classes("container-" + variant)).append('"');
            } else if (ICON.matcher(part).matches()) {
                if (variant == null) {
                    throw new IllegalStateException("a toast icon outside a toast: " + html);
                }
                out.append("class=\"ash-icon ").append(classes("icon-" + variant)).append('"');
            } else if (CONTENT.matcher(part).matches()) {
                out.append("class=\"").append(classes("content")).append('"');
            } else if (LABEL.matcher(part).matches()) {
                out.append("class=\"").append(classes("label")).append("\" data-toast-label");
            } else if (ANNOUNCER.matcher(part).matches()) {
                out.append(ANNOUNCER.matcher(part).replaceFirst("$1")).append(" class=\"").append(classes("announcer")).append('"');
            } else if (TITLE.matcher(part).matches()) {
                out.append("data-toast-title class=\"").append(part.endsWith(" hidden") ? classes("hidden") : "").append(' ').append(classes("title")).append('"');
            } else if (MESSAGE.matcher(part).matches()) {
                out.append("data-toast-message class=\"").append(part.endsWith(" hidden") ? classes("hidden") : "").append(' ').append(classes("message")).append('"');
            } else if (ACTIONS.matcher(part).matches()) {
                out.append("class=\"").append(classes("actions")).append('"');
            } else if (CLOSE.matcher(part).matches()) {
                out.append("class=\"").append(classes("close")).append('"');
            } else if (REGION.matcher(part).matches()) {
                out.append("class=\"").append(classes("region")).append('"');
            } else {
                throw new IllegalStateException("unhandled part " + part);
            }
            cursor = m.end();
        }
        String rewritten = out.append(html.substring(cursor)).toString();
        rewritten = SCRIPT_TAG.matcher(rewritten).replaceAll(Matcher.quoteReplacement("<script type=\"module\">" + legacyScript + "</script>"));
        if (ANY_OWN_CLASS.matcher(rewritten).find()) {
            throw new IllegalStateException("a class value that carries a Toast class but is not a known part, or a toast that is not whole: " + rewritten);
        }
        return rewritten;
    }

    /** Like {@link #rewrite} and also writes the close button's migrated icon size back as the {@code h-4 w-4} the template passed, for pages that do not go through {@link IconLegacyMarkup}. */
    String rewriteKeepingIconClasses(String html) {
        return rewrite(html).replace("class=\"ash-icon ash-icon--sm\"", "class=\"ash-icon " + classes("close-icon") + "\"");
    }
}
