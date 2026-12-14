package com.whitecloud233.modid.omniparticles.elements;

import java.util.HashSet;
import java.util.List;
import java.util.UUID;

/** Runs without Minecraft: java ...ElementRulesCheck */
public final class ElementRulesCheck {
    private static final UUID OWNER = new UUID(0L, 7L);
    public static void main(String[] args) {
        var reactions = new HashSet<Reaction>();
        var names = new HashSet<String>();
        int coexist = 0;
        for (var first : Element.values()) {
            for (var second : Element.values()) {
                var a = Reaction.of(first, second);
                expect(a.equals(Reaction.of(second, first)), "order-independent pair");
                if (a.isPresent() && reactions.add(a.get()) && a.get().coexist() > 0) coexist++;
            }
            for (var form : List.of("human","cube","ball","swarm","puddle","ribbon","paper","sand","shell"))
                names.add(VariantNames.name(form, first));
        }
        expect(reactions.size() == 15 && coexist == 4, "pair and coexist inventory");
        expect(names.size() == 54 && !names.contains(""), "54 stable non-empty variants");
        expect(Element.materialFamily("minecraft:oak_leaves").equals("leaves"), "map leaf family");
        expect(Element.materialFamily("elsewhere:oak_leaves").equals("elsewhere:oak_leaves"), "preserve mod namespace");

        var ledger = new AuraLedger();
        expect(ledger.contact(0, OWNER, Element.STORM).isEmpty(), "first hit only seeds");
        expect(ledger.active(0).equals(List.of(Element.STORM)), "seed");
        expect(ledger.contact(12, OWNER, Element.WATER).get(0).reaction() == Reaction.ELECTRO_CONDUCT, "pair classification");
        expect(ledger.active(12).equals(List.of(Element.STORM, Element.WATER)), "coexist commit");
        expect(ledger.contact(15, OWNER, Element.PULSE).isEmpty(), "shared ICD");
        var triple = ledger.contact(54, OWNER, Element.STEAM);
        expect(triple.equals(List.of(new AuraLedger.Trigger(Reaction.OVERLOAD_ARC, 1),
                new AuraLedger.Trigger(Reaction.FLASH_BOIL, .6f))), "higher-power-first ternary");
        expect(ledger.active(54).isEmpty(), "slots consumed before effect");
        expect(ledger.contact(54, OWNER, Element.STEAM).isEmpty(), "dedupe");
        expect(!ledger.expired(93) && ledger.expired(94), "ICD retention");
        ledger.contact(100, OWNER, Element.STEAM);
        expect(!ledger.active(399).isEmpty() && ledger.active(400).isEmpty(), "exact inclusive expiry boundary");
        var surplus = new Surplus(0, 0);
        expect(surplus.creditCombat(0, 1000, false) == 400, "combat hard cap");
        expect(surplus.creditCombat(19, 200, false) == 0, "window locked");
        expect(surplus.creditCombat(20, 1000, true) == 450, "burst cap after window");
        expect(surplus.stage() == 1 && surplus.requestedMultiplier() == 1.3f, "growth stage threshold");
        for (int tick = 1; tick <= 299; tick++) surplus.worldTick(tick, false);
        expect(surplus.balance() == 850, "grace");
        surplus.worldTick(300, true);
        expect(surplus.balance() == 850 && surplus.idle() == 299, "paused state no age");
        surplus.worldTick(310, false);
        expect(surplus.balance() == 838, "decay ten-tick phase");
        expect(new Surplus(9000, 0).requestedMultiplier() == 3.4f, "full special size");
        var shield=new Surplus(2472,0);
        expect(Math.abs(shield.defend(10,false)-6)<.001 && shield.balance()==2172,"stage-three shield and debit");
        var compact=new Surplus(1072,0);
        expect(Math.abs(compact.defend(10,true)-8)<.001 && compact.balance()==922,"compression reduces absorption ten percentage points");
        var ambient = new Surplus(1000,0);
        expect(ambient.creditAmbient(200,false)==71 && ambient.balance()==1071,"survival ambient cap");
        expect(ambient.creditAmbient(200,true)==200 && ambient.stage()==2,"party ambient can pass cap");
        var spread = new AuraLedger();
        expect(spread.seed(0,OWNER,Element.PULSE),"seed one aura");
        expect(!spread.seed(1,OWNER,Element.AMBER),"environment cannot override current aura");
        spread.spread(1,OWNER,Element.LANTERN);
        expect(spread.active(1).equals(List.of(Element.LANTERN)),"spore replaces single aura without reaction");
        spread.contact(50,OWNER,Element.STORM);
        spread.spread(90,OWNER,Element.AMBER);
        expect(spread.active(90).equals(List.of(Element.LANTERN,Element.STORM)),"spore does not replace coexist pair");
        System.out.println("OmniParticles P5 element catalog and aura checks passed");
    }
    private static void expect(boolean value, String check) {
        if (!value) throw new AssertionError(check);
    }
}
