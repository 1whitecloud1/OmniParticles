package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.elements.ElementSurplus;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Iterator;
import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxWire;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;

/** Missing red hearts claim finite grains. A one-use shard credit never creates more health than the accepted loss. */
final class WoundRecovery {
    private static final int SHARD_SLOT=4110;
    private static final class Shard {
        final BitSet grains;
        final WoundShardContacts contacts;
        final int slot;
        float credit;
        long expires;
        boolean remnant;
        Shard(BitSet grains, Vec3 at, float credit, long until, int slot) {
            this.grains=grains;this.contacts=new WoundShardContacts(at);this.credit=credit;this.expires=until;this.slot=slot;
        }
    }
    private final ArrayList<Shard> shards = new ArrayList<>(4);
    private float hp = -1, max = -1;
    private int target, leased = -1;
    private long hurtAt = -1, crouchAt = -1;
    private Vec3 attacker;
    private Vec3 lastWound=DetachedGrains.CHEST;

    java.util.List<Vec3> points(long now) {
        return shards.stream().filter(s -> !s.remnant && s.expires > now).map(s -> s.contacts.point()).toList();
    }

    int target() { return target; }
    boolean critical() { return max > 0 && hp < max*.35f; }

    void incoming(ServerPlayer owner, DamageSource hit, long now) {
        hurtAt = now;
        attacker = hit.getSourcePosition();
    }

    void tick(ServerPlayer owner, long now) {
        float health = owner.getHealth(), maximum = owner.getMaxHealth();
        if (!(maximum > 0) || !owner.isAlive()) return;
        boolean fresh = hp >= 0 && hp > health && max == maximum;
        float loss = fresh ? hp-health : 0;
        float ratio = Math.max(0,Math.min(1,health/maximum));
        int wanted = Math.round((1-ratio) * GrainPool.CAPACITY);
        Vec3 away = attacker != null && now-hurtAt<=2 ? owner.position().subtract(attacker).normalize()
                : SpecialMotion.forward(owner).scale(-1);
        if (away.lengthSqr() <= 1e-5) away = SpecialMotion.forward(owner).scale(-1);
        if (wanted != target || leased != wanted || hp < 0 || max != maximum) {
            Vec3 front = SpecialMotion.forward(owner), right=new Vec3(front.z,0,-front.x);
            var where = fresh ? new Vec3(-5*away.dot(right),18-7*away.y,3*away.dot(front))
                    : new Vec3(0,17,-2);
            if(fresh)lastWound=where;
            int[] order = wanted <= leased ? null : fresh ? GrainRegions.nearest(where,ratio<.35)
                    : ratio<.35 ? GrainRegions.CRITICAL_FILL : GrainRegions.BACKFILL;
            var delta = MorphResources.wounds(owner,wanted,order);
            leased = Math.max(0,leased)+delta.lost().cardinality()-delta.restored().cardinality();
            if (!delta.restored().isEmpty()) restore(owner,delta.restored(),ratio>=1);
            if (fresh && !delta.lost().isEmpty() && loss>=1) {
                Vec3 from = owner.position().add(0,.20,0);
                Vec3 to=from.add(away.multiply(1,.35,1).scale(2.9));
                to=WoundShardContacts.sweep(owner,from,to.subtract(from));
                float credit=Math.min(loss*.35f,delta.lost().cardinality()*maximum/GrainPool.CAPACITY*.35f);
                if (shards.size()==4) {
                    Shard existing=shards.get(0);
                    if (existing.remnant) {
                        shards.remove(0);
                        BedrockFxWire.stop(owner,existing.slot);
                    }
                    else {
                        existing.grains.or(delta.lost());
                        existing.credit+=credit; existing.expires=now+200; credit=0;
                    }
                }
                if (credit>0) {
                    var shard=new Shard(delta.lost(),to,credit,now+200,freeSlot());
                    shards.add(shard);
                    show(owner,shard,now);
                }
            }
        }
        if(ratio>=1)lastWound=DetachedGrains.CHEST;
        target=wanted; hp=health; max=maximum;
        if (owner.isShiftKeyDown()) { if (crouchAt<0) crouchAt=now; } else crouchAt=-1;
        if (now % 2 != 0 || shards.isEmpty()) return;
        double radius = crouchAt>=0 && now-crouchAt>=SpecialMotion.ticks(9)?5:2.5;
        for (Iterator<Shard> it=shards.iterator();it.hasNext();) {
            Shard s=it.next();
            if (s.expires<=now) {
                it.remove();
                BedrockFxWire.stop(owner,s.slot);
                continue;
            }
            Vec3 at=s.contacts.point();
            if (owner.position().distanceToSqr(at)>radius*radius
                    || !CombatWorld.clear(owner,owner.position().add(0,.2,0),at)) {
                if(!s.remnant) {
                    var contact=s.contacts.visit(owner,now);
                    if(contact.push())s.expires+=WoundShardContacts.EXTEND;
                    if(contact.stomp()) {
                        it.remove();BedrockFxWire.stop(owner,s.slot);
                        // Source leave plays the harmless homecoming nearby, even when a foe
                        // destroys the fragment. Destruction never spends a healing credit.
                        if(now<s.expires-2&&owner.position().distanceToSqr(s.contacts.point())<=5.5*5.5)
                            GrainHomeVisual.returnTo(owner,s.contacts.point(),lastWound,s.grains,true);
                        continue;
                    }
                }
                show(owner,s,now);
                continue;
            }
            it.remove(); // Commit before heal or surplus hooks can run.
            BedrockFxWire.stop(owner,s.slot);
            if (!s.remnant) com.whitecloud233.modid.omniparticles.study.StudyMarkers.collected(owner);
            if (owner.getHealth()>=maximum) {
                ElementSurplus.creditAmbient(owner,20);
            } else if (!s.remnant&&s.credit>0) {
                float before=owner.getHealth();
                owner.heal(s.credit);
                if (owner.getHealth()>before) owner.addEffect(new MobEffectInstance(MobEffects.ABSORPTION,20,0));
            }
            GrainHomeVisual.returnTo(owner,s.contacts.point(),
                owner.getHealth()>=maximum?DetachedGrains.CHEST:lastWound,s.grains,true);
            CombatFx.sound(owner,s.contacts.point(),SoundEvents.EXPERIENCE_ORB_PICKUP,.38f,1.25f);
        }
    }

