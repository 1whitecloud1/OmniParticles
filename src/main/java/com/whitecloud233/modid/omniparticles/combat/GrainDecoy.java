package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.Omniparticles;
import com.whitecloud233.modid.omniparticles.body.ArmorAppearance;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegisterEvent;

/** Non-persistent decoy target. Native HP/attacks, no loot, no world editing. */
@Mod.EventBusSubscriber(modid = Omniparticles.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class GrainDecoy extends PathfinderMob implements OwnableEntity {
    private static final EntityDataAccessor<Optional<UUID>> OWNER = SynchedEntityData.defineId(
            GrainDecoy.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<net.minecraft.nbt.CompoundTag> FIGURE=SynchedEntityData.defineId(
            GrainDecoy.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Long> SWAP=SynchedEntityData.defineId(GrainDecoy.class,EntityDataSerializers.LONG);
    public static final ResourceLocation ID = new ResourceLocation(Omniparticles.MODID, "grain_decoy");
    // EntityType.Builder creates a vanilla intrusive holder. It can run
    // only inside the ENTITY_TYPE registration event, not on class loading.
    private static EntityType<GrainDecoy> type;

    private GrainDecoy(EntityType<? extends GrainDecoy> type, Level level) {
        super(type, level);
        setNoAi(true);
        setSilent(true);
    }

    public static EntityType<GrainDecoy> type() {
        return java.util.Objects.requireNonNull(type,"Grain decoy registered out of order");
    }

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        event.register(Registries.ENTITY_TYPE, ID, () -> {
            type = EntityType.Builder.of(GrainDecoy::new, MobCategory.MISC)
                    .sized(.55f, 1.65f).clientTrackingRange(8).noSave().noSummon().build(ID.toString());
            return type;
        });
    }

    @SubscribeEvent
    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(type(), PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 24)
                .add(Attributes.MOVEMENT_SPEED, 0).add(Attributes.KNOCKBACK_RESISTANCE, 1).build());
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(OWNER, Optional.empty());
        entityData.define(FIGURE,new net.minecraft.nbt.CompoundTag());entityData.define(SWAP,0L);
    }

    @Override
    public UUID getOwnerUUID() { return entityData.get(OWNER).orElse(null); }

    public net.minecraft.nbt.CompoundTag figure(){return entityData.get(FIGURE);}
    public long swapBy(){return entityData.get(SWAP);}
    void swapBy(long deadline){entityData.set(SWAP,deadline);}

    void bind(ServerPlayer player,long now,java.util.BitSet loan) {
        var meta=new net.minecraft.nbt.CompoundTag();var held=player.getMainHandItem();
        int pose=player.isShiftKeyDown()?0:(held.is(net.minecraft.tags.ItemTags.PICKAXES)||held.getItem() instanceof net.minecraft.world.item.FishingRodItem)?1:
                player.getHealth()/player.getMaxHealth()<.35?2:3;
        meta.putInt("pose",pose);meta.putLong("since",now);meta.putFloat("yaw",player.getYRot());meta.putLongArray("loan",loan.toLongArray());
        int[] armor=new int[4];int idx=0;
        for(var slot:new net.minecraft.world.entity.EquipmentSlot[]{net.minecraft.world.entity.EquipmentSlot.HEAD,net.minecraft.world.entity.EquipmentSlot.CHEST,
            net.minecraft.world.entity.EquipmentSlot.LEGS,net.minecraft.world.entity.EquipmentSlot.FEET}){
            var item=player.getItemBySlot(slot).getItem();if(item instanceof net.minecraft.world.item.ArmorItem a){
                armor[idx]=ArmorAppearance.paletteIndex(a.getMaterial());
            }idx++;
        }
        meta.putIntArray("armor",armor);entityData.set(FIGURE,meta);entityData.set(OWNER, Optional.of(player.getUUID()));
    }

    public void gesture(Vec3 point, boolean work) {
        Vec3 aim = point.subtract(getEyePosition());
        float yaw = (float)Math.toDegrees(Math.atan2(-aim.x,aim.z));
        setYRot(yaw);
        setYHeadRot(yaw);
        var meta = figure().copy();
        meta.putFloat("yaw",yaw);
        meta.putInt("pose",work ? 1 : 3);
        entityData.set(FIGURE,meta);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() instanceof ServerPlayer attacker && getOwner() instanceof ServerPlayer owner
                && !CombatRelations.eligible(attacker, owner, true)) return false;
        return super.hurt(source, amount);
    }

    @Override
    protected boolean shouldDropLoot() { return false; }

    @Override
    public boolean isPushable() { return false; }
}
