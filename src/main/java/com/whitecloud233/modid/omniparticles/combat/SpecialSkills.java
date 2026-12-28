package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.forms.BaseForm;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import com.whitecloud233.modid.omniparticles.persistence.MorphRecord;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;

/** Declares P4's input, cleanup, and accepted-event adapters. Server owns all equipped state. */
@net.neoforged.fml.common.EventBusSubscriber(modid="omniparticles")
public final class SpecialSkills {
    private SpecialSkills() {}
    private static final Map<ServerPlayer, Session> ACTIVE = new HashMap<>();

    private static final class Session {
        final OrganArsenal organs = new OrganArsenal();
        final Mobility mobility = new Mobility();
        final WoundRecovery wounds = new WoundRecovery();
        final CombatCooldowns cooldown = new CombatCooldowns();
        final Hold[] held = new Hold[2];
        String focus="", lastOrgan="";
        boolean suppressMain, selectionRestored;
        int sampled, previous, pendingWingJump;
        long motionUntil;
        HitWatch melee;
        CombatLook.Payload previousLook;
    }

    private static final class Hold {
        final String organ;
        final long time;
        final String alternate;
        boolean fired;
        Hold(String id, long time, String alternate) { this.organ=id; this.time=time; this.alternate=alternate; }
    }

    private static final class HitWatch {
        final LivingEntity target;
        final float before;
        final long tick;
        boolean accepted;
        HitWatch(LivingEntity target, long tick) {
            this.target=target; this.tick=tick; before=target.getHealth()+target.getAbsorptionAmount();
        }
    }

    static void install() {
        OmniIntents.register("special", SpecialSkills::select);
        OmniIntents.register("special_motion", SpecialSkills::motion);
        OmniIntents.register("special_recall", (p,a,phase) -> {
            if (phase==Phase.TAP || phase==Phase.PRESS) recall(p);
        });
        MorphSessions.listen(SpecialSkills::changed);
        Forms.bindExternalMotion(SpecialSkills::claimsMovement);
    }

    public static String hudFocus(ServerPlayer player,String main) {
        var row=ACTIVE.get(player);
        if(row==null)return main;
        if(row.mobility.selected())return row.mobility.hudFocus();
        return !row.focus.isEmpty()?row.focus:row.suppressMain?"":main;
    }

    static HudSync.Buttons hudButtons(ServerPlayer p,String focus){
        var row=ACTIVE.get(p);
        if(focus.equals("mixture"))return new HudSync.Buttons("ready",
                com.whitecloud233.modid.omniparticles.elements.InfusionActions.cooldownTicks(p),0,
                com.whitecloud233.modid.omniparticles.elements.InfusionActions.cooldownTotal(p),0);
        if(row!=null&&row.mobility.selected())return row.mobility.hudButtons(p);
        if(row==null||!OrganArsenal.known(focus))return CombatHooks.buttons(p,focus);
        long now=SpecialMotion.now(p); String state, a="",b="";int da=0,db=0;
        if(focus.equals("wings")){
            var w=row.organs.wing;boolean loose=w.feathers.stuck();
            if (w.aiming()) return new HudSync.Buttons("rain_aim",0,0,0,0);
            state=w.gust()?(loose?"coast_recall":"coast"):loose?"recall":w.rainPhase(p,row.cooldown);
            a="feather_burst";da=SpecialMotion.ticks(18);
            b=w.gust()?"":loose?"feather_recall":"wing_gust";db=SpecialMotion.ticks(loose?30:45);
        }else if(focus.equals("halo")){
            var h=row.organs.halo;state=h.guarding()?"guard":"attack";a="prism_mark";b="halo_mode";
            da=SpecialMotion.ticks(60);db=SpecialMotion.ticks(10);
        }else{
            var c=row.organs.claw;state=c.phase()==OrganClaw.CHARGE?"charge":"ready";a="claw_sweep";b="claw_secondary";
            da=SpecialMotion.ticks(24);db=SpecialMotion.ticks(60);
        }
        return new HudSync.Buttons(state,row.cooldown.remainingTicks(p,a),row.cooldown.remainingTicks(p,b),
                row.cooldown.totalTicks(p,a,da),row.cooldown.totalTicks(p,b,db));
    }

