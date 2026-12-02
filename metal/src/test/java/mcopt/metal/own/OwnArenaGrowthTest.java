package mcopt.metal.own;

import java.util.ArrayList;
import java.util.Random;

public final class OwnArenaGrowthTest {
    private static int checks;
    private static void check(boolean value) {
        checks++;
        if (!value) throw new AssertionError("check " + checks);
    }
    public static void main(String[] args) {
        check(OwnArenaGrowth.configuredPercent(null) == 200);
        check(OwnArenaGrowth.configuredPercent("oops") == 200);
        check(OwnArenaGrowth.configuredPercent("201") == 200);
        check(OwnArenaGrowth.configuredPercent("124") == 200);
        check(OwnArenaGrowth.configuredPercent("150") == 150);
        check(OwnArenaGrowth.nextCapacity(100, 1, 64, 150) == 150);
        check(OwnArenaGrowth.nextCapacity(100, 1000, 64, 150) == 1600);
        int max = (int)((3L << 30) / 64);
        check(OwnArenaGrowth.nextCapacity(max - 8, 8, 64, 150) == max);
        try { OwnArenaGrowth.nextCapacity(max, 1, 64, 150); throw new AssertionError(); }
        catch (IllegalStateException expected) { checks++; }
        try { OwnArenaGrowth.nextCapacity(Integer.MAX_VALUE, Integer.MAX_VALUE, 64, 200); throw new AssertionError(); }
        catch (IllegalStateException expected) { checks++; }
        // Preserve upstream sizing at 200% for normal requests, including large requests.
        Random r = new Random(31337);
        for (int i = 0; i < 10000; i++) {
            int cap = r.nextInt(1000000) + 1, need = r.nextInt(1000000) + 1;
            check(OwnArenaGrowth.nextCapacity(cap, need, 64, 200) == Math.max(cap * 2, cap + need * 2));
        }
        // Leave large holes at the beginning, middle and end, plus a small interior gap.
        OwnAlloc sparse = new OwnAlloc(32);
        for (int i = 0; i < 32; i++) check(sparse.alloc(1) == i);
        sparse.free(0, 4); sparse.free(10, 6); sparse.free(20, 1); sparse.free(27, 5);
        java.util.BitSet copied = new java.util.BitSet();
        sparse.visitCopyRanges(4, (start, length) -> copied.set(start, start + length));
        java.util.BitSet expected = new java.util.BitSet();
        expected.set(4, 10); expected.set(16, 27);
        check(expected.equals(copied));
        // Exercise real upstream best-fit allocator under fragmentation and variable growth.
        for (int factor : new int[]{125, 150, 200}) {
            OwnAlloc alloc = new OwnAlloc(128);
            ArrayList<int[]> live = new ArrayList<>();
            long total = 0;
            for (int i = 0; i < 20000; i++) {
                if (!live.isEmpty() && r.nextBoolean()) {
                    int[] a = live.remove(r.nextInt(live.size()));
                    alloc.free(a[0], a[1]); total -= a[1];
                } else {
                    int n = r.nextInt(200) + 1, start = alloc.alloc(n);
                    if (start < 0) {
                        alloc.grow(OwnArenaGrowth.nextCapacity(alloc.capacity(), n, 64, factor));
                        start = alloc.alloc(n);
                    }
                    check(start >= 0 && (long) start + n <= alloc.capacity());
                    for (int[] a : live) check(start + n <= a[0] || a[0] + a[1] <= start);
                    live.add(new int[]{start,n}); total += n;
                }
                check(alloc.used() == total);
            }
            for (int[] a : live) alloc.free(a[0], a[1]);
            check(alloc.used() == 0);
            check(alloc.alloc(alloc.capacity()) == 0); // Adjacent ranges coalesce after growth.
        }
        System.out.println("PASS: " + checks + " allocator/policy checks (deterministic seed)");
    }
}
