package com.whitecloud233.modid.omniparticles.combat;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.animal.horse.Llama;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.npc.VillagerDataHolder;
import net.minecraft.world.entity.player.Player;

/** Server sample for the baked victim rig. Slots are the Bedrock appearance atlas ABI,
 * not Minecraft registry IDs, journal numbers or ordinal() values. No proxy is spawned. */
public final class MobParticleSpecies {
    public record Look(int tile, float scale, int tint) {}
    private static final int VARIANT_STRIDE = 256, BABY_TILE = VARIANT_STRIDE * 4096;
    private static final int[] ADDON_ACCENTS = {0x63dece,0x83bbff,0xc4a2ff,0xf4ba73,0x90de89,0xff909d,0x91d9f5};
    private MobParticleSpecies() {}

    public static Look sample(LivingEntity actor) {
        if (actor == null || actor instanceof Player) return null;
        var id = BuiltInRegistries.ENTITY_TYPE.getKey(actor.getType());
        String ns = id.getNamespace(), key = id.getPath();
        if (!ns.equals("minecraft")) {
            if (ns.equals("voxel_morph") || (ns.equals("omniparticles") && !key.equals("breeze")))
                return null; // Never steal or sample one of the mod's own effect actors.
            if (!ns.equals("omniparticles")) {
                int tint = addonTint(id.toString()); // Foreign subclasses must not select the vanilla parent rig.
                // Negative IDs request the observer's actual model/skin; this tint is only the safe no-mesh fallback.
                return new Look(-1 - tint, 1f, tint);
            }
        }
        int slot = slot(key);
        if (slot < 0) return null;
        float scale = actor.isBaby() ? babyScale(key, actor) : 0;
        int tile = slot + VARIANT_STRIDE * variant(actor) + (scale > 0 ? BABY_TILE : 0);
        return new Look(tile, scale > 0 ? scale : 1f, DeconstructColors.of(actor));
    }

    private static int addonTint(String id) {
        long n = 0;
        for (int i=0; i<id.length(); i++) n += (long)(i+1)*id.charAt(i);
        return ADDON_ACCENTS[(int)(n % ADDON_ACCENTS.length)];
    }

    public static boolean rainbow(LivingEntity actor) {
        return actor != null && actor.getType() == net.minecraft.world.entity.EntityType.SHEEP && named(actor, "jeb_");
    }

    private static boolean named(LivingEntity actor, String name) {
        var text = actor.getCustomName();
        return text != null && name.equals(text.getString());
    }

    // Bedrock entity_specs.BABY_SCALE / server.entity.sampling.juvenile_body.
    private static float babyScale(String key, LivingEntity actor) {
        return switch (key) {
            case "camel", "sniffer" -> .45f;
            case "dolphin" -> .65f;
            case "panda" -> .4f;
            case "rabbit" -> 2f/3f;
            case "turtle" -> .16f;
            case "horse", "donkey", "mule", "skeleton_horse" -> {
                // In 1.21 the inherited scale attribute and native age scale are independent.
                float s=actor.getAgeScale();
                yield s >= .5f && s <= 1f ? s : .5f;
            }
            case "axolotl","bee","cat","chicken","cow","drowned","fox","glow_squid",
                 "goat","hoglin","husk","llama","mooshroom","ocelot","pig","piglin",
                 "polar_bear","sheep","squid","strider","trader_llama","villager",
                 "wolf","zoglin","zombie","zombie_horse","zombified_piglin","zombie_villager" -> .5f;
            default -> 0; // No youth atlas for this key, even if a mod reports a baby.
        };
    }

