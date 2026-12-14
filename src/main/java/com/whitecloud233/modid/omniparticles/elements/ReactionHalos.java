package com.whitecloud233.modid.omniparticles.elements;

import com.whitecloud233.modid.omniparticles.combat.CombatRelations;
import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxWire;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

/** Original 26 proxy. The per-owner four-slot budget and stable tracked slots
 * put coexistence first while retaining the sample clock for moving targets. */
final class ReactionHalos {
    private static final int SLOT=0x5000, LIMIT=4;
    private static final float SCALE=.65f;
    private final Map<ServerPlayer,UUID[]> sent=new HashMap<>();
    private record Entry(LivingEntity actor,Element first,Element second,long marked,long expiry) {}

    void tick(ServerLevel level,ElementCombat.World world,long now) {
        var offers=new HashMap<ServerPlayer,ArrayList<Entry>>();
        for (var row:world.ledgers.entrySet()) {
            if(!(level.getEntity(row.getKey()) instanceof LivingEntity actor) || !actor.isAlive())continue;
            var line=row.getValue().visible(now*3);
            var slots=line.slots().stream().filter(s->level.getPlayerByUUID(s.owner())!=null).toList();
            if(slots.isEmpty())continue;
            ServerPlayer owner=null;
            for(int i=slots.size()-1;i>=0;i--) {
                if(level.getPlayerByUUID(slots.get(i).owner()) instanceof ServerPlayer p
                        && p.distanceToSqr(actor)<=400 && CombatRelations.eligible(p,actor,false)){
                    owner=p; break;
                }
            }
            if(owner==null)continue;
            long expiry=slots.stream().mapToLong(AuraLedger.Omen::expiry).max().orElse(now*3);
            offers.computeIfAbsent(owner,p->new ArrayList<>()).add(new Entry(actor,slots.get(0).element(),
                    slots.size()>1 ? slots.get(1).element() : null,line.lastMarked(),expiry));
        }
        for(var owner:java.util.List.copyOf(sent.keySet())) if(!offers.containsKey(owner)) {
            var live=sent.remove(owner);
            if(owner.serverLevel()==level && !owner.isRemoved())
                for(int i=0;i<LIMIT;i++)if(live[i]!=null) BedrockFxWire.stop(owner,SLOT+i);
        }
        for(var offer:offers.entrySet()) {
            ServerPlayer owner=offer.getKey();
            var picked=offer.getValue().stream().sorted(
                    Comparator.<Entry>comparingInt(v->v.second==null?1:0)
                    .thenComparing(Comparator.comparingLong(Entry::marked).reversed())
                    .thenComparingDouble(v->v.actor.distanceToSqr(owner))
                    .thenComparing(v->v.actor.getUUID())).limit(LIMIT).toList();
            var slots=sent.computeIfAbsent(owner,p->new UUID[LIMIT]);
            for(int i=0;i<LIMIT;i++) {
                if(slots[i]==null)continue;
                UUID was=slots[i];
                if(picked.stream().noneMatch(entry->entry.actor.getUUID().equals(was))) {
                    BedrockFxWire.stop(owner,SLOT+i); slots[i]=null;
                }
            }
            for(var entry:picked) {
                UUID uid=entry.actor.getUUID();
                int index=java.util.Arrays.asList(slots).indexOf(uid);
                if(index<0) index=java.util.Arrays.asList(slots).indexOf(null);
                if(index<0)continue;
                boolean exposed=world.status.exposed(entry.actor);
                int group=ReactionShader.coexist(entry.first,entry.second);
                double reach=(group>=0 ? (exposed?19:18) : (exposed?15:12))*SCALE/16d;
                double height=entry.actor.getBbHeight()*(1+headroom(entry.actor.getType()));
                var above=entry.actor.position().add(0,height+.3+reach,0);
                float remaining=(entry.expiry-now*3)/60f;
                if(BedrockFxWire.track(owner,SLOT+index,26,0,above,
                        new float[]{ReactionShader.code(entry.first),ReactionShader.code(entry.second),group,exposed?1:0},
                        new float[]{remaining,SCALE,0,0},new float[4],Math.min(.25f,remaining),true))slots[index]=uid;
            }
        }
    }

    private static double headroom(EntityType<?> type) {
        if(type==EntityType.HORSE || type==EntityType.SKELETON_HORSE || type==EntityType.ZOMBIE_HORSE)return .45;
        if(type==EntityType.MULE)return .4;
        if(type==EntityType.DONKEY)return .35;
        if(type==EntityType.CAMEL)return .25;
        if(type==EntityType.LLAMA || type==EntityType.TRADER_LLAMA)return .15;
        return 0;
    }
}
