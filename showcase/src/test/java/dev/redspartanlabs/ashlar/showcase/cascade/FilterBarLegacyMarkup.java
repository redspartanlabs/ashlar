package dev.redspartanlabs.ashlar.showcase.cascade;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Writes the migrated Filter Bar's three classes back to the Tailwind classes the template had before the migration, and changes nothing else. Each part is found where it stands in the wrapper
 * (the legend directly in the fieldset, the row directly after the legend), so a control's own {@code ash-sr-only} inside a bar is left alone. Markup that does not have exactly the expected
 * shape is refused rather than passed through.
 */
final class FilterBarLegacyMarkup {

    private static final Pattern WRAPPER = Pattern.compile(
            "<fieldset class=\"ash-filter-bar\">(\\s*)<legend class=\"ash-sr-only\">([^<]*)</legend>(\\s*)<div class=\"ash-filter-bar__row\">");

    static final String ROW_CLASSES = "flex flex-wrap items-end gap-3 [&>*]:mb-0 [&>*:not(button)]:w-full sm:[&>*:not(button)]:w-48";

    String rewrite(String migrated) {
        Matcher m = WRAPPER.matcher(migrated);
        String out = m.replaceAll(r -> Matcher.quoteReplacement("<fieldset class=\"min-w-0 border-0 p-0\">" + r.group(1) + "<legend class=\"sr-only\">" + r.group(2) + "</legend>" + r.group(3)
                + "<div class=\"" + ROW_CLASSES + "\">"));
        if (out.equals(migrated) || out.contains("ash-filter-bar")) {
            throw new IllegalStateException("not the migrated Filter Bar's wrapper: " + migrated);
        }
        return out;
    }
}
