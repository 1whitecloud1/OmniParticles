package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.elements.ElementLoadout;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Server-authored pose stamps only; no client action or hit is accepted on this channel. */
public record OrganTelemetry(long wingEquip,long haloEquip,long clawEquip,long flap,long gust,long dash,
                            long flight,long bareUntil,long shieldUntil,long shoot,long intercept,long volley,
                            long clawHit,int aim,int alert,int windup,int bits,int wingAttitude) {
    public enum WingPhase {
        READY, FLAP, FLIGHT, GLIDE, SHIELD, BARE;
        public boolean airbornePose(){return this==FLAP||this==FLIGHT||this==GLIDE;}
    }
    private static final WingPhase[] WING_PHASES=WingPhase.values();
    static final int WING_READY=packWing(WingPhase.READY,0,false);
    static final OrganTelemetry EMPTY=new OrganTelemetry(-1,-1,-1,-1,-1,-1,-1,0,0,-1,-1,-1,-1,0,0,0,0,WING_READY);
    public WingPhase wingPhase(){return WING_PHASES[wingAttitude&7];}
    public float wingPitch(){return (((wingAttitude>>3)&31)-10)*.1f;}
    public boolean wingSprinting(){return (wingAttitude&256)!=0;}

    // The Bedrock server publishes the signed pitch in deciles, not the player's gaze.
    static int packWing(WingPhase mode,double up,boolean sprinting) {
        double pitch=mode.airbornePose()?-up*(mode==WingPhase.GLIDE?1.:1.8):0.;
        int signed=(int)Math.copySign(Math.floor(Math.min(1.,Math.abs(pitch))*10.+.5),pitch);
        return mode.ordinal()|((10+signed)<<3)|(mode==WingPhase.FLIGHT&&sprinting?256:0);
    }
    static OrganTelemetry capture(ServerPlayer p,OrganWing w,OrganHalo h,OrganClaw c) {
        if(!w.equipped()&&!h.equipped()&&!c.equipped())return EMPTY;
        return new OrganTelemetry(w.equipped()?w.equippedAt:-1,h.equipped()?h.equippedAt:-1,c.equipped()?c.equippedAt:-1,
            w.flapAt,w.gustAt,w.dashAt,w.airAt,w.bareUntil(),w.shieldUntil(),h.shotAt,h.blockAt,h.volleyAt,
            c.hitAt,pack(c.visualAim),pack(h.alertDirection),c.windup,
            (CombatTuning.now(p).overdrive()?1:0)|(ElementLoadout.free(p)?2:0)|(h.alternation<<2)|(c.altMode<<3),
            w.pilot(p.level().getGameTime()));
    }
    private static int unit(double d){return (int)Math.round(Math.max(0,Math.min(1,.5+d*.5))*127);}
    public static int pack(Vec3 v){return unit(v.x)|(unit(v.y)<<7)|(unit(v.z)<<14);}
    public static Vec3 unpack(int word){return new Vec3((word&127)/63.5-1,((word>>7)&127)/63.5-1,((word>>14)&127)/63.5-1);}
    void write(FriendlyByteBuf b) {
        for(long n:new long[]{wingEquip,haloEquip,clawEquip,flap,gust,dash,flight,bareUntil,shieldUntil,shoot,intercept,volley,clawHit})b.writeVarLong(n+1);
        b.writeVarInt(aim);b.writeVarInt(alert);b.writeByte(windup);b.writeByte(bits);b.writeVarInt(wingAttitude);
    }
    static OrganTelemetry read(FriendlyByteBuf b) {
        long[] t=new long[13];for(int i=0;i<t.length;i++){long n=b.readVarLong();if(n<0)throw new IllegalArgumentException("negative organ stamp");t[i]=n-1;}
        int a=b.readVarInt(),d=b.readVarInt(),w=b.readUnsignedByte(),m=b.readUnsignedByte();
        int pilot=b.readVarInt();
        if(a<0||a>=1<<21||d<0||d>=1<<21||w>18||m>15||pilot<0||pilot>=512
            ||(pilot&7)>=WING_PHASES.length||((pilot>>3)&31)>20
            ||((pilot&256)!=0&&(pilot&7)!=WingPhase.FLIGHT.ordinal()))
            throw new IllegalArgumentException("invalid organ pose");
        return new OrganTelemetry(t[0],t[1],t[2],t[3],t[4],t[5],t[6],t[7],t[8],t[9],t[10],t[11],t[12],a,d,w,m,pilot);
    }
}