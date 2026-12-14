package com.whitecloud233.modid.omniparticles.elements;

import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

@net.neoforged.fml.common.EventBusSubscriber(modid = "omniparticles")
public final class ElementWheel {
    private ElementWheel() {}

    @SubscribeEvent
    public static void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            InfusionActions.install();
            OmniIntents.register("equip_element", ElementWheel::equip);
        });
    }

    private static void equip(ServerPlayer player, String arg, OmniIntents.Phase phase) {
        if (phase != OmniIntents.Phase.TAP || !player.isAlive()) return;
        if (arg.equals("free")) { BookInfusion.free(player);return; }
        if (arg.equals("clear")) {
            ElementLoadout.clear(player);
            com.whitecloud233.modid.omniparticles.combat.SpecialSkills.appliedMixture(player,false);
            InfusionActions.reset(player);
            ElementPackets.changed(player);
            player.displayClientMessage(Component.literal("已移除元素外皮与内核"), true);
            return;
        }

        if (arg.equals("sample_shell") || arg.equals("sample_core")) {
            InfusionSampling.sample(player, arg.equals("sample_shell"));
            return;
        }
        Element.byId(arg).ifPresent(element -> {
            if (!ElementLoadout.canEquip(player, element)) {
                player.displayClientMessage(Component.literal("需要携带配方材料：" + element.shell() + " + " + element.core()), true);
                return;
            }
            if(!com.whitecloud233.modid.omniparticles.combat.DiscreteLoadout.prepareCoat(player))return;
            ElementLoadout.equip(player,element);
            InfusionActions.reset(player);
            ElementPackets.changed(player);
            com.whitecloud233.modid.omniparticles.combat.SpecialSkills.appliedMixture(player,true);
            var variant = VariantNames.name(MorphSessions.current(player).form(), element);
            player.displayClientMessage(Component.literal("已装配：" + (variant.isEmpty() ? element.id() : variant)), true);
        });
    }
}
