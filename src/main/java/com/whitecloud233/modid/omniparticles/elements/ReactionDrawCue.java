package com.whitecloud233.modid.omniparticles.elements;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Snapshot the real impact and heading; never use an observer's camera as aim. */
public record ReactionDrawCue(ResourceLocation dimension,String id,String secondary,
                              Vec3 anchor,Vec3 forward,float radius,float strength,float height,int entity,java.util.UUID targetId,long tick) {
    static void encode(ReactionDrawCue v,FriendlyByteBuf buf) {
        buf.writeResourceLocation(v.dimension); buf.writeUtf(v.id,32); buf.writeUtf(v.secondary,32);
        write(buf,v.anchor); write(buf,v.forward); buf.writeFloat(v.radius); buf.writeFloat(v.strength); buf.writeFloat(v.height); buf.writeVarInt(v.entity); buf.writeUUID(v.targetId); buf.writeLong(v.tick);
    }
    static ReactionDrawCue decode(FriendlyByteBuf buf) {
        return new ReactionDrawCue(buf.readResourceLocation(),buf.readUtf(32),buf.readUtf(32),read(buf),read(buf),
                buf.readFloat(),buf.readFloat(),buf.readFloat(),buf.readVarInt(),buf.readUUID(),buf.readLong());
    }
    private static Vec3 read(FriendlyByteBuf b) { return new Vec3(b.readDouble(),b.readDouble(),b.readDouble()); }
    private static void write(FriendlyByteBuf b,Vec3 v) { b.writeDouble(v.x); b.writeDouble(v.y); b.writeDouble(v.z); }
}
