// TEST-ONLY FIXTURE. NOT served by the showcase and NOT part of the Ashlar library.
//
// Provenance: a verbatim copy of ashlar/src/main/resources/META-INF/resources/ashlar/js/date-range-picker.js exactly as it was at commit 117d4ed
// ("feat(date-picker): migrate Date Picker to native Ashlar CSS (#59)"), i.e. the Date Range Picker script BEFORE the Date Range Picker CSS migration.
//   git blob id of the original : eebe0d5d666769d89fe4b4ae4715ec469bf6f79a
//   SHA-256 of everything below the marker line (LF line endings) : 480f1ab281065625fc9699e784721c7f7dcf3dda5eedc5077eb79de1a250a914
//   (DateRangePickerLegacyCharacterizationTest recomputes the hash, so an edit to the copy fails that test.)
//
// Purpose: the migrated script no longer toggles the Tailwind class "hidden" on the range error and sets the hidden attribute instead. The legacy characterization runs this original against the
// frozen markup to record what it did, and the shared scenarios compare the migrated script with it. Do not edit the copy below the marker.
// ==== END OF PROVENANCE HEADER (the original file follows byte for byte) ====
// Parsed manually rather than `new Date(isoString)` for the same reason
// date-picker.js does: the built-in ISO parser treats the string as UTC
// midnight, which can shift a day in negative-UTC timezones once read back
// with local getters.
function parseIsoDate(value) {
    if (!value) {
        return null;
    }
    const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(value);
    if (!match) {
        return null;
    }
    return new Date(Number(match[1]), Number(match[2]) - 1, Number(match[3]));
}

function initDateRangePicker(root) {
    const startRoot = root.querySelector("[data-date-range-start] [data-date-picker]");
    const endRoot = root.querySelector("[data-date-range-end] [data-date-picker]");
    const startInput = startRoot.querySelector("[data-date-picker-input]");
    const endInput = endRoot.querySelector("[data-date-picker-input]");
    const errorMessage = root.querySelector("[data-date-range-error]");

    // Keeps each picker's own `min`/`max` in sync with the other's current
    // value. Because date-picker.js re-reads these live (rather than once
    // at init), this alone stops an out-of-order date from ever being
    // selectable through either calendar - the dates just render disabled,
    // the same way an application-supplied min/max already would.
    function syncConstraints() {
        if (startInput.value) {
            endRoot.dataset.minDate = startInput.value;
        } else {
            delete endRoot.dataset.minDate;
        }
        if (endInput.value) {
            startRoot.dataset.maxDate = endInput.value;
        } else {
            delete startRoot.dataset.maxDate;
        }
    }

    // Defense in depth for a range that arrived already invalid (e.g. bad
    // initial server data) rather than one assembled through the calendar,
    // where syncConstraints() above already prevents the problem. This
    // never touches either Date Picker's own required-field error state -
    // a range-order problem isn't "no date was chosen", and reusing that
    // display would show its unrelated default message.
    function isRangeInvalid() {
        const start = parseIsoDate(startInput.value);
        const end = parseIsoDate(endInput.value);
        return Boolean(start && end && end < start);
    }

    function updateRangeError(invalid) {
        if (errorMessage) {
            errorMessage.classList.toggle("hidden", !invalid);
        }
    }

    function handleChange() {
        syncConstraints();
        updateRangeError(isRangeInvalid());
    }

    startInput.addEventListener("change", handleChange);
    endInput.addEventListener("change", handleChange);

    const form = root.closest("form");
    if (form) {
        form.addEventListener("submit", (event) => {
            const invalid = isRangeInvalid();
            updateRangeError(invalid);
            if (invalid) {
                event.preventDefault();
                endRoot.querySelector("[data-date-picker-trigger]").focus();
            }
        });
    }

    handleChange();
}

document.addEventListener("DOMContentLoaded", () => {
    document.querySelectorAll("[data-date-range-picker]").forEach(initDateRangePicker);
});
