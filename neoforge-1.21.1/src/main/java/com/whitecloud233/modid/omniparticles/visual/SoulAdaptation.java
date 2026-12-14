package com.whitecloud233.modid.omniparticles.visual;

import com.whitecloud233.modid.omniparticles.Omniparticles;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.bus.api.SubscribeEvent;

/** Source SoulStep's transient footing modifier and accepted-owner cue for the supported base bodies. */
@net.neoforged.fml.common.EventBusSubscriber(modid=Omniparticles.MODID)
public final class SoulAdaptation {
    static final ResourceLocation ID=ResourceLocation.fromNamespaceAndPath(Omniparticles.MODID,"soul_footing");
    private static final Set<String> FORMS=Set.of("human","cube","swarm");
    private static final Map<ServerPlayer, Long> NEXT_CUE=new WeakHashMap<>();
    private static final AttributeModifier BOOST=new AttributeModifier(ID,.85,
            AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    private SoulAdaptation() {}

    public static boolean active(ServerPlayer player) {
        var speed=player.getAttribute(Attributes.MOVEMENT_SPEED);
        return speed!=null && speed.hasModifier(ID);
    }

    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        var speed=p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed==null) return;
        if (!touching(p)) {
            if (speed.hasModifier(ID)) speed.removeModifier(ID);
            return;
        }
        if (!speed.hasModifier(ID)) {
            speed.addTransientModifier(BOOST);
            long now=p.level().getGameTime();
            if(now>=NEXT_CUE.getOrDefault(p,Long.MIN_VALUE)) {
                NEXT_CUE.put(p,now+8); // 12 script ticks at 30 Hz
                EyeCues.soulFloat(p);
            }
        }
    }

    private static boolean touching(ServerPlayer p) {
        var state=MorphSessions.current(p);
        if(!FORMS.contains(state.form()) || !state.style().isEmpty()
                || !p.onGround() || !p.isAlive() || p.isPassenger() || p.isVehicle()
                || p.isSpectator() || p.getAbilities().flying || p.isChangingDimension()
                || hasSoulSpeed(p)) return false;
        var foot=BlockPos.containing(p.getX(),p.getY()-.04,p.getZ());
        var level=p.level();
        if(!level.hasChunkAt(foot)) return false;
        var block=level.getBlockState(foot);
        var top=block.getCollisionShape(level,foot);
        return block.is(Blocks.SOUL_SAND) && !top.isEmpty()
                && Math.abs(p.getY()-foot.getY()-top.max(Direction.Axis.Y))<=.065;
    }

    private static boolean hasSoulSpeed(ServerPlayer p) {
        return p.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolder(Enchantments.SOUL_SPEED)
                .map(enchantment -> EnchantmentHelper.getItemEnchantmentLevel(enchantment,p.getItemBySlot(EquipmentSlot.FEET))>0)
                .orElse(false);
    }

    private static void leave(ServerPlayer p) {
        var speed=p.getAttribute(Attributes.MOVEMENT_SPEED);
        if(speed!=null && speed.hasModifier(ID)) speed.removeModifier(ID);
        NEXT_CUE.remove(p);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { if(event.getEntity() instanceof ServerPlayer p)leave(p); }
    @SubscribeEvent public static void moved(PlayerEvent.PlayerChangedDimensionEvent event) { if(event.getEntity() instanceof ServerPlayer p)leave(p); }
    @SubscribeEvent public static void died(LivingDeathEvent event) { if(!event.isCanceled()&&event.getEntity() instanceof ServerPlayer p)leave(p); }
}
