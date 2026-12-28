package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.elements.ElementSurplus;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import static com.whitecloud233.modid.omniparticles.combat.MobParticleScene.*;

/** WorldBodies/stability/debris: the native target remains responsible for its AI, collision,
 * health and drops. Clients independently replace only the visual of a confirmed victim. */
@Mod.EventBusSubscriber(modid="omniparticles")
public final class Assimilation {
    static final Set<String> FORMS=Set.copyOf(com.whitecloud233.modid.omniparticles.forms.BaseForm.IDS);
    private static final int MAX_LIVE=32, MAX_PILES=16;
    private static final Map<ServerLevel,Room> LEVELS=new IdentityHashMap<>();
    private Assimilation(){}
    static boolean micro(ServerPlayer p){return !p.isSpectator()&&p.isAlive()&&FORMS.contains(MorphSessions.current(p).form());}
    static boolean marked(ServerLevel level,LivingEntity mob){var r=LEVELS.get(level);return r!=null&&r.live.containsKey(mob.getUUID());}
    private static final class Body {
        final LivingEntity actor;
        final Set<UUID> sampled = new HashSet<>();
        final int tier;
        final MobParticleSpecies.Look look;
        final float sourceWidth,sourceHeight;
        boolean rainbow;
        ServerPlayer owner;
        int mode,layers,lastPose;
        long born,until,hit=-1000,beam=-1000,gather=-1;
        float power,guard,loss,yaw,width,height;
        Vec3 pos,impulse=Vec3.ZERO,contact,via;
        double floor;
        boolean reward;
        Body(ServerPlayer owner,LivingEntity a,MobParticleSpecies.Look look,long now) {
            this.owner=owner; actor=a;this.look=look;rainbow=MobParticleSpecies.rainbow(a);
            String key=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()).getPath();
            String sourceKey=switch(key){case "tropical_fish"->"tropicalfish";case "zombified_piglin"->"zombie_piglin";default->key;};
            var spec=look.tile()<0?null:com.whitecloud233.modid.omniparticles.mimic.MimicDefinitions.species(sourceKey);
            sourceWidth=spec==null?a.getBbWidth():spec.width();sourceHeight=spec==null?a.getBbHeight():spec.height();
            float max=a.getMaxHealth();tier=max>=200?2:max>=50?1:0;
            mode=tier>0?LOOSE:LIVE;guard=tier>0?Math.min(30,max*.1f):0;
            born=now;until=tier>0?now+80:now;follow();
        }
        void follow(){
            pos=actor.position();yaw=actor.yBodyRot;width=actor.getBbWidth();height=actor.getBbHeight();
            if(actor instanceof Sheep sheep)lastPose=sheep.isSheared()?10:0;
            else if(actor instanceof net.minecraft.world.entity.monster.Zombie || actor instanceof net.minecraft.world.entity.animal.IronGolem)
                lastPose=actor.swinging?2:0;
        }
        Row row(){
            boolean shell=mode==LOOSE||look.tile()<0;int tile=shell?-1-look.tint():look.tile();
            float scale=shell?4096*Math.min(4095,Math.max(1,Math.round(width*64)))+
                    Math.min(4095,Math.max(1,Math.round(height*64))):look.scale();
            return new Row(actor.getUUID(),actor.getId(),owner.getUUID(),mode,tile,scale,rainbow,pos,yaw,shell?width:sourceWidth,shell?height:sourceHeight,
                    born,until,hit,beam,power,impulse,contact,Math.max(loss,layers/5f),floor,gather,via,lastPose);
        }
    }
    private record Death(Body body,long at,Entity killer){}
    private record Stamp(UUID actor,int mode,long hit,long until,int layers){}
    private record Seen(List<Stamp> stamps,long time){}
    private static final class Room {
        final Map<UUID,Body> live=new HashMap<>();
        final Map<UUID,Long> recovery=new HashMap<>(),processed=new HashMap<>();
        final Map<UUID,Death> deaths=new HashMap<>();
        final Map<UUID,Seen> viewers=new HashMap<>();
        final ArrayList<Body> piles=new ArrayList<>();
        void restore(Body b,long now){
            live.remove(b.actor.getUUID());if(b.mode==LIVE)recovery.put(b.actor.getUUID(),Math.min(now,b.until)+(b.tier==2?240:b.tier==1?160:100));
        }
        void scatter(Body b,long now, Entity killer){
            UUID id=b.actor.getUUID();live.remove(id);deaths.remove(id);recovery.remove(id);
            if(processed.putIfAbsent(id,now+240)!=null||b.mode==LOOSE||b.until<=now)return;
            b.follow();
            if(piles.size()>=MAX_PILES)piles.remove(0);
            var level=b.actor.level();var start=b.pos.add(0,.24,0);
            var ground=level.clip(new ClipContext(start,b.pos.add(0,-5,0),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,b.actor));
            b.floor=ground.getType()==HitResult.Type.BLOCK?ground.getLocation().y:b.pos.y;
            b.reward=killer==b.owner&&b.owner.isAlive()&&!MorphSessions.current(b.owner).nativeBody()
                    && b.actor instanceof net.minecraft.world.entity.monster.Enemy;
            b.mode=PILE;b.born=now;b.until=now+240;b.beam=-1000;b.contact=null;piles.add(b);
        }
    }
    static void paid(ServerLevel level,ServerPlayer caster,LivingEntity actor,Vec3 source,float dmg,long now,
                     boolean beam,boolean breaker,Vec3 contact){
        if(actor instanceof Player||actor==caster||actor.level()!=level||!(dmg>0)||!Float.isFinite(dmg))return;
        Room room=caster==null?LEVELS.get(level):LEVELS.computeIfAbsent(level,k->new Room());if(room==null)return;
        UUID id=actor.getUUID();Body b=room.live.get(id);
        if(b!=null&&now>=b.until){room.restore(b,now);b=null;}
        if(b==null){
            if(caster==null||room.recovery.getOrDefault(id,0L)>now||room.processed.containsKey(id))return;
            var look=MobParticleSpecies.sample(actor);if(look==null)return;
            if(look.tile()<0&&actor.isAlive()&&!CombatRelations.eligible(caster,actor,true))return;
            if(!(actor.getMaxHealth()>0)||!Float.isFinite(actor.getMaxHealth()))return;
            b=new Body(caster,actor,look,now);
            if(room.live.size()>=MAX_LIVE){
                var old=room.live.values().stream().min(Comparator.comparingInt((Body x)->x.mode==LOOSE?0:1)
                        .thenComparingInt(x->x.beam>=0?1:0).thenComparingLong(x->x.hit)).orElse(null);
                if(old==null||b.mode==LOOSE&&old.mode!=LOOSE)return;room.restore(old,now);
            }
            room.live.put(id,b);
        }else if(caster==null&&b.mode==LOOSE)return;
        b.follow();b.hit=now;b.power=Math.min(1f,.35f+.09f*dmg);
        b.contact=beam&&contact!=null?contact.subtract(b.pos):null;
        b.impulse=source==null?new Vec3(0,.4,0):b.pos.subtract(source).normalize();
        if(caster!=null){
            if(beam||b.beam<0)b.owner=caster;
            if(b.mode==LOOSE){
                b.guard-=dmg;
                if(b.guard>1e-5f&&!beam&&!breaker){if(!actor.isAlive())room.scatter(b,now,caster);return;}
                b.mode=LIVE;b.born=now;b.until=now;
                com.whitecloud233.modid.omniparticles.study.ArmsStudies.broken(caster, actor);
            }
            long renew=Math.max(b.until,now+(beam?120:70));b.until=b.tier>0?Math.min(renew,b.born+120):renew;
            if(beam){b.beam=now;b.loss=Math.max(b.loss,1-actor.getHealth()/Math.max(.0001f,actor.getMaxHealth()));}
        }
        if(!actor.isAlive())room.scatter(b,now,caster);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void contact(CombatHit e){
        var p=e.getAttacker();var a=e.getTarget();MobDamageBridge.semantic(p,a);
        if(!micro(p))return;String name=e.action();
        paid(p.serverLevel(),p,a,p.position(),e.getActualDamage(),p.level().getGameTime(),name.equals("deconstruct")||name.equals("deconstruct_arc"),
             name.equals("claw_slam")||name.equals("singularity_nova")||name.equals("cannon_meteor")||name.equals("reaction"),e.getPosition());
    }
    static boolean availableSample(ServerPlayer p, UUID actor, boolean consume) {
        var room = LEVELS.get(p.serverLevel());
        var live = room == null ? null : room.live.get(actor);
        if (live == null || live.mode != LIVE || live.until <= p.level().getGameTime() || !live.actor.isAlive()
                || live.owner != p || live.sampled.contains(p.getUUID())) return false;
        if (consume) live.sampled.add(p.getUUID());
        return true;
    }
    static void layers(ServerPlayer source,LivingEntity actor,int count){
        var room=LEVELS.get(source.serverLevel());if(room!=null){
            var b=room.live.get(actor.getUUID());if(b!=null)b.layers=count;
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void killed(LivingDeathEvent e){
        if(!(e.getEntity().level() instanceof ServerLevel level))return;
        var room=LEVELS.get(level);if(room==null)return;var b=room.live.get(e.getEntity().getUUID());
        // Native death occurs inside hurt(); wait for final skill/vanilla damage receipt.
        if(b!=null)room.deaths.put(b.actor.getUUID(),new Death(b,level.getGameTime(),e.getSource().getEntity()));
    }
    static void collect(ServerPlayer owner,Vec3 at,double radius){
        com.whitecloud233.modid.omniparticles.study.PracticeTarget.collect(owner,at,radius,false);
        collect(owner,at,radius,true);
    }
    private static void collect(ServerPlayer owner,Vec3 at,double radius,boolean core){
        var room=LEVELS.get(owner.serverLevel());if(room==null)return;long now=owner.level().getGameTime();
        for(var pile:room.piles){
            if(pile.mode!=PILE||pile.owner!=owner||now<pile.born+16||now>=pile.until||
                    new Vec3(pile.pos.x,pile.floor,pile.pos.z).distanceToSqr(at)>radius*radius||
                    !CombatWorld.clear(owner,at,pile.pos.add(0,.15,0)))continue;
            pile.mode=GATHER;pile.gather=now;pile.until=now+14;pile.via=core?at:null;
            if(pile.reward)ElementSurplus.creditCombat(owner,switch(pile.tier){case 2->100;case 1->55;default->25;},false);
        }
    }
    private static int priority(Body b,ServerPlayer p){return b.mode==GATHER?0:b.owner==p&&b.beam>=0?1:b.mode==LOOSE||b.mode==PILE?3:2;}
    private static void publish(Room room,ServerLevel level,long now){
        var audience=new HashSet<UUID>();
        for(var p:level.players()){
            audience.add(p.getUUID());
            var selected=java.util.stream.Stream.concat(room.live.values().stream(),room.piles.stream())
                .filter(b->b.pos.distanceToSqr(p.position())<=1296&&now<b.until&&(b.mode!=LOOSE||now-b.hit<10))
                .sorted(Comparator.comparingInt((Body b)->priority(b,p)).thenComparingDouble(b->b.pos.distanceToSqr(p.position()))
                        .thenComparing(b->b.actor.getUUID())).limit(LIMIT).toList();
            var previous=room.viewers.get(p.getUUID());
            if(selected.isEmpty()&&previous==null)continue;
            var stamp=selected.stream().map(b->new Stamp(b.actor.getUUID(),b.mode,b.hit,b.until,b.layers)).toList();
            if(previous!=null&&previous.stamps.equals(stamp)&&now-previous.time<16)continue;
            if(selected.isEmpty())room.viewers.remove(p.getUUID());else room.viewers.put(p.getUUID(),new Seen(stamp,now));
            MobParticleScene.send(p,now,selected.stream().map(Body::row).toList());
        }
        room.viewers.keySet().retainAll(audience);
    }
    @SubscribeEvent
    public static void tick(TickEvent.LevelTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!(e.level instanceof ServerLevel level))return;
        long now=level.getGameTime();MobDamageBridge.flush(level);Room room=LEVELS.get(level);if(room==null)return;
        for(var death:List.copyOf(room.deaths.values())){
            if(!death.body.actor.isAlive())room.scatter(death.body,death.at,death.killer);else room.deaths.remove(death.body.actor.getUUID());
        }
        for(var b:List.copyOf(room.live.values())){
            if(b.actor.isRemoved()||b.actor.level()!=level){room.live.remove(b.actor.getUUID());continue;}
            if(b.until<=now||!b.owner.isAlive()||b.owner.serverLevel()!=level||!micro(b.owner)){room.restore(b,now);continue;}
            b.follow();
        }
        room.recovery.values().removeIf(t->t<=now);room.processed.values().removeIf(t->t<=now);room.piles.removeIf(b->b.until<=now||b.owner.serverLevel()!=level);
        if(now%2==0)for(var p:level.players())if(MorphSessions.current(p).form().equals("swarm"))collect(p,p.position(),2.5,false);
        publish(room,level,now);
        if(room.live.isEmpty()&&room.recovery.isEmpty()&&room.processed.isEmpty()&&room.piles.isEmpty()&&room.viewers.isEmpty())LEVELS.remove(level);
    }
    private static void releaseOwner(ServerLevel level,ServerPlayer owner){
        var room=LEVELS.get(level);
        if(room==null)return;
        long now=level.getGameTime();
        for(var b:List.copyOf(room.live.values()))
            if(b.owner==owner)room.restore(b,now);
        room.deaths.values().removeIf(d->d.body.owner==owner);
        room.piles.removeIf(b->b.owner==owner);
        room.viewers.remove(owner.getUUID());
    }
    @SubscribeEvent public static void assimilationLogout(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e){
        if(e.getEntity() instanceof ServerPlayer owner)releaseOwner(owner.serverLevel(),owner);
    }
    @SubscribeEvent public static void assimilationDimension(net.minecraftforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent e){
        if(e.getEntity() instanceof ServerPlayer owner){
            var old=owner.serverLevel().getServer().getLevel(e.getFrom());
            if(old!=null)releaseOwner(old,owner);
        }
    }
    @SubscribeEvent public static void unloaded(LevelEvent.Unload e){
        if(e.getLevel() instanceof ServerLevel level){LEVELS.remove(level);MobDamageBridge.clear(level);}
    }
}
