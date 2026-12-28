package com.whitecloud233.modid.omniparticles.combat;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;

/** Shared organ budget, while each equipped organ owns its own independent actions and inventory. */
final class OrganArsenal {
    final OrganWing wing = new OrganWing();
    final OrganClaw claw = new OrganClaw();
    final OrganHalo halo = new OrganHalo(() -> wing.objects()+claw.groundFx.size());
    static final int PROXY_LIMIT=4;

    static boolean known(String id) { return id.equals("wings") || id.equals("halo") || id.equals("claw"); }
    boolean any() { return wing.equipped() || halo.equipped() || claw.equipped(); }

    static boolean frontStrike(DamageSource hit) {
        return hit.is(DamageTypeTags.IS_PROJECTILE) || hit.is(DamageTypes.PLAYER_ATTACK)
                || hit.is(DamageTypes.MOB_ATTACK) || hit.is(DamageTypes.MOB_ATTACK_NO_AGGRO);
    }

    static boolean friendly(ServerPlayer owner, LivingEntity actor) {
        if (owner==actor || owner.isAlliedTo(actor) || actor.isAlliedTo(owner)) return true;
        if (actor instanceof OwnableEntity pet) {
            LivingEntity leader=pet.getOwner();
            if (leader!=null) return leader==owner || owner.isAlliedTo(leader);
        }
        return actor instanceof Player player && com.whitecloud233.modid.omniparticles.settings.PlayerRelations.friendly(owner,player);
    }

    void equip(ServerPlayer owner, String id, long now) {
        switch (id) {
            case "wings" -> wing.equip(owner,now);
            case "halo" -> halo.equip(owner,now);
            case "claw" -> claw.equip(owner,now);
        }
    }

    void detach(ServerPlayer owner, String id, boolean destructive) {
        switch (id) {
            case "wings" -> wing.detach(owner,destructive);
            case "halo" -> halo.detach(owner,destructive);
            case "claw" -> claw.detach(owner,destructive);
        }
    }

    void clear(ServerPlayer owner, boolean destructive) {
        wing.detach(owner,destructive); halo.detach(owner,destructive); claw.detach(owner,destructive);
    }

    void tick(ServerPlayer owner,long now,int bits,int edges,boolean mobility) {
        claw.tick(owner,now);
        wing.tick(owner,now,bits,edges,mobility||claw.launching(now));
        halo.tick(owner,now);
        limit(owner);
    }

    void cancel(long now) { claw.cancel(now); }

    void changed(long now) {
        wing.resetMotion(); claw.bodyChanged(now);
    }

    void limit(ServerPlayer owner) {
        // Rain and the deployed ring reserve slots but are never eviction candidates.
        // Retire a duplicate before another attachment's only active effect.
        while (wing.objects()+halo.objects()+claw.groundFx.size()>PROXY_LIMIT) {
            int feathers=wing.feathers.size(), prisms=halo.marking(), fields=claw.groundFx.size();
            boolean duplicate=feathers>1||prisms>1||fields>1;
            int minimum=duplicate?2:1;
            long w=feathers>=minimum?wing.feathers.oldest():Long.MAX_VALUE;
            long h=prisms>=minimum?halo.oldest():Long.MAX_VALUE;
            long c=fields>=minimum?claw.groundFx.oldest():Long.MAX_VALUE;
            if(w<=h&&w<=c)wing.feathers.evict(owner);
            else if(h<=c)halo.evict(owner);
            else claw.groundFx.evict(owner);
        }
    }

    void hint(ServerPlayer owner,String id) {
        CombatCooldowns.notice(owner,switch (id) {
            case "wings" -> "combat.omniparticles.hint.wings";
            case "halo" -> "combat.omniparticles.hint.halo";
            case "claw" -> "combat.omniparticles.hint.claw";
            default -> "combat.omniparticles.hint.body";
        });
    }
}
