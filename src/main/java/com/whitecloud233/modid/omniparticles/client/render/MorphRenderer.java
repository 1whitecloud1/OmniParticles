package com.whitecloud233.modid.omniparticles.client.render;

import com.mojang.logging.LogUtils;
import com.whitecloud233.modid.omniparticles.Omniparticles;
import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.form.MorphState;
import com.whitecloud233.modid.omniparticles.form.GrainArmor;
import net.minecraft.world.entity.EquipmentSlot;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.ToIntFunction;
import java.util.function.BiPredicate;

/** One renderer owns replacement of the native model. No handler, no cancellation. */
@Mod.EventBusSubscriber(modid = Omniparticles.MODID, value = Dist.CLIENT)
public final class MorphRenderer {
    private static final Map<String, MorphDraw> CUSTOM = new HashMap<>();
    private static final Map<String, MorphDraw> BODY_SHADERS = new HashMap<>();
    private static final Map<Player, Long> BODY_DRAWS = new WeakHashMap<>();
    private static final ArrayList<ToIntFunction<Player>> TINTS = new ArrayList<>();
    private static final ArrayList<BiPredicate<Player,Integer>> GRAINS = new ArrayList<>();
    private static final Map<Player, String> LAST_DRAWN = new WeakHashMap<>();

    @FunctionalInterface
    public interface MorphDraw {
        boolean draw(RenderPlayerEvent.Pre event, MorphState state);
    }

    private MorphRenderer() {}

    public static void register(String form, MorphDraw draw) {
        CUSTOM.put(form, draw);
    }

    /** Only standard base bodies are eligible; driven projectiles/mimic/boat may own a different path. */
    public static void registerBodyShader(String form,MorphDraw draw) {
        BODY_SHADERS.put(form,draw);
    }

    public static long bodyShaderDraws(Player player) {return BODY_DRAWS.getOrDefault(player,0L);}


    public static void registerTint(ToIntFunction<Player> tint) {
        TINTS.add(tint);
    }

    public static void registerGrainFilter(BiPredicate<Player,Integer> shouldDraw) {
        GRAINS.add(shouldDraw);
    }

    public static boolean grainVisible(Player player, int grain) {
        for (int i=0; i<GRAINS.size(); i++) {
            if (!GRAINS.get(i).test(player, grain)) return false;
        }
        return true;
    }

    public static int armorColor(Player player, EquipmentSlot slot) {
        return GrainArmor.color(player, slot);
    }

    public static boolean drawBase(RenderPlayerEvent.Pre event, MorphState state) {
        return event.getEntity() instanceof AbstractClientPlayer player
                && PrimitiveGrains.draw(event, state, player, tint(player));
    }

    static int tint(Player player) {
        int tint = -1;
        for (ToIntFunction<Player> provider : TINTS) {
            int provided = provider.applyAsInt(player);
            if (provided >= 0) tint = provided & 0xffffff;
        }
        return tint;
    }

    public static String lastDrawn(Player player) {
        return LAST_DRAWN.getOrDefault(player, "native");
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void draw(RenderPlayerEvent.Pre event) {
        if (!(event.getEntity() instanceof AbstractClientPlayer player) || player.isSpectator()
                || player.isInvisible()) {
            return;
        }
        if (BodyRemains.suppress(player)) {
            event.setCanceled(true);
            return;
        }
        MorphState state = ClientMorphs.current(player);
        if (state.nativeBody()) {
            if(BodyCoatRenderer.drawNativeReturn(event,player)) {
                event.setCanceled(true);
                return;
            }
            if (Boolean.getBoolean("omniparticles.qa")) LAST_DRAWN.remove(player);
            return;
        }
        int tint = tint(player);
        MorphDraw draw = CUSTOM.get(state.form());
        float scale = Forms.effectiveScale(player, state);
        MorphState visual = scale == state.scale() ? state : new MorphState(state.form(),scale,state.style(),state.since());
        if(DisguiseRenderer.world(event,player,scale)) {
            event.setCanceled(true);return;
        }
        MorphDraw original=draw==null?BODY_SHADERS.get(visual.form()):null;
        boolean authored=original!=null&&original.draw(event,visual);
        if(authored&&Boolean.getBoolean("omniparticles.nativeQa"))BODY_DRAWS.merge(player,1L,Long::sum);
        boolean replaced = authored || (draw != null ? draw.draw(event, visual) : switch (visual.form()) {
            case "human" -> HumanGrains.draw(event, visual, player, tint);
            case "cube", "swarm", "puddle", "ribbon", "ball", "paper", "sand", "shell", "boat" ->
                    PrimitiveGrains.draw(event, visual, player, tint);
            default -> false;
        });
        if (replaced) {
            event.setCanceled(true);
            if (Boolean.getBoolean("omniparticles.qa")) {
                String prior = LAST_DRAWN.put(player, visual.form());
                if (!visual.form().equals(prior)) {
                    LogUtils.getLogger().info("OMNI_QA_DRAW form={} scale={} player={} topology={}",
                            visual.form(), visual.scale(), player.getScoreboardName(),
                            draw == null ? 1728 : "extension");
                }
            }
        }
    }
}
