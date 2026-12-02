package dev.redspartanlabs.ashlar.showcase.cascade;

import java.util.ArrayList;
import java.util.List;

import static dev.redspartanlabs.ashlar.showcase.cascade.OverlayScenarios.e;

/**
 * The Modal and Drawer Tab-trap scenarios (S6), run on {@link FocusTrapBrowser}'s page with trusted Tab and Shift+Tab, by three suites:
 * {@link FocusTrapLegacyCharacterizationTest} (the frozen 621b881 scripts: {@link #SHARED} and {@link #LEGACY}, their escapes included),
 * {@link FocusTrapBehaviourTest} (the corrected scripts: {@link #SHARED} and {@link #FIXED}, plus the containment invariant on every Tab) and
 * {@link FocusTrapMutationTest}. {@link #LEGACY} and {@link #FIXED} hold the same actions in the same order, with the legacy outcome and the corrected one.
 *
 * <p>Every expectation names where focus actually is after a step ({@code active}, {@code in}, {@code tab}), never whether a key was prevented. The corrected
 * expectations follow the approved rule: between two elements Tab may land on, the browser moves focus; from the last one forward (the first one backward) it wraps; from an
 * element inside that Tab never lands on, it goes to the next (previous) one in document order, wrapping only when there is none; from outside, to the first one; with none at
 * all, to the surface.
 */
final class FocusTrapScenarios {

    private FocusTrapScenarios() {
    }

    private static String open(String o) {
        return "click:#open-" + o;
    }

    private static String close(String o) {
        return o + ":close";
    }

    private static final String MENU_TRIGGER = " [data-dropdown-menu-trigger]";

    static final List<OverlayScenarios.Scenario> SHARED = new ArrayList<>();
    static final List<OverlayScenarios.Scenario> LEGACY = new ArrayList<>();
    static final List<OverlayScenarios.Scenario> FIXED = new ArrayList<>();

    private static void shared(String name, List<String> actions, OverlayScenarios.Expect... expects) {
        SHARED.add(new OverlayScenarios.Scenario(name, actions, List.of(expects)));
    }

    /** One defect: the same actions, what the frozen scripts did and what the corrected ones do. */
    private static void defect(String name, List<String> actions, List<OverlayScenarios.Expect> legacy, List<OverlayScenarios.Expect> fixed) {
        LEGACY.add(new OverlayScenarios.Scenario("legacy " + name, actions, legacy));
        FIXED.add(new OverlayScenarios.Scenario(name, actions, fixed));
    }

