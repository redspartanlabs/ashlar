package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * NEGATIVE CONTROLS for the migrated Date Picker: deliberately broken variants of {@code date-picker.js} and of {@code ashlar.css}, each run in a real browser against the check aimed at its
 * fault, and each of which must FAIL it (be "killed") FOR THE INTENDED REASON, naming the scenario or the state and property aimed at, not merely any failure. The unbroken script and
 * stylesheet, served the same way, must pass the same checks: that is what makes each kill a property of the mutation and not of the harness.
 *
 * <p>SCRIPT variants are the real script with one exact text replacement each (applied exactly once, or the suite fails), run through a scenario of {@link DatePickerScenarios} (the
 * expectations each step states, on the migrated markup, with trusted input).
 *
 * <p>TONE variants are script variants that change only what a cell looks like, which no scenario reads; they are measured as computed styles in the state that shows the cell, against the
 * legacy rendering.
 *
 * <p>STYLESHEET variants are the assembled {@code ashlar.css} with one declaration of {@code date-picker.css} broken, inlined in a page with no Tailwind, and compared with the scoped legacy
 * rendering exactly as {@link DatePickerTailwindFreeTest} does, in the state the declaration is for; each must produce a difference in the property it breaks.
 */
class DatePickerMutationTest {

    record Mutant(String id, String what, String find, String replace, String scenario) {
    }

    record ToneMutant(String id, String what, String find, String replace, String caseKey, String property) {
    }

    record CssMutant(String id, String what, String find, String replace, String property, String caseKey, String config) {
    }

    private static final String LIGHT = "light/none";
    private static final String DARK = "dark/none";

    static final List<Mutant> MUTANTS = List.of(
            // In a Modal or a Drawer overlay.js already keeps such an Escape from them (the open trigger announces a popup), so only the Popover's own document listener, which closes the
            // popover on any Escape, needs the root to stop it: that is the scenario aimed at.
            new Mutant("DM1", "an Escape is not stopped at the root", "            event.stopPropagation();\n            closePanel(true);", "            closePanel(true);",
                    "escape-closes-the-calendar-then-the-popover-then-the-modal"),
            new Mutant("DM2", "the calendar is not shown", "        panel.hidden = false;", "        panel.hidden = true;", "open-and-close-by-the-trigger"),
            new Mutant("DM3", "the calendar is not hidden", "        panel.hidden = true;\n        trigger.setAttribute(\"aria-expanded\", \"false\");",
                    "        trigger.setAttribute(\"aria-expanded\", \"false\");", "open-and-close-by-the-trigger"),
            new Mutant("DM4", "opening does not say aria-expanded", "        trigger.setAttribute(\"aria-expanded\", \"true\");", "        trigger.setAttribute(\"aria-expanded\", \"false\");",
                    "open-and-close-by-the-trigger"),
            new Mutant("DM5", "the error is not shown", "            errorMessage.hidden = false;", "            errorMessage.hidden = true;", "a-required-picker-reports-itself-and-the-error-clears"),
            new Mutant("DM6", "aria-invalid is not set", "        trigger.setAttribute(\"aria-invalid\", \"true\");", "        void 0;", "a-required-picker-reports-itself-and-the-error-clears"),
            new Mutant("DM7", "a choice does not clear the invalid state", "        trigger.removeAttribute(\"aria-invalid\");", "        void 0;",
                    "a-required-picker-reports-itself-and-the-error-clears"),
            new Mutant("DM8", "the error is not described", "            trigger.setAttribute(\"aria-describedby\", errorMessage.id);", "            void 0;",
                    "a-required-picker-reports-itself-and-the-error-clears"),
            new Mutant("DM9", "a choice does not hide the error", "            errorMessage.hidden = true;", "            void 0;", "a-required-picker-reports-itself-and-the-error-clears"),
            new Mutant("DM10", "a choice does not mark the value as chosen", "            valueLabel.dataset.state = \"chosen\";", "            valueLabel.dataset.state = \"placeholder\";",
                    "day-view-keyboard"),
            new Mutant("DM11", "clearing does not mark the value as the placeholder", "            valueLabel.dataset.state = \"placeholder\";", "            valueLabel.dataset.state = \"chosen\";",
                    "choosing-and-clearing-by-the-pointer"),
            new Mutant("DM12", "the clear button is never hidden", "            clearButton.hidden = !selectedDate;", "            clearButton.hidden = false;", "choosing-and-clearing-by-the-pointer"),
            new Mutant("DM13", "pressing a day does not choose it", "        button.addEventListener(\"click\", () => selectDate(cellDate));", "        void 0;", "day-view-keyboard"),
            new Mutant("DM14", "a choice does not set the submitted value", "        valueInput.value = toIsoDate(date);", "        void 0;", "space-chooses-the-focused-day"),
            new Mutant("DM15", "a choice fires no change event", "        valueInput.dispatchEvent(new Event(\"change\", { bubbles: true }));\n        updateTriggerLabel();\n        clearError();",
                    "        updateTriggerLabel();\n        clearError();", "space-chooses-the-focused-day"),
            new Mutant("DM16", "clearing fires no change event", "        valueInput.dispatchEvent(new Event(\"change\", { bubbles: true }));\n        updateTriggerLabel();\n        announce(\"Date cleared\");",
                    "        updateTriggerLabel();\n        announce(\"Date cleared\");", "a-preselected-value"),
            new Mutant("DM17", "clearing does not empty the submitted value", "        valueInput.value = \"\";", "        void 0;", "a-preselected-value"),
            new Mutant("DM18", "a choice is not announced", "        announce(`Selected ${describeDate(date)}`);", "        void 0;", "the-today-button"),
            new Mutant("DM19", "a choice does not return focus to the trigger", "        announce(`Selected ${describeDate(date)}`);\n        closePanel(true);",
                    "        announce(`Selected ${describeDate(date)}`);\n        closePanel(false);", "space-chooses-the-focused-day"),
            new Mutant("DM20", "an outside click does not close", "if (isOpen() && !event.composedPath().includes(root)) {", "if (false) {",
                    "an-outside-click-closes-though-its-press-does-not-take-focus"),
            new Mutant("DM21", "focus leaving does not close", "if (isOpen() && !root.contains(document.activeElement)) {", "if (false) {", "focus-leaving-closes"),
            new Mutant("DM22", "it reopens at the view it was left in", "        view = \"DAY\"; // always reopen at the primary view\n", "\n", "escape-closes-from-the-month-and-year-views"),
            new Mutant("DM23", "ArrowDown on the trigger does not open", "if (event.key === \"ArrowDown\" && !isOpen()) {", "if (false) {", "open-by-the-keys"),
            new Mutant("DM24", "ArrowUp moves one day, not a week", "                moveFocusByDays(-7);", "                moveFocusByDays(-1);", "day-view-keyboard"),
            new Mutant("DM25", "End goes to the first day", "                moveFocusTo(new Date(viewYear, viewMonth + 1, 0));", "                moveFocusTo(new Date(viewYear, viewMonth, 1));", "day-view-keyboard"),
            new Mutant("DM26", "ArrowUp moves one month, not a row", "                moveMonthFocusBy(-3);", "                moveMonthFocusBy(-1);", "month-and-year-keyboard"),
            new Mutant("DM27", "Next does not page the years", "            changeYearRange(YEAR_PAGE_SIZE);", "            changeYearRange(0);", "previous-and-next-and-the-title"),
            new Mutant("DM28", "the minimum is ignored", "        if (minDate && date < minDate) {", "        if (false) {", "minimum-and-maximum"),
            new Mutant("DM29", "Today is never disabled", "            todayButton.disabled = isDisabledDate(today);", "            todayButton.disabled = false;", "a-minimum-in-a-future-month"),
            new Mutant("DM30", "the weekday row stays in the month view", "        weekdaysRow.hidden = view !== \"DAY\";", "        weekdaysRow.hidden = false;", "previous-and-next-and-the-title"),
            new Mutant("DM31", "the grid does not say its view", "        grid.dataset.view = view.toLowerCase();", "        void 0;", "previous-and-next-and-the-title"),
            new Mutant("DM32", "the chosen day is not marked", "        button.dataset.tone = \"selected\";", "        button.dataset.tone = \"default\";", "a-preselected-value"),
            new Mutant("DM33", "today is not marked", "        button.dataset.tone = \"current\";", "        button.dataset.tone = \"default\";", "open-and-close-by-the-trigger"),
            new Mutant("DM34", "the year view's title stays enabled", "            title.disabled = true;", "            title.disabled = false;", "previous-and-next-and-the-title"),
            new Mutant("DM35", "every cell is a Tab stop", "    button.tabIndex = isFocusable ? 0 : -1;", "    button.tabIndex = 0;", "day-view-keyboard"),
            new Mutant("DM36", "a disabled cell is not disabled", "    button.disabled = isDisabled;", "    button.disabled = false;", "minimum-and-maximum"));

