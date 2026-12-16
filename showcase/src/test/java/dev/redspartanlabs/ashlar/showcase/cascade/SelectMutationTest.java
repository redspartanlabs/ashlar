package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * NEGATIVE CONTROLS for the migrated Select: deliberately broken variants of {@code select.js} and of {@code ashlar.css}, each run in a real browser against the checks that target its fault, and
 * each of which must FAIL them (be "killed") FOR THE INTENDED REASON, naming the scenario or the state aimed at the fault, not merely any failure. The unbroken script and the unbroken
 * stylesheet, served the same way, must pass the same checks: that is what makes each kill a property of the mutation and not of the harness.
 *
 * <p>SCRIPT variants are the real script with one exact text replacement each (applied exactly once, or the suite fails), served as a script set over Ashlar's real scripts and run through the
 * scenarios of {@link SelectScenarios} (the expectations each step states, on the migrated markup, with trusted input): SM1 an Escape is not stopped at the root, SM2 the chevron is not turned,
 * SM3 the menu is not given its open state, SM4 it is not hidden at the end of its exit, SM5 the error is not shown, SM6 aria-invalid is not set (the one thing the invalid look is drawn from
 * now), SM7 a choice does not clear aria-invalid, SM8 the error is not described, SM9 a choice does not hide the error, SM10 a choice does not mark the value as chosen, SM11 clearing does not
 * mark it as the placeholder, SM12 the clear button is not hidden when nothing is chosen, SM13 Enter does not choose, SM14 Tab does not close, SM15 an outside click does not close, SM16 the
 * scroll-bar press guard is gone, SM17 a disabled option can be chosen, SM18 a choice does not tell the hidden select, SM19 the arrows do not wrap, SM20 clearing does not empty the hidden
 * select, SM21 type-ahead does not open the menu, SM22 leaving does not close it, SM23 Home and End do not go to the ends, SM24 a choice does not set the hidden select's value, SM25 opening
 * does not say aria-expanded, SM26 a choice is not announced, SM27 a choice does not change the trigger's text, SM28 a choice does not return focus to the trigger.
 *
 * <p>STYLESHEET variants are the assembled {@code ashlar.css} with one rule of {@code listbox.css} or {@code select.css} broken, inlined in a page with no Tailwind, and compared (in light and in
 * dark) with the scoped legacy rendering exactly as {@link SelectTailwindFreeTest} does; each must produce a difference in the property it breaks, in the state it breaks. The unbroken
 * stylesheet, inlined the same way, must produce none. The motion of the stylesheet is not here: the parity page switches it off, and {@link SelectMotionTest} measures it.
 *
 * <p>The scroll-bar press guard's own text is also mutated and pinned by {@link PickerScrollbarPressTest} (P1 to P6); SM16 here shows the Select's own scenarios notice it as well.
 */
class SelectMutationTest {

    record Mutant(String id, String what, String find, String replace, List<String> scenarios) {
    }

    record CssMutant(String id, String what, String find, String replace, String property, String caseKey, List<String> configs) {
    }

    private static final List<String> LIGHT = List.of("light/none");
    private static final List<String> DARK = List.of("dark/none");
    private static final List<String> BOTH = List.of("light/none", "dark/none");

