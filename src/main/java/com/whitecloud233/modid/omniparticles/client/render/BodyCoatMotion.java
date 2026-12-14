package com.whitecloud233.modid.omniparticles.client.render;

import com.whitecloud233.modid.omniparticles.Omniparticles;
import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import java.util.ArrayDeque;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Resample real 20-Hz actor displacements onto the 30-Hz authoring clock. In particular,
 * never treat the already clipped landing tick as the speed that flung the grains. */
@Mod.EventBusSubscriber(modid=Omniparticles.MODID,value=Dist.CLIENT)
final class BodyCoatMotion {
    private static final Map<Player,BodyCoatMotion> ROWS=new WeakHashMap<>();
    private static final double TAU=2*Math.PI;
    private record Air(double tick,Vec3 point){}
    private final ArrayDeque<Air> air=new ArrayDeque<>(3);
    private Vec3 foot,point,line=Vec3.ZERO,contact=Vec3.ZERO,impactSpeed=Vec3.ZERO;
    private double landed=-1e20,apex=Double.NaN,time;
    private float speed,stride,fall,downRate,peak,strength,contactTail;
    private boolean wasGround,wasHuman;
    private long lastSample;
    private BodyCoatMotion(Player p) {
        point=foot=p.position();time=p.level().getGameTime()*1.5;lastSample=(long)Math.floor(time);
        wasGround=p.onGround();wasHuman=human(p);
    }
    record Sample(float speed,float stride,float fall,float lateral,float forward,float impact,float slideX,float slideZ) {}
    static Sample sample(Player p,float yaw,float pt,float size) {
        var row=ROWS.get(p);
        if(row==null)return new Sample(0,0,0,0,0,-1,0,0);
        double rad=Math.toRadians(yaw),c=Math.cos(rad),s=Math.sin(rad);
        float weight=size<.6?.62f:size>=1.8?1.45f:1;
        double elapsed=(p.level().getGameTime()+pt)*1.5-row.landed;
        float age=(float)(elapsed/(36*weight));boolean released=age>=0&&age<1;
        double drag=.085/weight,travel=released?(1-Math.exp(-drag*elapsed))/drag:0;
        Vec3 slide=released?row.contact.subtract(p.getPosition(pt)).add(row.impactSpeed.scale(travel)):Vec3.ZERO;
        float vertical=released?Mth.lerp((float)unit(age/.14),row.contactTail,row.strength):row.fall;
        return new Sample(row.speed,row.stride,vertical,(float)Mth.clamp(5.5*(row.line.x*c+row.line.z*s),-1,1),
                (float)Mth.clamp(5.5*(row.line.z*c-row.line.x*s),-1,1),released?age:-1,
                (float)(16*(slide.x*c+slide.z*s)),(float)(16*(slide.x*s-slide.z*c)));
    }

    @SubscribeEvent public static void update(TickEvent.ClientTickEvent e) {
        if(e.phase!=TickEvent.Phase.END)return;
        var level=Minecraft.getInstance().level;
        if(level==null){ROWS.clear();return;}
        ROWS.keySet().removeIf(p->p.level()!=level||p.isRemoved()||ClientMorphs.current(p).nativeBody());
        for(Player p:level.players())if(!ClientMorphs.current(p).nativeBody())ROWS.computeIfAbsent(p,BodyCoatMotion::new).tick(p);
    }

    private static boolean human(Player p){return ClientMorphs.current(p).form().equals("human")&&!p.isInWater();}
    private void resetFall(){apex=Double.NaN;fall=downRate=peak=0;air.clear();}
    private void tick(Player p) {
        double now=p.level().getGameTime()*1.5;
        if(now==time)return;
        Vec3 at=p.position();boolean ground=p.onGround(),human=human(p);
        if(now<time || now-time>4 || at.distanceToSqr(foot)>25) {
            point=foot=at;line=Vec3.ZERO;speed=0;resetFall();landed=-1e20;
            time=now;lastSample=(long)Math.floor(now);wasGround=ground;wasHuman=human;
            return;
        }
        long next=(long)Math.floor(now);
        for(long i=lastSample+1;i<=next;i++){
            double fraction=unit((i-time)/(now-time));
            Vec3 resolved=foot.lerp(at,fraction);
            boolean touching=fraction>=1?ground:wasGround;
            if(!wasGround && ground && i==next && fraction<1 && at.distanceToSqr(resolved)<1e-7)touching=true;
            sampleStep(resolved,i,touching,human&&wasHuman);
        }
        foot=at;wasGround=ground;wasHuman=human;lastSample=next;time=now;
    }

    private void sampleStep(Vec3 at,long tick,boolean ground,boolean human) {
        Vec3 delta=at.subtract(point);
        double distance=delta.horizontalDistance();
        speed+=(float)((unit(distance*6.5)-speed)*.34);
        line=line.lerp(delta,.33);
        stride=(float)((stride+Math.min(.85,distance*6))%TAU);
        if(!human){resetFall();landed=-1e20;}
        else if(ground) {
            if(!Double.isNaN(apex)&&apex-at.y>1.4&&peak>.10&&air.size()>=2&&tick-air.getLast().tick<=4){
                var first=air.getFirst();var last=air.getLast();
                if(last.tick>first.tick) {
                    impactSpeed=last.point.subtract(first.point).scale(1./(last.tick-first.tick));
                    contact=at;landed=tick;contactTail=fall;
                    strength=(float)(unit((apex-at.y-1.25)/3.5)*unit(-impactSpeed.y/.60));
                }
            }
            resetFall();
        } else {
            if(air.isEmpty())air.addLast(new Air(tick-1,point));
            if(!at.equals(air.getLast().point)){if(air.size()==3)air.removeFirst();air.addLast(new Air(tick,at));}
            if(delta.y>.12)landed=-1e20;
            if(Double.isNaN(apex))apex=Math.max(at.y,point.y);
            apex=Math.max(apex,at.y);
            float down=(float)Math.max(0,-delta.y);
            peak=Math.max(peak,down);downRate+=(down-downRate)*.37f;
            float wanted=(float)(unit((downRate-.035)*3.5)*unit((apex-at.y-.2)/1.4));
            fall+=(wanted-fall)*.43f;
        }
        point=at;
    }
    private static double unit(double x){return Mth.clamp(x,0,1);}
}