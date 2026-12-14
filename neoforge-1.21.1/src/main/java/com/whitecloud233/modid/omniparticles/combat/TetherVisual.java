package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxWire;
import java.util.BitSet;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The original 24-claw/120-line/16-winding proxy and its 0.4s departure. No traction logic. */
final class TetherVisual {
    private static final int SLOT=4100;
    private static final float LIVE_TTL=.30f;
    private record Shape(ResourceKey<Level> dimension,Vec3 center,float[] hand,float[] target,float[] context) {}
    private Shape visible;
    private float colors;

    void claim(BitSet ids) { colors=DetachedGrains.span(ids); }

    void refresh(ServerPlayer owner,Vec3 anchor,double length,double tension,int face) {
        Vec3 aim=owner.getLookAngle();
        Vec3 hand=owner.getEyePosition().add(-.24*aim.z,-.30,.24*aim.x);
        Vec3 middle=hand.lerp(anchor,.5);
        double distance=hand.distanceTo(anchor), slack=Math.max(0,length-distance);
        float sag=(float)(16*Math.min(4,Math.sqrt(.375*distance*slack)));
        float[] begin=offset(hand,middle,(float)Math.max(0,Math.min(1,tension)));
        float[] end=offset(anchor,middle,sag);
        // c.z is unused by the original shader. Only the Java-side owned first-person hand adapter needs it.
        float[] context={colors,face,(float)length,DetachedGrains.palette(owner)};
        if(BedrockFxWire.track(owner,SLOT,4,0,middle,begin,end,context,LIVE_TTL,false))
            visible=new Shape(owner.level().dimension(),middle,begin,end,context);
    }

    void stop(ServerPlayer owner,boolean animate) {
        var last=visible;
        visible=null;
        if(last==null||!last.dimension.equals(owner.level().dimension()))return;
        BedrockFxWire.stop(owner,SLOT);
        if(animate && !owner.hasDisconnected() && owner.isAlive() && !owner.isChangingDimension())
            BedrockFxWire.send(owner,5,0,last.center,last.hand,last.target,last.context,.4f,false);
    }

    private static float[] offset(Vec3 world,Vec3 middle,float extra) {
        var relative=world.subtract(middle);
        return new float[]{(float)(-relative.x*16),(float)(relative.y*16),(float)(-relative.z*16),extra};
    }
}
