package com.whitecloud233.modid.omniparticles.client.render;

import com.whitecloud233.modid.omniparticles.combat.MobParticleScene;
import com.whitecloud233.modid.omniparticles.combat.MobParticleScene.Row;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.Vec3;
import static com.whitecloud233.modid.omniparticles.combat.MobParticleScene.*;

/** Direct port of assimilation/parameters.py and visual.follow: the simulation
 * supplies identities and hits once; head/feet/strides are sampled per observer. */
final class MobParticleFrames {
    private MobParticleFrames(){}
    record Frame(float[] body,float[] joints,float[] flow,float[] focus,float speed,int pose,float impact,float collapse,float gather){}
    static final class Track {
        Vec3 previous;
        float speed,stride;int sampled=Integer.MIN_VALUE,medium=-1,transition,pose;
        void update(LivingEntity mob){
            if(mob.tickCount==sampled)return;
            int elapsed=mob.tickCount-sampled;var pos=mob.position();
            if(previous==null||elapsed<1||elapsed>4||pos.distanceToSqr(previous)>25){speed=0;stride=0;elapsed=1;}
            else{
                double d=Math.hypot(pos.x-previous.x,pos.z-previous.z);
                float steps=Math.max(1f,elapsed*1.5f),target=unit((float)(6.5*d)/steps);
                speed+=(target-speed)*(1-(float)Math.pow(.66,steps));
                stride=(stride+(float)Math.min(.85*steps,d*6.))%(2*Mth.PI);
            }
            previous=pos;sampled=mob.tickCount;
            int m=mob.isInWater()?(mob.onGround()?3:2):mob.onGround()?0:1;
            if(m!=medium){medium=m;transition=sampled;}
        }
    }
    private static float unit(double x){return (float)Math.max(0,Math.min(1,x));}
    private static float smooth(double x){float t=unit(x);return t*t*(3-2*t);}
    private static Vec3 pixels(Vec3 world,float yaw){double a=Math.toRadians(yaw),c=Math.cos(a),s=Math.sin(a);return new Vec3((world.x*c+world.z*s)*16,world.y*16,(world.x*s-world.z*c)*16);}
    private static Vec3 toward(Vec3 from,Vec3 target,float yaw){return target==null?Vec3.ZERO:pixels(target.subtract(from),yaw);}
    private static float[] pair(Vec3 v,float w){return new float[]{(float)v.x,(float)v.y,(float)v.z,w};}
    static Frame frame(Row r,LivingEntity mob,Track track,Vec3 pos,float yaw,double tick,float partial,Vec3 chest){
        if(r.mode()==PILE||r.mode()==GATHER){
            float collapse=unit((tick-r.born())/16.0),gather=r.mode()==GATHER?unit((tick-r.gather())/14.0):0;
            float fade=r.mode()==GATHER?1:unit((r.until()-tick)/12.);
            Vec3 target=toward(pos,chest!=null?chest:r.via()!=null?r.via():pos,yaw);
            Vec3 via=r.via()!=null?toward(pos,r.via(),yaw):target;
            int pose=track.pose!=0?track.pose:r.pose();
            return new Frame(new float[]{r.tile(),r.scale(),collapse,r.mode()},pair(pixels(r.impulse().scale(.85),yaw),(float)(16*(r.floor()-r.pos().y))),
                    pair(target,gather),pair(via,(pose+(r.rainbow()?128:0))+.5f*fade),0,pose,1,collapse,gather);
        }
        if (mob == null) {
            float age = unit((tick-r.born())/7.0);
            float hit = unit((tick-r.hit())*1.5/14.);
            float packed = hit + 2*Math.round(15*r.power()) + 32*Math.round(15*age);
            Vec3 pull = tick-r.beam()<6 ? toward(pos,chest,yaw) : Vec3.ZERO;
            float loss = r.beam()<0 ? 0 : (.09f+.66f*unit(r.loss()))*smooth((r.until()-tick)*.075)*age;
            return new Frame(new float[]{r.tile(),r.scale(),(float)(tick/20.),2f},new float[4],pair(pull,loss),
                    pair(pixels(new Vec3(0,r.height()*.56,-r.width()*.5),yaw),packed),0,0,hit,0,0);
        }
        track.update(mob);
        float lookX=Mth.lerp(partial,mob.xRotO,mob.getXRot()),rel=Mth.wrapDegrees(Mth.rotLerp(partial,mob.yHeadRotO,mob.yHeadRot)-yaw);
        int flags=(mob.isInWater()?8:0)+16*(Math.round(Mth.clamp(lookX,-75,75))&255)+4096*(Math.round(Mth.clamp(rel,-65,65))&255)+1048576*track.medium;
        float clip=unit((mob.tickCount+partial-track.transition)/20.);int pose=0;
        if(mob instanceof Sheep sheep&&sheep.isSheared())pose=10;
        else if(mob instanceof Creeper c)clip=unit(c.getSwelling(partial));
        else if(mob instanceof Zombie||mob instanceof IronGolem){
            float swing=mob.getAttackAnim(partial);
            if(mob instanceof IronGolem golem&&golem.getAttackAnimationTick()>0)swing=unit(1.-(golem.getAttackAnimationTick()-partial)/10.);
            if(swing>0){pose=2;clip=unit(swing);}
        }
        track.pose=pose;
        float age=(float)((tick-r.born())*1.5),left=(float)((r.until()-tick)*1.5);
        float hit=unit((tick-r.hit())*1.5/14.);
        Vec3 contact=r.contact();
        if(contact==null||contact.lengthSqr()>16){
            var dir=r.impulse();contact=new Vec3(-dir.x*r.width()*.5,r.height()*.56,-dir.z*r.width()*.5);
        }
        float packed=hit+2*Math.round(15*r.power())+32*Math.round(15*unit(age/10));
        Vec3 pull=r.beam()>=0&&tick-r.beam()<6?toward(pos,chest,yaw):Vec3.ZERO;
        float loss=r.beam()<0?0:(.09f+.66f*unit(r.loss()))*smooth(left/20)*smooth(age/6);
        return new Frame(new float[]{r.tile(),r.scale(),(float)(tick/20.),r.mode()==LOOSE?2.5f:2f},
                new float[]{track.speed,track.stride,flags,pose+(r.rainbow()?128:0)+256*Math.round(clip*30)},
                pair(pull,loss),pair(pixels(contact,yaw),packed),track.speed,pose,hit,0,0);
    }
}
