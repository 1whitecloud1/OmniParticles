package com.whitecloud233.modid.omniparticles.mimic;

import com.whitecloud233.modid.omniparticles.combat.MorphResources;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import com.whitecloud233.modid.omniparticles.forms.ParticleBoat;
import com.whitecloud233.modid.omniparticles.growth.Growth;
import com.whitecloud233.modid.omniparticles.study.BioStudies;
import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import com.whitecloud233.modid.omniparticles.settings.AutoPreferences;
import com.whitecloud233.modid.omniparticles.settings.RoomRules;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.Map;
import java.util.WeakHashMap;

/** Server-authoritative whole-body transitions, distinct from local rescue/work/trap reactions. */
@Mod.EventBusSubscriber(modid="omniparticles")
public final class AutoEcology {
    private static final class Row {
        final AutoEcologyRules rules=new AutoEcologyRules();
        final AutoEcologyObservations world=new AutoEcologyObservations();
        final AutoEcologyTravel travel=new AutoEcologyTravel();
        net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension;
        AutoEcologyRules.Rule retry;
        long retryUntil;
        boolean shifting,diving;String species="";
    }
    private static final Map<ServerPlayer,Row> ROWS=new WeakHashMap<>();
    private AutoEcology(){}
    private static Row row(ServerPlayer p){return ROWS.computeIfAbsent(p,k->{var r=new Row();r.dimension=p.level().dimension();return r;});}
    static void install(){
        MorphSessions.listen(change->{
            var p=change.player();var r=ROWS.get(p);if(r!=null&&r.shifting)return;
            if(change.after().nativeBody()){
                // Disconnect/dimension arrival briefly has a native body while the real entity record is retained.
                if(com.whitecloud233.modid.omniparticles.persistence.MorphRecord.read(p).nativeBody()) {
                    if(r!=null){release(p,r);r.world.resetMotion();}else MimicMemory.ecologyOrigin(p,"");
                }else ROWS.remove(p);
                return;
            }
            if(change.before().nativeBody()&&change.after().form().equals("entity")){
                String stored=MimicMemory.ecologyOrigin(p), id=MimicAppearance.species(MimicMemory.active(p));
                for(var rule:AutoEcologyRules.Rule.values())if(rule.name().equals(stored)&&java.util.Arrays.asList(rule.species).contains(id)){
                    r=row(p);r.rules.commit(rule,p.level().getGameTime());r.species=id;
                    if(Growth.enabled(p))r.rules.paid(rule);
                    return;
                }
            }
            if(r==null)return;
            // Publish/posture refresh of the same committed animal is not a manual takeover.
            if(!change.after().form().equals("entity")||!r.species.equals(MimicAppearance.species(MimicMemory.active(p))))
                release(p,r);
        });
    }
    static void manual(ServerPlayer p){var r=ROWS.get(p);if(r==null){MimicMemory.ecologyOrigin(p,"");return;}if(!r.shifting)release(p,r);}
    private static void release(ServerPlayer p,Row r){MimicMemory.ecologyOrigin(p,"");r.rules.commit(null,p.level().getGameTime());r.species="";r.travel.clear();r.retryUntil=0;}
    public static String origin(ServerPlayer p){var r=ROWS.get(p);return r==null||r.rules.active==null?"":r.rules.active.name().toLowerCase(java.util.Locale.ROOT);}
    public static boolean shoreReady(ServerPlayer p){return !MimicSampling.scanning(p)&&!Forms.externalMotion(p)&&!p.isUsingItem()&&p.containerMenu==p.inventoryMenu&&!openMenu(p)&&!BioStudies.keepSwimming(p);}
    public static boolean openMenu(ServerPlayer p){var r=ROWS.get(p);return r!=null&&r.world.menuUntil>p.level().getGameTime();}
    /** Already scoped to the sender by OmniIntents; this payload is movement intent, never a chosen form. */
    public static void input(ServerPlayer p,String bits){
        if(!AutoPreferences.enabled(p,"ecology")&&!AutoPreferences.enabled(p,"shore"))return;
        int n;try{n=Integer.parseInt(bits);}catch(NumberFormatException e){return;}if(n<0||n>127)return;
        var r=row(p);long now=p.level().getGameTime();r.world.menuUntil=(n&64)!=0?now+12:0;
        r.world.movement.accept(Integer.toString((n&64)==0?n&63:0),now);
    }
    private static boolean busy(ServerPlayer p,Row r){
        return !p.isAlive()||p.isSpectator()||p.isSleeping()||p.isChangingDimension()||p.isFallFlying()||p.isUsingItem()
                ||p.containerMenu!=p.inventoryMenu||r.world.menuUntil>p.level().getGameTime()||p.isVehicle()
                ||p.isPassenger()&&!r.diving||Forms.transiting(p)||Forms.externalMotion(p)||MimicSampling.scanning(p)||MimicEntityActions.using(p);
    }
    /** The convoy and ecological selectors share party defaults and survival unlocks. */
    static CompoundTag look(ServerPlayer p,String id,boolean snow){
        var species=MimicDefinitions.species(id);if(species==null||!species.present())return null;
        if(RoomRules.party(p)){
            for(var a:JournalLooks.party(species))if(!snow||"SNOW".equalsIgnoreCase(a.getString("Coat")))return a;
            return null;
        }
        var book=MimicMemory.catalog(p);
        boolean paid=Growth.enabled(p);
        for(int i=0;i<Math.min(book.size(),MimicMemory.MAX_ENTRIES);i++){
            var a=book.getCompound(i);
            if(!id.equals(MimicAppearance.species(a))||snow&&!"SNOW".equalsIgnoreCase(a.getString("Coat"))
                    || !MimicAppearance.usable(a))continue;
            if(!paid)return a;
            String target=MimicGrowth.target(a);
            if(Growth.allowAuto(p,target,0)&&Growth.canMimic(p,target,MimicGrowth.kind(a)))return a;
        }
        return null;
    }
    public static boolean boatDiveInProgress(ServerPlayer p){
        var r=ROWS.get(p);return r!=null&&r.diving&&p.getVehicle() instanceof ParticleBoat boat&&boat.drivenBy(p)&&boat.getPassengers().size()==1;
    }
    public static void requestDive(ServerPlayer p){
        if(!(p.getVehicle() instanceof ParticleBoat boat)||!boat.drivenBy(p))return;
        if(!AutoPreferences.enabled(p,"ecology")){MimicSampling.notify(p,"mimic.omniparticles.dive.ecology");return;}
        if(boat.getPassengers().size()!=1){MimicSampling.notify(p,"mimic.omniparticles.dive.passengers");return;}
        if(look(p,"dolphin",false)==null&&look(p,"cod",false)==null&&look(p,"salmon",false)==null&&look(p,"tropicalfish",false)==null){
            MimicSampling.notify(p,Growth.enabled(p)?"mimic.omniparticles.growth.dive":"mimic.omniparticles.dive.register");return;}
        if(!p.level().getFluidState(boat.blockPosition()).is(FluidTags.WATER)&&!p.level().getFluidState(boat.blockPosition().below()).is(FluidTags.WATER))return;
        var r=row(p);r.diving=true;
        try{if(!busy(p,r))decide(p,r,p.level().getGameTime(),true);}finally{r.diving=false;}
    }
    private static boolean change(ServerPlayer p,Row r,AutoEcologyRules.Pick<CompoundTag> pick,long now){
        r.shifting=true;
        // Vanilla may place a dismounting driver beside its boat. Submerge beneath the hull, not beside a bank.
        Vec3 diveAt=r.diving&&p.getVehicle() instanceof ParticleBoat boat?boat.position():null;
        try{
            CompoundTag targetLook=pick.look();
            if(pick.rule()==AutoEcologyRules.Rule.SHELL||pick.rule()==AutoEcologyRules.Rule.SPINES){
                targetLook=targetLook.copy();targetLook.putString("Pose","shell");
            }
            if(!(pick.rule()==null?Forms.select(p,"human"):MimicGrowth.change(p,targetLook,true)))return false;
            if(pick.rule()!=null&&Growth.enabled(p))r.rules.paid(pick.rule());
            r.rules.commit(pick.rule(),now);r.species=pick.rule()==null?"":MimicAppearance.species(pick.look());
            MimicMemory.ecologyOrigin(p,pick.rule()==null?"":pick.rule().name());
            r.retryUntil=0;r.travel.clear();
            if(diveAt!=null&&pick.rule()==AutoEcologyRules.Rule.DIVE){
                // Start below the old waterline, but never clip into an unloaded or blocked cell.
                Vec3 start=diveAt,target=p.position();
                for(double dy:new double[]{.35,.70,1.05}){var q=start.add(0,-dy,0);var pos=BlockPos.containing(q);
                    if(!p.level().hasChunkAt(pos)||!p.level().getFluidState(pos).is(FluidTags.WATER)||!MimicForms.fits(p,pick.look(),q))break;
                    target=q;}
                if(!target.equals(p.position()))p.connection.teleport(target.x,target.y,target.z,p.getYRot(),p.getXRot());
            }
            // The ability is a separate action, not another entry fee. Keep the reserve after both.
            if(pick.rule()==AutoEcologyRules.Rule.SNOW_POUNCE && (!Growth.enabled(p)
                    || MorphResources.mass(p)
                    - MimicEntityActions.price("pounce").mass() >= Growth.snapshot(p).getInt("reserve")))
                MimicEntityActions.primary(p,"",OmniIntents.Phase.TAP);
            return true;
        }finally{r.shifting=false;}
    }
    private static void decide(ServerPlayer p,Row r,long now,boolean explicit){
        if(r.rules.active!=null)r.travel.tick(p,r.rules.active,r.world.movement.bits(now),now);
        var facts=r.world.read(p,r.rules.active,now,explicit);
        if(facts==null){r.rules.interrupted();return;}
        r.rules.observe(facts,Growth.enabled(p));
        var pick=r.rules.choose(facts,now,(id,snow)->look(p,id,snow),AutoPreferences.enabled(p,"school"));
        if(pick==null||now<r.retryUntil&&pick.rule()==r.retry)return;
        if(!change(p,r,pick,now)){r.retry=pick.rule();r.retryUntil=now+8;}
    }

