package com.whitecloud233.modid.omniparticles.forms;

import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.form.MorphState;
import com.whitecloud233.modid.omniparticles.growth.Growth;
import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import com.whitecloud233.modid.omniparticles.variants.VariantHooks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.phys.Vec3;

/** Owns temporary per-player body controllers and dispatches actions to the active form. */
final class FormMotion {
    private static final Map<ServerPlayer, Session> RUNNING = new HashMap<>();

    private FormMotion() {}

    static final class Session {
        final MovementIntent movement = new MovementIntent();
        final SolidMotion solid = new SolidMotion();
        final SurfaceMotion surface = new SurfaceMotion();
        final SwarmMotion swarm = new SwarmMotion();
        final PuddleMotion water = new PuddleMotion();
        final SqueezeMotion squeeze = new SqueezeMotion();
        final FormHandoffs handoffs = new FormHandoffs();
        final BallParry ballParry = new BallParry();
        final long[] pressed = {-1, -1};
        final EnumMap<BaseForm, long[]> cooldowns = new EnumMap<>(BaseForm.class);
        long shorelineSince = -1, dryShoreSince=-1;
        boolean shoreWasWet;
        int previousBits;
        final Map<UUID,Long> dodges=new HashMap<>();

        void cancel() { pressed[0] = pressed[1] = -1L; }
    }

    private static Session row(ServerPlayer player) {
        return RUNNING.computeIfAbsent(player, p -> new Session());
    }

    static void motion(ServerPlayer player, String value) {
        if (BaseForm.byId(MorphSessions.current(player).form()) != null) {
            row(player).movement.accept(value, player.level().getGameTime());
        }
    }

    static int plates(ServerPlayer p) {
        Session s = RUNNING.get(p);
        return s != null && "shell".equals(MorphSessions.current(p).form()) ? s.solid.plates() : 0;
    }

    static boolean unloadPlate(ServerPlayer p) {
        return plates(p) > 0 && RUNNING.get(p).solid.unloadPlate(p);
    }

    static boolean studyGrip(ServerPlayer p) {
        MorphState state = MorphSessions.current(p);
        return state.form().equals("paper") && !state.style().equals("wall")
                && row(p).surface.action(p, BaseForm.PAPER, true, 0);
    }

    static boolean studyRoll(ServerPlayer p, Vec3 tangent) {
        return MorphSessions.current(p).form().equals("ball") && row(p).solid.studyRoll(p, tangent);
    }

    static boolean transiting(ServerPlayer player) {
        Session s = RUNNING.get(player);
        return s != null && s.squeeze.active();
    }

    static void input(ServerPlayer player, BaseForm form, boolean primary, OmniIntents.Phase edge) {
        Session row = RUNNING.get(player);
        if (edge == OmniIntents.Phase.CANCEL) {
            if (row != null) row.pressed[primary ? 0 : 1] = -1;
            return;
        }
        if (BaseForm.byId(MorphSessions.current(player).form()) != form || player.isPassenger() || transiting(player)
                || !Growth.usable(player, MorphSessions.current(player))) return;
        row = row(player);
        int index = primary ? 0 : 1;
        long now = player.level().getGameTime();
        long[] cooldowns = row.cooldowns.computeIfAbsent(form, ignored -> new long[2]);
        switch (edge) {
            case PRESS -> {
                if (now >= cooldowns[index]) row.pressed[index] = now;
            }
            case RELEASE, TAP -> {
                long since = edge == OmniIntents.Phase.TAP ? now : row.pressed[index];
                row.pressed[index] = -1;
                if (since < 0 || now < cooldowns[index]) return;
                int held = (int)Math.min(30L, now - since);
                if (act(player, row, form, primary, held)) {
                    // Only a successful cast spends a cooldown.
                    cooldowns[index] = now + cooldown(form, primary);
                }
            }
            default -> {}
        }
    }

    static void posture(ServerPlayer player, BaseForm form) {
        if (!Growth.usable(player, MorphSessions.current(player))) return;
        if (form == BaseForm.CUBE) row(player).solid.brace(player);
        if (form == BaseForm.PUDDLE) row(player).water.spread(player);
    }

