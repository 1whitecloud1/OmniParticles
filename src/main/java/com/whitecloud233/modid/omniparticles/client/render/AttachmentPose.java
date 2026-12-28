package com.whitecloud233.modid.omniparticles.client.render;

import com.whitecloud233.modid.omniparticles.combat.CombatLook.Payload;
import com.whitecloud233.modid.omniparticles.combat.OrganTelemetry;
import com.whitecloud233.modid.omniparticles.form.MorphState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Port of grains/{attachments,attachment_growth,organ_body}. Fractions run at the source 30 Hz. */
final class AttachmentPose {
    private static final double[] GROW={22,20,18};
    private static final int[] CLAW_PHASE={0,1,2,4,5,6,3};
    private static final float[][] SOCKETS={
        {21.4f,2.8f,7.2f,28,0}, {12,7.8f,8,21,10},{13,4,7,23,12},{1.8f,1,4,15,32},
        {2.2f,1.5f,1.6f,17,22},{7.5f,5.5f,5.5f,17,23},{17,.5f,6,23,0},{4.2f,2,3.5f,16,28},
        {14,3,6,20,8},{17,-1,6,24,0},{17,2,1,23,0},{1.6f,1,2,14,35},{13,1.8f,4,18,8},
        {4,2,5,15,30},{8.5f,6,6,18,22},{15,2,3,22,10},{3,4,4,16,30}
    };
    private static final int[] TILES={1,5,4,6,7,8,3,9,10,11,12,13,8,8,8,14,15,16,1,8,8};
    private final Payload[] rows=new Payload[3];
    private final boolean[] worn=new boolean[3];
    private final double[] start=new double[3],stop={-1,-1,-1};
    private final long[] eq={-1,-1,-1};
    private final float[][] uniforms=new float[4][4];
    private int mask;
    private final Level clockLevel;
    private int loanTick;
    private double loanTime;

