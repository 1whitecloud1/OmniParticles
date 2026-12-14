package com.whitecloud233.modid.omniparticles.mimic;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.Map;
import java.util.WeakHashMap;

/** The player actually moves as the projectile; the hit sweep is server-owned and never loads chunks. */
final class MimicFlights {
    private record Spec(double speed, double gravity, int ticks, float damage, Item ammo) {}
    private record Flight(String species, String action, Spec spec, long until, Vec3 launch, Vec3 at, Vec3 velocity) {}
    private static final Map<String, Spec> TABLE = Map.ofEntries(
        Map.entry("self_arrow", new Spec(1.83,.038,34,6,null)), Map.entry("self_pearl",new Spec(1.32,.083,34,0,null)),
        Map.entry("self_snow",new Spec(1.30,.085,31,1,null)), Map.entry("self_egg",new Spec(1.32,.085,31,1,Items.EGG)),
        Map.entry("self_xp",new Spec(1.08,.108,28,0,Items.EXPERIENCE_BOTTLE)), Map.entry("self_hook",new Spec(1.02,.108,32,0,null)),
        Map.entry("self_spit",new Spec(1.65,.056,29,1,null)), Map.entry("self_fire",new Spec(1.32,0,40,0,null)),
        Map.entry("self_ember",new Spec(1.73,0,32,6,null)), Map.entry("self_dragon",new Spec(1.17,.027,40,0,null)),
        Map.entry("self_skull",new Spec(1.32,0,36,7,null)), Map.entry("self_blue",new Spec(.81,0,46,10,null)),
        Map.entry("self_seeker",new Spec(.92,0,48,4,null)), Map.entry("self_splash",new Spec(1.13,.092,30,0,Items.SPLASH_POTION)),
        Map.entry("self_lingering",new Spec(1.13,.092,30,0,Items.LINGERING_POTION)),
        Map.entry("self_wind",new Spec(1.83,0,26,0,null)),
        Map.entry("self_breeze",new Spec(1.74,0,30,0,null)),
        Map.entry("fireworks",new Spec(4.35,0,36,0,Items.FIREWORK_ROCKET))
    );
    private static final Map<ServerPlayer,Flight> FLYING = new WeakHashMap<>();
    private static final Map<ServerPlayer,Vec3> HOOK = new WeakHashMap<>();

    private MimicFlights() {}

    private static PotionContents contents(ItemStack item) {
        return item.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
    }
    static boolean supports(String action) { return TABLE.containsKey(action); }

    static boolean start(ServerPlayer p, CompoundTag form, String action) {
        var spec = TABLE.get(action);
        if (spec == null || FLYING.containsKey(p) || "self_hook".equals(action) && HOOK.containsKey(p)) return false;
        Vec3 direction = p.getLookAngle();
        if (action.equals("fireworks")) {
            if (direction.y < .35) return false;
            direction = new Vec3(0,1,0);
        }
        if (!MimicForms.fits(p,form,p.position().add(direction.scale(.35)))) return false;
        var cost = spec.ammo == null ? null : MimicItems.find(p,spec.ammo);
        if (spec.ammo != null && cost == null) return false;
        if (cost != null && form.contains("Potion")
                && !contents(MimicAppearance.visualItem(form)).potion().equals(contents(cost.stack()).potion())) return false;
        if (cost != null) cost.consume(p);
        FLYING.put(p,new Flight(MimicAppearance.species(form),action,spec,p.serverLevel().getGameTime()+spec.ticks,
            p.position(),p.position(),direction.scale(spec.speed)));
        p.playSound(SoundEvents.ARROW_SHOOT,.7F,.8F);
        return true;
    }

