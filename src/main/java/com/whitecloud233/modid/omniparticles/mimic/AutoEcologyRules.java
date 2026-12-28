package com.whitecloud233.modid.omniparticles.mimic;

import java.util.EnumMap;
import java.util.EnumSet;

/** Port of server/autoform/ecology.py. Durations are whole server ticks (20 per second). */
final class AutoEcologyRules {
    enum Rule {
        LAVA(0,16,"strider"), SPINES(0,12,"pufferfish"), DIVE(10,8,"dolphin","cod","salmon","tropicalfish"),
        WALL(10,6,"cave_spider"), SHELL(0,0,"shulker"), GLIDE(8,0,"phantom"), CAVERN(8,0,"bat"),
        SURROUNDED(0,60,"iron_golem"), TUNNEL(40,6,"silverfish"), DEMOLISH(80,6,"iron_golem"),
        SNOW_POUNCE(0,6,"fox"), SNOW_RUN(20,6,"polar_bear"), STALK(16,0,"cat","ocelot"), STORM(10,6,"breeze"),
        DESERT(50,4,"camel"), GALLOP(50,4,"horse");
        final int enter,leave;final String[] species;
        Rule(int enter,int leave,String... species){this.enter=enter;this.leave=leave;this.species=species;}
        boolean run(){return this==DESERT||this==GALLOP;}
    }
    interface Catalog<T> {T lookup(String species,boolean snowFox);}
    record Pick<T>(Rule rule,T look) {}
    record Facts(EnumSet<Rule> met,boolean narrow,boolean explicitDive){}
    private final EnumMap<Rule,Long> since=new EnumMap<>(Rule.class);
    private final EnumSet<Rule> spent=EnumSet.noneOf(Rule.class);
    // Only a successful paid entry consumes the event. A manual exit or UI interruption isn't
    // evidence that the player left the triggering environment.
    void paid(Rule rule){if(rule!=null)spent.add(rule);}
    void observe(Facts facts, boolean gated){if(gated)spent.retainAll(facts.met());else spent.clear();}
    private long last=-1;
    Rule active;
    void interrupted(){since.clear();}
    void commit(Rule r,long now){since.clear();active=r;last=now;}
    <T> Pick<T> choose(Facts f,long now,Catalog<T> known,boolean fishFirst) {
        var met=f.met();
        since.keySet().removeIf(r->!met.contains(r));
        for(var r:met)since.putIfAbsent(r,now);
        if(active==Rule.SHELL)since.remove(Rule.STALK);
        for(var r:Rule.values()){
            if(!met.contains(r))continue;
            int wait=r==active || r==Rule.TUNNEL&&f.narrow() || r==Rule.DIVE&&f.explicitDive()?0
                    :r.run()&&active!=null&&active.run()?16:r.enter;
            Long start=since.get(r); if(start==null||now-start<wait)continue;
            if(r==active){last=now;return null;}
            if(spent.contains(r))continue;
            for(int i=0;i<r.species.length;i++){
                String species=r.species[(i+(fishFirst&&r==Rule.DIVE?1:0))%r.species.length];
                T look=known.lookup(species,r==Rule.SNOW_POUNCE);
                if(look!=null)return new Pick<>(r,look);
            }
        }
        if(active!=null&&!met.contains(active)){
            if(active.run()){
                var opposite=active==Rule.DESERT?Rule.GALLOP:Rule.DESERT;
                if(met.contains(opposite)&&now-since.get(opposite)<16)return null;
            }
            if(last<0)last=now;
            if(now-last>=active.leave)return new Pick<>(null,null);
        }
        return null;
    }
}
