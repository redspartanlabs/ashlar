@import dev.redspartanlabs.ashlar.icon.Icon
@import dev.redspartanlabs.ashlar.toast.ToastStyles
@import dev.redspartanlabs.ashlar.toast.ToastVariant

@param String id = ""
@param String variant = "Info"
@param String title = ""
@param String message = ""
@param Icon icon = null
@param boolean dismissible = true
@param Integer duration = null
@param boolean visible = true
@param gg.jte.Content action = null

<%-- One notification. Place it inside toast-region's `toasts` content, or let
     toast-region render it as a <template> that toast.js clones.

     duration: milliseconds; 0 = stays until dismissed; omitted = the
     variant's default (errors persist, everything else 5s). A toast that
     never auto-dismisses is always given a close button, so it can't get
     stuck on screen.

     Styling is components/toast.css. The title and the message are hidden with
     the `hidden` attribute when empty, which toast.js also sets and clears for a
     toast it creates (it used to toggle a `hidden` class). --%>
!{ToastVariant resolvedVariant = ToastVariant.from(variant);}
!{Icon resolvedIcon = icon != null ? icon : resolvedVariant.defaultIcon();}
!{int resolvedDuration = duration != null ? Math.max(0, duration) : resolvedVariant.defaultDurationMs();}
!{boolean resolvedDismissible = dismissible || resolvedDuration == 0;}
!{String idAttr = id.isEmpty() ? null : id;}
!{String closeLabel = title.isEmpty() ? "Dismiss notification" : "Dismiss notification: " + title;}

<div
        id="${idAttr}"
        data-toast
        data-toast-politeness="${resolvedVariant.politeness()}"
        data-toast-duration="${resolvedDuration}"
        data-toast-state="${visible ? "open" : "hidden"}"
        class="${ToastStyles.container(resolvedVariant)}"
>
    @template.ashlar.components.icon(icon = resolvedIcon, classes = ToastStyles.icon(resolvedVariant))

    <div class="ash-toast__content">
        <span class="ash-sr-only" data-toast-label>${resolvedVariant.label()}:</span>
        <p data-toast-title class="ash-toast__title" hidden="${title.isEmpty()}">${title}</p>
        <p data-toast-message class="ash-toast__message" hidden="${message.isEmpty()}">${message}</p>
        @if (action != null)
            <div class="ash-toast__actions">${action}</div>
        @endif
    </div>

    @if (resolvedDismissible)
        <button
                type="button"
                data-toast-dismiss
                data-toast-close
                aria-label="${closeLabel}"
                class="ash-toast__close"
        >
            @template.ashlar.components.icon(icon = Icon.CLOSE, classes = "ash-icon--sm")
        </button>
    @endif
</div>
