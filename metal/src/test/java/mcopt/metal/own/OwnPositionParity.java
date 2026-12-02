package mcopt.metal.own;

import java.util.Random;

/** Run in two JVMs with primitivePositions=false/true and compare RESULT lines. */
public final class OwnPositionParity {
    public static void main(String[] args) {
        Random r=new Random(263);
        float[] values=new float[6000];
        int[] raw={0,0x80000000,0x7fc00001,0x7fc00002,0x7f800000,0xff800000};
        for(int i=0;i<raw.length;i++)values[i]=Float.intBitsToFloat(raw[i]);
        for(int i=raw.length;i<values.length;i++)values[i]=(r.nextFloat()*32-8)/3.17f;
        long hash=1;
        for(int pass=0;pass<4;pass++)for(float value:values) {
            int code=OwnPosTable.encode(value);
            hash=hash*31+code;hash=hash*31+Float.floatToRawIntBits(OwnPosTable.decode(code));
        }
        if (args.length == 2 && (hash != Long.parseLong(args[0]) || OwnPosTable.size() != Integer.parseInt(args[1])))
            throw new AssertionError("Coordinate parity regression: " + hash + " / " + OwnPosTable.size());
        System.out.println("RESULT "+hash+" "+OwnPosTable.size());
    }
}
