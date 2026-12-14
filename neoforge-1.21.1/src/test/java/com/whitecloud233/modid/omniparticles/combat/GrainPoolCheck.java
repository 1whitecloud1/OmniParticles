package com.whitecloud233.modid.omniparticles.combat;

import java.util.BitSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/** Standalone JDK 17 regression for the same pool the server borrows from. */
public final class GrainPoolCheck {
    private static int checks;

    private static void check(boolean condition) {
        if (!condition) throw new AssertionError("Failed grain check " + (checks + 1));
        checks++;
    }

    private static void socketsAndWounds() {
        GrainPool pool = new GrainPool();
        var wings = new BitSet();
        wings.set(100,244);
        pool.attach("wings",wings);
        check(pool.socketCells("wings")==144 && pool.available()==1584);
        check(pool.take("tether",160,new int[]{100,101,102,103}));
        check(pool.socketCells("wings")==144 && pool.available()==1424);
        var wound = pool.wounds(4,new int[]{100,101,400,401});
        check(wound.lost().cardinality()==4 && wound.lost().get(100) && !wound.restored().get(100));
        check(pool.socketCells("wings")==142 && pool.available()==1422);
        pool.detach("wings");
        check(pool.available()==1564);
        check(pool.wounds(0,null).restored().cardinality()==4 && pool.available()==1568);
        pool.release("tether");
        check(pool.available()==1728 && pool.empty());
        check(pool.takeRegion("decoy",new int[]{3,3,1,19},3)==3);
        check(pool.take("ray",1,new int[]{1,19,30}) && pool.hidden().get(30));
        pool.release("decoy");
        check(pool.available()==1727 && pool.hidden().cardinality()==1);
    }

    private static void organSlots() {
        OrganSlots feathers=new OrganSlots(12,0);
        OrganSlots prisms=new OrganSlots(6,0);
        check(feathers.take(3,1)==7 && feathers.count()==9 && prisms.count()==6);
        int taken=prisms.take(3,2);
        prisms.advance(6,taken,false,20,12);
        check(prisms.count()==3);
        prisms.give(taken);
        check(prisms.count()==6 && feathers.count()==9);
        prisms.advance(9,0,false,35,12);
        check(prisms.count()==7 && prisms.maximum()==9);
        prisms.advance(6,0,false,40,12);
        check(prisms.count()==6 && prisms.maximum()==6);
    }

    public static void main(String[] args) {
        GrainPool pool = new GrainPool();
        check(pool.available() == 1728);
        check(!pool.take("", 240));
        check(!pool.take("invalid", -1));
        check(!pool.take("invalid", Integer.MAX_VALUE));
        check(pool.take("wings", 144));
        check(pool.take("halo", 72));
        check(pool.take("claw", 144));
        check(pool.available() == 1368);
        check(pool.take("core", 240));
        check(pool.take("core", 240));
        check(!pool.take("core", 241));
        check(pool.available() == 1128);
        check(pool.take("wrap", 500));
        check(!pool.take("beyond", 629));
        check(pool.take("surplus", 628));
        check(pool.available() == 0);
        pool.release("core");
        pool.release("core");
        check(pool.available() == 240);
        check(pool.take("whole-gap", 240));
        for (String id : new String[] {"wings", "wrap", "surplus", "claw", "whole-gap", "halo"})
            pool.release(id);
        check(pool.empty() && pool.available() == 1728);
        socketsAndWounds();
        organSlots();
        Random random = new Random(0x2D0043);
        Map<String, Integer> model = new HashMap<>();
        int remaining = 1728;
        for (int i = 0; i < 12000; i++) {
            String key = "use:" + random.nextInt(26);
            if (random.nextInt(3) != 0) {
                int amount = random.nextInt(601);
                boolean correct = model.containsKey(key)
                        ? model.get(key) == amount : amount > 0 && amount <= remaining;
                check(pool.take(key, amount) == correct);
                if (correct && model.putIfAbsent(key, amount) == null) remaining -= amount;
            } else {
                pool.release(key);
                remaining += model.getOrDefault(key, 0);
                model.remove(key);
            }
            check(pool.available() == remaining && pool.empty() == model.isEmpty());
        }
        System.out.println("GrainPoolCheck OK: " + checks + " checks");
    }
}