    static final List<Mutant> MUTANTS = List.of(
            new Mutant("SM1", "an Escape is not stopped at the root", "                    event.stopPropagation();\n                    closeMenu();\n                }\n                return;\n            case \"Tab\":",
                    "                    closeMenu();\n                }\n                return;\n            case \"Tab\":", List.of("escape-closes-the-menu-then-the-popover-then-the-modal", "inside-")),
            new Mutant("SM2", "the chevron is not turned", "        chevron.dataset.state = \"open\";", "        chevron.dataset.state = \"closed\";", List.of("open-and-close-by-click")),
            new Mutant("SM3", "the menu is not given its open state", "        menu.dataset.state = \"open\";", "        menu.dataset.state = \"closed\";", List.of("open-and-close-by-click")),
            new Mutant("SM4", "the menu is not hidden at the end of its exit", "            menu.hidden = true;\n            isClosing = false;", "            isClosing = false;", List.of("open-and-close-by-click")),
            new Mutant("SM5", "the error is not shown", "            errorMessage.hidden = false;", "            errorMessage.hidden = true;", List.of("a-required-select-reports-itself-and-the-error-clears")),
            new Mutant("SM6", "aria-invalid is not set", "        trigger.setAttribute(\"aria-invalid\", \"true\");", "        void 0;", List.of("a-required-select-reports-itself-and-the-error-clears")),
            new Mutant("SM7", "a choice does not clear the invalid state", "        trigger.removeAttribute(\"aria-invalid\");", "        void 0;", List.of("a-required-select-reports-itself-and-the-error-clears")),
            new Mutant("SM8", "the error is not described", "            trigger.setAttribute(\"aria-describedby\", errorMessage.id);", "            void 0;", List.of("a-required-select-reports-itself-and-the-error-clears")),
            new Mutant("SM9", "a choice does not hide the error", "            errorMessage.hidden = true;\n        }\n    }\n\n    function setActiveOption", "        }\n    }\n\n    function setActiveOption",
                    List.of("a-required-select-reports-itself-and-the-error-clears")),
            new Mutant("SM10", "a choice does not mark the value as chosen", "            valueLabel.dataset.state = \"chosen\";", "            valueLabel.dataset.state = \"placeholder\";", List.of("keyboard-navigation-skips-a-disabled-option-and-wraps")),
            new Mutant("SM11", "clearing does not mark the value as the placeholder", "            valueLabel.dataset.state = \"placeholder\";", "            valueLabel.dataset.state = \"chosen\";",
                    List.of("a-clearable-select-clears-and-refills")),
            new Mutant("SM12", "the clear button is not hidden when nothing is chosen", "            clearButton.hidden = !current;", "            clearButton.hidden = false;", List.of("a-clearable-select-clears-and-refills")),
            new Mutant("SM13", "Enter does not choose", "                if (isOpen()) {\n                    selectOption(activeOption);", "                if (isOpen()) {\n                    void 0;", List.of("keyboard-navigation-skips-a-disabled-option-and-wraps")),
            new Mutant("SM14", "Tab does not close", "                if (isOpen()) {\n                    closeMenu();\n                }\n                return;\n            default:",
                    "                if (isOpen()) {\n                    void 0;\n                }\n                return;\n            default:", List.of("tab-closes-the-menu-and-moves-on")),
            new Mutant("SM15", "an outside click does not close", "if (isOpen() && !event.composedPath().includes(root)) {", "if (false) {",
                    List.of("an-outside-click-closes-the-menu-though-its-press-does-not-take-focus")),
            new Mutant("SM16", "the scroll-bar press guard is gone", "if (isOpen() && !isClosing && isScrollbarPress(event, menu)) {", "if (false) {",
                    List.of("scroll-bar-press-in-", "a-press-on-the-menu-padding-is-judged-as-before")),
            new Mutant("SM17", "a disabled option can be chosen", "if (!option || option.getAttribute(\"aria-disabled\") === \"true\") {", "if (!option) {", List.of("a-disabled-option-cannot-be-chosen")),
            new Mutant("SM18", "a choice does not tell the hidden select", "        hiddenSelect.dispatchEvent(new Event(\"change\", { bubbles: true }));\n        updateTriggerLabel();\n        clearError();",
                    "        updateTriggerLabel();\n        clearError();", List.of("mouse-selection-of-an-option")),
            new Mutant("SM19", "the arrows do not wrap", ": (currentIndex + offset + enabled.length) % enabled.length;", ": Math.max(0, Math.min(enabled.length - 1, currentIndex + offset));",
                    List.of("keyboard-navigation-skips-a-disabled-option-and-wraps")),
            new Mutant("SM20", "clearing does not empty the hidden select", "        hiddenSelect.value = \"\";", "        void 0;", List.of("a-clearable-select-clears-and-refills")),
            new Mutant("SM21", "type-ahead does not open the menu", "            if (!isOpen()) {\n                openMenu();\n            }\n            setActiveOption(match);", "            setActiveOption(match);",
                    List.of("type-ahead-opens-and-moves-the-highlight")),
            new Mutant("SM22", "leaving does not close the menu", "if (isOpen() && !root.contains(document.activeElement)) {", "if (false) {", List.of("focus-leaving-by-script-closes-the-menu")),
            new Mutant("SM23", "End does not go to the last option", "        setActiveOption(toStart ? enabled[0] : enabled[enabled.length - 1]);", "        setActiveOption(enabled[0]);",
                    List.of("keyboard-navigation-skips-a-disabled-option-and-wraps")),
            new Mutant("SM24", "a choice does not set the hidden select's value", "        hiddenSelect.value = option.dataset.selectOptionValue;", "        void 0;", List.of("mouse-selection-of-an-option")),
            new Mutant("SM25", "opening does not say aria-expanded", "        trigger.setAttribute(\"aria-expanded\", \"true\");", "        trigger.setAttribute(\"aria-expanded\", \"false\");",
                    List.of("open-and-close-by-click")),
            new Mutant("SM26", "a choice is not announced", "        announce(`${optionLabel(option)} selected`);", "        void 0;", List.of("keyboard-navigation-skips-a-disabled-option-and-wraps")),
            new Mutant("SM27", "a choice does not change the trigger's text", "            valueLabel.textContent = optionLabel(current);", "            void 0;", List.of("mouse-selection-of-an-option")),
            new Mutant("SM28", "a choice does not return focus to the trigger", "        closeMenu();\n        trigger.focus();\n    }\n\n    function clearSelection", "        closeMenu();\n    }\n\n    function clearSelection",
                    List.of("mouse-selection-of-an-option")));