    static boolean mainAllowed(ServerPlayer player) {
        var row=ACTIVE.get(player); return row==null || !row.suppressMain;
    }

    static void focusMain(ServerPlayer player) {
        OmniIntents.cancelHeld(player);
        var row=ACTIVE.get(player);
        if(row==null)return;
        restoreSelection(player,row);
        cancel(player,row); row.mobility.clear(player); row.focus=""; row.suppressMain=false;
        rememberSelection(player,row);
    }

    static void bodyFocus(ServerPlayer player){
        OmniIntents.cancelHeld(player);
        var row=ACTIVE.computeIfAbsent(player,p->new Session());
        restoreSelection(player,row);
        cancel(player,row);row.focus="";row.mobility.clear(player);row.suppressMain=true;
        rememberSelection(player,row);
    }

    static String lastOrgan(ServerPlayer p){var row=ACTIVE.get(p);return row==null?"":row.lastOrgan;}
    static OrganHalo activeHalo(ServerPlayer p) {
        Session row = ACTIVE.get(p);
        return row == null || !row.organs.halo.equipped() ? null : row.organs.halo;
    }

    public static boolean worn(ServerPlayer player, String id) {
        var row = ACTIVE.get(player);
        return row != null && worn(row, id);
    }

    public static java.util.List<net.minecraft.world.phys.Vec3> woundPoints(ServerPlayer player) {
        var row = ACTIVE.get(player);
        return row == null ? java.util.List.of() : row.wounds.points(SpecialMotion.now(player));
    }

    static boolean canEquip(ServerPlayer player, String skill) {
        if (!com.whitecloud233.modid.omniparticles.growth.Growth.require(player, skill)) return false;
        if (!OrganArsenal.known(skill) || worn(player, skill)) return true;
        if (OrganSelection.IDS.stream().filter(id -> worn(player, id)).count() <
                com.whitecloud233.modid.omniparticles.growth.Growth.organLimit(player)) return true;
        CombatCooldowns.notice(player, "study.omniparticles.organ_limit");
        return false;
    }

    private static boolean worn(Session row,String id){return switch(id){
        case "wings"->row.organs.wing.equipped(); case "halo"->row.organs.halo.equipped();
        case "claw"->row.organs.claw.equipped(); default->false;};}

    private static void restoreSelection(ServerPlayer player,Session row) {
        if(row.selectionRestored)return;
        String form=MorphSessions.current(player).form();
        if(BaseForm.byId(form)==null||!DiscreteLoadout.available(player,form,false))return;
        row.selectionRestored=true;
        var selected=OrganSelection.read(player);
        if(selected.mask()==0)return;
        long now=SpecialMotion.now(player);
        int limit = com.whitecloud233.modid.omniparticles.growth.Growth.organLimit(player);
        for (String id : OrganSelection.IDS) {
            if (selected.worn(id) && limit > 0 && com.whitecloud233.modid.omniparticles.growth.Growth.known(player, id)) {
                row.organs.equip(player, id, now);
                limit--;
            }
        }
        row.focus=worn(row,selected.focus())?selected.focus():"";
        row.lastOrgan=worn(row,selected.last())?selected.last():"";
        row.suppressMain=selected.suppressMain();
    }

    static void revalidate(ServerPlayer p) {
        var row = ACTIVE.get(p);
        if (row == null) return;
        int limit = com.whitecloud233.modid.omniparticles.growth.Growth.organLimit(p);
        for (String id : OrganSelection.IDS) {
            if (!worn(row,id)) continue;
            if (limit > 0 && com.whitecloud233.modid.omniparticles.growth.Growth.known(p,id)) {
                limit--;
                continue;
            }
            row.organs.detach(p,id,true);
            if (id.equals(row.focus)) row.focus="";
            if (id.equals(row.lastOrgan)) row.lastOrgan="";
        }
        if (row.mobility.selected() && !com.whitecloud233.modid.omniparticles.growth.Growth.known(p,row.mobility.hudFocus())) {
            row.mobility.clear(p);
        }
        rememberSelection(p,row);
        publish(p,row);
    }

