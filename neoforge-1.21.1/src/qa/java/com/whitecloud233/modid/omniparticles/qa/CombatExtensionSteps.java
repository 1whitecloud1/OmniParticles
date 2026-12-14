package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.render.CombatAppearance;
import com.whitecloud233.modid.omniparticles.combat.CombatHit;
import com.whitecloud233.modid.omniparticles.combat.MorphResources;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Development-only native play through the public wheel/key intents; World fixtures are isolated. */
final class CombatExtensionSteps {
    private static final Logger LOG=LoggerFactory.getLogger("OmniNativeQA");
    private static final Map<String,Integer> PAID=new HashMap<>();
    private static boolean listening;
    private static UUID owner,mob,arrow;
    private static Vec3 home;
    private static BlockPos fixtureAnchor;
    private static int checks,failures, capacity;
    private static float redBefore,wounded,leapY,oldFoodSaturation;
    private static int oldFood;

    private CombatExtensionSteps() {}

    static void step(Minecraft mc,int tick) {
        switch(tick) {
            case 1 -> server(mc,CombatExtensionSteps::fixture);
            case 3 -> select("wings");
            case 7 -> select("halo");
            case 11 -> select("claw");
            case 15 -> {
                var look=CombatAppearance.look(mc.player);
                check("three_accessories_render_state",look!=null&&look.wingOn()&&look.haloOn()&&look.clawOn()
                        && look.wingMax()==12&&look.haloMax()==6&&look.hidden().cardinality()>0,
                        look==null?"not sent":"cells="+look.hidden().cardinality());
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            }
            case 17 -> shot(mc,"organ-stack");
            case 19 -> {
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                select("wings");
                server(mc,p -> {
                    capacity=MorphResources.available(p);
                    check("body_socket_disjoint",capacity>0&&capacity<1728,"free="+capacity);
                });
            }
            case 22 -> h(Phase.TAP);
            case 29 -> server(mc,p -> check("wing_feather_hit",paid("wings_feather")==1,
                    "health="+health(p)+" hits="+paid("wings_feather")));
            case 32 -> j(Phase.TAP);
            case 37 -> {
                var look=CombatAppearance.look(mc.player);
                check("wing_recall_slots",look!=null&&look.wings()==(1<<look.wingMax())-1,
                        look==null?"missing owner state":"mask="+look.wings());
            }
            case 40 -> {
                select("halo");
                server(mc,p -> resetMob(p,4.8));
            }
            case 43 -> h(Phase.TAP);
            case 49 -> {
                var look=CombatAppearance.look(mc.player);
                check("halo_escrow",look!=null&&Integer.bitCount(look.halo())==look.haloMax()-3,
                        look==null?"missing owner state":"mask="+look.halo());
            }
            case 59 -> server(mc,p -> check("halo_mark_pulse",paid("halo_mark")>=1,
                    "health="+health(p)+" hits="+paid("halo_mark")));
            case 62 -> j(Phase.PRESS);
            case 73 -> j(Phase.RELEASE);
            case 75 -> {
                var look=CombatAppearance.look(mc.player);
                check("halo_ring_deployed",look!=null&&look.ringOut()&&look.halo()==0,
                        look==null?"missing owner state":"mask="+look.halo());
                shot(mc,"halo-ring");
            }
            case 77 -> OmniInput.send("special_recall","",Phase.TAP);
            case 83 -> {
                var look=CombatAppearance.look(mc.player);
                check("halo_ring_return",look!=null&&!look.ringOut()&&look.halo()>0,
                        look==null?"missing owner state":"mask="+look.halo());
                server(mc,p -> resetMob(p,6));
                j(Phase.TAP);
            }
            case 86 -> server(mc,CombatExtensionSteps::hostileShot);
            case 93 -> server(mc,p -> check("halo_guard_projectile",arrow!=null&&p.serverLevel().getEntity(arrow)==null
                    && p.getHealth()==redBefore,
                    "health="+p.getHealth()+" shot="+(arrow==null?"not spawned":p.serverLevel().getEntity(arrow))));
            case 95 -> select("detach:halo");
            case 97 -> {
                select("claw");
                server(mc,p -> resetMob(p,4));
            }
            case 101 -> { h(Phase.PRESS); h(Phase.CANCEL); }
            case 106 -> server(mc,p -> check("claw_cancel",paid("claw_sweep")+paid("claw_slam")==0,
                    "health="+health(p)));
            case 109 -> h(Phase.TAP);
            case 116 -> server(mc,p -> check("claw_sweep",paid("claw_sweep")==1,"health="+health(p)));
            case 122 -> server(mc,p -> resetMob(p,2.7));
            case 124 -> h(Phase.PRESS);
            case 145 -> h(Phase.RELEASE);
            case 147 -> server(mc,p -> check("claw_slam_once",paid("claw_slam")==1,"health="+health(p)));
            case 150 -> select("detach:wings");
            case 153 -> server(mc,p -> leapY=(float)p.getY());
            case 155 -> j(Phase.PRESS);
            case 164 -> {
                j(Phase.RELEASE);
                server(mc,p -> check("claw_leap",p.getY()>leapY+.4 || p.getDeltaMovement().y>.4,
                        "y="+p.getY()+" start="+leapY+" vel="+p.getDeltaMovement()));
            }
            case 167 -> select("clear_organs");
            case 169 -> server(mc,p -> {
                check("sockets_returned",MorphResources.available(p)==1728,"free="+MorphResources.available(p));
                p.setDeltaMovement(Vec3.ZERO); p.hurtMarked=true;
                p.connection.teleport(home.x,home.y,home.z,0,0); p.resetFallDistance();
                resetMob(p,6); p.heal(p.getMaxHealth());
                p.getFoodData().setFoodLevel(16);
                redBefore=p.getHealth();
            });
            case 177 -> server(mc,p -> {
                var actor=actor(p);
                if(actor!=null) p.hurt(p.damageSources().mobAttack(actor),4);
                wounded=p.getHealth();
            });
            case 182 -> server(mc,p -> {
                int expected=1728-Math.round((1f-p.getHealth()/p.getMaxHealth())*1728);
                check("confirmed_red_heart_wound",wounded<redBefore&&MorphResources.available(p)==expected
                        && expected<1728,"health="+p.getHealth()+" free="+MorphResources.available(p)+" expected="+expected);
            });
            case 184 -> shift(mc,true);
            case 200 -> shift(mc,false);
            case 202 -> server(mc,p -> check("single_wound_credit",p.getHealth()>wounded&&p.getHealth()<=wounded+1.411
                    && MorphResources.available(p)<1728,"health="+p.getHealth()+" base="+wounded));
            case 204 -> server(mc,p -> {
                p.heal(p.getMaxHealth());
                p.removeEffect(MobEffects.ABSORPTION);
                p.getFoodData().setFoodLevel(oldFood);
                p.getFoodData().setSaturation(oldFoodSaturation);
                var target=actor(p); if(target!=null) target.discard();
                fixtureAnchor=p.blockPosition().offset(0,1,7);
            });
            case 208 -> select("tether");
            case 210 -> h(Phase.TAP);
            case 214 -> server(mc,p -> {
                check("tether_rejects_empty_air",MorphResources.available(p)==1728,"free="+MorphResources.available(p));
                if(fixtureAnchor!=null) p.serverLevel().setBlockAndUpdate(fixtureAnchor,Blocks.COBBLESTONE.defaultBlockState());
            });
            case 217 -> h(Phase.TAP);
            case 224 -> server(mc,p -> check("tether_160_cells",MorphResources.available(p)==1568,
                    "free="+MorphResources.available(p)));
            case 226 -> h(Phase.TAP);
            case 230 -> server(mc,p -> {
                check("tether_returned",MorphResources.available(p)==1728,"free="+MorphResources.available(p));
                if(fixtureAnchor!=null) p.serverLevel().setBlockAndUpdate(fixtureAnchor,Blocks.AIR.defaultBlockState());
                p.setDeltaMovement(Vec3.ZERO); p.hurtMarked=true;
                p.connection.teleport(home.x,home.y,home.z,0,0);
            });
            case 234 -> select("decoy");
            case 236 -> h(Phase.TAP);
            case 242 -> server(mc,p -> check("decoy_native_actor",decoys(p)==1&&MorphResources.available(p)==864,
                    "entities="+decoys(p)+" free="+MorphResources.available(p)));
            case 245 -> h(Phase.TAP);
            case 248 -> server(mc,p -> check("decoy_recall",decoys(p)==0&&MorphResources.available(p)==1728,
                    "entities="+decoys(p)+" free="+MorphResources.available(p)));
            case 251 -> select("camouflage");
            case 253 -> h(Phase.TAP);
            case 264 -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            case 269 -> {
                var look=CombatAppearance.look(mc.player);
                check("camouflage_perfect_state",look!=null&&look.camouflaged(),
                        look==null?"missing owner state":"flags="+look.flags());
                shot(mc,"camouflage");
            }
            case 271 -> { mc.options.setCameraType(CameraType.FIRST_PERSON); select("body"); }
            case 273 -> server(mc,p -> {
                LOG.info("OMNI_P4_EXT_RESULT pass={} checks={} failures={} actualHits={}",checks==22&&failures==0,checks,failures,PAID);
                owner=mob=arrow=null;
            });
            default -> { }
        }
    }

