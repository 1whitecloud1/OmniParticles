package com.whitecloud233.modid.omniparticles.combat;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Sheep;

/** Bedrock entity_specs.py body tones as sampled by assimilation/appearance.py.
 * Java names are normalized below, and unknown add-on IDs keep the source tint rule. */
final class DeconstructColors {
    static final int INITIAL=0xbb98ff;
    private static final int[] DYES={0xf0f0f0,0xff7c22,0xcc51c6,0x58c7fc,0xffe737,0x88dd2a,0xff86aa,0x545862,
            0xa8afae,0x20acb6,0x9940e1,0x455ee3,0x9c6240,0x70a33a,0xf3323d,0x393541};
    private static final int[] ADDON={0x63dece,0x83bbff,0xc4a2ff,0xf4ba73,0x90de89,0xff909d,0x91d9f5};
    private DeconstructColors() {}

    static int of(LivingEntity actor) {
        if(actor instanceof Sheep sheep) return DYES[sheep.getColor().getId()];
        var id=BuiltInRegistries.ENTITY_TYPE.getKey(actor.getType());
        if(!id.getNamespace().equals("minecraft") && !id.getNamespace().equals("omniparticles")) {
            String key=id.toString();
            long sum=0;
            for(int i=0;i<key.length();i++) sum+=(long)(i+1)*key.charAt(i);
            return ADDON[(int)(sum%ADDON.length)];
        }
        String key=switch(id.getPath()) {
            case "tropical_fish" -> "tropicalfish";
            case "zombified_piglin" -> "zombie_piglin";
            default -> id.getPath();
        };
        return switch(key) {
            case "pig" -> 0xd98898;
            case "cow" -> 0x685044;
            case "mooshroom" -> 0xab423d;
            case "sheep" -> 0xeeeeea;
            case "chicken" -> 0xe9e7dc;
            case "rabbit" -> 0xac826b;
            case "horse" -> 0xad7452;
            case "donkey" -> 0x777464;
            case "mule" -> 0x864d3a;
            case "skeleton_horse" -> 0xe1ded1;
            case "zombie_horse" -> 0x627343;
            case "camel" -> 0xd6a469;
            case "camel_husk" -> 0xb5a679;
            case "sniffer" -> 0xa7474a;
            case "armadillo" -> 0xb77d65;
            case "ocelot" -> 0xd4a956;
            case "cat" -> 0xd89654;
            case "parrot" -> 0xd84255;
            case "bat" -> 0x5b4a58;
            case "squid" -> 0x405369;
            case "glow_squid" -> 0x19746f;
            case "cod" -> 0xb29869;
            case "salmon" -> 0xc8716b;
            case "tropicalfish" -> 0xec9050;
            case "pufferfish" -> 0xe5bc66;
            case "dolphin" -> 0x8398ab;
            case "turtle" -> 0x587b42;
            case "axolotl" -> 0xe688a8;
            case "tadpole" -> 0x51413e;
            case "frog" -> 0xcb9059;
            case "nautilus" -> 0xeee1b3;
            case "allay" -> 0x68cbed;
            case "happy_ghast" -> 0xf2eadb;
            case "villager" -> 0x98724f;
            case "wandering_trader" -> 0x3c538d;
            case "snow_golem" -> 0xe8eff3;
            case "iron_golem" -> 0xc9c3ab;
            case "copper_golem" -> 0xcc825b;
            case "wolf" -> 0xb9b6aa;
            case "polar_bear" -> 0xede8d5;
            case "panda" -> 0xe9e5d9;
            case "llama" -> 0xc6a27f;
            case "trader_llama" -> 0xdbbea0;
            case "goat" -> 0xdfd5ba;
            case "fox" -> 0xca6743;
            case "bee" -> 0xedb543;
            case "spider" -> 0x4f4148;
            case "cave_spider" -> 0x305864;
            case "enderman" -> 0x2c2439;
            case "zombie" -> 0x678350;
            case "husk" -> 0xb79865;
            case "drowned" -> 0x3b7374;
            case "zombie_villager" -> 0x668350;
            case "zombie_nautilus" -> 0x637e60;
            case "skeleton" -> 0xdad8c7;
            case "stray" -> 0xc4d3d3;
            case "bogged" -> 0x858b6a;
            case "parched" -> 0xcbb688;
            case "creeper" -> 0x719841;
            case "slime" -> 0x7eb84f;
            case "silverfish" -> 0xa1a0a7;
            case "endermite" -> 0x514059;
            case "phantom" -> 0x384c76;
            case "strider" -> 0xbf594f;
            case "piglin" -> 0xc98c7d;
            case "piglin_brute" -> 0xba8273;
            case "zombie_piglin" -> 0xac7a72;
            case "hoglin" -> 0x9f654a;
            case "zoglin" -> 0x7b7d55;
            case "ghast" -> 0xdbd8d1;
            case "blaze" -> 0xe5a33c;
            case "magma_cube" -> 0x4f2c32;
            case "wither_skeleton" -> 0x484650;
            case "shulker" -> 0xa87eae;
            case "pillager" -> 0x8a8981;
            case "vindicator" -> 0xa0a097;
            case "evoker" -> 0x514951;
            case "vex" -> 0xa6b8ca;
            case "ravager" -> 0x6b7477;
            case "witch" -> 0x6d527a;
            case "breeze" -> 0x80b8bb;
            case "creaking" -> 0x817972;
            case "warden" -> 0x29434d;
            case "guardian" -> 0x699483;
            case "elder_guardian" -> 0xb9b9a9;
            case "wither" -> 0x3d3746;
            case "ender_dragon" -> 0x382d4b;
            default -> 0xb198bb;
        };
    }
}
