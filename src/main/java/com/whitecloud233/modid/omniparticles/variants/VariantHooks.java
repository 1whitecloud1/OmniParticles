package com.whitecloud233.modid.omniparticles.variants;

import com.whitecloud233.modid.omniparticles.combat.CombatHit;
import com.whitecloud233.modid.omniparticles.combat.CombatRelations;
import com.whitecloud233.modid.omniparticles.elements.Element;
import com.whitecloud233.modid.omniparticles.elements.SurfaceAlchemy;
import com.whitecloud233.modid.omniparticles.elements.ElementLoadout;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;

/** Server facts, never client-supplied event names. Only the exact six recipes may
 * specialize a form. A free mixture retains its generic affinity and no variant. */
@net.neoforged.fml.common.EventBusSubscriber(modid = "omniparticles")
public final class VariantHooks {
    private static final java.util.Set<String> SURFACE_CONTACTS = java.util.Set.of("fan","impact","bounce","lunge","release",
            "vortex_release","spray","unbrace","surf_cell","surf_end","dash","rolling");
    private static final Map<ServerPlayer,VariantRule> ACTIVE = new HashMap<>();
    private record ThreadCoat(RibbonRules rule,long until) {}
    private static final Map<ServerPlayer,ThreadCoat> SILK = new HashMap<>();

    private static RibbonRules silk(ServerPlayer p) {
        var saved = SILK.get(p);
        if (saved == null) return null;
        if (saved.until < p.level().getGameTime() || p.isRemoved() || !p.isAlive() || p.isSpectator()
                || saved.rule.world != p.level() || MorphSessions.current(p).nativeBody()) {
            SILK.remove(p);
            return null;
        }
        return saved.rule;
    }
    private VariantHooks() {}

    private static VariantRule resolve(ServerPlayer p) {
        String form = MorphSessions.current(p).form();
        Element coat = p.isAlive() && !p.isSpectator() && !p.isRemoved() && !form.equals("native")
                && ElementLoadout.strength(p) == 1f ? ElementLoadout.equipped(p).orElse(null) : null;
        VariantRule old = ACTIVE.get(p);
        if (old != null && old.coat == coat && old.form.equals(form) && old.world == p.level()) return old;
        if (old != null) {
            boolean sameWorld = old.world == p.level();
            if (!sameWorld || form.equals("native")) VariantObjects.close(p);
            else VariantObjects.change(p, !old.form.equals(form));
        }
        release(p);
        if (coat == null) return null;
        VariantRule rules = switch (form) {
            case "human" -> new HumanRules(p,coat);
            case "cube" -> new CubeRules(p,coat);
            case "ball" -> new BallRules(p,coat);
            case "swarm" -> new SwarmRules(p,coat);
            case "puddle" -> new PuddleRules(p,coat);
            case "ribbon" -> new RibbonRules(p,coat);
            case "paper" -> new PaperRules(p,coat);
            case "sand" -> new SandRules(p,coat);
            case "shell" -> new ShellRules(p,coat);
            default -> null;
        };
        if (rules != null) ACTIVE.put(p,rules);
        return rules;
    }

    private static void release(ServerPlayer p) {
        VariantRule old = ACTIVE.remove(p);
        if (old != null) old.close();
    }

    /** Numeric events receive the original quantity, returning its replacement.
     * Positional events use a start point and a direction (segment delta for snares). */
    public static double emit(ServerPlayer p, String event, Vec3 at, Vec3 dir, LivingEntity target, double value) {
        // The completed wire outlives a form switch. Snapshot only the
        // coating, not the movement controller, lunge, target marks or charge.
        if (event.equals("snare_clear")) { SILK.remove(p); return value; }
        VariantRule row;
        if (event.equals("snare_cast")) {
            SILK.remove(p);
            if (!(resolve(p) instanceof RibbonRules ribbon)) return value;
            var snapshot = new RibbonRules(p,ribbon.coat);
            SILK.put(p,new ThreadCoat(snapshot,ribbon.now()+120));
            row = snapshot;
        } else if (event.startsWith("snare_")) row = silk(p);
        else row = resolve(p);
        if (row == null || at == null || target != null && target.level() != p.level()) return value;
        // Target callbacks are emitted once per paid hit. Ground contacts and
        // completed sprays arrive once per cast, never per selected body.
        if (SURFACE_CONTACTS.contains(event) && (target == null || event.equals("impact") || event.equals("lunge")))
            SurfaceAlchemy.interact(p,event,at);
        return row.apply(event,at,dir == null ? p.getLookAngle() : dir,target,value);
    }

