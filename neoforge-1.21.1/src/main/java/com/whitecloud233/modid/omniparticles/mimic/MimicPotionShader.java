package com.whitecloud233.modid.omniparticles.mimic;

import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxWire;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.AreaEffectCloud;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.bus.api.SubscribeEvent;

/** Bedrock FX 30 from real, surviving entity-form clouds. Does not change their gameplay. */
@net.neoforged.fml.common.EventBusSubscriber(modid="omniparticles")
public final class MimicPotionShader {
    private record Circle(AreaEffectCloud cloud,ServerPlayer owner,int slot,int style) {}
    private static final Map<UUID,Circle> LIVE=new HashMap<>();
    private static final int BASE=30100, SLOTS=18;
    private MimicPotionShader() {}
    static void open(ServerPlayer player,AreaEffectCloud cloud,int style) {
        int slot=BASE;
        while(slot<BASE+SLOTS) {
            int candidate=slot;
            if(LIVE.values().stream().noneMatch(x->x.owner==player&&x.slot==candidate))break;
            slot++;
        }
        if(slot>=BASE+SLOTS)return;
        var circle=new Circle(cloud,player,slot,style);
        LIVE.put(cloud.getUUID(),circle);
        send(circle);
    }
    @SubscribeEvent public static void tick(LevelTickEvent.Post event) {
        if(event.getLevel().isClientSide || LIVE.isEmpty())return;
        for(Iterator<Circle> it=LIVE.values().iterator();it.hasNext();) {
            Circle c=it.next();
            if(c.cloud.level()!=event.getLevel())continue;
            if(c.cloud.isRemoved() || c.owner.isRemoved() || c.owner.level()!=event.getLevel()) {
                if(!c.owner.isRemoved()&&c.owner.level()==event.getLevel())BedrockFxWire.stop(c.owner,c.slot);
                it.remove();
            } else if(event.getLevel().getGameTime()%4==0) send(c);
        }
    }
    private static void send(Circle c) {
        var cloud=c.cloud;
        float left=Math.max(.05f,(cloud.getDuration()+cloud.getWaitTime()-cloud.tickCount)/20f);
        float hold=Math.min(1.2f,left);
        BedrockFxWire.track(c.owner,c.slot,30,c.style,cloud.position(),new float[]{16*cloud.getRadius(),hold,0,0},
            new float[]{MimicAppearance.cloudColor(cloud),0,0,0},new float[4],hold,false);
    }
}
