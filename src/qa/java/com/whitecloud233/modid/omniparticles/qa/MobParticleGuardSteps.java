package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.render.MobParticleRenderer;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Identical living actor: unpaid hit, protective native/loose overlay, accepted beam
 * conversion, dyed/sheared rig and timed restoration. Only the temporary QA world is used. */
public final class MobParticleGuardSteps {
    private static final Logger LOG=LoggerFactory.getLogger("MobParticleGuardQA");
    private static volatile UUID id;
    private static CameraType camera;
    private static ItemStack old;
    private static int checks,failures;
    private static boolean chips,live;
    private MobParticleGuardSteps(){}
    public static void step(Minecraft mc,int t){
        if(t==0){
            id=null;chips=live=false;checks=failures=0;
            camera=mc.options.getCameraType();mc.options.setCameraType(CameraType.FIRST_PERSON);
            tap("combat","off");tap("equip_element","clear");tap("select_form","human");
            server(mc,p->{
                var pos=Vec3.atBottomCenterOf(p.blockPosition());
                p.connection.teleport(pos.x,pos.y,pos.z,0,20);p.setDeltaMovement(Vec3.ZERO);
                old=p.getMainHandItem().copy();p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
                var mob=EntityType.SHEEP.create(p.serverLevel());if(mob==null)return;
                mob.setPersistenceRequired();mob.setNoAi(true);mob.setNoGravity(true);mob.setInvulnerable(true);
                mob.setColor(DyeColor.BLUE);mob.setSheared(true);
                mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(80);mob.setHealth(80);
                mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
                mob.moveTo(pos.x,pos.y,pos.z+2.4,180,0);
                if(p.serverLevel().addFreshEntity(mob))id=mob.getUUID();
            });
        }
        if(id!=null)MobParticleRenderer.requestProbe(id);
        var v=id==null?null:MobParticleRenderer.probe(id);
        if(t>=43&&t<=74&&v!=null&&v.mode()==25&&v.samples()>0&&!v.replaced()&&!chips){
            chips=true;mark("positive_loose_chips_do_not_replace_actual_sheep",true,v);capture(mc,"loose-chips");
        }
        if(t>=78&&t<=125&&v!=null&&v.mode()==2&&v.samples()>0&&v.replaced()&&!live){
            live=true;mark("beam_opens_guard_preserves_blue_sheared",v.pose()==10&&v.tile()==3+256*DyeColor.BLUE.getId(),v);
            capture(mc,"dyed-sheared-voxel");
        }
        switch(t){
            case 18 -> {mark("original_visible_before_hit",client(mc)!=null&&!MobParticleRenderer.active(id),v);attack(mc);}
            case 33 -> {
                mark("unpaid_invulnerable_hit_not_voxelized",!MobParticleRenderer.active(id),v);
                server(mc,p->{var a=sheep(p);mark("unpaid_no_health_loss",a!=null&&a.getHealth()==80,a==null?-1:a.getHealth());if(a!=null)a.setInvulnerable(false);});
            }
            case 45 -> attack(mc);
            case 65 -> {mark("resistant_first_hit_only_chips",chips,v);server(mc,p->{var a=sheep(p);mark("guard_hit_actually_paid",a!=null&&a.getHealth()>72&&a.getHealth()<80,a==null?-1:a.getHealth());});}
            case 69 -> {mark("short_chip_burst_ended",!MobParticleRenderer.active(id),v);tap("combat","deconstruct");}
            case 76 -> {var a=client(mc);if(a!=null){
                double d=a.getBoundingBox().getCenter().y-mc.player.getEyeY();float pitch=(float)-Math.toDegrees(Math.atan2(d,Math.hypot(a.getX()-mc.player.getX(),a.getZ()-mc.player.getZ())));
                mc.player.setXRot(pitch);server(mc,p->p.connection.teleport(p.getX(),p.getY(),p.getZ(),0,pitch));
            }}
            case 80 -> OmniInput.send("primary","",Phase.PRESS);
            case 98 -> OmniInput.send("primary","",Phase.RELEASE);
            case 126 -> mark("actual_beam_promotes_existing_actor",live,v);
            case 216 -> {
                mark("resistance_cap_restores_original",client(mc)!=null&&!MobParticleRenderer.active(id),v);
                var a=client(mc);mark("native_identity_coat_preserved",a!=null&&a.isSheared()&&a.getColor()==DyeColor.BLUE,v);
                capture(mc,"original-restored");tap("combat","off");tap("restore","");
                server(mc,p->{var victim=sheep(p);if(victim!=null)victim.discard();if(old!=null)p.setItemInHand(InteractionHand.MAIN_HAND,old);});
                mc.options.setCameraType(camera);
            }
            case 220 -> LOG.info("OMNI_MOB_GUARD_DONE checks={} failures={}",checks,failures);
            default -> {}
        }
    }
    private static Sheep client(Minecraft mc){
        return id==null||mc.level==null||mc.player==null?null:mc.level.getEntitiesOfClass(Sheep.class,mc.player.getBoundingBox().inflate(12),
                a->a.getUUID().equals(id)).stream().findFirst().orElse(null);
    }
    private static void attack(Minecraft mc){
        var victim=client(mc);if(victim==null||mc.gameMode==null){mark("real_target_available",false,id);return;}
        mc.gameMode.attack(mc.player,victim);mc.player.swing(InteractionHand.MAIN_HAND);
    }
    private static Sheep sheep(ServerPlayer p){return id!=null&&p.serverLevel().getEntity(id) instanceof Sheep s?s:null;}
    private static void tap(String action,String target){OmniInput.send(action,target,Phase.TAP);}
    private static void server(Minecraft mc,Consumer<ServerPlayer> f){
        if(mc.getSingleplayerServer()==null||mc.player==null)return;UUID u=mc.player.getUUID();var s=mc.getSingleplayerServer();
        s.execute(()->{var p=s.getPlayerList().getPlayer(u);if(p!=null)f.accept(p);});
    }
    private static synchronized void mark(String key,boolean pass,Object details){
        checks++;if(!pass)failures++;LOG.info("OMNI_MOB_GUARD_CHECK {} pass={} {}",key,pass,details);
    }
    private static void capture(Minecraft mc,String tag){var s=mc.getSingleplayerServer();if(s!=null)Screenshot.grab(mc.gameDirectory,
        s.getWorldData().getLevelName()+"-mob-guard-"+tag+".png",mc.getMainRenderTarget(),out->LOG.info("OMNI_MOB_GUARD_IMAGE {} {}",tag,out.getString()));}
}
