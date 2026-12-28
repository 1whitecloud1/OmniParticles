package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import java.util.UUID;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;

/** One mobility selection; movement actions never claim input without an equipped skill. */
@net.neoforged.fml.common.EventBusSubscriber(modid = "omniparticles")
public final class Mobility {
    private static final Map<ServerPlayer, Mobility> WORN = new WeakHashMap<>();
    private final Tether tether = new Tether();
    private final Camouflage camo = new Camouflage();
    private final Decoy decoy = new Decoy();
    private final GrainScout scout = new GrainScout();
    private long decoyPress = -1;
    private boolean attemptedSwap;
    private String focus = "";
    private DisguiseWire.State sent=DisguiseWire.State.OFF;
    private UUID meleeTarget;
    private long meleeSince = -1, unpaidSwingDue=-1;

    boolean select(ServerPlayer player, String id) {
        if (!id.equals("off") && !capable(id)) return false;
        if (!id.equals("off") && MorphSessions.current(player).nativeBody()) {
            CombatCooldowns.notice(player, "wheel.omniparticles.base_required");
            return false;
        }
        clear(player);
        if (!id.equals("off")) {
            focus = id;
            WORN.put(player, this);
            CombatCooldowns.notice(player, id.equals("tether")
                    ? "combat.omniparticles.hint.tether"
                    : id.equals("decoy") ? "combat.omniparticles.hint.decoy"
                    : id.equals("scout") ? "combat.omniparticles.hint.scout"
                    : "combat.omniparticles.hint.camouflage");
        }
        return true;
    }

    /** Forge sends this only for a left click on empty space. It can reveal the owner's
     * own camouflage, never award damage or mark another actor as attacked. */
    static void missedSwing(ServerPlayer p,String argument,Phase phase){
        var row=WORN.get(p);if(phase==Phase.TAP&&argument.isEmpty()&&row!=null&&row.focus.equals("camouflage")
                &&p.isAlive()&&!p.isSpectator()&&!MorphSessions.current(p).nativeBody())
            row.camo.disrupt(p.level().getGameTime());
    }
    static boolean capable(String id) { return "tether".equals(id) || "camouflage".equals(id) || "decoy".equals(id) || "scout".equals(id); }

    String hudFocus(){return focus;}
    HudSync.Buttons hudButtons(ServerPlayer p){return switch(focus){
        case "tether"->new HudSync.Buttons(tether.hudPhase(),0,0,0,0);
        case "decoy"->decoy.hud(p);case "camouflage"->camo.hud(p);
        case "scout"->scout.hud(p);
        default->HudSync.Buttons.EMPTY;};}

    boolean selected() { return !focus.isEmpty(); }

    boolean movementClaimed() { return tether.active() || scout.active(); }
    static void scoutControl(ServerPlayer p,ScoutWire.Steer input) {
        var m=WORN.get(p); if(m!=null&&m.focus.equals("scout")) m.scout.control(p,input);
    }
    public static boolean scoutTransferring(ServerPlayer p){var m=WORN.get(p);return m!=null&&m.scout.phase()==2;}
    public static boolean scouting(ServerPlayer p){var m=WORN.get(p);return m!=null&&m.scout.active();}
    public static net.minecraft.world.phys.Vec3 scoutEye(ServerPlayer p){var m=WORN.get(p);return m==null||!m.scout.active()?null:m.scout.eye();}
    public static boolean scoutLegal(ServerPlayer p){var m=WORN.get(p);return m!=null&&m.scout.active()&&m.scout.valid();}

    boolean camouflaged() { return focus.equals("camouflage") && camo.perfect(); }

    boolean action(ServerPlayer player, int button, Phase phase) {
        if (focus.isEmpty()) return false;
        if (focus.equals("scout")) {
            scout.action(player,button,phase);
        } else if (focus.equals("tether")) {
            if (button == 0 && (phase == Phase.PRESS || phase == Phase.TAP)) {
                if (tether.active()) tether.stop(player); else tether.cast(player);
            } else if (button == 1) tether.reel(phase == Phase.PRESS);
        } else if (focus.equals("decoy")) {
            decoyAction(player, button, phase);
        } else if (button == 0 && (phase == Phase.PRESS || phase == Phase.TAP)) {
            camo.toggle(player, player.level().getGameTime());
        }
        return true;
    }

    private void decoyAction(ServerPlayer player, int button, Phase phase) {
        long now = player.level().getGameTime();
        if (button == 1) {
            if (phase == Phase.TAP || phase == Phase.RELEASE) decoy.swap(player, now);
            return;
        }
        if (phase == Phase.PRESS) {
            decoyPress = now;
            attemptedSwap = false;
        } else if (phase == Phase.CANCEL) {
            decoyPress = -1;
        } else if (phase == Phase.TAP || (phase == Phase.RELEASE && decoyPress >= 0)) {
            if (!attemptedSwap || phase == Phase.TAP) {
                if (decoy.active()) decoy.recall(player); else decoy.deploy(player, now);
            }
            decoyPress = -1;
            attemptedSwap = false;
        }
    }

