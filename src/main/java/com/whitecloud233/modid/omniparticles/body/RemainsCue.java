package com.whitecloud233.modid.omniparticles.body;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/** Presentation only. No server collision, dimensions, inventory, or life state is carried here. */
public record RemainsCue(UUID owner, long token, ResourceLocation dimension, Phase phase, long start,
                         Vec3 origin, Vec3 target, Vec3 drift, float yaw, float scale, float floor,
                         Palette palette) {
    public enum Phase { COLLAPSE, GATHER, CLEAR }
    // Source actor clocks run at 30 Hz; Forge's server clock runs at 20 Hz.
    public static final float FALL_DURATION = 38f*20/30;
    public static final float NEAR_HOLD = (38f+2)*20/30;
    public static final int GATHER_TICKS = 30*20/30;

    public record Palette(int head, int chest, int legs, int feet) {}

    public static void write(RemainsCue cue, FriendlyByteBuf out) {
        out.writeUUID(cue.owner);
        out.writeVarLong(cue.token);
        out.writeResourceLocation(cue.dimension);
        out.writeEnum(cue.phase);
        out.writeVarLong(cue.start);
        vec(out,cue.origin); vec(out,cue.target); vec(out,cue.drift);
        out.writeFloat(cue.yaw).writeFloat(cue.scale).writeFloat(cue.floor);
        out.writeInt(cue.palette.head()).writeInt(cue.palette.chest()).writeInt(cue.palette.legs())
                .writeInt(cue.palette.feet());
    }

    public static RemainsCue read(FriendlyByteBuf in) {
        return new RemainsCue(in.readUUID(),in.readVarLong(),in.readResourceLocation(),in.readEnum(Phase.class),
                in.readVarLong(),vec(in),vec(in),vec(in),in.readFloat(),in.readFloat(),in.readFloat(),
                new Palette(in.readInt(),in.readInt(),in.readInt(),in.readInt()));
    }

    private static void vec(FriendlyByteBuf out,Vec3 v) {
        out.writeDouble(v.x).writeDouble(v.y).writeDouble(v.z);
    }

    private static Vec3 vec(FriendlyByteBuf in) {
        return new Vec3(in.readDouble(),in.readDouble(),in.readDouble());
    }
}
