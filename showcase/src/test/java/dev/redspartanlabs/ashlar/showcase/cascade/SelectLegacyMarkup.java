package dev.redspartanlabs.ashlar.showcase.cascade;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The rewrite that turns migrated Select markup, wherever it sits in a page (the Select page's own, the navbar's skin Select), back into the markup the template rendered before the migration.
 * The class strings come from {@code select-legacy.html} (read through {@link SelectBrowser#legacyMarkups()}, the one source of truth for what "legacy" means), so nothing is written down twice.
 *
 * <p>The migrated markup says what is shown with attributes: the {@code hidden} attribute on the clear button (the legacy markup said it with the {@code hidden} class, or with {@code flex}
 * when shown), {@code data-state="placeholder"} on the value (the legacy markup said it with {@code text-slate-400 dark:text-slate-500} classes), the {@code hidden} attribute on the menu and the
 * error paragraph (the {@code hidden} class), and the trigger gets the {@code data-select-error-classes} attribute the legacy script read. The icons are left to {@link IconLegacyMarkup}, which
 * writes the migrated {@code ash-icon ash-icon--sm} back exactly as it writes the {@code ash-icon h-4 w-4} the template passed before. Only the markup of a Select, found by its root, is
 * rewritten: the Text Entry family's own {@code ash-field} classes elsewhere on a page are not touched. A Select with a class that is not a known part fails loudly.
 *
 * <p>The legacy rendering also runs the script it ran: the page's tag for {@code select.js} is replaced by the frozen original script, inline (the migrated script writes the {@code hidden}
 * attribute and {@code data-state}, which the legacy markup does not use), unless {@code keepScriptTag} is asked for.
 */
final class SelectLegacyMarkup {

    private static final String ROOT = "<div class=\"ash-field ash-select\"";
    private static final Pattern DIV = Pattern.compile("<div[\\s>]|</div>");
    private static final Pattern SCRIPT_TAG = Pattern.compile("<script type=\"module\" src=\"[^\"]*/select\\.js[^\"]*\"></script>");

    private final Map<String, String> c = new HashMap<>();
    private final String legacyScript;

    SelectLegacyMarkup() throws IOException {
        Map<String, String> m = SelectBrowser.legacyMarkups();
        c.put("root", first(m.get("basic"), "<div class=\"([^\"]*)\" data-select "));
        c.put("label", first(m.get("basic"), "<label id=\"[^\"]*\" for=\"[^\"]*\" class=\"([^\"]*)\""));
        c.put("required", first(m.get("required"), "<span class=\"([^\"]*)\" aria-hidden=\"true\"> \\*"));
        c.put("box", first(m.get("basic"), "<div class=\"([^\"]*)\">\\s*<button"));
        c.put("error-classes", first(m.get("basic"), "data-select-error-classes=\"([^\"]*)\""));
        c.put("trigger", first(m.get("basic"), "data-select-error-classes=\"[^\"]*\"\\s+class=\"([^\"]*)\""));
        c.put("error-classes-clearable", first(m.get("clearable"), "data-select-error-classes=\"([^\"]*)\""));
        c.put("trigger-clearable", first(m.get("clearable"), "data-select-error-classes=\"[^\"]*\"\\s+class=\"([^\"]*)\""));
        c.put("value-placeholder", first(m.get("basic"), "data-select-value class=\"([^\"]*)\""));
        c.put("value-chosen", first(m.get("selected"), "data-select-value class=\"([^\"]*)\""));
        c.put("chevron", first(m.get("basic"), "data-select-chevron class=\"([^\"]*)\""));
        c.put("clear-hidden", first(m.get("clearable"), "aria-label=\"Clear selection\"\\s+class=\"([^\"]*)\""));
        c.put("clear-shown", first(m.get("clearableselected"), "aria-label=\"Clear selection\"\\s+class=\"([^\"]*)\""));
        c.put("menu", first(m.get("basic"), "aria-labelledby=\"[^\"]*\"\\s+class=\"([^\"]*)\""));
        c.put("option", first(m.get("basic"), "data-active=\"(?:true|false)\"\\s+class=\"([^\"]*)\""));
        c.put("check", first(m.get("basic"), "<span class=\"(hidden shrink-0[^\"]*)\">"));
        c.put("error", first(m.get("basic"), "data-select-error class=\"([^\"]*)\""));
        String script = SelectBrowser.resource("/parity/select/select-legacy.js");
        this.legacyScript = script;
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

    /** Rewrites every migrated Select in {@code html} to its legacy classes and legacy script. Everything else is untouched. */
    String rewrite(String html) {
        return rewrite(html, false);
    }

    String rewrite(String html, boolean keepScriptTag) {
        if (!html.contains(ROOT)) {
            return html;
        }
        StringBuilder out = new StringBuilder();
        int cursor = 0;
        int at;
        while ((at = html.indexOf(ROOT, cursor)) >= 0) {
            int end = endOfDiv(html, at);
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
        if (result.contains("ash-select")) {
            throw new IllegalStateException("a class value that carries a Select class but is not a known part: " + result);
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
        throw new IllegalStateException("a Select whose root div is never closed");
    }

    private String block(String b) {
        boolean clearable = b.contains("ash-select__trigger--clearable");
        b = once(b, "class=\"ash-field ash-select\"", "class=\"" + c.get("root") + "\"");
        b = once(b, "class=\"ash-field__label\"", "class=\"" + c.get("label") + "\"");
        b = b.replace("class=\"ash-field__required\"", "class=\"" + c.get("required") + "\"");
        b = once(b, "class=\"ash-field__box\"", "class=\"" + c.get("box") + "\"");
        b = once(b, "class=\"ash-field__control ash-select__trigger" + (clearable ? " ash-select__trigger--clearable" : "") + "\"",
                "data-select-error-classes=\"" + c.get(clearable ? "error-classes-clearable" : "error-classes") + "\"\n                class=\"" + c.get(clearable ? "trigger-clearable" : "trigger") + "\"");
        Matcher value = Pattern.compile("data-select-value data-state=\"(placeholder|chosen)\" class=\"ash-select__value\"").matcher(b);
        if (!value.find()) {
            throw new IllegalStateException("a Select without its value");
        }
        b = b.substring(0, value.start()) + "data-select-value class=\"" + c.get("value-" + value.group(1)) + "\"" + b.substring(value.end());
        b = once(b, "data-select-chevron data-state=\"closed\" class=\"ash-select__chevron\"", "data-select-chevron class=\"" + c.get("chevron") + "\"");
        Matcher clear = Pattern.compile("(\\s+)hidden(\\s+)class=\"ash-select__clear\"|class=\"ash-select__clear\"").matcher(b);
        if (clear.find()) {
            b = b.substring(0, clear.start()) + (clear.group(1) == null ? "class=\"" + c.get("clear-shown") + "\"" : clear.group(1) + "class=\"" + c.get("clear-hidden") + "\"") + b.substring(clear.end());
        }
        b = b.replace("class=\"ash-sr-only\"", "class=\"sr-only\"");
        b = once(b, "class=\"ash-listbox\"\n                hidden\n                data-state=\"closed\"", "class=\"" + c.get("menu") + "\"");
        b = b.replace("class=\"ash-listbox__option\"", "class=\"" + c.get("option") + "\"");
        b = b.replace("class=\"ash-listbox__label\"", "class=\"truncate\"");
        b = b.replace("class=\"ash-listbox__check\"", "class=\"" + c.get("check") + "\"");
        b = once(b, "class=\"ash-field__error\" hidden role=\"alert\"", "class=\"" + c.get("error") + "\" role=\"alert\"");
        return b;
    }

    private static String once(String text, String find, String replace) {
        int first = text.indexOf(find);
        if (first < 0 || text.indexOf(find, first + 1) >= 0) {
            throw new IllegalStateException("a Select must carry exactly one: " + find);
        }
        return text.replace(find, replace);
    }
}