    private static void rememberSelection(ServerPlayer player,Session row) {
        if(!row.selectionRestored)return;
        int mask=0;
        for(int i=0;i<OrganSelection.IDS.size();i++)if(worn(row,OrganSelection.IDS.get(i)))mask|=1<<i;
        OrganSelection.write(player,new OrganSelection.Saved(mask,row.focus,row.lastOrgan,row.suppressMain));
    }

    /** A stale K/hold HUD input must not equip a removed part or rerun a main selection. */
    static void focusWorn(ServerPlayer p,String target,Phase phase){
        if(phase!=Phase.TAP||com.whitecloud233.modid.omniparticles.forms.BaseForm.byId(MorphSessions.current(p).form())==null
                ||!DiscreteLoadout.available(p,MorphSessions.current(p).form()))return;
        var row=ACTIVE.computeIfAbsent(p,k->new Session());String main=CombatHooks.main(p);
        restoreSelection(p,row);
        if(row.mobility.selected()||main.isEmpty()&&!row.organs.any())return;
        String focus=hudFocus(p,main);if(focus.isEmpty())focus="body";
        var cycle=new ArrayList<String>();cycle.add("body");
        for(String id:java.util.List.of("wings","halo","claw"))if(worn(row,id))cycle.add(id);
        if(!main.isEmpty())cycle.add(main);
        if(!cycle.contains(focus))return;
        if(target.equals("next")) {
            if(!main.isEmpty())target=!focus.equals(main)?main:worn(row,row.lastOrgan)?row.lastOrgan:"body";
            else target=cycle.get((cycle.indexOf(focus)+1)%cycle.size());
        }
        if(!cycle.contains(target)||target.equals(focus))return;
        if(target.equals("body"))bodyFocus(p);
        else if(target.equals(main))focusMain(p);
        else {
            OmniIntents.cancelHeld(p);cancel(p,row);row.lastOrgan=target;row.focus=target;row.suppressMain=true;
        }
        rememberSelection(p,row);
        publish(p,row);
    }

    /** A coat is an overlay when there is a main or an attachment. Only a bare human
     * acquires the mixture provider's H/J. Reapplying the same pair preserves held input. */
    public static void appliedMixture(ServerPlayer p,boolean equipped) {
        if(!"human".equals(MorphSessions.current(p).form()))return;
        var row=ACTIVE.computeIfAbsent(p,k->new Session());
        restoreSelection(p,row);
        if(!equipped) {
            if(row.focus.equals("mixture"))bodyFocus(p);
            return;
        }
        if(row.focus.equals("mixture")||row.organs.any()||!CombatHooks.main(p).isEmpty())return;
        OmniIntents.cancelHeld(p);cancel(p,row);row.mobility.clear(p);row.focus="mixture";row.suppressMain=true;
    }

    public static boolean claimsMovement(ServerPlayer player) {
        var row=ACTIVE.get(player);
        return row!=null && (row.organs.wing.motion() || row.organs.claw.launching(SpecialMotion.now(player))
                || row.mobility.movementClaimed());
    }

