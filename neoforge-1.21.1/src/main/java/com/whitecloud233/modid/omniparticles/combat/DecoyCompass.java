package com.whitecloud233.modid.omniparticles.combat;

/** Bedrock's decoy.py break compass and body.py screen_code. Capture a world
 * direction once; each viewer's camera uses Java/Bedrock's -X screen-right at yaw 0. */
public final class DecoyCompass {
    private DecoyCompass(){}
    private static int octant(double angle){
        double turns=angle*4/Math.PI;
        int closest=(int)Math.copySign(Math.floor(Math.abs(turns)+.5),turns);
        return Math.floorMod(closest,8);
    }
    static int capture(double dx,double dz){return octant(Math.atan2(dx,dz));}
    public static int screen(int sector,float yawDegrees){
        if(sector<0||sector>7)return 0;
        double w=sector*Math.PI/4,yaw=Math.toRadians(yawDegrees),x=Math.sin(w),z=Math.cos(w);
        double right=-x*Math.cos(yaw)-z*Math.sin(yaw),ahead=-x*Math.sin(yaw)+z*Math.cos(yaw);
        return 1+octant(Math.atan2(right,ahead));
    }
}
