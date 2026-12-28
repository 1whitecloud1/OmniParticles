package com.whitecloud233.modid.omniparticles.mimic.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.render.MorphRenderer;
import com.whitecloud233.modid.omniparticles.client.ui.MorphWheel;
import com.whitecloud233.modid.omniparticles.form.MorphState;
import com.whitecloud233.modid.omniparticles.mimic.MimicAppearance;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Replaces a player only while a matching appearance and renderer are available. */
@Mod.EventBusSubscriber(modid = "omniparticles", value = Dist.CLIENT)
public final class MimicView {
    private static final Map<UUID, Display> SAMPLES = new HashMap<>();
    private static ClientLevel activeLevel;
    private MimicView() {}

    @Mod.EventBusSubscriber(modid = "omniparticles", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        private Registration() {}
        @SubscribeEvent
        public static void setup(FMLClientSetupEvent event) {
            event.enqueueWork(() -> {
                MorphRenderer.register("block", MimicView::draw);
                MorphRenderer.register("entity", MimicView::draw);
                MorphWheel.register("mimic", "wheel.omniparticles.mimic_scan", "mimic_scan", "");
                MorphWheel.registerScreen("mimic", "wheel.omniparticles.mimic_catalog", MimicJournalScreen::new);
                MorphWheel.register("mimic", "wheel.omniparticles.mimic_lock", "posture", "");
                MorphWheel.register("mimic", "wheel.omniparticles.mimic_use", "primary", "");
            });
        }

        // The common key registry flushes at LOWEST priority.
        @SubscribeEvent
        public static void keys(net.minecraftforge.client.event.RegisterKeyMappingsEvent event) {
            OmniInput.register("mimic_scan", GLFW.GLFW_KEY_M, "mimic_scan");
            OmniInput.registerLocal("mimic_catalog", GLFW.GLFW_KEY_COMMA,
                () -> Minecraft.getInstance().setScreen(new MimicJournalScreen()));
        }
    }

    private static final class Display {
        final CompoundTag tag;
        final int entity;
        final String version;
        Entity proxy;
        int lastTick = -1;
        boolean failed;
        Display(CompoundTag tag, int entity) {
            this.tag = tag;
            this.entity = entity;
            this.version = MimicAppearance.visualVersion(tag);
        }
    }

    private static void observeLevel(ClientLevel level) {
        if (activeLevel != level) {
            SAMPLES.clear();
            activeLevel = level;
        }
    }

    public static void update(UUID actor, int entity, ResourceLocation dimension, CompoundTag appearance) {
        ClientLevel level = Minecraft.getInstance().level;
        observeLevel(level);
        if (level == null || !level.dimension().location().equals(dimension)) return;
        Player subject = level.getPlayerByUUID(actor);
        if (subject != null && subject.getId() != entity) return;
        if (appearance == null || appearance.isEmpty()) {
            Display old = SAMPLES.get(actor);
            if (old != null && old.entity == entity) SAMPLES.remove(actor);
        } else {
            SAMPLES.put(actor, new Display(appearance, entity));
        }
        if (subject != null) subject.refreshDimensions();
    }

    private static Display display(Player player, MorphState state) {
        Display display = SAMPLES.get(player.getUUID());
        return display != null && activeLevel == player.level() && display.entity == player.getId()
                && (state.style().isEmpty() || display.version.equals(state.style())) && state.form().equals(MimicAppearance.form(display.tag))
                ? display : null;
    }

    public static CompoundTag sample(Player player) {
        if (SAMPLES.isEmpty() || player.getUUID() == null) return null;
        Display display = display(player, ClientMorphs.current(player));
        return display == null ? null : display.tag;
    }

