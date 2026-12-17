package dev.redspartanlabs.ashlar.showcase.cascade;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The scenarios the Date Picker behaviour suites run: one sequence of trusted browser input per scenario, the snapshot ({@link DatePickerBrowser#SCRIPT}) taken once the page has settled after
 * every step, and the expectations each step carries. Every page's clock says Wednesday 16 December 2026.
 *
 * <p>Some expectations state behaviour that is a LIMITATION of the Date Picker as it was before its CSS migration (marked LEGACY LIMITATION below). They are here because the migration must
 * keep them, not because they are right: a date that does not exist is normalized by the script (and submitted as typed); a form reset empties the input but not the label; a value or a minimum
 * that leaves nothing focusable in the month leaves keyboard focus on the trigger; Escape in the month or year view closes the whole calendar; and a press on a disabled day or on the weekday
 * names closes it too; and arrowing into another month or year window leaves the old title above the new grid.
 *
 * <p>An expectation is a token of the snapshot ({@code exp=true}), {@code !token} (it must not be there) or {@code ~text} (the snapshot contains the text).
 */
final class DatePickerScenarios {

    private DatePickerScenarios() {
    }

    record Step(String action, List<String> expect) {
    }

    record Scenario(String name, List<String> variants, String host, boolean form, boolean rtl, List<Step> steps) {
    }

    private static Step s(String action, String... expect) {
        return new Step(action, List.of(expect));
    }

    private static Scenario sc(String name, List<String> variants, String host, boolean form, boolean rtl, Step... steps) {
        return new Scenario(name, variants, host, form, rtl, List.of(steps));
    }

    private static Scenario page(String name, String variant, Step... steps) {
        return sc(name, List.of(variant), "page", false, false, steps);
    }

    private static Scenario form(String name, String variant, Step... steps) {
        return sc(name, List.of(variant), "page", true, false, steps);
    }

    static final String T = "#c1-trigger";
    static final String PANEL = "#c1-panel ";
    static final String PREV = PANEL + "[data-date-picker-prev]";
    static final String NEXT = PANEL + "[data-date-picker-next]";
    static final String TITLE = PANEL + "[data-date-picker-title]";
    static final String TODAY = PANEL + "[data-date-picker-today]";
    static final String CLEAR = "#c1-trigger ~ [data-date-picker-clear]";

    /** The nth grid cell button: the day of the month, or the month or year cell, counted from 1. */
    static String cell(int n) {
        return PANEL + "[data-date-picker-days] > button:nth-of-type(" + n + ")";
    }

    private static final String OPEN = "panel=shown";
    private static final String CLOSED = "panel=none";

    private static String tab(String label) {
        return "tab=" + label;
    }

    static List<Scenario> all() {
        List<Scenario> all = new ArrayList<>();
        all.add(page("open-and-close-by-the-trigger", "basic",
                s("none", "exp=false", CLOSED, "val=-", "text=Select a date", "ph=muted", "clear=-", "err=-", "inv=-", "a11y=ok"),
                s("click|" + T, "exp=true", OPEN, "title=December 2026", "tlabel=December 2026, choose month", "nav=Previous month/Next month", "week=shown", "cols=7", "blanks=2",
                        "cells=31:1..31", "off=-", "white=-", "bold=16", tab("December 16, 2026 (Today)"), "todaybtn=enabled", "focus=1:cell:16"),
                s("click|" + T, "exp=false", CLOSED, "focus=c1-trigger"),
                s("click|" + T, "exp=true", OPEN),
                s("key|Escape", "exp=false", CLOSED, "focus=c1-trigger", "changes=0")));
        all.add(page("open-by-the-keys", "basic",
                s("focus|c1-trigger", "focus=c1-trigger", CLOSED),
                s("key|Enter", "exp=true", OPEN, "focus=1:cell:16"),
                s("key|Escape", CLOSED, "focus=c1-trigger"),
                s("key|Space", "exp=true", OPEN),
                s("key|Escape", CLOSED),
                s("key|ArrowDown", "exp=true", OPEN, "focus=1:cell:16"),
                s("key|Escape", CLOSED),
                s("key|ArrowUp", CLOSED, "focus=c1-trigger")));
        all.add(page("day-view-keyboard", "basic",
                s("click|" + T, "focus=1:cell:16"),
                s("key|ArrowLeft", "focus=1:cell:15", tab("December 15, 2026")),
                s("key|ArrowRight", "focus=1:cell:16"),
                s("key|ArrowUp", "focus=1:cell:9"),
                s("key|ArrowDown", "focus=1:cell:16"),
                s("key|Home", "focus=1:cell:1"),
                // LEGACY LIMITATION: arrowing into another month redraws the grid but not the title, which keeps naming the month left.
                s("key|ArrowLeft", "title=December 2026", "cells=30:1..30", tab("November 30, 2026"), "focus=1:cell:30"),
                s("key|ArrowRight", "title=December 2026", "focus=1:cell:1"),
                s("key|End", "focus=1:cell:31"),
                s("key|ArrowDown", "title=December 2026", tab("January 7, 2027"), "focus=1:cell:7"),
                s("key|ArrowUp", "title=December 2026", "focus=1:cell:31"),
                // LEGACY LIMITATION: there is no PageUp or PageDown.
                s("key|PageDown", "title=December 2026", "focus=1:cell:31"),
                s("key|PageUp", "title=December 2026", "focus=1:cell:31"),
                s("key|Enter", CLOSED, "val=2026-12-31", "text=Dec 31, 2026", "ph=normal", "clear=shown", "status=Selected December 31, 2026", "changes=1", "focus=c1-trigger")));
        all.add(page("space-chooses-the-focused-day", "basic",
                s("click|" + T),
                s("key|ArrowRight", "focus=1:cell:17"),
                s("key|Space", CLOSED, "val=2026-12-17", "changes=1", "focus=c1-trigger")));
        all.add(page("choosing-and-clearing-by-the-pointer", "basic",
                s("click|" + T),
                s("hover|" + cell(8), OPEN, "val=-"),
                s("hclick|" + cell(8), CLOSED, "val=2026-12-08", "text=Dec 8, 2026", "ph=normal", "clear=shown", "changes=1", "focus=c1-trigger", "status=Selected December 8, 2026"),
                s("click|" + T, "exp=true", "white=8", "bold=16", tab("December 8, 2026 (Selected)"), "focus=1:cell:8"),
                s("key|Escape", CLOSED),
                s("click|" + CLEAR, CLOSED, "val=-", "text=Select a date", "ph=muted", "clear=-", "status=Date cleared", "changes=2", "focus=c1-trigger"),
                s("click|" + T, "white=-", "focus=1:cell:8")));
        all.add(page("a-preselected-value", "selected",
                s("none", "val=2026-12-10", "text=Dec 10, 2026", "ph=normal", "clear=shown"),
                s("click|" + T, "white=10", "bold=16", "title=December 2026", "focus=1:cell:10"),
                s("key|Escape", CLOSED, "val=2026-12-10", "changes=0"),
                s("click|" + CLEAR, "val=-", "text=Select a date", "ph=muted", "clear=-", "changes=1")));
        all.add(page("today-selected", "today",
                s("click|" + T, "white=16", "bold=-", tab("December 16, 2026 (Today) (Selected)"), "focus=1:cell:16")));
        all.add(page("the-today-button", "selected",
                s("click|" + T, "white=10"),
                s("click|" + TODAY, CLOSED, "val=2026-12-16", "text=Dec 16, 2026", "changes=1", "focus=c1-trigger", "status=Selected December 16, 2026"),
                s("click|" + T, "white=16"),
                s("key|Shift+Tab", "focus=1:next"),
                s("key|Shift+Tab", "focus=1:title"),
                s("key|Shift+Tab", "focus=1:prev")));
        all.add(page("previous-and-next-and-the-title", "basic",
                s("click|" + T),
                s("click|" + NEXT, "title=January 2027", "blanks=5", "cells=31:1..31", "focus=1:cell:1"),
                s("click|" + PREV, "title=December 2026", "focus=1:cell:1"),
                s("click|" + PREV, "title=November 2026", "cells=30:1..30"),
                s("click|" + TITLE, "title=2026", "tlabel=2026, choose year", "nav=Previous year/Next year", "week=none", "cols=3", "cells=12:Jan..Dec", "blanks=0", "bold=Dec",
                        tab("November 2026"), "focus=1:cell:Nov"),
                s("click|" + NEXT, "title=2027", "focus=1:cell:Nov", tab("November 2027")),
                s("click|" + PREV, "title=2026"),
                s("click|" + TITLE, "title=2022–2030", "tdis=true", "tlabel=-", "nav=Previous years/Next years", "cells=9:2022..2030", "bold=2026", "focus=1:cell:2026"),
                s("click|" + NEXT, "title=2031–2039", "focus=1:cell:2031"),
                s("click|" + PREV, "title=2022–2030", "focus=1:cell:2030"),
                s("click|" + cell(6), "title=2027", "cols=3", "focus=1:cell:Nov", "changes=0", OPEN),
                s("click|" + cell(3), "title=March 2027", "cols=7", "week=shown", OPEN, "focus=1:cell:1", "changes=0")));
        all.add(page("month-and-year-keyboard", "basic",
                s("click|" + T),
                s("click|" + TITLE, "focus=1:cell:Dec"),
                s("key|ArrowLeft", "focus=1:cell:Nov"),
                s("key|ArrowUp", "focus=1:cell:Aug"),
                s("key|ArrowDown", "focus=1:cell:Nov"),
                s("key|ArrowRight", "focus=1:cell:Dec"),
                s("key|ArrowRight", "focus=1:cell:Dec", "title=2026"),
                s("key|ArrowDown", "focus=1:cell:Dec"),
                s("key|Home", "focus=1:cell:Dec"),
                s("key|Enter", "title=December 2026", "cols=7", OPEN, "focus=1:cell:1"),
                s("click|" + TITLE),
                s("click|" + TITLE, "focus=1:cell:2026"),
                s("key|ArrowLeft", "focus=1:cell:2025"),
                s("key|ArrowUp", "focus=1:cell:2022"),
                // LEGACY LIMITATION: the same in the year view: the grid moves to the earlier years, the title keeps naming the later ones.
                s("key|ArrowLeft", "title=2022–2030", "cells=9:2013..2021", "focus=1:cell:2021"),
                s("key|ArrowDown", "title=2022–2030", "focus=1:cell:2024"),
                s("key|ArrowRight", "focus=1:cell:2025"),
                s("key|Space", "title=2025", "cells=12:Jan..Dec", OPEN, "focus=1:cell:Dec", "changes=0")));
        // LEGACY LIMITATION: Escape in the month or the year view closes the whole calendar rather than going back a view; it always reopens at the day view.
        all.add(page("escape-closes-from-the-month-and-year-views", "selected",
                s("click|" + T),
                s("click|" + TITLE, "cols=3"),
                s("key|Escape", CLOSED, "focus=c1-trigger", "val=2026-12-10"),
                s("click|" + T, "cols=7", "title=December 2026"),
                s("click|" + TITLE),
                s("click|" + TITLE, "tdis=true"),
                s("key|Escape", CLOSED, "focus=c1-trigger"),
                s("click|" + T, "cols=7", "tdis=false")));
        all.add(page("outside-click-closes", "basic",
                s("click|" + T, "exp=true"),
                s("click|#out", CLOSED, "focus=body"),
                s("click|" + T, OPEN),
                s("click|#before", CLOSED, "focus=before")));
        all.add(page("an-outside-click-closes-though-its-press-does-not-take-focus", "basic",
                s("click|" + T, OPEN),
                s("js|document.getElementById('pagebtn').addEventListener('mousedown',function(e){e.preventDefault()})", OPEN),
                s("click|#pagebtn", "exp=false", CLOSED, "focus=body")));
        all.add(page("focus-leaving-closes", "basic",
                s("click|" + T, OPEN),
                s("focus|before", "focus=before", CLOSED),
                s("click|" + T, OPEN, "focus=1:cell:16"),
                s("key|Tab", "focus=1:today", OPEN),
                s("key|Tab", CLOSED)));
        all.add(page("a-press-on-the-weekday-row", "basic",
                s("click|" + T, OPEN),
                // LEGACY LIMITATION: a press on a part of the calendar that cannot take focus (the weekday names) closes it.
                s("click|" + PANEL + "[data-date-picker-weekdays]", CLOSED, "focus=body")));
        all.add(page("a-click-on-the-label-clicks-the-trigger", "basic",
                s("hclick|label[for=c1-trigger]", "exp=true", OPEN, "focus=1:cell:16"),
                // LEGACY LIMITATION: with the calendar open, a person's press on the label closes it (focus leaves) and the click that follows opens it again. A press released at once can
                // beat the deferred close and only close it, so the press is held as a person holds it.
                s("hclick|label[for=c1-trigger]", "exp=true", OPEN)));
        all.add(page("disabled-does-not-open", "disabled",
                s("click|" + T, CLOSED, "disabled=true", "exp=false", "text=Select a date"),
                s("focus|c1-trigger", "focus=body")));
        all.add(page("disabled-with-a-value-cannot-be-cleared", "disabledselected",
                s("click|" + CLEAR, "val=2026-12-10", "clear=shown", "disabled=true", "changes=0")));
        all.add(form("a-required-picker-reports-itself-and-the-error-clears", "required",
                s("none", "err=-", "inv=-"),
                s("click|#submit", "err=shown:Please select a date.", "inv=true", "desc=c1-error", "invalids=1", CLOSED),
                s("click|#before", "err=shown:Please select a date.", "inv=true"),
                s("click|" + T, OPEN, "err=shown:Please select a date.", "inv=true"),
                s("key|Escape", "inv=true"),
                s("click|#submit", "invalids=2", "inv=true"),
                s("click|" + T),
                s("key|Enter", "val=2026-12-16", "err=-", "inv=-", "desc=-"),
                s("click|#submit", "invalids=2", "err=-"),
                // Clearing does not bring the error back; only the next submit does.
                s("click|" + CLEAR, "val=-", "err=-", "inv=-"),
                s("click|#submit", "invalids=3", "err=shown:Please select a date.")));
        all.add(form("a-custom-required-message", "requiredcustom",
                s("click|#submit", "err=shown:Pick the day you leave.", "inv=true")));
        all.add(form("form-reset-empties-the-input-but-not-the-label", "basic",
                s("click|" + T),
                s("key|Enter", "val=2026-12-16"),
                // LEGACY LIMITATION: the reset empties the input; the label and the clear button stay, and no change fires.
                s("js|document.getElementById('f').reset()", "val=-", "text=Dec 16, 2026", "ph=normal", "clear=shown", "changes=1")));
        all.add(page("minimum-and-maximum", "minmax",
                s("click|" + T, "off=1-4,21-31", "bold=16", "todaybtn=enabled", "focus=1:cell:16"),
                s("key|End", "focus=1:cell:16"),
                s("key|Home", "focus=1:cell:16"),
                s("key|ArrowDown", "focus=1:cell:16"),
                s("key|ArrowUp", "focus=1:cell:9"),
                s("key|ArrowLeft", "focus=1:cell:8"),
                s("key|ArrowLeft", "focus=1:cell:7"),
                s("key|ArrowUp", "focus=1:cell:7"),
                // LEGACY LIMITATION: Previous and Next go past the limits into months with no day to choose.
                s("click|" + NEXT, "title=January 2027", "off=1-31", "tab=January 1, 2027"),
                s("click|" + PREV, "title=December 2026"),
                s("click|" + TITLE, "off=1-11", "focus=1:cell:Dec"),
                s("key|ArrowLeft", "focus=1:cell:Dec"),
                s("click|" + TITLE, "off=1-4,6-9"),
                s("key|ArrowLeft", "focus=1:cell:2026"),
                s("key|ArrowRight", "focus=1:cell:2026")));
        all.add(page("a-press-on-a-disabled-day", "minmax",
                s("click|" + T, OPEN, "focus=1:cell:16"),
                // LEGACY LIMITATION: pressing a disabled day takes focus off the calendar, which closes it.
                s("hclick|" + cell(2), CLOSED, "focus=body", "val=-", "changes=0")));
        all.add(page("a-value-outside-the-limits", "outofrange",
                // LEGACY LIMITATION: the selected day is disabled, so nothing takes focus and the arrows do nothing.
                s("click|" + T, OPEN, "off=1-4,21-31", "white=1", "focus=c1-trigger", "tab=December 1, 2026 (Selected)"),
                s("key|ArrowRight", "focus=c1-trigger", "white=1"),
                s("key|Escape", CLOSED, "val=2026-12-01", "text=Dec 1, 2026")));
        all.add(page("a-minimum-in-a-future-month", "futuremin",
                // LEGACY LIMITATION: the calendar opens on the current month with every day disabled, and keyboard focus stays on the trigger.
                s("click|" + T, OPEN, "title=December 2026", "off=1-31", "bold=16", "todaybtn=disabled", "focus=c1-trigger"),
                s("click|" + NEXT, "title=January 2027", "off=1-31", "focus=1:next"),
                s("click|" + NEXT, "title=February 2027", "off=1-28"),
                s("click|" + NEXT, "title=March 2027", "off=1-9", "focus=1:cell:10")));
        all.add(page("a-date-that-does-not-exist", "baddate",
                // LEGACY LIMITATION: the script reads 30 February as 2 March and keeps submitting what was written.
                s("none", "val=2026-02-30", "text=Mar 2, 2026", "ph=normal"),
                s("click|" + T, "title=March 2026", "white=2")));
        for (String[] f : new String[][] {{"long", "text=September 28, 2026", "text=September 30, 2026"}, {"ddmm", "text=10/12/2026", "text=12/12/2026"},
                {"mmdd", "text=12/10/2026", "text=12/12/2026"}, {"iso", "text=2026-12-10", "text=2026-12-12"}}) {
            all.add(page("the-format-" + f[0], f[0],
                    s("none", f[1]),
                    s("click|" + T),
                    s("key|ArrowRight"),
                    s("key|ArrowRight"),
                    s("key|Enter", f[2], "changes=1")));
        }
        all.add(page("a-long-placeholder", "placeholder",
                s("none", "text=" + DatePickerBrowser.LONG_PLACEHOLDER, "ph=muted")));
        // The first picker's open calendar covers the second picker's trigger, so the second one is opened first.
        all.add(sc("two-pickers-are-independent", List.of("basic", "selected"), "page", false, false,
                s("click|#c2-trigger", CLOSED, "2:panel=shown"),
                s("click|" + T, OPEN, "2:panel=none"),
                s("key|Escape", CLOSED, "2:panel=none"),
                s("click|#c2-trigger", CLOSED, "2:panel=shown"),
                s("key|ArrowRight", "focus=2:cell:11"),
                s("key|Enter", "val=-", "2:val=2026-12-11", "2:panel=none", "changes=1")));
        all.add(sc("right-to-left-arrows-are-not-mirrored", List.of("basic"), "page", false, true,
                s("click|" + T, "focus=1:cell:16"),
                s("key|ArrowLeft", "focus=1:cell:15"),
                s("key|ArrowRight", "focus=1:cell:16"),
                s("key|Escape", CLOSED)));
        all.add(sc("in-the-filter-bar-row", List.of("filterbar"), "page", false, false,
                s("click|" + T, OPEN),
                s("key|Enter", "val=2026-12-16", "text=Dec 16, 2026"),
                s("click|" + CLEAR, "val=-", "text=Any date")));
        all.add(sc("escape-closes-the-calendar-then-the-modal", List.of("basic"), "modal", false, false,
                s("click|#open-mo", "mo=shown"),
                s("click|" + T, OPEN, "mo=shown"),
                s("key|Escape", CLOSED, "mo=shown", "focus=c1-trigger"),
                s("key|Escape", "mo=hidden")));
        all.add(sc("escape-closes-the-calendar-then-the-drawer", List.of("basic"), "drawer", false, false,
                s("click|#open-dr", "dr=shown"),
                s("click|" + T, OPEN),
                s("click|" + TITLE, "cols=3"),
                s("key|Escape", CLOSED, "dr=shown", "focus=c1-trigger"),
                s("key|Escape", "dr=hidden")));
        all.add(sc("escape-closes-the-calendar-then-the-popover-then-the-modal", List.of("basic"), "popmodal", false, false,
                s("click|#open-pm"),
                s("click|#pop-t", "popover=open"),
                s("click|" + T, OPEN, "popover=open"),
                s("key|Escape", CLOSED, "popover=open", "pm=shown"),
                s("key|Escape", "popover=closed", "pm=shown"),
                s("key|Escape", "pm=hidden")));
        all.add(sc("inside-a-stacked-modal", List.of("basic"), "stacked", false, false,
                s("click|#open-lo"),
                s("click|#open-up", "up=shown"),
                s("click|" + T, OPEN),
                s("key|Enter", CLOSED, "val=2026-12-16", "up=shown", "focus=c1-trigger"),
                s("click|" + T, OPEN),
                s("key|Escape", CLOSED, "up=shown"),
                s("key|Escape", "up=hidden", "lo=shown")));
        return all;
    }

    // ---------------------------------------------------------------- running

    /** Navigates, waits for the page, and returns the snapshot after load and after every step (so one more than there are steps). */
    static List<String> run(DevToolsSession cdp, String url, Scenario scenario, boolean reducedMotion) throws Exception {
        OverlayBrowser.viewport(cdp, 1000, 1100);
        OverlayBrowser.reducedMotion(cdp, reducedMotion);
        cdp.navigate(url);
        OverlayBrowser.ready(cdp);
        String sheets = cdp.evaluate("(function(){var ok=[].every.call(document.styleSheets,function(s){try{return s.cssRules.length>0}catch(e){return false}});return document.styleSheets.length+':'+ok})()");
        if (!sheets.endsWith(":true") || sheets.startsWith("0:")) {
            throw new IllegalStateException("every stylesheet must have loaded - infrastructure failure, not a result: " + sheets);
        }
        DatePickerBrowser.perform(cdp, "leave");
        List<String> out = new ArrayList<>();
        out.add(settled(cdp));
        for (Step step : scenario.steps()) {
            DatePickerBrowser.perform(cdp, step.action());
            out.add(settled(cdp));
        }
        return out;
    }

    /** The snapshot once two readings 80ms apart agree twice in a row while no transition or animation is running anywhere on the page; at most about three seconds. */
    static String settled(DevToolsSession cdp) throws Exception {
        String previous = DatePickerBrowser.snapshot(cdp);
        int stable = 0;
        for (int i = 0; i < 40 && stable < 2; i++) {
            Thread.sleep(80);
            String now = DatePickerBrowser.snapshot(cdp);
            boolean idle = cdp.evaluate("String(window.__busy())").equals("0");
            stable = idle && now.equals(previous) ? stable + 1 : 0;
            previous = now;
        }
        return previous;
    }

    /** The expectations the snapshots do not meet. The first snapshot is the page after load, so step i is checked against snapshot i + 1. */
    static List<String> unmet(String who, Scenario scenario, List<String> snapshots) {
        List<String> problems = new ArrayList<>();
        for (int i = 0; i < scenario.steps().size(); i++) {
            Step step = scenario.steps().get(i);
            String snapshot = snapshots.get(i + 1);
            List<String> tokens = Arrays.asList(snapshot.split(";"));
            for (String e : step.expect()) {
                boolean met;
                if (e.startsWith("~")) {
                    met = snapshot.contains(e.substring(1));
                } else if (e.startsWith("!")) {
                    met = !tokens.contains(e.substring(1));
                } else {
                    met = tokens.contains(e);
                }
                if (!met) {
                    problems.add(who + " | " + scenario.name() + " | step #" + i + " " + step.action() + " | expected " + e + "\n    got " + snapshot);
                }
            }
        }
        return problems;
    }

    /** The transcript file's text of the scenarios: "## name" then one "action TAB snapshot" line per step (the first line is the page after load). */
    static String transcript(List<Scenario> scenarios, Map<String, List<String>> snapshots) {
        StringBuilder sb = new StringBuilder();
        for (Scenario s : scenarios) {
            sb.append("## ").append(s.name()).append('\n');
            List<String> shots = snapshots.get(s.name());
            sb.append("load\t").append(shots.get(0)).append('\n');
            for (int i = 0; i < s.steps().size(); i++) {
                sb.append(s.steps().get(i).action()).append('\t').append(shots.get(i + 1)).append('\n');
            }
        }
        return sb.toString();
    }

    static Map<String, List<String>> parse(String transcript) {
        Map<String, List<String>> out = new LinkedHashMap<>();
        String name = null;
        for (String line : transcript.split("\n")) {
            if (line.startsWith("## ")) {
                name = line.substring(3);
                out.put(name, new ArrayList<>());
            } else if (!line.isBlank() && name != null) {
                out.get(name).add(line.substring(line.indexOf('\t') + 1));
            }
        }
        return out;
    }

    static DevToolsSession open(Path chrome) throws Exception {
        DevToolsSession cdp = new DevToolsSession(chrome);
        DatePickerBrowser.pin(cdp);
        return cdp;
    }

    /** Every scenario in its own fresh browser, once per rendering: the legacy markup with the frozen legacy script, or the real template's markup with the real script. */
    static Map<String, List<String>> runAll(ParitySession session, CascadeFixtureServer server, boolean legacyRendering, List<Scenario> scenarios, boolean reducedMotion) throws Exception {
        String base = legacyRendering ? server.registerScriptsOverAshlar(Map.of("date-picker.js", DatePickerBrowser.legacyScript(), "date-range-picker.js", DateRangePickerBrowser.legacyScript())) : server.ashlarScript("");
        Map<String, List<String>> out = new LinkedHashMap<>();
        for (Scenario scenario : scenarios) {
            String url = server.registerRaw(DatePickerBrowser.page(legacyRendering, scenario.variants(), scenario.host(), scenario.form(), scenario.rtl(), base));
            try (DevToolsSession cdp = open(session.chrome().executable())) {
                out.put(scenario.name(), run(cdp, url, scenario, reducedMotion));
            } catch (IllegalStateException e) {
                throw new IllegalStateException(scenario.name() + " could not run: " + e.getMessage(), e);
            }
        }
        return out;
    }
}