    /**
     * The opening of the Select trigger's rule and of its clear button's rule, as the assembled stylesheet has them. A stylesheet mutant whose text is only a few declarations long must
     * start at the selector: {@code date-picker.css} has the same declarations in its own trigger and clear-button rules, so without the selector the text is not the Select's alone.
     */
    private static final String TRIGGER_RULE = ".ash-select__trigger {\n  appearance: button;\n  display: flex;\n  align-items: center;\n  justify-content: space-between;\n  gap: 0.5rem;\n";
    private static final String CLEAR_RULE = ".ash-select__clear {\n  appearance: button;\n  position: absolute;\n  top: 0;\n  right: 0.25rem;\n  bottom: 0;\n  display: flex;\n  align-items: center;\n  margin: 0;\n  border: 0 solid;\n";

    static final List<CssMutant> CSS_MUTANTS = List.of(
            new CssMutant("SC1", "an invalid field's dark hover is red-600, not the legacy red-400",
                    ".ash-select__trigger:where([data-theme=\"dark\"], [data-theme=\"dark\"] *)[aria-invalid=\"true\"]:hover {\n    border-color: var(--ash-field-invalid-hover, var(--color-red-400, oklch(70.4% 0.191 22.216)));",
                    ".ash-select__trigger:where([data-theme=\"dark\"], [data-theme=\"dark\"] *)[aria-invalid=\"true\"]:hover {\n    border-color: var(--ash-field-invalid-hover, var(--color-red-600, oklch(57.7% 0.245 27.325)));",
                    "border-top-color", "invalid-hover", DARK),
            new CssMutant("SC2", "a clearable trigger's room for the clear button is 2.25rem", ".ash-select__trigger--clearable {\n  padding-right: 2rem;", ".ash-select__trigger--clearable {\n  padding-right: 2.25rem;",
                    "padding-right", "rest-clearable-empty", LIGHT),
            new CssMutant("SC3", "the trigger is not a flex row", ".ash-select__trigger {\n  appearance: button;\n  display: flex;", ".ash-select__trigger {\n  appearance: button;\n  display: block;", "display", "rest-basic", LIGHT),
            new CssMutant("SC4", "the gap between value and chevron is 0.75rem", "  gap: 0.5rem;\n  text-align: left;\n  font-size: inherit;", "  gap: 0.75rem;\n  text-align: left;\n  font-size: inherit;", "column-gap", "rest-basic", LIGHT),
            new CssMutant("SC5", "the trigger's text is centered", TRIGGER_RULE + "  text-align: left;", TRIGGER_RULE + "  text-align: center;", "text-align", "rest-basic", LIGHT),
            new CssMutant("SC6", "the trigger's text is 0.875rem, as the other fields'", TRIGGER_RULE + "  text-align: left;\n  font-size: inherit;\n  line-height: inherit;\n}", TRIGGER_RULE + "  text-align: left;\n  font-size: 0.875rem;\n  line-height: inherit;\n}", "font-size", "rest-basic", LIGHT),
            new CssMutant("SC7", "the placeholder is slate-600 in light", ".ash-select__value[data-state=\"placeholder\"] {\n  color: var(--color-slate-400, oklch(70.4% 0.04 256.788));",
                    ".ash-select__value[data-state=\"placeholder\"] {\n  color: var(--color-slate-600, oklch(44.6% 0.043 257.281));", "color", "rest-basic", LIGHT),
            new CssMutant("SC8", "the placeholder is slate-300 in dark", ".ash-select__value[data-state=\"placeholder\"]:where([data-theme=\"dark\"], [data-theme=\"dark\"] *) {\n  color: var(--color-slate-500, oklch(55.4% 0.046 257.417));",
                    ".ash-select__value[data-state=\"placeholder\"]:where([data-theme=\"dark\"], [data-theme=\"dark\"] *) {\n  color: var(--color-slate-300, oklch(86.9% 0.022 252.894));", "color", "rest-basic", DARK),
            new CssMutant("SC9", "a long value is not clipped", ".ash-select__value {\n  overflow: hidden;", ".ash-select__value {\n  overflow: visible;", "overflow-x", "rest-long-selected", LIGHT),
            new CssMutant("SC10", "a long value wraps", "  text-overflow: ellipsis;\n  white-space: nowrap;\n}\n\n.ash-select__value[data-state=\"placeholder\"] {",
                    "  text-overflow: ellipsis;\n  white-space: normal;\n}\n\n.ash-select__value[data-state=\"placeholder\"] {", "white-space", "rest-long-selected", LIGHT),
            new CssMutant("SC11", "the chevron shrinks", ".ash-select__chevron {\n  flex-shrink: 0;", ".ash-select__chevron {\n  flex-shrink: 1;", "flex-shrink", "rest-basic", LIGHT),
            new CssMutant("SC12", "the chevron is slate-600 in light", ".ash-select__chevron {\n  flex-shrink: 0;\n  color: var(--color-slate-400, oklch(70.4% 0.04 256.788));",
                    ".ash-select__chevron {\n  flex-shrink: 0;\n  color: var(--color-slate-600, oklch(44.6% 0.043 257.281));", "color", "rest-basic", LIGHT),
            new CssMutant("SC13", "the chevron is slate-300 in dark", ".ash-select__chevron:where([data-theme=\"dark\"], [data-theme=\"dark\"] *) {\n  color: var(--color-slate-500, oklch(55.4% 0.046 257.417));",
                    ".ash-select__chevron:where([data-theme=\"dark\"], [data-theme=\"dark\"] *) {\n  color: var(--color-slate-300, oklch(86.9% 0.022 252.894));", "color", "rest-basic", DARK),
            new CssMutant("SC14", "the chevron is not turned over", ".ash-select__chevron[data-state=\"open\"] {\n  rotate: 180deg;", ".ash-select__chevron[data-state=\"open\"] {\n  rotate: 0deg;", "rotate", "open-basic", LIGHT),
            new CssMutant("SC15", "the clear button is 0.5rem from the edge", ".ash-select__clear {\n  appearance: button;\n  position: absolute;\n  top: 0;\n  right: 0.25rem;", ".ash-select__clear {\n  appearance: button;\n  position: absolute;\n  top: 0;\n  right: 0.5rem;", "right", "rest-clearable-selected", LIGHT),
            new CssMutant("SC16", "the clear button's side padding is 0.5rem", CLEAR_RULE + "  border-radius: 0.25rem;\n  background-color: transparent;\n  padding: 0 0.25rem;\n  font: inherit;", CLEAR_RULE + "  border-radius: 0.25rem;\n  background-color: transparent;\n  padding: 0 0.5rem;\n  font: inherit;", "padding-left", "rest-clearable-selected", LIGHT),
            new CssMutant("SC17", "the clear button is slate-700 in light",
                    "  letter-spacing: inherit;\n  color: var(--color-slate-400, oklch(70.4% 0.04 256.788));\n}\n\n.ash-select__clear[hidden] {",
                    "  letter-spacing: inherit;\n  color: var(--color-slate-700, oklch(37.2% 0.044 257.287));\n}\n\n.ash-select__clear[hidden] {", "color", "rest-clearable-selected", LIGHT),
            new CssMutant("SC18", "the hidden clear button is displayed", ".ash-select__clear[hidden] {\n  display: none;", ".ash-select__clear[hidden] {\n  display: flex;", "display", "rest-clearable-empty", LIGHT),
            new CssMutant("SC19", "the clear button's hover color is slate-900", "  .ash-select__clear:hover {\n    color: var(--color-slate-600, oklch(44.6% 0.043 257.281));",
                    "  .ash-select__clear:hover {\n    color: var(--color-slate-900, oklch(20.8% 0.042 265.755));", "color", "hover-clear", LIGHT),
            new CssMutant("SC20", "the clear button's focus ring is 3px", ".ash-select__clear:focus-visible {\n  box-shadow: 0 0 0 2px", ".ash-select__clear:focus-visible {\n  box-shadow: 0 0 0 3px", "box-shadow", "focus-clear", LIGHT),
            new CssMutant("SC21", "a disabled clear button is 0.6 opaque", ".ash-select__clear:disabled {\n  opacity: 0.4;", ".ash-select__clear:disabled {\n  opacity: 0.6;", "opacity", "rest-clearable-disabled", LIGHT),
            new CssMutant("SC22", "the clear button is slate-300 in dark", ".ash-select__clear:where([data-theme=\"dark\"], [data-theme=\"dark\"] *) {\n  color: var(--color-slate-500, oklch(55.4% 0.046 257.417));",
                    ".ash-select__clear:where([data-theme=\"dark\"], [data-theme=\"dark\"] *) {\n  color: var(--color-slate-300, oklch(86.9% 0.022 252.894));", "color", "rest-clearable-selected", DARK),
            new CssMutant("SC23", "the hidden error paragraph is displayed", ".ash-select .ash-field__error[hidden] {\n  display: none;", ".ash-select .ash-field__error[hidden] {\n  display: block;", "display", "rest-required", LIGHT),
            new CssMutant("SC24", "the clear button's corners are 0.5rem", CLEAR_RULE + "  border-radius: 0.25rem;\n  background-color: transparent;\n  padding: 0 0.25rem;",
                    CLEAR_RULE + "  border-radius: 0.5rem;\n  background-color: transparent;\n  padding: 0 0.25rem;", "border-top-left-radius", "rest-clearable-selected", LIGHT),
            new CssMutant("SC41", "a long value is clipped without an ellipsis", ".ash-select__value {\n  overflow: hidden;\n  text-overflow: ellipsis;", ".ash-select__value {\n  overflow: hidden;\n  text-overflow: clip;",
                    "text-overflow", "rest-long-selected", LIGHT),
            new CssMutant("SC42", "a long label is clipped without an ellipsis", "  text-overflow: ellipsis;\n  white-space: nowrap;\n}\n\n.ash-listbox__check", "  text-overflow: clip;\n  white-space: nowrap;\n}\n\n.ash-listbox__check",
                    "text-overflow", "open-scroll-last", LIGHT),
            new CssMutant("SC39", "the trigger is not given a button's appearance", ".ash-select__trigger {\n  appearance: button;", ".ash-select__trigger {\n  appearance: auto;", "appearance", "rest-basic", LIGHT),
            new CssMutant("SC40", "the clear button is not given a button's appearance", ".ash-select__clear {\n  appearance: button;", ".ash-select__clear {\n  appearance: auto;", "appearance", "rest-clearable-selected", LIGHT),
            new CssMutant("SC25", "the clear button's dark hover color is slate-600",
                    "  .ash-select__clear:where([data-theme=\"dark\"], [data-theme=\"dark\"] *):hover {\n    color: var(--color-slate-300, oklch(86.9% 0.022 252.894));",
                    "  .ash-select__clear:where([data-theme=\"dark\"], [data-theme=\"dark\"] *):hover {\n    color: var(--color-slate-600, oklch(44.6% 0.043 257.281));", "color", "hover-clear", DARK),
            // listbox.css is reused unchanged: these show that the Select's own states notice a broken list rule.
            new CssMutant("SC26", "the open list is not opaque", ".ash-listbox[data-state=\"open\"] {\n  opacity: 1;", ".ash-listbox[data-state=\"open\"] {\n  opacity: 0.9;", "opacity", "open-basic", LIGHT),
            new CssMutant("SC27", "the closed list is displayed", ".ash-listbox[hidden] {\n  display: none;", ".ash-listbox[hidden] {\n  display: block;", "display", "rest-basic", LIGHT),
            new CssMutant("SC28", "the list is shorter", "  max-height: 16rem;\n  overflow: auto;\n  list-style: none;", "  max-height: 15rem;\n  overflow: auto;\n  list-style: none;", "max-height", "open-scroll-last", LIGHT),
            new CssMutant("SC29", "a hovering pointer no longer changes an option", "    background-color: var(--ash-listbox-option-bg-hover);", "    background-color: transparent;", "background-color", "open-hover-option-then-key", LIGHT),
            new CssMutant("SC30", "a disabled option does not say not-allowed", "  cursor: not-allowed;\n  --ash-listbox-option-fg: var(--color-slate-300", "  cursor: pointer;\n  --ash-listbox-option-fg: var(--color-slate-300", "cursor",
                    "open-hover-disabled-option", LIGHT),
            new CssMutant("SC31", "the selected option is not semibold", "  font-weight: var(--font-weight-semibold, 600);\n}\n\n.ash-listbox__option[data-active", "  font-weight: 400;\n}\n\n.ash-listbox__option[data-active", "font-weight",
                    "open-selected", LIGHT),
            new CssMutant("SC32", "the check mark is not shown on the selected option", ".ash-listbox__option[aria-selected=\"true\"] .ash-listbox__check {\n  display: inline-flex;",
                    ".ash-listbox__option[aria-selected=\"true\"] .ash-listbox__check {\n  display: none;", "display", "open-selected", LIGHT),
            new CssMutant("SC33", "the active option has no background", ".ash-listbox__option[data-active=\"true\"] {\n  background-color: var(--ash-listbox-option-bg-active);",
                    ".ash-listbox__option[data-active=\"true\"] {\n  background-color: transparent;", "background-color", "open-basic", LIGHT),
            new CssMutant("SC34", "an option's dark text is the light one", ".ash-listbox__option:where([data-theme=\"dark\"], [data-theme=\"dark\"] *) {\n  --ash-listbox-option-fg: var(--color-slate-200, oklch(92.9% 0.013 255.508));",
                    ".ash-listbox__option:where([data-theme=\"dark\"], [data-theme=\"dark\"] *) {\n  --ash-listbox-option-fg: var(--color-slate-700, oklch(37.2% 0.044 257.287));", "color", "open-basic", DARK),
            new CssMutant("SC35", "the list has no ring", "  box-shadow: 0 0 0 1px var(--ash-listbox-ring), var(--ash-listbox-shadow);", "  box-shadow: var(--ash-listbox-shadow);", "box-shadow", "open-basic", LIGHT),
            new CssMutant("SC36", "the list's dark background is darker", "  --ash-listbox-bg: var(--color-slate-800, oklch(27.9% 0.041 260.031));", "  --ash-listbox-bg: var(--color-slate-900, oklch(20.8% 0.042 265.755));",
                    "background-color", "open-basic", DARK),
            new CssMutant("SC37", "the list is below the overlay band's neighbors", "  position: absolute;\n  z-index: 10;\n  margin: 0;", "  position: absolute;\n  z-index: 5;\n  margin: 0;", "z-index", "open-basic", LIGHT),
            new CssMutant("SC38", "a long label wraps instead of being truncated", "  text-overflow: ellipsis;\n  white-space: nowrap;\n}\n\n.ash-listbox__check", "  text-overflow: ellipsis;\n  white-space: normal;\n}\n\n.ash-listbox__check",
                    "white-space", "open-scroll-last", LIGHT));

