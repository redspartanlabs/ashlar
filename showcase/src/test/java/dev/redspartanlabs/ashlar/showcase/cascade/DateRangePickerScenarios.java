package dev.redspartanlabs.ashlar.showcase.cascade;

import java.util.List;

/**
 * What a Date Range Picker does, as scenarios of trusted input and expectations of the snapshot ({@link DatePickerBrowser#SCRIPT} for each picker, {@link DateRangePickerBrowser#SNAPSHOT_EXTENSION}
 * for the range). The picker's own behavior (the calendar, its views, its keys) is {@link DatePickerScenarios}'s; these are the responsibilities of the RANGE:
 *
 * <ul>
 *   <li>each picker's limits follow the other's value (and the application's own, which the script's first act is found to discard on one side each: D1);</li>
 *   <li>a range that arrives backwards is reported and refused; the same day is a range; an empty endpoint is not an order error;</li>
 *   <li>required, disabled, help, the legend and the error's wiring (D2, D4); form reset (D3); the order of events (a {@code change} reaches the fieldset after the range has updated);</li>
 *   <li>two ranges on one page; the keyboard and focus order across the two pickers.</li>
 * </ul>
 *
 * <p>Picker numbers in a snapshot follow the document: the first range's start is unprefixed and its end {@code 2:}; a second range's start is {@code 3:} and its end {@code 4:}. The range's own
 * tokens are prefixed {@code 1r:} and {@code 2r:}. The suites' expectations are met by the frozen legacy rendering, which they were written from; a finding marked "legacy limitation" is what the
 * legacy did, recorded, and is NOT something the migration changes.
 */
final class DateRangePickerScenarios {

    private DateRangePickerScenarios() {
    }

    private static DatePickerScenarios.Step s(String action, String... expect) {
        return new DatePickerScenarios.Step(action, List.of(expect));
    }

    private static DatePickerScenarios.Scenario sc(String name, boolean form, List<String> variants, DatePickerScenarios.Step... steps) {
        return new DatePickerScenarios.Scenario(name, variants, "page", form, false, List.of(steps));
    }

    private static DatePickerScenarios.Scenario one(String name, String variant, boolean form, DatePickerScenarios.Step... steps) {
        return sc(name, form, List.of(variant), steps);
    }

    static final String START = "#c1s-trigger";
    static final String END = "#c1e-trigger";
    private static final String START_CLEAR = "#c1s-trigger ~ [data-date-picker-clear]";
    private static final String END_CLEAR = "#c1e-trigger ~ [data-date-picker-clear]";

    /** A day's button in a picker's calendar: {@code picker} is "s" or "e", {@code instance} the range's number. */
    static String cell(int instance, String picker, int n) {
        return "#c" + instance + picker + "-panel [data-date-picker-days] > button:nth-of-type(" + n + ")";
    }

