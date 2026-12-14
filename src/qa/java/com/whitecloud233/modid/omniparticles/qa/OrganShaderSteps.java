package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.render.CombatAppearance;
import com.whitecloud233.modid.omniparticles.combat.CombatHit;
import com.whitecloud233.modid.omniparticles.elements.ElementLoadout;
import com.whitecloud233.modid.omniparticles.elements.ElementSurplus;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxRenderer;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Real integrated client, native H/J routes, actual survival damage and 8 independent GPU paths. */
public final class OrganShaderSteps {
    private static final Logger LOG=LoggerFactory.getLogger("OmniNativeQA");
    private static final int MODE=32;
    private static final long[] BASE=new long[8], BEFORE=new long[8];
    private static final Map<String,Integer> PAID=new HashMap<>();
    private static CameraType camera;
    private static CameraType evidenceView;
    private static boolean listener, oldShift, sawAftershock;
    private static Vec3 home;
    private static UUID owner, target, arrow;
    private static float beforeArrow;
    private static int tests,failed;
    private static ItemStack[] saved;

    private OrganShaderSteps() {}

    public static void step(Minecraft mc,int t) {
        switch(t) {
            case 0 -> {
                camera=mc.options.getCameraType();evidenceView=null;sawAftershock=false;
                oldShift=mc.options.keyShift.isDown();
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                tap("restore","");
                synchronized(OrganShaderSteps.class) { tests=failed=0; PAID.clear(); }
                for(int i=0;i<8;i++)BASE[i]=BEFORE[i]=draw(i);
                check("all_lanes_linked",java.util.stream.IntStream.range(0,8).allMatch(p->BedrockFxRenderer.ready(MODE,p)),
                    "eight lane links");
            }
            case 6 -> tap("select_form","human");
            case 10 -> server(mc,OrganShaderSteps::fixture);
            case 14 -> {tap("equip_element","clear"); tap("special","wings");}
            case 18 -> {baseline(0);h(Phase.TAP);}
            case 22 -> {screenshot(mc,"01-feather-flight"); startEvidenceView(mc);}
            case 24 -> finishEvidenceView(mc,"01b-feather-flight-first");
            case 29 -> {
                visual("feather_planted",0,1);
                server(mc,p->check("real_feather_damage",paid("wings_feather")>0,"hp="+health(p)));
                screenshot(mc,"02-feather-planted");
                startEvidenceView(mc);
            }
            case 30 -> finishEvidenceView(mc,"02b-feather-planted-first");
            case 31 -> {baseline(1);j(Phase.TAP);}
            case 35 -> {visual("feather_recall_arc",1,1); screenshot(mc,"03-recall"); startEvidenceView(mc);}
            case 37 -> finishEvidenceView(mc,"03b-recall-first");
            case 44 -> {
                var look=CombatAppearance.look(mc.player);
                check("feather_recall_escrow",look!=null&&look.wings()==(1<<look.wingMax())-1,
                    look==null?"no look":"wings="+look.wings());
            }
            case 48 -> server(mc,p->align(p,12));
            case 52 -> {baseline(1);j(Phase.TAP);}
            case 57 -> {
                visual("dynamic_flight_wake",1,1);
                server(mc,p->check("gust_server_travel",p.position().distanceToSqr(home)>.5,
                    "offset="+p.position().subtract(home)));
                screenshot(mc,"04-flight-wake");
            }
            case 60 -> {baseline(1);shift(mc,true);}
            case 65 -> {
                var look=CombatAppearance.look(mc.player);
                check("shield_input",look!=null&&look.wingPose()==3,look==null?"no look":"pose="+look.wingPose());
                visual("shield_wave",1,1);
                screenshot(mc,"05-wing-shield");
            }
            case 71 -> shift(mc,false);
            case 75 -> tap("special","clear_organs");
            case 78 -> server(mc,p->align(p,11));
            case 83 -> {tap("equip_element","pulse"); tap("special","wings");}
            case 93 -> {baseline(1);j(Phase.TAP);}
            case 99 -> {visual("pulse_rocket",1,1); screenshot(mc,"06-pulse-rocket");
                server(mc,p->check("rocket_recipe",recipe(p,"pulse"),"pulsed="+recipe(p,"pulse")));
            }
            case 107 -> j(Phase.TAP);
            case 114 -> server(mc,p->align(p,12));
            case 117 -> {baseline(0);baseline(1);h(Phase.PRESS);}
            case 127 -> h(Phase.RELEASE);
            case 131 -> {visual("feather_barrage_clusters",0,2);visual("barrage_cone",1,1);screenshot(mc,"07-feather-barrage");}
            case 142 -> tap("special","clear_organs");
            case 147 -> {tap("equip_element","clear"); tap("special","halo"); server(mc,p->align(p,6.9));}
            case 153 -> {baseline(2);h(Phase.TAP);}
            case 161 -> {visual("orbiting_prisms",2,1);screenshot(mc,"08-orbit-prism");}
            case 169 -> {baseline(3);j(Phase.PRESS);}
            case 179 -> j(Phase.RELEASE);
            case 185 -> {
                visual("deployed_ring",3,1);
                var look=CombatAppearance.look(mc.player);
                check("ring_inventory",look!=null&&look.ringOut()&&look.halo()==0,look==null?"no look":"halo="+look.halo());
                screenshot(mc,"09-ring-attack");
                j(Phase.TAP);
            }
            case 191 -> {
                var look=CombatAppearance.look(mc.player);
                check("ring_guard",look!=null&&look.ringOut()&&look.guard()&&active(3)==1,
                    look==null?"no look":"flags="+look.flags());
                screenshot(mc,"10-ring-guard");tap("special_recall","");
            }
            case 197 -> check("ring_cleanup",active(3)==0,"active="+active(3));
            case 199 -> {tap("equip_element","storm");server(mc,p->align(p,7));}
            case 205 -> {baseline(2);baseline(4);server(mc,OrganShaderSteps::hostileArrow);}
            case 211 -> {
                visual("deflection_prism",2,1);
                visual("parry_and_lightning",4,2);
                server(mc,p->check("real_parry",arrow!=null&&p.serverLevel().getEntity(arrow)==null
                    && p.getHealth()==beforeArrow,"hp="+p.getHealth()+" expected="+beforeArrow));
                screenshot(mc,"11-storm-intercept");
            }
            case 219 -> {baseline(4);h(Phase.PRESS);}
            case 229 -> h(Phase.RELEASE);
            case 237 -> {visual("prism_volley_beam",4,1);screenshot(mc,"12-halo-volley"); startEvidenceView(mc);
                server(mc,p->check("volley_target_hit",paid("halo_volley")>0,"hp="+health(p)));
            }
            case 238 -> finishEvidenceView(mc,"12b-halo-volley-first");
            case 244 -> {tap("special","clear_organs");tap("equip_element","clear");}
            case 251 -> {tap("special","claw");server(mc,p->align(p,3.9));}
            case 261 -> {baseline(5);h(Phase.TAP);}
            case 267 -> {
                visual("sweep",5,1);screenshot(mc,"13-claw-sweep");
                server(mc,p->check("sweep_target_hit",paid("claw_sweep")>0,"hp="+health(p)));
            }
            case 274 -> server(mc,p->align(p,5.2));
            case 280 -> {baseline(5);j(Phase.TAP);}
            case 285 -> {
                visual("hook",5,1);screenshot(mc,"14-claw-hook");
                server(mc,p->check("hook_target_hit",paid("claw_hook")>0,"hp="+health(p)));
            }
            case 318 -> server(mc,p->align(p,6));
            case 324 -> {baseline(6);j(Phase.PRESS);}
            case 333 -> j(Phase.RELEASE);
            case 337 -> {visual("leap",6,1);screenshot(mc,"15-claw-leap");}
            case 348 -> {tap("equip_element","steam"); server(mc,p->align(p,2.6));}
            case 355 -> {baseline(6);baseline(7);h(Phase.PRESS);}
            case 370 -> h(Phase.RELEASE);
            case 378 -> {
                visual("steam_slam",6,1);visual("lava_fissures",7,1);
                server(mc,p->check("steam_slam_recipe_and_damage",recipe(p,"steam")&&paid("claw_slam")>0,"hp="+health(p)));
                screenshot(mc,"16-lava-fissures");
            }
            case 440 -> check("timed_ground_expiry",active(7)==0,"active="+active(7));
            case 449 -> {tap("equip_element","water");server(mc,p->align(p,2.8));}
            case 457 -> {baseline(6);h(Phase.PRESS);}
            case 472 -> h(Phase.RELEASE);
            case 480 -> {
                visual("water_tsunami",6,1);check("water_no_false_ground",active(7)==0,"active="+active(7));
                screenshot(mc,"17-water-tsunami");
            }
            case 488,510,532,554,576,598 -> server(mc,p->{
                if(ElementSurplus.stage(p)<3)ElementSurplus.creditCombat(p,4000,true);
            });
            case 608 -> {tap("equip_element","amber");server(mc,p->align(p,3.5));}
            case 616 -> {baseline(6);baseline(7);h(Phase.PRESS);}
            case 632 -> h(Phase.RELEASE);
            case 641 -> {
                visual("amber_ground_crystals",7,1);
                server(mc,p->check("overdrive_recipe",ElementSurplus.stage(p)>=3&&recipe(p,"amber"),
                    "stage="+ElementSurplus.stage(p)));
            }
            case 645,647,649,651,653 -> {
                if(!sawAftershock&&active(6)>=2&&draw(6)>BEFORE[6]) {
                    sawAftershock=true;
                    screenshot(mc,"18-amber-aftershock");
                }
            }
            case 655 -> check("overdrive_aftershock",sawAftershock,"drawDelta="+(draw(6)-BEFORE[6]));
            case 661 -> {tap("special","halo");server(mc,p->align(p,6.5));}
            case 667 -> {baseline(2);h(Phase.TAP);}
            case 675 -> {
                visual("amber_resonant_prisms",2,1);
                baseline(2);
                mc.options.setCameraType(CameraType.FIRST_PERSON);
            }
            case 678 -> {
                visual("resonant_prisms_first_person",2,1);
                screenshot(mc,"19-resonance-first");
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            }
            case 700 -> {tap("equip_element","lantern");tap("special","claw");server(mc,p->align(p,3.3));}
            case 709 -> {baseline(6);baseline(7);h(Phase.PRESS);}
            case 727 -> h(Phase.RELEASE);
            case 740 -> {
                visual("lantern_roots",7,1);
                server(mc,p->check("lantern_recipe",recipe(p,"lantern"),"equipped="+ElementLoadout.equipped(p)));
                screenshot(mc,"20-lantern-roots");
            }
            case 749 -> tap("special","clear_organs");
            case 759 -> {
                check("explicit_cleanup",active(0)+active(2)+active(3)+active(7)==0,
                    "tracks="+active(0)+"/"+active(2)+"/"+active(3)+"/"+active(7));
                long[] diff=new long[8];for(int i=0;i<8;i++)diff[i]=draw(i)-BASE[i];
                check("all_eight_parameters_drawn",Arrays.stream(diff).allMatch(v->v>0),Arrays.toString(diff));
                synchronized(OrganShaderSteps.class) {
                    LOG.info("OMNI_ORGAN_SHADER_RESULT pass={} checks={} failures={} drawDelta={} receipts={}",
                        failed==0,tests,failed,Arrays.toString(diff),PAID);
                }
                tap("equip_element","clear");tap("restore","");
                shift(mc,oldShift);mc.options.setCameraType(camera);
                server(mc,OrganShaderSteps::cleanup);
            }
            default -> {}
        }
    }

