package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.elements.Element;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Flight rules use the cast snapshot, not the element worn when the projectile arrives. */
final class CannonBallistics {
    private CannonBallistics() {}
    static double range(CombatTuning cast) {
        if (cast.is(Element.STORM)) return 24+(cast.overdrive()?18:12)*cast.strength();
        if (cast.is(Element.STEAM)) return 24+(cast.overdrive()?8:4)*cast.strength();
        return 24;
    }
    static double speed(CombatTuning cast) {
        if (cast.is(Element.STEAM)) return 1.3;
        return 1.45+(cast.is(Element.STORM)?1.35*cast.strength():0);
    }
    static int pierce(CombatTuning cast, boolean meteor, boolean metal) {
        if (meteor) return 0;
        if (cast.is(Element.STORM)) return Math.max(1,Math.round((cast.overdrive()?5:metal?4:2)*cast.strength()));
        return metal ? Integer.MAX_VALUE : 0;
    }
    static int bounces(CombatTuning cast, boolean slime, boolean meteor) {
        int base=slime && !meteor ? 2 : 0;
        if (cast.is(Element.PULSE)) base+=Math.round((cast.overdrive()?3:2)*cast.strength());
        return Math.min(4,base);
    }
    static double radius(CombatTuning cast, boolean meteor, double base, double spread) {
        if (cast.is(Element.STORM) && !meteor) return 0;
        if (cast.is(Element.WATER)) return cast.radius(cast.overdrive()?8:6)*cast.strength();
        if (cast.is(Element.STEAM)) base=Math.max(2.5,base)*(1+(cast.overdrive()?.45:.30)*cast.strength())+(meteor?1.5*cast.strength():0);
        return cast.radius(base)*spread;
    }
    static List<LivingEntity> contacts(ServerPlayer owner, Vec3 center, Vec3 direction, double radius, CombatTuning cast) {
        if (!cast.is(Element.WATER)) return CombatWorld.enemies(owner,center,radius);
        Vec3 aim=SpecialMotion.flat(direction);
        double side=cast.radius(1.75)*cast.strength();
        return CombatWorld.enemies(owner,center,radius+side).stream().filter(a -> {
            Vec3 delta=CombatWorld.center(a).subtract(center);
            double span=delta.dot(aim);
            return span>=0 && span<=radius && Math.abs(delta.x*aim.z-delta.z*aim.x)<=side && Math.abs(delta.y)<=side;
        }).toList();
    }
    static void contact(ServerPlayer owner, LivingEntity target, Vec3 at, Vec3 aim, CombatTuning cast,
                        boolean powered, boolean meteor) {
        if (cast.is(Element.STEAM)) {
            target.setSecondsOnFire(Math.max(1,Math.round(2*cast.strength())));
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,cast.duration(60),2));
            if (powered) CombatWorld.coated(owner,target,"thermal_shock",2*cast.strength(),at,false,true,cast);
        } else if (cast.is(Element.STORM) && powered) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,cast.duration(15),6));
        } else if (cast.is(Element.WATER)) {
            target.clearFire();
            SpecialMotion.velocity(target,SpecialMotion.flat(aim).scale(.95*cast.strength()));
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,cast.duration(60),powered?3:2));
        } else if (cast.is(Element.AMBER) && (powered || meteor)) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,cast.duration(meteor?60:45),8));
        }
    }
    static void field(ServerPlayer p, Vec3 origin, CombatTuning cast, boolean powered, boolean meteor) {
        if (cast.is(Element.LANTERN)) {
            for (var ally:CombatAllies.near(p,origin,cast.radius(cast.overdrive()?6.5:5)*cast.strength())) ally.heal(3*cast.strength());
        } else if (cast.is(Element.STORM)) {
            int left=cast.overdrive()?4:3;
            for (var enemy:CombatWorld.enemies(p,origin,5*cast.strength())) {
                if (!CombatWorld.coated(p,enemy,"cannon_arc",2*cast.strength(),origin,false,true,cast)) continue;
                enemy.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,cast.duration(powered?15:6),6));
                OrganShaderFx.beam(p,origin,enemy.position(),OrganShaderFx.LIGHTNING,1,cast);
                if (--left<=0) break;
            }
        } else if (cast.is(Element.AMBER) && meteor) {
            for (var enemy:CombatWorld.enemies(p,origin,cast.radius(cast.overdrive()?7.5:6)*cast.strength()))
                CombatWorld.coated(p,enemy,"cannon_crystal",4*cast.strength(),origin,false,true,cast);
        }
    }
    static int credit(boolean meteor, int mass, int enemies, int paid) {
        if (enemies<=0) return 0;
        if (meteor) return paid>0 ? 0 : Math.min(200,25*mass+20*enemies);
        return Math.max(0,Math.min(80-paid,15*enemies+(paid==0?20:0)));
    }
}
