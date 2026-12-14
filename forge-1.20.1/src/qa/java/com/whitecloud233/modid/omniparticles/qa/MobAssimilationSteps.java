package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.render.MobParticleRenderer;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Isolated Survival: real melee and deconstruction input against the same registered mob actors. */
public final class MobAssimilationSteps {
    private static final Logger LOG=LoggerFactory.getLogger("OmniMobAssimilationQA");
    private static volatile UUID zombie,cow;
    private static volatile Vec3 origin;
    private static CameraType previous;
    private static int checks,failures,walkingFrames,impactFrames,swingFrames,beamFrames;
    private static long priorDay;
    private static volatile float hpBeforeSwing;
    private static boolean zombieRendered,cowRendered,fell,gathered;
    private static int zombieTile;

    private MobAssimilationSteps() {}

    public static void step(Minecraft mc,int tick) {
        if(tick==0) {
            checks=failures=walkingFrames=impactFrames=swingFrames=beamFrames=0;
            zombieRendered=cowRendered=fell=gathered=false;zombieTile=-1;zombie=cow=null;
            previous=mc.options.getCameraType();mc.options.setCameraType(CameraType.FIRST_PERSON);
            tap("combat","off");tap("equip_element","clear");tap("restore","");
            server(mc,p->{
                origin=Vec3.atBottomCenterOf(p.blockPosition());
                priorDay=p.serverLevel().getDayTime();p.serverLevel().setDayTime(14000);
                aim(p);
                zombie=spawn(p,EntityType.ZOMBIE,2.35,24);
                var looks=MobSpeciesChecks.run(p);
                check("configured_native_species_looks",looks.passed(),"total="+looks.total()+" failed="+looks.failed());
            });
        }
        if(tick>=17&&tick<=160&&zombie!=null) MobParticleRenderer.requestProbe(zombie);
        if(tick>=162&&tick<=315&&cow!=null) MobParticleRenderer.requestProbe(cow);
        var zp=probe(zombie);
        var cp=probe(cow);
        if(tick>=68&&tick<=132&&zp!=null&&zp.mode()==2&&zp.replaced()&&zp.samples()>0) {
            if(!zombieRendered) {
                zombieRendered=true;zombieTile=zp.tile();
                capture(mc,"zombie-replaced");
            }
            if(zp.impact()>.01f&&zp.impact()<.99f) impactFrames++;
            if(zp.pose()==2&&++swingFrames==1) capture(mc,"zombie-swing");
            if(zp.speed()>.01f) {
                if(++walkingFrames==2) capture(mc,"zombie-moving");
            }
        }
        if(tick>=186&&tick<=220&&cp!=null&&cp.mode()==2&&cp.replaced()&&cp.samples()>0) {
            if(!cowRendered) {cowRendered=true;capture(mc,"cow-voxelization");}
            beamFrames++;
        }
        if(tick>=225&&tick<=313&&cp!=null&&cp.samples()>0&&cp.mode()==4&&!fell) {
            fell=true;capture(mc,"cow-fallen");
        }

        if(tick>=260&&tick<=313&&cp!=null&&cp.samples()>0&&cp.mode()==5&&!gathered) {
            gathered=true;capture(mc,"cow-gather");
        }

        switch(tick) {
            case 18 -> {
                check("native_vanilla_before",find(mc,zombie)!=null&&!MobParticleRenderer.active(zombie),"probe="+zp);
                capture(mc,"zombie-before");
            }
            case 20 -> attack(mc,zombie);
            case 35 -> {
                check("native_vanilla_hit_no_replacement",!MobParticleRenderer.active(zombie),"probe="+zp);
                server(mc,p->check("native_attack_paid",health(p,zombie)<24,"hp="+health(p,zombie)));
            }
            case 40 -> tap("select_form","human");
            case 68 -> attack(mc,zombie);
            case 84,86,88,90,92,94,96,98,100,102,104,106 -> {
                double x=(tick-84)/22.0;
                server(mc,p->moveIfPresent(p,zombie,x,2.35,205));
            }
            case 108 -> server(mc,p->{
                hpBeforeSwing=p.getHealth();
                moveIfPresent(p,zombie,0,1.10,180);
                if(zombie!=null&&p.serverLevel().getEntity(zombie) instanceof Mob mob) {
                    mob.setNoAi(false);mob.setTarget(p);
                }
            });
            case 123 -> {
                if(swingFrames==0) server(mc,p->{
                    // Same native damage/swing used by ZombieAttackGoal when in range;
                    // no fixture-only pose override or packet injection.
                    if(zombie!=null&&p.serverLevel().getEntity(zombie) instanceof Mob mob&&mob.doHurtTarget(p))
                        mob.swing(net.minecraft.world.InteractionHand.MAIN_HAND,true);
                });
            }
            case 133 -> server(mc,p->{
                if(zombie!=null&&p.serverLevel().getEntity(zombie) instanceof Mob mob) {mob.setTarget(null);mob.setNoAi(true);}
            });
            case 134 -> {
                check("melee_actual_zombie_draw",zombieRendered,"probe="+zp);
                check("melee_impact_and_locomotion",impactFrames>0&&walkingFrames>1,
                        "impact="+impactFrames+" walking="+walkingFrames);
                check("zombie_real_melee_swing_pose",swingFrames>0,"frames="+swingFrames);
                server(mc,p->check("native_zombie_melee_health_receipt",p.getHealth()<hpBeforeSwing,
                        "hp="+p.getHealth()+" before="+hpBeforeSwing));
                server(mc,p->check("same_zombie_survives_paid_morph_hit",health(p,zombie)>0&&health(p,zombie)<23,
                        "hp="+health(p,zombie)));
            }
            case 158 -> {
                check("same_actor_restored",find(mc,zombie)!=null&&!MobParticleRenderer.active(zombie),"probe="+zp);
                capture(mc,"zombie-restored");
            }
            case 162 -> {
                server(mc,p->{
                    discard(p,zombie);aim(p,12);
                    cow=spawn(p,EntityType.COW,4.25,40);
                });
                tap("combat","deconstruct");
            }
            case 180 -> check("quadruped_before",find(mc,cow)!=null&&!MobParticleRenderer.active(cow),"probe="+cp);
            case 183 -> OmniInput.send("primary","",Phase.PRESS);
            case 208 -> OmniInput.send("primary","",Phase.RELEASE);
            case 216 -> {
                check("ray_cow_uses_distinct_species",cowRendered&&cp!=null&&cp.tile()!=zombieTile,
                        "frames="+beamFrames+" zombieTile="+zombieTile+" cow="+cp);
                server(mc,p->check("ray_paid_health",health(p,cow)>0&&health(p,cow)<40,"hp="+health(p,cow)));
            }
            case 222 -> {
                tap("combat","off");
                server(mc,p->{
                    moveIfPresent(p,cow,0,2.35,180);
                    if(cow!=null&&p.serverLevel().getEntity(cow) instanceof Mob mob) {
                        mob.invulnerableTime=0;mob.setHealth(.5f);
                    }
                });
            }
            case 231 -> attack(mc,cow);
            case 248 -> server(mc,p->check("lethal_real_attack",health(p,cow)<=0,"hp="+health(p,cow)));
            case 263 -> tap("select_base_form","swarm");
            case 318 -> {
                check("fallen_collapse_visible",fell,"probe="+cp);
                check("survival_swarm_gather",gathered,"probe="+cp);
            }
            case 339 -> {
                tap("combat","off");tap("restore","");
                server(mc,p->{discard(p,zombie);discard(p,cow);p.serverLevel().setDayTime(priorDay);});
                mc.options.setCameraType(previous);
            }
            case 349 -> LOG.info("OMNI_MOB_ASSIMILATION_DONE checks={} failures={}",checks,failures);
            default -> { }
        }
    }