    private static void fixture(ServerPlayer p) {
        if(!listener) { NeoForge.EVENT_BUS.addListener(OrganShaderSteps::receipt); listener=true; }
        owner=p.getUUID();target=arrow=null;
        home=p.position();align(p,0);
        var a=EntityType.VINDICATOR.create(p.serverLevel());
        if(a!=null) {
            a.setNoAi(true);a.setNoGravity(true);a.setSilent(true);
            a.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
            a.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            a.setHealth(500);
            a.moveTo(home.x,home.y,home.z+8,180,0);
            if(p.serverLevel().addFreshEntity(a))target=a.getUUID();
        }
        var list=List.of(Items.POWDER_SNOW_BUCKET,Items.MAGMA_BLOCK,Items.OBSIDIAN,Items.LIGHTNING_ROD,
            Items.SLIME_BLOCK,Items.REDSTONE_BLOCK,Items.OAK_LEAVES,Items.GLOWSTONE,Items.SPONGE,
            Items.SEA_LANTERN,Items.HONEY_BLOCK,Items.AMETHYST_BLOCK);
        saved=new ItemStack[list.size()];
        for(int i=0;i<list.size();i++) {
            saved[i]=p.getInventory().getItem(11+i).copy();
            p.getInventory().setItem(11+i,new ItemStack(list.get(i)));
        }
        check("survival_fixture",!p.isCreative()&&target!=null,"actor="+target);
    }