    /** What each script mutant must be caught FOR: text that at least one of its failures contains, naming a scenario aimed at its fault. */
    static final Map<String, List<String>> REASONS = Map.ofEntries(
            Map.entry("SM1", List.of("SM1 | escape-closes-the-menu-then-the-popover-then-the-modal")),
            Map.entry("SM2", List.of("SM2 | open-and-close-by-click")),
            Map.entry("SM3", List.of("SM3 | open-and-close-by-click")),
            Map.entry("SM4", List.of("SM4 | open-and-close-by-click")),
            Map.entry("SM5", List.of("SM5 | a-required-select-reports-itself-and-the-error-clears")),
            Map.entry("SM6", List.of("SM6 | a-required-select-reports-itself-and-the-error-clears")),
            Map.entry("SM7", List.of("SM7 | a-required-select-reports-itself-and-the-error-clears")),
            Map.entry("SM8", List.of("SM8 | a-required-select-reports-itself-and-the-error-clears")),
            Map.entry("SM9", List.of("SM9 | a-required-select-reports-itself-and-the-error-clears")),
            Map.entry("SM10", List.of("SM10 | keyboard-navigation-skips-a-disabled-option-and-wraps")),
            Map.entry("SM11", List.of("SM11 | a-clearable-select-clears-and-refills")),
            Map.entry("SM12", List.of("SM12 | a-clearable-select-clears-and-refills")),
            Map.entry("SM13", List.of("SM13 | keyboard-navigation-skips-a-disabled-option-and-wraps")),
            Map.entry("SM14", List.of("SM14 | tab-closes-the-menu-and-moves-on")),
            Map.entry("SM15", List.of("SM15 | an-outside-click-closes-the-menu-though-its-press-does-not-take-focus")),
            Map.entry("SM16", List.of("SM16 | scroll-bar-press-in-")),
            Map.entry("SM17", List.of("SM17 | a-disabled-option-cannot-be-chosen")),
            Map.entry("SM18", List.of("SM18 | mouse-selection-of-an-option")),
            Map.entry("SM19", List.of("SM19 | keyboard-navigation-skips-a-disabled-option-and-wraps")),
            Map.entry("SM20", List.of("SM20 | a-clearable-select-clears-and-refills")),
            Map.entry("SM21", List.of("SM21 | type-ahead-opens-and-moves-the-highlight")),
            Map.entry("SM22", List.of("SM22 | focus-leaving-by-script-closes-the-menu")),
            Map.entry("SM23", List.of("SM23 | keyboard-navigation-skips-a-disabled-option-and-wraps")),
            Map.entry("SM24", List.of("SM24 | mouse-selection-of-an-option")),
            Map.entry("SM25", List.of("SM25 | open-and-close-by-click")),
            Map.entry("SM26", List.of("SM26 | keyboard-navigation-skips-a-disabled-option-and-wraps")),
            Map.entry("SM27", List.of("SM27 | mouse-selection-of-an-option")),
            Map.entry("SM28", List.of("SM28 | mouse-selection-of-an-option")));

