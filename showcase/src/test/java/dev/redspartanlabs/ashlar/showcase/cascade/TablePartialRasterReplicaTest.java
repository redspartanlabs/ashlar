package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.Test;

/** TEMPORARY DIAGNOSTIC for issue #34, not for merge: sampling, on a third runner. See {@link TablePartialRasterExperiment}. */
class TablePartialRasterReplicaTest {

    @Test
    void measure() throws Exception {
        TablePartialRasterExperiment.run("TablePartialRasterReplicaTest", 343L, false);
    }
}
