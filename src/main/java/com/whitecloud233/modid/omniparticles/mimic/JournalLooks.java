package com.whitecloud233.modid.omniparticles.mimic;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import java.util.*;

/** Creates cosmetic descriptors only; never constructs/spawns a live mob on the server.
 * Java 1.20.1 does not have later Bedrock cow/chicken/pig/wolf climate coats. */
final class JournalLooks {
    private JournalLooks(){}
    private static final Map<String,List<CompoundTag>> CACHE=new HashMap<>();
    static List<CompoundTag> party(MimicDefinitions.Species d, RegistryAccess registries) {
        if (!d.present()) return List.of();
        // Paintings are data-pack entries on 1.21, not a single global registry.
        if ("painting".equals(d.id())) return List.copyOf(build(d, registries));
        return CACHE.computeIfAbsent(d.id(), k -> List.copyOf(build(d, registries)));
    }
    private static List<CompoundTag> build(MimicDefinitions.Species d, RegistryAccess registries){
        var base=MimicAppearance.make("entity",d.width(),d.height(),d.eye());
        base.putString("Species",d.id());base.putString("Type",d.type().toString());
        if(d.item()!=null){base.putString("VisualItem",d.item().toString());base.putBoolean("ItemSource",true);}
        if(d.id().equals("killer_rabbit"))base.putString("Coat","EVIL");
        if(d.id().equals("wither_skull_dangerous"))base.putBoolean("Dangerous",true);
        if(d.id().equals("item")&&!base.contains("VisualItem"))base.putString("VisualItem","minecraft:stone");
        var out=new ArrayList<CompoundTag>();
        switch(d.id()){
            case "sheep","shulker" -> {for(int i=d.id().equals("shulker")?-1:0;i<16;i++){var t=base.copy();t.putInt(d.id().equals("sheep")?"Wool":"Dye",i);out.add(t);}}
            case "cat","frog" -> {var ids=d.id().equals("cat")?List.of("white","black","red","siamese","british_shorthair","calico","persian","ragdoll","tabby","all_black","jellie"):List.of("temperate","warm","cold");
                for(String id:ids){var t=base.copy();t.putString(d.id().equals("cat")?"Cat":"Frog","minecraft:"+id);out.add(t);}}
            case "llama","trader_llama" -> {for(int n=1;n<=5;n++)for(String coat:List.of("CREAMY","WHITE","BROWN","GRAY")){var t=base.copy();t.putString("Coat",coat);t.putInt("Strength",n);out.add(t);}}
            case "horse" -> {for(var mark:net.minecraft.world.entity.animal.horse.Markings.values())for(var color:net.minecraft.world.entity.animal.horse.Variant.values()){
                var t=base.copy();t.putString("Coat",color.name());t.putString("Markings",mark.name());out.add(t);}}
            case "creeper" -> {for(int i=0;i<2;i++){var t=base.copy();t.putBoolean("Charged",i==1);out.add(t);}}
            case "slime","magma_cube","pufferfish" -> {for(int i=0;i<3;i++){var t=base.copy();t.putInt(d.id().equals("pufferfish")?"Puff":"Slime",d.id().equals("pufferfish")?i:1<<i);out.add(t);}}
            case "mooshroom","fox","rabbit","axolotl","parrot","panda","boat","chest_boat" -> {
                String[] values=switch(d.id()){
                    case "mooshroom"->new String[]{"RED","BROWN"};case "fox"->new String[]{"RED","SNOW"};
                    case "rabbit"->new String[]{"BROWN","WHITE","BLACK","WHITE_SPLOTCHED","GOLD","SALT"};
                    case "axolotl"->new String[]{"LUCY","CYAN","GOLD","WILD","BLUE"};
                    case "parrot"->new String[]{"RED_BLUE","BLUE","GREEN","YELLOW_BLUE","GRAY"};
                    case "panda"->new String[]{"NORMAL","LAZY","WORRIED","PLAYFUL","BROWN","WEAK","AGGRESSIVE"};
                    default->new String[]{"oak","spruce","birch","jungle","acacia","dark_oak","mangrove","bamboo","cherry"};};
                for(String v:values){var t=base.copy();t.putString(d.id().equals("panda")?"Gene":"Coat",v);out.add(t);}
            }
            case "falling_block" -> {for(var block:List.of(Blocks.SAND,Blocks.RED_SAND,Blocks.GRAVEL,Blocks.ANVIL)){var t=base.copy();t.put("VisualBlock",NbtUtils.writeBlockState(block.defaultBlockState()));out.add(t);}}
            case "painting" -> {for(var id:registries.registryOrThrow(Registries.PAINTING_VARIANT).keySet().stream().sorted().limit(64).toList()){var t=base.copy();t.putString("Painting",id.toString());out.add(t);}}
            case "villager","zombie_villager" -> {for(var id:BuiltInRegistries.VILLAGER_PROFESSION.keySet().stream().sorted().limit(64).toList()){var t=base.copy();t.putString("Profession",id.toString());out.add(t);}}
            default -> {}
        }
        if(out.isEmpty())out.add(base);
        return out;
    }
    /** Keep this display descriptor small enough for the existing 256-character journal slot.
     * The recipient resolves names, not the server's language or the server host's client. */
    static String label(CompoundTag tag,int i) {
        if (tag.contains("VisualBlock")) return translated(MimicAppearance.visualBlock(tag).getBlock().getDescriptionId(), i);
        if (tag.contains("VisualItem")) return translated(MimicAppearance.visualItem(tag).getDescriptionId(), i);
        if (tag.contains("Wool")) return "@color|" + DyeColor.byId(Math.floorMod(tag.getInt("Wool"),16)).getName();
        if (tag.contains("Charged")) return tag.getBoolean("Charged") ? "@look|charged" : "@look|normal";
        if (tag.contains("Puff")) return "@look|puff." + Math.min(2,Math.max(0,tag.getInt("Puff")));
        if (tag.contains("Slime")) return "@size|" + tag.getInt("Slime");
        for (String key : List.of("Cat","Frog","Gene","Coat","Profession","Painting","VillageType")) {
            if (!tag.contains(key)) continue;
            String value = tag.getString(key).toLowerCase(Locale.ROOT);
            String mark = tag.getString("Markings").toLowerCase(Locale.ROOT);
            String strength = tag.contains("Strength") ? Integer.toString(tag.getInt("Strength")) : "";
            String text = String.join("|", "@variant", key, value, mark, strength);
            return text.length() <= 256 ? text : fallback(i);
        }
        if (tag.contains("Dye")) return tag.getInt("Dye") == -1 ? "@look|original" : "@color|" + DyeColor.byId(tag.getInt("Dye")).getName();
        return fallback(i);
    }

    private static String translated(String key, int i) {
        return key.length() <= 250 ? "@name|" + key : fallback(i);
    }

    private static String fallback(int i) {
        return i == 0 ? "@look|default" : "@index|" + (i+1);
    }
}
