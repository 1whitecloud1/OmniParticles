package com.whitecloud233.modid.omniparticles.study;

import com.whitecloud233.modid.omniparticles.awakening.Awakening;
import com.whitecloud233.modid.omniparticles.combat.CombatHooks;
import com.whitecloud233.modid.omniparticles.combat.Mobility;
import com.whitecloud233.modid.omniparticles.combat.SpecialSkills;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.form.MorphState;
import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import com.whitecloud233.modid.omniparticles.settings.RoomRules;
import com.whitecloud233.modid.omniparticles.settings.SettingsWire;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Server-owned, single-use proposals. Confirming repeats all world, permission and price checks. */
final class StudyOffers {
    private record Context(MorphState pose, String focus, String main, int gear, boolean demo, int revision) {
        static Context capture(ServerPlayer p) {
            String main = CombatHooks.main(p);
            int mask = (SpecialSkills.worn(p,"wings")?1:0) | (SpecialSkills.worn(p,"halo")?2:0) | (SpecialSkills.worn(p,"claw")?4:0);
            return new Context(MorphSessions.current(p),SpecialSkills.hudFocus(p,main),main,mask,
                    StudyProgress.demo(p),RoomRules.of(p).revision());
        }
    }
    private record Offer(String action, String name, long since, Context context, Vec3 pos,
                         StudyFunding.Bill bill, StudyDevices.Plan plan) {
        boolean valid(ServerPlayer p, long now) {
            return now < since+160 && context.equals(Context.capture(p))
                    && (!action.equals("main") || p.position().distanceToSqr(pos)<=.01);
        }
    }
    private record Cast(String path, long serial, StudyFunding.Bill bill) {}
    private static final Map<ServerPlayer,Offer> OFFERS = new WeakHashMap<>(), PRIMED = new WeakHashMap<>();
    private static final Map<ServerPlayer,Cast> CASTS = new WeakHashMap<>();
    private static final Map<ServerPlayer,Long> FOUGHT = new WeakHashMap<>();
    private static long serial;
    private StudyOffers() {}

    static void fought(ServerPlayer p) { FOUGHT.put(p,p.level().getGameTime()); }
    static boolean offered(ServerPlayer p) { return OFFERS.containsKey(p); }
    static long serial(ServerPlayer p) { var cast = CASTS.get(p); return cast == null ? 0 : cast.serial; }
    static boolean primed(ServerPlayer p) { return PRIMED.containsKey(p); }
    static void dismiss(ServerPlayer p) { OFFERS.remove(p); }
    static void cancel(ServerPlayer p) { dismiss(p); PRIMED.remove(p); }
    static void stop(ServerPlayer p) {
        cancel(p);
        StudySuspension.release(p);
        var cast = CASTS.remove(p);
        if (cast != null) {
            StudyFunding.start(p,"awake",cast.bill.cooldown(),cast.bill.demo());
            Awakening.end(p);
            OmniIntents.cancelHeld(p);
        }
    }
    static void clear(ServerPlayer p) { stop(p); Awakening.forget(p); FOUGHT.remove(p); }

