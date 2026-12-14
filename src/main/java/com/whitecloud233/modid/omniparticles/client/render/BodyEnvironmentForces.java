package com.whitecloud233.modid.omniparticles.client.render;

import com.whitecloud233.modid.omniparticles.Omniparticles;
import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BubbleColumnBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Visible actor's physical contacts. Samples collision/medium on a tick, not per vertex/frame.
 * Event kinds, priority, repeat guards and quantization are client/body_force.py's ABI. No
 * client impulse is ever sent back as an attack, a movement or a collision decision. */
@Mod.EventBusSubscriber(modid=Omniparticles.MODID,value=Dist.CLIENT)
public final class BodyEnvironmentForces {
    private static final Set<String> FORMS=Set.of("human","cube","swarm","ribbon","ball","paper","shell","sand");
    private static final Map<Player,BodyEnvironmentForces> ROWS=new WeakHashMap<>();
    private static final Vec3 UP=new Vec3(0,1,0);
    public record Frame(int kind,float time,float power,float reach,Vec3 direction) {}
    private static final Frame NONE=new Frame(0,0,0,0,UP);
    private record Event(int kind,Vec3 direction,double power,double start,double span,int priority,Vec3 origin,double reach){}
    private record Field(int kind,Vec3 direction,double power,double reach){}
    private record Face(Vec3 normal,double reach){}
    private static final Field STILL=new Field(0,UP,0,0);
    private static final int[] SPAN={0,18,24,32,20,15,18,19,18,0,14,0,13,26,30,29,0,0,0,0,22,0,0,0,0,0,0,0,16,18,23,0};
    private static final int[] PRIORITY={0,2,2,2,5,2,2,2,2,0,2,0,1,6,7,5,0,0,0,0,3,0,0,0,0,0,0,0,6,4,2,0};
    private Vec3 point,velocity=Vec3.ZERO,runVelocity=Vec3.ZERO;
    private boolean grounded,wet;
    private int surface;private float yaw,runYaw;
    private String form="";private float manual;
    private double moved,clock,turn,lastWall=-100,steps,skyDue;
    private Event event;private Field field=STILL,sky=STILL;private Face wall;
    private BodyEnvironmentForces(){}
    private static double unit(double n){return Mth.clamp(n,0,1);}
    private static long nearest(double n){return (long)Math.rint(n);}
    private void impulse(int k,Vec3 direction,double power,double now,Vec3 origin,double reach,double mass) {
        int priority=PRIORITY[k],span=SPAN[k];
        if(event!=null&&now<event.start+event.span&&(event.priority>priority ||
                event.kind==k&&now-event.start<Math.min(8,span*.4)))return;
        event=new Event(k,direction,unit(power),now,span*mass,priority,origin,reach);
    }
    private static int surface(BlockState b) {
        if(b.is(Blocks.BLUE_ICE))return 3;
        if(b.is(Blocks.ICE)||b.is(Blocks.PACKED_ICE)||b.is(Blocks.FROSTED_ICE))return 2;
        if(b.is(Blocks.SAND)||b.is(Blocks.RED_SAND)||b.is(Blocks.GRAVEL)||b.is(Blocks.DIRT)||b.is(Blocks.MUD))return 6;
        if(b.is(Blocks.SNOW_BLOCK)||b.is(Blocks.SNOW))return 7;
        if(b.is(Blocks.POWDER_SNOW))return 22;
        if(b.is(Blocks.HONEY_BLOCK))return 19;
        if(b.is(Blocks.SOUL_SAND))return 21;
        return b.is(Blocks.SLIME_BLOCK)?20:0;
    }
    private static boolean fluid(BlockState s){return s.is(Blocks.WATER)||s.is(Blocks.BUBBLE_COLUMN);}
    private Field medium(Player p,BlockPos at,BlockState block,int floor,double now) {
        var l=p.level();
        if(block.is(Blocks.BUBBLE_COLUMN))return new Field(block.getValue(BubbleColumnBlock.DRAG_DOWN)?18:17,UP,1,0);
        if(block.is(Blocks.WATER)) {
            int depth=block.getValue(LiquidBlock.LEVEL),dx=0,dz=0;
            for(var dir:Direction.Plane.HORIZONTAL) {
                BlockPos n=at.relative(dir);if(!l.hasChunkAt(n))continue;
                var side=l.getBlockState(n);int slope;
                if(fluid(side))slope=(side.is(Blocks.WATER)?(side.getValue(LiquidBlock.LEVEL)&7):0)-(depth&7);
                else if(side.isAir() && fluid(l.getBlockState(n.below())))slope=8-(depth&7);
                else continue;
                dx+=dir.getStepX()*slope;dz+=dir.getStepZ()*slope;
            }
            return dx!=0||dz!=0?new Field(16,new Vec3(dx,0,dz),Math.min(1,.36+.1*Math.hypot(dx,dz)),0):
                    (depth&8)!=0?new Field(16,new Vec3(0,-1,0),.8,0):STILL;
        }
        if(floor==19||floor==21||floor==22)return new Field(floor,UP,.8,0);
        if(now>=skyDue){
            skyDue=now+18;sky=STILL;
            boolean rain=l.isRainingAt(at);
            if((rain||at.getY()>=112)&&l.canSeeSky(at)){double a=.55+.35*Math.sin(now/750);
                sky=new Field(rain?23:24,new Vec3(Math.cos(a),0,Math.sin(a)),rain?.8:Math.min(.85,.28+(at.getY()-112)/150.),0);}
        }
        return sky;
    }
    private static Face face(Player p,Vec3 pos,Vec3 preceding,boolean ceiling) {
        double h=p.getBbHeight(),w=p.getBbWidth();Vec3 middle=pos.add(0,h*.55,0);Face best=null;
        double bestRank=Double.POSITIVE_INFINITY;
        for(Direction d:Direction.values()){
            if(d==Direction.DOWN || d==Direction.UP&&!ceiling)continue;
            Vec3 n=Vec3.atLowerCornerOf(d.getNormal());double reach=(d==Direction.UP?h*.45:w*.5)+.19;
            var cell=BlockPos.containing(middle.add(n.scale(reach)));if(!p.level().hasChunkAt(cell))continue;
            var shape=p.level().getBlockState(cell).getCollisionShape(p.level(),cell);
            if(shape.isEmpty())continue;
            var box=shape.bounds().move(cell);
            // Match the reference actor skin clearance, not arbitrary eye-level camera rays.
            int i=d.getAxis()==Direction.Axis.X?0:d.getAxis()==Direction.Axis.Y?1:2;
            if(i!=0&&(middle.x<box.minX-.015||middle.x>box.maxX+.015) ||
               i!=1&&(middle.y<box.minY-.015||middle.y>box.maxY+.015) ||
               i!=2&&(middle.z<box.minZ-.015||middle.z>box.maxZ+.015))continue;
            boolean positive=d.getAxisDirection()==Direction.AxisDirection.POSITIVE;
            double plane=i==0?(positive?box.minX:box.maxX):i==1?(positive?box.minY:box.maxY):(positive?box.minZ:box.maxZ);
            int sign=d.getAxisDirection().getStep();double component=i==0?middle.x:i==1?middle.y:middle.z;
            double gap=(plane-component)*sign;
            if(gap<-.02||gap>reach)continue;
            double rank=gap-reach-(preceding.dot(n)>.09?100:0);
            if(rank<bestRank){bestRank=rank;best=new Face(n,(plane-(i==0?pos.x:i==1?pos.y:pos.z))*sign);}
        }
        return best;
    }
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e) {
        if(e.phase!=TickEvent.Phase.END)return;
        var mc=Minecraft.getInstance();var level=mc.level;
        if(level==null){ROWS.clear();return;}
        ROWS.keySet().removeIf(p->p.level()!=level||p.isRemoved()||!FORMS.contains(ClientMorphs.current(p).form()));
        for(Player p:level.players()){
            var state=ClientMorphs.current(p);
            if(!FORMS.contains(state.form())||state.style().equals("squeeze")||p.isPassenger()||p.isDeadOrDying()
                || mc.player!=null&&p.distanceToSqr(mc.player)>48*48){ROWS.remove(p);continue;}
            ROWS.computeIfAbsent(p,ignored->new BodyEnvironmentForces()).sample(p,Forms.effectiveScale(p,state));
        }
    }
    private void sample(Player p,float size) {
        Vec3 pos=p.position();double now=p.level().getGameTime()*1.5;
        if(clock==now)return;
        var st=ClientMorphs.current(p);var blockPos=BlockPos.containing(pos.add(0,.06,0));
        var b=p.level().getBlockState(blockPos);int floor=surface(b);
        if(floor==0)floor=surface(p.level().getBlockState(BlockPos.containing(pos.add(0,-.09,0))));
        boolean water=fluid(b),ground=p.onGround();
        var nextWall=st.form().equals("paper")||st.form().equals("cube")||velocity.horizontalDistance()>.06?
                    face(p,pos,velocity,st.form().equals("cube")):null;
        field=medium(p,blockPos,b,floor,now);
        if(point==null||now-clock<=0||now-clock>4||pos.distanceToSqr(point)>25||!form.equals(st.form())||manual!=st.scale()){
            form=st.form();manual=st.scale();point=pos;velocity=runVelocity=Vec3.ZERO;
            event=null;steps=0;grounded=ground;wet=water;surface=floor;wall=nextWall;
            clock=moved=turn=now;lastWall=now-100;runYaw=yaw=p.yBodyRot;return;
        }
        Vec3 delta=pos.subtract(point);
        double dt=now-clock,elapsed=Math.max(dt,Math.min(3.,now-moved));
        Vec3 v=new Vec3(delta.x/elapsed,delta.y/(velocity.lengthSqr()==0?dt:elapsed),delta.z/elapsed);
        double speed=velocity.horizontalDistance(),next=v.horizontalDistance(),vy=velocity.y;
        boolean repeat=v.lengthSqr()==0&&now-moved<3;
        if(v.lengthSqr()!=0)moved=now;
        Vec3 retained=repeat?velocity:v;
        double mass=size<.6?.75:size>=1.8?1.45:1;
        if(water&&!wet&&Math.min(vy,v.y)<-.17)impulse(15,UP,-Math.min(vy,v.y)*2,now,pos,0,1);
        else if(wet&&!water&&v.y>.08)impulse(8,UP,.5+v.y,now,point,0,1);
        else if(!ground&&grounded&&v.y>.09)impulse(wet?8:switch(surface){
            case 6->6;case 7,22->7;case 19->30;case 20->20;default->5;},UP,.45+v.y,now,point,0,1);
        else if(ground&&!grounded&&floor==20&&vy<-.055)impulse(20,UP,.48-vy,now,pos,0,1);
        if(speed>=.15&&!repeat){
            boolean reverse=velocity.x*v.x+velocity.z*v.z<-.38*speed*Math.max(.01,next);
            boolean stop=next<speed*.5||((floor==2||floor==3)&&next<speed*.91);
            boolean turned=Math.abs(Mth.wrapDegrees(p.yBodyRot-yaw))>75 || Math.abs(Mth.wrapDegrees(p.yBodyRot-runYaw))>110;
            double into=nextWall==null?0:velocity.dot(nextWall.normal);
            if(into>.105&&(stop||reverse||into-v.dot(nextWall.normal)>.08)){
                impulse(4,nextWall.normal,.42+speed*1.7,now,pos,nextWall.reach,1);lastWall=now;
            } else if((stop||reverse||turned)&&now-lastWall>9) {
                Vec3 old=turned&&!reverse&&runVelocity.lengthSqr()>0?runVelocity:velocity;
                impulse(floor==2||floor==3?floor:1,new Vec3(old.x,0,old.z),unit(.35+speed*2)*Math.min(1,mass),now,null,0,mass);
            }
        }
        if(now-turn>=5||speed<.09){runYaw=p.yBodyRot;turn=now;runVelocity=retained;}
        if(nextWall!=null&&(next>.065||form.equals("paper")||form.equals("cube")))
            field=new Field(9,nextWall.normal,unit(.48+next),nextWall.reach);
        else if(wall!=null&&nextWall==null)impulse(10,wall.normal,.6,now,null,0,1);
        if(size<.6&&next>.035&&field==STILL)field=new Field(11,new Vec3(-v.x,0,-v.z),unit(next*5),0);
        steps+=delta.horizontalDistance();
        if(size>=1.8&&ground&&steps>=1.25){impulse(12,UP,.4+next*2,now,pos,0,1);steps%=1.25;}
        point=pos;clock=now;velocity=retained;surface=floor;wet=water;grounded=ground;wall=nextWall;yaw=p.yBodyRot;
    }
    static Frame frame(Player p,float actorYaw,float pt,float size) {
        var r=ROWS.get(p);if(r==null)return NONE;
        int k=r.field.kind;double power=r.field.power,reach=r.field.reach,t=0;
        Vec3 direction=r.field.direction,at=p.getPosition(pt);
        double now=(p.level().getGameTime()+pt)*1.5;var ev=r.event;
        if(ev!=null&&now>=ev.start&&now-ev.start<ev.span){
            k=ev.kind;direction=ev.direction;power=ev.power;reach=ev.reach;t=(now-ev.start)/ev.span;
            if(ev.origin!=null) {
                if(k==4)reach+=ev.origin.subtract(at).dot(direction);
                else reach=k==15?ev.origin.y-at.y:at.y-ev.origin.y;
            }
        }
        if(k==0||r.form.equals("paper")&&ClientMorphs.current(p).style().equals("wall"))return NONE;
        double y=Math.toRadians(actorYaw),c=Math.cos(y),s=Math.sin(y);
        double x=direction.x*c+direction.z*s,z=direction.x*s-direction.z*c;
        double az=nearest(Math.atan2(z,x)*32/Math.PI)*Math.PI/32;
        double el=nearest(Math.atan2(direction.y,Math.hypot(x,z))*6/Math.PI)*Math.PI/6;
        Vec3 quant=new Vec3(Math.cos(az)*Math.cos(el),Math.sin(el),Math.sin(az)*Math.cos(el));
        return new Frame(k,nearest(unit(t)*63)/63f,nearest(unit(power)*15)/15f,
                2f*nearest(Mth.clamp(reach*8/size,0,15)),quant);
    }
}