    /**
     * Scenarios the shared ones do not hold, run here only (the frozen legacy transcripts and their 275 steps are Commit 1's, and stay as they were): each is run against the frozen legacy
     * script and markup as well, as a control, so what the mutants are held to is what the legacy did. None is needed yet: no script mutant above survived the shared scenarios.
     */
    static final List<SelectScenarios.Scenario> EXTRA = List.of();

    private static String realScript;
    private static String realCss;
    private static final Map<String, List<String>> SCRIPT_PROBLEMS = new LinkedHashMap<>();
    private static final List<String> SCRIPT_CONTROL = new ArrayList<>();
    private static final List<String> LEGACY_CONTROL = new ArrayList<>();
    private static final Map<String, List<String>> CSS_DIFFERENCES = new LinkedHashMap<>();
    private static final List<String> CSS_CONTROL = new ArrayList<>();

    private static String mutate(String real, String id, String find, String replace) {
        int first = real.indexOf(find);
        if (first < 0 || real.indexOf(find, first + 1) >= 0) {
            throw new IllegalStateException(id + ": the text to replace must occur exactly once: " + find);
        }
        return real.replace(find, replace);
    }

    /** The chosen scenarios: each prefix must name at least one scenario. */
    private static List<SelectScenarios.Scenario> scenarios(List<String> prefixes) {
        List<SelectScenarios.Scenario> chosen = new ArrayList<>();
        List<SelectScenarios.Scenario> known = new ArrayList<>(SelectScenarios.everything());
        known.addAll(EXTRA);
        for (String prefix : prefixes) {
            List<SelectScenarios.Scenario> found = known.stream().filter(s -> s.name().startsWith(prefix)).toList();
            if (found.isEmpty()) {
                throw new IllegalStateException("a scenario must start with '" + prefix + "'");
            }
            found.stream().filter(s -> !chosen.contains(s)).forEach(chosen::add);
        }
        return chosen;
    }

