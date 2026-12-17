package dev.redspartanlabs.ashlar.showcase.cascade;

import dev.redspartanlabs.ashlar.radio.RadioOption;
import dev.redspartanlabs.ashlar.select.SelectOption;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * What the Filter Bar suites share: the two renderings of the Filter Bar's wrapper, and the controls put inside it.
 *
 * <p>The Filter Bar only arranges what it is given, so only its wrapper is frozen ({@code filter-bar-legacy.html}: what the template emitted at commit 558271c around a label and a content
 * placeholder, shown with Ashlar's stylesheet and the Filter Bar oracle). The controls are rendered from their CURRENT templates, and the very same string goes into both renderings: nothing of a
 * child is copied or verified again here. The real rendering is the real template on the application stylesheet.
 */
final class FilterBarBrowser {

    static final String LABEL_TOKEN = "zzlabel";
    static final String CONTENT_TOKEN = "zzcontent";

    private static final TemplateEngine ENGINE = TemplateEngine.createPrecompiled(ContentType.Html);

    private FilterBarBrowser() {
    }

    /** The real template with these parameters, LF line endings. */
    static String render(Map<String, Object> params) {
        StringOutput out = new StringOutput();
        ENGINE.render("ashlar/utilities/filter-bar.jte", params, out);
        return out.toString().replace("\r\n", "\n");
    }

    static String realTemplate(String label, String content) {
        return render(OverlayBrowser.o("label", label, "content", OverlayBrowser.raw(content))).strip();
    }

    /** The frozen wrapper (LF line endings). */
    static String legacyFixture() throws IOException {
        return SelectBrowser.resource("/parity/filter-bar/filter-bar-legacy.html");
    }

    /** The markup of a bar. {@code label} must be plain text (the frozen wrapper does not escape). */
    static String markup(boolean legacyRendering, String label, String content) throws IOException {
        return legacyRendering ? legacyFixture().strip().replace(LABEL_TOKEN, label).replace(CONTENT_TOKEN, content) : realTemplate(label, content);
    }

    static List<String> sheets(boolean legacyRendering) {
        return legacyRendering ? List.of(ParityFrames.ASHLAR, ParityFrames.generated("filter-bar-oracle.css")) : List.of(ParityFrames.APP);
    }

    // ---------------------------------------------------------------- the controls (current templates, the same for both renderings)

    private static final List<SelectOption> STATUSES = List.of(SelectOption.of("active", "Active"), SelectOption.of("suspended", "Suspended"));

    private static String component(String template, Object... params) {
        return OverlayBrowser.renderComponent(template, OverlayBrowser.o(params)).replace("\r\n", "\n").strip();
    }

    static String search(String name, Object... extra) {
        return component("search-input.jte", with(extra, "name", name, "label", "Search accounts", "placeholder", "Name or ID"));
    }

    static String select(String name, String label) {
        return component("select.jte", "name", name, "label", label, "options", STATUSES, "placeholder", "Any");
    }

    static String date(String name, String label) {
        return component("date-picker.jte", "name", name, "label", label, "placeholder", "Any date");
    }

    static String dateRange(String id) {
        return component("date-range-picker.jte", "startName", id + "from", "endName", id + "to", "label", "Period", "id", id);
    }

    static String button(String text, String type, String buttonType, boolean fullWidth) {
        return component("button.jte", "text", text, "type", type, "buttonType", buttonType, "fullWidth", fullWidth);
    }

    static String apply() {
        return button("Apply", "Primary", "submit", false);
    }

    static String clear() {
        return button("Clear", "Ghost", "reset", false);
    }

    static String text(String name, Object... extra) {
        return component("text-input.jte", with(extra, "name", name, "label", "Owner"));
    }

    static String number(String name) {
        return component("number-input.jte", "name", name, "label", "Minimum seats");
    }

    static String textarea(String name) {
        return component("textarea.jte", "name", name, "label", "Notes", "rows", 2);
    }

    static String fileUpload(String name) {
        return component("file-upload.jte", "name", name, "label", "Import");
    }

    static String formField(String id) {
        return component("form-field.jte", "fieldId", id, "label", "Reference", "control", OverlayBrowser.raw("<input id=\"" + id + "\" type=\"text\" style=\"width:100%\">"));
    }

    static String checkbox(String name) {
        return component("checkbox.jte", "name", name, "label", "Archived");
    }

    static String toggle(String name) {
        return component("toggle.jte", "name", name, "label", "Mine only");
    }

    static String radios(String name) {
        return component("radio-group.jte", "name", name, "label", "Kind", "options", List.of(RadioOption.of("a", "Person"), RadioOption.of("b", "Team")));
    }

    static String combobox(String name) {
        return component("combobox.jte", "name", name, "label", "Region", "options", STATUSES);
    }

    static String dropdown() {
        return component("dropdown-menu.jte", "label", "More", "items", OverlayBrowser.raw("<button role=\"menuitem\" type=\"button\">Export</button>"));
    }

    /** An anchor styled as a button, which the Filter Bar sizes like a field (finding FB-L02). */
    static String anchorButton() {
        return "<a href=\"#\" class=\"ash-btn ash-btn--ghost ash-btn--md\">Reset view</a>";
    }

    private static Object[] with(Object[] extra, Object... base) {
        Object[] all = new Object[base.length + extra.length];
        System.arraycopy(base, 0, all, 0, base.length);
        System.arraycopy(extra, 0, all, base.length, extra.length);
        return all;
    }
}