    void tick(ServerPlayer player, long now, int motionBits) {
        if (!selected()) return;
        if (!player.isAlive() || player.isSpectator() || MorphSessions.current(player).nativeBody()) {
            clear(player);
        } else if (focus.equals("scout")) scout.tick(player,now);
        else if (focus.equals("tether")) tether.tick(player, now, motionBits);
        else if (focus.equals("decoy")) {
            if (decoyPress >= 0 && !attemptedSwap && decoy.active() && now - decoyPress >= 8) {
                attemptedSwap = true;
                decoy.swap(player, now);
            }
            decoy.tick(player, now);
        } else {
            if(unpaidSwingDue>=0&&now>=unpaidSwingDue){unpaidSwingDue=-1;camo.disrupt(now);}
            camo.tick(player, now);
        }
        publish(player,now);
    }

    private void publish(ServerPlayer p,long now){
        var next=focus.equals("decoy")?decoy.view(now):focus.equals("camouflage")?camo.view(now):DisguiseWire.State.OFF;
        if(next.equals(sent))return;sent=next;DisguiseWire.publish(p,next);
    }
    @SubscribeEvent public static void startDisguiseTracking(net.neoforged.neoforge.event.entity.player.PlayerEvent.StartTracking e){
        if(e.getEntity() instanceof ServerPlayer to && e.getTarget() instanceof ServerPlayer owner){
            var m=WORN.get(owner);
            if(m!=null){
                if(m.sent.skill()!=0)DisguiseWire.track(to,owner,m.sent);
                m.scout.trackBody(to,owner);
            }
        }
    }
    void recall(ServerPlayer player) {
        if (focus.equals("tether")) tether.stop(player);
        if (focus.equals("decoy")) decoy.recall(player);
        if (focus.equals("scout")) scout.recall(player);
    }

    public static boolean hasDecoy(ServerPlayer player) {
        var row = WORN.get(player);
        return row != null && row.decoy.active();
    }

    void cancel(ServerPlayer player) {
        tether.reel(false);
        decoyPress = -1;
        attemptedSwap = false;
        decoy.cancelSwap();
        scout.cancel();
    }

    void clear(ServerPlayer player) {
        WORN.remove(player, this);
        if(sent.skill()!=0&&!player.isRemoved()&&!player.serverLevel().getServer().isStopped())DisguiseWire.publish(player,DisguiseWire.State.OFF);
        sent=DisguiseWire.State.OFF;
        tether.clear(player);
        camo.clear();
        decoy.clear(player);
        scout.end(player,false,false);
        cancel(player);
        focus = "";
        meleeTarget = null;unpaidSwingDue=-1;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void attemptedMelee(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer owner)) return;
        var mobility = WORN.get(owner);
        if(mobility!=null&&mobility.scout.active()){event.setCanceled(true);return;}
        if (mobility != null && mobility.focus.equals("camouflage")) {
            mobility.meleeTarget = event.getTarget().getUUID();
            mobility.meleeSince = owner.level().getGameTime();mobility.unpaidSwingDue=mobility.meleeSince+1;
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void damage(LivingDamageEvent.Pre event) {
        if (event.getEntity().level().isClientSide() || HealthDamage.amount(event) <= 0) return;
        if (event.getEntity() instanceof ServerPlayer target) {
            var mobility = WORN.get(target);
            if (mobility != null) {
                if (mobility.scout.active()) mobility.scout.end(target,true,false);
                mobility.camo.disrupt(target.level().getGameTime());
                HealthDamage.setAmount(event, mobility.decoy.share(target, event.getSource(), HealthDamage.amount(event)));
            }
        }
        var source = event.getSource();
        if (!(source.getEntity() instanceof ServerPlayer owner) || source.getDirectEntity() != owner
                || !source.is(DamageTypes.PLAYER_ATTACK)) return;
        var mobility = WORN.get(owner);
        if (mobility == null || !mobility.focus.equals("camouflage")
                || !event.getEntity().getUUID().equals(mobility.meleeTarget)
                || owner.level().getGameTime() != mobility.meleeSince) return;
        mobility.meleeTarget = null;mobility.unpaidSwingDue=-1;
        HealthDamage.setAmount(event, HealthDamage.amount(event) + mobility.camo.ambush(owner, event.getEntity(), owner.level().getGameTime()));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void targeting(LivingChangeTargetEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || !(event.getNewAboutToBeSetTarget() instanceof ServerPlayer target)) return;
        var mobility = WORN.get(target);
        if (mobility != null && mobility.camo.masks(target, mob)) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void fall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var mobility = WORN.get(player);
        if (mobility != null && mobility.tether.safeFall(player, player.level().getGameTime())) event.setCanceled(true);
    }
}