    /** The problems of the given scenarios, each in a fresh browser (the one with classic scroll bars where the scenario wants it), with the page loading the script set at {@code base}. */
    private static List<String> scriptChecks(ParitySession session, CascadeFixtureServer server, String base, String label, List<SelectScenarios.Scenario> scenarios) throws Exception {
        return scriptChecks(session, server, base, label, scenarios, false);
    }

    private static List<String> scriptChecks(ParitySession session, CascadeFixtureServer server, String base, String label, List<SelectScenarios.Scenario> scenarios, boolean legacyRendering)
            throws Exception {
        List<String> problems = new ArrayList<>();
        for (SelectScenarios.Scenario s : scenarios) {
            String url = server.registerRaw(SelectBrowser.page(legacyRendering, s.variant(), s.host(), s.form(), s.rtl(), base));
            try (DevToolsSession cdp = SelectScenarios.open(s.classic(), session.chrome().executable())) {
                problems.addAll(SelectScenarios.unmet(label, s, SelectScenarios.run(cdp, url, s, false)));
            } catch (IllegalStateException e) {
                // The trigger could not be driven at all (a step's target was not there): the scenario failed, and says so by name.
                problems.add(label + " | " + s.name() + " | the scenario could not run: " + e.getMessage());
            }
        }
        return problems;
    }

