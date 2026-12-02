package mcopt.metal.own;

import java.util.concurrent.atomic.AtomicLongArray;

/** M3 Lab: fixed, insert-only int->positive-int table. Lock-free readers; synchronized writers.
 * One atomic word publishes key and value together. No deleted slots and no key sentinel.
 * Float raw-bit keys, including signed zero and NaN payloads, are preserved exactly.
 */
final class OwnIntTable {
    private final AtomicLongArray slots;
    private final int mask;
    private int size;

    OwnIntTable(int capacity) {
        if (capacity < 2 || Integer.bitCount(capacity) != 1)
            throw new IllegalArgumentException("power-of-two capacity required");
        slots = new AtomicLongArray(capacity);
        mask = capacity - 1;
    }

    int get(int key) {
        int slot = mix(key) & mask;
        for (int n = 0; n < slots.length(); n++, slot = (slot + 1) & mask) {
            long word = slots.getAcquire(slot);
            if (word == 0) return 0;
            if ((int)(word >>> 32) == key) return (int)word;
        }
        return 0;
    }

    synchronized int putIfAbsent(int key, int value) {
        if (value <= 0) throw new IllegalArgumentException("positive value required");
        int slot = mix(key) & mask;
        for (int n = 0; n < slots.length(); n++, slot = (slot + 1) & mask) {
            long word = slots.getAcquire(slot);
            if (word == 0) {
                slots.setRelease(slot, ((long)key << 32) | (value & 0xffffffffL));
                size++;
                return value;
            }
            if ((int)(word >>> 32) == key) return (int)word;
        }
        throw new IllegalStateException("table full");
    }

    synchronized int size() { return size; }
    private static int mix(int key) {
        key ^= key >>> 16;
        key *= 0x7feb352d;
        key ^= key >>> 15;
        key *= 0x846ca68b;
        return key ^ (key >>> 16);
    }
}
