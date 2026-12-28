package com.whitecloud233.modid.omniparticles.study;

import com.whitecloud233.modid.omniparticles.awakening.Awakening;
import com.whitecloud233.modid.omniparticles.awakening.AwakeningFx;
import com.whitecloud233.modid.omniparticles.combat.CombatHooks;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.forms.BaseForm;
import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import com.whitecloud233.modid.omniparticles.settings.RoomRules;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Composition and session boundaries. Individual routes own their own rules and temporary objects. */
@Mod.EventBusSubscriber(modid="omniparticles")
public final class Studies {
    private record Mode(boolean growth, boolean demo) {}
    private static final Map<ServerPlayer,Mode> MODES = new WeakHashMap<>();
    private Studies() {}
    public static void install() {
        StudyInput.install();
        StudyWire.install();
        MorphSessions.listen(Studies::changed);
    }
    @SubscribeEvent public static void start(ServerStartedEvent e) { RoomRules.world(e.getServer()); }
    @SubscribeEvent public static void stop(ServerStoppingEvent e) {
        for (var p : e.getServer().getPlayerList().getPlayers()) forget(p);
        MODES.clear();
    }
    @SubscribeEvent public static void join(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) reconcile(p);
    }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) { forget(p); reconcile(p); }
    }
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) reconcile(p);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) forget(p);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void death(LivingDeathEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) forget(p);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void hurt(LivingDamageEvent e) {
        if (e.getAmount()<=0) return;
        if (e.getEntity() instanceof ServerPlayer p) StudyOffers.fought(p);
        if (e.getSource().getEntity() instanceof ServerPlayer p) {
            StudyOffers.fought(p);
            if (StudyProgress.active(p)) BioStudies.wounded(p,e.getEntity());
        }
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void melee(AttackEntityEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && Awakening.active(p)) e.setCanceled(true);
    }
    static void reconfigured(ServerPlayer p) {
        ArmsStudies.clear(p);
        MotionStudies.clear(p);
        BioStudies.clear(p);
        EchoStudies.clear(p);
        CraftStudies.clear(p);
        StudySamples.clear(p);
        StudyFacts.clear(p);
    }
    private static void forget(ServerPlayer p) {
        MODES.remove(p);
        StudyOffers.clear(p);
        StudyDevices.clear(p);
        StudyMarkers.clear(p);
        PracticeTarget.clear(p);
        reconfigured(p);
        StudyCommands.clear(p);
        StudyProgress.forget(p);
        StudyWire.forget(p);
    }
    static void reconcile(ServerPlayer p) {
        Mode mode = new Mode(RoomRules.growth(p),StudyProgress.demo(p));
        var old = MODES.get(p);
        if (mode.equals(old)) return;
        if (old!=null) { OmniIntents.cancelHeld(p); forget(p); }
        MODES.put(p,mode);
        if (!mode.demo && mode.growth) CombatHooks.revalidate(p);
        StudyWire.refresh(p);
    }
    private static void changed(MorphSessions.Change change) {
        ServerPlayer p=change.player();
        if (!MODES.containsKey(p)) return;
        if (!change.before().samePose(change.after())) StudyOffers.cancel(p);
        if (BaseForm.byId(change.after().form())==null) {
            StudyOffers.stop(p);
            StudyDevices.clear(p);
            StudySamples.cancel(p);
            ArmsStudies.clear(p);
            BioStudies.leaveMicro(p);
            CraftStudies.clear(p);
            PracticeTarget.clear(p);
        }
        if (StudyProgress.active(p)) MotionStudies.changed(change);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase!=TickEvent.Phase.END || !(event.player instanceof ServerPlayer p) || !p.isAlive() || p.isRemoved()) return;
        reconcile(p);
        StudyOffers.tick(p);
        if (StudyProgress.active(p)) {
            StudyMarkers.tick(p);
            PracticeTarget.tick(p);
            StudyDevices.tick(p);
            EchoStudies.tick(p);
            BioStudies.tick(p);
            MotionStudies.tick(p);
            CraftStudies.tick(p);
            if (p.tickCount%20==0 && !Awakening.active(p) && BaseForm.byId(MorphSessions.current(p).form())!=null) {
                String path=StudyProgress.main(p);
                if (StudyProgress.rank(p,path)==5 && StudyProgress.data(p).getBoolean("show")) AwakeningFx.passive(p,path);
            }
        }
        StudyWire.tick(p);
    }
}
