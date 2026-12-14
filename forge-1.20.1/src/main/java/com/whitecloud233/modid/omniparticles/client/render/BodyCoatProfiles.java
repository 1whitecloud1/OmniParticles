package com.whitecloud233.modid.omniparticles.client.render;

import com.whitecloud233.modid.omniparticles.Omniparticles;
import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.form.MorphState;
import java.util.ArrayDeque;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Compact-form source tile and actual movement samples consumed by the common body shader.
 * Form code 2 uses the original phasePose/variantPose inputs; spreads are world surfaces. */
@Mod.EventBusSubscriber(modid=Omniparticles.MODID,value=Dist.CLIENT)
public final class BodyCoatProfiles {
    private static final Map<Player,Track> TRACKS=new WeakHashMap<>();
    private static final double SAMPLES=1.5; // 30-Hz Bedrock script vs 20-Hz client ticks.
    private static final float MISSING_ANCHOR=8421505;
    private BodyCoatProfiles() {}

    public record Profile(int tile,float yaw,float speed,float stride,float trailX,float trailZ,
                          float impact,float anchorX,float anchorZ) {}

    /** Pure tile map. -1 means another renderer owns the shape or footprint. */
    public static int tile(MorphState state) {
        var style=state.style();
        return switch(state.form()) {
            case "ball" -> style.equals("laden")?15:1;
            case "ribbon" -> 2;
            case "paper" -> switch(style) {
                case "wall" -> 7;
                case "edge" -> 8;
                case "glide" -> 11;
                case "boat" -> 17;
                default -> 3;
            };
            case "sand" -> switch(style) {
                case "buried" -> 9;
                case "cascade" -> 16;
                default -> 4;
            };
            case "shell" -> switch(style) {
                case "stone" -> 5;
                case "ice" -> 12;
                case "obsidian" -> 13;
                case "magma" -> 14;
                case "wood" -> 19;
                case "metal" -> 20;
                default -> 10; // Java enters in core state before sourcing material.
            };
            case "puddle" -> style.equals("spread")?-1:6;
            default -> -1;
        };
    }

    public static Profile resolve(Player p,MorphState state,float partial) {
        int tile=tile(state);
        if(tile<0)return null;
        var data=TRACKS.computeIfAbsent(p,ignored->new Track(p,state));
        float yaw=Mth.rotLerp(partial,p.yBodyRotO,p.yBodyRot);
        if(tile==7 && data.wallYaw!=null)yaw=data.wallYaw;
        double q=Math.toRadians(yaw),c=Math.cos(q),s=Math.sin(q);
        float trailX=clamp(5.5*(data.vx*c+data.vz*s)),trailZ=clamp(5.5*(data.vz*c-data.vx*s));
        if(tile==2) {
            var head=new Vec3(Mth.lerp(partial,p.xOld,p.getX()),Mth.lerp(partial,p.yOld,p.getY()),Mth.lerp(partial,p.zOld,p.getZ()));
            var marks=data.ribbon.anchors(head,yaw,state.scale());
            return new Profile(tile,yaw,data.speed,data.stride,trailX,trailZ,marks.last,marks.first,marks.middle);
        }
        return new Profile(tile,yaw,data.speed,data.stride,trailX,trailZ,-1,0,0);
    }