    static final List<ToneMutant> TONE_MUTANTS = List.of(
            new ToneMutant("DT1", "a disabled day looks like any other", "        button.dataset.tone = \"disabled\";", "        button.dataset.tone = \"default\";", "open-minmax", "color"),
            new ToneMutant("DT2", "a selected current day looks current", "    if (isSelected) {\n        button.dataset.tone = \"selected\";\n    } else if (isCurrent) {\n        button.dataset.tone = \"current\";",
                    "    if (isCurrent) {\n        button.dataset.tone = \"current\";\n    } else if (isSelected) {\n        button.dataset.tone = \"selected\";", "open-today-selected", "background-color"),
            new ToneMutant("DT3", "a disabled current day looks disabled", "    } else if (isCurrent) {\n        button.dataset.tone = \"current\";\n    } else if (isDisabled) {\n        button.dataset.tone = \"disabled\";",
                    "    } else if (isDisabled) {\n        button.dataset.tone = \"disabled\";\n    } else if (isCurrent) {\n        button.dataset.tone = \"current\";", "open-future-minimum", "font-weight"));

    private static CssMutant css(String id, String what, String find, String replace, String property, String caseKey, String config) {
        return new CssMutant(id, what, find, replace, property, caseKey, config);
    }

    /** A declaration under its selector, as the stylesheet writes it, and the same with another value. */
    private static CssMutant rule(String id, String selector, String before, String declaration, String changed, String property, String caseKey, String config) {
        return new CssMutant(id, selector + " " + changed, selector + " {\n" + before + declaration, selector + " {\n" + before + changed, property, caseKey, config);
    }

    private static final String D = ":where([data-theme=\"dark\"], [data-theme=\"dark\"] *)";
    private static final String BLUE = "var(--color-blue-500, oklch(62.3% 0.214 259.815))";

