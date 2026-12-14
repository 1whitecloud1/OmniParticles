package com.whitecloud233.modid.omniparticles.render.bedrock;

import com.whitecloud233.modid.omniparticles.body.ShardGlide;
import java.util.UUID;
import net.minecraft.world.phys.Vec3;

/** Only tracked BASE0 wound props: unpack source observer motion, then release the spare render lane.
 * The material receives its normal source uniforms (velocity in px/second; seconds remaining). */
public final class WoundShardDraw {
    public record Frame(UUID owner,Vec3 shown,Vec3 goal,double speed,long serverTick) {}
    private static Frame last;
    private WoundShardDraw() {}
    static boolean wound(BedrockFxCue cue){return cue.mode()==0&&cue.slot()>=4110&&cue.slot()<4114;}
    static Vec3 smooth(BedrockFxCue cue,float[] a,float[] b,double clock) {
        double elapsed=Math.max(0,clock-cue.time()/20d);
        a[3]=(float)Math.max(0,a[3]-elapsed);
        if(b[3]<1)return cue.origin();
        double age=(b[3]-1)+elapsed;
        double gain=ShardGlide.weight(age),speed=ShardGlide.speed(age);
        Vec3 delta=new Vec3(b[0]/16.,b[1]/16.,-b[2]/16.);
        for(int i=0;i<3;i++)a[i]=(float)(b[i]*speed);
        java.util.Arrays.fill(b,0f);
        return cue.origin().add(delta.scale(gain));
    }
    static void drawn(BedrockFxCue cue,Vec3 origin,float[] a){
        if(Boolean.getBoolean("omniparticles.nativeQa")&&wound(cue))
            last=new Frame(cue.owner(),origin,cue.origin(),Math.sqrt(a[0]*a[0]+a[1]*a[1]+a[2]*a[2]),cue.time());
    }
    public static Frame observed(){return last;}
}
