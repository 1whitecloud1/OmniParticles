package com.whitecloud233.modid.omniparticles.combat;

import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.phys.Vec3;

/** Measure actual post-hurt HP/absorption loss. Explicit skill receipts consume only
 * their own pending native transaction; an ordinary sword needs no combat loadout. */
public final class MobDamageBridge {
    private static final net.minecraft.resources.ResourceKey<net.minecraft.world.damagesource.DamageType> REACTION =
            net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DAMAGE_TYPE,
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("omniparticles","reaction"));
    private record Pending(DamageSource source,float before,long at) {}
    private record Hit(ServerPlayer caster,LivingEntity victim,Vec3 origin,float paid,long at,boolean reaction) {}
    private static final Map<LivingEntity,ArrayDeque<Pending>> WATCH=new IdentityHashMap<>();
    private static final Map<ServerLevel,ArrayList<Hit>> PAID=new IdentityHashMap<>();
    private MobDamageBridge(){}
    public static void before(LivingEntity target, DamageSource source){
        if(!(target.level() instanceof ServerLevel level)||target instanceof net.minecraft.world.entity.player.Player)return;
        var caster=source.getEntity() instanceof ServerPlayer p&&Assimilation.micro(p)?p:null;
        if(caster==null&&!Assimilation.marked(level,target))return;
        var stack=WATCH.computeIfAbsent(target,key->new ArrayDeque<>(2));
        stack.push(new Pending(source,target.getHealth()+target.getAbsorptionAmount(),level.getGameTime()));
    }
    public static void after(LivingEntity target, DamageSource source,boolean accepted){
        if(!(target.level() instanceof ServerLevel level)||target instanceof net.minecraft.world.entity.player.Player)return;
        var stack=WATCH.get(target);if(stack==null||stack.isEmpty()||stack.peek().source!=source)return;
        var before=stack.pop();if(stack.isEmpty())WATCH.remove(target);
        float loss=before.before-target.getHealth()-target.getAbsorptionAmount();
        if(!accepted||!(loss>0)||!Float.isFinite(loss))return;
        var caster=source.getEntity() instanceof ServerPlayer p&&Assimilation.micro(p)?p:null;
        Vec3 where=source.getEntity()==null?null:source.getEntity().position();
        boolean reaction = source.typeHolder().is(REACTION);
        PAID.computeIfAbsent(level,key->new ArrayList<>()).add(new Hit(caster,target,where,loss,level.getGameTime(),reaction));
    }
    static void semantic(ServerPlayer caster,LivingEntity target){
        var queue=PAID.get(caster.serverLevel());if(queue==null)return;
        for(int i=queue.size()-1;i>=0;i--){var h=queue.get(i);
            if(h.caster==caster&&h.victim==target&&h.at==caster.level().getGameTime()){queue.remove(i);return;}}
    }
    static void flush(ServerLevel level){
        var queue=PAID.remove(level);
        if(queue!=null)for(var h:queue)Assimilation.paid(level,h.caster,h.victim,h.origin,h.paid,h.at,false,h.reaction,null);
        if(!WATCH.isEmpty()) WATCH.entrySet().removeIf(e->e.getKey().level()==level);
    }
    static void clear(ServerLevel level){PAID.remove(level);WATCH.keySet().removeIf(a->a.level()==level);}
}