    @SubscribeEvent(priority=EventPriority.LOW)
    public static void ecologicalPlayerTick(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!(e.player instanceof ServerPlayer p))return;
        var body=MorphSessions.current(p);var r=ROWS.get(p);
        if(!p.isAlive()||p.isSpectator()){if(r!=null)ROWS.remove(p);return;}
        if(body.nativeBody())return; // A brief return to native isn't an observed environment exit.
        boolean enabled=AutoPreferences.enabled(p,"ecology");
        if(!enabled&&r!=null){
            r.rules.interrupted();r.world.mining.clear();r.retryUntil=0;
        }
        if(!enabled&&(r==null||r.rules.active==null))return;
        if(r==null)r=row(p);
        if(r.dimension!=p.level().dimension()){release(p,r);r.world.resetMotion();r.dimension=p.level().dimension();}
        if(!body.form().equals("human")&&r.rules.active==null||body.form().equals("human")&&body.scale()!=1f){
            r.rules.interrupted();r.world.mining.clear();return;
        }
        if(busy(p,r)||BioStudies.keepSwimming(p)){r.rules.interrupted();r.world.mining.clear();return;}
        long now=p.level().getGameTime();
        if(!enabled){if(r.rules.active!=null)change(p,r,new AutoEcologyRules.Pick<>(null,null),now);return;}
        // Bedrock observes ecology every three source ticks (0.1 s), not at the render rate.
        if((now&1)==0)decide(p,r,now,false);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void minedEcology(BlockEvent.BreakEvent e){if(e.getPlayer() instanceof ServerPlayer p
            &&!p.isCreative()&&AutoPreferences.enabled(p,"ecology")&&p.hasCorrectToolForDrops(e.getState()))
        row(p).world.mining.observeBreak(e.getPos(),e.getState(),p.level().getGameTime());}
    @SubscribeEvent public static void placedEcology(BlockEvent.EntityPlaceEvent e){if(e.getEntity() instanceof ServerPlayer p&&AutoPreferences.enabled(p,"ecology"))
        row(p).world.placingUntil=p.level().getGameTime()+12;}
    @SubscribeEvent public static void attackEcology(AttackEntityEvent e){if(e.getEntity() instanceof ServerPlayer p&&AutoPreferences.enabled(p,"ecology"))
        row(p).world.attackUntil=p.level().getGameTime()+12;}
    @SubscribeEvent public static void quitEcology(PlayerEvent.PlayerLoggedOutEvent e){if(e.getEntity() instanceof ServerPlayer p)ROWS.remove(p);}
    @SubscribeEvent public static void dimensionEcology(PlayerEvent.PlayerChangedDimensionEvent e){if(e.getEntity() instanceof ServerPlayer p)ROWS.remove(p);}
}