    private static void fixture(ServerPlayer p) {
        if(!listening) { NeoForge.EVENT_BUS.addListener(CombatExtensionSteps::receipt); listening=true; }
        owner=p.getUUID(); mob=arrow=null;
        PAID.clear(); checks=failures=0;
        p.connection.teleport(p.getX(),p.getY(),p.getZ(),0,0);
        home=p.position();
        oldFood=p.getFoodData().getFoodLevel(); oldFoodSaturation=p.getFoodData().getSaturationLevel();
        p.heal(p.getMaxHealth());
        var target=EntityType.VINDICATOR.create(p.serverLevel());
        if(target==null) return;
        target.setNoAi(true); target.setNoGravity(true); target.setSilent(true);
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        target.setHealth(200);
        target.moveTo(home.x,home.y,home.z+4,180,0);
        if(p.serverLevel().addFreshEntity(target)) mob=target.getUUID();
        LOG.info("OMNI_P4_EXT_FIXTURE mode={} home={} actor={}",p.gameMode.getGameModeForPlayer(),home,mob);
    }

    private static void hostileShot(ServerPlayer p) {
        var source=actor(p);
        if(source==null) return;
        redBefore=p.getHealth();
        Arrow shot=new Arrow(p.serverLevel(),source,net.minecraft.world.item.Items.ARROW.getDefaultInstance(),null);
        shot.setPos(p.getX(),p.getY()+.98,p.getZ()+1.4);
        shot.setDeltaMovement(0,0,-.85);
        if(p.serverLevel().addFreshEntity(shot)) arrow=shot.getUUID();
    }

