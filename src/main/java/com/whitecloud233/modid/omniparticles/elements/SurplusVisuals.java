package com.whitecloud233.modid.omniparticles.elements;

import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxWire;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Original detached surplus art. No pulls, damage, or ledger mutations. */
final class SurplusVisuals {
    private static final int STORM=17, FIRST_SLOT=17100, DEFAULT_COLOR=0x9275ba;
    private static final int PACK12=(((0x92+8)/17)<<8)|(((0x75+8)/17)<<4)|((0xba+8)/17);
    private static final float INKS=PACK12+4096*PACK12;
    private static final Map<ServerPlayer,Integer> RINGS=new WeakHashMap<>();
    private static final Map<ServerPlayer,Long> SHED=new WeakHashMap<>();
    private SurplusVisuals() {}
    static void refresh(ServerPlayer p,int stage,boolean compressed) {
        if(stage<2 || MorphSessions.current(p).nativeBody()) { clear(p); return; }
        int count=stage==2?1:2;
        int before=RINGS.getOrDefault(p,0);
        if(before==2&&count==1)BedrockFxWire.stop(p,FIRST_SLOT+1);
        float scale=Forms.effectiveScale(p,MorphSessions.current(p));
        for(int ring=0;ring<count;ring++)BedrockFxWire.track(p,FIRST_SLOT+ring,STORM,ring+(compressed?2:0),p.position(),
            new float[]{(1.2f+.45f*ring)*16*scale,stage,INKS,INKS},new float[]{0,0,0,coat(p)},new float[4],.60f,true);
        RINGS.put(p,count);
    }
    static void clear(ServerPlayer p) {
        int before=RINGS.getOrDefault(p,0);
        RINGS.remove(p);
        if(!p.isAlive()||p.isRemoved())return;
        for(int i=0;i<before;i++)BedrockFxWire.stop(p,FIRST_SLOT+i);
    }
    static void grow(ServerPlayer p,int stage) {
        BedrockFxWire.send(p,23,5,p.position(),new float[]{16*p.getBbHeight(),DEFAULT_COLOR,stage,coat(p)},new float[4],new float[4],.9f,true);
    }
    static boolean shed(ServerPlayer p,int lost) {
        long tick=p.level().getGameTime();
        if(tick-SHED.getOrDefault(p,-100L)<5)return true;
        SHED.put(p,tick);
        Vec3 dir=Vec3.directionFromRotation(0,p.yBodyRot);
        return BedrockFxWire.send(p,23,6,p.position(),
            new float[]{16*p.getBbHeight(),DEFAULT_COLOR,lost,coat(p)},new float[]{(float)dir.x,0,(float)-dir.z,0},new float[4],.8f,true);
    }
    static boolean purge(ServerPlayer p,Vec3 pos,double radius,float height) {
        return BedrockFxWire.send(p,23,7,pos,new float[]{16*(float)radius,INKS,INKS,16*height},
            new float[]{coat(p),0,0,0},new float[4],1.6f,true);
    }
    private static float coat(ServerPlayer p) { return ReactionShader.code(ElementLoadout.equipped(p).orElse(null)); }
}
