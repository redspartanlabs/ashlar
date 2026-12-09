@import dev.redspartanlabs.ashlar.icon.Icon
@import dev.redspartanlabs.ashlar.AshlarAssets

@param String id = ""

!{String idAttr = id.isEmpty() ? null : id;}

<%-- Rendered assuming light mode, since the server has no way to know the
     client's stored preference or OS setting. theme.js corrects this (icon,
     label, aria-pressed) for every toggle on the page immediately at init,
     using the data-theme attribute the inline head script already set
     before first paint - see home.jte for that part. The dark icon's wrapper
     carries the `hidden` attribute, which theme.js sets and clears (it used to
     toggle a `hidden` class). Styling is components/theme-toggle.css. --%>
<button
        type="button"
        id="${idAttr}"
        data-theme-toggle
        aria-pressed="false"
        class="ash-theme-toggle"
>
    <span data-theme-toggle-icon-light class="ash-theme-toggle__icon">
        @template.ashlar.components.icon(icon = Icon.SUN, classes = "ash-icon--sm")
    </span>
    <span data-theme-toggle-icon-dark class="ash-theme-toggle__icon" hidden>
        @template.ashlar.components.icon(icon = Icon.MOON, classes = "ash-icon--sm")
    </span>
    <span data-theme-toggle-label class="ash-theme-toggle__label">Light</span>
</button>

<script type="module" src="${AshlarAssets.js("theme.js")}"></script>
