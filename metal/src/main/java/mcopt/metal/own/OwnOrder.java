package mcopt.metal.own;

import java.util.Arrays;

/** M3 Lab: stable ordering indices using a reusable primitive array, render-thread confined. */
final class OwnOrder {
    private long[] keys = new long[64];
    void ensure(int size) {
        if (size > keys.length) keys = new long[Math.max(size, keys.length * 2)];
    }
    void set(int index, int position) {
        keys[index] = ((long)position << 32) | (index & 0xffffffffL);
    }
    void sort(int size) { Arrays.sort(keys, 0, size); }
    int index(int sortedIndex) { return (int)keys[sortedIndex]; }
}