    static final List<CssMutant> CSS_MUTANTS = List.of(
            rule("DC1", ".ash-date-picker__trigger", "  appearance: button;\n", "  display: flex;", "  display: block;", "display", "rest-empty", LIGHT),
            css("DC2", "the gap between value and icon", "  gap: 0.5rem;\n  padding-right: 2rem;", "  gap: 0.75rem;\n  padding-right: 2rem;", "column-gap", "rest-empty", LIGHT),
            css("DC3", "the room for the clear button", "  padding-right: 2rem;\n  text-align: left;", "  padding-right: 2.25rem;\n  text-align: left;", "padding-right", "rest-empty", LIGHT),
            css("DC4", "the trigger's text is centered", "  text-align: left;\n  font-size: inherit;", "  text-align: center;\n  font-size: inherit;", "text-align", "rest-empty", LIGHT),
            css("DC5", "the trigger's text is 0.875rem", "  font-size: inherit;\n  line-height: inherit;\n}", "  font-size: 0.875rem;\n  line-height: inherit;\n}", "font-size", "rest-empty", LIGHT),
            css("DC6", "an invalid field's dark hover is red-600", "[aria-invalid=\"true\"]:hover {\n    border-color: var(--ash-field-invalid-hover, var(--color-red-400, oklch(70.4% 0.191 22.216)));",
                    "[aria-invalid=\"true\"]:hover {\n    border-color: var(--ash-field-invalid-hover, var(--color-red-600, oklch(57.7% 0.245 27.325)));", "border-top-color", "invalid-hover", DARK),
            rule("DC7", ".ash-date-picker__value", "", "  overflow: hidden;", "  overflow: visible;", "overflow-x", "rest-empty", LIGHT),
            css("DC8", "a long value is clipped without an ellipsis", "  text-overflow: ellipsis;\n", "  text-overflow: clip;\n", "text-overflow", "rest-long-placeholder", LIGHT),
            css("DC9", "a long value wraps", "  text-overflow: ellipsis;\n  white-space: nowrap;\n}\n\n.ash-date-picker__value", "  text-overflow: ellipsis;\n  white-space: normal;\n}\n\n.ash-date-picker__value",
                    "white-space", "rest-long-placeholder", LIGHT),
            rule("DC10", ".ash-date-picker__value[data-state=\"placeholder\"]", "", "  color: var(--color-slate-400, oklch(70.4% 0.04 256.788));",
                    "  color: var(--color-slate-600, oklch(44.6% 0.043 257.281));", "color", "rest-empty", LIGHT),
            rule("DC11", ".ash-date-picker__value[data-state=\"placeholder\"]" + D, "", "  color: var(--color-slate-500, oklch(55.4% 0.046 257.417));",
                    "  color: var(--color-slate-300, oklch(86.9% 0.022 252.894));", "color", "rest-empty", DARK),
            rule("DC12", ".ash-date-picker__icon", "", "  color: var(--color-slate-400, oklch(70.4% 0.04 256.788));", "  color: var(--color-slate-600, oklch(44.6% 0.043 257.281));",
                    "color", "rest-empty", LIGHT),
            rule("DC13", ".ash-date-picker__icon" + D, "", "  color: var(--color-slate-500, oklch(55.4% 0.046 257.417));", "  color: var(--color-slate-300, oklch(86.9% 0.022 252.894));",
                    "color", "rest-empty", DARK),
            css("DC14", "the clear button is not a button", ".ash-date-picker__clear {\n  appearance: button;", ".ash-date-picker__clear {\n  appearance: auto;", "appearance", "rest-selected", LIGHT),
            css("DC15", "the clear button is 0.5rem from the edge", "  right: 0.25rem;\n  bottom: 0;", "  right: 0.5rem;\n  bottom: 0;", "right", "rest-selected", LIGHT),
            css("DC16", "the clear button's corners", "  border-radius: 0.25rem;\n  background-color: transparent;\n  padding: 0 0.25rem;\n  font: inherit;\n  letter-spacing: inherit;\n  color: var(--color-slate-400",
                    "  border-radius: 0.5rem;\n  background-color: transparent;\n  padding: 0 0.25rem;\n  font: inherit;\n  letter-spacing: inherit;\n  color: var(--color-slate-400",
                    "border-top-left-radius", "rest-selected", LIGHT),
            rule("DC17", ".ash-date-picker__clear[hidden]", "", "  display: none;", "  display: flex;", "display", "rest-empty", LIGHT),
            css("DC18", "the clear button's hover color", ".ash-date-picker__clear:hover {\n    color: var(--color-slate-600, oklch(44.6% 0.043 257.281));",
                    ".ash-date-picker__clear:hover {\n    color: var(--color-slate-900, oklch(20.8% 0.042 265.755));", "color", "hover-clear", LIGHT),
            rule("DC19", ".ash-date-picker__clear:focus-visible", "", "  box-shadow: 0 0 0 2px", "  box-shadow: 0 0 0 3px", "box-shadow", "focus-clear", LIGHT),
            rule("DC20", ".ash-date-picker__clear:disabled", "", "  opacity: 0.4;", "  opacity: 0.6;", "opacity", "rest-disabled-selected", LIGHT),
            rule("DC21", ".ash-date-picker__clear" + D, "", "  color: var(--color-slate-500, oklch(55.4% 0.046 257.417));", "  color: var(--color-slate-300, oklch(86.9% 0.022 252.894));",
                    "color", "rest-selected", DARK),
            css("DC22", "the clear button's dark hover color", ".ash-date-picker__clear" + D + ":hover {\n    color: var(--color-slate-300, oklch(86.9% 0.022 252.894));",
                    ".ash-date-picker__clear" + D + ":hover {\n    color: var(--color-slate-600, oklch(44.6% 0.043 257.281));", "color", "hover-clear", DARK),
            rule("DC23", ".ash-date-picker .ash-field__error[hidden]", "", "  display: none;", "  display: block;", "display", "rest-required", LIGHT),
            css("DC24", "the calendar is lower in the stack", "  z-index: 10;\n  box-sizing: border-box;\n  margin: 0.5rem 0 0;", "  z-index: 5;\n  box-sizing: border-box;\n  margin: 0.5rem 0 0;", "z-index", "open-empty", LIGHT),
            css("DC25", "the calendar is farther from the trigger", "  margin: 0.5rem 0 0;\n  width: 18rem;", "  margin: 0.75rem 0 0;\n  width: 18rem;", "margin-top", "open-empty", LIGHT),
            css("DC26", "the calendar is wider", "  width: 18rem;\n", "  width: 19rem;\n", "width", "open-empty", LIGHT),
            css("DC27", "the calendar's corners", "  border-radius: var(--radius-xl, 0.75rem);", "  border-radius: var(--radius-xl-missing, 0.5rem);", "border-top-left-radius", "open-empty", LIGHT),
            css("DC28", "the calendar has no ring", "  box-shadow: 0 0 0 1px var(--color-slate-200, oklch(92.9% 0.013 255.508)), ", "  box-shadow: ", "box-shadow", "open-empty", LIGHT),
            css("DC29", "the calendar's dark fill", ".ash-date-picker__panel" + D + " {\n  background-color: var(--color-slate-800, oklch(27.9% 0.041 260.031));",
                    ".ash-date-picker__panel" + D + " {\n  background-color: var(--color-slate-900, oklch(20.8% 0.042 265.755));", "background-color", "open-empty", DARK),
            css("DC30", "the calendar's dark ring", "  box-shadow: 0 0 0 1px var(--color-slate-700, oklch(37.2% 0.044 257.287)), ", "  box-shadow: ", "box-shadow", "open-empty", DARK),
            css("DC31", "the header's space below", "  margin: 0 0 var(--ash-space-4);\n}", "  margin: 0 0 var(--ash-space-2);\n}", "margin-bottom", "open-empty", LIGHT),
            css("DC32", "Previous and Next padding", "  padding: var(--ash-space-2);\n  font: inherit;\n  letter-spacing: inherit;\n  color: var(--color-slate-500",
                    "  padding: var(--ash-space-3);\n  font: inherit;\n  letter-spacing: inherit;\n  color: var(--color-slate-500", "padding-top", "open-empty", LIGHT),
            css("DC33", "Previous and Next color", "  letter-spacing: inherit;\n  color: var(--color-slate-500, oklch(55.4% 0.046 257.417));\n}\n\n@media",
                    "  letter-spacing: inherit;\n  color: var(--color-slate-700, oklch(37.2% 0.044 257.287));\n}\n\n@media", "color", "open-empty", LIGHT),
            css("DC34", "Previous and Next hover", ".ash-date-picker__nav:hover {\n    background-color: var(--color-slate-100, oklch(96.8% 0.007 247.896));",
                    ".ash-date-picker__nav:hover {\n    background-color: var(--color-slate-300, oklch(86.9% 0.022 252.894));", "background-color", "open-hover-next", LIGHT),
            rule("DC35", ".ash-date-picker__nav:focus", "  outline-style: none;\n", "  box-shadow: 0 0 0 2px", "  box-shadow: 0 0 0 3px", "box-shadow", "open-focus-next", LIGHT),
            rule("DC36", ".ash-date-picker__nav" + D, "", "  color: var(--color-slate-400, oklch(70.4% 0.04 256.788));", "  color: var(--color-slate-200, oklch(92.9% 0.013 255.508));",
                    "color", "open-empty", DARK),
            css("DC37", "Previous and Next dark hover", ".ash-date-picker__nav" + D + ":hover {\n    background-color: var(--color-slate-700, oklch(37.2% 0.044 257.287));",
                    ".ash-date-picker__nav" + D + ":hover {\n    background-color: var(--color-slate-500, oklch(55.4% 0.046 257.417));", "background-color", "open-hover-next", DARK),
            css("DC38", "the title is not semibold", "  letter-spacing: inherit;\n  font-weight: var(--font-weight-semibold, 600);", "  letter-spacing: inherit;\n  font-weight: 400;", "font-weight", "open-empty", LIGHT),
            css("DC39", "the title's hover color", ".ash-date-picker__title:hover {\n    color: var(--color-blue-600, oklch(54.6% 0.245 262.881));",
                    ".ash-date-picker__title:hover {\n    color: var(--color-blue-400, oklch(70.7% 0.165 254.624));", "color", "open-hover-title", LIGHT),
            rule("DC40", ".ash-date-picker__title:focus", "  outline-style: none;\n", "  box-shadow: 0 0 0 2px", "  box-shadow: 0 0 0 3px", "box-shadow", "open-focus-title", LIGHT),
            rule("DC41", ".ash-date-picker__title:disabled", "", "  cursor: default;", "  cursor: pointer;", "cursor", "year-view-hover-disabled-title", LIGHT),
            css("DC42", "a disabled title turns blue under the pointer", ".ash-date-picker__title:disabled:hover {\n    color: var(--color-slate-900, oklch(20.8% 0.042 265.755));",
                    ".ash-date-picker__title:disabled:hover {\n    color: var(--color-blue-600, oklch(54.6% 0.245 262.881));", "color", "year-view-hover-disabled-title", LIGHT),
            rule("DC43", ".ash-date-picker__title" + D, "", "  color: var(--color-slate-100, oklch(96.8% 0.007 247.896));", "  color: var(--color-slate-300, oklch(86.9% 0.022 252.894));",
                    "color", "open-empty", DARK),
            css("DC44", "the title's dark hover color", ".ash-date-picker__title" + D + ":hover {\n    color: var(--color-blue-400, oklch(70.7% 0.165 254.624));",
                    ".ash-date-picker__title" + D + ":hover {\n    color: var(--color-blue-600, oklch(54.6% 0.245 262.881));", "color", "open-hover-title", DARK),
            css("DC45", "a disabled title in dark turns blue under the pointer", ".ash-date-picker__title" + D + ":disabled:hover {\n    color: var(--color-slate-100, oklch(96.8% 0.007 247.896));",
                    ".ash-date-picker__title" + D + ":disabled:hover {\n    color: var(--color-blue-400, oklch(70.7% 0.165 254.624));", "color", "year-view-hover-disabled-title", DARK),
            css("DC46", "the weekday names are larger", "  font-size: 0.75rem;\n", "  font-size: 0.875rem;\n", "font-size", "open-empty", LIGHT),
            css("DC47", "the weekday names' color", "  color: var(--color-slate-500, oklch(55.4% 0.046 257.417));\n}\n\n.ash-date-picker__weekdays",
                    "  color: var(--color-slate-700, oklch(37.2% 0.044 257.287));\n}\n\n.ash-date-picker__weekdays", "color", "open-empty", LIGHT),
            rule("DC48", ".ash-date-picker__weekdays" + D, "", "  color: var(--color-slate-400, oklch(70.4% 0.04 256.788));", "  color: var(--color-slate-200, oklch(92.9% 0.013 255.508));",
                    "color", "open-empty", DARK),
            rule("DC49", ".ash-date-picker__weekdays[hidden]", "", "  display: none;", "  display: grid;", "display", "month-view", LIGHT),
            css("DC79", "the weekday names and blank cells are not border-box", ".ash-date-picker__days > * {\n  box-sizing: border-box;", ".ash-date-picker__days > * {\n  box-sizing: content-box;",
                    "box-sizing", "open-empty", LIGHT),
            css("DC50", "the days' gap", "  gap: 0.25rem;\n  text-align: center;", "  gap: 0.5rem;\n  text-align: center;", "column-gap", "open-empty", LIGHT),
            css("DC51", "the months are in four columns", "  grid-template-columns: repeat(3, minmax(0, 1fr));", "  grid-template-columns: repeat(4, minmax(0, 1fr));", "grid-template-columns", "month-view", LIGHT),
            css("DC52", "the months' gap", "  gap: var(--ash-space-2);\n}\n\n/* ---- a cell", "  gap: var(--ash-space-3);\n}\n\n/* ---- a cell", "column-gap", "month-view", LIGHT),
            css("DC53", "a cell's padding", "  padding: var(--ash-space-2);\n  font: inherit;\n  letter-spacing: inherit;\n  color: inherit;",
                    "  padding: var(--ash-space-3);\n  font: inherit;\n  letter-spacing: inherit;\n  color: inherit;", "padding-top", "open-empty", LIGHT),
            rule("DC54", ".ash-date-picker__cell[data-tone=\"default\"]", "", "  color: var(--color-slate-700, oklch(37.2% 0.044 257.287));", "  color: var(--color-slate-900, oklch(20.8% 0.042 265.755));",
                    "color", "open-empty", LIGHT),
            rule("DC55", ".ash-date-picker__cell[data-tone=\"disabled\"]", "", "  cursor: not-allowed;", "  cursor: default;", "cursor", "open-minmax", LIGHT),
            rule("DC56", ".ash-date-picker__cell[data-tone=\"disabled\"]", "  cursor: not-allowed;\n", "  color: var(--color-slate-300, oklch(86.9% 0.022 252.894));",
                    "  color: var(--color-slate-500, oklch(55.4% 0.046 257.417));", "color", "open-minmax", LIGHT),
            css("DC57", "today's ring", "  box-shadow: 0 0 0 1px var(--color-sky-400, oklch(74.6% 0.16 232.661));", "  box-shadow: 0 0 0 1px var(--color-sky-500, oklch(68.5% 0.169 237.323));",
                    "box-shadow", "open-current-not-focused", LIGHT),
            rule("DC58", ".ash-date-picker__cell[data-tone=\"selected\"]", "", "  background-color: var(--color-blue-600, oklch(54.6% 0.245 262.881));",
                    "  background-color: var(--color-blue-800, oklch(42.4% 0.199 265.638));", "background-color", "open-selected", LIGHT),
            css("DC59", "a day's hover", ".ash-date-picker__cell[data-tone=\"default\"]:hover {\n    background-color: var(--color-slate-100, oklch(96.8% 0.007 247.896));",
                    ".ash-date-picker__cell[data-tone=\"default\"]:hover {\n    background-color: var(--color-slate-300, oklch(86.9% 0.022 252.894));", "background-color", "open-hover-day", LIGHT),
            css("DC60", "today's hover", ".ash-date-picker__cell[data-tone=\"current\"]:hover {\n    background-color: var(--color-sky-50, oklch(97.7% 0.013 236.62));",
                    ".ash-date-picker__cell[data-tone=\"current\"]:hover {\n    background-color: var(--color-sky-200, oklch(90.1% 0.058 230.902));", "background-color", "open-hover-current", LIGHT),
            css("DC61", "the chosen day's hover", ".ash-date-picker__cell[data-tone=\"selected\"]:hover {\n    background-color: var(--color-blue-700, oklch(48.8% 0.243 264.376));",
                    ".ash-date-picker__cell[data-tone=\"selected\"]:hover {\n    background-color: var(--color-blue-400, oklch(70.7% 0.165 254.624));", "background-color", "open-hover-selected", LIGHT),
            css("DC62", "a focused cell's ring", ".ash-date-picker__cell:not([data-tone=\"disabled\"]):focus {\n  outline-style: none;\n  box-shadow: 0 0 0 2px " + BLUE,
                    ".ash-date-picker__cell:not([data-tone=\"disabled\"]):focus {\n  outline-style: none;\n  box-shadow: 0 0 0 3px " + BLUE, "box-shadow", "open-selected", LIGHT),
            rule("DC63", ".ash-date-picker__cell[data-tone=\"default\"]" + D, "", "  color: var(--color-slate-300, oklch(86.9% 0.022 252.894));", "  color: var(--color-slate-100, oklch(96.8% 0.007 247.896));",
                    "color", "open-empty", DARK),
            rule("DC64", ".ash-date-picker__cell[data-tone=\"disabled\"]" + D, "", "  color: var(--color-slate-600, oklch(44.6% 0.043 257.281));", "  color: var(--color-slate-400, oklch(70.4% 0.04 256.788));",
                    "color", "open-minmax", DARK),
            css("DC65", "today's dark ring", "  box-shadow: 0 0 0 1px var(--color-sky-500, oklch(68.5% 0.169 237.323));", "  box-shadow: 0 0 0 1px var(--color-sky-400, oklch(74.6% 0.16 232.661));",
                    "box-shadow", "open-current-not-focused", DARK),
            css("DC67", "a cell's dark hover", ":hover {\n    background-color: var(--color-slate-700, oklch(37.2% 0.044 257.287));\n  }\n}\n\n/* ---- the Today button",
                    ":hover {\n    background-color: var(--color-slate-500, oklch(55.4% 0.046 257.417));\n  }\n}\n\n/* ---- the Today button", "background-color", "open-hover-day", DARK),
            css("DC68", "Today's space above", "  margin: var(--ash-space-3) 0 0;", "  margin: var(--ash-space-4) 0 0;", "margin-top", "open-empty", LIGHT),
            css("DC69", "Today's padding", "  padding: 0.375rem 0;", "  padding: 0.5rem 0;", "padding-top", "open-empty", LIGHT),
            css("DC70", "Today's color", "  color: var(--color-blue-600, oklch(54.6% 0.245 262.881));\n}\n\n@media", "  color: var(--color-blue-800, oklch(42.4% 0.199 265.638));\n}\n\n@media", "color", "open-empty", LIGHT),
            css("DC71", "Today's hover", ".ash-date-picker__today:hover {\n    background-color: var(--color-blue-50, oklch(97% 0.014 254.604));",
                    ".ash-date-picker__today:hover {\n    background-color: var(--color-blue-200, oklch(88.2% 0.059 254.128));", "background-color", "open-hover-today", LIGHT),
            rule("DC72", ".ash-date-picker__today:focus", "  outline-style: none;\n", "  box-shadow: 0 0 0 2px", "  box-shadow: 0 0 0 3px", "box-shadow", "open-focus-today", LIGHT),
            rule("DC73", ".ash-date-picker__today:disabled", "", "  cursor: not-allowed;", "  cursor: default;", "cursor", "open-future-minimum", LIGHT),
            css("DC74", "a disabled Today keeps the hover fill in light", ".ash-date-picker__today:disabled:hover {\n    background-color: transparent;",
                    ".ash-date-picker__today:disabled:hover {\n    background-color: var(--color-blue-50, oklch(97% 0.014 254.604));", "background-color", "open-future-minimum-hover-today", LIGHT),
            css("DC75", "a disabled Today in dark takes the hover fill", ".ash-date-picker__today:disabled:hover", ".ash-date-picker__today:where(:disabled):hover", "background-color",
                    "open-future-minimum-hover-today", DARK),
            rule("DC76", ".ash-date-picker__today" + D, "", "  color: var(--color-blue-400, oklch(70.7% 0.165 254.624));", "  color: var(--color-blue-200, oklch(88.2% 0.059 254.128));",
                    "color", "open-empty", DARK),
            css("DC77", "Today's dark hover", ".ash-date-picker__today" + D + ":hover {\n    background-color: var(--color-slate-700, oklch(37.2% 0.044 257.287));",
                    ".ash-date-picker__today" + D + ":hover {\n    background-color: var(--color-slate-500, oklch(55.4% 0.046 257.417));", "background-color", "open-hover-today", DARK),
            rule("DC78", ".ash-date-picker__today" + D + ":disabled", "", "  color: var(--color-slate-600, oklch(44.6% 0.043 257.281));", "  color: var(--color-slate-400, oklch(70.4% 0.04 256.788));",
                    "color", "open-future-minimum", DARK));

