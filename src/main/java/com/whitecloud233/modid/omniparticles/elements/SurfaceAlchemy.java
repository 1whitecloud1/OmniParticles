package com.whitecloud233.modid.omniparticles.elements;

import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Owns cross-form residual surfaces and converts them at a confirmed allied move or active action. */
@Mod.EventBusSubscriber(modid="omniparticles")
public final class SurfaceAlchemy {
    private static final Map<ServerLevel,State> WORLDS=new IdentityHashMap<>();
    private static final Set<String> BURSTS=Set.of("strike","burst","fan","bounce","impact","release","vortex_release","lunge","spray",
            "unbrace","entry","shatter","cannon_impact","singularity_nova","antigrav","purge",
            "feather_barrage","wings_slam","prism_volley","claw_sweep","claw_slam","claw_aftershock","claw_leap");
    private static final int OWNER_LIMIT=6, WORLD_LIMIT=192;
    private enum Style { SMOKE, SAND, PUDDLE, RAIL, CLOUD, WALL, TORNADO, MIRE, ENCHANTED_RAIL }
    private static final class State {
        final List<Field> fields = new ArrayList<>();
        final Map<UUID,Vec3> walked=new HashMap<>();
        int nextVisual;
    }
    private static final class Field {
        final Style style;
        final ServerPlayer owner;
        final Vec3 start;
        Vec3 center, motion;
        final int ticks;
        final long born;
        final Element coat;
        int visualSlot=-1;
        final Map<UUID,Long> touch = new HashMap<>();
        Field(Style style,ServerPlayer owner,Vec3 start,Vec3 center,Vec3 motion,int ticks,Element coat) {
            this.style=style; this.owner=owner; this.start=start; this.center=center; this.motion=motion;
            this.ticks=ticks; this.born=owner.serverLevel().getGameTime(); this.coat=coat;
        }
    }
    private SurfaceAlchemy() {}

    public static void smoke(ServerPlayer p,String form,Vec3 start,Vec3 end,int ticks) {
        if (form != null && Set.of("human","swarm","paper","shell","ball","ribbon","puddle","cube","sand").contains(form)
                && near(p,start,24) && near(p,end,24)) push(p,new Field(Style.SMOKE,p,start,end,Vec3.ZERO,ticks,Element.STEAM));
    }

    public static boolean smokeActive(ServerPlayer owner,Vec3 start) {
        var state=WORLDS.get(owner.serverLevel());
        return state!=null && state.fields.stream().anyMatch(row -> row.style==Style.SMOKE &&
            row.owner==owner && row.start.distanceToSqr(start)<.01 && active(row,owner.serverLevel()));
    }

    public static void field(ServerPlayer p,String form,Vec3 at,int ticks) {
        if (!near(p,at,24)) return;
        if (form.equals("sand") || form.equals("puddle"))
            push(p,new Field(form.equals("sand")?Style.SAND:Style.PUDDLE,p,at,at,Vec3.ZERO,ticks,ElementLoadout.equipped(p).orElse(null)));
    }

    public static void rail(ServerPlayer owner,Vec3 a,Vec3 b,int ticks) {
        if (near(owner,a,20) && near(owner,b,20) && a.distanceToSqr(b) <= 100)
            push(owner,new Field(Style.RAIL,owner,a,b,Vec3.ZERO,ticks,ElementLoadout.equipped(owner).orElse(null)));
    }

    private static boolean near(ServerPlayer p,Vec3 v,int max) {
        return v!=null && Double.isFinite(v.lengthSqr()) && p.isAlive() && p.distanceToSqr(v)<=max*max
                && p.serverLevel().hasChunkAt(BlockPos.containing(v));
    }

    private static void push(ServerPlayer p,Field field) {
        if (field.ticks <= 0 || field.ticks > 240) return;
        var state = WORLDS.computeIfAbsent(p.serverLevel(), w->new State());
        var list = state.fields;
        var own = list.stream().filter(f -> f.owner==p).toList();
        if(own.size()>=OWNER_LIMIT) drop(state,own.get(0),p.serverLevel());
        if(list.size()>=WORLD_LIMIT) drop(state,list.get(0),p.serverLevel());
        list.add(field);
        if(visualStyle(field.style)!=null) {
            field.visualSlot=0x5300+(state.nextVisual++&0x3ff);
            visual(field,field.ticks);
        }
    }

    private static void drop(State state,Field field,ServerLevel world) {
        if(state.fields.remove(field) && field.visualSlot>=0 && !field.owner.isRemoved() && field.owner.serverLevel()==world)
            AlchemyVisuals.stop(field.owner,field.visualSlot);
    }

