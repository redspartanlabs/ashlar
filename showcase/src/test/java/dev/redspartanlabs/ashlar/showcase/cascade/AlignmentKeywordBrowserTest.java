package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The premise {@link AlignmentKeyword} rests on, measured in the browser that runs the tests: {@code flex-start} and {@code flow-start}, and {@code flex-end} and
 * {@code flow-end}, place a box at the same position, and the browser's computed value for {@code flex-start}/{@code flex-end} is one of the two spellings and nothing else.
 *
 * <p>Equivalence is judged on rendered geometry (the position and size of the box inside its container, and the container's own size) for the six alignment properties, in flex
 * rows and columns (and both reversed), grids and blocks, in both directions and three writing modes. It is never judged on a keyword being accepted: a browser that does not
 * understand {@code flow-end} drops the declaration and lays the box out as if nothing had been written, which would look "equal" to {@code flex-start} and must not count. So a
 * cell only counts when the browser read the {@code flow-*} value back as set and {@code CSS.supports} agrees, and the browser's own claim is held against it: a browser that
 * <em>reports</em> {@code flow-end} as a computed value must also accept it and place the box where {@code flex-end} does.
 *
 * <p>The judgment first checks its own instruments (controls): a made-up keyword is refused, {@code end} and {@code start} are measured as different from {@code flex-end} and
 * {@code flex-start} where they are different, and the two ends are measured as different for every property, so a comparison that could not fail cannot pass here.
 * {@link AlignmentKeywordTest} feeds {@link #check} reports with each premise broken and requires that it fail.
 */
class AlignmentKeywordBrowserTest {

    private static final String PAGE = "<!doctype html><html><head><meta charset=\"utf-8\"><title>alignment</title></head><body style=\"margin:0\"></body></html>";

    static final List<String> PROPERTIES = List.of("justify-content", "align-items", "align-content", "align-self", "justify-items", "justify-self");

    /** One line per fact: {@code BROWSER}, {@code CELL} and {@code CONTROL}, tab separated. */
    private static final String SCRIPT = """
            (function () {
              var PROPS = %s;
              var kinds = ['flex-row', 'flex-column', 'flex-row-reverse', 'flex-column-reverse', 'grid', 'block'];
              var containerProps = { flex: ['justify-content', 'align-items', 'align-content'], grid: ['justify-content', 'align-content', 'justify-items', 'align-items'], block: ['justify-content', 'align-content'] };
              var childProps = { flex: ['align-self'], grid: ['justify-self', 'align-self'], block: [] };
              var out = [];
              out.push('BROWSER\\t' + navigator.userAgent);
              var host = document.body;
              function place(kind, dir, wm, where, prop, value) {
                var base = kind === 'block' ? 'display:block' : kind === 'grid' ? 'display:grid;grid-template-columns:60px;grid-template-rows:30px'
                  : 'display:flex;flex-wrap:wrap;flex-direction:' + kind.slice(5);
                var css = base + ';direction:' + dir + ';writing-mode:' + wm + ';width:200px;height:100px;position:relative';
                host.innerHTML = '<div id="box" style="' + css + '"><div id="kid" style="width:60px;height:30px;flex:none;box-sizing:border-box"></div></div>';
                var box = document.getElementById('box'), kid = document.getElementById('kid');
                var target = where === 'container' ? box : kid;
                target.style.setProperty(prop, value);
                var b = box.getBoundingClientRect(), k = kid.getBoundingClientRect();
                var r = function (n) { return Math.round(n * 100) / 100; };
                return {
                  accepted: target.style.getPropertyValue(prop) === value,
                  computed: getComputedStyle(target).getPropertyValue(prop),
                  geometry: [r(k.left - b.left), r(k.top - b.top), r(k.width), r(k.height), r(b.width), r(b.height)].join(',')
                };
              }
              var differs = {}; PROPS.forEach(function (p) { differs[p] = 0; });
              var endVersusFlexEnd = 0, startVersusFlexStart = 0;
              kinds.forEach(function (kind) {
                ['ltr', 'rtl'].forEach(function (dir) {
                  ['horizontal-tb', 'vertical-rl', 'vertical-lr'].forEach(function (wm) {
                    var family = kind.indexOf('flex') === 0 ? 'flex' : kind;
                    var props = containerProps[family].map(function (p) { return ['container', p]; }).concat(childProps[family].map(function (p) { return ['child', p]; }));
                    props.forEach(function (wp) {
                      var where = wp[0], prop = wp[1], key = [kind, dir, wm, prop].join(' | ');
                      var fs = place(kind, dir, wm, where, prop, 'flex-start'), fe = place(kind, dir, wm, where, prop, 'flex-end');
                      if (fs.geometry !== fe.geometry) differs[prop]++;
                      if (place(kind, dir, wm, where, prop, 'end').geometry !== fe.geometry) endVersusFlexEnd++;
                      if (place(kind, dir, wm, where, prop, 'start').geometry !== fs.geometry) startVersusFlexStart++;
                      [['flex-start', 'flow-start', fs], ['flex-end', 'flow-end', fe]].forEach(function (pair) {
                        var flow = place(kind, dir, wm, where, prop, pair[1]);
                        out.push(['CELL', key, pair[0], pair[2].accepted ? 1 : 0, pair[2].computed, pair[1], flow.accepted ? 1 : 0, CSS.supports(prop, pair[1]) ? 1 : 0, flow.computed,
                          pair[2].geometry === flow.geometry ? 1 : 0, pair[2].geometry, flow.geometry].join('\\t'));
                      });
                    });
                  });
                });
              });
              var bogus = place('flex-row', 'ltr', 'horizontal-tb', 'container', 'justify-content', 'flow-sideways');
              out.push('CONTROL\\tbogus\\t' + (bogus.accepted ? 1 : 0) + '\\t' + (CSS.supports('justify-content', 'flow-sideways') ? 1 : 0));
              out.push('CONTROL\\tendDiffersFromFlexEnd\\t' + endVersusFlexEnd);
              out.push('CONTROL\\tstartDiffersFromFlexStart\\t' + startVersusFlexStart);
              PROPS.forEach(function (p) { out.push('CONTROL\\tendsDiffer\\t' + p + '\\t' + differs[p]); });
              return out.join('\\n');
            })()
            """.formatted("['" + String.join("', '", PROPERTIES) + "']");

    private record Cell(String key, String flexKeyword, boolean flexAccepted, String flexComputed, String flowKeyword, boolean flowAccepted, boolean flowSupported, String flowComputed,
                        boolean sameGeometry, String flexGeometry, String flowGeometry) {
    }

    @Test
    @Timeout(240)
    void flexAndFlowSpellingsPlaceABoxIdenticallyAndTheBrowserReportsNothingElseForFlex() throws Exception {
        var chrome = HeadlessChrome.find();
        if (chrome.isEmpty()) {
            if (System.getenv("CI") != null || "true".equalsIgnoreCase(System.getenv("ASHLAR_REQUIRE_BROWSER"))) {
                throw new IllegalStateException("Chrome is required (CI or ASHLAR_REQUIRE_BROWSER set) but was not found.");
            }
            Assumptions.abort("Chrome not found; the alignment keyword equivalence was not measured");
        }
        String report;
        try (CascadeFixtureServer server = new CascadeFixtureServer(Files.createTempDirectory("ashlar-alignment")); DevToolsSession cdp = new DevToolsSession(chrome.get())) {
            cdp.navigate(server.registerRaw(PAGE));
            report = cdp.evaluate(SCRIPT);
        }
        List<String> problems = problems(report);
        assertTrue(problems.isEmpty(), () -> problems.size() + " problem(s):\n" + String.join("\n", problems.subList(0, Math.min(40, problems.size()))));
    }

    /** The judgment, apart from the browser, so that {@link AlignmentKeywordTest} can feed it a report with a premise broken. Empty when the premise holds. */
    static List<String> problems(String report) {
        List<Cell> cells = new ArrayList<>();
        Map<String, List<String[]>> controls = new HashMap<>();
        String browser = "?";
        for (String line : report.split("\n")) {
            String[] f = line.split("\t", -1);
            switch (f[0]) {
                case "BROWSER" -> browser = f[1];
                case "CELL" -> cells.add(new Cell(f[1], f[2], f[3].equals("1"), f[4], f[5], f[6].equals("1"), f[7].equals("1"), f[8], f[9].equals("1"), f[10], f[11]));
                case "CONTROL" -> controls.computeIfAbsent(f[1], k -> new ArrayList<>()).add(f);
                default -> throw new IllegalStateException("unexpected report line: " + line);
            }
        }
        List<String> problems = new ArrayList<>();
        if (cells.isEmpty()) {
            problems.add("no cells were measured");
        }

        // The instruments first.
        String[] bogus = controls.get("bogus").get(0);
        if (!bogus[2].equals("0") || !bogus[3].equals("0")) {
            problems.add("control: a made-up keyword (flow-sideways) was not refused (read back as set: " + bogus[2] + ", CSS.supports: " + bogus[3] + "), so acceptance cannot be told from refusal");
        }
        if (Integer.parseInt(controls.get("endDiffersFromFlexEnd").get(0)[2]) == 0) {
            problems.add("control: 'end' was never placed differently from 'flex-end', so the comparison cannot tell a different keyword from an equal one");
        }
        if (Integer.parseInt(controls.get("startDiffersFromFlexStart").get(0)[2]) == 0) {
            problems.add("control: 'start' was never placed differently from 'flex-start', so the comparison cannot tell a different keyword from an equal one");
        }
        Set<String> measured = new HashSet<>();
        for (String[] c : controls.getOrDefault("endsDiffer", List.of())) {
            if (Integer.parseInt(c[3]) > 0) {
                measured.add(c[2]);
            }
        }
        for (String p : PROPERTIES) {
            if (!measured.contains(p)) {
                problems.add("control: flex-start and flex-end were never placed differently for " + p + ", so its equivalence would be vacuous");
            }
        }

        // The premise, cell by cell.
        int compared = 0, notUnderstood = 0, reportedFlow = 0;
        for (Cell c : cells) {
            String where = c.key() + " | " + c.flexKeyword();
            if (!c.flexAccepted()) {
                problems.add(where + ": the browser did not accept " + c.flexKeyword() + " as set");
            }
            if (!AlignmentKeyword.same(c.flexKeyword(), c.flexComputed())) {
                problems.add(where + ": computed value is '" + c.flexComputed() + "', which is neither " + c.flexKeyword() + " nor its flow spelling");
            }
            boolean understood = c.flowAccepted() && c.flowSupported();
            if (c.flowAccepted() != c.flowSupported()) {
                problems.add(where + ": " + c.flowKeyword() + (c.flowAccepted() ? " was" : " was not") + " read back as set but CSS.supports says " + c.flowSupported());
            }
            if (c.flexComputed().equals(c.flowKeyword())) {
                reportedFlow++;
                if (!understood) {
                    problems.add(where + ": the browser reports " + c.flowKeyword() + " as the computed value but does not accept it as a value");
                }
            }
            if (!understood) {
                notUnderstood++;        // dropped declaration: its geometry is the browser's fallback and says nothing about the keyword
                continue;
            }
            compared++;
            if (!c.sameGeometry()) {
                problems.add(where + ": " + c.flexKeyword() + " is at [" + c.flexGeometry() + "] but " + c.flowKeyword() + " is at [" + c.flowGeometry()
                        + "] (left, top, width, height, container width, container height)");
            }
            if (!AlignmentKeyword.same(c.flexKeyword(), c.flowComputed())) {
                problems.add(where + ": computed value of " + c.flowKeyword() + " is '" + c.flowComputed() + "'");
            }
        }
        System.out.println("[alignment-keyword] " + browser + ": " + cells.size() + " flex/flow pairs; " + compared + " compared (flow spelling understood), " + notUnderstood
                + " not compared (not understood); computed value reported as flow-start/flow-end in " + reportedFlow);
        return problems;
    }
}
