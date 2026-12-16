@import dev.redspartanlabs.ashlar.icon.Icon
@import dev.redspartanlabs.ashlar.datepicker.DateDisplayFormat
@import dev.redspartanlabs.ashlar.AshlarAssets

@param String name
@param String label
@param String value = ""
@param String format = "MMM d, yyyy"
@param String placeholder = "Select a date"
@param String minDate = ""
@param String maxDate = ""
@param boolean disabled = false
@param boolean required = false
@param String requiredMessage = "Please select a date."

!{DateDisplayFormat resolvedFormat = DateDisplayFormat.fromPattern(format);}
!{String initialDisplayValue = DateDisplayFormat.formatIso(value, resolvedFormat);}
!{boolean hasInitialValue = !initialDisplayValue.isEmpty();}
!{String triggerId = name + "-trigger";}
!{String panelId = name + "-panel";}
!{String errorId = name + "-error";}
!{String valueState = hasInitialValue ? "chosen" : "placeholder";}

<%-- Smart attributes: a null/false expression makes JTE omit the attribute entirely. --%>
!{String minDateAttr = minDate.isEmpty() ? null : minDate;}
!{String maxDateAttr = maxDate.isEmpty() ? null : maxDate;}
!{String requiredAttr = required ? "true" : null;}

<div
        class="ash-field ash-date-picker"
        data-date-picker
        data-format="${resolvedFormat.pattern()}"
        data-placeholder="${placeholder}"
        data-min-date="${minDateAttr}"
        data-max-date="${maxDateAttr}"
>
    <label for="${triggerId}" class="ash-field__label">
        ${label}
        @if (required)
            <span class="ash-field__required" aria-hidden="true"> *</span>
        @endif
    </label>

    <div class="ash-field__box">
        <button
                type="button"
                id="${triggerId}"
                data-date-picker-trigger
                disabled="${disabled}"
                aria-haspopup="dialog"
                aria-expanded="false"
                aria-controls="${panelId}"
                aria-required="${requiredAttr}"
                class="ash-field__control ash-date-picker__trigger"
        >
            <span data-date-picker-value data-state="${valueState}" class="ash-date-picker__value">${hasInitialValue ? initialDisplayValue : placeholder}</span>
            @template.ashlar.components.icon(icon = Icon.CALENDAR, classes = "ash-icon--sm ash-date-picker__icon")
        </button>

        <button
                type="button"
                data-date-picker-clear
                disabled="${disabled}"
                aria-label="Clear date"
                hidden="${!hasInitialValue}"
                class="ash-date-picker__clear"
        >
            @template.ashlar.components.icon(icon = Icon.CLOSE, classes = "ash-icon--sm")
        </button>

        <%-- A real (not type=hidden) input so `required` can participate in the
             form's native constraint validation - hidden inputs are barred from
             constraint validation entirely, per spec. Visually and
             accessibly hidden (sr-only + aria-hidden) and unreachable by Tab
             (tabindex=-1): the trigger button is the control a user actually
             sees and operates; this only exists so the browser has something
             to validate and submit. --%>
        <input
                type="text"
                name="${name}"
                data-date-picker-input
                class="ash-sr-only"
                tabindex="-1"
                aria-hidden="true"
                disabled="${disabled}"
                required="${required}"
                value="${value}"
        >

        <div
                id="${panelId}"
                data-date-picker-panel
                role="dialog"
                aria-modal="false"
                aria-label="Choose date"
                hidden
                class="ash-date-picker__panel"
        >
            <div class="ash-date-picker__header">
                <button
                        type="button"
                        data-date-picker-prev
                        aria-label="Previous month"
                        class="ash-date-picker__nav"
                >
                    @template.ashlar.components.icon(icon = Icon.CHEVRON_LEFT, classes = "ash-icon--sm")
                </button>

                <button
                        type="button"
                        data-date-picker-title
                        aria-live="polite"
                        class="ash-date-picker__title"
                ></button>

                <button
                        type="button"
                        data-date-picker-next
                        aria-label="Next month"
                        class="ash-date-picker__nav"
                >
                    @template.ashlar.components.icon(icon = Icon.CHEVRON_RIGHT, classes = "ash-icon--sm")
                </button>
            </div>

            <div data-date-picker-weekdays class="ash-date-picker__weekdays">
                <div>Sun</div>
                <div>Mon</div>
                <div>Tue</div>
                <div>Wed</div>
                <div>Thu</div>
                <div>Fri</div>
                <div>Sat</div>
            </div>

            <div data-date-picker-days data-view="day" class="ash-date-picker__days"></div>

            <button
                    type="button"
                    data-date-picker-today
                    class="ash-date-picker__today"
            >
                Today
            </button>
        </div>

        <p class="ash-sr-only" data-date-picker-status aria-live="polite"></p>

        <p id="${errorId}" data-date-picker-error class="ash-field__error" hidden role="alert">${requiredMessage}</p>
    </div>
</div>

<script type="module" src="${AshlarAssets.js("date-picker.js")}"></script>