    private static boolean configurable(ServerPlayer p, String path, int needed) {
        long elapsed = p.level().getGameTime() - FOUGHT.getOrDefault(p,-600L);
        if (elapsed < 600) { StudyMessages.tell(p,"combat",(619-elapsed)/20); return false; }
        if (!StudySpace.stable(p) || OmniIntents.holdingAction(p) || !StudyDevices.current(p).isEmpty()
                || Awakening.active(p) || primed(p) || Mobility.hasDecoy(p) || SpecialSkills.claimsMovement(p)
                || StudySamples.pending(p,StudyProgress.main(p)) != null) {
            StudyMessages.tell(p,"stand"); return false;
        }
        if (StudyProgress.rank(p,path)<needed) { StudyMessages.tell(p,"requires",needed); return false; }
        return true;
    }
    static void select(ServerPlayer p, String path, boolean equip) {
        if (!configurable(p,path,equip?5:1)) return;
        if (equip) { applyRoute(p,path); return; }
        show(p,"main",path,null,null);
    }
    private static void applyRoute(ServerPlayer p, String path) {
        if (!path.equals(StudyProgress.main(p))) {
            StudyProgress.data(p).putString("main",path);
            Studies.reconfigured(p);
        }
        StudyMessages.tell(p,"chosen",StudyMessages.text("path."+path));
    }
    static void migration(ServerPlayer p) {
        if (!RoomRules.host(p) || !canMigrate(p)) { StudyMessages.tell(p,"legacy"); return; }
        show(p,"migrate","",null,null);
    }
    private static boolean canMigrate(ServerPlayer p) {
        return !RoomRules.growth(p) || !RoomRules.of(p).mode().equals("survival");
    }
    static void build(ServerPlayer p, String kind) {
        if (!canDeploy(p)) return;
        var plan = StudyDevices.plan(p,kind,null);
        if (plan == null) return;
        var spec = StudyDevices.SPECS.get(kind);
        var bill = StudyFunding.quote(p,0,plan.device().practice?0:spec.price(),null);
        if (bill != null) show(p,"build",kind,bill,plan);
    }
    static void awaken(ServerPlayer p, boolean preview, boolean prime) {
        if (!canDeploy(p)) return;
        var path = StudyPath.find(StudyProgress.main(p));
        if (path == null || StudyProgress.rank(p,path.id())!=5 || (prime && path!=StudyPath.LAW)) {
            StudyMessages.tell(p,"awake.requires"); return;
        }
        if (StudyMarkers.practice(p) || PracticeTarget.present(p)) { StudyMessages.tell(p,"awake.drill"); return; }
        cancel(p);
        var bill = StudyFunding.quote(p,path.mass(),path.surplus(),path);
        if (bill == null) return;
        if (preview || prime) show(p,prime?"prime":"awake",path.id(),bill,null);
        else begin(p,path,bill);
    }
    private static boolean canDeploy(ServerPlayer p) {
        if (StudySpace.micro(p) && !OmniIntents.holdingAction(p) && !Awakening.active(p)) return true;
        StudyMessages.tell(p,"body"); return false;
    }
    private static void show(ServerPlayer p, String action, String name, StudyFunding.Bill bill, StudyDevices.Plan plan) {
        if (OmniIntents.holdingAction(p)) { StudyMessages.tell(p,"release"); return; }
        cancel(p);
        OFFERS.put(p,new Offer(action,name,p.level().getGameTime(),Context.capture(p),p.position(),bill,plan));
        if (bill == null) StudyMessages.tell(p,action.equals("main") ? "route_confirm" : "migration_confirm");
        else StudyMessages.tell(p,"quote",bill.mass(),bill.cost(),plan==null?0:StudyDevices.SPECS.get(name).loan());
    }
    static void confirm(ServerPlayer p) {
        long now = p.level().getGameTime();
        var offer = OFFERS.get(p);
        if (offer == null || !offer.valid(p,now)) { dismiss(p); StudyMessages.tell(p,"expired"); return; }
        if (offer.action.equals("main") && now-offer.since<20) { StudyMessages.tell(p,"wait"); return; }
        dismiss(p);
        if (offer.action.equals("migrate")) {
            if (!RoomRules.host(p) || !canMigrate(p) || p.serverLevel().getServer().getPlayerList().getPlayers().stream()
                    .anyMatch(q -> StudySpace.busy(q) || Awakening.active(q)) || !RoomRules.migrate(p)) {
                StudyMessages.tell(p,"migration_busy"); return;
            }
            for (var owner : p.serverLevel().getServer().getPlayerList().getPlayers()) {
                Studies.reconcile(owner);
                SettingsWire.send(owner);
                StudyWire.refresh(owner);
            }
            StudyMessages.tell(p,"migrated");
            return;
        }
        if (!StudyProgress.active(p)) return;
        if (offer.action.equals("main")) {
            if (configurable(p,offer.name,1)) applyRoute(p,offer.name);
            return;
        }
        if (!canDeploy(p)) return;
        if (offer.action.equals("build")) {
            var plan = StudyDevices.plan(p,offer.name,offer.plan);
            if (plan == null) return;
            var bill = StudyFunding.quote(p,0,plan.device().practice?0:StudyDevices.SPECS.get(offer.name).price(),null);
            if (offer.bill.equals(bill) && offer.plan.agrees(plan) && StudyDevices.deploy(p,plan,bill)) {
                StudyMessages.tell(p,"built",StudyMessages.text("device."+offer.name));
            } else StudyMessages.tell(p,"changed");
            return;
        }
        var path = recheck(p,offer);
        if (path == null) return;
        if (offer.action.equals("prime")) {
            PRIMED.put(p,new Offer("prime",offer.name,now,offer.context,offer.pos,offer.bill,null));
            StudyMessages.tell(p,"prime.wait");
        } else begin(p,path,offer.bill);
    }
    private static StudyPath recheck(ServerPlayer p, Offer offer) {
        var path = StudyPath.find(offer.name);
        if (path == null || !StudyProgress.has(p,offer.name,5) || StudyMarkers.practice(p)
                || !offer.bill.equals(StudyFunding.quote(p,path.mass(),path.surplus(),path))) {
            StudyMessages.tell(p,"changed"); return null;
        }
        return path;
    }
    private static void begin(ServerPlayer p, StudyPath path, StudyFunding.Bill bill) {
        if (!StudyFunding.pay(p,bill)) { StudySuspension.release(p); StudyMessages.tell(p,"changed"); return; }
        ArmsStudies.clear(p);
        CASTS.put(p,new Cast(path.id(),++serial,bill));
        Awakening.begin(p,path.id(),bill.stage());
        StudyMessages.tell(p,"activated",StudyMessages.text("awake."+path.id()),Awakening.DURATION_SECONDS);
        StudyWire.refresh(p);
    }
    static void tick(ServerPlayer p) {
        long now = p.level().getGameTime();
        var offer = OFFERS.get(p);
        if (offer!=null && !offer.valid(p,now)) dismiss(p);
        var prime = PRIMED.get(p);
        if (prime!=null) {
            if (!prime.valid(p,now) || !StudySpace.micro(p)) {
                cancel(p); StudyMessages.tell(p,"prime.end");
            } else if (now%2==0 && StudySuspension.capture(p)) {
                cancel(p);
                var path = recheck(p,prime);
                if (path == null) StudySuspension.release(p); else begin(p,path,prime.bill);
            }
        }
        if (!CASTS.containsKey(p)) return;
        StudySuspension.tick(p);
        if (!StudyProgress.active(p) || !StudySpace.micro(p) || Awakening.tick(p)) {
            stop(p);
            StudyWire.refresh(p);
        }
    }
    static void snapshot(ServerPlayer p, CompoundTag view) {
        var offer = OFFERS.get(p);
        if (offer != null) {
            view.putString("offer",offer.action);
            view.putString("item",offer.name);
            view.putLong("deadline",offer.since+160);
            if (offer.bill != null) {
                view.putInt("mass",offer.bill.mass());
                view.putInt("cost",offer.bill.cost());
                view.putInt("delay",offer.bill.cooldown());
                view.putInt("after",offer.bill.afterStage());
            }
            if (offer.plan!=null) {
                view.putBoolean("replace",!offer.plan.replace().isEmpty());
                view.putInt("loan",StudyDevices.SPECS.get(offer.name).loan());
            }
        }
        if (primed(p)) view.putLong("prime",PRIMED.get(p).since+160);
        var cast = CASTS.get(p);
        if (cast != null) {
            view.putString("cast",cast.path);
            view.putLong("serial",cast.serial);
            Awakening.snapshot(p,view);
        }
    }
}
