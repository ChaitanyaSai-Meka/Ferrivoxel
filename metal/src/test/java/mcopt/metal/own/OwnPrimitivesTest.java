package mcopt.metal.own;

import java.util.*;
import java.util.concurrent.*;

public final class OwnPrimitivesTest {
    private static void check(boolean b) { if (!b) throw new AssertionError(); }
    public static void main(String[] args) throws Exception {
        OwnIntTable table = new OwnIntTable(8192);
        Map<Integer,Integer> expected = new HashMap<>();
        Random r = new Random(0x263);
        int[] special = {0, Integer.MIN_VALUE, Integer.MAX_VALUE, -1, 0x7fc00001, 0x7fc00002};
        for (int key : special) expected.put(key, expected.size() + 61440);
        while (expected.size() < 4096) expected.putIfAbsent(r.nextInt(), expected.size() + 61440);
        for (var e : expected.entrySet()) check(table.putIfAbsent(e.getKey(),e.getValue()) == e.getValue());
        for (var e : expected.entrySet()) {
            check(table.get(e.getKey()) == e.getValue());
            check(table.putIfAbsent(e.getKey(), 7) == e.getValue());
        }
        check(table.size() == 4096);
        for (int i=0;i<100000;i++) { int key=r.nextInt(); check(table.get(key)==expected.getOrDefault(key,0)); }
        OwnIntTable full=new OwnIntTable(2);
        full.putIfAbsent(0,1);full.putIfAbsent(-1,2);
        check(full.get(1)==0);
        try {full.putIfAbsent(2,3);throw new AssertionError();} catch(IllegalStateException correct) {}
        try {full.putIfAbsent(2,0);throw new AssertionError();} catch(IllegalArgumentException correct) {}
        OwnIntTable concurrent = new OwnIntTable(8192);
        try (ExecutorService pool = Executors.newFixedThreadPool(8)) {
            List<Future<?>> jobs = new ArrayList<>();
            for (int t=0;t<4;t++) {
                final int first=t*1000;
                jobs.add(pool.submit(()->{ for(int i=first;i<first+1000;i++) concurrent.putIfAbsent(i,i+1); }));
                jobs.add(pool.submit(()->{ for(int k=0;k<100;k++) for(int i=0;i<4000;i++) {
                    int value=concurrent.get(i);check(value==0||value==i+1);
                }}));
            }
            for(Future<?> job:jobs)job.get();
        }
        check(concurrent.size()==4000);
        for(int i=0;i<4000;i++)check(concurrent.get(i)==i+1);
        OwnOrder order=new OwnOrder();
        for(int n:new int[]{0,1,2,63,64,65,256,2048,3,0}) {
            int[] positions=new int[n];Integer[] indices=new Integer[n];
            order.ensure(n);
            for(int i=0;i<n;i++) { positions[i]=r.nextInt(40)-20;indices[i]=i;order.set(i,positions[i]); }
            Arrays.sort(indices,Comparator.comparingInt(i->positions[i]));
            order.sort(n);
            for(int i=0;i<n;i++)check(order.index(i)==indices[i]);
        }
        order.ensure(3);order.set(0,Integer.MAX_VALUE);order.set(1,Integer.MIN_VALUE);order.set(2,0);order.sort(3);
        check(order.index(0)==1&&order.index(1)==2&&order.index(2)==0);
        System.out.println("PASS: primitive table collisions, full-table termination, concurrency, raw keys, stable ordering and reuse");
    }
}
