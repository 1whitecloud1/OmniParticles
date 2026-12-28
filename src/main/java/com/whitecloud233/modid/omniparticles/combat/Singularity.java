package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.elements.Element;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

import java.util.Set;

/** Flight, opening, pull cadence and the one terminal resolution own a single 240-cell loan. */
final class Singularity {
    static final String LEASE = "combat:singularity";
    private static final double RADIUS=6;
    private final GravityField field = new GravityField();
    private final GravityBursts bursts = new GravityBursts();
    private final SingularityVisual visual=new SingularityVisual();
    private Vec3 center, direction;
    private double distance;
    private long opened = -1;
    private int serial;
    private CombatTuning castCoat; // A core keeps the element it was thrown with (Bedrock Singularity.mod).
    private CombatTuning liveCoat(ServerPlayer p) {
        var now=CombatTuning.now(p);
        return castCoat==null?now:new CombatTuning(castCoat.element(),castCoat.strength(),now.stage(),castCoat.damageScale());
    }

    boolean active() { return center != null; }
    boolean pulling(){return active()&&opened>=0;}
    int serial() { return serial; }

    Vec3 openCenter() { return pulling() ? center : null; }
    double radius(ServerPlayer player) {
        var mod = liveCoat(player);
        double bonus = mod.is(Element.STORM) ? (mod.overdrive()?2.5:1.5) : mod.is(Element.WATER) ? (mod.overdrive()?3.5:2)
                : mod.is(Element.LANTERN) ? 1 : mod.is(Element.STEAM) && mod.strength()>=1 ? -.8 : 0;
        return mod.radius(RADIUS+mod.stage()+bonus*mod.strength());
    }

    Vec3 aimed(ServerPlayer player) {
        if (center==null || opened<0) return null;
        Vec3 delta=center.subtract(player.getEyePosition());
        return delta.lengthSqr()<=18*18 && delta.normalize().dot(player.getLookAngle())>=.975
                && CombatWorld.clear(player,player.getEyePosition(),center) ? center : null;
    }

    void cast(ServerPlayer owner, CombatCooldowns cooldowns) {
        if (active() || !cooldowns.ready(owner, "singularity_cast")) return;
        if (!MorphResources.borrow(owner, LEASE, 240)) {
            CombatCooldowns.notice(owner, "combat.omniparticles.particles.low");
            return;
        }
        cooldowns.start(owner, "singularity_cast", 6);
        center = owner.getEyePosition();
        direction = owner.getLookAngle();
        distance = 0;
        opened = -1;
        serial++;
        castCoat=CombatTuning.now(owner);
        visual.begin();
        visual.track(owner,center,direction,false,radius(owner),castCoat);
        CombatFx.sound(owner, center, SoundEvents.ENDERMAN_TELEPORT, .7f, .6f);
    }

    void tick(ServerPlayer owner, long now) {
        if (center == null) return;
        if (opened < 0) {
            double reach = 10 + (castCoat.is(Element.STORM) ? 5*castCoat.strength() : 0);
            Vec3 end = center.add(direction.scale(Math.min(1.5, reach - distance)));
            var hit = CombatWorld.sweep(owner, center, end, .12, false, Set.of());
            if (hit.unloaded()) {
                clear(owner);
                return;
            }
            distance += center.distanceTo(hit.point());
            center = hit.wall() == null ? hit.point() : hit.point().subtract(direction.scale(.02));
            var cast=liveCoat(owner);
            if(hit.target()!=null||hit.wall()!=null||distance>=reach-.001) {
                opened=now;
                if (cast.is(Element.WATER)) {
                    Vec3 floor = center.add(0,-6,0);
                    if (CombatWorld.loaded(owner,center,floor)) {
                        var hitFloor=CombatWorld.blockClip(owner,center,floor);
                        if (hitFloor.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) center=hitFloor.getLocation().add(0,.1,0);
                    }
                }
                sample(owner,0);
                visual.open(owner,center,radius(owner),cast);
            } else visual.track(owner,center,direction,false,radius(owner),cast);
            return;
        }
        long age = now - opened;
        var coat=liveCoat(owner);
        if (age >= 70 + (coat.is(Element.AMBER)?coat.duration(coat.overdrive()?45:30):0)) {
            resolve(owner,true,false);
            return;
        }
        if (age % 2 != 0) return;
        double radius=radius(owner);
        if(age%6==0)Assimilation.collect(owner,center,radius);
        if(age%10==0)sample(owner,age/10);
        visual.track(owner,center,Vec3.ZERO,true,radius,coat);
        field.pull(owner,center,radius,age,coat);
    }

    private void sample(ServerPlayer owner,long step) {
        double ring=step==0?0:Math.min(RADIUS*.65,1+step*.45), angle=step*2.3999632;
        var level=owner.serverLevel();
        BlockPos at=BlockPos.containing(center.add(Math.cos(angle)*ring,0,Math.sin(angle)*ring));
        if(!level.hasChunk(at.getX()>>4,at.getZ()>>4))return;
        for(int down=0;down<6;down++) {
            var block=level.getBlockState(at.below(down));
            if(!block.isAir()&&!block.liquid()) {
                visual.addInk(CannonMaterial.of(block).ink());
                if (liveCoat(owner).stage()>=2 && (block.is(net.minecraft.tags.BlockTags.DIRT)
                        || block.is(net.minecraft.tags.BlockTags.SAND) || block.is(net.minecraft.tags.BlockTags.LEAVES)))
                    field.sample(at.below(down).asLong());
                break;
            }
        }
    }

    void finish(ServerPlayer owner, boolean absorb) { resolve(owner,absorb,true); }

    private void resolve(ServerPlayer owner, boolean absorb, boolean manual) {
        if (!active()) return;
        Vec3 at=center;
        var cast=liveCoat(owner);
        double reach=radius(owner);
        boolean mature=opened>=0 && SpecialMotion.now(owner)-opened>=10;
        int enemies=field.enemies(), threats=field.threats(), samples=field.loot();
        field.release(owner,!absorb && cast.is(Element.PULSE));
        retire(owner);
        if (absorb) bursts.absorb(owner,cast,enemies,threats,samples,manual,mature);
        else reach=bursts.nova(owner,at,reach,cast,enemies);
        visual.terminal(owner,at,reach,absorb,cast);
        CombatFx.sound(owner,at,absorb?SoundEvents.ENDERMAN_TELEPORT:SoundEvents.GENERIC_EXPLODE.value(),.75f,absorb?1.35f:.65f);
    }

    void wave(ServerPlayer owner) { bursts.wave(owner,liveCoat(owner)); }

    void clear(ServerPlayer owner) {
        field.release(owner,false);
        retire(owner);
    }

    private void retire(ServerPlayer owner) {
        visual.stop(owner);
        center = null;
        castCoat = null;
        MorphResources.release(owner, LEASE);
    }
}
