@import java.util.List
@import dev.redspartanlabs.ashlar.icon.Icon
@import dev.redspartanlabs.ashlar.select.SelectOption
@import dev.redspartanlabs.ashlar.select.SelectSupport
@import dev.redspartanlabs.ashlar.AshlarAssets

@param String name
@param String label
@param List<SelectOption> options
@param String value = ""
@param String placeholder = "Select an option"
@param boolean required = false
@param boolean disabled = false
@param boolean clearable = false
@param String requiredMessage = "Please make a selection."

<%-- A server-rendered custom Select: a button-triggered listbox (the WAI-ARIA
     "select-only combobox" pattern) backed by a real, visually hidden
     <select> so this participates in native HTML form submission and
     required-field validation without any custom JS form framework - the
     same trick date-picker.jte uses with a hidden <input>. Focus stays on
     the trigger the whole time the listbox is open; aria-activedescendant
     (not a second tab stop per option) tracks which option is highlighted,
     per the APG's guidance for this exact pattern.

     CLEAR BUTTON POSITION (`right-1`, not `right-7`): the trigger reserves
     `pr-8` (32px) of empty padding after its own content specifically so
     a clear button has somewhere to sit without touching the value text -
     but the chevron itself lives INSIDE that content box, flush against
     the start of that padding, so its own box occupies roughly the
     32-48px band measured from the trigger's right edge. `right-7` (28px)
     put the clear button's box at roughly 28-52px - overlapping the
     chevron's 32-48px band by design-math alone, on every `clearable`
     instance, not only a narrow one. `right-1` keeps the clear button's
     ~24px box inside the unused 0-32px band the padding already reserves,
     landing a few pixels short of where the chevron starts - adjacent,
     not overlapping, using space already set aside for exactly this,
     with no width added anywhere.

     TRIGGER PADDING IS NOW CONDITIONAL ON `clearable`. That 32px reserved
     band exists only to hold the clear button - a plain, non-clearable
     Select never renders one, so there was never a reason for it to keep
     reserving that space either. Before this fix `pr-8` was hardcoded
     unconditionally, so even a `clearable = false` instance showed the
     same wide gap after its chevron as a clearable one, for no reason a
     caller could see. `triggerClasses` below adds `ash-select__trigger--clearable`
     (select.css: the 2rem the old `pr-8` was) only when `clearable` is
     true (preserving the exact band the clear-button fix above relies on)
     and keeps the ordinary 0.75rem - matching the trigger's own left
     padding - otherwise, so a plain Select's chevron sits with a normal,
     symmetric gutter instead of a one-sided reservation for a button
     that was never going to render.

     STYLING is Ashlar's own CSS (select.css, with field.css's field chrome and
     listbox.css's list). State is written by select.js as attributes, never
     as classes: `hidden` on the menu, the clear button and the error, and
     `data-state` on the menu, the chevron and the value. --%>
!{String triggerClasses = clearable ? "ash-field__control ash-select__trigger ash-select__trigger--clearable" : "ash-field__control ash-select__trigger";}
!{SelectOption selected = SelectSupport.resolveSelected(options, value);}
!{boolean hasSelection = selected != null;}
!{String triggerId = name + "-trigger";}
!{String labelId = name + "-label";}
!{String listboxId = name + "-listbox";}
!{String errorId = name + "-error";}
!{String valueState = hasSelection ? "chosen" : "placeholder";}
!{boolean clearHidden = !(clearable && hasSelection);}

<%-- Smart attributes: a null/false expression makes JTE omit the attribute entirely. --%>
!{String requiredAttr = required ? "true" : null;}

<div class="ash-field ash-select" data-select data-placeholder="${placeholder}">
    <label id="${labelId}" for="${triggerId}" class="ash-field__label">
        ${label}
        @if (required)
            <span class="ash-field__required" aria-hidden="true"> *</span>
        @endif
    </label>

    <div class="ash-field__box">
        <button
                type="button"
                id="${triggerId}"
                data-select-trigger
                disabled="${disabled}"
                role="combobox"
                aria-haspopup="listbox"
                aria-expanded="false"
                aria-controls="${listboxId}"
                aria-required="${requiredAttr}"
                class="${triggerClasses}"
        >
            <span data-select-value data-state="${valueState}" class="ash-select__value">${hasSelection ? selected.label() : placeholder}</span>
            <span data-select-chevron data-state="closed" class="ash-select__chevron">
                @template.ashlar.components.icon(icon = Icon.CHEVRON_DOWN, classes = "ash-icon--sm")
            </span>
        </button>

        @if (clearable)
            <button
                    type="button"
                    data-select-clear
                    disabled="${disabled}"
                    aria-label="Clear selection"
                    hidden="${clearHidden}"
                    class="ash-select__clear"
            >
                @template.ashlar.components.icon(icon = Icon.CLOSE, classes = "ash-icon--sm")
            </button>
        @endif

        <%-- A real <select> so `required`/`name` participate in native form
             submission and constraint validation exactly like any other
             field - hidden inputs are barred from constraint validation
             entirely, per spec. Visually and accessibly hidden: the trigger
             button above is what a user actually sees and operates. --%>
        <select
                name="${name}"
                data-select-input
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
                data-select-menu
                role="listbox"
                aria-labelledby="${labelId}"
                class="ash-listbox"
                hidden
                data-state="closed"
        >
            @for (SelectOption option : options)
                !{String optionId = triggerId + "-option-" + option.value();}
                !{boolean isSelected = option.value().equals(value);}
                <li
                        id="${optionId}"
                        data-select-option
                        data-select-option-value="${option.value()}"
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
        </ul>

        <p class="ash-sr-only" data-select-status aria-live="polite"></p>

        <p id="${errorId}" data-select-error class="ash-field__error" hidden role="alert">${requiredMessage}</p>
    </div>
</div>

<script type="module" src="${AshlarAssets.js("select.js")}"></script>
