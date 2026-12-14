package com.whitecloud233.modid.omniparticles.visual;

import com.whitecloud233.modid.omniparticles.Omniparticles;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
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
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Source SoulStep's transient footing modifier and accepted-owner cue for the supported base bodies. */
@Mod.EventBusSubscriber(modid=Omniparticles.MODID)
public final class SoulAdaptation {
    static final UUID ID=UUID.fromString("3d759e0a-10c5-4044-96db-ce45aaa7be43");
    private static final Set<String> FORMS=Set.of("human","cube","swarm");
    private static final Map<ServerPlayer, Long> NEXT_CUE=new WeakHashMap<>();
    private static final AttributeModifier BOOST=new AttributeModifier(ID,"OmniParticles soul footing",.85,
            AttributeModifier.Operation.MULTIPLY_TOTAL);
    private SoulAdaptation() {}

    public static boolean active(ServerPlayer player) {
        var speed=player.getAttribute(Attributes.MOVEMENT_SPEED);
        return speed!=null && speed.hasModifier(BOOST);
    }

    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase!=TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)) return;
        var speed=p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed==null) return;
        if (!touching(p)) {
            if (speed.hasModifier(BOOST)) speed.removeModifier(ID);
            return;
        }
        if (!speed.hasModifier(BOOST)) {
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
                || EnchantmentHelper.getItemEnchantmentLevel(Enchantments.SOUL_SPEED,p.getItemBySlot(EquipmentSlot.FEET))>0) return false;
        var foot=BlockPos.containing(p.getX(),p.getY()-.04,p.getZ());
        var level=p.level();
        if(!level.hasChunkAt(foot)) return false;
        var block=level.getBlockState(foot);
        var top=block.getCollisionShape(level,foot);
        return block.is(Blocks.SOUL_SAND) && !top.isEmpty()
                && Math.abs(p.getY()-foot.getY()-top.max(Direction.Axis.Y))<=.065;
    }

    private static void leave(ServerPlayer p) {
        var speed=p.getAttribute(Attributes.MOVEMENT_SPEED);
        if(speed!=null && speed.hasModifier(BOOST)) speed.removeModifier(ID);
        NEXT_CUE.remove(p);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { if(event.getEntity() instanceof ServerPlayer p)leave(p); }
    @SubscribeEvent public static void moved(PlayerEvent.PlayerChangedDimensionEvent event) { if(event.getEntity() instanceof ServerPlayer p)leave(p); }
    @SubscribeEvent public static void died(LivingDeathEvent event) { if(!event.isCanceled()&&event.getEntity() instanceof ServerPlayer p)leave(p); }
}