    private int freeSlot() {
        for(int i=0;i<4;i++) {
            int candidate=SHARD_SLOT+i;
            if(shards.stream().noneMatch(shard->shard.slot==candidate))return candidate;
        }
        throw new IllegalStateException("Only four wound props can be active");
    }

    private static void show(ServerPlayer p,Shard s,long now) {
        var colors=DetachedGrains.runs(s.grains);
        BedrockFxWire.track(p,s.slot,0,DetachedGrains.moundCount(s.grains),s.contacts.point(),
            new float[]{0,0,0,(s.expires-now)/20f},s.contacts.glide(now),
            new float[]{colors[0],colors[1],0,DetachedGrains.palette(p)},.30f,false);
    }

    private void restore(ServerPlayer owner,BitSet restored, boolean full) {
        for (var it=shards.iterator();it.hasNext();) {
            Shard shard=it.next();
            if (shard.remnant) continue;
            if (full&&shard.credit>0) {
                shard.remnant=true; shard.credit=0; shard.grains.clear(); continue;
            }
            int before=shard.grains.cardinality();
            var former=(BitSet)shard.grains.clone();
            shard.grains.andNot(restored);
            int after=shard.grains.cardinality();
            if (after==0) {
                it.remove();
                BedrockFxWire.stop(owner,shard.slot);
                if(owner.position().distanceToSqr(shard.contacts.point())<=5.5*5.5)
                    GrainHomeVisual.returnTo(owner,shard.contacts.point(),lastWound,former,true);
            }
            else if (after < before) shard.credit *= after / (float)before;
        }
    }

    void clear(ServerPlayer owner) {
        MorphResources.release(owner,GrainPool.INJURY);
        for(var shard:shards)BedrockFxWire.stop(owner,shard.slot);
        shards.clear(); hp=max=-1; leased=-1; target=0; crouchAt=hurtAt=-1; attacker=null;
        lastWound=DetachedGrains.CHEST;
    }
}
