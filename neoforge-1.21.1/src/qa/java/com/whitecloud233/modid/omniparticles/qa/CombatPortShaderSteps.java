package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.elements.ElementLoadout;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxRenderer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Standalone real-Forge fixture. All casts use normal Omniparticles C2S input, not render injection. */
public final class CombatPortShaderSteps {
    private static final Logger LOG=LoggerFactory.getLogger("OmniNativeQA");
    private static final List<String> COATS=List.of("storm","pulse","lantern","water","steam","amber");
    private static final int START=204,SPAN=86,EXPECTED=27;
    private static final int COMBAT_RECIPE_END=START+COATS.size()*SPAN;
    private static final int LATER_OFFSET=COMBAT_RECIPE_END-480;
    private static final int[] WORDS={2,3,4,5,1,6};
    private static final List<UUID> actors=new ArrayList<>();
    private static final Map<BlockPos,BlockState> blocks=new LinkedHashMap<>();
    private static final Map<Integer,Long> baseline=new HashMap<>();
    private static CameraType prior;
    private static volatile Vec3 origin;
    private static volatile UUID a,b;
    private static int checks,failures;

    private CombatPortShaderSteps() {}

    public static void step(Minecraft mc,int tick) {
        if(tick>=START&&tick<COMBAT_RECIPE_END) {
            recipe(mc,(tick-START)/SPAN,(tick-START)%SPAN);
            return;
        }
        // Let the user-visible four-second J cooldown expire, even between
        // independently equipped recipes. Don't wipe gameplay cooldowns for QA.
        switch(tick>=COMBAT_RECIPE_END?tick-LATER_OFFSET:tick) {
            case 0 -> {
                checks=failures=0; baseline.clear(); a=b=null;
                prior=mc.options.getCameraType();mc.options.setCameraType(CameraType.FIRST_PERSON);
                server(mc,p->{
                    resetWorld(p);
                    origin=Vec3.atBottomCenterOf(p.blockPosition());
                    aim(p,0,0);
                    var goods=List.of(Items.POWDER_SNOW_BUCKET,Items.MAGMA_BLOCK,Items.OBSIDIAN,Items.LIGHTNING_ROD,
                            Items.SLIME_BLOCK,Items.REDSTONE_BLOCK,Items.OAK_LEAVES,Items.GLOWSTONE,Items.SPONGE,
                            Items.SEA_LANTERN,Items.HONEY_BLOCK,Items.AMETHYST_BLOCK);
                    for(int i=0;i<goods.size();i++)p.getInventory().setItem(11+i,new ItemStack(goods.get(i)));
                });
                tap("select_form","human");tap("equip_element","clear");
            }
            case 6 -> tap("combat","deconstruct");
            case 9 -> {remember(23,0);tap("secondary","");}
            case 13 -> check("empty_j_no_shatter",!drew(23,0),"active="+count(23,0));
            case 16 -> server(mc,p->a=mob(p,0,4.5));
            case 21 -> send("primary",Phase.PRESS);
            case 52 -> send("primary",Phase.RELEASE);
            case 58 -> {remember(23,0);tap("secondary","");}
            case 65 -> {
                boolean visible=drew(23,0)&&count(19,0)==0;
                server(mc,p->check("neutral_single_j",visible&&health(p,a)<289,"hp="+health(p,a)+" visible="+visible));
                capture(mc,"single-j");
            }
            case 72 -> server(mc,p->{
                resetWorld(p);a=mob(p,-1.55,5);b=mob(p,1.55,5);
                aim(p,yaw(-1.55,5),0);
            });
            case 78 -> send("primary",Phase.PRESS);
            case 103 -> send("primary",Phase.RELEASE);
            case 107 -> server(mc,p->aim(p,yaw(1.55,5),0));
            case 111 -> send("primary",Phase.PRESS);
            case 136 -> send("primary",Phase.RELEASE);
            case 139 -> server(mc,p->aim(p,0,0));
            case 143 -> {remember(23,0);send("secondary",Phase.PRESS);}
            case 156 -> {
                int cues=count(23,0);
                boolean rendered=drew(23,0)&&cues>=2&&count(19,0)==0
                        &&BedrockFxRenderer.activeCues(23,0).stream().map(c->c.origin()).distinct().count()>=2;
                server(mc,p->check("group_j_two_paid_bursts",rendered&&health(p,a)<290&&health(p,b)<290,
                        "count="+cues+" hp="+health(p,a)+","+health(p,b)));
                capture(mc,"group-j");
            }
            case 157 -> send("secondary",Phase.RELEASE);
            case 486 -> {
                tap("equip_element","clear");tap("combat","cannon");
                server(mc,p->{
                    resetWorld(p);aim(p,0,0);a=mob(p,0,18);
                    replace(p,BlockPos.containing(origin.add(0,-.1,0)),Blocks.STONE.defaultBlockState());
                });
            }
            case 494 -> {remember(23,8);remember(20,0);tap("secondary","");}
            case 498 -> {
                check("cannon_lift_23_8",drew(23,8),"draws="+BedrockFxRenderer.drawnCount(23,8));
                capture(mc,"cannon-lift");
            }
            case 510 -> {
                boolean stone=BedrockFxRenderer.activeCues(20,0).stream().anyMatch(c->c.a()[3]==3);
                check("cannon_orbit_20",drew(20,0)&&count(20,0)==1&&stone,"active="+count(20,0)+" stone="+stone);
                capture(mc,"cannon-orbit");
            }
            case 514 -> {rememberRound();tap("primary","");}
            case 518 -> capture(mc,"cannon-flight");
            case 529 -> {
                boolean art=roundDrawn();
                server(mc,p->check("cannon_single_body_muzzle_impact",art&&health(p,a)<298,
                        "art="+art+" hp="+health(p,a)));
                capture(mc,"cannon-impact");
            }
            case 532 -> {
                server(mc,p->{if(p.serverLevel().getEntity(a) instanceof LivingEntity t) {
                    t.teleportTo(origin.x,origin.y,origin.z+18); t.setDeltaMovement(Vec3.ZERO);t.setHealth(300);
                }});
                tap("secondary","");
            }
            case 538 -> tap("secondary","");
            case 550 -> {rememberRound();send("primary",Phase.PRESS);}
            case 564 -> send("primary",Phase.RELEASE);
            case 565 -> capture(mc,"cannon-meteor-flight");
            case 574 -> {
                boolean art=roundDrawn();
                server(mc,p->check("cannon_meteor",art&&health(p,a)<295,"art="+art+" hp="+health(p,a)));
                capture(mc,"cannon-meteor-impact");
            }
            case 577 -> tap("secondary","");
            case 589 -> {remember(23,9);send("secondary",Phase.PRESS);}
            case 599 -> capture(mc,"cannon-devour");
            case 600 -> send("secondary",Phase.RELEASE);
            case 602 -> {
                boolean art=drew(23,9)&&count(20,0)==0;
                server(mc,p->check("cannon_devour_actual_orbit",art&&p.serverLevel().getBlockState(
                        BlockPos.containing(origin.add(0,-.1,0))).is(Blocks.STONE),"art="+art));
            }
            case 610 -> {
                tap("combat","singularity");
                server(mc,p->{resetWorld(p);aim(p,0,0);a=mob(p,0,5.5);});
            }
            case 616 -> {remember(22,0);tap("primary","");}
            case 621 -> {
                check("core_mode22_appears",drew(22,0)&&count(22,0)==1,"active="+count(22,0));
                capture(mc,"core-open");
            }
            case 643 -> {
                boolean active=count(22,0)==1&&BedrockFxRenderer.lastAge(22)>.55
                        &&BedrockFxRenderer.activeCues(22,0).stream().anyMatch(c->c.a()[3]==1);
                server(mc,p->check("core_mode22_pulls",active&&health(p,a)<300,"hp="+health(p,a)+" active="+active));
                capture(mc,"core-pull");
            }
            case 650 -> {remember(23,2);tap("secondary","");}
            case 659 -> {
                check("core_nova_23_2",drew(23,2)&&count(22,0)==0,"active="+count(22,0));
                capture(mc,"core-nova");
            }
            case 663 -> server(mc,p->{resetWorld(p);aim(p,0,0);a=mob(p,0,3.5);});
            case 670 -> {remember(23,4);tap("secondary","");}
            case 680 -> {
                boolean art=drew(23,4);
                server(mc,p->check("core_antigrav_23_4",art&&p.serverLevel().getEntity(a) instanceof LivingEntity t
                        &&t.hasEffect(MobEffects.LEVITATION),"art="+art));
                capture(mc,"core-antigrav");
            }
            case 731 -> server(mc,p->{resetWorld(p);aim(p,0,0);a=mob(p,0,5.5);});
            case 742 -> tap("primary","");
            case 764 -> {remember(23,3);send("secondary",Phase.PRESS);}
            case 776 -> capture(mc,"core-absorb");
            case 779 -> send("secondary",Phase.RELEASE);
            case 784 -> {
                boolean art=drew(23,3)&&count(22,0)==0;
                server(mc,p->check("core_absorb_23_3",art&&p.hasEffect(MobEffects.DAMAGE_RESISTANCE),"art="+art));
            }
            case 792 -> {
                tap("combat","off");tap("equip_element","clear");mc.options.setCameraType(prior);
                server(mc,p->{resetWorld(p);aim(p,0,0);});
            }
            case 800 -> LOG.info("OMNI_COMBAT_PORT_SHADER_RESULT pass={} checks={} failures={} expected={}",
                    checks==EXPECTED&&failures==0,checks,failures,EXPECTED);
            default -> { }
        }
    }

