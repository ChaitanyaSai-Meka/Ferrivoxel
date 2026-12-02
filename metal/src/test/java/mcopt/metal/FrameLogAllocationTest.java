package mcopt.metal;

public final class FrameLogAllocationTest {
    public static void main(String[] args) throws Exception {
        boolean expected=Boolean.parseBoolean(args[0]);
        var field=FrameLog.class.getDeclaredField("encSubmit");field.setAccessible(true);
        Object array=field.get(null);
        if((array!=null)!=expected)throw new AssertionError("encoder buffer allocation mismatch");
        if(expected&&((int[])array).length!=(1<<20))throw new AssertionError("encoder capacity mismatch");
        System.out.println("PASS: frame logging encoder buffers present="+expected);
    }
}
