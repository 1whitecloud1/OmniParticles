package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.elements.Element;
import com.whitecloud233.modid.omniparticles.elements.ElementLoadout;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Dev-only: exercise normal client requests against the running integrated server. */
public final class ElementSteps {
    private static final Logger LOG = LoggerFactory.getLogger("OmniNativeQA");
    private static UUID fixture;
    private static float initialHealth, afterSeed;
    private static int startingSurplus;
    private static boolean seed, second;

    private ElementSteps() {}

    public static void step(Minecraft mc, int tick) {
        if (tick >= 1681) {
            ElementTernarySteps.step(mc,tick-1681);
            return;
        }
        if (tick >= 1372) {
            ElementEndgameSteps.step(mc,tick-1372);
            return;
        }
        if (tick >= 100) {
            ElementMatrixSteps.step(mc,tick-100);
            return;
        }
        switch (tick) {
            case 0 -> server(mc, ElementSteps::prepare);
            case 8 -> OmniInput.send("combat", "deconstruct", Phase.TAP);
            case 13 -> OmniInput.send("equip_element", "steam", Phase.TAP);
            case 21 -> OmniInput.send("primary", "", Phase.TAP);
            case 31 -> server(mc, ElementSteps::verifySeed);
            case 37 -> OmniInput.send("equip_element", "water", Phase.TAP);
            case 45 -> OmniInput.send("primary", "", Phase.TAP);
            case 56 -> server(mc, ElementSteps::verifyReaction);
            case 62 -> OmniInput.send("equip_element", "clear", Phase.TAP);
            case 68 -> server(mc, ElementSteps::cleanup);
            default -> { }
        }
    }

    private static void prepare(ServerPlayer player) {
        fixture = null;
        initialHealth = afterSeed = 0f;
        seed = second = false;
        startingSurplus = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG)
                .getInt("omniparticles.surplus");
        player.getInventory().add(new ItemStack(Items.POWDER_SNOW_BUCKET));
        player.getInventory().add(new ItemStack(Items.MAGMA_BLOCK));
        player.getInventory().add(new ItemStack(Items.SPONGE));
        player.getInventory().add(new ItemStack(Items.SEA_LANTERN));
        var level = player.serverLevel();
        Zombie zombie = EntityType.ZOMBIE.create(level);
        if (zombie == null) return;
        var direction = player.getLookAngle().multiply(1, 0, 1).normalize();
        player.connection.teleport(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0f);
        var position = player.position().add(direction.scale(3));
        zombie.setNoAi(true);
        zombie.setNoGravity(true);
        zombie.setSilent(true);
        zombie.setPersistenceRequired();
        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        zombie.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        zombie.setHealth(200);
        zombie.moveTo(position.x, position.y, position.z, 0, 0);
        if (!level.noCollision(zombie, zombie.getBoundingBox()) || !level.addFreshEntity(zombie)) {
            LOG.warn("OMNI_P5_FIXTURE_REJECTED");
            return;
        }
        fixture = zombie.getUUID();
        initialHealth = zombie.getHealth();
        LOG.info("OMNI_P5_FIXTURE health={} testMode={}", initialHealth, player.gameMode.getGameModeForPlayer());
    }

    private static void verifySeed(ServerPlayer player) {
        var zombie = fixture(player);
        if (zombie == null) return;
        afterSeed = zombie.getHealth();
        seed = ElementLoadout.equipped(player).orElse(null) == Element.STEAM
                && initialHealth > afterSeed && !zombie.hasEffect(MobEffects.BLINDNESS);
        LOG.info("OMNI_P5_SEED pass={} before={} after={}", seed, initialHealth, afterSeed);
    }

    private static void verifyReaction(ServerPlayer player) {
        var zombie = fixture(player);
        if (zombie == null) return;
        int surplus = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG)
                .getInt("omniparticles.surplus");
        second = ElementLoadout.equipped(player).orElse(null) == Element.WATER
                && afterSeed > zombie.getHealth() && zombie.hasEffect(MobEffects.BLINDNESS)
                && surplus - startingSurplus == 70;
        LOG.info("OMNI_P5_FLASH_BOIL pass={} before={} after={} blindness={} surplusGain={}",
                second, afterSeed, zombie.getHealth(), zombie.hasEffect(MobEffects.BLINDNESS), surplus - startingSurplus);
    }

    private static void cleanup(ServerPlayer player) {
        boolean cleared = ElementLoadout.equipped(player).isEmpty();
        var zombie = fixture(player);
        if (zombie != null) zombie.discard();
        LOG.info("OMNI_P5_RESULT pass={} seed={} reaction={} cleared={}", seed && second && cleared, seed, second, cleared);
        fixture = null;
    }

    private static Zombie fixture(ServerPlayer player) {
        return fixture != null && player.serverLevel().getEntity(fixture) instanceof Zombie zombie ? zombie : null;
    }

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        if (mc.player == null || mc.getSingleplayerServer() == null) return;
        var server = mc.getSingleplayerServer();
        UUID id = mc.player.getUUID();
        server.execute(() -> {
            var player = server.getPlayerList().getPlayer(id);
            if (player != null) action.accept(player);
        });
    }
}
