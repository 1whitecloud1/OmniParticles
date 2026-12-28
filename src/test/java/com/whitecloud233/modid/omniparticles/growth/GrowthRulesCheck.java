package com.whitecloud233.modid.omniparticles.growth;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Standalone, JDK-only regression checks against the AddOn's catalog and orders. */
public final class GrowthRulesCheck {
    private static int checks;
    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
        checks++;
    }

    public static void main(String[] args) {
        check(Set.copyOf(GrowthRules.GOALS).size() == 21, "21 distinct basic goals");
        check(GrowthRules.BODIES.size() == 8, "8 paid bodies");
        for (String form : List.of("cube", "ball", "paper", "puddle")) check(GrowthRules.entry(form) == 4, form);
        for (String form : List.of("sand", "ribbon")) check(GrowthRules.entry(form) == 6, form);
        for (String form : List.of("swarm", "shell", "functional", "entity")) check(GrowthRules.entry(form) == 8, form);
        for (String form : List.of("human", "boat", "native")) check(GrowthRules.body(form, true, true, true) == 0, form);
        check(GrowthRules.body("puddle", false, true, false) == 8, "dry film added once");
        check(GrowthRules.body("puddle", true, true, true) == 4, "dry prepared relay");
        check(GrowthRules.body("cube", true, false, true) == 1, "minimum entry");
        check(GrowthRules.body("swarm", true, true, true) == 4, "dry not applied to swarm");
        check(GrowthRules.resize(2, 1) == 0 && GrowthRules.resize(.35f,.35f) == 0, "free return and pose");
        check(GrowthRules.resize(.35f,2) == 4 && GrowthRules.resize(1,.35f) == 4, "size fees");
        check(GrowthRules.COATING == 2 && GrowthRules.body("puddle", true, true, false) + GrowthRules.COATING == 8, "compound quote");
        String block = "block|minecraft:chest", mob = "entity|minecraft:sheep|3", boss = "entity|minecraft:wither|0";
        check(GrowthRules.validSlot(block) && GrowthRules.validSlot(mob) && GrowthRules.validSlot(boss), "catalog slots");
        check(GrowthRules.validSlot("entity|example:animal/bird|2147483647"), "exact Java variant");
        for (String bad : List.of("entity|minecraft:sheep|-1", "entity|minecraft:sheep|", "entity||0", "block|chest", "block|minecraft:chest|1", "boss", "cube,paper", "human"))
            check(!GrowthRules.validSlot(bad), "invalid slot " + bad);
        check(!GrowthRules.validMimic(mob,"block") && !GrowthRules.validMimic(block,"boss"), "kind must match target");
        check(GrowthRules.id(boss).equals("minecraft:wither") && GrowthRules.id(block).equals("minecraft:chest"), "evidence id");
        check(GrowthRules.mimic("human","human",block,"functional",true) == 6, "prepared workstation");
        check(GrowthRules.mimic(block,"block",block,"functional",true) == 4, "upgrade difference only");
        check(GrowthRules.mimic(block,"functional",block,"block",false) == 0, "downgrade");
        check(GrowthRules.mimic(mob,"entity",mob,"entity",true) == 0, "same look");
        check(GrowthRules.mimic(mob,"entity","entity|minecraft:sheep|4","entity",false) == 8, "variant change");
        check(GrowthRules.mimic(mob,"entity",boss,"boss",false) == 16 && GrowthRules.entry("large") == 12, "heavy rates");
        var slots = GrowthRules.swap(GrowthRules.DEFAULT_SLOTS, 1, mob);
        check(GrowthRules.swap(slots, 0, mob).equals(List.of(mob, "cube", "")), "swap not duplicate");
        check(GrowthRules.swap(slots, 1, "").equals(GrowthRules.DEFAULT_SLOTS), "remove");
        check(!GrowthRules.auto(false,true,100,0,100,25,6), "explicit consent");
        check(!GrowthRules.auto(true,false,100,0,100,25,6), "unprepared");
        check(GrowthRules.auto(true,true,0,200,0,25,0), "quiet slot probe");
        check(!GrowthRules.auto(true,true,199,200,100,25,6), "global cooldown");
        check(!GrowthRules.auto(true,true,200,200,30,25,6), "reserve protected");
        check(GrowthRules.auto(true,true,200,200,31,25,6), "exact reserve");
        check(GrowthRules.organs(Set.of("human", "cube", "ball")) == 1, "human not counted");
        check(GrowthRules.organs(Set.of("cube", "ball", "ribbon")) == 2, "second socket");
        check(GrowthRules.organs(Set.of("third")) == 3, "third socket");
        var known = new HashSet<>(Set.of("human", "cube"));
        known.addAll(GrowthRules.additions(known,"survey"));
        known.addAll(GrowthRules.additions(known,"decoy"));
        check(!known.contains("transfer") && !known.contains("survey"), "survey cannot be banked");
        check(GrowthRules.additions(known,"survey").equals(Set.of("transfer")), "later survey");
        check(GrowthRules.additions(Set.of("stone", "wall_hit"),"cobble").equals(Set.of("shell", "cannon", "cobble")), "shared hand-in");
        check(GrowthRules.additions(Set.of("cobble"),"wall_hit").contains("cannon"), "impact second");
        check(GrowthRules.additions(Set.of("cobble"),"stone").contains("shell"), "stone second");
        for (String last : List.of("plant", "flower", "leaf")) {
            var prior = new HashSet<>(Set.of("plant", "flower", "leaf"));
            prior.remove(last);
            check(GrowthRules.additions(prior,last).contains("swarm"), "swarm last " + last);
            check(!GrowthRules.additions(Set.of(),last).contains("swarm"), "swarm missing facts");
        }
        check(GrowthRules.material("minecraft:red_sand").equals("soil|red_sand"), "specific soil");
        check(GrowthRules.material("minecraft:cobbled_deepslate").equals("stone"), "stone family");
        check(GrowthRules.material("minecraft:white_tulip").equals("flower"), "flower family");
        check(GrowthRules.material("minecraft:birch_leaves").equals("leaf"), "leaves");
        check(GrowthRules.material("mod:birch_leaves").isEmpty() && !GrowthRules.plant("mod:wheat"), "vanilla evidence only");
        check(GrowthRules.plant("minecraft:wheat_seeds") && GrowthRules.plant("minecraft:oak_sapling"), "plant exhibit");
        check(GrowthRules.FLIGHT_PERIOD == 80 && GrowthRules.AUTO_INTERVAL == 200 && GrowthRules.RELAY_TICKS == 80, "20 TPS clocks");
        System.out.println("OMNI_GROWTH checks=" + checks + " result=PASS");
    }
}
