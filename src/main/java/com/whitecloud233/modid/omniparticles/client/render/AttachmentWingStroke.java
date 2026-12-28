package com.whitecloud233.modid.omniparticles.client.render;

import com.whitecloud233.modid.omniparticles.combat.CombatLook.Payload;
import net.minecraft.util.Mth;

/** Each original 60 Hz flight/dash track: shoulder lift/sweep, wrist lift/sweep, fan and torsion.
 * Rest walking, cross-fading, continuous wind loading and turning bank are not substituted animations. */
final class AttachmentWingStroke {
    private static final int[][][] FLAP={{{0,0,0,0,0,0,0},{7,33,24,-26,22,-15,12},{15,-45,-16,34,-22,27,-13},{21,-50,-13,-30,-8,35,-23},{34,14,21,-35,23,-18,18},{48,0,0,0,0,0,0}},{{0,0,0,0,0,0,0},{8,29,26,-22,26,-14,14},{14,-46,-12,39,-15,22,-18},{22,-28,-6,-49,-29,31,-35},{32,17,15,-24,30,-14,24},{43,2,3,19,6,9,-12},{54,0,0,0,0,0,0}},{{0,0,0,0,0,0,0},{6,-22,38,-16,18,29,8},{12,24,-20,26,-25,-41,-12},{18,-43,1,-24,-13,26,-18},{24,-40,3,-29,0,24,-10},{31,12,18,-8,11,-15,9},{40,0,0,0,0,0,0}},{{0,0,0,0,0,0,0},{6,20,41,-55,28,-12,0},{10,20,41,-55,28,-12,0},{14,-35,-12,26,-25,24,0},{20,-35,-12,26,-25,24,0},{24,-21,3,-23,18,-15,0},{29,-21,3,-23,18,-15,0},{38,0,0,0,0,0,0}},{{0,0,0,0,0,0,0},{7,9,66,-20,10,-26,17},{14,-20,-19,22,-12,27,-21},{20,6,45,-26,20,-19,15},{27,-16,-15,17,-9,22,-18},{35,7,12,-10,10,-9,8},{43,0,0,0,0,0,0}},{{0,0,0,0,0,0,0},{9,46,10,-29,-9,10,-27},{19,-17,-14,51,15,-21,38},{29,-26,5,-24,29,12,-35},{40,14,10,-38,-17,18,-15},{49,5,-4,13,-6,-8,12},{59,0,0,0,0,0,0}},{{0,0,0,0,0,0,0},{12,27,38,-39,27,-25,13},{16,28,38,-34,29,-26,14},{22,-36,-19,37,-33,36,-17},{28,-43,-10,-28,14,12,23},{36,13,14,-21,-13,-17,-14},{43,-8,-6,15,9,8,8},{54,0,0,0,0,0,0}}};
    private static final int[][][] DASH={{{0,0,0,0,0,0,0},{4,26,-15,-18,-14,38,8},{10,-23,56,24,26,-25,-16},{13,-18,48,-31,34,-12,-24},{16,9,13,-21,7,22,9},{19,-9,36,16,17,-19,-10},{26,7,-6,-12,-10,13,7},{34,0,0,0,0,0,0}},{{0,0,0,0,0,0,0},{4,30,-12,-34,-16,32,-24},{9,-18,58,35,16,-29,8},{14,-18,50,-41,24,-19,-36},{18,14,6,-11,-16,31,23},{22,-13,33,24,19,-10,-16},{26,-5,22,-22,17,-11,-28},{31,4,-5,12,-8,9,12},{38,0,0,0,0,0,0}},{{0,0,0,0,0,0,0},{3,25,-12,18,-13,-38,-10},{7,-19,57,-21,17,33,18},{10,-17,45,14,27,14,-11},{12,18,3,11,-10,-27,10},{14,-16,42,-16,14,24,-12},{18,8,12,13,-8,-18,9},{21,-7,22,-10,7,12,-7},{25,3,-4,6,-3,-6,3},{30,0,0,0,0,0,0}},{{0,0,0,0,0,0,0},{3,15,-11,-40,-14,12,0},{5,15,-11,-40,-14,12,0},{8,-15,53,32,31,-17,0},{11,-15,53,32,31,-17,0},{14,12,12,-34,-17,18,0},{16,-9,38,21,25,-14,0},{19,-9,38,21,25,-14,0},{23,6,-6,-19,-12,9,0},{26,-4,10,11,7,-5,0},{32,0,0,0,0,0,0}},{{0,0,0,0,0,0,0},{3,11,-17,-21,-13,34,21},{8,-7,64,15,18,-32,-19},{11,7,33,-31,24,9,23},{13,13,-8,-10,-16,28,14},{16,-8,53,19,13,-29,-19},{20,6,9,-19,12,21,14},{23,-5,28,9,8,-15,-12},{27,3,-6,-7,-7,10,8},{34,0,0,0,0,0,0}},{{0,0,0,0,0,0,0},{5,34,-10,-26,-19,19,-33},{11,-13,51,37,-11,-25,19},{17,-27,29,-16,39,16,-45},{21,13,6,-31,17,22,-18},{25,4,30,23,-10,-15,26},{30,-9,10,8,21,-9,-19},{36,5,-5,-13,-6,8,8},{42,0,0,0,0,0,0}},{{0,0,0,0,0,0,0},{4,23,-16,-26,-18,37,15},{10,-17,54,21,10,-38,-9},{14,-17,51,-21,34,33,32},{17,8,13,16,-13,-33,-20},{21,-11,37,-14,22,24,15},{25,7,9,11,-11,-17,-10},{29,-5,18,-8,12,12,8},{34,3,-5,5,-5,-8,-4},{40,0,0,0,0,0,0}}};
    private static final int[] PERIOD={20,21,17,16,13,24,25}, ZERO=new int[6];
    private static final int[][] RUSH={{11,8,6,-5,3},{12,10,5,-3,7},{9,5,8,-8,2},{14,4,7,-2,0},{8,9,4,-6,5},{10,13,9,-4,10},{13,6,5,-7,3}};
    private int[] angles=ZERO,carry=ZERO,fade=ZERO;
    private int element=-1;
    private long stamp=-1;
    private double last=-1,yaw,fadeAt=-1000;
    double spread,drive,pitch,bank,rush;
    boolean beat,dash,cycle;
    int flash=31;
    static int unit(double x,int max){return (int)Math.round(Mth.clamp(x,0.,1.)*max);}
    static double smooth(double t){return t*t*(3-2*t);}
    private static int[] blend(int[] a,int[] b,double k){int[] out=new int[6];for(int i=0;i<6;i++)out[i]=(int)Math.floor(a[i]+(b[i]-a[i])*k+.5);return out;}
    private static int[] frame(int[][] keys,int f){
        for(int i=1;i<keys.length;i++)if(f<=keys[i][0]){int[] a=keys[i-1],b=keys[i],out=new int[6];
            double k=smooth((f-a[0])/(double)(b[0]-a[0]));for(int j=0;j<6;j++)out[j]=(int)Math.floor(a[j+1]+(b[j+1]-a[j+1])*k+.5);return out;}
        return ZERO;
    }
    private int[] loaded(int[] v) {
        var r=RUSH[element];double pr=Mth.clamp((v[2]-v[0])/45.,-1.,1.);
        double[] offset={0,Math.min(r[0],68-v[1]),r[1]*pr,r[2]*(1+v[2]/72.),r[3],r[4]*pr};
        int[] out=new int[6];for(int i=0;i<6;i++)out[i]=(int)Math.floor(v[i]+rush*offset[i]+.5);return out;
    }
    private int[] walk(BodyCoatMotion.Sample m,int phase) {
        double g=phase==0?m.speed()*(1-spread):0,s=m.stride(),l=Math.sin(s-.25);
        double[] v={10*l,7+6*Math.sin(s+.8),13*Math.sin(s-1.4),9*Math.sin(s-1.9),-6*l,8*Math.sin(s-1)};
        int[] out=new int[6];for(int i=0;i<6;i++)out[i]=(int)Math.floor(v[i]*g+.5);return out;
    }
    int[] sample(Payload row,BodyCoatMotion.Sample m,double now,double rotation,int phase,boolean rain) {
        var t=row.pose();int el=rain?0:row.element()+1;long event=Math.max(t.flap(),t.gust());
        double dt=now-last;boolean fresh=last<0||dt< -1||dt>12,air=phase==1;
        double k=fresh?1:1-Math.pow(.68,Math.max(0,dt));
        double turn=fresh?0:Mth.wrapDegrees(rotation-yaw)/Math.max(.5,dt);
        last=now;yaw=rotation;
        spread+=((air?1:0)-spread)*k;pitch+=((air?t.wingPitch():0)-pitch)*k;
        drive+=((air?Math.min(1,m.speed()*.35+Math.max(0,m.forward())*.65):0)-drive)*k;
        double fast=air&&t.flight()>=0&&t.wingSprinting()?1:0;rush+=(fast-rush)*k;if(Math.abs(fast-rush)<.04)rush=fast;
        bank+=((air?Mth.clamp(turn*.115-m.lateral()*.7,-1.,1.):0)-bank)*k;
        boolean useDash=event>=0&&event==t.dash()&&event==t.gust();
        if(el!=element||event!=stamp){carry=!fresh&&el==element&&stamp<event?angles:ZERO;element=el;stamp=event;}
        int[][] keys=useDash?DASH[el]:FLAP[el];int length=keys[keys.length-1][0];
        boolean previous=cycle&&!fresh;beat=dash=cycle=false;int[] pose;
        double since=now-event*1.5;
        if(event>=0&&since>=0&&2*since<length){
            dash=useDash;beat=true;if(dash)rush=0;
            int f=(int)(since*2+.5);pose=frame(keys,f);if(rush>0&&!dash)pose=loaded(pose);
            int lead=dash?DASH[el][1][0]:6;if(f<lead)pose=blend(carry,pose,smooth(f/(double)lead));
            if(dash&&phase==0&&m.speed()>0&&length-f<6)pose=blend(pose,walk(m,phase),smooth(1-(length-f)/6.));
        }else if(air&&t.flight()>=0&&now>=Math.max(1.5*t.flight(),event<0?-1:1.5*event+length*.5)) {
            beat=cycle=true;double elapsed=now-Math.max(1.5*t.flight(),event<0?-1:1.5*event+length*.5);
            var ordinary=FLAP[el];int lastFrame=ordinary[ordinary.length-1][0],f=(int)((elapsed%PERIOD[el])*lastFrame/PERIOD[el]+.5);
            pose=blend(ZERO,frame(ordinary,f),.78-.21*drive-.18*Math.max(0,pitch));if(rush>0)pose=loaded(pose);
        }else{
            pose=walk(m,phase);if(previous){fadeAt=now;fade=angles;}
            if(now>=fadeAt&&now-fadeAt<5)pose=blend(fade,pose,smooth((now-fadeAt)/5));
        }
        if(beat)fadeAt=-1000;
        angles=pose;
        flash=dash?(int)Math.min(20,since):rush>0?21+(int)Math.round(rush*10):t.flap()<0?31:(int)Mth.clamp((now-1.5*t.flap())*2/3,0.,31.);
        return new int[]{(pose[5]&255)<<16,((pose[3]&127)<<10)|((pose[4]&127)<<17),
            (pose[0]&255)|((pose[1]&255)<<8)|((pose[2]&255)<<16)};
    }
}