    private static boolean act(ServerPlayer p, Session row, BaseForm form, boolean primary, int held) {
        return switch (form) {
            case CUBE, BALL, SHELL -> row.solid.action(p, form, primary, held);
            case RIBBON, PAPER, SAND -> row.surface.action(p, form, primary, held);
            case SWARM -> row.swarm.action(p, primary, held);
            case PUDDLE -> primary ? row.water.primary(p) : row.water.spread(p);
            default -> false;
        };
    }

    private static int cooldown(BaseForm form, boolean primary) {
        // Convert the source 30-Hz script cooldowns upward to server ticks, never downward.
        int source = switch (form) {
            case SWARM -> primary ? 15 : 30;
            case RIBBON -> primary ? 54 : 60;
            case SHELL -> primary ? 90 : 45;
            case SAND -> primary ? 45 : 8;
            case PUDDLE -> primary ? 18 : 8;
            case BALL, CUBE -> primary ? 24 : 8;
            default -> 8;
        };
        return (2 * source + 2) / 3;
    }

    static void tick(ServerPlayer p) {
        MorphState active = MorphSessions.current(p);
        BaseForm form = BaseForm.byId(active.form());
        if (!p.isAlive() || p.isSpectator() || !Growth.usable(p, active)) {
            if (RUNNING.containsKey(p)) reset(p);
            return;
        }
        long now = p.level().getGameTime();
        Session existing = !active.nativeBody()?row(p):RUNNING.get(p);
        if (existing != null) {
            existing.handoffs.tick(p,active);
            existing.surface.tickDetached(p, existing.solid, now);
            existing.water.tickDetached(p, now);
        }
        if (form == null && !Forms.BOAT.equals(active.form())) return;
        Session s = row(p);
        if (Forms.BOAT.equals(active.form())) {
            boolean ready=com.whitecloud233.modid.omniparticles.settings.AutoPreferences.enabled(p,"shore") && com.whitecloud233.modid.omniparticles.mimic.AutoEcology.shoreReady(p);
            if (ready) FormBoats.dry(p,now); else FormBoats.clearDry(p);
            FormBoats.tick(p, now);
            return;
        }
        if (p.isPassenger() || p.getAbilities().flying || p.isFallFlying()
                || p.isSleeping() || p.isChangingDimension()) {
            s.cancel();
            s.squeeze.cancel(p, now);
            return;
        }
        s.handoffs.act(p,form,s.solid,s.surface,s.swarm);
        boolean exterior = Forms.externalMotion(p);
        int bits = s.movement.bits(now);
        int previous = s.previousBits;
        s.previousBits = bits;
        Vec3 direction = MovementIntent.horizontal(bits, p.getYRot());
        if ((form == BaseForm.HUMAN || form == BaseForm.SWARM) && s.squeeze.tick(p, exterior ? Vec3.ZERO : direction, bits)) return;
        switch (form) {
            case HUMAN -> {
                boolean ready=com.whitecloud233.modid.omniparticles.settings.AutoPreferences.enabled(p,"shore")
                        && com.whitecloud233.modid.omniparticles.mimic.AutoEcology.shoreReady(p)
                        && active.scale()==1f && FormDimensions.effectiveScale(p,active)<=1.0001f;
                boolean wet=FormBoats.atSurface(p);
                if(ready&&!s.shoreWasWet&&wet){
                    if(s.shorelineSince<0)s.shorelineSince=now;
                    if(now-s.shorelineSince>=4&&FormTransitions.select(p,Forms.BOAT))s.shoreWasWet=true;
                }else s.shorelineSince=-1;
                if(ready&&s.shoreWasWet&&!wet&&p.onGround()&&!p.isInWater()){
                    if(s.dryShoreSince<0)s.dryShoreSince=now;
                    if(now-s.dryShoreSince>=4)s.shoreWasWet=false;
                }else s.dryShoreSince=-1;
            }
            case CUBE, BALL, SHELL -> s.solid.tick(p, form, active, direction, bits, now, exterior);
            case RIBBON, PAPER, SAND -> s.surface.tick(p, form, active, direction, bits, now, exterior);
            case SWARM -> {
                s.swarm.tick(p, direction, bits, previous, now, exterior, s.pressed[1]>=0);
                if (s.pressed[1] >= 0 && now - s.pressed[1] >= 4)
                    s.swarm.vortex(p,false,(int)Math.min(30,now-s.pressed[1]));
            }
            case PUDDLE -> s.water.tick(p, direction, now, exterior);
        }
    }

