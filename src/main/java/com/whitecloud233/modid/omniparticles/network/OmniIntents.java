package com.whitecloud233.modid.omniparticles.network;

import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.regex.Pattern;

/** Validates client intents and releases the handler that originally claimed each press. */
public final class OmniIntents {
    public enum Phase { TAP, PRESS, RELEASE, CANCEL }

    @FunctionalInterface
    public interface Handler {
        void handle(ServerPlayer player, String argument, Phase phase);
    }

    @FunctionalInterface
    public interface ActionHandler {
        boolean handle(ServerPlayer player, String argument, Phase phase);
    }

    private static final Pattern ID = Pattern.compile("[a-z][a-z0-9_./:-]{0,47}");
    private static final Pattern STUDY = Pattern.compile("[a-z0-9_./:|\\-]{0,64}");
    private static final Pattern ARGUMENT = Pattern.compile("[a-z0-9_./:-]{0,64}");
    private static final Map<String, Handler> HANDLERS = new HashMap<>();
    private static final Map<String, Map<String, Handler>> FORMS = new HashMap<>();
    private static final Map<String, ArrayList<ActionHandler>> ACTIONS = new HashMap<>();
    private static final Map<ServerPlayer, Presses> CLIENTS = new WeakHashMap<>();

    private OmniIntents() {}

    public static void install() {
        register("select_form", (player, arg, phase) -> {
            if ((phase == Phase.PRESS || phase == Phase.TAP) && ("human".equals(arg) || "native".equals(arg))) {
                select(player, arg, 1f, "");
            }
        });
        register("become_human", (player, arg, phase) -> {
            if (phase == Phase.PRESS || phase == Phase.TAP) {
                select(player, "human", MorphSessions.current(player).scale(), "");
            }
        });
        register("restore", (player, arg, phase) -> {
            if (phase == Phase.PRESS || phase == Phase.TAP) {
                select(player, "native", 1f, "");
            }
        });
    }

    private static void select(ServerPlayer player, String form, float size, String style) {
        if (!MorphSessions.transition(player, form, size, style)) {
            player.displayClientMessage(Component.translatable("omniparticles.reason.blocked"), true);
        }
    }

    public static void register(String key, Handler handler) {
        HANDLERS.put(key, handler);
    }

    public static void registerForm(String form, String key, Handler handler) {
        FORMS.computeIfAbsent(form, k -> new HashMap<>()).put(key, handler);
    }

    public static void registerAction(String key, ActionHandler handler) {
        ACTIONS.computeIfAbsent(key, k -> new ArrayList<>()).add(handler);
    }

    static void accept(ServerPlayer player, ResourceLocation dimension, String key, String argument,
                       long sequence, Phase phase) {
        if (sequence <= 0 || !player.serverLevel().dimension().location().equals(dimension)
                || !ID.matcher(key).matches() || !(key.equals("study") ? STUDY : ARGUMENT).matcher(argument).matches()) {
            return;
        }
        Presses row = CLIENTS.computeIfAbsent(player, p -> new Presses());
        if (sequence <= row.sequence) {
            return;
        }
        row.sequence = sequence;
        if (phase == Phase.RELEASE || phase == Phase.CANCEL) {
            Held selected = row.held.remove(key);
            if (selected != null) {
                selected.handler.handle(player, selected.argument, phase);
            }
            return;
        }
        if (!player.isAlive() || player.isSpectator() || player.isRemoved()) {
            return;
        }
        long now = player.serverLevel().getGameTime();
        if (row.window < 0 || now - row.window >= 20 || now < row.window) {
            row.window = now;
            row.count = 0;
        }
        if (++row.count > 32) {
            return;
        }
        if (phase == Phase.PRESS && (row.held.containsKey(key) || row.held.size() >= 16)) {
            return;
        }
        Handler selected = dispatch(player, key, argument, phase);
        if (selected != null && phase == Phase.PRESS) {
            row.held.put(key, new Held(argument, selected));
        }
    }

    private static Handler dispatch(ServerPlayer player, String key, String argument, Phase phase) {
        ArrayList<ActionHandler> actions = ACTIONS.get(key);
        if (actions != null) {
            for (ActionHandler action : actions) {
                if (action.handle(player, argument, phase)) {
                    return (p, a, h) -> action.handle(p, a, h);
                }
            }
        }
        Map<String, Handler> form = FORMS.get(MorphSessions.current(player).form());
        Handler handler = form == null ? null : form.get(key);
        if (handler == null) {
            handler = HANDLERS.get(key);
        }
        if (handler != null) {
            handler.handle(player, argument, phase);
        }
        return handler;
    }

    public static boolean holdingAction(ServerPlayer player) {
        Presses row = CLIENTS.get(player);
        return row != null && (row.held.containsKey("primary") || row.held.containsKey("secondary"));
    }

    public static void cancelHeld(ServerPlayer player) {
        Presses row = CLIENTS.get(player);
        if (row != null) {
            var entries = new ArrayList<>(row.held.values());
            row.held.clear();
            for (Held pressed : entries) {
                pressed.handler.handle(player, pressed.argument, Phase.CANCEL);
            }
        }
    }

    public static void newContext(ServerPlayer player) {
        cancelHeld(player);
        Presses row = CLIENTS.get(player);
        if (row != null) {
            row.window = -1;
        }
    }

    public static void disconnected(ServerPlayer player) {
        cancelHeld(player);
        CLIENTS.remove(player);
    }

    private record Held(String argument, Handler handler) {}

    private static final class Presses {
        private final Map<String, Held> held = new HashMap<>();
        private long sequence;
        private long window = -1;
        private int count;
    }
}
