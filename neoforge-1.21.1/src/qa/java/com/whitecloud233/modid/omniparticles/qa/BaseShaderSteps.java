package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.combat.GrainDecoy;
import com.whitecloud233.modid.omniparticles.combat.MorphResources;
import com.whitecloud233.modid.omniparticles.elements.ElementLoadout;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxCue;
import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxRenderer;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Real input/game settlements feed the original shader adapter; not a synthetic renderer driver. */
public final class BaseShaderSteps {
    private static final Logger LOG=LoggerFactory.getLogger("OmniNativeQA");
    private static Vec3 start,wrapFirst;
    private static BlockPos wall,sample;
    private static UUID wrapTarget;
    private static CameraType oldView;
    private static int checks,failures;
    private static float hurt;
    private static volatile int beforeRope;
    private static volatile boolean hurtAccepted;
    private static boolean allLinked;

    private BaseShaderSteps() {}

    public static void step(Minecraft mc,int tick) {
        switch(tick) {
            case 0 -> {
                oldView=mc.options.getCameraType();
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                checks=failures=0;hurt=0;hurtAccepted=false;beforeRope=0;
                start=wrapFirst=null; wall=sample=null;wrapTarget=null;
                tap("restore","");
                allLinked=BedrockFxRenderer.ready(0,80)&&BedrockFxRenderer.ready(1,80)&&BedrockFxRenderer.ready(4,0)
                    &&BedrockFxRenderer.ready(5,0)&&BedrockFxRenderer.ready(7,2)&&BedrockFxRenderer.ready(7,3)
                    &&BedrockFxRenderer.ready(12,0)&&BedrockFxRenderer.ready(12,1);
                check("linked_base_lanes",allLinked,"from shader loader");
            }
            case 3 -> server(mc,p->{
                start=p.position();
                at(p,start,180,0);
                p.getFoodData().setFoodLevel(16);p.getFoodData().setSaturation(0);
                MorphResources.refund(p,100);
            });
            case 5, 191, 271 -> tap("become_human","");
            case 13 -> server(mc,p->{
                float before=p.getHealth();
                hurtAccepted=p.hurt(p.damageSources().generic(),6);
                hurt=p.getHealth();
                check("wound_is_real_health_loss",hurtAccepted && before-hurt>4,"health="+before+"->"+hurt);
            });
            case 17 -> server(mc,p->at(p,start,72,22));
            case 24 -> {
                BedrockFxCue mound=cue(0,80);
                check("wound_mound_actual_draw",mound!=null&&draw(0,80)>0&&mound.a()[3]>8&&mound.c()[0]>=2048,
                    "mound="+(mound!=null)+" gpu="+draw(0,80)+" remainder="+(mound==null?0:mound.a()[3]));
                image(mc,"wound-mound");
            }
            case 27 -> server(mc,p->at(p,start.add(0,0,.82),72,22));
            case 31 -> {
                BedrockFxCue home=cue(1,80);
                check("hurt_stitch_arrival",home!=null&&draw(1,80)>0&&home.a()[3]==.4f&&home.b()[2]==1&&
                    home.b()[0]==18&&home.b()[1]==4&&BedrockFxRenderer.activeCount(0)==0,"gpu="+draw(1,80));
                image(mc,"wound-return");
            }
            case 48 -> {
                check("wound_return_clean",BedrockFxRenderer.activeCount(1)==0,"no trail left");
                server(mc,p->check("wound_heals_once",p.getHealth()>hurt&&p.getHealth()<hurt+2.3f,
                    "hp="+p.getHealth()+" initial loss state="+hurt));
            }
            case 52 -> server(mc,BaseShaderSteps::ropeSetup);
            case 55 -> tap("special","tether");
            case 60, 74, 108, 120, 141 -> tap("primary","");
            // Turn after the server has the tether endpoint to avoid player occlusion.
            // Restore the precise first-person aim before the break request.
            case 64, 76 -> mc.player.setYRot(mc.player.getYRot()+32);
            case 66 -> {
                var rope=cue(4,0);
                boolean hit=rope!=null&&wall!=null&&new AABB(wall).inflate(.04).contains(ropeEndpoint(rope))
                        &&rope.c()[1]>=0&&rope.c()[1]<=5&&rope.c()[2]>4&&rope.c()[0]>=2048;
                check("rope_face_gpu_not_mirrored",hit&&draw(4,0)>0,"gpu="+draw(4,0)+" anchor="+(rope==null?null:ropeEndpoint(rope)));
                image(mc,"rope-third");
                mc.player.setYRot(mc.player.getYRot()-32);
                mc.options.setCameraType(CameraType.FIRST_PERSON);
            }
            case 71 -> image(mc,"rope-first");
            case 73 -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            case 78 -> {
                check("release_rope_break_gpu",BedrockFxRenderer.activeCount(4)==0&&cue(5,0)!=null&&draw(5,0)>0,"gpu="+draw(5,0));
                image(mc,"rope-break");
            }
            case 91 -> {
                check("rope_shader_expires",BedrockFxRenderer.activeCount(5)==0,"no queued proxy");
                server(mc,p->check("rope_claim_returned",MorphResources.available(p)>=beforeRope,
                    "available="+MorphResources.available(p)+" old="+beforeRope));
            }
            case 98 -> server(mc,p->{
                if(wall!=null&&p.level().getBlockState(wall).is(Blocks.STONE))p.level().removeBlock(wall,false);
                p.setHealth(p.getMaxHealth());
                at(p,start,0,0);
            });
            case 103 -> tap("special","decoy");
            case 115 -> server(mc,p->{
                check("native_decoy_exists_for_recall",decoy(p)!=null,"native actor with owner");
                at(p,start.add(0,0,-3.8),30,10);
            });
            case 124 -> {
                var recall=cue(1,80);
                check("decoy_returns_without_stitch",recall!=null&&recall.b()[2]==0&&recall.c()[0]>=2048&&draw(1,80)>0,
                    "gpu="+draw(1,80));
                image(mc,"decoy-return");
            }
            case 134 -> check("decoy_recall_cleanup",BedrockFxRenderer.activeCount(1)==0,"quiet return done");
            case 146 -> server(mc,p->at(p,start.add(0,0,-7.5),27,9));
            case 150 -> server(mc,p->{
                var decoy=decoy(p);
                check("decoy_real_destruction",decoy!=null&&decoy.hurt(p.damageSources().generic(),40)&&decoy.isDeadOrDying(),
                    "native lethal hit");
            });
            case 156 -> {
                var breaking=cue(7,2);
                check("decoy_7_2_gpu",breaking!=null&&breaking.c()[0]>=2048&&draw(7,2)>0&&cue(1,80)==null,
                    "gpu="+draw(7,2)+" without duplicate return");
                image(mc,"decoy-shatter");
            }
            case 177 -> check("decoy_break_cleanup",BedrockFxRenderer.activeCount(7,2)==0,"timed break completed");
            case 182, 264, 378 -> tap("restore","");
            case 197 -> tap("become_swarm","");
            case 201 -> server(mc,BaseShaderSteps::placeWrapTarget);
            case 205 -> OmniInput.send("primary","",Phase.PRESS);
            case 219 -> OmniInput.send("primary","",Phase.RELEASE);
            case 225 -> {
                var one=cue(12,0);var two=cue(12,1);
                wrapFirst=one==null?null:one.origin();
                check("swarm_wrap_500_in_two_gpu_bands",one!=null&&two!=null&&one.origin().equals(two.origin())&&
                    Math.abs(one.a()[0]-.6)<.02&&one.a()[1]>1.7&&one.c()[0]==two.c()[0]&&draw(12,0)>0&&draw(12,1)>0,
                    "bands="+draw(12,0)+"/"+draw(12,1));
                image(mc,"swarm-wrap");
            }
            case 230 -> server(mc,p->{
                if(wrapTarget!=null&&p.serverLevel().getEntity(wrapTarget) instanceof LivingEntity target)
                    target.teleportTo(target.getX()+.85,target.getY(),target.getZ());
            });
            case 235 -> {
                var one=cue(12,0);var two=cue(12,1);
                check("swarm_follows_target",wrapFirst!=null&&one!=null&&two!=null&&one.origin().x>wrapFirst.x+.5&&
                    one.origin().equals(two.origin()),"moving wrapped target");
            }
            case 258 -> {
                check("swarm_both_bands_clear",BedrockFxRenderer.activeCount(12)==0,"timed wrap complete");
                server(mc,p->removeTarget(p));
            }
            case 276 -> server(mc,BaseShaderSteps::materials);
            case 280 -> tap("equip_element","steam");
            case 287 -> check("mixture_no_precast_frame",BedrockFxRenderer.activeCount(7,3)==0,"semantic producer not timer");
            case 289, 355 -> tap("element_burst","");
            case 298 -> {
                var steam=cue(7,3);
                check("steam_7_3_exact_materials",mix(steam,0xf8fdfd,0x8e3f1f,64,1)&&draw(7,3)>0,
                    "gpu="+draw(7,3)+" swatches="+(steam==null?null:java.util.Arrays.toString(steam.a())));
                image(mc,"mixture-steam");
            }
            case 319 -> check("mixture_preset_cleanup",BedrockFxRenderer.activeCount(7,3)==0,"1.2-second original burst");
            case 324 -> server(mc,p->prepareSample(p,false));
            case 330 -> tap("equip_element","sample_shell");
            case 335 -> server(mc,p->prepareSample(p,true));
            case 341 -> tap("equip_element","sample_core");
            case 347 -> server(mc,p->{
                check("free_mixture_server_samples",ElementLoadout.free(p),"nonpreset material pair");
                if(sample!=null)p.level().removeBlock(sample,false);
                at(p,start,0,9);
            });
            case 364 -> {
                var free=cue(7,3);
                check("free_7_3_exact_materials",mix(free,0x7e7e7e,0xb01905,38.4f,0)&&draw(7,3)>0,
                    "gpu="+draw(7,3)+" swatches="+(free==null?null:java.util.Arrays.toString(free.a())));
                image(mc,"mixture-free");
            }
            case 385 -> {
                check("all_base_cues_clear",BedrockFxRenderer.activeCount(0)+BedrockFxRenderer.activeCount(1)
                    +BedrockFxRenderer.activeCount(4)+BedrockFxRenderer.activeCount(5)+BedrockFxRenderer.activeCount(12)
                    +BedrockFxRenderer.activeCount(7,2)+BedrockFxRenderer.activeCount(7,3)==0,"no leaked tracking slots");
                LOG.info("OMNI_SHADER_BASE_RESULT pass={} checks={} failed={}",failures==0,checks,failures);
                mc.options.setCameraType(oldView);
            }
            default -> {}
        }
    }

