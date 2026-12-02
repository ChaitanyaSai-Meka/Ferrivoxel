package mcopt.metal.own;

/** M3 Metal Lab modification: configurable headroom, with the original 3 GiB safety limit. */
final class OwnArenaGrowth {
    private OwnArenaGrowth() {}

    static int nextCapacity(int capacity, int need, int unitBytes, int percent) {
        if (capacity <= 0 || need <= 0 || unitBytes <= 0)
            throw new IllegalArgumentException("positive capacity, need and unit size required");
        if (percent < 125 || percent > 200)
            throw new IllegalArgumentException("growth percent must be 125..200");
        long maximum = Math.min(Integer.MAX_VALUE, (3L << 30) / unitBytes);
        long required = (long) capacity + need;
        if (required > maximum)
            throw new IllegalStateException("mcopt-own: arena over 3 GB");
        // Original 200% behavior is preserved below the safety boundary. A lower factor also
        // reduces oversized-request headroom. Always leave a contiguous tail fitting need.
        long geometric = ((long) capacity * percent + 99) / 100;
        long requestGrowth = capacity + ((long) need * percent + 99) / 100;
        return (int) Math.min(maximum, Math.max(required, Math.max(geometric, requestGrowth)));
    }

    static int configuredPercent(String value) {
        try {
            int n = Integer.parseInt(value);
            if (n >= 125 && n <= 200) return n;
        } catch (NumberFormatException ignored) { }
        return 200; // Invalid configuration keeps upstream behavior.
    }
}