    private static Vindicator actor(ServerPlayer p) {
        return mob!=null&&p.serverLevel().getEntity(mob) instanceof Vindicator a ? a:null;
    }

    private static void resetMob(ServerPlayer p,double distance) {
        var target=actor(p); if(target==null) return;
        target.setDeltaMovement(Vec3.ZERO);
        target.teleportTo(home.x,home.y,home.z+distance);
    }
    private static float health(ServerPlayer p) { var a=actor(p); return a==null?Float.NaN:a.getHealth(); }
    private static long decoys(ServerPlayer p) {
        return p.serverLevel().getEntities(p,p.getBoundingBox().inflate(9),
                actor -> net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(actor.getType()).getPath().contains("decoy")).size();
    }

    private static void receipt(CombatHit hit) {
        if(!hit.getAttacker().getUUID().equals(owner)||!hit.getTarget().getUUID().equals(mob)) return;
        int n=PAID.merge(hit.getSkill(),1,Integer::sum);
        LOG.info("OMNI_P4_EXT_APPLIED skill={} hits={} actual={} coatingSnapshot={}",
                hit.getSkill(),n,hit.getActualDamage(),hit.hasCoatingSnapshot());
    }
    private static int paid(String key) { return PAID.getOrDefault(key,0); }

    private static synchronized void check(String name,boolean pass,String details) {
        checks++; if(!pass) failures++;
        LOG.info("OMNI_P4_EXT_{} pass={} {}",name,pass,details);
    }

    private static void server(Minecraft mc,Consumer<ServerPlayer> action) {
        var server=mc.getSingleplayerServer();
        if(server==null||mc.player==null) return;
        UUID id=mc.player.getUUID();
        server.execute(() -> {
            ServerPlayer p=server.getPlayerList().getPlayer(id);
            if(p!=null) action.accept(p);
        });
    }

    private static void shift(Minecraft mc,boolean press) {
        if(mc.player!=null) mc.player.connection.send(new ServerboundPlayerCommandPacket(mc.player,
                press?ServerboundPlayerCommandPacket.Action.PRESS_SHIFT_KEY
                        :ServerboundPlayerCommandPacket.Action.RELEASE_SHIFT_KEY));
    }

    private static void shot(Minecraft mc,String key) {
        var server=mc.getSingleplayerServer();
        if(server==null) return;
        String name=server.getWorldData().getLevelName()+"-p4-"+key+".png";
        Screenshot.grab(mc.gameDirectory,name,mc.getMainRenderTarget(),
                result -> LOG.info("OMNI_P4_EXT_SCREEN {} {}",key,result.getString()));
    }

    private static void select(String id) { OmniInput.send("special",id,Phase.TAP); }
    private static void h(Phase phase) { OmniInput.send("primary","",phase); }
    private static void j(Phase phase) { OmniInput.send("secondary","",phase); }
}
