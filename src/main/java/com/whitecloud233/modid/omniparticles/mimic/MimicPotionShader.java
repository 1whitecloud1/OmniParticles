package com.whitecloud233.modid.omniparticles.mimic;

import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxWire;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Bedrock FX 30 from real, surviving entity-form clouds. Does not change their gameplay. */
@Mod.EventBusSubscriber(modid="omniparticles")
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
    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent event) {
        if(event.phase!=TickEvent.Phase.END || event.level.isClientSide || LIVE.isEmpty())return;
        for(Iterator<Circle> it=LIVE.values().iterator();it.hasNext();) {
            Circle c=it.next();
            if(c.cloud.level()!=event.level)continue;
            if(c.cloud.isRemoved() || c.owner.isRemoved() || c.owner.level()!=event.level) {
                if(!c.owner.isRemoved()&&c.owner.level()==event.level)BedrockFxWire.stop(c.owner,c.slot);
                it.remove();
            } else if(event.level.getGameTime()%4==0) send(c);
        }
    }
    private static void send(Circle c) {
        var cloud=c.cloud;
        float left=Math.max(.05f,(cloud.getDuration()+cloud.getWaitTime()-cloud.tickCount)/20f);
        float hold=Math.min(1.2f,left);
        BedrockFxWire.track(c.owner,c.slot,30,c.style,cloud.position(),new float[]{16*cloud.getRadius(),hold,0,0},
            new float[]{cloud.getColor(),0,0,0},new float[4],hold,false);
    }
}