    AttachmentPose(AbstractClientPlayer player){
        clockLevel=player.level();
        loanTick=player.tickCount;
        loanTime=loanTick*1.5;
    }
    boolean sameLife(AbstractClientPlayer player){return player.level()==clockLevel&&player.tickCount>=loanTick;}
    private static int unit(double n,int max){return AttachmentWingStroke.unit(n,max);}
    private static int lim(double n,int max){return (int)Mth.clamp(n,0.,(double)max);}
    private static int age(double now,long stamp){return stamp<0?31:lim((now-1.5*stamp)*2./3.,31);}
    private double level(int i,double n){return Mth.clamp(stop[i]<0?(n-start[i])/GROW[i]:(stop[i]-n)/14.,0.,1.);}
    void observe(Payload p,AbstractClientPlayer player,float partial){
        // ClientLevel.gameTime is occasionally set backwards by the server time packet.
        // Use it only to recognize a remote organ that was already worn before tracking.
        // Entity ticks are independent of that correction and pause with this session.
        loanTick=player.tickCount;
        double now=loanTime=Math.max(loanTime,(loanTick+Mth.clamp(partial,0f,1f))*1.5);
        boolean local=player==Minecraft.getInstance().player;
        for(int i=0;i<3;i++){
            long stamp=p==null?-1:switch(i){case 0->p.pose().wingEquip();case 1->p.pose().haloEquip();default->p.pose().clawEquip();};
            if(stamp>=0){
                if(!worn[i]||eq[i]!=stamp) {
                    double prior=rows[i]!=null&&stop[i]>=0?level(i,now):
                            local?0.:Mth.clamp((player.level().getGameTime()-stamp)*1.5/GROW[i],0.,1.);
                    start[i]=now-prior*GROW[i];
                    stop[i]=-1;eq[i]=stamp;
                }
                rows[i]=p;worn[i]=true;
            }else if(worn[i]){stop[i]=now+14*level(i,now);worn[i]=false;}
            if(rows[i]!=null&&stop[i]>=0&&now>=stop[i]){rows[i]=null;stop[i]=-1;eq[i]=-1;}
        }
    }
    static int socket(BodyCoatTimeline.End end){return end.form()==3?2:end.form()==6?3:
        end.form()==2&&end.tile()>=0&&end.tile()<TILES.length?TILES[end.tile()]:0;}
    int mask(){return mask;}
    int growth(){
        int word=0;
        for(int lane=0;lane<3;lane++)if(rows[lane]!=null)word|=unit(level(lane,loanTime),63)<<(6*lane);
        return word;
    }
    float[][] sample(AbstractClientPlayer p,MorphState visual,float pt,double now,float yaw,boolean eyes,boolean border,int growth){
        var profile=BodyCoatProfiles.resolve(p,visual,pt);
        int f=switch(visual.form()){case "cube","ball","paper","shell","ribbon","sand"->2;case "swarm"->3;case "puddle"->profile==null?6:2;default->1;};
        int tile=profile==null?visual.style().equals("braced")?18:0:profile.tile();
        var frame=BodyCoatRenderer.renderTimeline(p,visual,f,tile,pt);
        float[] a=SOCKETS[socket(frame.from())],b=SOCKETS[socket(frame.to())];
        double mix=AttachmentWingStroke.smooth(frame.phase());
        int[] pose=new int[5];for(int i=0;i<5;i++)pose[i]=(int)Math.round((a[i]+(b[i]-a[i])*mix)*(i==4?2:8));
        var motion=BodyCoatMotion.sample(p,yaw,pt,visual.scale());
        mask=0;
        int[] left={63,63,63};
        for(int i=0;i<3;i++)if(rows[i]!=null){mask|=1<<i;left[i]=63-(growth>>(i*6)&63);}
        boolean veiled=false;for(var r:rows)if(r!=null&&r.camouflaged())veiled=true;
        for(var v:uniforms)java.util.Arrays.fill(v,0f);
        var u=uniforms;
        u[0][0]=(float)((now/30.)%600);
        u[0][1]=unit(motion.speed(),255)|(((int)(motion.stride()/(Math.PI*2)*256)&255)<<8)|(left[2]<<16);
        u[0][2]=visual.scale();
        u[0][3]=(1<<22)|mask|(eyes?8:0)|(border?16:0)|(veiled?32:0)|(pose[3]<<6)|(pose[4]<<14);
        u[1][3]=pose[0]|((pose[1]+128)<<8)|(pose[2]<<16);
        if(rows[0]!=null){
            var r=rows[0];var t=r.pose();
            var wing=WingPilotPose.frame(p,r,motion,now,yaw,worn[0]);int form=wing.lane;
            int mods=wing.opening>0?8:coat(r); // white overdrive is purely visual
            u[2][3]=form|(wing.flash<<2)|(form==3?128:0)|(Math.max(0,(r.wingMax()-12)/4)<<8)
                |(mods<<10)|(wing.spread<<15)|(wing.drive<<20);
            u[3][0]=r.wings()|(wing.opening<<20);
            int shield=form==2?lim(now-t.shieldUntil()*1.5+18,31):31;
            int bare=now<t.bareUntil()*1.5?unit(1-(t.bareUntil()*1.5-now)/75.,63):0;
            u[3][1]=shield|(wing.bank<<5)|(bare<<10)|wing.twist;
            u[3][2]=(wing.beat?1:0)|(wing.thrust?2:0)|(wing.pitch<<2)|wing.tips;
            u[3][3]=wing.joints;
        }
        if(rows[1]!=null){
            var r=rows[1];var t=r.pose();
            u[1][0]=(r.guard()?1:0)|(r.ringOut()?2:0)|(age(now,t.shoot())<<2)|(age(now,t.intercept())<<7)|(coat(r)<<12);
            u[1][1]=(r.ringOut()?0:r.halo())|(r.haloMax()<<9)|(((t.bits()>>2)&1)<<13);
            Vec3 alert=OrganTelemetry.unpack(t.alert());int direction=0;
            if(t.intercept()>=0 && now-1.5*t.intercept()<12 && alert.horizontalDistanceSqr()>1.e-4) {
                double angle=Math.atan2(alert.x,alert.z)+Math.toRadians(p.getYRot());
                direction=1+Math.floorMod((int)Math.floor(angle/(Math.PI/4)+.5),8);
            }
            u[1][2]=31|(age(now,t.volley())<<5)|(direction<<10);
        }
        u[1][0]+=(left[1]<<17);u[1][1]+=(left[0]<<14);
        if(rows[2]!=null){
            var r=rows[2];var t=r.pose();int ph=CLAW_PHASE[Math.max(0,r.claw())];
            double ticks=Math.max(0,now-1.5*(ph==0?t.clawEquip():r.clawSince()));
            boolean surge=ph==1||ph==3||ph==4;
            int charge=ph==1?unit(ticks/18,63):surge?63:0;
            u[2][0]=ph|(lim(2*ticks,255)<<3)|(charge<<11)|(surge?1<<17:0)|(coat(r)<<18);
            Vec3 aim=OrganTelemetry.unpack(t.aim());double h=Math.toRadians(yaw),s=Math.sin(h),c=Math.cos(h);
            u[2][1]=OrganTelemetry.pack(new Vec3(aim.x*c+aim.z*s,aim.y,aim.x*s-aim.z*c));
            int swing=ph==2?10:ph==4?18:ph==6?8:0;
            int data=((t.bits()>>3)&1)|(age(now,t.clawHit())<<1);
            u[2][2]=data|(swing==0?0:unit(ticks/swing,255)<<6)|((ph==2?t.windup():0)<<14);
        }
        return u;
    }
    private static int coat(Payload r){return r.element()+1|((r.pose().bits()&3)<<3);}
}