    private static void recipe(Minecraft mc,int index,int tick) {
        String coat=COATS.get(index);
        int segment=index+1;
        switch(tick) {
            case 0 -> server(mc,p->{
                resetWorld(p);aim(p,0,0);
                if(coat.equals("pulse")) {
                    replace(p,BlockPos.containing(origin.add(0,1,3)),Blocks.STONE.defaultBlockState());
                    a=mob(p,0,-3.5);
                } else {
                    a=mob(p,0,4.);
                    b=switch(coat) {
                        case "storm" -> mob(p,2.5,5.5);
                        case "lantern" -> ally(p);
                        case "water" -> mob(p,0,6.4);
                        default -> null;
                    };
                }
            });
            case 2 -> tap("equip_element",coat);
            case 8 -> {
                if(segment<=4)remember(18,segment);
                if(segment==2)server(mc,p->pulseTrace(p,"press"));
                send("primary",Phase.PRESS);
            }
            case 22 -> {
                if(segment<=4) {
                    boolean visible=drew(18,segment)&&count(18,segment)>0
                            &&BedrockFxRenderer.activeCues(18,segment).stream()
                            .anyMatch(c->(Math.round(c.a()[3])&7)==WORDS[index]);
                    server(mc,p->{
                        if(segment==2)pulseTrace(p,"active");
                        float hp=health(p,segment==2?a:b);
                        check(coat+"_side_actual",visible&&(segment==3?hp>4.01:hp<299.99),
                                "visible="+visible+" hp="+hp);
                    });
                    capture(mc,coat+"-branch");
                }
            }
            case 35 -> send("primary",Phase.RELEASE);
            case 39 -> {
                if(segment<=4)
                    check(coat+"_side_stops",count(18,segment)==0,"active="+count(18,segment));
            }
            case 40 -> {remember(23,0);tap("secondary","");}
            case 43 -> {
                // The normal J aims at the wall then reflects behind the player.
                // Only after it resolved, turn for an unobstructed victim screenshot.
                if(segment==2)server(mc,p->aim(p,180,0));
            }
            case 46 -> {
                boolean visible=drew(23,0)&&BedrockFxRenderer.activeCues(23,0).stream()
                        .anyMatch(c->(Math.round(c.a()[2])&7)==WORDS[index]);
                server(mc,p->check(coat+"_shatter_recipe",visible&&ElementLoadout.equipped(p)
                        .map(e->e.id().equals(coat)).orElse(false),"visible="+visible+" hp="+health(p,a)));
                capture(mc,coat+"-shatter");
            }
            default -> { }
        }
    }

