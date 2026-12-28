package com.whitecloud233.modid.omniparticles.mimic;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** User-owned native projectiles, real ammunition receipts and cancel-on-shape-change bursts. */
final class MimicProjectiles {
    static final String SHOT_TAG = "omniparticles.mimic_shot";
    static final Set<String> SHOTS = Set.of("egg_shot","snow_shot","spit","trident_shot","bow_shot","crossbow",
        "large_fire","seeker","dragon_shot","breeze_shot","witch_throw","blaze_volley","wither_volley","reflect_fire","fang_line","summon_vex");
    private record Volley(String species, String shot, int left, long due) {}
    private static final Map<ServerPlayer, Volley> VOLLEY = new WeakHashMap<>();

    private MimicProjectiles() {}

    static boolean fire(ServerPlayer p, CompoundTag state, String action) {
        var level = p.serverLevel();
        var look = p.getLookAngle();
        if (action.equals("blaze_volley") || action.equals("wither_volley")) {
            String shot = action.equals("blaze_volley") ? "ember" : "skull";
            if (!fire(p, state, shot)) return false;
            VOLLEY.put(p,new Volley(MimicAppearance.species(state), shot, 2, level.getGameTime() + 5));
            return true;
        }
        if (action.equals("reflect_fire")) {
            Entity found = MimicSampling.target(p, 5, false, candidate ->
                candidate instanceof AbstractHurtingProjectile projectile && projectile.getOwner() != p);
            if (!(found instanceof AbstractHurtingProjectile shot)) return false;
            shot.setOwner(p);
            shot.setDeltaMovement(look.scale(1.35));
            shot.xPower = look.x * .1;
            shot.yPower = look.y * .1;
            shot.zPower = look.z * .1;
            shot.hurtMarked = true;
            return true;
        }
        if (action.equals("fang_line")) return fangs(p, look);
        if (action.equals("summon_vex")) {
            var vex = EntityType.VEX.create(level);
            if (vex == null) return false;
            var target = MimicEntityCombat.target(p, 12);
            if (target == null) return false;
            vex.moveTo(p.getX(), p.getY()+1, p.getZ());
            vex.setBoundOrigin(p.blockPosition());
            vex.setLimitedLife(20*18);
            vex.setTarget(target);
            vex.addTag("omniparticles.mimic_vex");
            vex.getPersistentData().putUUID("omniparticles:mimic_owner", p.getUUID());
            return level.addFreshEntity(vex);
        }

        Projectile shot;
        MimicItems.Cost cost = null;
        float speed = 1.4F;
        var definition = MimicDefinitions.species(MimicAppearance.species(state));
        switch (action) {
            case "egg_shot" -> {
                cost = MimicItems.find(p, Items.EGG);
                if (cost == null) return false;
                shot = new ThrownEgg(level, p);
                speed = .9F;
            }
            case "snow_shot" -> shot = new Snowball(level,p);
            case "spit" -> {
                shot = EntityType.LLAMA_SPIT.create(level);
                if (shot == null) return false;
                speed = 1.45F;
            }
            case "trident_shot" -> {
                cost = MimicItems.find(p, Items.TRIDENT);
                if (cost == null) return false;
                var trident = new ThrownTrident(level, p, cost.one());
                trident.pickup = p.isCreative() ? AbstractArrow.Pickup.CREATIVE_ONLY : AbstractArrow.Pickup.ALLOWED;
                shot = trident;
            }
            case "bow_shot", "crossbow" -> {
                boolean bow = action.equals("bow_shot");
                if (!p.getMainHandItem().is(bow ? Items.BOW : Items.CROSSBOW)) return false;
                cost = MimicItems.find(p, Items.ARROW, Items.TIPPED_ARROW);
                if (cost == null) return false;
                var arrow = new Arrow(level, p);
                arrow.setEffectsFromItem(cost.one());
                speed = bow ? 1.8F : 2F;
                // Native arrows scale damage by speed. Preserve source's 6/7 damage budget at launch.
                double damage = (bow ? 6D : 7D) / speed;
                if (definition != null && (definition.has("toxic_arrow") || definition.has("weak_arrow"))) {
                    damage *= com.whitecloud233.modid.omniparticles.tuning.Tuning.number(p, "damage");
                    if (!(damage > 0) || !Double.isFinite(damage)) return false;
                }
                arrow.setBaseDamage(damage);
                arrow.pickup = p.isCreative() ? AbstractArrow.Pickup.CREATIVE_ONLY : AbstractArrow.Pickup.ALLOWED;
                if (definition != null) {
                    if (definition.has("slow_arrow")) arrow.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 600));
                    if (definition.has("toxic_arrow")) arrow.addEffect(new MobEffectInstance(MobEffects.POISON, 120));
                    if (definition.has("weak_arrow")) arrow.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 160));
                }
                shot = arrow;
            }
            case "breeze_shot" -> {
                shot=com.whitecloud233.modid.omniparticles.mimic.compat.WindForms.newShot(level);
                if(shot==null)return false;
                speed=1.2F;
            }
            case "large_fire" -> shot = new LargeFireball(level,p,look.x,look.y,look.z,1);
            case "ember" -> shot = new SmallFireball(level,p,look.x,look.y,look.z);
            case "skull" -> shot = new WitherSkull(level,p,look.x,look.y,look.z);
            case "dragon_shot" -> shot = new DragonFireball(level,p,look.x,look.y,look.z);
            case "seeker" -> {
                LivingEntity target = MimicEntityCombat.target(p, 18);
                if (target == null) return false;
                shot = new ShulkerBullet(level,p,target,Direction.Axis.Y);
            }
            case "witch_throw" -> {
                var potion = switch (p.getRandom().nextInt(4)) {
                    case 0 -> Potions.POISON; case 1 -> Potions.WEAKNESS; case 2 -> Potions.SLOWNESS; default -> Potions.HARMING;
                };
                var bottle = EntityType.POTION.create(level);
                if (bottle == null) return false;
                bottle.setItem(PotionUtils.setPotion(new ItemStack(Items.SPLASH_POTION), potion));
                shot = bottle;
                speed = 1;
            }
            default -> { return false; }
        }
        Vec3 origin = p.getEyePosition().add(look.scale(p.getBbWidth()*.5+.22));
        if (!level.hasChunkAt(BlockPos.containing(origin)) || !level.getBlockState(BlockPos.containing(origin))
                .getCollisionShape(level, BlockPos.containing(origin)).isEmpty()) return false;
        shot.setPos(origin);
        shot.setOwner(p);
        shot.addTag(SHOT_TAG);
        if (!(shot instanceof AbstractHurtingProjectile) && !(shot instanceof ShulkerBullet))
            shot.shoot(look.x,look.y,look.z,speed,.3F);
        if (!level.addFreshEntity(shot)) return false;
        if (cost != null) cost.consume(p);
        var observed = MimicAppearance.entity(shot);
        if (MimicDefinitions.canRead(shot) && MimicAppearance.usable(observed)) MimicMemory.learn(p, observed);
        p.playSound(SoundEvents.ARROW_SHOOT,.55F,1F);
        return true;
    }

    private static boolean fangs(ServerPlayer p, Vec3 heading) {
        var level = p.serverLevel();
        var forward = new Vec3(heading.x,0,heading.z).normalize();
        if (forward.lengthSqr() < .1) return false;
        int count = 0;
        for (int i=1;i<=7;i++) {
            var point = p.position().add(forward.scale(i*1.15));
            var pos = BlockPos.containing(point);
            if (!level.hasChunkAt(pos) || !level.getBlockState(pos).getCollisionShape(level,pos).isEmpty()
                    || !level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),Direction.UP)) break;
            var fang = new EvokerFangs(level,point.x,point.y,point.z,(float)Math.atan2(forward.z,forward.x),i*2,p);
            fang.addTag(SHOT_TAG);
            if (level.addFreshEntity(fang)) count++;
        }
        return count > 0;
    }

    static void tick(ServerPlayer p) {
        var row = VOLLEY.get(p);
        if (row == null || p.serverLevel().getGameTime() < row.due) return;
        var tag = MimicMemory.active(p);
        if (!row.species.equals(MimicAppearance.species(tag)) || !fire(p,tag,row.shot) || row.left <= 1) {
            VOLLEY.remove(p);
            return;
        }
        VOLLEY.put(p,new Volley(row.species,row.shot,row.left-1,row.due+5));
    }

    static void clear(ServerPlayer p) { VOLLEY.remove(p); }
}
