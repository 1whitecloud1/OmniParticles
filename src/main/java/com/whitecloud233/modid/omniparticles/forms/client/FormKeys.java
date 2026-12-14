package com.whitecloud233.modid.omniparticles.forms.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.whitecloud233.modid.omniparticles.Omniparticles;
import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.render.MorphRenderer;
import com.whitecloud233.modid.omniparticles.client.ui.MorphWheel;
import com.whitecloud233.modid.omniparticles.forms.BaseForm;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import com.whitecloud233.modid.omniparticles.forms.MovementIntent;
import com.whitecloud233.modid.omniparticles.forms.ParticleBoat;
import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/** Client key mapping and periodic held-state sampling; no gameplay decisions. */
@Mod.EventBusSubscriber(modid = Omniparticles.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class FormKeys {
    private static int sentBits;
    private static int since;
    private static boolean active;
    private static boolean installed;

    private FormKeys() {}

    public static void install() {
        if (installed) return;
        installed = true;
        Forms.bindClientState(ClientMorphs::current);
        Forms.bindClientGrowth(ClientGrowth::actual, ClientGrowth::compressed);
        OmniInput.register("cube", GLFW.GLFW_KEY_C, "become_cube");
        OmniInput.register("swarm", GLFW.GLFW_KEY_G, "become_swarm");
        OmniInput.register("puddle", GLFW.GLFW_KEY_P, "toggle_puddle");
        OmniInput.register("boat", GLFW.GLFW_KEY_B, "toggle_boat");
        OmniInput.register("size", GLFW.GLFW_KEY_Z, "cycle_size");
        OmniInput.register("posture", GLFW.GLFW_KEY_L, "posture");
        for (BaseForm form : BaseForm.values()) {
            if (form != BaseForm.HUMAN) {
                MorphWheel.register("forms", "omniparticles.form." + form.id(), "select_base_form", form.id());
            }
        }
        MorphWheel.register("forms", "omniparticles.form.boat", "toggle_boat", "");
        MorphWheel.register("forms", "omniparticles.forms.size_label", "cycle_size", "");
        MorphWheel.register("forms", "omniparticles.forms.boarding_label", "boat_boarding", "");
        MorphRenderer.register("boat", (event, state) -> event.getEntity().getVehicle() instanceof ParticleBoat
                || MorphRenderer.drawBase(event, state));
        MinecraftForge.EVENT_BUS.addListener(FormKeys::tick);
        MinecraftForge.EVENT_BUS.addListener(FormKeys::hold);
    }

    private static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null || mc.level == null) {
            active = false;
            sentBits = since = 0;
            return;
        }
        var state = ClientMorphs.current(player);
        boolean listening = !state.nativeBody(); // automatic animal and owned boat bodies also need bounded movement/UI intent.
        if (!listening && !active) return;
        int next = listening && mc.screen != null ? 64 : 0;
        if (listening && mc.screen == null && mc.isWindowActive() && !player.isPassenger()) {
            var options = mc.options;
            if (options.keyUp.isDown()) next |= MovementIntent.FORWARD;
            if (options.keyDown.isDown()) next |= MovementIntent.BACK;
            if (options.keyLeft.isDown()) next |= MovementIntent.LEFT;
            if (options.keyRight.isDown()) next |= MovementIntent.RIGHT;
            if (options.keyJump.isDown()) next |= MovementIntent.JUMP;
            if (options.keyShift.isDown()) next |= MovementIntent.SNEAK;
        }
        if (next != sentBits || listening && next != 0 && ++since >= 5) {
            OmniInput.send("motion", Integer.toString(next), OmniIntents.Phase.TAP);
            sentBits = next;
            since = 0;
        }
        active = listening;
    }

    private static void hold(MovementInputUpdateEvent event) {
        String style = ClientMorphs.current(event.getEntity()).style();
        if (!"squeeze".equals(style) && !"surf".equals(style)) return;
        var input = event.getInput();
        input.forwardImpulse = input.leftImpulse = 0;
        input.up = input.down = input.left = input.right = input.jumping = input.shiftKeyDown = false;
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Forms.boatType(), ParticleBoatRenderer::new);
    }
}
