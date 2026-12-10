package dev.redspartanlabs.ashlar.toast;

import java.util.Locale;

/**
 * The single place that maps a toast variant to its CSS classes.
 *
 * <p>The classes are Ashlar's own ({@code ash-toast} plus one {@code ash-toast--<variant>}
 * modifier, and {@code ash-toast__*} element classes), styled by {@code components/toast.css} in
 * the generated {@code ashlar.css}. They no longer depend on Tailwind.
 *
 * <p>Visibility is driven by the {@code data-toast-state} attribute
 * ({@code hidden | closed | open}) rather than by classes toast.js adds and
 * removes: the stylesheet's {@code [data-toast-state=...]} rules mean JavaScript
 * only ever changes that one attribute, and never needs its own copy of any
 * class name.
 *
 * <p>The variant now lives in one place - the container's modifier class, which sets the
 * {@code --ash-toast-accent} and {@code --ash-toast-icon} colour properties. So {@link #icon}
 * keeps its signature (it is public API) but returns the same class for every variant.
 */
public final class ToastStyles {

    private ToastStyles() {
    }

    /** The full class string for a toast: the base class and exactly one variant modifier. */
    public static String container(ToastVariant variant) {
        return "ash-toast ash-toast--" + variant.name().toLowerCase(Locale.ROOT);
    }

    /** The icon's class. Its colour comes from the container's variant, not from this class. */
    public static String icon(ToastVariant variant) {
        return "ash-toast__icon";
    }
}