    private static UUID mob(ServerPlayer p,double x,double z) {
        var target=EntityType.VINDICATOR.create(p.serverLevel());
        if(target==null)return null;
        target.setNoAi(true);target.setNoGravity(true);target.setSilent(true);
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(300);
        target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        target.setHealth(300);
        target.moveTo(origin.x+x,origin.y,origin.z+z,180,0);
        if(!p.serverLevel().addFreshEntity(target))return null;
        actors.add(target.getUUID());
        return target.getUUID();
    }

    private static void pulseTrace(ServerPlayer p,String stage) {
        var eye=p.getEyePosition();
        var direction=p.getLookAngle();
        var level=p.serverLevel();
        var hit=level.clip(new net.minecraft.world.level.ClipContext(eye,eye.add(direction.scale(16)),
                net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE,p));
        var normal=Vec3.atLowerCornerOf(hit.getDirection().getNormal());
        var bounce=direction.subtract(normal.scale(2*direction.dot(normal)));
        var from=hit.getLocation().add(normal.scale(.025));
        var box=level.getEntity(a) instanceof LivingEntity target?target.getBoundingBox():null;
        var material=level.getBlockState(BlockPos.containing(origin.add(0,1,3)));
        LOG.info("OMNI_PULSE_TRACE stage={} eye={} look={} cast={} wall={} hitType={} point={} bounce={} target={} intersects={}",
                stage,eye,direction,ElementLoadout.equipped(p).map(e->e.id()).orElse("none"),material,
                hit.getType(),hit.getLocation(),bounce,box,box!=null && box.inflate(.24).clip(from,from.add(bounce.scale(16))).isPresent());
    }

