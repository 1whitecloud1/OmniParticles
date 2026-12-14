package com.whitecloud233.modid.omniparticles.mimic.compat;

import com.whitecloud233.modid.omniparticles.Omniparticles;
import com.whitecloud233.modid.omniparticles.mimic.MimicForms;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegisterEvent;

/** Local carriers for the three wind samples absent in 1.20.1. Never claim minecraft:* ids. */
@Mod.EventBusSubscriber(modid = Omniparticles.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class WindForms {
    private WindForms() {}
    private static ResourceLocation id(String path) { return new ResourceLocation(Omniparticles.MODID, path); }

    // EntityType builds an intrusive holder; Forge unfreezes the registry only for this event.
    static EntityType<Breeze> BREEZE;
    static EntityType<WindCharge> WIND, GALE;

    private static EntityType<WindCharge> charge(String key, float width, float height) {
        return EntityType.Builder.of(WindCharge::new, MobCategory.MISC).sized(width,height)
            .clientTrackingRange(6).updateInterval(2).noSave().build(id(key).toString());
    }

    @SubscribeEvent public static void register(RegisterEvent event) {
        event.register(Registries.ENTITY_TYPE, id("breeze"), () -> BREEZE =
            EntityType.Builder.of(Breeze::new,MobCategory.MONSTER).sized(.63F,1.77F)
                .clientTrackingRange(8).build(id("breeze").toString()));
        event.register(Registries.ENTITY_TYPE, id("wind_charge_projectile"),
            () -> WIND = charge("wind_charge_projectile", .34F, .38F));
        event.register(Registries.ENTITY_TYPE, id("breeze_wind_charge_projectile"),
            () -> GALE = charge("breeze_wind_charge_projectile", .46F, .49F));
        event.register(Registries.ITEM, id("wind_charge"), ChargeItem::new);
    }

    @SubscribeEvent public static void attributes(EntityAttributeCreationEvent event) {
        event.put(BREEZE, Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH,30)
            .add(Attributes.FOLLOW_RANGE,24).add(Attributes.MOVEMENT_SPEED,.28).build());
    }

    @SubscribeEvent public static void placement(SpawnPlacementRegisterEvent event) {
        event.register(BREEZE, SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
            (type, level, reason, pos, random) -> level.getLevel().dimension() == Level.OVERWORLD
                && pos.getY() >= 70 && level.canSeeSky(pos)
                && Monster.checkMonsterSpawnRules(type,level,reason,pos,random),
            SpawnPlacementRegisterEvent.Operation.REPLACE);
    }

    /** Common mimic projectile dispatch handles cost, line of sight, owner and journal insertion. */
    public static Projectile newShot(ServerLevel level) { return new WindCharge(GALE, level); }

    public static BlockHitResult flightClip(ServerPlayer player, Vec3 from, Vec3 to) {
        return WindImpact.clip(player,from,to);
    }

    public static void land(ServerPlayer p, String action, BlockHitResult hit) {
        if (!"self_wind".equals(action) && !"self_breeze".equals(action)) return;
        WindImpact.push(p,p.position(),3.5,1.1,null);
        WindImpact.activate(p,hit);
        if ("self_wind".equals(action)) {
            p.setDeltaMovement(0,.78,0);
            p.hurtMarked = true;
            p.resetFallDistance();
        }
    }

    @Mod.EventBusSubscriber(modid = Omniparticles.MODID)
    public static final class Defense {
        private Defense() {}
        @SubscribeEvent public static void reflect(ProjectileImpactEvent event) {
            if (!(event.getProjectile() instanceof Arrow arrow) || arrow.level().isClientSide
                || event.getImpactResult() != ProjectileImpactEvent.ImpactResult.DEFAULT
                || !(event.getRayTraceResult() instanceof EntityHitResult hit)) return;
            var target = hit.getEntity();
            if (!(target instanceof Breeze || target instanceof ServerPlayer p && MimicForms.reflectsArrow(p))) return;
            if (arrow.getOwner() == target || arrow.getDeltaMovement().lengthSqr() < 1e-6) return;
            event.setImpactResult(ProjectileImpactEvent.ImpactResult.SKIP_ENTITY);
            var pickup = arrow.pickup;
            arrow.setOwner(target);
            arrow.pickup = pickup;
            arrow.setDeltaMovement(arrow.getDeltaMovement().scale(-.9));
            if (target instanceof ServerPlayer) arrow.addTag("omniparticles.mimic_shot");
            arrow.hurtMarked = true;
            target.playSound(SoundEvents.ELYTRA_FLYING,.35F,1.65F);
        }
    }

    private static final class ChargeItem extends Item {
        ChargeItem() { super(new Item.Properties()); }
        @Override public InteractionResultHolder<ItemStack> use(Level level, Player user, InteractionHand hand) {
            var stack = user.getItemInHand(hand);
            if (!level.isClientSide) {
                if (!(user instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator()
                        || user.getCooldowns().isOnCooldown(this)
                        || !WindCharge.release(player, WIND, player.getLookAngle())) return InteractionResultHolder.fail(stack);
                if (!player.isCreative()) stack.shrink(1);
                player.getCooldowns().addCooldown(this,10);
            }
            return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
        }
    }
}
