package mcopt.metal.own;

import java.lang.management.ManagementFactory;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/** Isolated synthetic CPU probe; not an FPS or M3 benchmark. */
public final class OwnLookupBench {
    private static volatile long sink;
    public static void main(String[] args) {
        OwnIntTable primitive=new OwnIntTable(8192);
        ConcurrentHashMap<Integer,Integer> boxed=new ConcurrentHashMap<>();
        int[] keys=new int[4096];Random random=new Random(263);
        for(int i=0;i<keys.length;i++) { keys[i]=random.nextInt();primitive.putIfAbsent(keys[i],61440+i);boxed.put(keys[i],61440+i); }
        var threads=(com.sun.management.ThreadMXBean)ManagementFactory.getThreadMXBean();
        threads.setThreadAllocatedMemoryEnabled(true);
        System.out.println("implementation,trial,ns_per_lookup,allocated_bytes_per_lookup,checksum");
        for(int trial=-5;trial<8;trial++)for(int j=0;j<2;j++) {
            boolean usePrimitive=((trial+j)&1)==0;long sum=0;
            long before=threads.getCurrentThreadAllocatedBytes(),start=System.nanoTime();
            int count=4096*1000;
            if(usePrimitive)for(int n=0;n<count;n++)sum+=primitive.get(keys[n&4095]);
            else for(int n=0;n<count;n++)sum+=boxed.get(keys[n&4095]);
            long elapsed=System.nanoTime()-start,bytes=threads.getCurrentThreadAllocatedBytes()-before;sink=sum;
            if(trial>=0)System.out.printf(java.util.Locale.ROOT,"%s,%d,%.4f,%.4f,%d%n",usePrimitive?"primitive":"boxed",trial,elapsed/(double)count,bytes/(double)count,sum);
        }
    }
}