    /**
     * Stylesheet mutants the harness itself catches before it can measure: it checks that the real input made the state a case asks for, and a stylesheet that changes what the state IS
     * (here, the number of columns the months are laid out in) fails that check, naming it. Such a kill counts when its message names the check.
     */
    private static final Map<String, String> STATE_KILLS = Map.of("DC51", "columns");

    private static String realScript;
    private static String realCss;
    private static final Map<String, List<String>> SCRIPT_PROBLEMS = new LinkedHashMap<>();
    private static final List<String> SCRIPT_CONTROL = new ArrayList<>();
    private static final Map<String, List<String>> STYLE_DIFFERENCES = new LinkedHashMap<>();
    private static final List<String> STYLE_CONTROL = new ArrayList<>();

    private static String mutate(String real, String id, String find, String replace) {
        int first = real.indexOf(find);
        if (first < 0 || real.indexOf(find, first + 1) >= 0) {
            throw new IllegalStateException(id + ": the text to replace must occur exactly once: " + find);
        }
        return real.replace(find, replace);
    }

    /** {@link #mutate}, within the Date Picker's own block of the assembled stylesheet: other components' rules hold some of the same text. */
    private static String mutateCss(String real, String id, String find, String replace) {
        int start = real.indexOf("/* ash-date-picker:");
        if (start < 0) {
            throw new IllegalStateException("the assembled stylesheet does not hold date-picker.css");
        }
        int end = real.indexOf("\n@layer ", start);
        end = end < 0 ? real.length() : end;
        return real.substring(0, start) + mutate(real.substring(start, end), id, find, replace) + real.substring(end);
    }

