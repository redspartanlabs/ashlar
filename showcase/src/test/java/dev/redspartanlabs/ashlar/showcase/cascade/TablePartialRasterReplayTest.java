package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.Test;

/** TEMPORARY DIAGNOSTIC for issue #34, not for merge: sampling, on a second runner. See {@link TablePartialRasterExperiment}. */
class TablePartialRasterReplayTest {

    @Test
    void measure() throws Exception {
        TablePartialRasterExperiment.run("TablePartialRasterReplayTest", 342L, false);
    }
}
