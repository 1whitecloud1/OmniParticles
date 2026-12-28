package com.whitecloud233.modid.omniparticles.combat;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.LinkedHashMap;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Only a server-verified destination can settle a survival transfer. */
@Mod.EventBusSubscriber(modid="omniparticles")
public final class PointTransfer {
    static final class Aim {
        long id,gen;int version;ResourceKey<Level> dim;Vec3 point;
        final LinkedHashMap<Integer,Vec3> seen=new LinkedHashMap<>();
    }
    record Flight(long id,long gen,ResourceKey<Level> dim,Vec3 from,Vec3 to,long start,int duration){}
    private static long seq;
    private static final Map<ServerPlayer,Aim> AIMS=new WeakHashMap<>();
    private static final Map<ServerPlayer,Flight> FLIGHTS=new WeakHashMap<>();
    private PointTransfer(){}
    static void install(){
        OmniIntents.register("transfer_aim",(p,a,k)->{if(k==OmniIntents.Phase.TAP)aim(p);});
        OmniIntents.register("transfer_confirm",(p,a,k)->{if(k==OmniIntents.Phase.TAP)reply(p,a,false);});
        OmniIntents.register("transfer_cancel",(p,a,k)->{if(k==OmniIntents.Phase.TAP)reply(p,a,true);});
    }
    public static boolean aiming(ServerPlayer p){return AIMS.containsKey(p);}
    public static boolean flying(ServerPlayer p){return FLIGHTS.containsKey(p);}
    static boolean ready(ServerPlayer p){
        var s=MorphSessions.current(p);
        return (s.form().equals("human")||s.form().equals("swarm"))&&p.isAlive()&&!p.isSpectator()&&!p.isCrouching()
            &&!p.isPassenger()&&!p.isSleeping()&&!p.isChangingDimension()&&!Forms.transiting(p)&&!SpecialSkills.claimsMovement(p);
    }
    private static void aim(ServerPlayer p){
        if(flying(p) || com.whitecloud233.modid.omniparticles.awakening.Awakening.active(p))return;
        if (!com.whitecloud233.modid.omniparticles.growth.Growth.require(p,"transfer")) return;
        if (com.whitecloud233.modid.omniparticles.growth.Growth.enabled(p) && MorphResources.mass(p)<25) {
            CombatCooldowns.notice(p,"combat.omniparticles.scout.mass"); return;
        }
        if(!ready(p)){CombatCooldowns.notice(p,"combat.omniparticles.transfer.stand");return;}
        var a=AIMS.computeIfAbsent(p,k->{var n=new Aim();n.id=++seq;n.gen=MorphSessions.current(p).since();n.dim=p.level().dimension();return n;});
        preview(p,a,PointLanding.aim(p));
    }
    private static void preview(ServerPlayer p,Aim a,Vec3 target){
        a.point=target; a.seen.put(++a.version,target);a.seen.remove(a.version-5);
        TransitWire.send(p,TransitWire.PREVIEW,a.id,a.version,p.level().getGameTime(),0,
            target==null?-1:(float)(Math.round(target.distanceTo(p.position())*10)/10.),p.position(),target==null?p.position():target,Vec3.ZERO);
    }
    private static void clearAim(ServerPlayer p){var a=AIMS.remove(p);if(a!=null)TransitWire.send(p,TransitWire.PREVIEW_OFF,a.id,++a.version,0,0,-1,Vec3.ZERO,Vec3.ZERO,Vec3.ZERO);}
    private static void end(ServerPlayer p){var f=FLIGHTS.remove(p);if(f!=null)TransitWire.send(p,TransitWire.FLIGHT_STOP,f.id,0,0,0,-1,Vec3.ZERO,Vec3.ZERO,Vec3.ZERO);}
    private static void reply(ServerPlayer p,String echoed,boolean cancel){
        Aim a=AIMS.get(p);if(a==null)return;int colon=echoed.indexOf(':');if(colon<1)return;
        long session;int version;try{session=Long.parseLong(echoed.substring(0,colon));version=Integer.parseInt(echoed.substring(colon+1));}catch(NumberFormatException ex){return;}
        if(a.id!=session)return;
        if(cancel||!ready(p)||p.level().dimension()!=a.dim||MorphSessions.current(p).since()!=a.gen){clearAim(p);return;}
        var seen=a.seen.get(version);Vec3 current=PointLanding.aim(p);
        if(seen==null||current==null||seen.distanceToSqr(current)>.0625||!PointLanding.supports(p,seen)){
            preview(p,a,current);CombatCooldowns.notice(p,"combat.omniparticles.transfer.aim");return;
        }
        Vec3 from=p.position();int sourceTicks=Math.min(60,(int)Math.ceil(30*(.95+from.distanceTo(seen)/60.)));
        var f=new Flight(session,a.gen,a.dim,from,seen,p.level().getGameTime(),sourceTicks);
        clearAim(p);FLIGHTS.put(p,f);p.stopUsingItem();p.setDeltaMovement(Vec3.ZERO);publish(p,f);
    }
    private static void publish(ServerPlayer p,Flight f){TransitWire.send(p,TransitWire.FLIGHT,f.id,0,f.start,f.duration,0,f.from,f.to,Vec3.ZERO);}
    @SubscribeEvent public static void pointTransferTracking(PlayerEvent.StartTracking e){
        if(!(e.getEntity() instanceof ServerPlayer watcher)||!(e.getTarget() instanceof ServerPlayer owner))return;
        var f=FLIGHTS.get(owner);
        if(f!=null&&owner.level().dimension()==f.dim&&(owner.level().getGameTime()-f.start)*1.5<f.duration)
            TransitWire.trackPublic(watcher,owner,TransitWire.FLIGHT,f.id,f.start,f.duration,f.from,f.to,Vec3.ZERO);
    }
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!(e.player instanceof ServerPlayer p))return;long now=p.level().getGameTime();var a=AIMS.get(p);
        if(a!=null){
            if(a.dim!=p.level().dimension()||MorphSessions.current(p).since()!=a.gen||!ready(p))clearAim(p);
            else if(now%2==0){var q=PointLanding.aim(p);if((q==null)!=(a.point==null)||q!=null&&q.distanceToSqr(a.point)>=.0036)preview(p,a,q);}
        }
        var f=FLIGHTS.get(p);if(f==null)return;
        if(!p.isAlive()||p.isSpectator()||p.isPassenger()||p.isSleeping()||p.level().dimension()!=f.dim||MorphSessions.current(p).since()!=f.gen
                ||p.position().distanceToSqr(f.from)>.16){end(p);return;}
        p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;
        if((now-f.start)*1.5<f.duration){if(now%8==0)publish(p,f);return;}
        if (PointLanding.supports(p,f.to)) {
            boolean paid = com.whitecloud233.modid.omniparticles.growth.Growth.enabled(p);
            if (paid && (!com.whitecloud233.modid.omniparticles.growth.Growth.known(p,"transfer") || !MorphResources.spend(p,25))) {
                CombatCooldowns.notice(p,"combat.omniparticles.scout.mass");
            } else {
                p.connection.teleport(f.to.x,f.to.y,f.to.z,p.getYRot(),p.getXRot());
                if (paid && p.position().distanceToSqr(f.to) > .25) MorphResources.refund(p,25);
                p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;
            }
        } else CombatCooldowns.notice(p,"combat.omniparticles.transfer.changed");
        end(p);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){if(e.getEntity() instanceof ServerPlayer p){clearAim(p);end(p);}}
    @SubscribeEvent public static void stopped(net.minecraftforge.event.server.ServerStoppedEvent e){AIMS.clear();FLIGHTS.clear();}
}

