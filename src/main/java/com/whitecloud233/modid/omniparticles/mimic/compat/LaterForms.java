package com.whitecloud233.modid.omniparticles.mimic.compat;

import com.whitecloud233.modid.omniparticles.Omniparticles;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegisterEvent;

import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** Local sample sources, not aliases for existing mobs or registrations in the vanilla namespace. */
@Mod.EventBusSubscriber(modid = Omniparticles.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class LaterForms {
    public static final List<String> IDS = Arrays.stream(LaterSpecies.values()).map(s -> s.id).toList();
    private static final Map<String, EntityType<? extends Mob>> TYPES = new HashMap<>();
    private static final Map<EntityType<?>, LaterSpecies> SOURCES = new IdentityHashMap<>();

    private LaterForms() {}

    /** Use a bare source id after entity registration (e.g. in RegisterRenderers). */
    public static EntityType<? extends LivingEntity> type(String id) { return TYPES.get(id); }

    public static int variant(Entity actor) { return actor instanceof LaterMob mob ? mob.variant() : 0; }

    public static void setVariant(Entity actor, int value) {
        if (actor instanceof LaterMob mob) mob.setVariant(value);
    }

    // Entity and Mob call eye-height and goal overrides before the subclass constructor runs.
    static LaterSpecies source(Entity actor) { return SOURCES.get(actor.getType()); }

    @SubscribeEvent public static void register(RegisterEvent event) {
        event.register(Registries.ITEM, new ResourceLocation(Omniparticles.MODID, "source_prism"), SourcePrism::new);
        event.register(Registries.ENTITY_TYPE, registry -> {
            for (var source : LaterSpecies.values()) {
                var key = new ResourceLocation(Omniparticles.MODID, source.id);
                var body = source.body();
                var builder = switch (source.family) {
                    case GROUND -> EntityType.Builder.of(LaterGround::new, MobCategory.CREATURE);
                    case SWIM -> EntityType.Builder.of(LaterNautilus::new, MobCategory.WATER_CREATURE);
                    case FLY -> EntityType.Builder.of(LaterFlier::new, source.fleeting() ? MobCategory.MISC : MobCategory.CREATURE);
                    case HOSTILE -> source == LaterSpecies.CREAKING
                            ? EntityType.Builder.of(LaterHostile.Creaking::new, MobCategory.MONSTER)
                            : EntityType.Builder.of(LaterHostile.Archer::new, MobCategory.MONSTER);
                };
                if (source.fleeting()) builder.noSave();
                var type = builder.sized(body.width(), body.height()).clientTrackingRange(8).build(key.toString());
                registry.register(key, type);
                TYPES.put(source.id, type);
                SOURCES.put(type, source);
            }
        });
    }

    @SubscribeEvent public static void attributes(EntityAttributeCreationEvent event) {
        for (var source : LaterSpecies.values()) {
            var attributes = source.family == LaterSpecies.Family.HOSTILE
                    ? Monster.createMonsterAttributes().add(Attributes.ATTACK_DAMAGE, 4).add(Attributes.FOLLOW_RANGE, 24)
                    : Mob.createMobAttributes();
            if (source.family == LaterSpecies.Family.FLY) attributes.add(Attributes.FLYING_SPEED, source.speed);
            event.put(type(source.id), attributes.add(Attributes.MAX_HEALTH, source.body().health())
                    .add(Attributes.ARMOR, source.armor).add(Attributes.MOVEMENT_SPEED, source.speed).build());
        }
    }
}
