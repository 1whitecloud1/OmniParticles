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
    static String label(CompoundTag tag,int i){
        if(tag.contains("VisualBlock"))return MimicAppearance.visualBlock(tag).getBlock().getName().getString();
        if(tag.contains("VisualItem"))return MimicAppearance.visualItem(tag).getHoverName().getString();
        if(tag.contains("Wool"))return List.of("白","橙","品红","淡蓝","黄","黄绿","粉红","灰","淡灰","青","紫","蓝","棕","绿","红","黑").get(Math.floorMod(tag.getInt("Wool"),16));
        if(tag.contains("Charged"))return tag.getBoolean("Charged")?"高压":"普通";
        if(tag.contains("Puff"))return List.of("未膨胀","半膨胀","完全膨胀").get(Math.min(2,Math.max(0,tag.getInt("Puff"))));
        if(tag.contains("Slime"))return "体型 "+tag.getInt("Slime");
        for(String key:List.of("Cat","Frog","Gene","Coat","Profession","Painting","VillageType")){
            if(!tag.contains(key))continue;
            String val=tag.getString(key).replace("minecraft:","").toLowerCase(Locale.ROOT);
            String species=MimicAppearance.species(tag);
            var names=switch(species){
                case "cat" -> "white 白猫|black 黑白猫|red 橘猫|siamese 暹罗猫|british_shorthair 英国短毛猫|calico 三花猫|persian 波斯猫|ragdoll 布偶猫|tabby 虎斑猫|all_black 黑猫|jellie Jellie";
                case "frog" -> "temperate 温带|warm 暖带|cold 寒带";
                case "fox" -> "red 红狐|snow 雪狐";case "mooshroom"->"red 红色|brown 棕色";
                case "horse","llama","trader_llama"->"white 白色|creamy 奶油色|chestnut 栗色|brown 棕色|black 黑色|gray 灰色|dark_brown 深棕色";
                case "rabbit","killer_rabbit"->"brown 棕色|white 白色|black 黑色|white_splotched 白底黑斑|gold 金色|salt 灰褐色|evil 杀手兔";
                case "axolotl"->"lucy 粉色|cyan 青色|gold 金色|wild 棕色|blue 蓝色";
                case "parrot"->"red_blue 红蓝|blue 蓝色|green 绿色|yellow_blue 黄蓝|gray 灰色";
                case "panda"->"normal 普通|lazy 懒惰|worried 忧郁|playful 顽皮|brown 棕色|weak 虚弱|aggressive 好斗";
                case "boat","chest_boat"->"oak 橡木|spruce 云杉|birch 白桦|jungle 丛林|acacia 金合欢|dark_oak 深色橡木|mangrove 红树|bamboo 竹筏|cherry 樱花";
                default->"";};
            String text=val; for(var s:names.split("\\|"))if(s.startsWith(val+" ")){text=s.substring(val.length()+1);break;}
            if(tag.contains("Markings"))text+=switch(tag.getString("Markings")){case "WHITE"->"白袜";case "WHITE_FIELD"->"白斑";case "WHITE_DOTS"->"白点";case "BLACK_DOTS"->"黑点";default->"";};
            if(tag.contains("Strength"))text+=" · 力量"+tag.getInt("Strength");return text;
        }
        if(tag.contains("Dye"))return tag.getInt("Dye")==-1?"原色":DyeColor.byId(tag.getInt("Dye")).getName();
        return i==0?"默认":"变体 "+(i+1);
    }
}
