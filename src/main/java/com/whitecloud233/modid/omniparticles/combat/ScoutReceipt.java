package com.whitecloud233.modid.omniparticles.combat;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Reserve once; refund before a confirmed move, including an interrupted session or relog. */
@Mod.EventBusSubscriber(modid="omniparticles")
public final class ScoutReceipt {
    private static final String KEY="scout_transfer";
    private ScoutReceipt(){}
    static UUID reserve(ServerPlayer p,Vec3 to){
        var root=CombatCooldowns.stored(p);
        if(root.contains(KEY)||!MorphResources.spend(p,25))return null;
        var t=new CompoundTag();UUID id=UUID.randomUUID();t.putUUID("id",id);
        t.putInt("mass",p.isCreative()?0:25);t.putString("dim",p.level().dimension().location().toString());
        t.putDouble("x",to.x);t.putDouble("y",to.y);t.putDouble("z",to.z);
        root.put(KEY,t);return id;
    }
    static boolean dispatch(ServerPlayer p,UUID id){
        var t=CombatCooldowns.stored(p).getCompound(KEY);
        if(id==null||!t.hasUUID("id")||!t.getUUID("id").equals(id)||t.getBoolean("sent"))return false;
        t.putBoolean("sent",true);return true;
    }
    static boolean settle(ServerPlayer p,UUID id){
        var root=CombatCooldowns.stored(p);
        if(!root.contains(KEY))return false;
        var t=root.getCompound(KEY);
        if(id!=null&&(!t.hasUUID("id")||!id.equals(t.getUUID("id"))))return false;
        Vec3 goal=new Vec3(t.getDouble("x"),t.getDouble("y"),t.getDouble("z"));
        boolean arrived=t.getBoolean("sent")&&p.level().dimension().location().toString().equals(t.getString("dim"))
                &&p.position().distanceToSqr(goal)<=.25;
        root.remove(KEY);
        if(arrived)new CombatCooldowns().start(p,"scout",25);
        else if(t.getInt("mass")>0)MorphResources.refund(p,t.getInt("mass"));
        return arrived;
    }
    @SubscribeEvent public static void recover(PlayerEvent.PlayerLoggedInEvent e){
        if(e.getEntity() instanceof ServerPlayer p)settle(p,null);
    }
}
