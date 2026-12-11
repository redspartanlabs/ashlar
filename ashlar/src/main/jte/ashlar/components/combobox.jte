@import java.util.List
@import dev.redspartanlabs.ashlar.icon.Icon
@import dev.redspartanlabs.ashlar.select.SelectOption
@import dev.redspartanlabs.ashlar.select.SelectSupport
@import dev.redspartanlabs.ashlar.AshlarAssets

@param String name
@param String label
@param List<SelectOption> options
@param String value = ""
@param String placeholder = "Search..."
@param boolean required = false
@param boolean disabled = false
@param String helpText = ""
@param boolean error = false
@param String errorMessage = ""

<%-- select.jte's editable sibling: the WAI-ARIA "combobox with list
     autocomplete" pattern - an editable text <input> (not a button) drives
     an aria-controls'd listbox, backed by the same real-hidden-<select>
     trick select.jte uses for native form participation and required
     validation. Reuses select's own SelectOption/SelectSupport directly:
     an option here is exactly value+label+disabled, nothing more, so a
     second near-identical Java type would only be duplication.

     The key behavioral difference from select.jte: typing filters the
     visible options instead of just moving a type-ahead cursor, and the
     input is real, editable text rather than a read-only trigger label.
     Only an explicit commit - clicking an option, or pressing Enter while
     one is active - ever writes to the hidden <select>; combobox.js
     tracks the last committed option itself and reverts the visible text
     (and the hidden value) back to it on blur/Escape whenever the user
     leaves without a new explicit commit, so the submitted value is never
     an arbitrary in-progress search string. --%>
!{SelectOption selected = SelectSupport.resolveSelected(options, value);}
!{boolean hasSelection = selected != null;}
!{String inputId = name + "-input";}
!{String labelId = name + "-label";}
!{String listboxId = name + "-listbox";}
!{String errorId = name + "-error";}
!{String helpId = name + "-help";}
!{boolean hasHelp = !helpText.isEmpty();}
!{boolean showError = error && !errorMessage.isEmpty();}
!{String describedByAttr = hasHelp && showError ? helpId + " " + errorId : hasHelp ? helpId : showError ? errorId : null;}
<%-- Unlike text-input.jte/textarea.jte (whose error styling is pure CSS via
     `user-invalid:`), the real constraint-bearing element here is the
     hidden <select>, not the visible input - so combobox.js has to listen
     for its native 'invalid' event and reveal this error text itself,
     the same way select.js already does. That means this paragraph must
     always exist in the DOM (hidden via the hidden attribute, not omitted via @if), or
     there would be nothing for a native required-validation failure to
     reveal on an instance that didn't start in an error state. --%>
!{String resolvedErrorMessage = errorMessage.isEmpty() ? "Please make a selection." : errorMessage;}

<%-- Smart attributes: a null/false expression makes JTE omit the attribute entirely. --%>
!{String requiredAttr = required ? "true" : null;}
!{String ariaInvalidAttr = error ? "true" : null;}

<div class="ash-field ash-combobox" data-combobox data-placeholder="${placeholder}">
    <label id="${labelId}" for="${inputId}" class="ash-field__label">
        ${label}
        @if (required)
            <span class="ash-field__required" aria-hidden="true"> *</span>
        @endif
    </label>

    <div class="ash-field__box">
        <input
                type="text"
                id="${inputId}"
                data-combobox-input
                value="${hasSelection ? selected.label() : ""}"
                placeholder="${placeholder}"
                disabled="${disabled}"
                autocomplete="off"
                spellcheck="false"
                role="combobox"
                aria-haspopup="listbox"
                aria-expanded="false"
                aria-controls="${listboxId}"
                aria-autocomplete="list"
                aria-required="${requiredAttr}"
                aria-invalid="${ariaInvalidAttr}"
                aria-describedby="${describedByAttr}"
                class="ash-field__control ash-combobox__input"
        >
        <%-- Positioning (absolute + the pr-3 inset) lives on this outer span,
             which never rotates - it stays a static 28x38 box regardless of
             open/closed state. The rotation itself is on the inner span
             instead, sized to exactly wrap the 16x16 icon with no padding
             of its own. CSS rotates an element around its *own* box center
             by default: if the rotating element's box is wider than the
             icon it contains (as the outer span's padding-inflated box is),
             that center sits off to the icon's side, and rotating there
             swings the icon through a visible arc instead of flipping it
             in place - the "opens out to the right" artifact this fixes. --%>
        <span class="ash-field__icon ash-field__icon--end">
            <span data-combobox-chevron data-state="closed" class="ash-combobox__chevron">
                @template.ashlar.components.icon(icon = Icon.CHEVRON_DOWN, classes = "ash-icon--sm")
            </span>
        </span>

        <%-- A real <select> so `required`/`name` participate in native form
             submission and constraint validation exactly like select.jte's
             own hidden control. Only ever written to by an explicit commit
             in combobox.js - never by the raw text the user is typing. --%>
        <select
                name="${name}"
                data-combobox-value
                class="ash-sr-only"
                tabindex="-1"
                aria-hidden="true"
                disabled="${disabled}"
                required="${required}"
        >
            <option value=""></option>
            @for (SelectOption option : options)
                <option value="${option.value()}" disabled="${option.disabled()}" selected="${option.value().equals(value)}">${option.label()}</option>
            @endfor
        </select>

        <ul
                id="${listboxId}"
                data-combobox-listbox
                role="listbox"
                aria-labelledby="${labelId}"
                class="ash-listbox"
                hidden
                data-state="closed"
        >
            @for (SelectOption option : options)
                !{String optionId = inputId + "-option-" + option.value();}
                !{boolean isSelected = option.value().equals(value);}
                <li
                        id="${optionId}"
                        data-combobox-option
                        data-combobox-option-value="${option.value()}"
                        role="option"
                        aria-selected="${String.valueOf(isSelected)}"
                        aria-disabled="${option.disabled() ? "true" : null}"
                        data-active="false"
                        class="ash-listbox__option"
                >
                    <span class="ash-listbox__label">${option.label()}</span>
                    <span class="ash-listbox__check">
                        @template.ashlar.components.icon(icon = Icon.CHECK, classes = "ash-icon--sm")
                    </span>
                </li>
            @endfor
            <li data-combobox-empty class="ash-listbox__empty" hidden>No matching options</li>
        </ul>

        <p class="ash-sr-only" data-combobox-status aria-live="polite"></p>
    </div>

    <%-- Deliberately siblings of the `.relative` wrapper above, not nested
         inside it: the chevron is positioned `absolute inset-y-0` relative
         to that wrapper, so if help/error text lived inside it too, the
         wrapper would grow taller than the input alone and the chevron
         would center itself against that extra height instead of the
         input - visibly off-center. Matches text-input.jte's own
         leading/trailing-icon wrapper for the same reason. --%>
    @if (hasHelp)
        <p id="${helpId}" class="ash-field__help">${helpText}</p>
    @endif

    <p id="${errorId}" data-combobox-error class="ash-field__error" hidden="${!showError}" role="alert">${resolvedErrorMessage}</p>
</div>

<script type="module" src="${AshlarAssets.js("combobox.js")}"></script>
