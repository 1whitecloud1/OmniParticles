package com.whitecloud233.modid.omniparticles.elements;

import com.whitecloud233.modid.omniparticles.combat.DiscreteLoadout;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.forms.BaseForm;
import com.whitecloud233.modid.omniparticles.growth.Growth;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Resolve both ingredients before a paid loadout can move the body or replace the existing pair. */
public final class LoadoutInfusion {
    private record Coat(String recipe, String pair) {}
    private static final Coat NONE = new Coat("", "");
    private LoadoutInfusion() {}
    public static void sample(ServerPlayer p,boolean shell){InfusionSampling.sample(p,shell);}
    static boolean maySample(ServerPlayer p,net.minecraft.world.level.block.state.BlockState state,String id){
        return com.whitecloud233.modid.omniparticles.settings.RoomRules.party(p)
                ||com.whitecloud233.modid.omniparticles.mimic.MimicBlockKinds.of(state).isEmpty()
                ||ElementLoadout.knownOrCarried(p,Element.materialFamily(id));
    }

    private static Coat resolve(ServerPlayer p, String recipe, boolean standalone) {
        if (recipe.equals("none")) return NONE;
        if (recipe.equals("free")) {
            String shell = BookInfusion.draft(p,true), core = BookInfusion.draft(p,false);
            if (shell.isEmpty() || core.isEmpty()) return null;
            return new Coat(standalone ? "free" : ElementLoadout.recipe(shell, core), shell + "|" + core);
        }
        var e = Element.byId(recipe).orElse(null);
        if (e == null || !recipe.equals(ElementLoadout.applied(p)) && !ElementLoadout.canEquip(p,e)) return null;
        return new Coat(recipe, ElementLoadout.presetPair(p,e));
    }

    public static boolean preflight(ServerPlayer p, String form, String recipe) {
        if (!Growth.enabled(p)) return true;
        var coat = resolve(p, recipe, false);
        if (coat == null) {
            p.displayClientMessage(Component.translatable("growth.omniparticles.materials"), true);
            return false;
        }
        return Growth.preflight(p, form, !coat.pair.isEmpty() && !coat.pair.equals(ElementLoadout.pair(p)));
    }

    static boolean standalone(ServerPlayer p, String recipe) {
        String current = MorphSessions.current(p).form();
        String form = BaseForm.byId(current) == null ? "human" : current;
        if (!preflight(p, form, recipe) || !DiscreteLoadout.prepareCoat(p)) return false;
        var coat = resolve(p, recipe, true);
        return coat != null && install(p, coat);
    }

    public static boolean apply(ServerPlayer p, String recipe) {
        var coat = resolve(p, recipe, false);
        if (coat != null) return install(p, coat);
        if (!Growth.enabled(p)) install(p, NONE); // legacy fallback only
        return false;
    }

    private static boolean install(ServerPlayer p, Coat coat) {
        if (coat.recipe.equals(ElementLoadout.applied(p)) && coat.pair.equals(ElementLoadout.pair(p))) return true;
        if (!ElementLoadout.changeApplied(p, coat.recipe, coat.pair)) return false;
        InfusionActions.reset(p);
        ElementPackets.changed(p);
        return true;
    }
}
