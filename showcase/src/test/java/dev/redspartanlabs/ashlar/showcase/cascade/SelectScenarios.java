package dev.redspartanlabs.ashlar.showcase.cascade;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The scenarios the Select behaviour suites run: one sequence of trusted browser input per scenario, the snapshot ({@link SelectBrowser#SCRIPT}) taken once the page has settled after every
 * step, and the expectations each step carries, written from what a Select is for (the WAI-ARIA select-only combobox: a button that opens a listbox, over a real hidden select), not from
 * either rendering.
 *
 * <p>An expectation is a token of the snapshot ({@code exp=true}), {@code !token} (it must not be there) or {@code ~text} (the snapshot contains the text).
 */
final class SelectScenarios {

    private SelectScenarios() {
    }

    record Step(String action, List<String> expect) {
    }

    record Scenario(String name, String variant, String host, boolean form, boolean rtl, boolean classic, List<Step> steps) {
    }

    private static Step s(String action, String... expect) {
        return new Step(action, List.of(expect));
    }

    private static Scenario sc(String name, String variant, String host, boolean form, boolean rtl, boolean classic, Step... steps) {
        return new Scenario(name, variant, host, form, rtl, classic, List.of(steps));
    }

    private static Scenario page(String name, String variant, Step... steps) {
        return sc(name, variant, "page", false, false, false, steps);
    }

    private static final String TRG = "#c1-trigger";
    private static final String CLOSED = "menu=none";
    private static final String OPEN = "menu=shown";

    /** The scenarios of the default browser (no scroll bar to press on). */
    static List<Scenario> all() {
        List<Scenario> all = new ArrayList<>();
        all.add(page("open-and-close-by-click", "basic",
                s("none", "exp=false", CLOSED, "inv=-", "a11y=ok", "text=Select an option", "ph=muted", "val=-", "act=-", "look=0/0.95/none"),
                s("click|" + TRG, "exp=true", OPEN, "act=Apple", "focus=c1-trigger", "ad=c1-trigger-option-apple", "changes=0", "look=1/1/180deg"),
                s("click|" + TRG, "exp=false", CLOSED, "act=-", "ad=-", "focus=c1-trigger", "look=0/0.95/none"),
                s("click|" + TRG, "exp=true", OPEN, "act=Apple"),
                s("key|Escape", "exp=false", CLOSED, "act=-", "ad=-", "focus=c1-trigger", "look=0/0.95/none")));
        all.add(page("open-by-the-keys", "basic",
                s("focus|c1-trigger", "focus=c1-trigger", "exp=false", CLOSED),
                s("key|Enter", "exp=true", OPEN, "act=Apple"),
                s("key|Escape", "exp=false", CLOSED),
                s("key|Space", "exp=true", OPEN, "act=Apple"),
                s("key|Escape", "exp=false", CLOSED),
                s("key|ArrowDown", "exp=true", OPEN, "act=Apple"),
                s("key|Escape", "exp=false", CLOSED),
                s("key|ArrowUp", "exp=true", OPEN, "act=Apple"),
                s("key|Escape", "exp=false", CLOSED, "focus=c1-trigger")));
        all.add(page("keyboard-navigation-skips-a-disabled-option-and-wraps", "basic",
                s("click|" + TRG, "act=Apple", "exp=true"),
                s("key|ArrowDown", "act=Apricot"),
                s("key|ArrowDown", "act=Banana"),
                s("key|ArrowDown", "act=Grape"),
                s("key|ArrowDown", "act=Lemon"),
                s("key|ArrowDown", "~act=Dragon fruit"),
                s("key|ArrowDown", "act=Apple"),
                s("key|ArrowUp", "~act=Dragon fruit"),
                s("key|ArrowUp", "act=Lemon"),
                s("key|Home", "act=Apple"),
                s("key|End", "~act=Dragon fruit"),
                s("key|Home", "act=Apple"),
                s("key|ArrowDown", "act=Apricot"),
                s("key|Enter", "exp=false", CLOSED, "sel=Apricot", "val=apricot", "text=Apricot", "ph=normal", "status=Apricot selected", "focus=c1-trigger", "changes=1", "chk=-"),
                s("key|ArrowDown", "exp=true", OPEN, "act=Apricot", "sel=Apricot", "chk=Apricot"),
                s("key|Escape", "exp=false", CLOSED, "sel=Apricot", "val=apricot", "text=Apricot", "changes=1")));
        all.add(page("space-chooses-the-highlighted-option", "basic",
                s("focus|c1-trigger"),
                s("key|ArrowDown", "act=Apple", "exp=true"),
                s("key|ArrowDown", "act=Apricot"),
                s("key|Space", "exp=false", CLOSED, "sel=Apricot", "val=apricot", "status=Apricot selected", "changes=1", "focus=c1-trigger")));
        all.add(page("reopening-highlights-the-chosen-option", "selected",
                s("none", "text=Banana", "ph=normal", "sel=Banana", "val=banana", "chk=-"),
                s("click|" + TRG, "exp=true", "act=Banana", "chk=Banana", "sel=Banana"),
                s("key|ArrowDown", "act=Grape"),
                s("key|Escape", CLOSED, "sel=Banana", "val=banana", "text=Banana", "changes=0")));
        all.add(page("type-ahead-opens-and-moves-the-highlight", "basic",
                s("focus|c1-trigger", "exp=false", CLOSED),
                s("type|g", "exp=true", OPEN, "act=Grape", "changes=0"),
                s("type|r", "act=Grape"),
                s("type|x", "act=Grape"),
                s("wait|700", "act=Grape"),
                s("type|l", "act=Lemon"),
                s("wait|700", "act=Lemon"),
                s("type|apr", "act=Apricot"),
                s("key|Enter", "exp=false", CLOSED, "sel=Apricot", "val=apricot", "changes=1")));
        all.add(page("type-ahead-ignores-a-disabled-option", "basic",
                s("focus|c1-trigger"),
                s("type|ch", "exp=false", CLOSED, "act=-"),
                s("wait|700", "exp=false"),
                s("type|b", "exp=true", OPEN, "act=Banana"),
                s("key|Escape", CLOSED)));
        all.add(page("tab-closes-the-menu-and-moves-on", "basic",
                s("click|#before", "focus=before", CLOSED),
                s("key|Tab", "focus=c1-trigger", "exp=false", CLOSED),
                s("key|Enter", "exp=true", OPEN),
                // Tab from the open menu: where it goes depends on whether the browser makes a scrollable list a tab stop (Chrome does when its content overflows), so only the
                // transcript pins it; the expectations of this step are the ones true either way.
                s("key|Tab", "~focus=", "exp=false", CLOSED),
                s("click|" + TRG, "exp=true", OPEN),
                s("key|Shift+Tab", "focus=before", "exp=false", CLOSED)));
        all.add(page("outside-click-closes", "basic",
                s("click|" + TRG, "exp=true"),
                s("click|#out", CLOSED, "focus=body", "act=-", "exp=false"),
                s("click|" + TRG, "exp=true", OPEN),
                s("click|#pagebtn", CLOSED, "focus=pagebtn"),
                s("click|" + TRG, "exp=true", OPEN),
                s("click|#before", CLOSED, "focus=before")));
        all.add(page("an-outside-click-closes-the-menu-though-its-press-does-not-take-focus", "basic",
                s("click|" + TRG, "exp=true", OPEN, "focus=c1-trigger"),
                s("js|document.getElementById('pagebtn').addEventListener('mousedown',function(e){e.preventDefault()})", "exp=true", OPEN),
                s("click|#pagebtn", "exp=false", CLOSED, "focus=c1-trigger", "act=-", "val=-")));
        all.add(page("focus-leaving-by-script-closes-the-menu", "basic",
                s("click|" + TRG, "exp=true", OPEN),
                s("focus|before", "focus=before", "exp=false", CLOSED)));
        all.add(page("mouse-selection-of-an-option", "basic",
                s("click|" + TRG, "exp=true"),
                s("hover|[data-select-option]:nth-of-type(3)", "act=Banana"),
                s("hover|[data-select-option]:nth-of-type(5)", "act=Grape"),
                s("hclick|[data-select-option]:nth-of-type(2)", CLOSED, "sel=Apricot", "val=apricot", "text=Apricot", "ph=normal", "status=Apricot selected", "focus=c1-trigger", "exp=false", "changes=1"),
                s("click|#out", CLOSED, "text=Apricot", "val=apricot", "changes=1")));
        all.add(page("a-quick-click-on-an-option-chooses-it-too", "basic",
                s("click|" + TRG, "exp=true"),
                s("iclick|[data-select-option]:nth-of-type(3)", CLOSED, "sel=Banana", "val=banana", "text=Banana", "focus=c1-trigger", "exp=false", "changes=1")));
        all.add(page("a-disabled-option-cannot-be-chosen", "basic",
                s("click|" + TRG, "exp=true"),
                s("hover|[data-select-option]:nth-of-type(3)", "act=Banana"),
                s("hover|[data-select-option][aria-disabled=true]", "act=Banana"),
                s("key|ArrowDown", "act=Grape"),
                s("hclick|[data-select-option][aria-disabled=true]", CLOSED, "sel=-", "val=-", "text=Select an option", "changes=0")));
        all.add(page("a-held-press-on-an-option-closes-the-menu-without-choosing", "basic",
                s("click|" + TRG, "exp=true"),
                s("hold|option|400", CLOSED, "sel=-", "val=-", "text=Select an option", "changes=0")));
        all.add(page("the-label-opens-the-select-it-names", "basic",
                s("click|#c1-label", "focus=c1-trigger")));
        all.add(page("the-scrolling-menu-follows-the-highlight", "scroll",
                s("click|" + TRG, "exp=true", "act=Option 1", "scrolled=no"),
                s("key|ArrowUp", "act=Option 40", "scrolled=yes"),
                s("key|ArrowDown", "act=Option 1", "scrolled=no"),
                s("type|o", "act=Option 1"),
                s("key|ArrowDown", "act=Option 2"),
                s("key|End", "act=Option 40", "scrolled=yes"),
                s("key|Home", "act=Option 1", "scrolled=no"),
                s("key|End"),
                s("key|Enter", CLOSED, "sel=Option 40", "val=o40")));
        // PINNED, NOT ENDORSED: a Space is the key that chooses the highlighted option, so a type-ahead search for a label that contains a space cannot be typed while the menu is open: the
        // seventh character of "Option 3" chooses the highlighted option and closes the menu. The legacy does this; the migration must too (it is reported separately, not changed).
        all.add(page("a-space-while-typing-ahead-chooses-the-highlighted-option", "scroll",
                s("focus|c1-trigger"),
                s("type|Option 3", "exp=false", CLOSED, "sel=Option 1", "val=o1", "changes=1", "status=Option 1 selected")));
        all.add(page("a-selection-with-a-long-label-is-truncated-in-the-trigger", "longselected",
                s("none", "~text=Dragon fruit", "ph=normal", "sel=" + SelectBrowser.LONG_LABEL),
                s("click|" + TRG, "exp=true", "act=" + SelectBrowser.LONG_LABEL, "chk=" + SelectBrowser.LONG_LABEL),
                s("key|Escape", CLOSED)));
        all.add(page("a-custom-placeholder-shows-until-a-choice", "placeholder",
                s("none", "text=Choose a fruit", "ph=muted", "val=-"),
                s("click|" + TRG),
                s("key|ArrowDown", "act=Apricot"),
                s("key|Enter", "text=Apricot", "ph=normal", "val=apricot")));
        all.add(page("a-disabled-select-does-nothing", "disabled",
                s("none", "disabled=true", CLOSED, "text=Banana", "val=banana", "a11y=ok"),
                s("click|" + TRG, CLOSED, "focus=body", "exp=false"),
                s("focus|c1-trigger", CLOSED, "focus=body"),
                s("click|#before", "focus=before"),
                s("key|Tab", "focus=after")));
        all.add(page("a-disabled-select-with-nothing-chosen-shows-its-placeholder", "disabledempty",
                s("none", "disabled=true", CLOSED, "text=Select an option", "val=-", "a11y=ok"),
                s("click|" + TRG, CLOSED, "focus=body")));
        all.add(page("a-clearable-select-clears-and-refills", "clearable",
                s("none", "clear=-", "text=Select an option", "ph=muted", "a11y=ok"),
                s("click|" + TRG, "exp=true"),
                s("key|ArrowDown", "act=Apricot"),
                s("key|Enter", "clear=shown", "text=Apricot", "ph=normal", "val=apricot", "changes=1"),
                s("click|[data-select-clear]", "clear=-", "sel=-", "val=-", "text=Select an option", "ph=muted", "status=Selection cleared", "focus=c1-trigger", "changes=2", CLOSED),
                s("click|" + TRG, "exp=true", "act=Apple", "chk=-")));
        all.add(page("clearing-a-chosen-value-leaves-the-menu-closed", "clearableselected",
                s("none", "clear=shown", "text=Banana", "val=banana", "sel=Banana", "chk=-", "a11y=ok"),
                s("click|[data-select-clear]", "clear=-", "sel=-", "val=-", "text=Select an option", "ph=muted", "status=Selection cleared", "focus=c1-trigger", "changes=1", CLOSED, "exp=false"),
                s("key|Enter", "exp=true", "act=Apple", "clear=-")));
        all.add(page("clearing-while-the-menu-is-open", "clearableselected",
                s("click|" + TRG, "exp=true", "act=Banana"),
                s("click|[data-select-clear]", "sel=-", "val=-", "clear=-", "changes=1", "focus=c1-trigger")));
        all.add(page("a-disabled-clearable-select-keeps-its-value", "clearabledisabled",
                s("none", "disabled=true", "clear=shown", "val=banana", "text=Banana"),
                s("click|[data-select-clear]", "val=banana", "clear=shown", "text=Banana", "changes=0")));
        all.add(sc("a-required-select-reports-itself-and-the-error-clears", "required", "page", true, false, false,
                s("none", "err=-", "inv=-", "desc=-"),
                s("click|#submit", "~err=shown:Please make a selection.", "inv=true", "desc=c1-error", "invalids=1", "focus=submit"),
                s("click|" + TRG, "exp=true", "inv=true", "~err=shown:", OPEN),
                s("hclick|[data-select-option]:nth-of-type(2)", "err=-", "inv=-", "desc=-", "sel=Apricot", "val=apricot", CLOSED),
                s("click|#submit", "err=-", "inv=-", "val=apricot", "invalids=1")));
        all.add(sc("a-required-clearable-select-reports-itself-again-after-it-is-cleared", "requiredcustom", "page", true, false, false,
                s("none", "err=-", "inv=-", "clear=-"),
                s("click|#submit", "~err=shown:Pick a fruit from the list.", "inv=true", "desc=c1-error", "invalids=1"),
                s("click|" + TRG),
                s("key|Enter", "err=-", "inv=-", "desc=-", "val=apple", "clear=shown"),
                s("click|[data-select-clear]", "val=-", "clear=-", "err=-", "inv=-"),
                s("click|#submit", "~err=shown:Pick a fruit from the list.", "inv=true", "desc=c1-error", "invalids=2")));

        for (String host : List.of("modal", "drawer", "popmodal", "stacked")) {
            String opener = switch (host) {
                case "modal" -> "#open-mo";
                case "drawer" -> "#open-dr";
                case "popmodal" -> "#open-pm";
                default -> "#open-lo";
            };
            List<Step> steps = new ArrayList<>();
            List<String> shown = new ArrayList<>();
            steps.add(s("click|" + opener));
            switch (host) {
                case "stacked" -> {
                    steps.add(s("click|#open-up", "up=shown"));
                    shown.add("up=shown");
                }
                case "popmodal" -> {
                    steps.add(s("click|#pop-t", "popover=open"));
                    shown.add("popover=open");
                    shown.add("pm=shown");
                }
                case "modal" -> shown.add("mo=shown");
                default -> shown.add("dr=shown");
            }
            steps.add(s("click|" + TRG, concat(shown, "exp=true", OPEN, "focus=c1-trigger")));
            steps.add(s("key|ArrowDown", concat(shown, "act=Apricot")));
            steps.add(s("key|Escape", concat(shown, "exp=false", CLOSED, "focus=c1-trigger")));
            steps.add(s("click|" + TRG, concat(shown, "exp=true", OPEN)));
            steps.add(s("hclick|[data-select-option]:nth-of-type(3)", concat(shown, CLOSED, "sel=Banana", "val=banana", "focus=c1-trigger")));
            steps.add(s("key|ArrowDown", concat(shown, "exp=true", OPEN)));
            steps.add(s("key|Escape", concat(shown, "exp=false", CLOSED, "text=Banana")));
            steps.add(s("click|#before", concat(shown, "focus=before")));
            steps.add(s("click|" + TRG, concat(shown, "exp=true")));
            steps.add(s("click|#out", concat(shown, CLOSED, "text=Banana", "val=banana")));
            all.add(sc("inside-" + host + "-escape-closes-only-the-menu", "basic", host, false, false, false, steps.toArray(new Step[0])));
        }
        all.add(sc("escape-reaches-the-modal-once-the-menu-is-closed", "basic", "modal", false, false, false,
                s("click|#open-mo", "mo=shown"),
                s("click|" + TRG, "exp=true", "mo=shown"),
                s("key|Escape", CLOSED, "mo=shown"),
                s("key|Escape", "mo=hidden", "focus=open-mo")));
        all.add(sc("escape-reaches-the-drawer-once-the-menu-is-closed", "basic", "drawer", false, false, false,
                s("click|#open-dr", "dr=shown"),
                s("click|" + TRG, "exp=true", "dr=shown"),
                s("key|Escape", CLOSED, "dr=shown"),
                s("key|Escape", "dr=hidden", "focus=open-dr")));
        all.add(sc("escape-closes-the-menu-then-the-popover-then-the-modal", "basic", "popmodal", false, false, false,
                s("click|#open-pm", "pm=shown"),
                s("click|#pop-t", "popover=open"),
                s("click|" + TRG, "exp=true", "popover=open"),
                s("key|Escape", CLOSED, "popover=open", "pm=shown"),
                s("key|Escape", "popover=closed", "pm=shown"),
                s("key|Escape", "pm=hidden")));
        all.add(sc("the-choice-is-kept-while-a-modal-is-closed-and-reopened", "selected", "modal", false, false, false,
                s("click|#open-mo", "mo=shown"),
                s("click|" + TRG, "exp=true", "text=Banana", "act=Banana"),
                s("key|Escape", CLOSED),
                s("key|Escape", "mo=hidden"),
                s("click|#open-mo", "mo=shown", "text=Banana", "val=banana", CLOSED)));
        all.add(sc("in-a-right-to-left-page", "basic", "page", false, true, false,
                s("click|" + TRG, "exp=true", "act=Apple", OPEN),
                s("key|ArrowDown", "act=Apricot"),
                s("key|Enter", "sel=Apricot", CLOSED, "text=Apricot")));
        all.add(page("the-navbar-skin-select-opens-and-chooses", "nav",
                s("none", "text=Default", "ph=muted", "a11y=ok", CLOSED),
                s("click|" + TRG, "exp=true", OPEN, "act=Axiom"),
                s("key|End", "act=Veridian"),
                s("key|Enter", "sel=Veridian", "val=veridian", "text=Veridian", CLOSED, "changes=1")));
        all.add(page("a-select-in-a-filter-bar-opens-clears-and-chooses", "filterbar",
                s("none", "text=Any status", "ph=muted", "clear=-", "a11y=ok"),
                s("click|" + TRG, "exp=true", OPEN),
                s("key|Enter", "sel=Apple", "clear=shown", "text=Apple", CLOSED),
                s("click|[data-select-clear]", "sel=-", "clear=-", "text=Any status", "ph=muted", "focus=c1-trigger")));
        return all;
    }

    /** The scenarios of the browser with classic scroll bars: a press on the menu's scroll bar must not close it, anywhere. */
    static List<Scenario> classic() {
        List<Scenario> all = new ArrayList<>();
        for (String host : List.of("page", "modal", "drawer")) {
            String opener = host.equals("modal") ? "#open-mo" : host.equals("drawer") ? "#open-dr" : null;
            List<Step> steps = new ArrayList<>();
            if (opener != null) {
                steps.add(s("click|" + opener));
            }
            steps.add(s("click|" + TRG, "exp=true", OPEN, "scrolled=no", "focus=c1-trigger"));
            steps.add(s("drag|90", "exp=true", OPEN, "focus=c1-trigger", "scrolled=yes", "changes=0"));
            steps.add(s("press|scrollbar", "exp=true", OPEN, "focus=c1-trigger", "changes=0"));
            steps.add(s("key|ArrowDown", "exp=true", OPEN, "focus=c1-trigger"));
            steps.add(s("key|Enter", "exp=false", CLOSED, "focus=c1-trigger", "changes=1"));
            all.add(sc("scroll-bar-press-in-" + host, "scroll", host, false, false, true, steps.toArray(new Step[0])));
        }
        all.add(sc("scroll-bar-press-in-a-right-to-left-page", "scroll", "page", false, true, true,
                s("click|" + TRG, "exp=true", OPEN),
                s("press|scrollbar", "exp=true", OPEN, "focus=c1-trigger"),
                s("press|out", CLOSED)));
        all.add(sc("a-press-on-the-menu-padding-is-judged-as-before", "scroll", "page", false, false, true,
                s("click|" + TRG, "exp=true", OPEN),
                s("press|padTop", CLOSED)));
        return all;
    }

    private static String[] concat(List<String> a, String... b) {
        List<String> out = new ArrayList<>(a);
        out.addAll(Arrays.asList(b));
        return out.toArray(new String[0]);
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
        SelectBrowser.perform(cdp, "leave");
        List<String> out = new ArrayList<>();
        out.add(settled(cdp));
        for (Step step : scenario.steps()) {
            SelectBrowser.perform(cdp, step.action());
            out.add(settled(cdp));
        }
        return out;
    }

    /**
     * The snapshot once two readings 80ms apart agree twice in a row while no transition or animation is running anywhere on the page (an overlay's fade is not in the snapshot, but
     * it ends with the overlay's state changing, so it has to be waited for); at most about three seconds.
     */
    static String settled(DevToolsSession cdp) throws Exception {
        String previous = SelectBrowser.snapshot(cdp);
        int stable = 0;
        for (int i = 0; i < 40 && stable < 2; i++) {
            Thread.sleep(80);
            String now = SelectBrowser.snapshot(cdp);
            boolean idle = cdp.evaluate("String(window.__busy())").equals("0");
            stable = idle && now.equals(previous) ? stable + 1 : 0;
            previous = now;
        }
        return previous;
    }

    /** The expectations the snapshots do not meet (empty when every one is met). The first snapshot is the page after load, so step i is checked against snapshot i + 1. */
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

    /**
     * Every scenario in its own fresh browser (the default one, or the one with classic scroll bars), once per rendering: the legacy markup with the frozen legacy script, or the real
     * template's markup with the real script. Returns the snapshots of each scenario by name.
     */
    static Map<String, List<String>> runAll(ParitySession session, CascadeFixtureServer server, boolean legacyRendering, List<Scenario> scenarios, boolean reducedMotion) throws Exception {
        String base = legacyRendering ? server.registerScriptsOverAshlar(Map.of("select.js", SelectBrowser.resource("/parity/select/select-legacy.js"))) : server.ashlarScript("");
        Map<String, List<String>> out = new LinkedHashMap<>();
        for (Scenario scenario : scenarios) {
            String url = server.registerRaw(SelectBrowser.page(legacyRendering, scenario.variant(), scenario.host(), scenario.form(), scenario.rtl(), base));
            try (DevToolsSession cdp = open(scenario.classic(), session.chrome().executable())) {
                out.put(scenario.name(), run(cdp, url, scenario, reducedMotion));
            }
        }
        return out;
    }

    /** The scenarios of both browsers, in the order the transcript file holds them. */
    static List<Scenario> everything() {
        List<Scenario> all = new ArrayList<>(all());
        all.addAll(classic());
        return all;
    }

    /** The default browser: a Chrome the harness launches. */
    static DevToolsSession open(boolean classic, Path chrome) throws Exception {
        return classic ? SelectBrowser.classicScrollbars(chrome) : new DevToolsSession(chrome);
    }
}
