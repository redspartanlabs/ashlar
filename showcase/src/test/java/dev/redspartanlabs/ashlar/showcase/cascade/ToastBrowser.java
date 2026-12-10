package dev.redspartanlabs.ashlar.showcase.cascade;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What the Toast suites share: the migrated markup (the real {@code toast.jte} and {@code toast-region.jte}, their script tags removed so a page decides which script runs), the
 * markup the templates rendered before the migration ({@link ToastLegacyMarkup}, read from {@code /parity/toast/toast-legacy.html}, the one source of truth for what "legacy" means),
 * the states every parity suite measures, and the in-page measurement.
 */
final class ToastBrowser {

    private ToastBrowser() {
    }

    static final List<String> VARIANTS = List.of("success", "info", "warning", "danger", "neutral");

    static final List<String> ROLES;

    static {
        List<String> roles = new ArrayList<>();
        VARIANTS.forEach(v -> roles.add("container-" + v));
        VARIANTS.forEach(v -> roles.add("icon-" + v));
        roles.addAll(List.of("content", "label", "title", "message", "hidden", "actions", "close", "close-icon", "region", "announcer"));
        ROLES = List.copyOf(roles);
    }

    private static final Pattern LEGACY = Pattern.compile("data-legacy-role=\"([a-z-]+)\" class=\"([^\"]+)\"");

    /** The legacy class strings by role, read from the fixture. */
    static Map<String, String> legacyClasses() throws IOException {
        String html;
        try (InputStream in = ToastBrowser.class.getResourceAsStream("/parity/toast/toast-legacy.html")) {
            if (in == null) {
                throw new IOException("missing /parity/toast/toast-legacy.html");
            }
            html = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        Map<String, String> byRole = new LinkedHashMap<>();
        Matcher m = LEGACY.matcher(html);
        while (m.find()) {
            if (byRole.put(m.group(1), m.group(2)) != null) {
                throw new IllegalStateException("toast-legacy.html defines " + m.group(1) + " twice");
            }
        }
        if (!byRole.keySet().equals(Set.copyOf(ROLES))) {
            throw new IllegalStateException("toast-legacy.html must define exactly " + ROLES + ", found " + byRole.keySet());
        }
        return byRole;
    }

    // ---------------------------------------------------------------- the markup

    /** What a case's toast is made of. {@code duration} {@code null} is the variant's own. */
    record Spec(String variant, String title, String message, boolean visible, boolean dismissible, Integer duration, String action) {
        Spec(String variant, String title, String message) {
            this(variant, title, message, true, true, null, null);
        }
    }

    static String capitalized(String variant) {
        return Character.toUpperCase(variant.charAt(0)) + variant.substring(1);
    }

    static String stripScripts(String html) {
        return html.replaceAll("<script[^>]*></script>", "").strip();
    }

    /** One toast as the server renders it. */
    static String toast(String id, Spec s) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("id", id);
        params.put("variant", capitalized(s.variant()));
        params.put("title", s.title());
        params.put("message", s.message());
        params.put("visible", s.visible());
        params.put("dismissible", s.dismissible());
        if (s.duration() != null) {
            params.put("duration", s.duration());
        }
        if (s.action() != null) {
            params.put("action", OverlayBrowser.raw(s.action()));
        }
        return OverlayBrowser.renderComponent("toast.jte", params);
    }

