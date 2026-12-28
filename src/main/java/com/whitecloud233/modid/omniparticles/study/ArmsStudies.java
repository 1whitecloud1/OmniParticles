package com.whitecloud233.modid.omniparticles.study;

import com.whitecloud233.modid.omniparticles.awakening.Awakening;
import com.whitecloud233.modid.omniparticles.combat.CombatHit;
import com.whitecloud233.modid.omniparticles.combat.CombatWorld;
import com.whitecloud233.modid.omniparticles.combat.SpecialSkills;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import com.whitecloud233.modid.omniparticles.growth.Growth;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid="omniparticles")
public final class ArmsStudies {
    private record Follow(String weapon, long until) {}
    private static final Map<ServerPlayer,Follow> FOLLOW = new WeakHashMap<>();
    private static final Map<ServerPlayer,Long> PLATES = new WeakHashMap<>(), BRACED = new WeakHashMap<>();
    private static final List<String> MAIN = List.of("deconstruct","cannon","singularity");
    private static final List<String> PARTS = List.of("wings","halo","claw");
    private ArmsStudies() {}

    static void clear(ServerPlayer p) { PLATES.remove(p); BRACED.remove(p); FOLLOW.remove(p); }
    static void guard(ServerPlayer p) {
        long now = p.level().getGameTime();
        if (!StudyProgress.has(p,"arms",2) || !MorphSessions.current(p).form().equals("shell")
                || PLATES.getOrDefault(p,0L) > now || !Forms.unloadPlate(p)) {
            StudyMessages.tell(p,"guard.requires"); return;
        }
        if (StudyMarkers.practice(p) && PracticeTarget.aimed(p) != null) {
            StudyFacts.combat(p,"guard",PracticeTarget.token(p).toString(),"shell",p.getLookAngle(),true);
            StudyMessages.tell(p,"guard.blocked");
        } else {
            PLATES.put(p,now+120);
            StudyMessages.tell(p,"guard.ready");
        }
    }
    static void follow(ServerPlayer p, String weapon) {
        if (weapon.equals("off")) { FOLLOW.remove(p); return; }
        if (!StudyProgress.has(p,"arms",4) || !PARTS.contains(weapon) || !SpecialSkills.worn(p,weapon)) {
            StudyMessages.tell(p,"assist.requires"); return;
        }
        FOLLOW.put(p,new Follow(weapon,p.level().getGameTime()+120));
        StudyMessages.tell(p,"assist.ready");
    }
    public static void blocked(ServerPlayer p, Vec3 direction) {
        StudyFacts.combat(p,"guard","","shell",direction.normalize(),false);
    }
    public static void broken(ServerPlayer p, LivingEntity target) {
        if (!StudyProgress.active(p)) return;
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).toString();
        if (List.of("minecraft:wither","minecraft:warden","minecraft:elder_guardian","minecraft:ender_dragon").contains(id)) {
            Growth.unlock(p,"boss|"+id);
        }
        StudyFacts.combat(p,"break",target.getUUID().toString(),"",target.position().subtract(p.position()).normalize(),false);
    }
    @SubscribeEvent(priority=EventPriority.LOW)
    public static void intercept(LivingHurtEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getAmount() <= 0 || !PLATES.containsKey(p)) return;
        var source = e.getSource();
        if (!(source.getEntity() instanceof LivingEntity attacker) || !CombatWorld.canHit(p,attacker,false)
                || !(source.is(DamageTypeTags.IS_PROJECTILE) || source.is(DamageTypeTags.IS_EXPLOSION)
                || source.is(DamageTypes.MOB_ATTACK) || source.is(DamageTypes.PLAYER_ATTACK))) return;
        long now = p.level().getGameTime();
        if (PLATES.remove(p) <= now) return;
        blocked(p,attacker.position().subtract(p.position()));
        BRACED.put(p,now);
        if (e.getAmount() <= 4) e.setCanceled(true); else e.setAmount(e.getAmount()-4);
        StudyMessages.tell(p,"guard.blocked");
    }
    @SubscribeEvent public static void knockback(LivingKnockBackEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && BRACED.getOrDefault(p,-1L) == p.level().getGameTime()) e.setCanceled(true);
    }
    @SubscribeEvent public static void confirmed(CombatHit event) {
        var p = event.getAttacker();
        if (!StudyProgress.active(p) || Awakening.active(p)) return;
        String weapon = event.getSkill().split("_",2)[0];
        if (!MAIN.contains(weapon) && !PARTS.contains(weapon)) return;
        LivingEntity target = event.getTarget();
        hit(p,weapon,target.getUUID(),target.getEyePosition(),target);
    }
    public static boolean practice(ServerPlayer p, String weapon, double reach) {
        Vec3 point = PracticeTarget.aimed(p);
        if (point == null || p.getEyePosition().distanceToSqr(point) > reach * reach) return false;
        hit(p,weapon,PracticeTarget.token(p),point,null);
        return true;
    }
    private static void hit(ServerPlayer p, String weapon, UUID actor, Vec3 point, LivingEntity target) {
        Vec3 dir = point.subtract(p.getEyePosition()).normalize();
        String id = actor.toString();
        boolean practice = target == null;
        if (MAIN.contains(weapon) && MorphSessions.current(p).form().equals("human"))
            StudyFacts.combat(p,"main_hit",id,weapon,dir,practice);
        StudyFacts.combat(p,"weapon",id,weapon,dir,practice);
        StudyFacts.combat(p,"retaliate",id,weapon,dir,practice);
        if (weapon.equals("claw") || weapon.equals("cannon")) StudyFacts.combat(p,"counter",id,weapon,dir,practice);
        var sample = StudySamples.pending(p,"arms");
        if (weapon.equals("claw") && sample != null && sample.actor().equals(actor) && sample.training() == practice
                && StudySamples.use(p,"arms",s -> practice || apply(p,target,s.amount()))) {
            FOLLOW.remove(p); return;
        }
        Follow follow = FOLLOW.get(p);
        if (!practice && follow != null && follow.until > p.level().getGameTime() && !weapon.equals(follow.weapon)
                && assist(p,target,follow.weapon)) FOLLOW.remove(p);
    }
    private static boolean apply(ServerPlayer p, LivingEntity target, int amount) {
        if (amount == 3) return assist(p,target,SpecialSkills.worn(p,"wings")?"wings":"halo");
        if (!(target instanceof Mob mob) || target.getMaxHealth() >= 50 || !CombatWorld.canHit(p,target,true)) return false;
        mob.getNavigation().stop();
        mob.setTarget(null);
        return mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,12,8),p);
    }
    private static boolean assist(ServerPlayer p, LivingEntity actor, String weapon) {
        int range = weapon.equals("claw") ? 5 : 16;
        return SpecialSkills.worn(p,weapon) && p.distanceToSqr(actor) <= range*range
                && CombatWorld.clear(p,p.getEyePosition(),CombatWorld.center(actor))
                && CombatWorld.segment(p,actor,"study_"+weapon,2,actor.position(),true);
    }
}