    private static void align(ServerPlayer p,double gap) {
        var a=actor(p);
        // A stage-III body is much taller than the fixture; the real aim gate must still pass.
        float pitch=a!=null&&gap>.1?(float)Math.toDegrees(Math.atan2(p.getEyeHeight()-a.getBbHeight()*.5,gap)):0;
        p.connection.teleport(home.x,home.y,home.z,0,pitch);
        p.setDeltaMovement(Vec3.ZERO);p.hurtMarked=true;p.resetFallDistance();
        if(a!=null){
            a.teleportTo(home.x,home.y,home.z+gap);
            a.setDeltaMovement(Vec3.ZERO);a.setHealth(a.getMaxHealth());a.invulnerableTime=0;
            a.clearFire();a.removeAllEffects();
        }
    }

    private static void hostileArrow(ServerPlayer p) {
        var a=actor(p);if(a==null)return;
        beforeArrow=p.getHealth();
        var shot=new Arrow(p.serverLevel(),a,net.minecraft.world.item.Items.ARROW.getDefaultInstance(),null);
        shot.setPos(p.getX(),p.getY()+Math.min(1.4,p.getEyeHeight()*.84),p.getZ()+2.7);
        shot.setNoGravity(true);shot.setDeltaMovement(0,0,-.85);
        if(p.serverLevel().addFreshEntity(shot))arrow=shot.getUUID();
    }