    static void projectile(ProjectileImpactEvent event) {
        if (event.isCanceled() || !(event.getProjectile().level() instanceof net.minecraft.server.level.ServerLevel level)) return;
        if (event.getRayTraceResult() instanceof EntityHitResult contact && contact.getEntity() instanceof ServerPlayer victim) {
            Session session = RUNNING.get(victim);
            boolean reflected = session != null && BaseForm.BALL.id().equals(MorphSessions.current(victim).form())
                    && session.ballParry.reflect(victim, event.getProjectile());
            if (reflected || slip(victim,event.getProjectile())) {
                event.setCanceled(true);
                return;
            }
        }
        if (event.getProjectile() instanceof net.minecraft.world.entity.projectile.ThrownPotion potion) {
            PuddleSurface.Kind type = null;
            var contents = potion.getItem().getOrDefault(net.minecraft.core.component.DataComponents.POTION_CONTENTS,
                    net.minecraft.world.item.alchemy.PotionContents.EMPTY);
            var effects = contents.getAllEffects();
            boolean water = contents.is(net.minecraft.world.item.alchemy.Potions.WATER);
            if(water)for(var row:RUNNING.entrySet()){
                if(row.getKey().level()==level&&row.getKey().position().distanceToSqr(event.getRayTraceResult().getLocation())<=16)
                    row.getValue().swarm.soak(level.getGameTime()+28);
            }
            for (var instance : effects) {
                var potionType=instance.getEffect();
                if (potionType == net.minecraft.world.effect.MobEffects.HEAL) type=PuddleSurface.Kind.HEAL;
                else if (potionType == net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE) type=PuddleSurface.Kind.FIRE;
                else if (potionType == net.minecraft.world.effect.MobEffects.DAMAGE_BOOST) type=PuddleSurface.Kind.STRENGTH;
                if (type != null) break;
            }
            var thrower=potion.getOwner();
            if (type != null && thrower instanceof net.minecraft.world.entity.LivingEntity living) {
                for (var row : RUNNING.entrySet()) {
                    if (row.getKey().level() == level && FormPhysics.friend(row.getKey(),living)) {
                        row.getValue().water.react(row.getKey(),event.getRayTraceResult().getLocation(),type);
                    }
                }
            }
        }
    }

    private static boolean slip(ServerPlayer p,net.minecraft.world.entity.projectile.Projectile projectile) {
        if (!(projectile instanceof AbstractArrow || projectile instanceof Snowball)) return false;
        MorphState state=MorphSessions.current(p);
        boolean swarm=state.form().equals("swarm"), paper=state.form().equals("paper")&&state.style().equals("edge");
        if(!swarm&&!paper)return false;
        Session s=row(p);
        long now=p.level().getGameTime();
        s.dodges.values().removeIf(deadline->deadline<=now);
        if(s.dodges.containsKey(projectile.getUUID()))return true;
        LivingEntity attacker=projectile.getOwner() instanceof LivingEntity actor?actor:null;
        Vec3 speed=projectile.getDeltaMovement();
        Vec3 direction=FormPhysics.flat(speed);
        boolean miss=swarm?!s.swarm.wet()&&!p.isInWaterRainOrBubble()&&p.getRandom().nextFloat()<(state.scale()<1?.82f:.60f)
                :direction.lengthSqr()>0&&Math.abs(direction.dot(FormPhysics.flat(p.getLookAngle())))>.8;
        if(!miss)return false;
        if(s.dodges.size()>=64)s.dodges.clear();
        s.dodges.put(projectile.getUUID(),now+10);
        if(attacker!=null&&FormPhysics.validTarget(p,attacker,false)) {
            if(paper)VariantHooks.emit(p,"dodge",p.position(),speed,attacker,0);
            Forms.formCredit(p,swarm?15:55,true);
        }
        if(swarm)FormShaderCues.swarmPart(p);
        else FormShaderCues.parry(p,speed,false);
        return true;
    }