    static {
        for (String kind : List.of("Modal", "Drawer")) {
            String k = kind.equals("Modal") ? "m-" : "d-";
            boolean modal = kind.equals("Modal");

            // ---------------------------------------------------------------- unchanged by the correction
            String p = k + "base";
            shared(kind + ": the close button takes focus, Tab wraps from the last control to it and Shift+Tab back", List.of(open(p), "focus:" + p + "-b", "key:Tab", "key:Shift+Tab"),
                    e(0, "active", close(p)), e(2, "active", close(p)), e(2, "in", p), e(3, "active", p + "-b"));
            p = k + "display-none";
            shared(kind + ": a trailing control with display:none is not a Tab stop", List.of(open(p), "focus:" + p + "-b", "key:Tab", FocusTrapBrowser.focusClose(p), "key:Shift+Tab"),
                    e(2, "active", close(p)), e(4, "active", p + "-b"));
            p = k + "hidden-ancestor";
            shared(kind + ": a trailing control under a hidden ancestor is not a Tab stop", List.of(open(p), "focus:" + p + "-b", "key:Tab", FocusTrapBrowser.focusClose(p), "key:Shift+Tab"),
                    e(2, "active", close(p)), e(4, "active", p + "-b"));
            p = k + "base";
            shared(kind + ": a control added while open is a Tab stop at once, and one disabled while open no longer is",
                    List.of(open(p), "js:document.querySelector('#" + p + " .ash-overlay__body').insertAdjacentHTML('beforeend','<button id=\"" + p + "-dyn\" type=\"button\">Added</button>')",
                            "focus:" + p + "-b", "key:Tab", "key:Tab", "js:document.getElementById('" + p + "-dyn').disabled=true", "focus:" + p + "-b", "key:Tab"),
                    e(3, "active", p + "-dyn"), e(4, "active", close(p)), e(7, "active", close(p)));
            shared(kind + ": Escape, the close button and the backdrop each give focus back to the opener",
                    List.of(open(p), "key:Escape", "settle", open(p), "settle", "click:#" + p + " [aria-label=\"Close\"]", "settle", open(p), "settle", "backdrop:" + p, "settle"),
                    e(2, "open", "-"), e(2, "active", "open-" + p), e(6, "open", "-"), e(6, "active", "open-" + p), e(10, "open", "-"), e(10, "active", "open-" + p));
            p = k + "surface";
            shared(kind + ": Tab from the surface itself (text was clicked) goes to its first control", List.of(open(p), "click:#" + p + "-text", "key:Tab"),
                    e(1, "active", p + ":surface"), e(2, "active", close(p)));
            p = k + "menu";
            shared(kind + ": a closed Dropdown Menu last: Tab from its trigger wraps, Shift+Tab from the close button lands on it",
                    List.of(open(p), FocusTrapBrowser.focusOn("#" + p + MENU_TRIGGER), "key:Tab", "key:Shift+Tab"),
                    e(1, "active", p + ":menu-trigger"), e(2, "active", close(p)), e(3, "active", p + ":menu-trigger"), e(3, "menu", "closed"));
            p = k + "menu-middle";
            // An entry in the middle of the overlay: the browser's own next and previous stops are inside, and the corrected trap must not move focus anywhere else.
            shared(kind + ": Tab from an entry of an open Dropdown Menu in the middle goes on to the next control and closes the menu",
                    List.of(open(p), FocusTrapBrowser.focusOn("#" + p + MENU_TRIGGER), "key:Enter", "wait:250", "key:Tab", "settle"),
                    e(3, "active", p + ":menu-entry"), e(3, "menu", "open"), e(4, "active", p + "-b"), e(5, "menu", "closed"), e(5, "active", p + "-b"));
            shared(kind + ": Shift+Tab from an entry of an open Dropdown Menu in the middle goes back to its trigger and closes the menu",
                    List.of(open(p), FocusTrapBrowser.focusOn("#" + p + MENU_TRIGGER), "key:Enter", "wait:250", "key:Shift+Tab", "settle"),
                    e(3, "active", p + ":menu-entry"), e(4, "active", p + ":menu-trigger"), e(5, "menu", "closed"));
            if (modal) {
                p = "m-one";
                shared("Modal: with one control and no close button, Tab and Shift+Tab stay on it", List.of(open(p), "key:Tab", "key:Shift+Tab"),
                        e(0, "active", p + "-only"), e(1, "active", p + "-only"), e(2, "active", p + "-only"));
                p = "m-zero";
                shared("Modal: with nothing to focus, the surface holds focus through Tab and Shift+Tab", List.of(open(p), "key:Tab", "key:Shift+Tab"),
                        e(0, "active", p + ":surface"), e(1, "active", p + ":surface"), e(2, "active", p + ":surface"));
                p = "m-backdrop";
                shared("Modal: after a click on a backdrop that does not close it, Tab goes to the first control",
                        List.of(open(p), "settle", "backdrop:" + p, "key:Tab"), e(2, "open", p), e(2, "active", "body"), e(3, "active", close(p)));
            } else {
                p = "d-zero";
                shared("Drawer: with its close button alone, Tab and Shift+Tab stay on it", List.of(open(p), "key:Tab", "key:Shift+Tab"),
                        e(0, "active", close(p)), e(1, "active", close(p)), e(2, "active", close(p)));
                p = "d-lead-link";
                shared("Drawer: a tabindex=-1 link after the close button is skipped by Tab", List.of(open(p), "key:Tab", "focus:" + p + "-b", "key:Tab"),
                        e(1, "active", p + "-a"), e(3, "active", close(p)));
                p = "d-base";
                shared("Drawer: focus left outside is brought back to the first control by Tab", List.of(open(p), "focus:pageafter2", "key:Tab"), e(2, "active", close(p)));
                shared("Drawer: focus left outside is brought back to the first control by Shift+Tab", List.of(open(p), "focus:pageafter2", "key:Shift+Tab"), e(2, "active", close(p)));
            }
            p = k + "nest";
            if (modal) {
                shared("Modal: after a Drawer opened from it closes, focus is back on its opener inside the Modal and Tab still wraps there",
                        List.of(open(p), "click:#" + p + "-open", "settle", "key:Escape", "settle", "key:Tab", "key:Shift+Tab"),
                        e(1, "open", "m-nest,d-nest"), e(1, "active", close("d-nest")), e(4, "open", "m-nest"), e(4, "active", p + "-open"), e(5, "active", close(p)),
                        e(6, "active", p + "-open"));
            }

            // ---------------------------------------------------------------- S6: tabindex="-1" counted, focus outside the candidates ignored
            p = k + "trail-link";
            defect(kind + ": Tab from the last control wraps past a trailing tabindex=-1 link, and Shift+Tab from the first never lands on it",
                    List.of(open(p), "focus:" + p + "-b", "key:Tab", FocusTrapBrowser.focusClose(p), "key:Shift+Tab"),
                    List.of(e(2, "in", "page"), e(4, "active", p + "-x"), e(4, "tab", "no")),
                    List.of(e(2, "active", close(p)), e(4, "active", p + "-b")));
            p = k + "trail-button";
            defect(kind + ": Tab from the last control wraps past a trailing tabindex=-1 button", List.of(open(p), "focus:" + p + "-b", "key:Tab", FocusTrapBrowser.focusClose(p), "key:Shift+Tab"),
                    List.of(e(2, "in", "page"), e(4, "active", p + "-x")),
                    List.of(e(2, "active", close(p)), e(4, "active", p + "-b")));
            if (modal) {
                p = "m-lead-link";
                defect("Modal: without a close button, a leading tabindex=-1 link neither takes the initial focus nor ends the Tab order",
                        List.of(open(p), "focus:" + p + "-a", "key:Shift+Tab", "focus:" + p + "-b", "key:Tab"),
                        List.of(e(0, "active", p + "-x"), e(2, "in", "page"), e(4, "active", p + "-x")),
                        List.of(e(0, "active", p + "-a"), e(2, "active", p + "-b"), e(4, "active", p + "-a")));
            }
            p = k + "select";
            defect(kind + ": a real Select last: Tab from its button wraps, Shift+Tab never lands on its hidden select",
                    List.of(open(p), "focus:" + p + "-sel-trigger", "key:Tab", FocusTrapBrowser.focusClose(p), "key:Shift+Tab"),
                    List.of(e(2, "in", "page"), e(4, "active", p + ":data-select-input"), e(4, "tab", "no")),
                    List.of(e(1, "active", p + "-sel-trigger"), e(2, "active", close(p)), e(4, "active", p + "-sel-trigger")));
            p = k + "combobox";
            defect(kind + ": a real Combobox last: Tab from its input wraps, Shift+Tab never lands on its hidden select",
                    List.of(open(p), "focus:" + p + "-cb-input", "key:Tab", FocusTrapBrowser.focusClose(p), "key:Shift+Tab"),
                    List.of(e(2, "in", "page"), e(4, "active", p + ":data-combobox-value"), e(4, "tab", "no")),
                    List.of(e(1, "active", p + "-cb-input"), e(2, "active", close(p)), e(4, "active", p + "-cb-input")));
            p = k + "date";
            defect(kind + ": a real Date Picker last: Tab from its button wraps, Shift+Tab never lands on its hidden input",
                    List.of(open(p), "focus:" + p + "-dp-trigger", "key:Tab", FocusTrapBrowser.focusClose(p), "key:Shift+Tab"),
                    List.of(e(2, "in", "page"), e(4, "active", p + ":data-date-picker-input"), e(4, "tab", "no")),
                    List.of(e(1, "active", p + "-dp-trigger"), e(2, "active", close(p)), e(4, "active", p + "-dp-trigger")));
            p = k + "tabs";
            defect(kind + ": a real tab list last: Tab from its selected tab wraps, Shift+Tab never lands on the unselected one",
                    List.of(open(p), "focus:" + p + "-tabs-tab-one", "key:Tab", FocusTrapBrowser.focusClose(p), "key:Shift+Tab"),
                    List.of(e(2, "in", "page"), e(4, "active", p + "-tabs-tab-two"), e(4, "tab", "no")),
                    List.of(e(2, "active", close(p)), e(4, "active", p + "-tabs-tab-one")));
            p = k + "menu";
            defect(kind + ": an open Dropdown Menu last: Tab from its trigger closes the menu and wraps",
                    List.of(open(p), "click:#" + p + MENU_TRIGGER, "wait:250", "key:Tab", "settle"),
                    List.of(e(2, "menu", "open"), e(3, "in", "page"), e(4, "menu", "closed")),
                    List.of(e(2, "menu", "open"), e(3, "active", close(p)), e(4, "menu", "closed"), e(4, "active", close(p))));
            defect(kind + ": an open Dropdown Menu last: Tab from one of its entries closes the menu and wraps",
                    List.of(open(p), FocusTrapBrowser.focusOn("#" + p + MENU_TRIGGER), "key:Enter", "wait:250", "key:Tab", "settle"),
                    List.of(e(3, "active", p + ":menu-entry"), e(4, "in", "page"), e(5, "menu", "closed")),
                    List.of(e(3, "active", p + ":menu-entry"), e(4, "active", close(p)), e(5, "menu", "closed"), e(5, "active", close(p))));
            if (modal) {
                p = "m-base";
                defect("Modal: focus left outside is brought back to the first control by Tab", List.of(open(p), "focus:pageafter2", "key:Tab"),
                        List.of(e(2, "in", "page")), List.of(e(2, "active", close(p))));
                defect("Modal: focus left outside is brought back to the first control by Shift+Tab", List.of(open(p), "focus:pageafter2", "key:Shift+Tab"),
                        List.of(e(2, "in", "page")), List.of(e(2, "active", close(p))));
                p = "m-zero";
                defect("Modal: with nothing to focus, focus left outside goes to the surface on Tab", List.of(open(p), "focus:pageafter2", "key:Tab"),
                        List.of(e(2, "in", "page")), List.of(e(2, "active", p + ":surface")));
            }
            p = k + "nest";
            if (modal) {
                defect("Modal: in a Drawer opened from it, Tab from the Drawer's last control wraps past its trailing tabindex=-1 link",
                        List.of(open(p), "click:#" + p + "-open", "settle", "focus:d-nest-b", "key:Tab", "key:Shift+Tab"),
                        List.of(e(1, "open", "m-nest,d-nest"), e(4, "in", "page")),
                        List.of(e(1, "open", "m-nest,d-nest"), e(4, "active", close("d-nest")), e(5, "active", "d-nest-b")));
            }

            // ---------------------------------------------------------------- S6b: disabled, inert and invisible controls counted
            p = k + "fieldset";
            defect(kind + ": a trailing button in a disabled fieldset is not a Tab stop", List.of(open(p), "focus:" + p + "-b", "key:Tab", FocusTrapBrowser.focusClose(p), "key:Shift+Tab"),
                    List.of(e(2, "in", "page")), List.of(e(2, "active", close(p)), e(4, "active", p + "-b")));
            p = k + "inert";
            defect(kind + ": a trailing button in an inert subtree is not a Tab stop", List.of(open(p), "focus:" + p + "-b", "key:Tab", FocusTrapBrowser.focusClose(p), "key:Shift+Tab"),
                    List.of(e(2, "in", "page")), List.of(e(2, "active", close(p)), e(4, "active", p + "-b")));
            p = k + "invisible";
            defect(kind + ": a trailing button with visibility:hidden is not a Tab stop", List.of(open(p), "focus:" + p + "-b", "key:Tab", FocusTrapBrowser.focusClose(p), "key:Shift+Tab"),
                    List.of(e(2, "in", "page")), List.of(e(2, "active", close(p)), e(4, "active", p + "-b")));

            // An aria-hidden control is something the browser's Tab does reach: the trap must not wrap onto it, nor stop short of the controls around it.
            p = k + "aria-hidden";
            defect(kind + ": a trailing aria-hidden button is never where Tab or Shift+Tab lands", List.of(open(p), "focus:" + p + "-b", "key:Tab", FocusTrapBrowser.focusClose(p), "key:Shift+Tab"),
                    List.of(e(2, "active", p + "-x"), e(2, "tab", "no"), e(4, "active", p + "-x")), List.of(e(2, "active", close(p)), e(4, "active", p + "-b")));

            // ---------------------------------------------------------------- S6c: focus on the surface
            p = k + "surface";
            defect(kind + ": Shift+Tab from the surface itself (text was clicked) goes to its last control", List.of(open(p), "click:#" + p + "-text", "key:Shift+Tab"),
                    List.of(e(1, "active", p + ":surface"), e(2, "in", "page")), List.of(e(1, "active", p + ":surface"), e(2, "active", p + "-b")));

            // ---------------------------------------------------------------- S6d: the Modal's backdrop that does not close it
            if (modal) {
                p = "m-backdrop";
                defect("Modal: after a click on a backdrop that does not close it, Shift+Tab brings focus back to the first control",
                        List.of(open(p), "settle", "backdrop:" + p, "key:Shift+Tab"),
                        List.of(e(2, "open", p), e(2, "active", "body"), e(3, "in", "page")), List.of(e(2, "open", p), e(3, "active", close(p))));
            }

            // ---------------------------------------------------------------- summary
            p = k + "summary";
            defect(kind + ": a trailing summary is a Tab stop", List.of(open(p), "focus:" + p + "-b", "key:Tab", "key:Tab", FocusTrapBrowser.focusClose(p), "key:Shift+Tab"),
                    List.of(e(2, "active", close(p))), List.of(e(2, "active", p + "-x"), e(3, "active", close(p)), e(5, "active", p + "-x")));
            defect(kind + ": Tab from a trailing summary wraps", List.of(open(p), "focus:" + p + "-x", "key:Tab"),
                    List.of(e(2, "in", "page")), List.of(e(2, "active", close(p))));
        }
    }