    private static UUID ally(ServerPlayer p) {
        var wolf=EntityType.WOLF.create(p.serverLevel());
        if(wolf==null)return null;
        wolf.setTame(true, true);wolf.setOwnerUUID(p.getUUID());
        wolf.setNoAi(true);wolf.setNoGravity(true);wolf.setSilent(true);wolf.setHealth(4);
        wolf.moveTo(origin.x+2.2,origin.y,origin.z+2.,180,0);
        if(!p.serverLevel().addFreshEntity(wolf))return null;
        actors.add(wolf.getUUID());
        return wolf.getUUID();
    }

    private static void replace(ServerPlayer p,BlockPos pos,BlockState state) {
        blocks.putIfAbsent(pos,p.serverLevel().getBlockState(pos));
        p.serverLevel().setBlockAndUpdate(pos,state);
    }

    private static void resetWorld(ServerPlayer p) {
        for(UUID id:actors)if(p.serverLevel().getEntity(id) instanceof LivingEntity e)e.discard();
        actors.clear();a=b=null;
        blocks.forEach((pos,state)->p.serverLevel().setBlockAndUpdate(pos,state));
        blocks.clear();
    }

    private static void aim(ServerPlayer p,float yaw,float pitch) {
        p.connection.teleport(origin.x,origin.y,origin.z,yaw,pitch);
        p.setDeltaMovement(Vec3.ZERO);p.hurtMarked=true;
    }

    private static float yaw(double east,double south) {
        return (float)-Math.toDegrees(Math.atan2(east,south));
    }

    private static float health(ServerPlayer p,UUID id) {
        return id!=null&&p.serverLevel().getEntity(id) instanceof LivingEntity t?t.getHealth():Float.NaN;
    }

    private static void rememberRound() { remember(21,0);remember(23,1);remember(23,10); }

    private static boolean roundDrawn() { return drew(21,0)&&drew(23,1)&&drew(23,10)&&count(21,0)==0; }

    private static void remember(int m,int p) { baseline.put(100*m+p,BedrockFxRenderer.drawnCount(m,p)); }

    private static boolean drew(int m,int p) {
        return BedrockFxRenderer.drawnCount(m,p)>baseline.getOrDefault(100*m+p,0L);
    }

    private static int count(int m,int p) {return BedrockFxRenderer.activeCount(m,p);}

    private static void capture(Minecraft mc,String label) {
        var level=mc.getSingleplayerServer();
        if(level==null)return;
        String name=level.getWorldData().getLevelName()+"-combat-port-shader-"+label+".png";
        Screenshot.grab(mc.gameDirectory,name,mc.getMainRenderTarget(),
                result->LOG.info("OMNI_COMBAT_PORT_SHADER_CAPTURE {} {}",label,result.getString()));
    }

    private static void server(Minecraft mc,Consumer<ServerPlayer> task) {
        var level=mc.getSingleplayerServer();
        if(level==null||mc.player==null)return;
        UUID id=mc.player.getUUID();
        level.execute(()->{
            var p=level.getPlayerList().getPlayer(id);
            if(p!=null)task.accept(p);
        });
    }

    private static void tap(String intent,String arg) {OmniInput.send(intent,arg,Phase.TAP);}

    private static void send(String key,Phase phase) {OmniInput.send(key,"",phase);}

    private static synchronized void check(String id,boolean pass,String detail) {
        checks++;if(!pass)failures++;
        LOG.info("OMNI_COMBAT_PORT_SHADER_{} pass={} {}",id,pass,detail);
    }
}