    static void changed(MorphSessions.Change change) {
        ServerPlayer player = change.player();
        Session s = RUNNING.get(player);
        if (s == null) return;
        boolean formChanged = !change.before().form().equals(change.after().form());
        s.handoffs.change(change);
        if (formChanged || change.before().scale() != change.after().scale()) s.cancel();
        if (!formChanged) return;
        if (change.before().form().equals("shell") && change.after().form().equals("human")
                && com.whitecloud233.modid.omniparticles.growth.Growth.known(player, "shell")
                && s.solid.plates() >= (FormDimensions.effectiveScale(player, change.before()) > 1f ? 5 : 3)) {
            com.whitecloud233.modid.omniparticles.study.StudyFacts.record(player, "armored");
        }

        // Independent detached snapshots must be implemented explicitly,
        // never by keeping a former body controller running invisibly.
        boolean bracedHandoff = BaseForm.CUBE.id().equals(change.before().form())
                && "braced".equals(change.before().style()) && BaseForm.BALL.id().equals(change.after().form())
                && s.solid.groundedBrace(player);
        s.ballParry.enter(player, bracedHandoff);
        s.movement.clear();
        if(change.before().form().equals("ball")) FormShaderCues.rollStop(player);
        s.solid.leave();
        s.surface.leave(player,!change.after().nativeBody());
        s.swarm.leave(player);
        s.water.leave(player, !change.after().nativeBody());
        s.squeeze.clear();
        s.shorelineSince = -1;
        s.previousBits = 0;
        s.dodges.clear();
        s.dryShoreSince=-1;
        s.shoreWasWet=Forms.BOAT.equals(change.after().form())||Forms.BOAT.equals(change.before().form())&&"human".equals(change.after().form());
        if (change.after().nativeBody()) reset(player);
    }

    static void reset(ServerPlayer player) {
        Session s = RUNNING.remove(player);
        if (s != null) {
            s.surface.reset(player);
            s.swarm.leave(player);
            s.water.leave(player,false);
        }
    }

    static float guard(ServerPlayer player, DamageSource source, float damage) {
        if (BaseForm.byId(MorphSessions.current(player).form()) != BaseForm.SHELL) return 0;
        Session s = RUNNING.get(player);
        return s == null ? 0 : s.solid.absorb(player, source, damage);
    }

    static boolean friendlyPuddleAt(ServerPlayer p,Vec3 point) {
        var level=p.serverLevel();
        return RUNNING.entrySet().stream().anyMatch(e->e.getKey().level()==level &&
                FormPhysics.friend(e.getKey(),p) && e.getValue().water.containsWater(point,level.getGameTime()));
    }

    static boolean virtualPuddleAt(net.minecraft.server.level.ServerLevel level,Vec3 point) {
        for(var entry:RUNNING.entrySet()) {
            ServerPlayer owner=entry.getKey();
            if(owner.serverLevel()==level && owner.isAlive() && !owner.isRemoved() &&
                    entry.getValue().water.containsWater(point,level.getGameTime())) return true;
        }
        return false;
    }

    static void landed(ServerPlayer p,float distance) {
        Session s=RUNNING.get(p);
        if(s!=null&&p.isAlive())s.handoffs.land(p,distance);
    }

    static float fallFactor(ServerPlayer player) {
        MorphState state = MorphSessions.current(player);
        if (BaseForm.SAND.id().equals(state.form())) {
            Session sand = row(player);
            sand.surface.landed(player);
            return 0f;
        }
        if (BaseForm.PAPER.id().equals(state.form()) && "glide".equals(state.style())) return .20f;
        if (BaseForm.PUDDLE.id().equals(state.form())) return 0f;
        for (var item : RUNNING.entrySet()) {
            ServerPlayer source = item.getKey();
            if (source.level() != player.level() || source == player || !FormPhysics.friend(source, player)) continue;
            if (item.getValue().surface.cushioned(source, player) || item.getValue().water.cushioned(player)) return 0f;
        }
        return 1f;
    }

    static void stop() {
        for (ServerPlayer player : RUNNING.keySet().stream().toList()) reset(player);
    }
}