    /** Tab and Shift+Tab steps the given transcripts hold (a measure that the scenarios really pressed the keys they test). */
    static int tabSteps(List<OverlayScenarios.Scenario> scenarios) {
        return (int) scenarios.stream().flatMap(s -> s.actions().stream()).filter(a -> a.equals("key:Tab") || a.equals("key:Shift+Tab")).count();
    }

    /**
     * Runs every scenario on a fresh load of the page and returns its failures: every expectation it does not meet, and, when {@code contained}, every Tab or Shift+Tab that
     * breaks {@link #invariant}. An action that cannot be performed (an element not there to click) is a failure, reported with what happened so far.
     */
    static List<String> check(DevToolsSession cdp, String url, String where, List<OverlayScenarios.Scenario> scenarios, boolean contained) throws Exception {
        List<String> found = new ArrayList<>();
        for (OverlayScenarios.Scenario s : scenarios) {
            overlayOf(s);
            List<String> transcript = new ArrayList<>();
            try {
                cdp.navigate(url);
                OverlayBrowser.ready(cdp);
                for (String action : s.actions()) {
                    OverlayBrowser.perform(cdp, action);
                    transcript.add(action + " -> " + OverlayBrowser.snapshot(cdp));
                }
            } catch (IllegalStateException ex) {
                found.add(where + " | " + s.name() + " | step " + transcript.size() + " (" + s.actions().get(transcript.size()) + ") could not be performed: " + ex.getMessage()
                        + " | after " + (transcript.isEmpty() ? "loading" : transcript.get(transcript.size() - 1)));
                continue;
            }
            // The record of where focus went, in the test report: every Tab and Shift+Tab, and the step before it.
            for (int step = 0; step < transcript.size(); step++) {
                if (s.actions().get(step).startsWith("key:Tab") || s.actions().get(step).startsWith("key:Shift+Tab")) {
                    String before = step == 0 ? "-" : OverlayBrowser.field(transcript.get(step - 1), "active");
                    System.out.println("FOCUS-TRAP " + where + " | " + s.name() + " | step " + step + " " + s.actions().get(step) + ": " + before + " -> "
                            + OverlayBrowser.field(transcript.get(step), "active") + " (in " + OverlayBrowser.field(transcript.get(step), "in") + ", tab "
                            + OverlayBrowser.field(transcript.get(step), "tab") + ")");
                }
            }
            found.addAll(OverlayScenarios.failures(where, s, transcript));
            if (contained) {
                invariant(s, transcript).forEach(f -> found.add(where + " | containment | " + f));
            }
        }
        return found;
    }