    static void tick(ServerPlayer p) {
        var flight = FLYING.get(p);
        if (flight == null) return;
        var form = MimicMemory.active(p);
        if (!flight.species.equals(MimicAppearance.species(form)) || !p.isAlive() || p.isPassenger()
                || p.position().distanceToSqr(flight.at) > 9) {
            clear(p);
            return;
        }
        var level = p.serverLevel();
        Vec3 start = flight.at.add(0,p.getEyeHeight()*.65,0);
        Vec3 velocity = flight.velocity;
        if (flight.action.equals("self_seeker")) {
            var target = MimicEntityCombat.target(p,16);
            if (target != null) velocity = velocity.scale(.7).add(target.getEyePosition().subtract(start).normalize().scale(.3*flight.spec.speed));
        }
        Vec3 end = start.add(velocity), next = flight.at.add(velocity);
        if (!level.hasChunkAt(BlockPos.containing(end))) { FLYING.remove(p); return; }
        boolean wind=flight.action.equals("self_wind")||flight.action.equals("self_breeze");
        var wall = wind ? com.whitecloud233.modid.omniparticles.mimic.compat.WindForms.flightClip(p,start,end)
            : level.clip(new ClipContext(start,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        Vec3 through = wall.getType()==HitResult.Type.MISS?end:wall.getLocation();
        LivingEntity target = level.getEntitiesOfClass(LivingEntity.class,new AABB(start,through).inflate(.3), t ->
            MimicEntityCombat.allowed(p,t) && t.getBoundingBox().inflate(.15).clip(start,through).isPresent())
            .stream().min(Comparator.comparingDouble(t -> t.distanceToSqr(start))).orElse(null);
        if (target != null || wall.getType()!=HitResult.Type.MISS || level.getGameTime()>=flight.until
                || flight.action.equals("fireworks") && next.y-flight.launch.y>=52
                || !MimicForms.fits(p,form,next)) {
            land(p,form,flight,target,target==null?wall:null);
            return;
        }
        p.connection.teleport(next.x,next.y,next.z,p.getYRot(),p.getXRot());
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance=0;
        FLYING.put(p,new Flight(flight.species,flight.action,flight.spec,flight.until,flight.launch,next,
            velocity.add(0,-flight.spec.gravity,0)));
        if (level.getGameTime()%3==0) level.sendParticles(ParticleTypes.CRIT,next.x,next.y+.15,next.z,3,.06,.06,.06,.02);
    }

    private static void land(ServerPlayer p, CompoundTag form, Flight f, LivingEntity target,
                             net.minecraft.world.phys.BlockHitResult impact) {
        FLYING.remove(p);
        if (target != null && f.spec.damage > 0 && MimicEntityCombat.hit(p,target,f.action,f.spec.damage,.45,p.damageSources().playerAttack(p))) {
            if (f.action.equals("self_seeker")) target.addEffect(new MobEffectInstance(MobEffects.LEVITATION,200),p);
            else if (f.action.equals("self_skull") || f.action.equals("self_blue"))
                target.addEffect(new MobEffectInstance(MobEffects.WITHER,120),p);
        }
        var level=p.serverLevel();
        switch (f.action) {
            case "self_fire","self_blue" -> MimicEntityCombat.burst(p,f.action,4,12,.8);
            case "self_dragon" -> {
                var cloud = new net.minecraft.world.entity.AreaEffectCloud(level,p.getX(),p.getY(),p.getZ());
                cloud.setOwner(p); cloud.setRadius(2.5F); cloud.setDuration(60);
                cloud.addEffect(new MobEffectInstance(MobEffects.HARM,1));
                cloud.setParticle(ParticleTypes.DRAGON_BREATH);
                if(level.addFreshEntity(cloud))MimicPotionShader.open(p,cloud,2);
            }
            case "self_splash","self_lingering" -> {
                for (var t : level.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(2.8),
                        q -> MimicEntityCombat.allowed(p,q)&&p.hasLineOfSight(q)).stream().limit(24).toList())
                    for (var effect : contents(MimicAppearance.visualItem(form)).getAllEffects()) {
                        if (effect.getEffect().value().isInstantenous()) effect.getEffect().value().applyInstantenousEffect(p,p,t,effect.getAmplifier(),.85);
                        else t.addEffect(new MobEffectInstance(effect.getEffect(),Math.max(20,effect.getDuration()/2),effect.getAmplifier()),p);
                    }
            }
            case "self_hook" -> HOOK.put(p,f.launch);
            case "self_wind","self_breeze" -> com.whitecloud233.modid.omniparticles.mimic.compat.WindForms.land(p,f.action,impact);
            case "self_xp" -> net.minecraft.world.entity.ExperienceOrb.award(level,p.position(),3);
            case "self_pearl" -> {
                p.hurt(p.damageSources().fall(),3F);
                level.sendParticles(ParticleTypes.PORTAL,p.getX(),p.getY()+.18,p.getZ(),22,.35,.25,.35,.10);
            }
            default -> level.sendParticles(f.action.equals("fireworks")?ParticleTypes.FIREWORK:ParticleTypes.POOF,
                p.getX(),p.getY()+.24,p.getZ(),16,.3,.3,.3,.07);
        }
    }

    static boolean reel(ServerPlayer p) {
        Vec3 start = HOOK.remove(p);
        return start != null && MimicMobility.launch(p,start.subtract(p.position()).normalize().scale(1.15).add(0,.24,0));
    }

    static void clear(ServerPlayer p) {
        FLYING.remove(p); HOOK.remove(p);
    }
}