    /** Maps actual Java variants into the authored Bedrock palette order (not always Java order). */
    private static int variant(LivingEntity actor) {
        if (actor instanceof Sheep a) return a.getColor().getId();
        if (actor instanceof Creeper a) return a.isPowered() ? 1 : 0;
        if (actor instanceof MushroomCow a) return a.getVariant() == MushroomCow.MushroomType.BROWN ? 1 : 0;
        if (actor instanceof Fox a) return a.getVariant() == Fox.Type.SNOW ? 1 : 0;
        if (actor instanceof Cat a) return switch(vanillaVariant(a.getVariant())) {
            case "black" -> 1; case "red" -> 2; case "siamese" -> 3; case "british_shorthair" -> 4;
            case "calico" -> 5; case "persian" -> 6; case "ragdoll" -> 7; case "tabby" -> 8;
            case "all_black" -> 9; case "jellie" -> 10; default -> 0;
        };
        if (actor instanceof Frog a) return switch(vanillaVariant(a.getVariant())) {
            case "warm" -> 1; case "cold" -> 2; default -> 0;
        };
        if (actor instanceof Axolotl a) return switch(a.getVariant().name()) {
            case "CYAN" -> 1; case "GOLD" -> 2; case "WILD" -> 3; case "BLUE" -> 4; default -> 0;
        };
        if (actor instanceof Rabbit a) return named(a,"Toast") ? 6 : switch(a.getVariant().name()) {
            case "WHITE" -> 1; case "BLACK" -> 2; case "WHITE_SPLOTCHED" -> 3; case "GOLD" -> 4;
            case "SALT" -> 5; default -> 0; // Bedrock cannot sample a separate native killer rabbit rig.
        };
        if (actor instanceof Panda a) return switch(a.getVariant().name()) {
            case "LAZY" -> 1; case "WORRIED" -> 2; case "PLAYFUL" -> 3; case "BROWN" -> 4;
            case "WEAK" -> 5; case "AGGRESSIVE" -> 6; default -> 0;
        };
        if (actor instanceof Parrot a) return switch(a.getVariant().name()) {
            case "BLUE" -> 1; case "GREEN" -> 2; case "YELLOW_BLUE" -> 3; case "GRAY" -> 4; default -> 0;
        };
        if (actor instanceof Horse a) return a.getVariant().getId() + 7*a.getMarkings().getId();
        if (actor instanceof Llama a) {
            int coat = switch(a.getVariant().name()) {case "WHITE" -> 1; case "BROWN" -> 2; case "GRAY" -> 3; default -> 0;};
            int strength=a.getStrength();
            return coat*5 + (strength>=1 && strength<=5 ? strength-1 : 0);
        }
        if (actor instanceof Goat a) return a.isScreamingGoat() ? 1 : 0;
        if (actor instanceof Pufferfish a) return Math.max(0,Math.min(2,a.getPuffState()));
        if (actor instanceof Slime a) return switch(a.getSize()) {case 1 -> 1; case 4 -> 2; default -> 0;};
        if (actor instanceof Shulker a) return a.getColor() == null ? 16 : 15 - a.getColor().getId();
        if (actor instanceof VillagerDataHolder a) return switch(BuiltInRegistries.VILLAGER_PROFESSION.getKey(a.getVillagerData().getProfession()).getPath()) {
            case "farmer" -> 1; case "fisherman" -> 2; case "shepherd" -> 3; case "fletcher" -> 4;
            case "librarian" -> 5; case "cartographer" -> 6; case "cleric" -> 7; case "armorer" -> 8;
            case "weaponsmith" -> 9; case "toolsmith" -> 10; case "butcher" -> 11; case "leatherworker" -> 12;
            case "mason" -> 13; case "nitwit" -> 14; default -> 0;
        };
        if (actor instanceof TropicalFish a) {
            int look=switch(a.getVariant().name()) {
                case "SUNSTREAK" -> 1; case "SNOOPER" -> 2; case "DASHER" -> 3; case "BRINELY" -> 4;
                case "SPOTTY" -> 5; case "FLOPPER" -> 6; case "STRIPEY" -> 7; case "GLITTER" -> 8;
                case "BLOCKFISH" -> 9; case "BETTY" -> 10; case "CLAYFISH" -> 11; default -> 0;
            };
            return 256*look + 16*a.getPatternColor().getId() + a.getBaseColor().getId();
        }
        // Use the source atlas's default appearance when no variant mapping is defined.
        return 0;
    }

    private static String vanillaVariant(Holder<?> variant) {
        return variant.unwrapKey().map(key -> key.location())
                .filter(id -> id.getNamespace().equals("minecraft")).map(id -> id.getPath()).orElse("");
    }

    // Native appearance.sample excludes stand/display assets, unknown vanilla types, and
    // synthetic journal-only forms (such as the illusioner). Java naming is normalized here.
    private static int slot(String key) {
        return switch(key) {
            case "pig" -> 0;
            case "cow" -> 1;
            case "mooshroom" -> 2;
            case "sheep" -> 3;
            case "chicken" -> 4;
            case "rabbit" -> 5;
            case "horse" -> 7;
            case "donkey" -> 8;
            case "mule" -> 9;
            case "skeleton_horse" -> 10;
            case "zombie_horse" -> 11;
            case "camel" -> 12;
            case "sniffer" -> 14;
            case "ocelot" -> 16;
            case "cat" -> 17;
            case "parrot" -> 18;
            case "bat" -> 19;
            case "squid" -> 20;
            case "glow_squid" -> 21;
            case "cod" -> 22;
            case "salmon" -> 23;
            case "tropical_fish" -> 24;
            case "pufferfish" -> 25;
            case "dolphin" -> 26;
            case "turtle" -> 27;
            case "axolotl" -> 28;
            case "tadpole" -> 29;
            case "frog" -> 30;
            case "allay" -> 32;
            case "villager" -> 35;
            case "wandering_trader" -> 36;
            case "snow_golem" -> 37;
            case "iron_golem" -> 38;
            case "wolf" -> 40;
            case "polar_bear" -> 41;
            case "panda" -> 42;
            case "llama" -> 43;
            case "trader_llama" -> 44;
            case "goat" -> 45;
            case "fox" -> 46;
            case "bee" -> 47;
            case "spider" -> 48;
            case "cave_spider" -> 49;
            case "enderman" -> 50;
            case "zombie" -> 51;
            case "husk" -> 52;
            case "drowned" -> 53;
            case "zombie_villager" -> 54;
            case "skeleton" -> 56;
            case "stray" -> 57;
            case "creeper" -> 60;
            case "slime" -> 61;
            case "silverfish" -> 62;
            case "endermite" -> 63;
            case "phantom" -> 64;
            case "strider" -> 65;
            case "piglin" -> 66;
            case "piglin_brute" -> 67;
            case "zombified_piglin" -> 68;
            case "hoglin" -> 69;
            case "zoglin" -> 70;
            case "ghast" -> 71;
            case "blaze" -> 72;
            case "magma_cube" -> 73;
            case "wither_skeleton" -> 74;
            case "shulker" -> 75;
            case "pillager" -> 76;
            case "vindicator" -> 77;
            case "evoker" -> 78;
            case "vex" -> 79;
            case "ravager" -> 80;
            case "witch" -> 81;
            case "breeze" -> 83;
            case "warden" -> 85;
            case "guardian" -> 86;
            case "elder_guardian" -> 87;
            case "wither" -> 88;
            case "ender_dragon" -> 89;
            default -> -1;
        };
    }
}
