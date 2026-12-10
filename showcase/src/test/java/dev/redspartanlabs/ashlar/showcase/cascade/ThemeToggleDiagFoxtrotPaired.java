package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

/**
 * TEMPORARY DIAGNOSTIC, not for merge: arms A3 (reversed order) and A0 (baseline reference), interleaved. It measures and prints; it asserts nothing. See {@link ThemeToggleRasterDiagnostic}. The class name only decides which CI shard it runs in.
 */
class ThemeToggleDiagFoxtrotPaired {

    @Test
    void measure() throws Exception {
        ThemeToggleRasterDiagnostic.run("ThemeToggleDiagFoxtrotPaired", List.of(ThemeToggleRasterDiagnostic.Arm.A3, ThemeToggleRasterDiagnostic.Arm.A0), Duration.ofMinutes(25));
    }
}