    /** The overlay a scenario opens: its first action clicks {@code #open-<overlay>}. */
    static String overlayOf(OverlayScenarios.Scenario s) {
        String first = s.actions().get(0);
        if (!first.startsWith("click:#open-")) {
            throw new IllegalStateException("a scenario starts by opening its overlay: " + s.name());
        }
        return first.substring("click:#open-".length());
    }

    /**
     * The containment invariant, on every Tab and Shift+Tab of a transcript run against the corrected scripts: focus is in the topmost open overlay, on an element Tab may
     * land on, or on the surface of an overlay with nothing else to focus ({@code m-zero}).
     */
    static List<String> invariant(OverlayScenarios.Scenario s, List<String> transcript) {
        List<String> found = new ArrayList<>();
        for (int step = 0; step < transcript.size(); step++) {
            String action = s.actions().get(step);
            if (!action.equals("key:Tab") && !action.equals("key:Shift+Tab")) {
                continue;
            }
            String line = transcript.get(step);
            String[] open = OverlayBrowser.field(line, "open").split(",");
            String top = open[open.length - 1];
            String active = OverlayBrowser.field(line, "active");
            boolean surfaceAllowed = active.equals("m-zero:surface");
            if (!OverlayBrowser.field(line, "in").equals(top)) {
                found.add(s.name() + " | step " + step + " (" + action + "): focus is not in the topmost overlay " + top + " | " + line);
            } else if (!OverlayBrowser.field(line, "tab").equals("yes") && !surfaceAllowed) {
                found.add(s.name() + " | step " + step + " (" + action + "): focus is on an element Tab never lands on | " + line);
            }
        }
        return found;
    }
}
