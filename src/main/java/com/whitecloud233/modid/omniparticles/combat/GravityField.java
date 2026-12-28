package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.elements.Element;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** One open gravity core: bounded contacts and one saved velocity per hostile arrow. */
final class GravityField {
    private record Suspended(UUID shooter, Vec3 velocity) {}
    private final Set<UUID> enemies=new HashSet<>(), loot=new HashSet<>(), threats=new HashSet<>();
    private final Map<UUID,Suspended> arrows=new HashMap<>();
    private final Set<Long> samples=new HashSet<>();
    int enemies() { return enemies.size(); }
    int threats() { return threats.size(); }
    int loot() { return loot.size()+samples.size(); }
    void sample(long at) { if (samples.size()<5) samples.add(at); }

    void pull(ServerPlayer p, Vec3 point, double radius, long age, CombatTuning cast) {
        boolean pulse=age>0 && age%12==0;
        float factor=cast.strength();
        int arcs=cast.overdrive()?4:3;
        for (var actor : CombatWorld.enemies(p,point,radius)) {
            if (cast.is(Element.LANTERN) && actor instanceof Mob mob && mob.getTarget()==null) continue;
            if (enemies.size()<8) enemies.add(actor.getUUID());
            if (cast.is(Element.WATER)) {
                actor.clearFire();
                actor.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,cast.duration(60),2),p);
            } else if (cast.is(Element.AMBER) && actor.distanceToSqr(point)<=Math.pow(cast.radius(2.2)*factor,2)) {
                actor.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,20,pulse?7:4),p);
            }
            move(actor,point,age,cast);
            if (pulse) {
                if (cast.is(Element.STEAM)) actor.igniteForSeconds(Math.max(1,Math.round(factor)));
                if (cast.is(Element.STORM) && arcs-->0) {
                    CombatWorld.coated(p,actor,"gravity_arc",factor,point,false,true,cast);
                    OrganShaderFx.beam(p,point,actor.position(),OrganShaderFx.LIGHTNING,1,cast);
                }
                if (!(actor instanceof Player)) CombatWorld.gravityPulse(p,actor,point,cast);
            }
        }
        double reach=cast.is(Element.LANTERN)?radius*(1+.4*factor):radius;
        int left=48;
        for (var actor:p.serverLevel().getEntities(p,new AABB(point,point).inflate(reach),
                a -> a instanceof AbstractArrow || a instanceof ItemEntity || a instanceof ExperienceOrb)) {
            if (left--<=0) break;
            if (actor.distanceToSqr(point)>reach*reach || !CombatWorld.clear(p,point,actor.position())) continue;
            if (actor instanceof AbstractArrow arrow) {
                if (arrow instanceof ThrownTrident || arrow.distanceToSqr(point)>radius*radius
                        || !OrganProjectiles.hostile(p,arrow) || arrow.getOwner()==null) continue;
                if (threats.size()<6) threats.add(arrow.getUUID());
                if (cast.is(Element.PULSE) && (arrows.size()<32 || arrows.containsKey(arrow.getUUID()))) {
                    arrows.putIfAbsent(arrow.getUUID(),new Suspended(arrow.getOwner().getUUID(),arrow.getDeltaMovement()));
                    SpecialMotion.velocity(arrow,Vec3.ZERO);
                    continue;
                }
            } else {
                if (loot.size()<5) loot.add(actor.getUUID());
                if (cast.is(Element.LANTERN)) {
                    if (actor instanceof ItemEntity item) item.playerTouch(p);
                    else SpecialMotion.velocity(actor,p.position().subtract(actor.position()).normalize().scale(1.1));
                    continue;
                }
            }
            move(actor,point,age,cast);
        }
        if (cast.is(Element.LANTERN) && age%(cast.overdrive()?8:10)==0) for (var ally:CombatAllies.near(p,point,radius)) {
            ally.heal(1.5f*factor);
            ally.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,20),p);
        }
    }
    private void move(Entity actor, Vec3 point, long age, CombatTuning cast) {
        Vec3 delta=point.subtract(actor.getBoundingBox().getCenter());
        Vec3 toward=delta.normalize();
        double factor=cast.strength();
        if (cast.is(Element.WATER)) {
            SpecialMotion.velocity(actor,new Vec3(.78*toward.x-.28*toward.z*factor,Math.max(-.28,Math.min(.28,toward.y*.4)),.78*toward.z+.28*toward.x*factor));
        } else if (cast.is(Element.PULSE) && age%16==0) {
            SpecialMotion.velocity(actor,toward.multiply(-.75*factor,0,-.75*factor).add(0,.4,0));
        } else if (!cast.is(Element.PULSE) || age%16<=12) {
            double strength=cast.is(Element.STEAM)?.78+.17*factor:.78;
            SpecialMotion.velocity(actor,toward.scale(Math.min(strength,delta.length())));
        }
    }
    void release(ServerPlayer p, boolean reflect) {
        arrows.forEach((id,held) -> {
            if (p.serverLevel().getEntity(id) instanceof AbstractArrow arrow && arrow.getOwner()!=null
                    && held.shooter.equals(arrow.getOwner().getUUID()) && arrow.isAlive()) {
                SpecialMotion.velocity(arrow,held.velocity);
                if (reflect && OrganProjectiles.hostile(p,arrow)) {
                    OrganProjectiles.stop(p,arrow,true);
                    if (arrow.isAlive()) SpecialMotion.velocity(arrow,held.velocity.scale(-1.8));
                }
            }
        });
        arrows.clear(); enemies.clear(); threats.clear(); loot.clear(); samples.clear();
    }
}
