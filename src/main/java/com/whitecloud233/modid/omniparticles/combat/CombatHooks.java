package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import com.whitecloud233.modid.omniparticles.persistence.MorphRecord;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;

@Mod.EventBusSubscriber(modid = "omniparticles")
public final class CombatHooks {
    private static final Map<ServerPlayer, CombatLoadout> ACTIVE = new HashMap<>();

    private CombatHooks() {}

    static HudSync.Buttons buttons(ServerPlayer p,String id){
        var row=ACTIVE.get(p);return row==null?HudSync.Buttons.EMPTY:row.buttons(p,id);
    }

    public static boolean beaming(ServerPlayer p) {
        var row = ACTIVE.get(p);
        return row != null && row.beaming();
    }

    @SubscribeEvent
    public static void feather(CombatHit hit) {
        String skill = hit.getSkill();
        if (!skill.equals("wings_feather") && !skill.equals("wings_rain")) return;
        var p = hit.getAttacker();
        var row = ACTIVE.get(p);
        if (row != null && main(p).equals("deconstruct") && SpecialSkills.worn(p,"wings")
                && CombatWorld.canHit(p,hit.getTarget(),false)) {
            row.extendMark(hit.getTarget(),p.level().getGameTime());
        }
    }

    static boolean brittleTarget(ServerPlayer target,long now){
        for(var entry:ACTIVE.entrySet())if(entry.getKey().level()==target.level()&&entry.getValue().hasBrittleMark(target,now)
            &&CombatWorld.canHit(entry.getKey(),target,true))return true;
        return false;
    }

    public static String main(ServerPlayer p) {
        if(!"human".equals(MorphSessions.current(p).form()))return "";
        String id=com.whitecloud233.modid.omniparticles.persistence.PlayerRecords.read(p)
                .getCompound("omniparticles:combat").getString("selected");
        return CombatLoadout.HINTS.containsKey(id) && com.whitecloud233.modid.omniparticles.growth.Growth.known(p,id) ? id : "";
    }

    public static void revalidate(ServerPlayer p) {
        String id = CombatCooldowns.stored(p).getString("selected");
        if (!id.isEmpty() && !com.whitecloud233.modid.omniparticles.growth.Growth.known(p,id)) forgetMain(p);
        SpecialSkills.revalidate(p);
    }

    static void forgetMain(ServerPlayer p) {
        var row=ACTIVE.get(p);
        if(row!=null)row.select(p,"",false); else CombatLoadout.forgetSelection(p);
    }

    static void select(ServerPlayer player,String id,Phase phase) {
        if(phase!=Phase.TAP&&phase!=Phase.PRESS)return;
        if("off".equals(id)) {
            if(!main(player).isEmpty() && DiscreteLoadout.available(player,"human")) {
                SpecialSkills.bodyFocus(player);
                CombatCooldowns.notice(player,"combat.omniparticles.loadout.disarmed");
                forgetMain(player);
            }
            return;
        }
        if(!CombatLoadout.HINTS.containsKey(id)||!DiscreteLoadout.available(player,"human")
                || !com.whitecloud233.modid.omniparticles.growth.Growth.require(player,id))return;
        if(!"human".equals(MorphSessions.current(player).form())
                &&!com.whitecloud233.modid.omniparticles.forms.Forms.select(player,"human"))return;
        String current=main(player);
        if(current.equals(id)&&SpecialSkills.hudFocus(player,current).equals(id))return;
        SpecialSkills.focusMain(player);
        if(!current.equals(id))ACTIVE.computeIfAbsent(player,CombatLoadout::new).select(player,id);
    }

    /** Compatibility port for P5 combos: only a real current primary lock is shortened. */
    public static boolean refundPrimary(ServerPlayer player,int ticks) {
        var row = ACTIVE.get(player);
        return row!=null && row.refundPrimary(player, Math.min(120,ticks));
    }

    static CombatLoadout equipped(ServerPlayer p, String skill) {
        return main(p).equals(skill) ? ACTIVE.get(p) : null;
    }

    static net.minecraft.world.phys.Vec3 aimedCore(ServerPlayer player) {
        var row=equipped(player,"singularity");
        return row==null ? null : row.aimedCore(player);
    }

    static boolean action(ServerPlayer player, int button, Phase phase) {
        if (!MorphSessions.current(player).form().equals("human")) return false;
        var row = ACTIVE.get(player);
        if (row == null || !player.isAlive() || player.isSpectator()) return false;
        return row.action(player, button, phase);
    }

    static void changed(MorphSessions.Change change) {
        var player = change.player();
        if (change.after().nativeBody()) {
            clear(player);
            // A transport/disconnect uses a transient native body but leaves a resumable record.
            if (MorphRecord.read(player).nativeBody()) CombatLoadout.forgetSelection(player);
            return;
        }
        var row = ACTIVE.get(player);
        if (row != null) row.cancel(player);
        if (change.after().form().equals("human")) ACTIVE.computeIfAbsent(player, CombatLoadout::new);
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        if (!player.isAlive() || player.isSpectator()) {
            clear(player);
            return;
        }
        long now = player.serverLevel().getGameTime();
        if (now % 40 == 0 && com.whitecloud233.modid.omniparticles.growth.Growth.refill(player)
                && !com.whitecloud233.modid.omniparticles.mimic.MimicForms.heavy(player)) MorphResources.refund(player, 1);
        var row = ACTIVE.get(player);
        if (row != null) row.tick(player, now, MorphSessions.current(player).form().equals("human"));
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void intercept(ProjectileImpactEvent event) {
        if (!(event.getRayTraceResult() instanceof EntityHitResult hit)
                || !(hit.getEntity() instanceof ServerPlayer player)
                || !MorphSessions.current(player).form().equals("human")) return;
        var projectile = event.getProjectile();
        if (!(projectile instanceof AbstractArrow || projectile instanceof SmallFireball)
                || !(projectile.getOwner() instanceof LivingEntity shooter)
                || !CombatWorld.canHit(player, shooter, false)) return;
        var row = ACTIVE.get(player);
        if (row != null && row.intercept(player)) {
            com.whitecloud233.modid.omniparticles.study.ArmsStudies.blocked(player,shooter.position().subtract(player.position()));
            event.setCanceled(true);
            projectile.discard();
        }
    }

    private static void clear(ServerPlayer player) {
        var row = ACTIVE.remove(player);
        if(row != null) row.close(player);
        MorphResources.clear(player);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void died(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            clear(player);
            CombatLoadout.forgetSelection(player);
        }
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) clear(player);
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        ACTIVE.clear();
        MorphResources.clearAll();
    }
}