    private static Vindicator actor(ServerPlayer p) {
        return target!=null&&p.serverLevel().getEntity(target) instanceof Vindicator a?a:null;
    }
    private static float health(ServerPlayer p) {var a=actor(p);return a==null?Float.NaN:a.getHealth();}
    private static boolean recipe(ServerPlayer p,String id) {
        return ElementLoadout.equipped(p).map(element->element.id().equals(id)).orElse(false);
    }
    private static void cleanup(ServerPlayer p) {
        var a=actor(p);if(a!=null)a.discard();
        if(arrow!=null&&p.serverLevel().getEntity(arrow)!=null)p.serverLevel().getEntity(arrow).discard();
        if(saved!=null)for(int i=0;i<saved.length;i++)p.getInventory().setItem(11+i,saved[i]);
        owner=target=arrow=null;saved=null;
    }

    private static synchronized void receipt(CombatHit event) {
        if(event.getAttacker().getUUID().equals(owner)&&event.getTarget().getUUID().equals(target))
            PAID.merge(event.getSkill(),1,Integer::sum);
    }
    private static synchronized int paid(String name) {return PAID.getOrDefault(name,0);}
    private static synchronized void check(String label,boolean pass,String detail) {
        tests++;if(!pass)failed++;
        LOG.info("OMNI_ORGAN_SHADER_{} pass={} {}",label,pass,detail);
    }
    private static int active(int p) {return BedrockFxRenderer.activeCount(MODE,p);}
    private static long draw(int p) {return BedrockFxRenderer.drawnCount(MODE,p);}
    private static void baseline(int p) {BEFORE[p]=draw(p);}
    private static void visual(String label,int p,int activeMinimum) {
        check(label,active(p)>=activeMinimum&&draw(p)>BEFORE[p],
            "param="+p+" active="+active(p)+" drawDelta="+(draw(p)-BEFORE[p]));
    }

    private static void screenshot(Minecraft mc,String stage) {
        var s=mc.getSingleplayerServer();if(s==null)return;
        Screenshot.grab(mc.gameDirectory,s.getWorldData().getLevelName()+"-organ-"+stage+".png",mc.getMainRenderTarget(),
            out->LOG.info("OMNI_ORGAN_SHADER_CAPTURE stage={} {}",stage,out.getString()));
    }
    // Supplement rear-obstructed captures only; never change aim/actors or emit a test cue.
    private static void startEvidenceView(Minecraft mc) {
        evidenceView=mc.options.getCameraType();
        mc.options.setCameraType(CameraType.FIRST_PERSON);
    }

    private static void finishEvidenceView(Minecraft mc,String label) {
        try {
            screenshot(mc,label);
        } finally {
            if(evidenceView!=null) mc.options.setCameraType(evidenceView);
            evidenceView=null;
        }
    }

    private static void shift(Minecraft mc,boolean down) {
        mc.options.keyShift.setDown(down);
        if(mc.player!=null)mc.player.connection.send(new ServerboundPlayerCommandPacket(mc.player,
            down?ServerboundPlayerCommandPacket.Action.PRESS_SHIFT_KEY:ServerboundPlayerCommandPacket.Action.RELEASE_SHIFT_KEY));
    }
    private static void server(Minecraft mc,Consumer<ServerPlayer> run) {
        var s=mc.getSingleplayerServer();if(s==null||mc.player==null)return;
        var id=mc.player.getUUID();
        s.execute(()->{var p=s.getPlayerList().getPlayer(id);if(p!=null)run.accept(p);});
    }
    private static void tap(String event,String argument) {OmniInput.send(event,argument,Phase.TAP);}
    private static void h(Phase phase){OmniInput.send("primary","",phase);}
    private static void j(Phase phase){OmniInput.send("secondary","",phase);}
}
