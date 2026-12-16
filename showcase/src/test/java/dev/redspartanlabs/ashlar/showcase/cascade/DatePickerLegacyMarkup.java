package dev.redspartanlabs.ashlar.showcase.cascade;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The rewrite that turns migrated Date Picker markup, wherever it sits in a page (on its own, in a Date Range Picker, in the Filter Bar), back into the markup the template rendered before the
 * migration. The class strings come from {@code date-picker-legacy.html} (read through {@link DatePickerBrowser#legacyMarkups()}, the one source of truth for what "legacy" means), so nothing
 * is written down twice.
 *
 * <p>The migrated markup says what is shown with attributes: the {@code hidden} attribute on the clear button, the calendar and the error paragraph (the legacy markup said it with the
 * {@code hidden} class, or with {@code flex} on a shown clear button), {@code data-state="placeholder"} on the value (the legacy markup said it with {@code text-slate-400 dark:text-slate-500}),
 * {@code data-view="day"} on the grid (nothing before), and the trigger gets the {@code data-date-picker-error-classes} attribute the legacy script read. The icons' own size classes are
 * written back as the template passed them; {@link IconLegacyMarkup} then does for them what it does for every icon. Only the markup of a Date Picker, found by its root, is rewritten, and one
 * with a class that is not a known part fails loudly.
 *
 * <p>The legacy rendering also runs the script it ran: the page's tag for {@code date-picker.js} is replaced by the frozen original script, inline (the migrated script writes attributes the
 * legacy markup does not use), unless {@code keepScriptTag} is asked for.
 */
final class DatePickerLegacyMarkup {

    private static final String ROOT = "class=\"ash-field ash-date-picker\"";
    private static final Pattern DIV = Pattern.compile("<div[\\s>]|</div>");
    private static final Pattern SCRIPT_TAG = Pattern.compile("<script type=\"module\" src=\"[^\"]*/date-picker\\.js[^\"]*\"></script>");

    private final Map<String, String> c = new HashMap<>();
    private final String legacyScript;

    DatePickerLegacyMarkup() throws IOException {
        Map<String, String> m = DatePickerBrowser.legacyMarkups();
        c.put("root", first(m.get("basic"), "class=\"([^\"]*)\"\\s+data-date-picker\\s"));
        c.put("label", first(m.get("basic"), "<label for=\"[^\"]*\" class=\"([^\"]*)\""));
        c.put("required", first(m.get("required"), "<span class=\"([^\"]*)\" aria-hidden=\"true\"> \\*"));
        c.put("box", first(m.get("basic"), "<div class=\"([^\"]*)\">\\s*<button"));
        c.put("error-classes", first(m.get("basic"), "data-date-picker-error-classes=\"([^\"]*)\""));
        c.put("trigger", first(m.get("basic"), "data-date-picker-error-classes=\"[^\"]*\"\\s+class=\"([^\"]*)\""));
        c.put("value-placeholder", first(m.get("basic"), "data-date-picker-value class=\"([^\"]*)\""));
        c.put("value-chosen", first(m.get("selected"), "data-date-picker-value class=\"([^\"]*)\""));
        c.put("calendar-icon", first(m.get("basic"), "class=\"ash-icon (h-4 w-4 shrink-0 [^\"]*)\""));
        c.put("clear-hidden", first(m.get("basic"), "aria-label=\"Clear date\"\\s+class=\"([^\"]*)\""));
        c.put("clear-shown", first(m.get("selected"), "aria-label=\"Clear date\"\\s+class=\"([^\"]*)\""));
        c.put("panel", first(m.get("basic"), "aria-label=\"Choose date\"\\s+class=\"([^\"]*)\""));
        c.put("header", first(m.get("basic"), "<div class=\"([^\"]*)\">\\s*<button\\s+type=\"button\"\\s+data-date-picker-prev"));
        c.put("nav", first(m.get("basic"), "aria-label=\"Previous month\"\\s+class=\"([^\"]*)\""));
        c.put("title", first(m.get("basic"), "data-date-picker-title\\s+aria-live=\"polite\"\\s+class=\"([^\"]*)\""));
        c.put("weekdays", first(m.get("basic"), "data-date-picker-weekdays class=\"([^\"]*)\""));
        c.put("days", first(m.get("basic"), "data-date-picker-days class=\"([^\"]*)\""));
        c.put("today", first(m.get("basic"), "data-date-picker-today\\s+class=\"([^\"]*)\""));
        c.put("error", first(m.get("basic"), "data-date-picker-error class=\"([^\"]*)\""));
        this.legacyScript = DatePickerBrowser.legacyScript();
    }

    private static String first(String text, String regex) {
        Matcher m = Pattern.compile(regex).matcher(text);
        if (!m.find()) {
            throw new IllegalStateException("the legacy markup has no " + regex);
        }
        return m.group(1);
    }

    String classes(String role) {
        String found = c.get(role);
        if (found == null) {
            throw new IllegalStateException("no legacy classes for " + role);
        }
        return found;
    }

    /** Rewrites every migrated Date Picker in {@code html} to its legacy classes and legacy script. Everything else is untouched. */
    String rewrite(String html) {
        return rewrite(html, false);
    }

    String rewrite(String html, boolean keepScriptTag) {
        if (!html.contains(ROOT)) {
            return html;
        }
        // A template checked out with CRLF renders CRLF; the HTML parser reads either as LF, and the patterns below are written for LF.
        html = html.replace("\r\n", "\n");
        StringBuilder out = new StringBuilder();
        int cursor = 0;
        int at;
        while ((at = html.indexOf(ROOT, cursor)) >= 0) {
            int start = html.lastIndexOf("<div", at);
            int end = endOfDiv(html, start);
            out.append(html, cursor, start).append(block(html.substring(start, end)));
            cursor = end;
        }
        out.append(html.substring(cursor));
        String result = out.toString();
        if (!keepScriptTag) {
            Matcher tags = SCRIPT_TAG.matcher(result);
            StringBuilder written = new StringBuilder();
            int last = 0;
            boolean first = true;
            while (tags.find()) {
                written.append(result, last, tags.start());
                if (first) {
                    written.append("<script type=\"module\">").append(legacyScript).append("</script>");
                    first = false;
                }
                last = tags.end();
            }
            result = written.append(result.substring(last)).toString();
        }
        if (result.contains("ash-date-picker__") || result.contains(ROOT)) {
            throw new IllegalStateException("a class value that carries a Date Picker class but is not a known part: " + result);
        }
        return result;
    }

    /** The end (exclusive) of the div that starts at {@code start}: where the div tags balance. */
    private static int endOfDiv(String html, int start) {
        Matcher m = DIV.matcher(html);
        int depth = 0;
        int from = start;
        while (m.find(from)) {
            depth += m.group().startsWith("</") ? -1 : 1;
            from = m.end();
            if (depth == 0) {
                return m.end();
            }
        }
        throw new IllegalStateException("a Date Picker whose root div is never closed");
    }

    private String block(String b) {
        b = once(b, ROOT, "class=\"" + c.get("root") + "\"");
        b = once(b, "class=\"ash-field__label\"", "class=\"" + c.get("label") + "\"");
        b = b.replace("class=\"ash-field__required\"", "class=\"" + c.get("required") + "\"");
        b = once(b, "class=\"ash-field__box\"", "class=\"" + c.get("box") + "\"");
        b = once(b, "class=\"ash-field__control ash-date-picker__trigger\"",
                "data-date-picker-error-classes=\"" + c.get("error-classes") + "\"\n                class=\"" + c.get("trigger") + "\"");
        Matcher value = Pattern.compile("data-date-picker-value data-state=\"(placeholder|chosen)\" class=\"ash-date-picker__value\"").matcher(b);
        if (!value.find()) {
            throw new IllegalStateException("a Date Picker without its value");
        }
        b = b.substring(0, value.start()) + "data-date-picker-value class=\"" + c.get("value-" + value.group(1)) + "\"" + b.substring(value.end());
        b = once(b, "class=\"ash-icon ash-icon--sm ash-date-picker__icon\"", "class=\"ash-icon " + c.get("calendar-icon") + "\"");
        b = b.replace("class=\"ash-icon ash-icon--sm\"", "class=\"ash-icon h-4 w-4\"");
        // The template's hidden="..." sits on a line of its own, which is left empty when the button is shown.
        Matcher clear = Pattern.compile("(aria-label=\"Clear date\"\n)[ \t]*(hidden)?\n([ \t]*)class=\"ash-date-picker__clear\"").matcher(b);
        if (!clear.find()) {
            throw new IllegalStateException("a Date Picker without its clear button");
        }
        String classes = c.get(clear.group(2) != null ? "clear-hidden" : "clear-shown");
        b = b.substring(0, clear.start()) + clear.group(1) + clear.group(3) + "class=\"" + classes + "\"" + b.substring(clear.end());
        b = once(b, "class=\"ash-sr-only\"\n                tabindex=\"-1\"", "class=\"sr-only\"\n                tabindex=\"-1\"");
        b = once(b, "\n                hidden\n                class=\"ash-date-picker__panel\"", "\n                class=\"" + c.get("panel") + "\"");
        b = once(b, "class=\"ash-date-picker__header\"", "class=\"" + c.get("header") + "\"");
        b = b.replace("class=\"ash-date-picker__nav\"", "class=\"" + c.get("nav") + "\"");
        b = once(b, "class=\"ash-date-picker__title\"", "class=\"" + c.get("title") + "\"");
        b = once(b, "class=\"ash-date-picker__weekdays\"", "class=\"" + c.get("weekdays") + "\"");
        b = once(b, "data-date-picker-days data-view=\"day\" class=\"ash-date-picker__days\"", "data-date-picker-days class=\"" + c.get("days") + "\"");
        b = once(b, "class=\"ash-date-picker__today\"", "class=\"" + c.get("today") + "\"");
        b = once(b, "<p class=\"ash-sr-only\" data-date-picker-status", "<p class=\"sr-only\" data-date-picker-status");
        b = once(b, "class=\"ash-field__error\" hidden role=\"alert\"", "class=\"" + c.get("error") + "\" role=\"alert\"");
        return b;
    }

    private static String once(String text, String find, String replace) {
        int first = text.indexOf(find);
        if (first < 0 || text.indexOf(find, first + 1) >= 0) {
            throw new IllegalStateException("a Date Picker must carry exactly one: " + find);
        }
        return text.replace(find, replace);
    }
}
