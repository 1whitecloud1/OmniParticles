package com.whitecloud233.modid.omniparticles.render.bedrock;

import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

public record BedrockFxCue(ResourceLocation dimension,UUID owner,int slot,int mode,float parameter,Vec3 origin,
                           float[] a,float[] b,float[] c,long time,float lifetime,boolean ownCw,boolean stop) {
    static void encode(BedrockFxCue cue,FriendlyByteBuf b) {
        b.writeResourceLocation(cue.dimension);b.writeUUID(cue.owner);b.writeVarInt(cue.slot);b.writeVarInt(cue.mode);
        b.writeFloat(cue.parameter);b.writeDouble(cue.origin.x);b.writeDouble(cue.origin.y);b.writeDouble(cue.origin.z);
        for(float[] uniform:new float[][]{cue.a,cue.b,cue.c})for(float f:uniform)b.writeFloat(f);
        b.writeLong(cue.time);b.writeFloat(cue.lifetime);b.writeBoolean(cue.ownCw);b.writeBoolean(cue.stop);
    }

    static BedrockFxCue decode(FriendlyByteBuf b) {
        ResourceLocation dim=b.readResourceLocation();UUID owner=b.readUUID();int slot=b.readVarInt(),mode=b.readVarInt();
        float param=b.readFloat();Vec3 origin=new Vec3(b.readDouble(),b.readDouble(),b.readDouble());
        return new BedrockFxCue(dim,owner,slot,mode,param,origin,vec(b),vec(b),vec(b),b.readLong(),b.readFloat(),b.readBoolean(),b.readBoolean());
    }
    private static float[] vec(FriendlyByteBuf buf) {
        return new float[]{buf.readFloat(),buf.readFloat(),buf.readFloat(),buf.readFloat()};
    }
    boolean valid() {
        if (slot < -1 || slot > 65535 || mode<0 || mode>32 || !Float.isFinite(parameter) ||
                !Double.isFinite(origin.lengthSqr()) || !Float.isFinite(lifetime) || lifetime<0 || lifetime>60) return false;
        for(float[] vector:new float[][]{a,b,c}) {
            if(vector==null||vector.length!=4) return false;
            for(float x:vector)if(!Float.isFinite(x)||Math.abs(x)>=16777216f)return false;
        }
        return true;
    }
}