    private static DatePickerScenarios.Scenario scenario(String name) {
        return DatePickerScenarios.all().stream().filter(s -> s.name().equals(name)).findFirst().orElseThrow(() -> new IllegalStateException("no scenario " + name));
    }

    private static List<String> scriptCheck(ParitySession session, CascadeFixtureServer server, String base, String label, DatePickerScenarios.Scenario s) throws Exception {
        String url = server.registerRaw(DatePickerBrowser.page(false, s.variants(), s.host(), s.form(), s.rtl(), base));
        try (DevToolsSession cdp = DatePickerScenarios.open(session.chrome().executable())) {
            return DatePickerScenarios.unmet(label, s, DatePickerScenarios.run(cdp, url, s, false));
        } catch (IllegalStateException e) {
            // A step could not be driven at all (its target was not there): the scenario failed, and says so by name.
            return List.of(label + " | " + s.name() + " | the scenario could not run: " + e.getMessage());
        }
    }

    /** The legacy measurement of one state in one configuration on the scoped legacy stylesheet, taken once. */
    private static final class Legacy {
        private final Map<String, String> measured = new LinkedHashMap<>();
        private final DevToolsSession cdp;
        private final CascadeFixtureServer server;
        private final String environment;
        private final String base;

        Legacy(DevToolsSession cdp, CascadeFixtureServer server, String environment, String base) {
            this.cdp = cdp;
            this.server = server;
            this.environment = environment;
            this.base = base;
        }

