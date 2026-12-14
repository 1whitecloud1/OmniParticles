package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.mimic.AutoEcology;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import com.whitecloud233.modid.omniparticles.settings.client.RoomView;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.slf4j.LoggerFactory;

/** Uses the same server dig handler as the network path, in an isolated Survival test world. */
public final class AutoMiningSteps {
    private static final org.slf4j.Logger LOG = LoggerFactory.getLogger("OmniAutoMining");
    private static BlockPos base, target;
    private static volatile Sample sample;
    private static long started;
    private static int failures, sequence;
    private record Sample(String origin, long elapsed, boolean intact, boolean survival) {}

    public static boolean captureAt(int tick) { return false; }

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        var owner = mc.player.getUUID();
        server.execute(() -> {
            var player = server.getPlayerList().getPlayer(owner);
            if (player != null) action.accept(player);
        });
    }

    private static void setup(ServerPlayer player, boolean low, int offset) {
        var level = player.serverLevel();
        if (base == null) base = player.blockPosition().above(7).north(7);
        var feet = base.east(offset);
        target = feet.offset(0, 1, 2);
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 3; z++) {
                level.setBlockAndUpdate(feet.offset(x, -1, z), Blocks.STONE.defaultBlockState());
                for (int y = 0; y < 4; y++)
                    level.setBlockAndUpdate(feet.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
        }
        if (low) level.setBlockAndUpdate(feet.above(2), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(target, Blocks.DEEPSLATE.defaultBlockState());
        player.setGameMode(GameType.SURVIVAL);
        player.getInventory().selected = 0;
        player.getInventory().setItem(0, new ItemStack(Items.WOODEN_PICKAXE));
        player.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 600));
        var p = Vec3.atBottomCenterOf(feet);
        player.connection.teleport(p.x, p.y, p.z, 0.0f, 0.0f);
        player.setDeltaMovement(Vec3.ZERO);
    }

    private static void dig(ServerPlayer player, ServerboundPlayerActionPacket.Action action) {
        player.gameMode.handleBlockBreakAction(target, action, Direction.NORTH,
                player.serverLevel().getMaxBuildHeight(), ++sequence);
        if (action == ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK) {
            started = player.serverLevel().getGameTime();
            var state = player.serverLevel().getBlockState(target);
            LOG.info("OMNI_AUTO_MINING_START pos={} secsPerBlock={} hand={}", target,
                    1 / (20 * state.getDestroyProgress(player, player.serverLevel(), target)), player.getMainHandItem());
        }
    }

    private static void check(String expected, long minAge, String name) {
        var s = sample;
        boolean pass = s != null && s.survival() && s.intact() && s.elapsed() >= minAge && s.origin().equals(expected);
        LOG.info("OMNI_AUTO_MINING_CHECK {} {} sample={}", pass ? "PASS" : "FAIL", name, s);
        if (!pass) failures++;
    }

    public static void step(Minecraft mc, int tick) {
        if (tick >= 24 && tick % 2 == 0) server(mc, p -> sample = new Sample(AutoEcology.origin(p),
                p.serverLevel().getGameTime() - started, p.serverLevel().getBlockState(target).is(Blocks.DEEPSLATE),
                p.gameMode.getGameModeForPlayer() == GameType.SURVIVAL));
        switch (tick) {
            case 0 -> { failures = sequence = 0; sample = null; base = null; RoomView.request(); server(mc, p -> setup(p, true, 0)); }
            case 8 -> { RoomView.setMode("party"); OmniInput.send("settings_auto", "ecology:on", Phase.TAP); OmniInput.send("settings_auto", "shore:off", Phase.TAP); }
            case 14 -> OmniInput.send("select_base_form", "human", Phase.TAP);
            case 25, 121, 241 -> server(mc, p -> dig(p, ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK));
            case 45, 191, 360 -> server(mc, p -> dig(p, ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK));
            case 99 -> check("", 40, "release before 40 never morphs");
            case 145 -> check("", 0, "low ceiling not instant");
            case 182 -> check("tunnel", 40, "same unbroken slow dig reaches tunnel");
            case 213 -> check("", 40, "aborted tunnel returns to human");
            case 220 -> server(mc, p -> setup(p, false, 4));
            case 289 -> check("", 0, "high ceiling below threshold still human");
            case 352 -> check("demolish", 80, "same unbroken slow dig reaches demolition");
            case 386 -> check("", 80, "aborted demolition returns to human");
            case 401 -> server(mc, p -> dig(p, ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK));
            case 511 -> check("demolish", 80, "second demolition active before looking away");
            case 515 -> server(mc, p -> p.setYRot(180.0f));
            case 541 -> check("", 80, "looking away ends the still-held dig without abort");
            case 545 -> server(mc, p -> dig(p, ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK));
            case 554 -> OmniInput.send("restore", "", Phase.TAP);
            case 559 -> {
                LOG.info("OMNI_AUTO_MINING_DONE failures={}", failures);
                if (failures != 0) throw new IllegalStateException("Mining Survival QA failed");
            }
        }
    }
}
