package dev.redspartanlabs.ashlar.showcase.cascade;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The rewrite that turns migrated Date Range Picker markup, wherever it sits in a page (on its own, in a Filter Bar's row), back into the markup the template rendered before the migration:
 * the Tailwind wrapper around the two Date Pickers. The class strings come from {@code date-range-picker-legacy.html} (read through {@link DateRangePickerBrowser#legacyMarkups()}, the one
 * source of truth for what "legacy" means), so nothing is written down twice.
 *
 * <p>Only the wrapper is rewritten: the Date Pickers inside it were already migrated when the wrapper was frozen, and stay as they are. The migrated markup says that the range has no error to
 * show with the {@code hidden} attribute on the error paragraph; the legacy markup said it with the {@code hidden} class, and the connector's icon was sized with {@code h-4 w-4}.
 *
 * <p>The legacy rendering also runs the script it ran: the page's tag for {@code date-range-picker.js} is replaced by the frozen original script, inline (the migrated script sets the
 * {@code hidden} attribute, which the legacy markup does not use), unless {@code keepScriptTag} is asked for.
 */
final class DateRangePickerLegacyMarkup {

    private static final String ROOT = "<fieldset class=\"ash-field ash-date-range-picker\"";
    private static final Pattern DIV = Pattern.compile("<div[\\s>]|</div>");
    private static final Pattern SCRIPT_TAG = Pattern.compile("<script type=\"module\" src=\"[^\"]*/date-range-picker\\.js[^\"]*\"></script>");

    private final Map<String, String> c = new HashMap<>();
    private final String legacyScript;

    DateRangePickerLegacyMarkup() throws IOException {
        Map<String, String> m = DateRangePickerBrowser.legacyMarkups();
        String plain = m.get("range");
        c.put("root", first(plain, "<fieldset class=\"([^\"]*)\""));
        c.put("legend", first(plain, "<legend class=\"([^\"]*)\""));
        c.put("required", first(m.get("rangerequired"), "<legend[^>]*>[^<]*<span class=\"([^\"]*)\" aria-hidden=\"true\"> \\*"));
        c.put("row", first(plain, "<div class=\"([^\"]*)\">\\s*<div class=\"[^\"]*\" data-date-range-start"));
        c.put("start", first(plain, "<div class=\"([^\"]*)\" data-date-range-start>"));
        c.put("end", first(plain, "<div class=\"([^\"]*)\" data-date-range-end>"));
        String connector = "<div class=\"([^\"]*)\" aria-hidden=\"true\">\\s*<span class=\"([^\"]*)\">&nbsp;</span>\\s*<div class=\"([^\"]*)\">\\s*<span class=\"([^\"]*)\">&nbsp;</span>\\s*<svg\\s+class=\"ash-icon ([^\"]*)\"";
        c.put("connector", first(plain, connector, 1));
        c.put("spacer", first(plain, connector, 2));
        c.put("connector-row", first(plain, connector, 3));
        c.put("measure", first(plain, connector, 4));
        c.put("icon", first(plain, connector, 5));
        c.put("help", first(m.get("rangehelp"), "<p id=\"[^\"]*-help\" class=\"([^\"]*)\""));
        c.put("error-hidden", first(plain, "data-date-range-error class=\"([^\"]*)\""));
        c.put("error-shown", first(m.get("rangeservererror"), "data-date-range-error class=\"([^\"]*)\""));
        this.legacyScript = DateRangePickerBrowser.legacyScript();
    }

    private static String first(String text, String regex) {
        return first(text, regex, 1);
    }

    private static String first(String text, String regex, int group) {
        Matcher m = Pattern.compile(regex).matcher(text);
        if (!m.find()) {
            throw new IllegalStateException("the legacy markup has no " + regex);
        }
        return m.group(group);
    }

    String classes(String role) {
        String found = c.get(role);
        if (found == null) {
            throw new IllegalStateException("no legacy classes for " + role);
        }
        return found;
    }

    /** Rewrites every migrated Date Range Picker wrapper in {@code html} to its legacy classes and legacy script. Everything else is untouched. */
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
            int end = html.indexOf("</fieldset>", at) + "</fieldset>".length();
            out.append(html, cursor, at).append(block(html.substring(at, end)));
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
        if (result.contains("ash-date-range-picker") || result.contains("class=\"ash-field__label ash-date-range")) {
            throw new IllegalStateException("a class value that carries a Date Range Picker class but is not a known part: " + result);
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
        throw new IllegalStateException("a Date Range Picker whose connector div is never closed");
    }

    private String block(String b) {
        b = once(b, ROOT, "<fieldset class=\"" + c.get("root") + "\"");
        // The legend (and only the legend: the Date Pickers inside carry the same asterisk class for their own labels).
        int legendStart = b.indexOf("<legend ");
        int legendEnd = b.indexOf("</legend>");
        String legend = b.substring(legendStart, legendEnd);
        legend = once(legend, "class=\"ash-field__label ash-date-range-picker__legend\"", "class=\"" + c.get("legend") + "\"");
        legend = legend.replace("class=\"ash-field__required\"", "class=\"" + c.get("required") + "\"");
        b = b.substring(0, legendStart) + legend + b.substring(legendEnd);
        b = once(b, "<div class=\"ash-date-range-picker__row\">", "<div class=\"" + c.get("row") + "\">");
        b = once(b, "class=\"ash-date-range-picker__cell\" data-date-range-start", "class=\"" + c.get("start") + "\" data-date-range-start");
        b = once(b, "class=\"ash-date-range-picker__cell\" data-date-range-end", "class=\"" + c.get("end") + "\" data-date-range-end");
        // The connector (and only the connector: the Date Pickers inside carry icons of the same size).
        int connectorStart = b.indexOf("<div class=\"ash-date-range-picker__connector\"");
        if (connectorStart < 0) {
            throw new IllegalStateException("a Date Range Picker without its connector");
        }
        int connectorEnd = endOfDiv(b, connectorStart);
        String connector = b.substring(connectorStart, connectorEnd);
        connector = once(connector, "class=\"ash-date-range-picker__connector\"", "class=\"" + c.get("connector") + "\"");
        connector = once(connector, "class=\"ash-date-range-picker__connector-spacer\"", "class=\"" + c.get("spacer") + "\"");
        connector = once(connector, "class=\"ash-date-range-picker__connector-row\"", "class=\"" + c.get("connector-row") + "\"");
        connector = once(connector, "class=\"ash-date-range-picker__connector-measure\"", "class=\"" + c.get("measure") + "\"");
        connector = once(connector, "class=\"ash-icon ash-icon--sm\"", "class=\"ash-icon " + c.get("icon") + "\"");
        b = b.substring(0, connectorStart) + connector + b.substring(connectorEnd);
        if (b.contains("class=\"ash-field__help\"")) {
            b = once(b, "class=\"ash-field__help\"", "class=\"" + c.get("help") + "\"");
        }
        Matcher error = Pattern.compile("data-date-range-error class=\"ash-field__error\"([ \t\n]*hidden)? role=\"alert\"").matcher(b);
        if (!error.find()) {
            throw new IllegalStateException("a Date Range Picker without its error paragraph");
        }
        b = b.substring(0, error.start()) + "data-date-range-error class=\"" + c.get(error.group(1) != null ? "error-hidden" : "error-shown") + "\" role=\"alert\"" + b.substring(error.end());
        return b;
    }

    private static String once(String text, String find, String replace) {
        int first = text.indexOf(find);
        if (first < 0 || text.indexOf(find, first + 1) >= 0) {
            throw new IllegalStateException("a Date Range Picker must carry exactly one: " + find);
        }
        return text.replace(find, replace);
    }
}