    static void select(ServerPlayer owner,String id,Phase edge) {
        if(edge!=Phase.TAP&&edge!=Phase.PRESS)return;
        String before=MorphSessions.current(owner).form();
        boolean organ=OrganArsenal.known(id), mobile=Mobility.capable(id);
        if(!organ&&!mobile&&!id.equals("body")&&!id.equals("clear_organs")
                &&!(id.startsWith("detach:")&&OrganArsenal.known(id.substring(7))))return;
        if ((organ || mobile) && !canEquip(owner,id)) return;
        String form=organ&&com.whitecloud233.modid.omniparticles.forms.BaseForm.byId(before)!=null?before:
                (organ||mobile?"human":before);
        if(!DiscreteLoadout.available(owner,form))return;
        if(!form.equals(before)&&!Forms.select(owner,form))return;
        if(com.whitecloud233.modid.omniparticles.forms.BaseForm.byId(MorphSessions.current(owner).form())==null)return;
        var row=ACTIVE.computeIfAbsent(owner,p->new Session());
        restoreSelection(owner,row);
        if(id.equals("body")) {
            bodyFocus(owner);row.organs.hint(owner,"body");
        } else if(id.equals("clear_organs")) {
            OmniIntents.cancelHeld(owner);cancel(owner,row);
            row.focus="";row.lastOrgan="";row.suppressMain=row.mobility.selected();
            row.organs.clear(owner,true);CombatCooldowns.notice(owner,"combat.omniparticles.loadout.detached");
        } else if(id.startsWith("detach:")) {
            String off=id.substring(7); if(!worn(row,off))return;
            OmniIntents.cancelHeld(owner);cancel(owner,row);row.organs.detach(owner,off,false);
            if(row.lastOrgan.equals(off))row.lastOrgan="";
            if(row.focus.equals(off)){row.focus="";row.suppressMain=CombatHooks.main(owner).isEmpty();}
        } else if(organ) {
            if(worn(row,id)){focusWorn(owner,id,Phase.TAP);return;}
            OmniIntents.cancelHeld(owner);cancel(owner,row);row.mobility.clear(owner);
            row.organs.equip(owner,id,SpecialMotion.now(owner));row.focus=row.lastOrgan=id;row.suppressMain=true;
            row.organs.hint(owner,id);
        } else {
            OmniIntents.cancelHeld(owner);cancel(owner,row);
            if(row.mobility.select(owner,id)) {
                CombatHooks.forgetMain(owner);row.organs.clear(owner,false);
                row.focus=row.lastOrgan="";row.suppressMain=true;
            }
        }
        rememberSelection(owner,row);
        publish(owner,row);
    }

    static boolean action(ServerPlayer owner,int button,Phase edge) {
        var row=ACTIVE.get(owner);
        if (row==null || MorphSessions.current(owner).nativeBody() || owner.isPassenger()
                || !owner.isAlive() || owner.isSpectator()) return false;
        if (edge==Phase.CANCEL) {
            row.held[button]=null;
            if (button==0) row.organs.cancel(SpecialMotion.now(owner));
            else if (row.focus.equals("wings")) row.organs.wing.cancelRain(owner);
            row.mobility.cancel(owner);
            return !row.focus.isEmpty() || row.mobility.selected();
        }
        if (Forms.transiting(owner)) return !row.focus.isEmpty() || row.mobility.selected();
        if (row.mobility.selected()) return row.mobility.action(owner,button,edge);
        if (row.focus.isEmpty()) return false;
        long now=SpecialMotion.now(owner);
        if (edge==Phase.PRESS || edge==Phase.TAP) {
            if (row.held[button]!=null) return true;
            if (row.focus.equals("wings") && row.organs.wing.aiming()) return true;
            String route=button==1 && row.focus.equals("wings") ? row.organs.wing.secondary(owner) : "";
            row.held[button]=new Hold(row.focus,now,route);
            if (button==0&&row.focus.equals("claw")) row.organs.claw.charge(owner,row.cooldown,now);
            if (edge==Phase.PRESS) return true;
        }
        Hold hold=row.held[button]; row.held[button]=null;
        if (hold!=null && row.focus.equals(hold.organ)) {
            advance(owner,row,hold,button,now);
            if (!hold.fired) tap(owner,row,hold,button,now);
            if (button==0 && row.focus.equals("claw")) row.organs.claw.cancel(now);
        }
        row.organs.limit(owner); publish(owner,row);
        return true;
    }

    private static void advance(ServerPlayer owner,Session row,Hold press,int button,long now) {
        if (press.fired || now-press.time<0) return;
        long duration=now-press.time;
        int threshold=switch(press.organ) {
            case "mixture" -> button==1?18:0;
            case "wings" -> button==0 || press.alternate.equals("coast_recall") ? 12
                    : press.alternate.equals("rain") ? WingRainRules.HOLD_SOURCE : 0;
            case "halo" -> 12;
            case "claw" -> button==0?18:8;
            default -> 0;
        };
        if (threshold<=0 || duration<SpecialMotion.ticks(threshold)) return;
        press.fired=true;
        var gear=row.organs;
        switch(press.organ) {
            case "mixture" -> com.whitecloud233.modid.omniparticles.elements.LoadoutInfusion.sample(owner,false);
            case "wings" -> {
                if (gear.wing.aiming()) return;
                if (button==0) gear.wing.shoot(owner,row.cooldown,true,now);
                else if (press.alternate.equals("rain")) {
                    gear.wing.beginRain(owner,row.cooldown,now,gear.claw.launching(now) || row.mobility.movementClaimed());
                    if (gear.wing.aiming()) row.held[0]=null;
                } else if (gear.wing.gust() && gear.wing.feathers.stuck()) gear.wing.recall(owner,row.cooldown,now);
            }
            case "halo" -> {
                if (button==0) gear.halo.volley(owner,row.cooldown,now);
                else gear.halo.deploy(owner,row.cooldown,now,CombatHooks.aimedCore(owner));
            }
            case "claw" -> {
                if (button==0) gear.claw.slam(owner,row.cooldown,now);
                else if (SpecialMotion.allowed(owner)) gear.claw.secondary(owner,row.cooldown,true,now);
            }
        }
    }