    private static AlchemyVisuals.Style visualStyle(Style style) {
        return switch(style) {
            case CLOUD -> AlchemyVisuals.Style.STORM_CLOUD;
            case WALL -> AlchemyVisuals.Style.STEAM_WALL;
            case TORNADO -> AlchemyVisuals.Style.SANDSTORM_VORTEX;
            case MIRE -> AlchemyVisuals.Style.QUICKSAND_MIRE;
            case ENCHANTED_RAIL -> AlchemyVisuals.Style.ENCHANTED_RAIL;
            default -> null;
        };
    }

    private static void visual(Field field,long remaining) {
        double radius=switch(field.style) {
            case CLOUD,MIRE -> 3.5;
            case WALL -> 2.5;
            case TORNADO -> 3.;
            case ENCHANTED_RAIL -> 1.2;
            default -> 0;
        };
        if(field.visualSlot>=0 && radius>0) AlchemyVisuals.send(field.owner,field.visualSlot,visualStyle(field.style),
                field.start,field.center,field.motion,field.coat,radius,remaining);
    }

    public static void interact(ServerPlayer actor,String event,Vec3 pos) {
        interact(actor, event, pos, ElementLoadout.equipped(actor).orElse(null));
    }

    public static void interact(ServerPlayer actor,String event,Vec3 pos,Element recipe) {
        if (!near(actor,pos,32) || MorphSessions.current(actor).nativeBody()) return;
        var world=actor.serverLevel();
        var row=WORLDS.get(world);
        if(row==null) return;
        if(recipe==null) return;
        for(var field:List.copyOf(row.fields)){
            if(!ReactionFields.friendly(actor,field.owner) || !active(field,world)) continue;
            if (field.style==Style.SMOKE && nearLine(pos,field.start,field.center,2.5)) {
                Vec3 at=field.start.lerp(field.center,.5);
                if (recipe==Element.STORM || recipe==Element.PULSE || recipe==Element.LANTERN) {
                    drop(row,field,world);
                    if (recipe==Element.LANTERN) {
                        var effect=effect(actor,at,Reaction.PYRO_SPORE);
                        for(var target:effect.enemies(at,3.5)){
                            var e=ReactionEffect.capture(actor,target,target.position(),Reaction.PYRO_SPORE,1,1);
                            ElementCombat.surfaceReaction(e);
                        }
                    } else spawn(actor,recipe==Element.STORM?Style.CLOUD:Style.WALL,at,
                            recipe==Element.STORM?Vec3.ZERO:ReactionEffect.flat(actor.getLookAngle(),new Vec3(0,0,1)).scale(.5),
                            recipe==Element.STORM?60:10,recipe);
                }
            } else if (field.style==Style.RAIL && nearLine(pos,field.start,field.center,1.4) &&
                    Set.of(Element.PULSE,Element.LANTERN,Element.STEAM,Element.STORM).contains(recipe)) {
                drop(row,field,world);
                push(field.owner,new Field(Style.ENCHANTED_RAIL,field.owner,field.start,field.center,Vec3.ZERO,80,recipe));
            } else if (field.style==Style.SAND && pos.distanceToSqr(field.center)<=3.5*3.5) {
                if (event.equals("vortex_release") && MorphSessions.current(actor).form().equals("swarm")) {
                    drop(row,field,world);
                    spawn(actor,Style.TORNADO,field.center,ReactionEffect.flat(actor.getLookAngle(),new Vec3(0,0,1)).scale(.105),60,recipe);
                } else if (event.equals("spray") && MorphSessions.current(actor).form().equals("puddle") ||
                        event.equals("vortex_cool") && recipe==Element.WATER) {
                    drop(row,field,world);
                    spawn(actor,Style.MIRE,field.center,Vec3.ZERO,80,recipe);
                } else if (BURSTS.contains(event) && recipe==Element.PULSE) {
                    drop(row,field,world);
                    var e=effect(actor,field.center,Reaction.PISTON_BURST);
                    for(var target:e.enemies(field.center,3.5)) e.hit(target,3);
                    ReactionPresentation.particles(e,ParticleTypes.POOF,field.center,38,1.4);
                }
            } else if (field.style==Style.PUDDLE && field.owner!=actor && pos.distanceToSqr(field.center)<=3.4*3.4 &&
                    Set.of(Element.STEAM,Element.STORM,Element.PULSE,Element.AMBER).contains(recipe)) {
                drop(row,field,world);
                var e=effect(actor,field.center,Reaction.FLASH_BOIL);
                for(var target:e.enemies(field.center,3.5)) {
                    if(recipe==Element.AMBER) {
                        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,30,5));
                    } else {
                        e.hit(target,recipe==Element.STEAM?3:2);
                        if(recipe==Element.STEAM) target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS,80));
                        else if(recipe==Element.STORM) ReactionStatus.stun(target);
                        else e.impulse(target,new Vec3(0,1.1,0));
                    }
                }
            }
        }
    }

    private static void spawn(ServerPlayer p,Style style,Vec3 at,Vec3 motion,int ticks,Element coat) {
        push(p,new Field(style,p,at,at,motion,ticks,coat));
        if(Boolean.getBoolean("omniparticles.nativeQa"))
            org.slf4j.LoggerFactory.getLogger("OmniNativeQA").info("OMNI_ALCHEMY kind={} lifetime={} element={}",style,ticks,coat);
    }
    private static boolean active(Field f,ServerLevel level) {
        return f.owner.isAlive() && !f.owner.isRemoved() && f.owner.level()==level && level.getGameTime()-f.born<=f.ticks
                && level.hasChunkAt(BlockPos.containing(f.center));
    }
    @SubscribeEvent
    public static void tick(TickEvent.LevelTickEvent event) {
        if(event.phase!=TickEvent.Phase.END || !(event.level instanceof ServerLevel world)) return;
        var row=WORLDS.get(world);
        if(row==null) return;
        long now=world.getGameTime();
        for(var f:List.copyOf(row.fields)) {
            if(!active(f,world)) {drop(row,f,world);continue;}
            int age=(int)(now-f.born);
            if(f.motion.lengthSqr()>0 && age>0) {
                Vec3 to=f.center.add(f.motion);
                var bounds=new net.minecraft.world.phys.AABB(to.add(-.15,0,-.15),to.add(.15,.3,.15));
                if(world.hasChunkAt(BlockPos.containing(to)) && world.noCollision(null,bounds))
                    f.center=to;
                else f.motion=Vec3.ZERO;
            }
            advance(f,age,now);
            if(age>=f.ticks)drop(row,f,world);
            else if(f.visualSlot>=0 && age%2==0)visual(f,f.ticks-age);
        }
        if(row.fields.isEmpty()) { WORLDS.remove(world); return; }
        if(now%2==0) {
            for(var p:world.players()) {
                Vec3 old=row.walked.put(p.getUUID(),p.position());
                if(old==null || old.distanceToSqr(p.position())>.0025) interact(p,"move",p.position());
            }
            row.walked.keySet().removeIf(id->world.getPlayerByUUID(id)==null);
        }
    }
    private static void advance(Field f,int age,long now) {
        var e=effect(f.owner,f.center,Reaction.FLASH_BOIL);
        switch(f.style) {
            case CLOUD -> {
                if(age>0 && age%20==0) for(var mob:e.enemies(f.center,3.5)) e.hit(mob,1.5f);
            }
            case WALL -> {
                if(age%2==0) for(var mob:e.enemies(f.center,2.5)) e.impulse(mob,f.motion.scale(2).add(0,.18,0));
            }
            case TORNADO -> {
                if(age%2==0) for(var mob:e.enemies(f.center,3)) {
                    e.impulse(mob,f.center.subtract(mob.position()).normalize().scale(.42).add(0,.22,0));
                    if(age%10==0) e.hit(mob,2);
                }
            }
            case MIRE -> {
                if(age%2==0) for(var mob:e.enemies(f.center,3.5)) mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,20,4));
            }
            case ENCHANTED_RAIL -> {
                if(age%2==0) for(var p:f.owner.serverLevel().players()) if(p.isAlive() && ReactionFields.friendly(f.owner,p) &&
                        nearLine(p.position().add(0,.8,0),f.start,f.center,1.2) && f.touch.getOrDefault(p.getUUID(),0L)<=now) {
                    f.touch.put(p.getUUID(),now+20);
                    switch(f.coat) {
                        case PULSE -> e.impulse(p,new Vec3(0,1.22,0));
                        case LANTERN -> p.heal(2);
                        case STEAM -> p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,60));
                        case STORM -> p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,60,2));
                        default -> { }
                    }
                }
            }
            case SMOKE -> {
                if(age%6==0 && MorphSessions.current(f.owner).nativeBody()==false) {
                    Vec3 middle=f.start.lerp(f.center,.5);
                    for(var mob:e.enemies(middle,12)) if(nearLine(mob.position(),f.start,f.center,2.5)) {
                        mob.addEffect(new MobEffectInstance(MobEffects.BLINDNESS,20));
                        if(mob instanceof net.minecraft.world.entity.Mob creature) creature.setTarget(null);
                    }
                }
            }
            default -> { }
        }
    }
    private static boolean nearLine(Vec3 point,Vec3 a,Vec3 b,double distance) {
        Vec3 line=b.subtract(a);
        double t=line.lengthSqr()<=1e-6?0:Math.max(0,Math.min(1,point.subtract(a).dot(line)/line.lengthSqr()));
        return point.distanceToSqr(a.add(line.scale(t)))<=distance*distance;
    }
    private static ReactionEffect effect(ServerPlayer owner,Vec3 at,Reaction reaction) {return ReactionEffect.capture(owner,owner,at,reaction,1,1);}
    @SubscribeEvent public static void unload(LevelEvent.Unload event) { if(event.getLevel() instanceof ServerLevel level) WORLDS.remove(level); }
}
