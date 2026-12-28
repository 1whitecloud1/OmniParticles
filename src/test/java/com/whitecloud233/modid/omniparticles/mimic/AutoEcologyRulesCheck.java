package com.whitecloud233.modid.omniparticles.mimic;

import java.util.*;
import static com.whitecloud233.modid.omniparticles.mimic.AutoEcologyRules.Rule.*;
import com.whitecloud233.modid.omniparticles.mimic.AutoEcologyRules.Rule;
import com.whitecloud233.modid.omniparticles.mimic.AutoEcologyRules.Facts;

/** JDK-only tests against the 30 Hz source timing table (times below fixed at converted 20 TPS). */
public final class AutoEcologyRulesCheck {
    static int checks;
    static void ok(boolean x,String why){if(!x)throw new AssertionError(why);checks++;}
    static Facts facts(Rule... r){var set=EnumSet.noneOf(Rule.class);set.addAll(Arrays.asList(r));return new Facts(set,false,false);}
    static final AutoEcologyRules.Catalog<String> ALL=(key,snow)->snow?key+"/snow":key;
    static String pick(AutoEcologyRules c,Facts f,long t,AutoEcologyRules.Catalog<String> cat,boolean fish){var q=c.choose(f,t,cat,fish);
        return q==null?"unchanged":q.rule()==null?"human":q.look();}
    public static void main(String[] args){
        record Row(Rule rule,int entry,int exit,String look){}
        Row[] source={new Row(LAVA,0,16,"strider"),new Row(SPINES,0,12,"pufferfish"),new Row(DIVE,10,8,"dolphin"),
           new Row(WALL,10,6,"cave_spider"),new Row(SHELL,0,0,"shulker"),new Row(GLIDE,8,0,"phantom"),new Row(CAVERN,8,0,"bat"),
           new Row(SURROUNDED,0,60,"iron_golem"),new Row(TUNNEL,40,6,"silverfish"),new Row(DEMOLISH,80,6,"iron_golem"),
           new Row(SNOW_POUNCE,0,6,"fox/snow"),new Row(SNOW_RUN,20,6,"polar_bear"),new Row(STALK,16,0,"cat"),new Row(STORM,10,6,"breeze"),
           new Row(DESERT,50,4,"camel"),new Row(GALLOP,50,4,"horse")};
        ok(source.length==Rule.values().length,"rules");
        for(var e:source){
            var c=new AutoEcologyRules();var fact=facts(e.rule);
            for(int i=0;i<e.entry;i++)ok(pick(c,fact,i,ALL,false).equals("unchanged"),e.rule+" premature: "+i);
            ok(pick(c,fact,e.entry,ALL,false).equals(e.look),e.rule+" commit");
            c.commit(e.rule,e.entry);
            ok(pick(c,fact,e.entry+50,ALL,false).equals("unchanged"),"refresh "+e.rule);
            for(int i=1;i<e.exit;i++)ok(pick(c,facts(),e.entry+50+i,ALL,false).equals("unchanged"),"premature return "+e.rule);
            ok(pick(c,facts(),e.entry+50+Math.max(1,e.exit),ALL,false).equals("human"),e.rule+" release");
            var locked=new AutoEcologyRules();
            pick(locked,fact,0,(key,snow)->null,false);
            ok(pick(locked,fact,100,(key,snow)->null,false).equals("unchanged"),e.rule+" locked");
        }
        var dive=new Facts(EnumSet.of(DIVE),false,true);
        for(String fish:List.of("dolphin","cod","salmon","tropicalfish"))ok(pick(new AutoEcologyRules(),dive,0,
                (k,snow)->k.equals(fish)?k:null,false).equals(fish),"dive fallback "+fish);
        ok(pick(new AutoEcologyRules(),dive,0,ALL,true).equals("cod"),"prefer fish");
        ok(pick(new AutoEcologyRules(),new Facts(EnumSet.of(TUNNEL),true,false),0,ALL,false).equals("silverfish"),"narrow bypass");
        var pair=facts(LAVA,SURROUNDED);
        ok(pick(new AutoEcologyRules(),pair,0,ALL,false).equals("strider"),"priority");
        ok(pick(new AutoEcologyRules(),pair,0,(k,snow)->k.equals("strider")?null:k,false).equals("iron_golem"),"locked high skips to known low");
        var cross=new AutoEcologyRules();cross.commit(GALLOP,0);for(int i=0;i<16;i++)ok(pick(cross,facts(DESERT),i,ALL,false).equals("unchanged"),"biome boundary "+i);
        ok(pick(cross,facts(DESERT),16,ALL,false).equals("camel"),"0.8s boundary");
        var spaced=new AutoEcologyRules();pick(spaced,facts(GALLOP),0,ALL,false);pick(spaced,facts(),35,ALL,false);
        ok(pick(spaced,facts(GALLOP),50,ALL,false).equals("unchanged"),"missing observations reset dwell");
        ok(pick(spaced,facts(GALLOP),100,ALL,false).equals("horse"),"full uninterrupted dwell");
        var guard=new AutoEcologyRules();guard.commit(SHELL,0);
        pick(guard,facts(STALK,SHELL),20,ALL,false);
        ok(pick(guard,facts(STALK),31,ALL,false).equals("human"),"after shell must reacquire dark crouch");
        guard.commit(null,31);
        ok(pick(guard,facts(STALK),32,ALL,false).equals("unchanged"),"no old shell dwell");
        ok(pick(guard,facts(STALK),48,ALL,false).equals("cat"),"fresh crouch");
        var interrupted=new AutoEcologyRules();pick(interrupted,facts(STALK),0,ALL,false);interrupted.interrupted();
        ok(pick(interrupted,facts(STALK),20,ALL,false).equals("unchanged"),"open GUI clears dwell");
        var paid=new AutoEcologyRules();
        paid.observe(pair,true);
        ok(pick(paid,pair,0,ALL,false).equals("strider"),"first environment eligible");
        ok(pick(paid,pair,8,ALL,false).equals("strider"),"failed entry consumes no event");
        paid.commit(LAVA,8);paid.paid(LAVA);
        ok(pick(paid,pair,10,ALL,false).equals("unchanged"),"paid active environment keeps priority");
        paid.commit(null,20);paid.interrupted();paid.observe(pair,true);
        ok(pick(paid,pair,300,ALL,false).equals("iron_golem"),"same paid event skipped, other event still eligible");
        paid.observe(facts(SURROUNDED),true);paid.observe(pair,true);
        ok(pick(paid,pair,304,ALL,false).equals("strider"),"observed exit rearms paid event");
        paid.paid(LAVA);paid.observe(pair,false);
        ok(pick(paid,pair,306,ALL,false).equals("strider"),"legacy and party bypass paid-event gate");
        System.out.println("OMNI_AUTO_ECOLOGY_RULES checks="+checks+" sourceRules="+source.length+" result=PASS");
    }
}
