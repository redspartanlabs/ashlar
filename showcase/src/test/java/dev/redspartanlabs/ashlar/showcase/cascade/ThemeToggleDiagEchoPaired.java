package dev.redspartanlabs.ashlar.showcase.cascade;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

/**
 * TEMPORARY DIAGNOSTIC, not for merge: arms A1 (legacy/legacy) and A2 (migrated/migrated), interleaved. It measures and prints; it asserts nothing. See {@link ThemeToggleRasterDiagnostic}. The class name only decides which CI shard it runs in.
 */
class ThemeToggleDiagEchoPaired {

    @Test
    void measure() throws Exception {
        ThemeToggleRasterDiagnostic.run("ThemeToggleDiagEchoPaired", List.of(ThemeToggleRasterDiagnostic.Arm.A1, ThemeToggleRasterDiagnostic.Arm.A2), Duration.ofMinutes(25));
    }
}