    private static void ropeSetup(ServerPlayer p) {
        at(p,start,0,0);
        wall=BlockPos.containing(start).offset(5,1,8);
        p.level().setBlock(wall,Blocks.STONE.defaultBlockState(),3);
        look(p,start,Vec3.atCenterOf(wall));
        beforeRope=MorphResources.available(p);
    }
    private static void placeWrapTarget(ServerPlayer p) {
        at(p,start,0,-5);
        var target=EntityType.VINDICATOR.create(p.serverLevel());
        if(target==null)return;
        target.setNoAi(true);target.setSilent(true);
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        target.setHealth(100);
        var at=start.add(0,0,4.7);
        target.moveTo(at.x,at.y,at.z,180,0);
        if(p.serverLevel().addFreshEntity(target))wrapTarget=target.getUUID();
    }
    private static void removeTarget(ServerPlayer p) {
        if(wrapTarget!=null&&p.serverLevel().getEntity(wrapTarget)!=null)p.serverLevel().getEntity(wrapTarget).discard();
        wrapTarget=null;
    }
    private static void materials(ServerPlayer p) {
        p.getInventory().setItem(13,new ItemStack(Items.POWDER_SNOW_BUCKET));
        p.getInventory().setItem(14,new ItemStack(Items.MAGMA_BLOCK));
        p.getInventory().setItem(15,new ItemStack(Items.STONE));
        p.getInventory().setItem(16,new ItemStack(Items.REDSTONE_BLOCK));
        at(p,start,0,10);
        MorphResources.refund(p,100);
    }
    private static void prepareSample(ServerPlayer p,boolean core) {
        sample=BlockPos.containing(start).south(3).above();
        p.level().setBlock(sample,(core?Blocks.REDSTONE_BLOCK:Blocks.STONE).defaultBlockState(),3);
        look(p,start,Vec3.atCenterOf(sample));
    }
    private static GrainDecoy decoy(ServerPlayer p) {
        return p.level().getEntitiesOfClass(GrainDecoy.class,p.getBoundingBox().inflate(12),
            entity->entity.isAlive()&&p.getUUID().equals(entity.getOwnerUUID())).stream().findFirst().orElse(null);
    }
    private static Vec3 ropeEndpoint(BedrockFxCue c) {
        float[] b=c.b();
        return c.origin().add(-b[0]/16d,b[1]/16d,-b[2]/16d);
    }
    private static boolean mix(BedrockFxCue cue,int shell,int core,float radius,int recipe) {
        return cue!=null&&cue.a()[0]==shell&&cue.a()[1]==core&&Math.abs(cue.a()[2]-radius)<.01&&cue.a()[3]==recipe;
    }
    private static BedrockFxCue cue(int mode,int param) {
        return BedrockFxRenderer.activeCues(mode,param).stream().findFirst().orElse(null);
    }
    private static long draw(int mode,int param) {return BedrockFxRenderer.drawnCount(mode,param);}
    private static void look(ServerPlayer p,Vec3 feet,Vec3 where) {
        var d=where.subtract(feet.add(0,p.getEyeHeight(),0));
        at(p,feet,(float)Math.toDegrees(Math.atan2(-d.x,d.z)),
            (float)Math.toDegrees(Math.atan2(-d.y,d.horizontalDistance())));
    }
    private static void at(ServerPlayer p,Vec3 feet,float yaw,float pitch) {
        p.connection.teleport(feet.x,feet.y,feet.z,yaw,pitch);
        p.setDeltaMovement(Vec3.ZERO);p.hurtMarked=true;
    }
    private static void tap(String key,String arg) {OmniInput.send(key,arg,Phase.TAP);}
    private static void server(Minecraft mc,Consumer<ServerPlayer> fn) {
        var s=mc.getSingleplayerServer();
        if(s==null||mc.player==null)return;
        UUID uuid=mc.player.getUUID();
        s.execute(()->{
            var p=s.getPlayerList().getPlayer(uuid);
            if(p!=null)fn.accept(p);
        });
    }
    private static synchronized void check(String id,boolean ok,String detail) {
        checks++;if(!ok)failures++;
        LOG.info("OMNI_SHADER_BASE_CHECK name={} pass={} {}",id,ok,detail);
    }
    private static void image(Minecraft mc,String suffix) {
        var s=mc.getSingleplayerServer();
        if(s==null)return;
        var label=s.getWorldData().getLevelName()+"-base-shader-"+suffix+".png";
        Screenshot.grab(mc.gameDirectory,label,mc.getMainRenderTarget(),receipt->LOG.info(
            "OMNI_SHADER_BASE_CAPTURE name={} {}",suffix,receipt.getString()));
    }
}
