package com.whitecloud233.modid.omniparticles.mimic.compat;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;

/** Shared non-monster body. The same bounded value is saved, tracked and read by an unspawned proxy. */
abstract class LaterMob extends PathfinderMob {
    private static final EntityDataAccessor<Integer> VARIANT = SynchedEntityData.defineId(LaterMob.class, EntityDataSerializers.INT);

    LaterMob(EntityType<? extends LaterMob> type, Level level) { super(type, level); }

    final LaterSpecies source() { return LaterForms.source(this); }
    final int variant() { return entityData.get(VARIANT); }
    final void setVariant(int value) { entityData.set(VARIANT, source().variant(value)); }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(VARIANT, 0);
    }

    @Override public void addAdditionalSaveData(CompoundTag data) {
        super.addAdditionalSaveData(data);
        if (variant() != 0) data.putInt("Variant", variant());
    }

    @Override public void readAdditionalSaveData(CompoundTag data) {
        super.readAdditionalSaveData(data);
        setVariant(data.getInt("Variant"));
    }

    @Override protected float getStandingEyeHeight(Pose pose, EntityDimensions size) { return source().body().eye(); }
    @Override protected ResourceLocation getDefaultLootTable() { return BuiltInLootTables.EMPTY; }
    @Override public MobType getMobType() {
        if (source().body().has("undead")) return MobType.UNDEAD;
        return source().family == LaterSpecies.Family.SWIM ? MobType.WATER : MobType.UNDEFINED;
    }
}