    public static void emit(ServerPlayer p, String event) { emit(p,event,p.position(),null,null,0); }
    public static void emit(ServerPlayer p, String event, LivingEntity target) {
        emit(p,event,p.position(),null,target,0);
    }
    public static void emit(ServerPlayer p, String event, Vec3 at, Vec3 dir) { emit(p,event,at,dir,null,0); }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        silk(p);
        VariantRule row = resolve(p);
        VariantObjects.tick(p);
        if (row == null || p.isSleeping() || p.isPassenger() || p.isChangingDimension()) return;
        if (!row.grounded && p.onGround()) row.apply("landed",p.position(),p.getLookAngle(),null,row.peak-p.getY());
        row.grounded = p.onGround();
        row.peak = p.onGround() ? p.getY() : Math.max(row.peak,p.getY());
        row.apply("tick",p.position(),p.getLookAngle(),null,0);
    }

    @SubscribeEvent
    public static void contact(CombatHit hit) {
        String event = switch (hit.getSkill()) {
            case "form/ball_impact" -> "impact";
            case "form/swarm_stinger" -> "sting";
            case "form/swarm_worker" -> "worker_burst";
            case "form/swarm_vortex" -> "vortex_release";
            case "form/swarm_wrap" -> "wrap_tick";
            case "form/ribbon_lunge" -> "lunge";
            default -> null;
        };
        if (event != null) emit(hit.getAttacker(),event,hit.getPosition(),null,hit.getTarget(),hit.getActualDamage());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void aimed(AttackEntityEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(e.getTarget() instanceof LivingEntity victim)) return;
        VariantRule row = resolve(p);
        if (row instanceof HumanRules && row.direct(victim)) {
            row.meleeId = victim.getId();
            row.meleeUntil = row.now();
        }
    }

    private static boolean melee(VariantRule row, LivingEntity victim) {
        return matchingMelee(row,victim) && row.direct(victim);
    }

    private static boolean matchingMelee(VariantRule row, LivingEntity victim) {
        return row instanceof HumanRules && row.meleeUntil == row.now() && row.meleeId == victim.getId();
    }

    @SubscribeEvent
    public static void damage(LivingIncomingDamageEvent e) {
        LivingEntity victim = e.getEntity();
        if (victim.level().isClientSide || e.getAmount() <= 0 || e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        LivingEntity source = e.getSource().getEntity() instanceof LivingEntity actor ? actor : null;
        double amount = e.getAmount();
        if (victim instanceof ServerPlayer p) {
            String cause = e.getSource().is(DamageTypeTags.IS_EXPLOSION) ? "blast"
                    : e.getSource().is(DamageTypeTags.IS_PROJECTILE) ? "projectile"
                    : e.getSource().is(DamageTypeTags.IS_FALL) ? "fall" : "damaged";
            amount = emit(p,cause,p.position(),null,source,amount);
        }
        if (e.getSource().is(DamageTypes.PLAYER_ATTACK) && source instanceof ServerPlayer attacker) {
            VariantRule row = resolve(attacker);
            if (melee(row,victim)) amount = row.apply("strike_damage",victim.position(),attacker.getLookAngle(),victim,amount);
        }
        boolean canEcho = source != null && (e.getSource().is(DamageTypes.PLAYER_ATTACK)
                || e.getSource().is(DamageTypeTags.IS_PROJECTILE) || e.getSource().is(DamageTypes.MOB_ATTACK));
        for (var row : List.copyOf(ACTIVE.values())) {
            if (row.world != victim.level() || row != resolve(row.p)) continue;
            if (row.coat == Element.LANTERN && row instanceof RibbonRules && row.friend(victim)) {
                double protectedAmount = row.apply("ally_damage",victim.position(),Vec3.ZERO,victim,amount);
                if (protectedAmount < amount) { amount = protectedAmount; break; }
            } else if (canEcho && row.coat == Element.AMBER && row.friend(source) && row.direct(victim)) {
                amount = row.apply("mark_damage",victim.position(),Vec3.ZERO,victim,amount);
            }
        }
        for (var owner : List.copyOf(SILK.keySet())) {
            var wire = silk(owner);
            if (wire == null || wire.world != victim.level()) continue;
            if (wire.coat == Element.LANTERN && wire.friend(victim)) {
                double shield = wire.apply("ally_damage",victim.position(),Vec3.ZERO,victim,amount);
                if (shield < amount) { amount = shield; break; }
            } else if (canEcho && wire.coat == Element.AMBER && wire.friend(source) && wire.enemy(victim)) {
                wire.apply("mark_damage",victim.position(),Vec3.ZERO,victim,amount);
            }
        }
        e.setAmount((float)Math.max(0,amount));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void paid(LivingDamageEvent.Post e) {
        LivingEntity victim = e.getEntity();
        if (victim.level().isClientSide || e.getNewDamage() <= 0) return;
        LivingEntity source = e.getSource().getEntity() instanceof LivingEntity actor ? actor : null;
        if (victim instanceof ServerPlayer p && source != null && source != p)
            emit(p,"hurt",p.position(),null,source,e.getNewDamage());
        if (source == null || !(e.getSource().is(DamageTypes.PLAYER_ATTACK)
                || e.getSource().is(DamageTypeTags.IS_PROJECTILE) || e.getSource().is(DamageTypes.MOB_ATTACK))) return;
        for (var row : List.copyOf(ACTIVE.values())) {
            if (row.world == victim.level() && row.coat == Element.AMBER && row == resolve(row.p)
                    && row.friend(source) && CombatRelations.eligiblePaidHit(row.p,victim))
                row.apply("confirmed",victim.position(),Vec3.ZERO,victim,e.getNewDamage());
        }
        if (source instanceof ServerPlayer p && e.getSource().is(DamageTypes.PLAYER_ATTACK)) {
            VariantRule row = resolve(p);
            if (matchingMelee(row,victim) && CombatRelations.eligiblePaidHit(p,victim)) {
                row.meleeUntil = -1;
                row.apply("strike",victim.position(),p.getLookAngle(),victim,e.getNewDamage());
            }
        }
    }

    @SubscribeEvent
    public static void jumped(LivingEvent.LivingJumpEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) emit(p,"jump");
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void fall(LivingFallEvent e) {
        if (e.getEntity().level().isClientSide()) return;
        LivingEntity actor = e.getEntity();
        for (var row : List.copyOf(ACTIVE.values())) {
            if (row.world == actor.level() && row == resolve(row.p) && row.friend(actor) && !row.ready(actor,"cushioned")) {
                e.setDamageMultiplier(0);
                return;
            }
        }
    }

    @SubscribeEvent
    public static void shot(EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide || e.loadedFromDisk() || !(e.getEntity() instanceof Projectile shot)
                || !(shot.getOwner() instanceof LivingEntity source)) return;
        for (var row : List.copyOf(ACTIVE.values())) {
            if (row.world == source.level() && row == resolve(row.p) && row.enemy(source) && row.silenced(source,"shot")) {
                e.setCanceled(true);
                return;
            }
        }
    }

    @SubscribeEvent
    public static void teleport(EntityTeleportEvent e) {
        if (!(e.getEntity() instanceof LivingEntity a) || a.level().isClientSide || a instanceof ServerPlayer) return;
        for (var row : List.copyOf(ACTIVE.values())) {
            if (row.world == a.level() && row == resolve(row.p) && row.enemy(a) && row.silenced(a,"teleport")) {
                e.setCanceled(true);
                return;
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void edge(ProjectileImpactEvent e) {
        if (!(e.getRayTraceResult() instanceof EntityHitResult h) || !(h.getEntity() instanceof ServerPlayer p)
                || !(e.getProjectile().getOwner() instanceof LivingEntity attacker)) return;
        if (resolve(p) instanceof PaperRules paper && paper.style().equals("edge") && paper.enemy(attacker)) {
            if (paper.dodge(e.getProjectile(),attacker)) e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void mining(PlayerEvent.BreakSpeed e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isUnderWater()
                || !(resolve(p) instanceof ShellRules row) || row.coat != Element.WATER) return;
        var aqua = p.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolder(Enchantments.AQUA_AFFINITY);
        if (aqua.map(key -> EnchantmentHelper.getEnchantmentLevel(key,p)).orElse(0)==0)
            e.setNewSpeed(e.getNewSpeed()*5f);
    }

    @SubscribeEvent
    public static void died(LivingDeathEvent e) { if (e.getEntity() instanceof ServerPlayer p) { release(p); SILK.remove(p); VariantObjects.close(p); } }
    @SubscribeEvent
    public static void left(PlayerEvent.PlayerLoggedOutEvent e) { if (e.getEntity() instanceof ServerPlayer p) { release(p); SILK.remove(p); VariantObjects.close(p); } }
    @SubscribeEvent
    public static void changed(PlayerEvent.PlayerChangedDimensionEvent e) { if (e.getEntity() instanceof ServerPlayer p) { release(p); SILK.remove(p); VariantObjects.close(p); } }
    @SubscribeEvent
    public static void stopping(ServerStoppingEvent e) { List.copyOf(ACTIVE.keySet()).forEach(VariantHooks::release); SILK.clear(); VariantObjects.stop(); }
}
