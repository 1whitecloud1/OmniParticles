package com.whitecloud233.modid.omniparticles.mimic;

import com.whitecloud233.modid.omniparticles.Omniparticles;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegisterEvent;

import java.util.List;

/** Products, equipment and the actual bindable heart missing from 1.20.1. */
@Mod.EventBusSubscriber(modid = Omniparticles.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class MimicLaterItems {
    private static final List<String> METALS = List.of("copper", "iron", "golden", "diamond", "netherite");
    private static final Item[] ARMOR = new Item[METALS.size()];
    static Block heart;
    static Item scute;

    private MimicLaterItems() {}

    private static ResourceLocation id(String name) { return ResourceLocation.fromNamespaceAndPath(Omniparticles.MODID, name); }

    @SubscribeEvent public static void register(RegisterEvent event) {
        // The log's map colour reads AXIS, which is absent on this plain block.
        event.register(Registries.BLOCK, id("creaking_heart"), () -> heart =
                new Block(BlockBehaviour.Properties.copy(Blocks.DARK_OAK_LOG)
                        .mapColor(MapColor.COLOR_BROWN).lightLevel(state -> 7)));
        event.register(Registries.ITEM, id("creaking_heart"), () -> new BlockItem(heart, new Item.Properties()));
        event.register(Registries.ITEM, id("armadillo_scute"), () -> scute = new Item(new Item.Properties()));
        event.register(Registries.ITEM, items -> {
            for (int i = 0; i < METALS.size(); i++) {
                String metal = METALS.get(i);
                var properties = new Item.Properties().durability(64);
                if (metal.equals("netherite")) properties.fireResistant();
                ARMOR[i] = new Item(properties);
                items.register(id(metal + "_nautilus_armor"), ARMOR[i]);
            }
        });
    }

    /** Atlas material zero means bare shell, not the first equipped tier. */
    static int shellArmor(ItemStack item) {
        for (int i = 0; i < ARMOR.length; i++) if (item.is(ARMOR[i])) return i + 1;
        return 0;
    }

    @SubscribeEvent public static void contents(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.NATURAL_BLOCKS) event.accept(heart);
        if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) event.accept(scute);
        if (event.getTabKey() == CreativeModeTabs.COMBAT) for (var armor : ARMOR) event.accept(armor);
    }
}
