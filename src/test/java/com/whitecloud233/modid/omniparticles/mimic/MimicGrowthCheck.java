package com.whitecloud233.modid.omniparticles.mimic;

import net.minecraft.nbt.CompoundTag;

/** Run with the Forge classpath and the production mimic manifest, without starting a game. */
public final class MimicGrowthCheck {
    private static CompoundTag animal(String id) {
        var tag = new CompoundTag();
        tag.putString("Form", "entity");
        tag.putString("Type", "minecraft:" + id);
        tag.putString("Species", id);
        return tag;
    }

    private static void check(boolean condition) {
        if (!condition) throw new AssertionError();
    }

    public static void main(String[] args) {
        var facade = new CompoundTag();
        var lower = new CompoundTag();
        lower.putString("Name", "minecraft:chest");
        facade.putString("Form", "block");
        facade.put("Lower", lower);
        facade.putBoolean("AppearanceOnly", true);
        check(MimicGrowth.target(facade).equals("block|minecraft:chest"));
        check(MimicGrowth.kind(facade).equals("block"));
        var chicken = animal("chicken");
        String original = MimicGrowth.target(chicken);
        check(original.equals("entity|minecraft:chicken|0"));
        chicken.putBoolean("Baby", true);
        chicken.putString("Pose", "rest");
        check(original.equals(MimicGrowth.target(chicken)) && MimicGrowth.kind(chicken).equals("entity"));
        var sheep = animal("sheep");
        sheep.putInt("Wool", 5);
        check(MimicGrowth.target(sheep).equals("entity|minecraft:sheep|5"));
        var fox = animal("fox");
        fox.putString("Coat", "SNOW");
        check(MimicGrowth.target(fox).equals("entity|minecraft:fox|1"));
        for (String id : new String[]{"sniffer", "ghast", "ravager", "iron_golem"}) {
            check(MimicGrowth.kind(animal(id)).equals("large"));
            check(MimicGrowth.drain(MimicDefinitions.species(id)) == 1);
        }
        for (String id : new String[]{"wither", "elder_guardian", "warden", "ender_dragon"}) {
            check(MimicGrowth.kind(animal(id)).equals("boss"));
            check(MimicGrowth.drain(MimicDefinitions.species(id)) == 2);
        }
        check(MimicGrowth.drain(MimicDefinitions.species("chicken")) == 0);
        check(MimicGrowth.kind(new CompoundTag()).isEmpty());
        System.out.println("MimicGrowthCheck passed");
    }
}