    /** Differences between the scoped legacy rendering and the migrated one whose stylesheet is {@code css}, inlined, in one configuration. */
    private static List<String> cssDifferences(DevToolsSession cdp, CascadeFixtureServer server, String environment, String css, String configId, String legacyBase, String currentBase)
            throws Exception {
        ParityConfigs.Config config = ParityConfigs.get(configId);
        String legacy = SelectParityTest.measure(cdp, server.registerRaw(SelectStates.page(List.of(ParityFrames.generated("select-legacy-scoped.css")), config, true, legacyBase, true, environment)));
        String migrated;
        List<String> found = new ArrayList<>();
        try {
            migrated = SelectParityTest.measure(cdp, server.registerRaw(SelectStates.page(List.of(), config, false, currentBase, true, css + "\n" + environment)));
        } catch (IllegalStateException e) {
            // The harness checks, before it measures, that its input made the state a case asks for. A stylesheet that draws the closed menu stops that (the menu is rendered while the
            // input says it is closed): that IS the difference, in the display of the menu, and is reported as one.
            String message = String.valueOf(e.getMessage());
            int at = message.indexOf("state of ");
            if (at < 0 || !message.contains("\"open\":true")) {
                throw e;
            }
            found.add(configId + " " + message.substring(at + 9, message.indexOf(':', at)) + " | display | the menu is drawn although the input says it is closed: " + message);
            return found;
        }
        for (int i = 0; i < SelectStates.CASES.size(); i++) {
            SelectStates.Case c = SelectStates.CASES.get(i);
            String id = SelectStates.id(i) + ":";
            found.addAll(TextEntryBrowser.differences(configId + " " + c.key(), OverlayTailwindFreeTest.comparable(SelectTailwindFreeTest.component(OverlayBrowser.slice(legacy, id), c.form())),
                    OverlayTailwindFreeTest.comparable(SelectTailwindFreeTest.component(OverlayBrowser.slice(migrated, id), c.form())), new LinkedHashMap<>()));
        }
        return found;
    }

