package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.mimic.AutoEcology;
import com.whitecloud233.modid.omniparticles.mimic.MimicAppearance;
import com.whitecloud233.modid.omniparticles.mimic.client.MimicView;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import com.whitecloud233.modid.omniparticles.settings.client.RoomView;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.slf4j.LoggerFactory;

/** Four independent real-world trigger paths: run, snow, hostile targeting, and native jump off an edge. */
public final class AutoFieldSteps {
    private static final org.slf4j.Logger LOG=LoggerFactory.getLogger("OmniAutoField");
    private static final LinkedHashMap<BlockPos,BlockState> before=new LinkedHashMap<>();
    private static final List<UUID> dummies=new ArrayList<>();
    private static final Set<String> seen=new LinkedHashSet<>();
    private static volatile BlockPos track;
    private static Vec3 start;private static CameraType camera;private static int oldFood;private static float oldSaturation;
    private static boolean eco,shore,up,sprint,jump,unfocused;private static String mode;
    private static volatile String rule="",biome="";private static volatile Vec3 pos=Vec3.ZERO;
    private static volatile boolean running,ground,snow;private static volatile int targeted;
    private static int count,failed;
    private static void set(ServerPlayer p,BlockPos at,BlockState b){if(!p.level().hasChunkAt(at))return;
        before.putIfAbsent(at,p.level().getBlockState(at));p.serverLevel().setBlock(at,b,2);}
    private static void place(ServerPlayer p,BlockPos at){
        var v=Vec3.atBottomCenterOf(at);p.connection.teleport(v.x,v.y+.005,v.z,0,0);p.setDeltaMovement(Vec3.ZERO);}
    private static void build(ServerPlayer p){
        start=p.position();track=p.blockPosition().offset(-12,8,-18);p.setGameMode(GameType.SURVIVAL);
        oldFood=p.getFoodData().getFoodLevel();oldSaturation=p.getFoodData().getSaturationLevel();
        p.getFoodData().setFoodLevel(20);p.getFoodData().setSaturation(8);
        for(int z=-3;z<=64;z++)for(int x=-2;x<=2;x++)
            set(p,track.offset(x,-1,z),(z>=34&&z<58?Blocks.SNOW_BLOCK:Blocks.STONE).defaultBlockState());
        for(int x=-4;x<=4;x++)for(int z=0;z<=20;z++)set(p,track.offset(x,-1,z),Blocks.HAY_BLOCK.defaultBlockState());
        for(int z=-2;z<=0;z++)for(int x=-1;x<=1;x++)set(p,track.offset(x,17,z),Blocks.STONE.defaultBlockState());
        place(p,track);
    }
    private static void mobs(ServerPlayer p){
        place(p,track.south(12));int i=0;
        for(int[] d:new int[][]{{-2,1},{2,1},{0,-3}}){
            var z=EntityType.ZOMBIE.create(p.serverLevel());if(z==null)continue;var v=Vec3.atBottomCenterOf(track.offset(d[0],0,12+d[1]));
            z.moveTo(v.x,v.y,v.z,0,0);z.setPersistenceRequired();z.setSilent(true);z.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));
            // Keep the field stable without setting the targets. Vanilla AI acquires the actual survival player.
            z.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);z.setCanPickUpLoot(false);
            if(p.serverLevel().addFreshEntity(z))dummies.add(z.getUUID());i++;
        }
    }
    private static void remove(ServerPlayer p){for(var id:dummies){var a=p.serverLevel().getEntity(id);if(a!=null)a.discard();}dummies.clear();}
    private static void status(ServerPlayer p){
        rule=AutoEcology.origin(p);pos=p.position();running=p.isSprinting();ground=p.onGround();
        snow=p.level().getBlockState(p.blockPosition().below()).is(Blocks.SNOW_BLOCK);
        biome=p.level().getBiome(p.blockPosition()).unwrapKey().map(k->k.location().toString()).orElse("");
        targeted=0;for(var id:dummies){var a=p.serverLevel().getEntity(id);if(a instanceof Zombie z&&z.getTarget()==p&&z.distanceToSqr(p)<=16)targeted++;}
    }
    private static void server(Minecraft m,Consumer<ServerPlayer> action){var srv=m.getSingleplayerServer();var id=m.player.getUUID();srv.execute(()->{var p=srv.getPlayerList().getPlayer(id);if(p!=null)action.accept(p);});}
    private static String body(Minecraft m){var a=MimicView.sample(m.player);return a==null?"":MimicAppearance.species(a);}
    private static boolean human(Minecraft m){return ClientMorphs.current(m.player).form().equals("human")&&rule.isEmpty();}
    private static void tap(String k,String a){OmniInput.send(k,a,Phase.TAP);}
    private static void keys(Minecraft m,boolean forward,boolean run,boolean jumping){
        m.options.keyUp.setDown(forward);m.options.keySprint.setDown(run);m.options.keyJump.setDown(jumping);
        // Same production movement packet when the isolated window is not foreground; never submit a target form or body pose.
        if(!m.isWindowActive()){unfocused=true;tap("motion",Integer.toString((forward?1:0)|(jumping?16:0)));}
    }
    private static void record(Minecraft m,String n){
        if(!seen.add(n))return;LOG.info("OMNI_AUTO_FIELD_ACTION {} origin={} model={} pos={} biome={} sprint={} threats={} ground={}",n,rule,body(m),pos,biome,running,targeted,ground);
        Screenshot.grab(m.gameDirectory,m.getSingleplayerServer().getWorldData().getLevelName()+"-auto-field-"+n+".png",m.getMainRenderTarget(),msg->{});
    }
    private static void check(Minecraft m,boolean pass,String name){count++;if(!pass)failed++;LOG.info("OMNI_AUTO_FIELD_CHECK {} {} origin={} model={} pos={} biome={} sprint={} threats={} ground={}",pass?"PASS":"FAIL",name,rule,body(m),pos,biome,running,targeted,ground);}
    public static boolean captureAt(int tick){return false;}
    public static void step(Minecraft m,int t){
        if(t%2==0)server(m,AutoFieldSteps::status);
        if(t>=20&&t<96){keys(m,true,true,false);if(t>=68&&rule.equals("gallop")&&body(m).equals("horse")&&running)record(m,"horse");}
        if(t>=119&&t<164){keys(m,true,true,false);if(rule.equals("snow_run")&&body(m).equals("polar_bear")&&snow)record(m,"snow-bear");}
        if(t>=183&&t<256&&rule.equals("surrounded")&&body(m).equals("iron_golem")&&targeted>=3)record(m,"golem");
        if(t>=343&&t<383){keys(m,true,false,!seen.contains("phantom"));
            if(rule.equals("glide")&&body(m).equals("phantom")&&!ground&&track!=null&&m.player.getY()>track.getY()+1.0)
                record(m,"phantom");}
        switch(t){
            case 0->{seen.clear();before.clear();dummies.clear();count=failed=0;unfocused=false;camera=m.options.getCameraType();up=m.options.keyUp.isDown();sprint=m.options.keySprint.isDown();jump=m.options.keyJump.isDown();
                if(m.screen!=null)m.setScreen(null);m.options.setCameraType(CameraType.THIRD_PERSON_BACK);RoomView.request();tap("restore","");server(m,AutoFieldSteps::build);}
            case 8->{eco=RoomView.auto("ecology");shore=RoomView.auto("shore");mode=RoomView.mode();RoomView.setMode("party");tap("settings_auto","ecology:on");tap("settings_auto","shore:off");}
            case 14->tap("select_base_form","human");
            case 47->check(m,human(m)&&running&&track!=null&&pos.z-track.getZ()>2&&biome.endsWith("plains"),"real plains sprint below 2.5s still human");
            case 94->check(m,seen.contains("horse"),"real forward+sprint selects horse");
            case 96->keys(m,false,false,false);
            case 110->check(m,human(m),"stopping restores grain human");
            case 113->server(m,p->place(p,track.south(35)));
            case 129->check(m,human(m)&&snow,"short sprint on actual snow is below 1.0s");
            case 162->check(m,seen.contains("snow-bear"),"snow run outranks plains and selects polar bear");
            case 164->keys(m,false,false,false);
            case 179->{check(m,human(m),"leaving sprint drops snow-run ownership");server(m,AutoFieldSteps::mobs);}
            case 252->{check(m,seen.contains("golem"),"three actual zombies target the survival player; full golem");server(m,AutoFieldSteps::remove);}
            case 273->check(m,targeted==0&&rule.equals("surrounded")&&body(m).equals("iron_golem"),"no attackers, but 3s golem exit grace holds");
            case 328->check(m,human(m),"after grace returns to grain human");
            case 333->server(m,p->place(p,track.above(18)));
            case 384->{keys(m,false,false,false);check(m,seen.contains("phantom"),"real cliff jump + air gap selects phantom");}
            case 427->check(m,human(m)&&ground,"landing restores grain human");
            case 440->{keys(m,false,false,false);tap("restore","");tap("settings_auto","ecology:"+(eco?"on":"off"));tap("settings_auto","shore:"+(shore?"on":"off"));RoomView.setMode(mode);m.options.setCameraType(camera);
                m.options.keyUp.setDown(up);m.options.keySprint.setDown(sprint);m.options.keyJump.setDown(jump);
                server(m,p->{remove(p);p.getFoodData().setFoodLevel(oldFood);p.getFoodData().setSaturation(oldSaturation);p.connection.teleport(start.x,start.y,start.z,0,0);for(var e:before.entrySet())p.serverLevel().setBlock(e.getKey(),e.getValue(),2);before.clear();});}
            case 463->{LOG.info("OMNI_AUTO_FIELD_DONE checks={} failures={} actions={} windowUsedPacketFallback={} actualWorld={}",count,failed,seen,unfocused,m.getSingleplayerServer().getWorldData().getLevelName());if(failed!=0)throw new IllegalStateException("Auto field QA failed");}
        }
    }
}
