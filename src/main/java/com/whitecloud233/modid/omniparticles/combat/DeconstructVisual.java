package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.elements.Element;
import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxWire;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Mode 18: the source emits one primary and up to three confirmed/terrain-clipped side legs. */
final class DeconstructVisual {
    private static final int MODE=18;
    private static final int[] SLOTS={18,1801,1802,1803};
    private static final float TTL=.4f;
    private static final int VOICE_INTERVAL=24;
    private final boolean[] active=new boolean[SLOTS.length];
    private int rgb=DeconstructColors.INITIAL;
    private long voiceAt;

    void begin(ServerPlayer owner,DeconstructPaths.Sight path,CombatTuning cast,long now) {
        rgb=DeconstructColors.INITIAL; voiceAt=now;
        update(owner,path,path.legs(),cast,now);
    }

    void accepted(LivingEntity target) { rgb=DeconstructColors.of(target); }

    void update(ServerPlayer owner,DeconstructPaths.Sight path,List<DeconstructPaths.Leg> legs,
                CombatTuning mod,long now) {
        if(path.primary()==null) {
            stop(owner);
            return;
        }
        Vec3 aim=owner.getLookAngle(), eye=owner.getEyePosition();
        // The engine switches only the locally owned primary to the left-bottom
        // caster hand; the reflected/secondary starts always keep their own anchors.
        Vec3 hand=eye.add(-.24*aim.z,-.30,.24*aim.x);
        Vec3 chest=CombatShaderPayload.chest(owner);
        int word=CombatShaderPayload.word(mod);
        boolean wasActive=active[0];
        track(owner,0,0,hand,path.primary(),chest,word);
        if(active[0]&&(!wasActive||now>=voiceAt)) {
            voice(owner,hand.lerp(path.primary(),.5),mod);
            voiceAt=now+VOICE_INTERVAL;
        }
        int count=Math.min(3,legs.size());
        for(int n=0;n<count;n++) {
            var leg=legs.get(n);
            track(owner,n+1,leg.kind(),leg.start(),leg.end(),chest,word);
        }
        for(int n=count+1;n<SLOTS.length;n++) stop(owner,n);
    }

    private void track(ServerPlayer owner,int index,int param,Vec3 start,Vec3 end,Vec3 chest,int word) {
        Vec3 at=start.lerp(end,.5);
        if(!BedrockFxWire.track(owner,SLOTS[index],MODE,param,at,
                CombatShaderPayload.offset(start,at,word),CombatShaderPayload.offset(end,at,rgb),
                CombatShaderPayload.offset(chest,at,0),TTL,true)) {
            stop(owner,index);
            return;
        }
        active[index]=true;
    }

    void stop(ServerPlayer owner) {
        for(int i=0;i<SLOTS.length;i++) stop(owner,i);
    }

    private void stop(ServerPlayer owner,int i) {
        if(active[i]) BedrockFxWire.stop(owner,SLOTS[i]);
        active[i]=false;
    }

    private static void voice(ServerPlayer owner, Vec3 at, CombatTuning tuning) {
        CombatFx.sound(owner,at,SoundEvents.BEACON_AMBIENT,.4f,1.35f);
        CombatFx.sound(owner,at,SoundEvents.GUARDIAN_ATTACK,.4f,1.35f);
        Element element=tuning.element();
        if(element==null) return;
        SoundEvent detail=switch(element) {
            case STEAM -> SoundEvents.FIRE_EXTINGUISH;
            case STORM -> SoundEvents.GUARDIAN_ATTACK;
            case PULSE -> SoundEvents.LEVER_CLICK;
            case LANTERN -> SoundEvents.EXPERIENCE_ORB_PICKUP;
            case WATER -> SoundEvents.WATER_AMBIENT;
            case AMBER -> SoundEvents.AMETHYST_BLOCK_CHIME;
        };
        float pitch=(1.35f+(owner.getRandom().nextFloat()-.5f)*.16f)*(tuning.overdrive()?.90f:1f);
        CombatFx.sound(owner,at,detail,tuning.overdrive()?.5f:.4f,pitch);
    }
}
