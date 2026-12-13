package dev.nebula.util;

/** Shared performance level (0 = full quality, 1 = reduced, 2 = minimal). Written by the Optimization module. */
public final class Perf {
    private Perf() {}

    public static volatile int level;
}