    private static float clamp(double n){return (float)Math.max(-1,Math.min(1,n));}
    private static double unit(double n){return Math.max(0,Math.min(1,n));}

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if(e.phase!=TickEvent.Phase.END)return;
        var level=Minecraft.getInstance().level;
        if(level==null){TRACKS.clear();return;}
        TRACKS.keySet().removeIf(p->p.isRemoved() || p.level()!=level || tile(ClientMorphs.current(p))<0);
        for(var p:level.players()) {
            MorphState state=ClientMorphs.current(p);
            if(tile(state)>=0)TRACKS.computeIfAbsent(p,ignored->new Track(p,state)).update(p,state);
        }
    }

    private static final class Track {
        Vec3 position;
        String form,style;
        float speed,stride;
        double vx,vz;
        Float wallYaw;
        final Ribbon ribbon=new Ribbon();

        Track(Player p,MorphState state){position=p.position();form=state.form();style="";}
        void update(Player p,MorphState state){
            Vec3 delta=p.position().subtract(position);
            boolean reset=delta.lengthSqr()>25 || !form.equals(state.form());
            if(reset) {
                vx=vz=0; speed=stride=0; wallYaw=null;
                ribbon.clear();
            } else {
                double step=delta.horizontalDistance()/SAMPLES;
                speed+=(float)((unit(step*6.5)-speed)*(1-Math.pow(.66,SAMPLES)));
                double factor=1-Math.pow(.67,SAMPLES);
                vx+=(delta.x/SAMPLES-vx)*factor;
                vz+=(delta.z/SAMPLES-vz)*factor;
                stride=(float)((stride+Math.min(.85*SAMPLES,delta.horizontalDistance()*6))%(Math.PI*2));
            }
            if(tile(state)==7 && (wallYaw==null || !style.equals(state.style()) || reset)) wallYaw=wallYaw(p,state.scale());
            if(tile(state)!=7)wallYaw=null;
            form=state.form(); style=state.style(); position=p.position();
        }
    }

    private static float wallYaw(Player p,float scale) {
        Vec3 middle=p.position().add(0,.65*scale,0);
        double nearest=.86*.86;
        float heading=p.getYRot();
        for(var side:Direction.Plane.HORIZONTAL) {
            Vec3 to=middle.add(Vec3.atLowerCornerOf(side.getNormal()).scale(.85*Math.max(1,scale)));
            var hit=p.level().clip(new ClipContext(middle,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
            double d=hit.getLocation().distanceToSqr(middle);
            if(hit.getType()==HitResult.Type.BLOCK && hit.getDirection()==side.getOpposite() && d<nearest) {
                nearest=d;
                heading=hit.getDirection().toYRot();
            }
        }
        return heading;
    }

    /** Bedrock RibbonTrail samples 1,2,3 scaled blocks of actual arclength; a right angle
     * stays a corner rather than pulling knots toward a nearest cell or smoothing through a wall. */
    static final class Ribbon {
        final ArrayDeque<Vec3> path=new ArrayDeque<>();
        float scale;
        record Marks(float first,float middle,float last) {}
        void clear() { path.clear(); scale=0; }
        Marks anchors(Vec3 head,float yaw,float size) {
            double c=Math.cos(Math.toRadians(yaw)),s=Math.sin(Math.toRadians(yaw));
            Vec3 prior=path.peekLast();
            double gap=prior==null?0:head.distanceToSqr(prior);
            if(prior==null || gap>25 || scale!=size) {
                scale=size;
                path.clear();
                path.add(head.add(s*3*size,0,-c*3*size));
                path.add(head);
            } else if(gap>=size*size*.09*.09) {
                if(path.size()==128)path.removeFirst();
                path.add(head);
            }
            Vec3 newer=head;
            double walked=0;
            float[] marks=new float[3];
            int count=0;
            for(var iter=path.descendingIterator();iter.hasNext() && count<3;) {
                Vec3 older=iter.next(),delta=older.subtract(newer);
                double length=delta.length();
                while(length>0 && count<3 && walked+length>=size*(count+1)-.000001) {
                    Vec3 d=newer.add(delta.scale((size*(count+1)-walked)/length)).subtract(head).scale(32d/size);
                    marks[count++]=pack(d.x*c+d.z*s,d.y,d.x*s-d.z*c);
                }
                walked+=length; newer=older;
            }
            float last=count>0?marks[count-1]:MISSING_ANCHOR;
            while(count<3)marks[count++]=last;
            return new Marks(marks[0],marks[1],marks[2]);
        }
    }

    private static int word(double n){return (int)Math.max(0,Math.min(255,Math.rint(n)+128));}
    private static float pack(double x,double y,double z){return 1+word(x)+256*word(y)+65536*word(z);}
}