    private static MobParticleRenderer.Probe probe(UUID id) {
        return id==null?null:MobParticleRenderer.probe(id);
    }

    private static Mob find(Minecraft mc,UUID id) {
        if(mc.level==null||mc.player==null||id==null)return null;
        return mc.level.getEntitiesOfClass(Mob.class,mc.player.getBoundingBox().inflate(12),
                e->id.equals(e.getUUID())).stream().findFirst().orElse(null);
    }
    private static void attack(Minecraft mc,UUID id) {
        var actor=find(mc,id);
        if(actor!=null&&mc.gameMode!=null&&mc.player!=null) {
            mc.gameMode.attack(mc.player,actor);
            mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        } else check("real_attack_target_loaded",false,"id="+id);
    }
    private static float health(ServerPlayer p,UUID id) {
        return id!=null&&p.serverLevel().getEntity(id) instanceof Mob mob ? mob.getHealth() : -1;
    }
    private static void discard(ServerPlayer p,UUID id) {
        if(id!=null&&p.serverLevel().getEntity(id) instanceof Mob mob) mob.discard();
    }
    private static UUID spawn(ServerPlayer p,EntityType<? extends Mob> type,double z,float maximum) {
        Mob m=type.create(p.serverLevel());
        if(m==null)return null;
        m.setNoAi(true);m.setNoGravity(true);m.setSilent(true);m.setPersistenceRequired();
        m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(maximum);
        m.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        m.setHealth(maximum);
        m.moveTo(origin.x,origin.y,origin.z+z,180,0);
        return p.serverLevel().addFreshEntity(m)?m.getUUID():null;
    }
    private static void moveIfPresent(ServerPlayer p,UUID id,double x,double z,float yaw) {
        if(id!=null&&p.serverLevel().getEntity(id) instanceof Mob m)
            m.moveTo(origin.x+x,origin.y,origin.z+z,yaw,0);
    }
    private static void aim(ServerPlayer p) {aim(p,0);}
    private static void aim(ServerPlayer p,float pitch) {
        p.connection.teleport(origin.x,origin.y,origin.z,0,pitch);
        p.setDeltaMovement(Vec3.ZERO);p.hurtMarked=true;
    }
    private static void server(Minecraft mc,Consumer<ServerPlayer> task) {
        var level=mc.getSingleplayerServer();
        if(level==null||mc.player==null)return;
        UUID id=mc.player.getUUID();
        level.execute(()->{var p=level.getPlayerList().getPlayer(id);if(p!=null)task.accept(p);});
    }
    private static synchronized void check(String id,boolean pass,String details) {
        checks++;if(!pass)failures++;
        LOG.info("OMNI_MOB_ASSIMILATION_CHECK {} pass={} {}",id,pass,details);
    }
    private static void tap(String action,String arg) { OmniInput.send(action,arg,Phase.TAP); }
    private static void capture(Minecraft mc,String label) {
        var server=mc.getSingleplayerServer();if(server==null)return;
        Screenshot.grab(mc.gameDirectory,server.getWorldData().getLevelName()+"-mob-"+label+".png",
                mc.getMainRenderTarget(),result->LOG.info("OMNI_MOB_ASSIMILATION_CAPTURE {} {}",label,result.getString()));
    }
}