    private static void tap(ServerPlayer owner,Session row,Hold hold,int button,long now) {
        var gear=row.organs;
        switch(hold.organ) {
            case "mixture" -> {
                if(button==0)com.whitecloud233.modid.omniparticles.elements.InfusionActions.burst(owner);
                else com.whitecloud233.modid.omniparticles.elements.LoadoutInfusion.sample(owner,true);
            }
            case "wings" -> {
                if (gear.wing.aiming()) return;
                if (button==0) gear.wing.shoot(owner,row.cooldown,false,now);
                else {
                    String tap = WingRainRules.tap(hold.alternate);
                    if (!tap.equals(WingRainRules.tap(gear.wing.secondary(owner)))) return;
                    switch (tap) {
                        case "coast" -> gear.wing.coast(now);
                        case "recall" -> gear.wing.recall(owner,row.cooldown,now);
                        case "launch" -> {
                            if (!gear.claw.launching(now)) gear.wing.launch(owner,row.cooldown,now<row.motionUntil?row.sampled:0,now);
                        }
                    }
                }
            }
            case "halo" -> {
                if (button==0) gear.halo.mark(owner,row.cooldown,now);
                else gear.halo.toggle(owner,row.cooldown,now);
            }
            case "claw" -> {
                if (button==0) gear.claw.sweep(owner,row.cooldown,now);
                else gear.claw.secondary(owner,row.cooldown,false,now);
            }
        }
    }

    private static void recall(ServerPlayer owner) {
        var row=ACTIVE.get(owner); if (row==null) return;
        if(row.mobility.selected()) row.mobility.recall(owner);
        else if(row.organs.halo.deployed()) row.organs.halo.recall(owner);
        else if(!row.organs.wing.aiming() && row.organs.wing.feathers.stuck()) row.organs.wing.recall(owner,row.cooldown,SpecialMotion.now(owner));
        publish(owner,row);
    }

    private static void motion(ServerPlayer owner,String value,Phase phase) {
        var row=ACTIVE.get(owner);
        if (phase!=Phase.TAP || row==null || !(row.organs.wing.equipped() || row.mobility.selected())
                || Forms.transiting(owner) || owner.isPassenger() || value.isEmpty() || value.length()>2) return;
        try {
            int bits=Integer.parseInt(value);
            if(bits>=0&&bits<=63) {
                if(row.organs.wing.equipped()&&(bits&~row.sampled&SpecialMotion.JUMP)!=0)
                    row.pendingWingJump=SpecialMotion.JUMP; // retain a native tap even if release arrives first
                row.sampled=bits;row.motionUntil=SpecialMotion.now(owner)+10;
            }
        } catch(NumberFormatException ignored) { }
    }

    private static void cancel(ServerPlayer owner,Session row) {
        row.held[0]=row.held[1]=null;
        row.organs.wing.cancelRain(owner); // invalidate gather even if focus switches away and back this tick
        row.organs.cancel(SpecialMotion.now(owner));
        row.mobility.cancel(owner); row.sampled=row.previous=row.pendingWingJump=0; row.motionUntil=0;
    }

