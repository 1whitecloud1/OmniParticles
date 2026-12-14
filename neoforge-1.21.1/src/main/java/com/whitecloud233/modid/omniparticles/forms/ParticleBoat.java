package com.whitecloud233.modid.omniparticles.forms;

import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Native boat steering/seat physics, without turning a player form into a collectible boat. */
public final class ParticleBoat extends Boat {
    private static final EntityDataAccessor<Optional<UUID>> OWNER = SynchedEntityData.defineId(ParticleBoat.class, EntityDataSerializers.OPTIONAL_UUID);

    public ParticleBoat(EntityType<? extends Boat> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder data) {
        super.defineSynchedData(data);
        data.define(OWNER, Optional.empty());
    }

    void setOwner(Player player) { entityData.set(OWNER, Optional.of(player.getUUID())); }
    public Optional<UUID> owner() { return entityData.get(OWNER); }
    public boolean drivenBy(Entity actor) { return owner().filter(actor.getUUID()::equals).isPresent(); }

    @Override
    public LivingEntity getControllingPassenger() {
        Entity first = getFirstPassenger();
        return first instanceof LivingEntity living && drivenBy(first) ? living : null;
    }

    @Override
    protected void destroy(DamageSource source) {
        FormBoats.destroy(this);
    }

    @Override
    protected void checkFallDamage(double distance, boolean grounded, BlockState floor, BlockPos pos) {
        // A morph is not a deployable item. Do not spawn its broken-boat resources.
        if (grounded) resetFallDistance();
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        return player instanceof net.minecraft.server.level.ServerPlayer server && !FormBoats.mayBoard(server, this)
                ? InteractionResult.FAIL : super.interact(player, hand);
    }

    @Override
    protected boolean canAddPassenger(Entity rider) {
        return rider instanceof Player && super.canAddPassenger(rider);
    }

    @Override
    public Item getDropItem() { return Items.AIR; }

    @Override
    public ItemStack getPickResult() { return ItemStack.EMPTY; }
}
