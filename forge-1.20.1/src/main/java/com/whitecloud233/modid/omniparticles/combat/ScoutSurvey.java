package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxWire;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Only the owner receives at most two short-lived surveys of loaded terrain. */
@Mod.EventBusSubscriber(modid="omniparticles")
public final class ScoutSurvey {
    private static final int BASE=61002;
    private record Mark(Vec3 origin,float[] a,float[] b,List<UUID> ids,ResourceKey<Level> dim,long until){}
    private static final Map<UUID,Mark[]> MARKS=new HashMap<>();
    private ScoutSurvey(){}
    public static int count(ServerPlayer p){var a=MARKS.get(p.getUUID());return a==null?0:(int)Arrays.stream(a).filter(Objects::nonNull).count();}
    static void mark(ServerPlayer p,Vec3 at,long tick){
        var slots=MARKS.computeIfAbsent(p.getUUID(),id->new Mark[2]);
        int s=slots[0]==null?0:slots[1]==null?1:slots[0].until<=slots[1].until?0:1;
        if(slots[s]!=null)BedrockFxWire.stopPrivate(p,BASE+s);
        var l=p.serverLevel();var center=BlockPos.containing(at);Vec3 origin=Vec3.atCenterOf(center);
        var found=new ArrayList<BlockPos>();
        for(int dx=-4;dx<=4;dx++)for(int dy=-4;dy<=4;dy++)for(int dz=-4;dz<=4;dz++){
            if(dx*dx+dy*dy+dz*dz>16)continue;
            var pos=center.offset(dx,dy,dz);if(!l.hasChunkAt(pos)||l.isOutsideBuildHeight(pos))continue;
            var name=BuiltInRegistries.BLOCK.getKey(l.getBlockState(pos).getBlock()).getPath();
            if(name.contains("chest")||name.endsWith("_ore")||name.equals("ancient_debris"))found.add(pos);
        }
        found.sort(Comparator.comparingDouble(pos->pos.distSqr(center)));int[] numbers=new int[16];Arrays.fill(numbers,1023);
        for(int i=0;i<Math.min(16,found.size());i++){var pos=found.get(i);numbers[i]=4+pos.getX()-center.getX()
            +9*(4+pos.getY()-center.getY())+81*(4+center.getZ()-pos.getZ());}
        float[] a=new float[4],b=new float[4];for(int i=0;i<8;i++)(i<4?a:b)[i%4]=numbers[2*i]+1024*numbers[2*i+1];
        var ids=CombatWorld.enemies(p,at,4).stream().filter(e->e.distanceToSqr(at)<=16)
            .sorted(Comparator.comparingDouble(e->e.distanceToSqr(at))).limit(3).map(LivingEntity::getUUID).toList();
        var m=new Mark(origin,a,b,ids,l.dimension(),tick+200);slots[s]=m;publish(p,s,m,tick);
    }
    private static int quarter(double v){return Math.max(0,Math.min(63,32+(int)Math.rint(v*4)));}
    private static void publish(ServerPlayer p,int slot,Mark m,long now){
        float[] c={0,0,0,Math.max(0,(m.until-now)/20f)};int i=0;
        for(var id:m.ids){var e=p.serverLevel().getEntity(id);if(e!=null&&e.isAlive()){
            var d=e.position().subtract(m.origin);c[i++]=quarter(d.x)+(quarter(d.y)<<6)+(quarter(-d.z)<<12)+(1<<18);}}
        BedrockFxWire.trackPrivate(p,BASE+slot,9,0,m.origin,m.a,m.b,c,.6f);
    }
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!(e.player instanceof ServerPlayer p))return;
        var slots=MARKS.get(p.getUUID());if(slots==null)return;
        long now=p.level().getGameTime();
        for(int s=0;s<2;s++){var m=slots[s];if(m==null)continue;
            if(now>=m.until||p.level().dimension()!=m.dim||!p.isAlive()){slots[s]=null;BedrockFxWire.stopPrivate(p,BASE+s);}
            else if(now%4==0)publish(p,s,m,now);
        }
        if(slots[0]==null&&slots[1]==null)MARKS.remove(p.getUUID());
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){MARKS.remove(e.getEntity().getUUID());}
    @SubscribeEvent public static void stopped(net.minecraftforge.event.server.ServerStoppedEvent e){MARKS.clear();}
}
