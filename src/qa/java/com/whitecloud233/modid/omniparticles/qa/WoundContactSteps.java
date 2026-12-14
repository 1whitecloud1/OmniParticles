package com.whitecloud233.modid.omniparticles.qa;

import com.mojang.logging.LogUtils;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxCue;
import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxRenderer;
import com.whitecloud233.modid.omniparticles.render.bedrock.WoundShardDraw;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Active Survival checks. The only producer is real damage/contact, never hand-built shader packets. */
public final class WoundContactSteps {
    private static CameraType previous;
    private static volatile Vec3 home,first,one,two,other;
    private static volatile BlockPos wall;
    private static volatile UUID wolf1,wolf2,foe;
    private static volatile float wounded,secondHp,collected;
    private static long initialEnd,onceEnd,twiceEnd,homeDraws,stompHome;
    private static int passed,failed;
    private static boolean eased,ink,stitch;
    private WoundContactSteps() {}
    public static boolean captureAt(int t) {return t==21||t==32||t==49||t==59||t==80||t==118||t==126;}
    private static BedrockFxCue mound() {
        return BedrockFxRenderer.activeCues(0,80).stream().findFirst().orElse(null);
    }
    private static void lookAt(ServerPlayer p,Vec3 point) {
        Vec3 d=point.subtract(p.getEyePosition());
        var at=p.position();
        p.connection.teleport(at.x,at.y,at.z,(float)Math.toDegrees(Math.atan2(-d.x,d.z)),
                (float)Math.toDegrees(Math.atan2(-d.y,d.horizontalDistance())));
    }
    public static void step(Minecraft mc,int t) {
        if(mc.getSingleplayerServer()==null||!mc.getSingleplayerServer().getWorldData().getLevelName().startsWith("omni-native-"))
            throw new IllegalStateException("isolated test world only");
        if(t>=26&&t<=68) {
            var fr=WoundShardDraw.observed();
            if(fr!=null&&fr.owner().equals(mc.player.getUUID())&&first!=null) {
                eased|=fr.speed()>.05&&fr.shown().distanceTo(fr.goal())>.001&&fr.shown().distanceTo(fr.goal())<2.55;
                ink|=fr.speed()>1.;
            }
        }
        if(t>=121&&t<=139) {
            var b=BedrockFxRenderer.activeCues(1,80).stream().findFirst().orElse(null);
            stitch|=b!=null&&b.b()[2]==1&&b.a()[3]==.4f&&BedrockFxRenderer.drawnCount(1,80)>homeDraws;
        }
        switch(t) {
            case 0 -> {
                previous=mc.options.getCameraType();mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                passed=failed=0;initialEnd=onceEnd=twiceEnd=0;eased=ink=stitch=false;
                first=one=two=other=null;wolf1=wolf2=foe=null;wall=null;
                check("source shard + return shaders linked",BedrockFxRenderer.ready(0,80)&&BedrockFxRenderer.ready(1,80));
                server(mc,p->{p.setGameMode(GameType.SURVIVAL);home=Vec3.atBottomCenterOf(p.blockPosition());
                    for(var slot:new EquipmentSlot[]{EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET})
                        p.setItemSlot(slot,ItemStack.EMPTY);
                    p.removeAllEffects();p.setHealth(p.getMaxHealth());p.getFoodData().setFoodLevel(15);
                    p.getFoodData().setSaturation(0);at(p,home);
                });
                tap("restore");
            }
            case 6 -> tap("become_human");
            case 14 -> server(mc,p->{float before=p.getHealth();boolean accepted=p.hurt(p.damageSources().generic(),6);
                wounded=p.getHealth();check("real loss created first injury",accepted&&before-wounded>5);});
            case 21 -> {
                var c=mound();
                check("indexed mound produced by the damage",c!=null&&c.c()[0]>=2048&&BedrockFxRenderer.drawnCount(0,80)>0);
                if(c!=null){
                    first=c.origin();initialEnd=end(c);
                    server(mc,p->{at(p,new Vec3(first.x,home.y,first.z+8));lookAt(p,first);});
                }
            }
            case 29 -> server(mc,p->{if(first!=null)wolf1=wolf(p,first);});
            case 38 -> {
                var c=mound();one=c==null?null:c.origin();onceEnd=c==null?0:end(c);
                check("own wolf moves footprint 2.5 toward owner",first!=null&&one!=null&&
                        one.z>first.z+2.4&&one.distanceTo(first)>.49+2&&one.distanceTo(first)<=2.501);
                check("first entering friend grants two extra seconds only",initialEnd>0&&onceEnd-initialEnd==40);
                if(one!=null)server(mc,p->{
                    wall=BlockPos.containing(one.add(0,0,1.3));p.serverLevel().setBlockAndUpdate(wall,Blocks.STONE.defaultBlockState());
                });
            }
            case 47 -> server(mc,p->{if(one!=null)wolf2=wolf(p,one);});
            case 57 -> {
                var c=mound();two=c==null?null:c.origin();twiceEnd=c==null?0:end(c);
                check("second contact sweeps its box up to a solid wall without tunneling",
                    one!=null&&two!=null&&wall!=null&&two.z>one.z+.1&&two.z<wall.getZ()-.08&&two.distanceTo(one)<2.3);
                check("new friend extends once; stationary overlap does not renew every scan",twiceEnd-onceEnd==40);
                check("game draw actually used eased anchor and nonzero velocity",eased&&ink);
                if(two!=null)server(mc,p->{at(p,new Vec3(two.x,home.y,two.z+9));lookAt(p,two);});
            }
            case 63 -> {
                var c=mound();
                check("unchanged overlap keeps exact expiry",c!=null&&end(c)==twiceEnd);
                stompHome=BedrockFxRenderer.drawnCount(1,80);
                server(mc,p->{if(two!=null)foe=zombie(p,two);});
            }
            case 66 -> server(mc,p->{if(two!=null)moveMob(p,foe,two.add(3,0,0));});
            case 70 -> check("short enemy contact does not destroy fragment",mound()!=null);
            case 74 -> server(mc,p->{if(two!=null)moveMob(p,foe,two);});
            case 77 -> check("stomp timer reset on exit",mound()!=null);
            case 87 -> {
                check("continuous enemy standing removes the actual mound",mound()==null);
                check("a distant stomp has no fake homecoming",BedrockFxRenderer.drawnCount(1,80)==stompHome);
                server(mc,p->{
                    check("stomping does not heal the owner",Math.abs(p.getHealth()-wounded)<.03);
                    remove(p,foe);remove(p,wolf1);remove(p,wolf2);
                    if(wall!=null&&p.level().getBlockState(wall).is(Blocks.STONE))p.level().removeBlock(wall,false);
                    at(p,home);p.removeAllEffects();p.getFoodData().setFoodLevel(15);
                });
            }
            case 106 -> server(mc,p->{float before=p.getHealth();boolean accepted=p.hurt(p.damageSources().generic(),4);
                secondHp=p.getHealth();check("new independent actual wound",accepted&&before-secondHp>3);});
            case 114 -> {
                var c=mound();other=c==null?null:c.origin();
                check("second mound present",other!=null);
                homeDraws=BedrockFxRenderer.drawnCount(1,80);
            }
            case 121 -> server(mc,p->{if(other!=null){at(p,new Vec3(other.x,home.y,other.z+1.1));lookAt(p,other);}});
            case 137 -> {
                check("real pickup shows source stitch and removes the mound",stitch&&mound()==null);
                server(mc,p->{collected=p.getHealth();check("one finite credit only",collected>secondHp&&collected<=secondHp+1.45f);});
            }
            case 161 -> {
                check("return effect finishes",BedrockFxRenderer.activeCount(1,80)==0);
                server(mc,p->{check("no duplicate healing",Math.abs(p.getHealth()-collected)<.03);p.setHealth(p.getMaxHealth());});
                tap("restore");
            }
            case 175 -> {
                mc.options.setCameraType(previous);
                LogUtils.getLogger().info("OMNI_SHADER_WOUND_CONTACT_RESULT pass={} checks={} failed={} ttl={} -> {} -> {}",
                        failed==0,passed+failed,failed,initialEnd,onceEnd,twiceEnd);
            }
            default -> {}
        }
    }
    private static long end(BedrockFxCue cue){return cue.time()+Math.round(cue.a()[3]*20);}
    private static UUID wolf(ServerPlayer p,Vec3 at) {
        Wolf w=EntityType.WOLF.create(p.serverLevel());if(w==null)return null;
        w.tame(p);w.setOrderedToSit(true);return spawn(p,w,at);
    }
    private static UUID zombie(ServerPlayer p,Vec3 at) {
        Zombie z=EntityType.ZOMBIE.create(p.serverLevel());if(z==null)return null;
        z.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));return spawn(p,z,at);
    }
    private static UUID spawn(ServerPlayer p,Mob mob,Vec3 at) {
        mob.setNoAi(true);mob.setNoGravity(true);mob.setSilent(true);mob.setPersistenceRequired();
        mob.moveTo(at.x,at.y,at.z,0,0);return p.serverLevel().addFreshEntity(mob)?mob.getUUID():null;
    }
    private static void moveMob(ServerPlayer p,UUID id,Vec3 at){
        if(id!=null&&p.serverLevel().getEntity(id) instanceof Mob m){m.moveTo(at.x,at.y,at.z,0,0);m.setDeltaMovement(Vec3.ZERO);}
    }
    private static void remove(ServerPlayer p,UUID id){if(id!=null&&p.serverLevel().getEntity(id)!=null)p.serverLevel().getEntity(id).discard();}
    private static void at(ServerPlayer p,Vec3 at){p.connection.teleport(at.x,at.y,at.z,180,10);p.setDeltaMovement(Vec3.ZERO);}
    private static void tap(String input){OmniInput.send(input,"",OmniIntents.Phase.TAP);}
    private static void server(Minecraft mc,Consumer<ServerPlayer> fn){
        var s=mc.getSingleplayerServer();var id=mc.player.getUUID();s.execute(()->{var p=s.getPlayerList().getPlayer(id);if(p!=null)fn.accept(p);});
    }
    private static synchronized void check(String msg,boolean ok){if(ok)passed++;else failed++;LogUtils.getLogger().info("OMNI_SHADER_WOUND_CONTACT_CHECK pass={} {}",ok,msg);}
}