    static List<DatePickerScenarios.Scenario> all() {
        return List.of(
                one("an-empty-range-starts-unconstrained", "range", false,
                        s("none", "val=-", "2:val=-", "min=-", "max=-", "2:min=-", "2:max=-", "text=Select a date", "2:text=Select a date", "1r:legend=Trip", "1r:desc=-",
                                "1r:disabled=false", "1r:err=-", "1r:role=alert", "rangeerr=-", "panel=none", "2:panel=none")),
                one("a-range-with-both-dates-limits-each-calendar-by-the-other", "rangeselected", false,
                        s("none", "val=2026-12-08", "2:val=2026-12-18", "min=-", "max=2026-12-18", "2:min=2026-12-08", "2:max=-", "rangeerr=-"),
                        s("click|" + START, "panel=shown", "off=19-31", "2:panel=none"),
                        s("key|Escape", "panel=none", "focus=c1s-trigger"),
                        s("click|" + END, "2:panel=shown", "2:off=1-7", "panel=none")),
                one("choosing-and-clearing-moves-the-limits", "range", false,
                        s("click|" + START, "panel=shown", "off=-"),
                        s("click|" + cell(1, "s", 10), "val=2026-12-10", "2:min=2026-12-10", "min=-", "max=-", "changes=1", "panel=none"),
                        s("click|" + END, "2:panel=shown", "2:off=1-9"),
                        s("hclick|" + cell(1, "e", 12), "2:val=2026-12-12", "max=2026-12-12", "2:min=2026-12-10", "rangeerr=-", "changes=2"),
                        s("click|" + START_CLEAR, "val=-", "2:min=-", "max=2026-12-12", "2:val=2026-12-12", "changes=3", "focus=c1s-trigger"),
                        s("click|" + END_CLEAR, "2:val=-", "max=-", "min=-", "2:min=-", "changes=4")),
                one("the-same-day-is-a-valid-range", "rangesameday", true,
                        s("none", "val=2026-12-10", "2:val=2026-12-10", "max=2026-12-10", "2:min=2026-12-10", "rangeerr=-", "1r:err=-"),
                        s("click|#submit", "rangeerr=-", "invalids=0", "focus=submit")),
                one("a-range-that-arrives-backwards-is-reported-and-refused", "rangebackwards", true,
                        s("none", "rangeerr=shown:End date must be on or after the start date.", "1r:err=shown:End date must be on or after the start date.", "val=2026-12-18", "2:val=2026-12-08",
                                "1r:help=Both days count.", "panel=none"),
                        s("click|#submit", "rangeerr=shown:End date must be on or after the start date.", "focus=c1e-trigger", "invalids=0"),
                        s("click|" + END_CLEAR, "rangeerr=-", "2:val=-", "max=-", "val=2026-12-18")),
                one("a-required-range-reports-each-picker-and-not-the-range", "rangerequired", true,
                        s("click|#submit", "err=shown:Please select a date.", "2:err=shown:Please select a date.", "inv=true", "2:inv=true", "rangeerr=-"),
                        s("click|" + START),
                        s("key|Enter", "val=2026-12-16", "err=-", "2:err=shown:Please select a date.", "2:min=2026-12-16", "rangeerr=-")),
                one("a-disabled-range-cannot-be-opened-or-cleared", "rangedisabledselected", false,
                        s("none", "1r:disabled=true", "disabled=true", "2:disabled=true", "val=2026-12-08", "2:val=2026-12-18"),
                        s("click|" + START, "panel=none", "exp=false", "2:panel=none"),
                        s("click|" + START_CLEAR, "val=2026-12-08", "changes=0"),
                        s("click|" + END, "2:panel=none")),
                one("legacy-limitation-d1-the-applications-min-and-max-are-lost-on-one-side", "rangeminmax", false,
                        s("none", "min=2026-12-05", "max=-", "2:min=-", "2:max=2026-12-20"),
                        s("click|" + END, "2:panel=shown", "2:off=21-31"),
                        s("key|Escape", "2:panel=none"),
                        s("click|" + START, "panel=shown", "off=1-4"),
                        s("click|" + cell(1, "s", 10), "2:min=2026-12-10", "val=2026-12-10"),
                        s("click|" + START_CLEAR, "val=-", "2:min=-", "min=2026-12-05")),
                one("legacy-limitation-d1-with-values-the-ends-limits-are-the-others-value-not-the-applications", "rangeminmaxselected", false,
                        s("none", "min=2026-12-05", "max=2026-12-18", "2:min=2026-12-08", "2:max=2026-12-20"),
                        s("click|" + END_CLEAR, "2:val=-", "max=-", "2:min=2026-12-08", "2:max=2026-12-20")),
                one("legacy-limitation-d2-a-server-error-with-a-valid-range-is-hidden-by-the-script", "rangeservererror", false,
                        s("none", "1r:desc=c1-error", "rangeerr=-", "1r:err=-", "1r:role=alert", "val=2026-12-08", "2:val=2026-12-18")),
                one("legacy-limitation-d2-an-error-flag-without-a-message-shows-only-what-the-script-finds", "rangeerrordefault", false,
                        s("none", "1r:desc=-", "rangeerr=shown:End date must be on or after the start date.", "1r:err=shown:End date must be on or after the start date.")),
                one("legacy-limitation-d3-a-reset-leaves-the-limits-and-the-labels-behind", "range", true,
                        s("click|" + START, "panel=shown"),
                        s("click|" + cell(1, "s", 10), "val=2026-12-10", "text=Dec 10, 2026"),
                        s("click|" + END),
                        s("hclick|" + cell(1, "e", 12), "2:val=2026-12-12", "max=2026-12-12", "2:min=2026-12-10"),
                        s("js|document.getElementById('f').reset()", "val=-", "2:val=-", "2:min=2026-12-10", "max=2026-12-12", "text=Dec 10, 2026", "2:text=Dec 12, 2026", "changes=2")),
                one("legacy-limitation-d4-the-fieldset-is-described-by-what-was-rendered-not-by-what-shows", "rangebackwards", false,
                        s("none", "1r:desc=c1-help", "rangeerr=shown:End date must be on or after the start date.", "1r:help=Both days count.")),
                one("legacy-limitation-d7-a-backwards-start-shows-its-own-value-as-unavailable", "rangebackwards", false,
                        s("none", "val=2026-12-18", "max=2026-12-08", "2:min=2026-12-18", "2:val=2026-12-08"),
                        s("click|" + START, "panel=shown", "off=9-31", "~cells=31:1..31"),
                        s("key|Escape", "panel=none")),
                one("a-change-reaches-the-fieldset-after-the-range-has-updated", "range", false,
                        s("js|window.__watch()", "log=-"),
                        s("click|" + START),
                        s("click|" + cell(1, "s", 10), "log=1:c1s=2026-12-10/err=none/min=2026-12-10"),
                        s("click|" + END),
                        s("hclick|" + cell(1, "e", 12), "log=1:c1s=2026-12-10/err=none/min=2026-12-10|1:c1e=2026-12-12/err=none/min=2026-12-10"),
                        s("click|" + START_CLEAR, "~|1:c1s=-/err=none/min=-")),
                sc("two-ranges-on-a-page-are-independent", false, List.of("range", "rangeselected"),
                        s("none", "min=-", "max=-", "2:min=-", "3:max=2026-12-18", "4:min=2026-12-08", "3:val=2026-12-08", "4:val=2026-12-18", "1r:legend=Trip", "2r:legend=Trip"),
                        s("click|" + START),
                        s("click|" + cell(1, "s", 10), "val=2026-12-10", "2:min=2026-12-10", "3:max=2026-12-18", "4:min=2026-12-08", "changes=1"),
                        s("click|#c2e-trigger ~ [data-date-picker-clear]", "4:val=-", "3:max=-", "2:min=2026-12-10", "4:min=2026-12-08")),
                one("keyboard-moves-through-the-range-in-order-and-escape-closes-one-calendar", "rangeselected", false,
                        s("focus|c1s-trigger", "focus=c1s-trigger"),
                        s("key|Tab", "focus=1:clear"),
                        s("key|Tab", "focus=c1e-trigger"),
                        s("key|Tab", "focus=2:clear"),
                        s("key|Shift+Tab", "focus=c1e-trigger"),
                        s("key|Enter", "2:panel=shown", "panel=none"),
                        s("key|Escape", "2:panel=none", "focus=c1e-trigger")),
                one("a-valid-range-submits", "rangeselected", true,
                        s("click|#submit", "rangeerr=-", "invalids=0", "focus=submit", "val=2026-12-08", "2:val=2026-12-18")));
    }
}
