package com.whitecloud233.modid.omniparticles.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.whitecloud233.modid.omniparticles.Omniparticles;
import com.whitecloud233.modid.omniparticles.client.ui.MorphWheel;
import com.whitecloud233.modid.omniparticles.client.ui.TransferControls;
import com.whitecloud233.modid.omniparticles.forms.client.FormKeys;
import net.minecraft.network.chat.Component;
import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import com.whitecloud233.modid.omniparticles.network.OmniNetwork;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import java.util.LinkedHashMap;
import java.util.Map;

/** Turns remappable key transitions into intents. No game effects run here. */
@Mod.EventBusSubscriber(modid = Omniparticles.MODID, value = Dist.CLIENT)
public final class OmniInput {
    private static final String CATEGORY = "key.categories.omniparticles";
    private static final Map<String, Binding> BINDINGS = new LinkedHashMap<>();
    private static final KeyMapping WHEEL = new KeyMapping("key.omniparticles.wheel",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, CATEGORY);
    private static ClientPacketListener connection;
    private static long sequence;

    static {
        register("human", GLFW.GLFW_KEY_V, "become_human");
        register("restore", GLFW.GLFW_KEY_X, "restore");
        register("primary", GLFW.GLFW_KEY_H, "primary");
        register("secondary", GLFW.GLFW_KEY_J, "secondary");
    }

    private OmniInput() {}

    public static void register(String name, int defaultGlfw, String intent) {
        registerBinding(name, defaultGlfw, intent, null);
    }

    public static void registerLocal(String name, int defaultGlfw, Runnable action) {
        registerBinding(name, defaultGlfw, null, action);
    }

    private static void registerBinding(String name, int defaultGlfw, String intent, Runnable action) {
        if (!BINDINGS.containsKey(name)) {
            var key = new KeyMapping("key.omniparticles." + name, KeyConflictContext.IN_GAME,
                    InputConstants.Type.KEYSYM, defaultGlfw, CATEGORY);
            BINDINGS.put(name, new Binding(key, intent, action));
        }
    }

    public static boolean wheelKey(int code, int scanCode) {
        return WHEEL.matches(code, scanCode);
    }

    public static KeyMapping binding(String id) {
        var row = BINDINGS.get(id);
        return row == null ? null : row.key;
    }

    public static Component keyLabel(String id) {
        KeyMapping key = binding(id);
        return key == null ? Component.literal("?") : key.getTranslatedKeyMessage();
    }

    public static KeyMapping wheel() {
        return WHEEL;
    }

    public static boolean send(String intent, String arg, OmniIntents.Phase phase) {
        Minecraft game = Minecraft.getInstance();
        if (game.getConnection() == null || game.player == null || game.level == null) {
            return false;
        }
        if (game.getConnection() != connection) {
            connection = game.getConnection();
            sequence = 0L;
        }
        if (arg.isEmpty() && (intent.equals("primary") || intent.equals("secondary"))) {
            arg = com.whitecloud233.modid.omniparticles.study.client.StudyView.argument(intent);
        }
        OmniNetwork.sendIntent(game.level.dimension().location(), intent, arg, ++sequence, phase);
        return true;
    }

    @SubscribeEvent
    public static void clientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft game = Minecraft.getInstance();
        if (game.getConnection() == null) {
            connection = null;
        }
        boolean allowed = game.player != null && game.screen == null && game.isWindowActive();
        boolean open = drain(WHEEL);
        if (allowed && open) {
            game.setScreen(new MorphWheel());
            allowed = false;
        }
        for (Binding binding : BINDINGS.values()) {
            boolean clicked = drain(binding.key);
            boolean down = binding.key.isDown();
            if (!allowed) {
                binding.transferSession=0;
                binding.blocked |= down || binding.active;
                if (binding.active) {
                    send(binding.intent, "", OmniIntents.Phase.CANCEL);
                    binding.active = false;
                }
                continue;
            }
            if (binding.blocked) {
                if (!down) binding.blocked = false;
                continue;
            }
            boolean transferKey="primary".equals(binding.intent)||"secondary".equals(binding.intent);
            if(transferKey&&binding.transferSession!=0){
                if(!down){long s=binding.transferSession;binding.transferSession=0;TransferControls.finish(true,s);}continue;
            }
            if(transferKey&&TransferControls.travelling()){if(binding.active){send(binding.intent,"",OmniIntents.Phase.CANCEL);binding.active=false;}continue;}
            if(transferKey&&TransferControls.aiming()){
                if(binding.active){send(binding.intent,"",OmniIntents.Phase.CANCEL);binding.active=false;}
                if(clicked){long s=TransferControls.session();if(down)binding.transferSession=s;else TransferControls.finish(true,s);}continue;
            }
            if(clicked&&TransferControls.keyboardOpen(binding.intent)){if(down)binding.blocked=true;TransferControls.start();continue;}
            if (clicked && binding.action != null) {
                binding.action.run();
                if (game.screen != null) allowed = false;
                continue;
            }
            if (clicked && !binding.active) {
                binding.active = send(binding.intent, "", OmniIntents.Phase.PRESS);
            }
            if (!down && binding.active) {
                send(binding.intent, "", OmniIntents.Phase.RELEASE);
                binding.active = false;
            }
        }
    }

    private static boolean drain(KeyMapping key) {
        boolean clicked = false;
        while (key.consumeClick()) {
            clicked = true;
        }
        return clicked;
    }

    @Mod.EventBusSubscriber(modid = Omniparticles.MODID, value = Dist.CLIENT,
            bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {}

        @SubscribeEvent(priority = EventPriority.LOWEST)
        public static void registerMappings(RegisterKeyMappingsEvent event) {
            FormKeys.install();
            for(int i=0;i<3;i++) {
                final int slot=i;
                registerLocal("quick"+(i+1),GLFW.GLFW_KEY_UNKNOWN,()->MorphWheel.triggerPin(slot));
            }
            event.register(WHEEL);
            BINDINGS.values().forEach(binding -> event.register(binding.key));
        }
    }

    private static final class Binding {
        final KeyMapping key;
        final String intent;
        final Runnable action;
        boolean active, blocked;long transferSession;

        Binding(KeyMapping key, String intent, Runnable action) {
            this.key = key;
            this.intent = intent;
            this.action = action;
        }
    }
}