    /** The Toast Region as the server renders it (its script tag removed), around the given toast markup. */
    static String region(String toasts) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("toasts", OverlayBrowser.raw(toasts));
        return stripScripts(OverlayBrowser.renderComponent("toast-region.jte", params));
    }

    // ---------------------------------------------------------------- the parity fixtures

    /** A state: the toast, the state it is in, and the pseudo-classes forced on its close button while it is measured. */
    record Case(String key, Spec spec, String state, List<String> pseudo) {
    }

    static final String LONG = "Averyveryveryveryveryveryveryveryveryveryveryveryveryveryveryverylongunbrokenwordthatmustwrap and then some ordinary words that wrap at the spaces of the message as usual.";

    static final List<Case> CASES = new ArrayList<>();

    static {
        for (String v : VARIANTS) {
            CASES.add(new Case(v, new Spec(v, capitalized(v) + " title", "The " + v + " message."), "open", List.of()));
        }
        CASES.add(new Case("no close, action", new Spec("neutral", "Undo", "Item moved.", true, false, 600000, "<b data-toast-dismiss>Undo</b>"), "open", List.of()));
        CASES.add(new Case("close, action", new Spec("success", "Saved", "Changes saved.", true, true, 600000, "<b data-toast-dismiss>Undo</b>"), "open", List.of()));
        CASES.add(new Case("title only", new Spec("info", "Only a title", ""), "open", List.of()));
        CASES.add(new Case("message only", new Spec("warning", "", "Only a message."), "open", List.of()));
        CASES.add(new Case("closed", new Spec("danger", "Closed", "Leaving."), "closed", List.of()));
        CASES.add(new Case("hidden", new Spec("info", "Hidden", "Not shown.", false, true, null, null), "hidden", List.of()));
        CASES.add(new Case("long message", new Spec("danger", "A long one", LONG), "open", List.of()));
        CASES.add(new Case("close hover", new Spec("info", "Hover", "Pointer over the close button."), "open", List.of("hover")));
        CASES.add(new Case("close focus-visible", new Spec("info", "Focus", "Keyboard focus on the close button."), "open", List.of("focus", "focus-visible")));
        CASES.add(new Case("close focus only", new Spec("info", "Focus", "Plain focus on the close button."), "open", List.of("focus")));
        CASES.add(new Case("close active", new Spec("info", "Active", "Close button pressed."), "open", List.of("active")));
    }

    static String idOf(int index) {
        return "to" + (index + 1);
    }

    /** The toast's own id inside its field. */
    static String toastId(int index) {
        return idOf(index) + "-t";
    }

    /** One case's toast in a measurable wrapper. */
    static String field(int index) {
        Case c = CASES.get(index);
        String html = toast(toastId(index), c.spec());
        if (c.state().equals("closed")) {
            html = html.replace("data-toast-state=\"open\"", "data-toast-state=\"closed\"");
        }
        return "<div data-field=\"" + idOf(index) + "\" style=\"margin:0 0 12px\">" + html + "</div>";
    }

    private static final Pattern TAG_START = Pattern.compile("<(main|section|div|span|p|button|svg|template)(?=[\\s>])");

    /** Marks every element of the page with data-parity so the scoped legacy stylesheet can address exactly those. */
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

    /** The body of a parity page for the toasts: migrated (index 0) and legacy (index 1). */
    static String[] bodies(ToastLegacyMarkup legacy) {
        StringBuilder migrated = new StringBuilder();
        for (int i = 0; i < CASES.size(); i++) {
            migrated.append(field(i));
        }
        String[] bodies = new String[2];
        bodies[0] = marked("<main style=\"padding:8px\">" + migrated + "</main>");
        bodies[1] = marked("<main style=\"padding:8px\">" + legacy.rewriteKeepingIconClasses(migrated.toString()) + "</main>");
        return bodies;
    }

    /** The region around two toasts, in a measurable wrapper (the region itself is fixed to the viewport): migrated (index 0) and legacy (index 1). */
    static String[] regionBodies(ToastLegacyMarkup legacy) {
        String toasts = toast("rg-a", new Spec("success", "First", "The first toast.")) + toast("rg-b", new Spec("danger", "Second", "The second toast, below the first."));
        String migrated = "<div data-field=\"rg\">" + region(toasts) + "</div>";
        return new String[]{marked(migrated), marked(legacy.rewriteKeepingIconClasses(migrated))};
    }

    /** A parity page: the sheets, the configuration's theme and skin, and the body as it is. */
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

    /** The stylesheets of the legacy rendering: Ashlar's own (the Icon inside a toast was already Ashlar's), then the Toast oracle. */
    static List<String> legacySheets() {
        return List.of(ParityFrames.ASHLAR, ParityFrames.generated("toast-oracle.css"));
    }

    /** The stylesheets of the scoped legacy rendering (the Tailwind-removed comparison): Ashlar's own, then only the utilities the legacy toast itself used. */
    static List<String> scopedSheets() {
        return List.of(ParityFrames.ASHLAR, ParityFrames.generated("toast-legacy-scoped.css"));
    }

    // ---------------------------------------------------------------- measurement

    /** The properties measured of every element: Theme Toggle's, less the {@code clip} line (ash-sr-only writes one Tailwind's sr-only does not; its clip-path is measured), plus what a toast adds. */
    static final List<String> PROPERTIES;

    static {
        Set<String> all = new LinkedHashSet<>(ToggleBrowser.PROPERTIES);
        all.remove("clip");
        all.addAll(List.of("z-index", "touch-action", "overflow-wrap", "flex-direction", "flex-wrap", "flex-basis", "inset-inline-start", "inset-inline-end", "outline-offset", "color-scheme",
                "border-left-style", "margin-inline-start", "translate", "transform", "transition-property", "transition-duration", "transition-timing-function", "transition-delay"));
        PROPERTIES = List.copyOf(all);
    }

    private static String jsArray(List<String> values) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < values.size(); i++) {
            sb.append(i == 0 ? "" : ",").append('\'').append(values.get(i)).append('\'');
        }
        return sb.append(']').toString();
    }

    /** One line per element and property (tab separated: field, element position and tag, property, value), plus every element's box. Elements inside an svg are not measured. */
    static String measureScript(String fieldId) {
        return "(function(){var props=" + jsArray(PROPERTIES) + ";var out=[];var root=document.querySelector('[data-field=\"" + fieldId + "\"]');"
                + "var els=[root].concat([].slice.call(root.querySelectorAll('*'))).filter(function(e){return !(e.closest('svg')&&e.tagName.toLowerCase()!=='svg')});"
                + "els.forEach(function(e,n){var s=getComputedStyle(e);var name='" + fieldId + ":'+n+':'+e.tagName.toLowerCase();"
                + "props.forEach(function(p){out.push([name,p,s.getPropertyValue(p)].join('\\t'))});"
                + "var r=e.getBoundingClientRect();out.push([name,'@x',String(Math.round(r.x*100)/100)].join('\\t'));out.push([name,'@y',String(Math.round(r.y*100)/100)].join('\\t'));"
                + "out.push([name,'@w',String(Math.round(r.width*100)/100)].join('\\t'));out.push([name,'@h',String(Math.round(r.height*100)/100)].join('\\t'));});"
                + "return out.join('\\n')})()";
    }

    /** The forced-pseudo target: the close button of the case's toast. */
    static String closeTarget(int index) {
        return "#" + toastId(index) + " [data-toast-close]";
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

    static int indexOf(String caseKey) {
        for (int i = 0; i < CASES.size(); i++) {
            if (CASES.get(i).key().equals(caseKey)) {
                return i;
            }
        }
        throw new AssertionError("no case " + caseKey);
    }

    /** One measured value of a case (see {@link #measureScript}): the {@code nth} element with this tag in the case's field, and its computed property (or box value). */
    static String value(Map<String, String> measured, String caseKey, String tag, int nth, String property) {
        return fieldValue(measured, idOf(indexOf(caseKey)), tag, nth, property);
    }

    /** The same, for a field named by its id (the region's is {@code rg}). */
    static String fieldValue(Map<String, String> measured, String fieldId, String tag, int nth, String property) {
        int seen = 0;
        for (Map.Entry<String, String> e : measured.entrySet()) {
            if (e.getKey().startsWith(fieldId + ":") && e.getKey().contains(":" + tag + "|") && e.getKey().endsWith("|" + property) && seen++ == nth) {
                return e.getValue();
            }
        }
        throw new AssertionError("no " + property + " of " + tag + "#" + nth + " in " + fieldId);
    }
}
