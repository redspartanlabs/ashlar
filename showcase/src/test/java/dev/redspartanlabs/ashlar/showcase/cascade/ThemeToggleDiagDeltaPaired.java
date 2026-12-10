package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

/**
 * TEMPORARY DIAGNOSTIC, not for merge: arms A0 (baseline) and A4 (--disable-partial-raster), interleaved, one of two independent samples. It measures and prints; it asserts nothing. See {@link ThemeToggleRasterDiagnostic}. The class name only decides which CI shard it runs in.
 */
class ThemeToggleDiagDeltaPaired {

    @Test
    void measure() throws Exception {
        ThemeToggleRasterDiagnostic.run("ThemeToggleDiagDeltaPaired", List.of(ThemeToggleRasterDiagnostic.Arm.A0, ThemeToggleRasterDiagnostic.Arm.A4), Duration.ofMinutes(25));
    }
}