        String of(String config, String caseKey) throws Exception {
            String key = config + " " + caseKey;
            if (!measured.containsKey(key)) {
                String url = server.registerRaw(DatePickerStates.page(List.of(ParityFrames.generated("date-picker-legacy-scoped.css")), ParityConfigs.get(config), true, base, true, environment));
                measured.put(key, DatePickerStates.measure(cdp, url, List.of(DatePickerStates.indexOf(caseKey))));
            }
            return measured.get(key);
        }
    }

    /** Differences in one state between the scoped legacy rendering and the migrated one with the given stylesheet inlined and the script set at {@code currentBase}. */
    private static List<String> differences(DevToolsSession cdp, CascadeFixtureServer server, Legacy legacy, String environment, String css, String config, String caseKey, String currentBase)
            throws Exception {
        int index = DatePickerStates.indexOf(caseKey);
        String url = server.registerRaw(DatePickerStates.page(List.of(), ParityConfigs.get(config), false, currentBase, true, css + "\n" + environment));
        String migrated;
        try {
            migrated = DatePickerStates.measure(cdp, url, List.of(index));
        } catch (IllegalStateException e) {
            // The harness checks, before it measures, that its input made the state the case asks for: a mutation that stops that is a difference too, and names itself.
            return List.of(config + " " + caseKey + " | state | " + e.getMessage());
        }
        boolean form = DatePickerStates.CASES.get(index).form();
        String id = DatePickerStates.id(index) + ":";
        return TextEntryBrowser.differences(config + " " + caseKey, OverlayTailwindFreeTest.comparable(SelectTailwindFreeTest.component(OverlayBrowser.slice(legacy.of(config, caseKey), id), form)),
                OverlayTailwindFreeTest.comparable(SelectTailwindFreeTest.component(OverlayBrowser.slice(migrated, id), form)), new LinkedHashMap<>());
    }

