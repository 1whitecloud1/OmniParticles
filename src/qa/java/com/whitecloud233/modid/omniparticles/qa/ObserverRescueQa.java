package com.whitecloud233.modid.omniparticles.qa;

import com.mojang.logging.LogUtils;
import com.whitecloud233.modid.omniparticles.coop.RescueTether;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import com.whitecloud233.modid.omniparticles.persistence.PlayerRecords;
import java.util.LinkedHashMap;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.TickEvent;

/** Calls the real server handler for the two connected QA users. Not a keybind or visual test. */
final class ObserverRescueQa {
    private static final String PREFS = "omniparticles_auto_preferences";
    private ObserverRescueQa() {}

    static void run(ServerPlayer owner, ServerPlayer guest) {
        if (MorphSessions.current(owner).nativeBody()) throw new IllegalStateException("rescue owner not morphed");
        var level=owner.serverLevel();
        BlockPos base=owner.blockPosition();
        var blocks=new LinkedHashMap<BlockPos,BlockState>();
        var oldOwner=owner.position(); var oldGuest=guest.position();
        float ownerYaw=owner.getYRot(), ownerPitch=owner.getXRot();
        float guestYaw=guest.getYRot(), guestPitch=guest.getXRot();
        boolean previousShift=owner.isShiftKeyDown();
        var records=PlayerRecords.edit(owner);
        var previous=records.get(PREFS);
        try {
            // One side landing is supported; the approach toward +Z remains open.
            for(var p:new BlockPos[]{base.above(),base.east().above()}) {
                blocks.put(p,level.getBlockState(p)); level.setBlockAndUpdate(p,Blocks.STONE.defaultBlockState());
            }
            double x=base.getX()+.5,z=base.getZ()+.5,y=base.getY();
            owner.connection.teleport(x,y+2,z,0,0);
            guest.connection.teleport(x,y,z+3,180,0);
            owner.lookAt(Anchor.EYES,guest.position().add(0,.85,0));
            owner.setShiftKeyDown(true);
            preferences(owner,false);
            require(!action(owner),"rescue without permission");
            preferences(owner,true);
            for(var p:new BlockPos[]{base.south(2).above(),base.south(2).above(2)}) {
                blocks.put(p,level.getBlockState(p)); level.setBlockAndUpdate(p,Blocks.STONE.defaultBlockState());
            }
            require(!action(owner),"rescue through wall");
            for (var p:new BlockPos[]{base.south(2).above(),base.south(2).above(2)})
                level.setBlockAndUpdate(p,blocks.get(p));
            require(action(owner),"open rescue offer rejected");
            tick(guest);
            require(Math.abs(guest.getY()-y)<.01,"guest moved before accepting");
            require(action(guest),"consent rejected");
            tick(guest);
            require(guest.getY()>y+.2,"accepted rescue did not lift guest");
            require(action(guest),"accepted rescue could not be cancelled");
            double cancelled=guest.getY();
            tick(guest);
            require(Math.abs(guest.getY()-cancelled)<.01,"cancelled rescue still lifts guest");
            LogUtils.getLogger().info("OMNI_OBSERVE_RESCUE pass=true checked=denied,wall,offerOnly,consentedLift,cancelled scope=server_handler");
        } finally {
            owner.setShiftKeyDown(previousShift);
            if(previous==null)records.remove(PREFS);else records.put(PREFS,previous);
            blocks.forEach(level::setBlockAndUpdate);
            owner.connection.teleport(oldOwner.x,oldOwner.y,oldOwner.z,ownerYaw,ownerPitch);
            guest.connection.teleport(oldGuest.x,oldGuest.y,oldGuest.z,guestYaw,guestPitch);
            tick(guest);
        }
    }

    private static void preferences(ServerPlayer owner, boolean enabled) {
        var tag=new CompoundTag(); tag.putInt("Version",1);
        tag.putBoolean("work",true); tag.putBoolean("tow",enabled);
        PlayerRecords.edit(owner).put(PREFS,tag);
    }

    private static boolean action(ServerPlayer actor) {
        return RescueTether.action(actor,"",OmniIntents.Phase.TAP);
    }

    private static void tick(ServerPlayer guest) {
        RescueTether.tickRescue(new TickEvent.PlayerTickEvent(TickEvent.Phase.END,guest));
    }

    private static void require(boolean ok,String name) {
        if(!ok)throw new IllegalStateException(name);
    }
}