    @BeforeAll
    static void run() throws Exception {
        realScript = OverlayBrowser.script("/META-INF/resources/ashlar/js/select.js");
        realCss = Files.readString(Path.of(System.getProperty("ashlar.css.generated"))).replace("\r\n", "\n");
        List<SelectScenarios.Scenario> all = scenarios(MUTANTS.stream().flatMap(m -> m.scenarios().stream()).distinct().toList());
        ParitySession session = ParitySession.open("select-mutation");
        String environment = ParityFrames.environment(session.generatedDir());
        try (CascadeFixtureServer server = new CascadeFixtureServer(session.generatedDir())) {
            String control = server.registerScriptsOverAshlar(Map.of("select.js", realScript));
            SCRIPT_CONTROL.addAll(scriptChecks(session, server, control, "control", all));
            // The extra scenarios of the frozen legacy script on the frozen legacy markup, as a control of what they ask for: the legacy met them too.
            String legacyScript = server.registerScriptsOverAshlar(Map.of("select.js", SelectBrowser.resource("/parity/select/select-legacy.js")));
            LEGACY_CONTROL.addAll(scriptChecks(session, server, legacyScript, "legacy control", EXTRA, true));
            for (Mutant m : MUTANTS) {
                String base = server.registerScriptsOverAshlar(Map.of("select.js", mutate(realScript, m.id(), m.find(), m.replace())));
                SCRIPT_PROBLEMS.put(m.id(), scriptChecks(session, server, base, m.id(), scenarios(m.scenarios())));
            }
            String legacyBase = server.registerScriptsOverAshlar(Map.of("select.js", SelectBrowser.resource("/parity/select/select-legacy.js")));
            String currentBase = server.ashlarScript("");
            try (DevToolsSession cdp = new DevToolsSession(session.chrome().executable())) {
                OverlayBrowser.viewport(cdp, 1000, 900);
                for (String configId : BOTH) {
                    CSS_CONTROL.addAll(cssDifferences(cdp, server, environment, realCss, configId, legacyBase, currentBase));
                }
                for (CssMutant m : CSS_MUTANTS) {
                    String broken = mutate(realCss, m.id(), m.find(), m.replace());
                    List<String> found = new ArrayList<>();
                    for (String configId : m.configs()) {
                        found.addAll(cssDifferences(cdp, server, environment, broken, configId, legacyBase, currentBase));
                    }
                    CSS_DIFFERENCES.put(m.id(), found);
                }
            }
        }
        SCRIPT_PROBLEMS.forEach((id, problems) -> System.out.println("SELECT-MUTATION " + id + ": " + (problems.isEmpty() ? "SURVIVED" : "killed by " + problems.size() + " check(s)")));
        CSS_DIFFERENCES.forEach((id, found) -> System.out.println("SELECT-MUTATION " + id + ": " + (found.isEmpty() ? "SURVIVED" : "killed by " + found.size() + " difference(s)")));
    }

    @Test
    void everyScriptMutantFailsForItsIntendedReason() {
        assertEquals(Set.copyOf(MUTANTS.stream().map(Mutant::id).toList()), REASONS.keySet(), "a reason for every mutant, and no other");
        List<String> wrong = new ArrayList<>();
        for (Mutant m : MUTANTS) {
            for (String reason : REASONS.get(m.id())) {
                if (SCRIPT_PROBLEMS.get(m.id()).stream().noneMatch(f -> f.contains(reason))) {
                    wrong.add(m.id() + " was not caught by the scenario aimed at it (" + reason + "); its failures: " + SCRIPT_PROBLEMS.get(m.id()).stream().map(f -> f.lines().findFirst().orElse("")).toList());
                }
            }
        }
        assertEquals(List.of(), wrong);
    }

    @Test
    void everyScriptMutantIsKilled() {
        List<String> survivors = SCRIPT_PROBLEMS.entrySet().stream().filter(e -> e.getValue().isEmpty()).map(Map.Entry::getKey).toList();
        assertEquals(List.of(), survivors, "script mutants that no scenario caught");
        assertEquals(MUTANTS.size(), SCRIPT_PROBLEMS.size());
    }

    @Test
    void theUnbrokenScriptServedTheSameWayPassesEveryScenarioTheMutantsAreRunAgainst() {
        assertEquals(List.of(), SCRIPT_CONTROL);
    }

    @Test
    void theScenariosOfThisSuiteAreMetByTheFrozenLegacyToo() {
        assertEquals(List.of(), LEGACY_CONTROL);
    }

    @Test
    void everyStylesheetMutantBreaksTheMeasuredPropertyInTheStateItBreaks() {
        List<String> wrong = new ArrayList<>();
        for (CssMutant m : CSS_MUTANTS) {
            boolean met = CSS_DIFFERENCES.get(m.id()).stream().anyMatch(f -> f.contains(m.caseKey()) && f.contains(" | " + m.property() + " | "));
            if (!met) {
                wrong.add(m.id() + " (" + m.what() + ") did not change " + m.property() + " in " + m.caseKey() + "; it changed: "
                        + CSS_DIFFERENCES.get(m.id()).stream().map(f -> f.length() > 160 ? f.substring(0, 160) : f).limit(6).toList());
            }
        }
        assertEquals(List.of(), wrong);
    }

    @Test
    void theUnbrokenStylesheetInlinedTheSameWayDiffersFromTheLegacyRenderingNowhere() {
        assertEquals(List.of(), CSS_CONTROL.size() > 30 ? CSS_CONTROL.subList(0, 30) : CSS_CONTROL);
    }

    @Test
    void everyMutationAppliesToExactlyOnePlace() {
        for (Mutant m : MUTANTS) {
            assertFalse(mutate(realScript, m.id(), m.find(), m.replace()).equals(realScript), m.id());
        }
        for (CssMutant m : CSS_MUTANTS) {
            assertFalse(mutate(realCss, m.id(), m.find(), m.replace()).equals(realCss), m.id());
        }
        assertTrue(CSS_MUTANTS.size() >= 42 && MUTANTS.size() >= 28);
    }
}