    @BeforeAll
    static void run() throws Exception {
        realScript = OverlayBrowser.script("/META-INF/resources/ashlar/js/date-picker.js").replace("\r\n", "\n");
        realCss = Files.readString(Path.of(System.getProperty("ashlar.css.generated"))).replace("\r\n", "\n");
        ParitySession session = ParitySession.open("date-picker-mutation");
        String environment = ParityFrames.environment(session.generatedDir());
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            String control = server.registerScriptsOverAshlar(Map.of("date-picker.js", realScript));
            for (String name : MUTANTS.stream().map(Mutant::scenario).distinct().toList()) {
                SCRIPT_CONTROL.addAll(scriptCheck(session, server, control, "control", scenario(name)));
            }
            for (Mutant m : MUTANTS) {
                String base = server.registerScriptsOverAshlar(Map.of("date-picker.js", mutate(realScript, m.id(), m.find(), m.replace())));
                SCRIPT_PROBLEMS.put(m.id(), scriptCheck(session, server, base, m.id(), scenario(m.scenario())));
            }
            String legacyBase = server.registerScriptsOverAshlar(Map.of("date-picker.js", DatePickerBrowser.legacyScript()));
            String currentBase = server.ashlarScript("");
            try (DevToolsSession cdp = DatePickerStates.pinned(new DevToolsSession(session.chrome().executable()))) {
                Legacy legacy = new Legacy(cdp, server, environment, legacyBase);
                List<String> targets = new ArrayList<>();
                CSS_MUTANTS.forEach(m -> targets.add(m.config() + " " + m.caseKey()));
                TONE_MUTANTS.forEach(m -> targets.add(LIGHT + " " + m.caseKey()));
                for (String target : targets.stream().distinct().collect(Collectors.toList())) {
                    String[] t = target.split(" ");
                    STYLE_CONTROL.addAll(differences(cdp, server, legacy, environment, realCss, t[0], t[1], currentBase));
                }
                for (ToneMutant m : TONE_MUTANTS) {
                    String base = server.registerScriptsOverAshlar(Map.of("date-picker.js", mutate(realScript, m.id(), m.find(), m.replace())));
                    STYLE_DIFFERENCES.put(m.id(), differences(cdp, server, legacy, environment, realCss, LIGHT, m.caseKey(), base));
                }
                for (CssMutant m : CSS_MUTANTS) {
                    STYLE_DIFFERENCES.put(m.id(), differences(cdp, server, legacy, environment, mutateCss(realCss, m.id(), m.find(), m.replace()), m.config(), m.caseKey(), currentBase));
                }
            }
        }
        SCRIPT_PROBLEMS.forEach((id, p) -> System.out.println("DATE-PICKER-MUTATION " + id + ": " + (p.isEmpty() ? "SURVIVED" : "killed by " + p.size() + " check(s)")));
        STYLE_DIFFERENCES.forEach((id, f) -> System.out.println("DATE-PICKER-MUTATION " + id + ": " + (f.isEmpty() ? "SURVIVED" : "killed by " + f.size() + " difference(s)")));
    }

    @Test
    void everyScriptMutantFailsTheScenarioAimedAtIt() {
        List<String> survivors = new ArrayList<>();
        for (Mutant m : MUTANTS) {
            if (SCRIPT_PROBLEMS.get(m.id()).stream().noneMatch(f -> f.startsWith(m.id() + " | " + m.scenario() + " | "))) {
                survivors.add(m.id() + " (" + m.what() + ") was not caught by " + m.scenario());
            }
        }
        assertEquals(List.of(), survivors);
        assertEquals(MUTANTS.size(), SCRIPT_PROBLEMS.size());
    }

    @Test
    void theUnbrokenScriptServedTheSameWayPassesEveryScenarioTheMutantsAreRunAgainst() {
        assertEquals(List.of(), SCRIPT_CONTROL);
    }

    @Test
    void everyToneAndStylesheetMutantBreaksTheMeasuredPropertyInTheStateAimedAt() {
        Map<String, String> aims = new LinkedHashMap<>();
        TONE_MUTANTS.forEach(m -> aims.put(m.id(), m.property()));
        CSS_MUTANTS.forEach(m -> aims.put(m.id(), m.property()));
        List<String> wrong = new ArrayList<>();
        aims.forEach((id, property) -> {
            if (STYLE_DIFFERENCES.get(id).stream().noneMatch(f -> f.contains(" | " + property + " | ")
                    || (STATE_KILLS.containsKey(id) && f.contains(" | state | ") && f.contains(STATE_KILLS.get(id))))) {
                wrong.add(id + " did not change " + property + "; it changed: " + STYLE_DIFFERENCES.get(id).stream().map(f -> f.length() > 160 ? f.substring(0, 160) : f).limit(6).toList());
            }
        });
        assertEquals(List.of(), wrong);
        assertEquals(aims.size(), TONE_MUTANTS.size() + CSS_MUTANTS.size());
    }

    @Test
    void theUnbrokenStylesheetInlinedTheSameWayDiffersFromTheLegacyRenderingNowhere() {
        assertEquals(List.of(), STYLE_CONTROL.size() > 30 ? STYLE_CONTROL.subList(0, 30) : STYLE_CONTROL);
    }

    @Test
    void everyMutationAppliesToExactlyOnePlace() {
        for (Mutant m : MUTANTS) {
            assertFalse(mutate(realScript, m.id(), m.find(), m.replace()).equals(realScript), m.id());
        }
        for (ToneMutant m : TONE_MUTANTS) {
            assertFalse(mutate(realScript, m.id(), m.find(), m.replace()).equals(realScript), m.id());
        }
        for (CssMutant m : CSS_MUTANTS) {
            assertFalse(mutateCss(realCss, m.id(), m.find(), m.replace()).equals(realCss), m.id());
        }
        assertTrue(MUTANTS.size() >= 36 && TONE_MUTANTS.size() >= 3 && CSS_MUTANTS.size() >= 78);
    }
}
