package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.Test;

/** TEMPORARY DIAGNOSTIC for issue #34, not for merge: the negative controls, the whole Table comparison under condition B, and sampling. See {@link TablePartialRasterExperiment}. */
class TablePartialRasterStudyTest {

    @Test
    void measure() throws Exception {
        TablePartialRasterExperiment.run("TablePartialRasterStudyTest", 341L, true);
    }
}