    @SubscribeEvent
    public static void joined(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof Player player && sample(player) != null)
            player.refreshDimensions();
    }

    @SubscribeEvent
    public static void loggedOut(ClientPlayerNetworkEvent.LoggingOut event) {
        observeLevel(null);
    }

    @SubscribeEvent
    public static void unloadedMimicLevel(LevelEvent.Unload event) {
        if (event.getLevel() == activeLevel) observeLevel(null);
    }

    @SubscribeEvent
    public static void unlinkedMimicActor(EntityLeaveLevelEvent event) {
        if (event.getLevel() != activeLevel || !(event.getEntity() instanceof Player player)) return;
        Display display = SAMPLES.get(player.getUUID());
        if (display != null && display.entity == player.getId()) SAMPLES.remove(player.getUUID());
    }

    private static boolean draw(RenderPlayerEvent.Pre event, MorphState state) {
        Player player = event.getEntity();
        Display display = display(player, state);
        if (display == null || display.failed) return false;
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        try {
            if ("block".equals(state.form())) {
                pose.translate(-.5, 0, -.5);
                if (!renderBlock(MimicAppearance.block(display.tag, false), player.blockPosition(), event)) return false;
                if (display.tag.contains("Upper")) {
                    pose.translate(0, 1, 0);
                    if (!renderBlock(MimicAppearance.block(display.tag, true), player.blockPosition().above(), event)) return false;
                }
                return true;
            }
            if (display.tag.contains("VisualBlock")) {
                pose.translate(-.5, 0, -.5);
                return renderBlock(MimicAppearance.visualBlock(display.tag), player.blockPosition(), event);
            }
            String species = MimicAppearance.species(display.tag);
            if (display.tag.getBoolean("ItemSource") && java.util.Set.of("shield", "fishing_hook", "painting", "frame",
                    "glow_frame", "eye_of_ender_signal").contains(species) || species.equals("area_effect_cloud")) {
                var stack = MimicAppearance.visualItem(display.tag);
                if (stack.isEmpty()) stack = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DRAGON_BREATH);
                pose.translate(0, display.tag.getFloat("Height") * .48, 0);
                pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180 - player.getYRot()));
                pose.scale(.95F, .95F, .95F);
                Minecraft.getInstance().getItemRenderer().renderStatic(stack, net.minecraft.world.item.ItemDisplayContext.FIXED,
                    event.getPackedLight(), OverlayTexture.NO_OVERLAY, pose, event.getMultiBufferSource(), player.level(), 0);
                return true;
            }
            if (species.equals("lightning_bolt")) pose.scale(.04F, .04F, .04F);
            if (species.equals("ender_dragon")) pose.scale(.24F, .35F, .24F);
            if ("split".equals(MimicAppearance.posture(display.tag)) && ("slime".equals(species) || "magma_cube".equals(species)))
                pose.scale(.65F, .65F, .65F);
            else if ("rest".equals(MimicAppearance.posture(display.tag))
                    && java.util.Set.of("cat","panda","camel","turtle").contains(species)) pose.scale(1F, .66F, 1F);
            if (display.proxy == null || display.proxy.level() != player.level()) {
                var type = MimicAppearance.type(display.tag);
                if (type == null || type == net.minecraft.world.entity.EntityType.PLAYER) return false;
                display.proxy = type.create(player.level());
                if (display.proxy == null) { display.failed = true; return false; }
                MimicAppearance.style(display.proxy, display.tag);
            }
            Entity proxy = display.proxy;
            proxy.setPos(player.position());
            proxy.xOld = player.xOld;
            proxy.yOld = player.yOld;
            proxy.zOld = player.zOld;
            proxy.tickCount = player.tickCount;
            proxy.yRotO = player.yRotO;
            proxy.xRotO = player.xRotO;
            proxy.setYRot(player.getYRot());
            proxy.setXRot(player.getXRot());
            if (proxy instanceof LivingEntity body) {
                body.yBodyRotO = player.yBodyRotO;
                body.yBodyRot = player.yBodyRot;
                body.yHeadRotO = player.yHeadRotO;
                body.yHeadRot = player.yHeadRot;
                body.hurtTime = player.hurtTime;
                if (display.lastTick != player.tickCount) {
                    display.lastTick = player.tickCount;
                    body.walkAnimation.update(player.walkAnimation.speed(), 1F);
                }
            }
            var renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(proxy);
            if (renderer == null) return false;
            renderer.render(proxy, player.getYRot(), event.getPartialTick(), pose, event.getMultiBufferSource(), event.getPackedLight());
            return true;
        } catch (RuntimeException failure) {
            display.failed = true;
            LogUtils.getLogger().warn("Mimic appearance could not be drawn; keeping player visible", failure);
            return false;
        } finally {
            pose.popPose();
        }
    }

    private static boolean renderBlock(BlockState state, BlockPos pos, RenderPlayerEvent.Pre event) {
        Minecraft game = Minecraft.getInstance();
        if (state.isAir() || state.getRenderShape() == RenderShape.INVISIBLE) return false;
        var dispatcher = game.getBlockRenderer();
        if (state.getRenderShape() == RenderShape.ENTITYBLOCK_ANIMATED) {
            dispatcher.renderSingleBlock(state, event.getPoseStack(), event.getMultiBufferSource(),
                event.getPackedLight(), OverlayTexture.NO_OVERLAY);
            return true;
        }
        int tint = game.getBlockColors().getColor(state, event.getEntity().level(), pos, 0);
        var consumer = event.getMultiBufferSource().getBuffer(ItemBlockRenderTypes.getRenderType(state, false));
        dispatcher.getModelRenderer().renderModel(event.getPoseStack().last(), consumer, state,
            dispatcher.getBlockModel(state), ((tint >> 16) & 255) / 255F, ((tint >> 8) & 255) / 255F,
            (tint & 255) / 255F, event.getPackedLight(), OverlayTexture.NO_OVERLAY);
        return true;
    }
}