    private static void changed(MorphSessions.Change change) {
        ServerPlayer owner=change.player();
        var row=ACTIVE.get(owner);
        if(change.after().nativeBody()) {
            if(MorphRecord.read(owner).nativeBody())OrganSelection.clear(owner);
            clear(owner);
            return;
        }
        if(row==null) return;
        if(!change.before().form().equals(change.after().form()) || change.before().scale()!=change.after().scale()) {
            OmniIntents.cancelHeld(owner);cancel(owner,row);row.organs.changed(SpecialMotion.now(owner));
            if(!change.before().form().equals(change.after().form())) {
                row.mobility.clear(owner);
                if(com.whitecloud233.modid.omniparticles.forms.BaseForm.byId(change.after().form())==null) {
                    row.organs.clear(owner,false);row.focus=row.lastOrgan="";
                    OrganSelection.clear(owner);
                    CombatHooks.forgetMain(owner);
                    row.suppressMain=true;
                } else if(!worn(row,row.focus))row.focus="";
                // CombatHooks already parks the main outside human form. A base handoff
                // cancels the old press, not the player's choice of main, body or organ.
            }
            rememberSelection(owner,row);
            publish(owner,row);
        }
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if(!(event.getEntity() instanceof ServerPlayer owner)) return;
        if(!owner.isAlive()||owner.isSpectator()||MorphSessions.current(owner).nativeBody()) { clear(owner); return; }
        Session row=ACTIVE.computeIfAbsent(owner,p -> new Session());
        restoreSelection(owner,row);
        long now=SpecialMotion.now(owner);
        int bits=now<row.motionUntil?row.sampled:0;
        int edges=(bits&~row.previous)|row.pendingWingJump;
        row.previous=bits;row.pendingWingJump=0;
        if (Forms.transiting(owner)||owner.isPassenger()||owner.isSleeping()) {
            cancel(owner,row); row.organs.wing.resetMotion(); bits=edges=0;
        } else for(int i=0;i<2;i++) {
            Hold press=row.held[i];
            if(press!=null && row.focus.equals(press.organ)) advance(owner,row,press,i,now);
        }
        row.mobility.tick(owner,now,bits);
        row.organs.tick(owner,now,bits,edges,row.mobility.movementClaimed()||Forms.transiting(owner));
        if (row.focus.equals("wings")) row.organs.wing.rainFeedback(owner,row.cooldown,now);
        row.wounds.tick(owner,now);
        if(row.melee!=null && now>row.melee.tick) {
            HitWatch hit=row.melee; row.melee=null;
            if(hit.accepted && hit.target.isAlive() && hit.target.level()==owner.level()
                    && hit.target.getHealth()+hit.target.getAbsorptionAmount()<hit.before)
                row.organs.halo.assist(owner,hit.target,now);
        }
        publish(owner,row);
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void melee(AttackEntityEvent event) {
        if(!(event.getEntity() instanceof ServerPlayer owner)||!(event.getTarget() instanceof LivingEntity target)) return;
        var row=ACTIVE.get(owner);
        if(row!=null&&row.organs.halo.equipped()) row.melee=new HitWatch(target,SpecialMotion.now(owner));
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void paid(LivingDamageEvent.Post event) {
        if(event.getNewDamage()<=0||event.getEntity().level().isClientSide()) return;
        if(event.getEntity() instanceof ServerPlayer owner) {
            var row=ACTIVE.get(owner);
            if(row!=null) row.wounds.incoming(owner,event.getSource(),SpecialMotion.now(owner));
        }
        var source=event.getSource();
        if(source.getEntity() instanceof ServerPlayer p&&source.getDirectEntity()==p&&source.is(DamageTypes.PLAYER_ATTACK)) {
            var row=ACTIVE.get(p);
            if(row!=null&&row.melee!=null&&row.melee.target==event.getEntity()&&row.melee.tick==SpecialMotion.now(p))
                row.melee.accepted=true;
        }
    }

    @SubscribeEvent(priority=EventPriority.HIGH)
    public static void defend(LivingIncomingDamageEvent event) {
        if(event.getAmount()<=0||event.getEntity().level().isClientSide()) return;
        LivingEntity target=event.getEntity();
        if(target instanceof ServerPlayer player) {
            var row=ACTIVE.get(player);
            if(row!=null) {
                long now=SpecialMotion.now(player);
                float amount=row.organs.wing.defend(player,event.getSource(),event.getAmount(),now);
                amount=row.organs.claw.defend(player,event.getSource(),amount,now);
                if(amount<=0) { event.setCanceled(true); return; }
                event.setAmount(amount);
            }
        }
        for(var entry : ACTIVE.entrySet()) {
            ServerPlayer owner=entry.getKey();
            if(owner.level()==target.level()&&entry.getValue().organs.halo.shield(owner,target,SpecialMotion.now(owner))) {
                event.setCanceled(true); return;
            }
        }
    }

    @SubscribeEvent(priority=EventPriority.NORMAL)
    public static void projectile(ProjectileImpactEvent event) {
        if(!(event.getRayTraceResult() instanceof EntityHitResult hit)
                ||!(hit.getEntity() instanceof LivingEntity target)||target.level().isClientSide()) return;
        var shot=event.getProjectile();
        if(target instanceof ServerPlayer player) {
            var row=ACTIVE.get(player);
            if(row!=null && row.organs.wing.deflect(player,shot,SpecialMotion.now(player))) {
                event.setCanceled(true); return;
            }
        }
        var candidates=new ArrayList<>(ACTIVE.entrySet());
        candidates.removeIf(row -> row.getKey().level()!=target.level() || !row.getKey().isAlive()
                || !row.getValue().organs.halo.equipped()&&!row.getValue().organs.halo.deployed());
        candidates.sort(Comparator.<Map.Entry<ServerPlayer,Session>,Boolean>comparing(e -> e.getKey()!=target)
                .thenComparing(e -> e.getKey().getUUID()));
        for(var row:candidates) if(row.getValue().organs.halo.intercept(row.getKey(),target,shot,SpecialMotion.now(row.getKey()))) {
            event.setCanceled(true); return;
        }
    }

    @SubscribeEvent
    public static void beganTracking(PlayerEvent.StartTracking event) {
        if(event.getEntity() instanceof ServerPlayer watcher&&event.getTarget() instanceof ServerPlayer owner) {
            var row=ACTIVE.get(owner);
            if(row!=null) CombatLook.to(watcher,owner,look(owner,row));
        }
    }

    @SubscribeEvent
    public static void departed(PlayerEvent.PlayerLoggedOutEvent event) {
        if(event.getEntity() instanceof ServerPlayer owner) clear(owner);
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void died(LivingDeathEvent event) {
        if(event.getEntity() instanceof ServerPlayer owner) {
            OrganSelection.clear(owner);
            clear(owner);
        }
    }

    @SubscribeEvent
    public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if(event.getEntity() instanceof ServerPlayer owner) clear(owner);
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        for(ServerPlayer owner:ACTIVE.keySet().stream().toList()) clear(owner);
    }

    private static void clear(ServerPlayer owner) {
        var row=ACTIVE.remove(owner);
        if(row==null) return;
        row.organs.clear(owner,true); row.mobility.clear(owner); row.wounds.clear(owner);
        if (row.previousLook!=null && !row.previousLook.equals(CombatLook.Payload.EMPTY)
                && !owner.isRemoved() && !owner.serverLevel().getServer().isStopped())
            CombatLook.broadcast(owner,CombatLook.Payload.EMPTY);
    }

    private static void publish(ServerPlayer owner,Session row) {
        var next=look(owner,row);
        if(next.equals(row.previousLook)) return;
        row.previousLook=next;
        CombatLook.broadcast(owner,next);
    }

    private static CombatLook.Payload look(ServerPlayer owner,Session row) {
        var w=row.organs.wing; var h=row.organs.halo; var c=row.organs.claw;
        int flags=(h.guarding()?1:0)|(h.deployed()?2:0)|(row.mobility.selected()?4:0)
                |(row.mobility.camouflaged()?8:0)|(row.wounds.critical()?16:0);
        long now=SpecialMotion.now(owner);
        if(flags==0&&!row.organs.any()&&MorphResources.available(owner)==GrainPool.CAPACITY) return CombatLook.Payload.EMPTY;
        return new CombatLook.Payload(w.free(),w.max(),w.pose(now),h.free(),h.max(),c.phase(),
                c.equipped()?c.since():0L,flags,CombatTuning.now(owner).visual(),
                MorphResources.socketCells(owner,"wings"),MorphResources.socketCells(owner,"halo"),
                MorphResources.socketCells(owner,"claw"),MorphResources.hidden(owner),MorphResources.coreMask(owner),OrganTelemetry.capture(owner,w,h,c));
    }
}
