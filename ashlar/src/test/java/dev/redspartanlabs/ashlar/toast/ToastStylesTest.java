package dev.redspartanlabs.ashlar.toast;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pins what {@link ToastStyles} emits: Ashlar's own classes and nothing else. A Tailwind
 * utility sneaking back in would make the toast depend on Tailwind again.
 */
class ToastStylesTest {

    @ParameterizedTest
    @EnumSource(ToastVariant.class)
    void everyVariantIsTheBaseClassPlusItsOwnModifier(ToastVariant variant) {
        assertEquals("ash-toast ash-toast--" + variant.name().toLowerCase(Locale.ROOT), ToastStyles.container(variant));
    }

    @Test
    void theFiveVariantsMapToTheFiveDocumentedModifiers() {
        assertEquals(List.of("ash-toast ash-toast--success", "ash-toast ash-toast--info", "ash-toast ash-toast--warning",
                        "ash-toast ash-toast--danger", "ash-toast ash-toast--neutral"),
                List.of(ToastVariant.values()).stream().map(ToastStyles::container).toList());
    }

    @ParameterizedTest
    @EnumSource(ToastVariant.class)
    void everyEmittedClassIsAnAshToastClass(ToastVariant variant) {
        for (String classes : List.of(ToastStyles.container(variant), ToastStyles.icon(variant))) {
            for (String token : classes.split(" ")) {
                assertTrue(token.matches("ash-toast(--[a-z]+|__[a-z]+)?"), variant + " emitted a non-toast class: " + token);
            }
        }
    }

    @ParameterizedTest
    @EnumSource(ToastVariant.class)
    void theIconClassIsTheSameForEveryVariant(ToastVariant variant) {
        // The variant's colours come from the container's --ash-toast-* properties, not from a per-variant icon class.
        assertEquals("ash-toast__icon", ToastStyles.icon(variant));
    }
}
