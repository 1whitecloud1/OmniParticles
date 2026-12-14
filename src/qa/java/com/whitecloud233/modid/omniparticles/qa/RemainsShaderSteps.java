package com.whitecloud233.modid.omniparticles.qa;

import com.mojang.logging.LogUtils;
import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.render.BodyRemains;
import com.whitecloud233.modid.omniparticles.client.render.RemainsProgram;
import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** A real death and vanilla respawn for each distance. Every transition waits for the
 * actual world/draw/ack; render ticks are not a promise that the server has processed an input. */
public final class RemainsShaderSteps {
    private static CameraType original;
    private static volatile Vec3 spawn,far;
    private static volatile boolean prepared,nearMoved,farMoved;
    private static int stage,since,ping,passed,failed;
    private static long nearToken,farToken;
    private static float nearMax,nearMin,farMax;
    private static double travel;
    private static boolean first,late,nearReverse,farReverse,stood,camera,tracked,armor,kick,farHome,moving;
    private static final Set<Integer> screens=new HashSet<>();
    private RemainsShaderSteps() {}
    public static boolean captureAt(int t){return screens.contains(t);}
    private static void next(int state,int tick){stage=state;since=tick;ping=-10000;}
    public static void step(Minecraft mc,int t) {
        isolated(mc);
        if(t==0) {
            original=mc.options.getCameraType();mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            stage=since=passed=failed=0;ping=-10000;nearToken=farToken=0;
            prepared=nearMoved=farMoved=false;nearMax=farMax=0;nearMin=1;travel=0;
            first=late=nearReverse=farReverse=stood=camera=tracked=armor=kick=farHome=moving=false;
            screens.clear();check("GL program linked for 1728 source cells",RemainsProgram.ready());
            server(mc,p->{
                p.setGameMode(GameType.SURVIVAL);spawn=Vec3.atBottomCenterOf(p.blockPosition());far=spawn.add(24,0,0);
                p.setRespawnPosition(p.serverLevel().dimension(),BlockPos.containing(spawn),0,true,false);
                p.setHealth(p.getMaxHealth());at(p,spawn,0,12);prepared=true;
            });
            tap("restore");
            return;
        }
        if(stage>=9)return;
        if(t>=346&&death(mc)){mc.player.respawn();mc.setScreen(null);}
        if(t>=355){finish(mc,t);return;}
        sample(mc,t);
        switch(stage) {
            case 0 -> {
                if(!prepared||t<5||!mc.player.isAlive())return;
                if(!human(mc)){requestHuman(t);return;}
                server(mc,p->{
                    var hat=new ItemStack(Items.LEATHER_HELMET);
                    hat.set(DataComponents.DYED_COLOR,new DyedItemColor(0x8b19d2,true));p.setItemSlot(EquipmentSlot.HEAD,hat);
                    p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.GOLDEN_CHESTPLATE));
                    p.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.DIAMOND_LEGGINGS));
                    p.setItemSlot(EquipmentSlot.FEET,new ItemStack(Items.IRON_BOOTS));
                    at(p,spawn.add(2.5,0,0),30,12);nearMoved=true;
                });
                next(1,t);
            }
            case 1 -> {
                if(!nearMoved||!human(mc)||mc.player.position().distanceTo(spawn.add(2.5,0,0))>.65)return;
                lethal(mc,"near");next(2,t);
            }
            case 2 -> {
                if(death(mc)&&(first&&late&&nearMax>=.80f||t-since>=68)){
                    check("near native death screen",true);mc.player.respawn();mc.setScreen(null);next(3,t);
                }
            }
            case 3 -> {
                if(!mc.player.isAlive())return;
                if(!moving) {
                    moving=true;server(mc,p->at(p,spawn.add(1.55,0,.75),10,69));
                    mc.options.setCameraType(CameraType.FIRST_PERSON);
                }
                // At least a full settle/gather elapsed; never advance immediately on an
                // empty proxy while the real respawn packet is still in flight.
                if(!(nearReverse&&clean(mc))&&(t-since<76||!clean(mc)))return;
                mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                server(mc,p->{p.setHealth(p.getMaxHealth());at(p,far,175,13);farMoved=true;});
                next(4,t);
            }
            case 4 -> {
                if(!farMoved||!mc.player.isAlive()||mc.player.position().distanceTo(far)>.65)return;
                if(!human(mc)){requestHuman(t);return;}
                lethal(mc,"far");next(5,t);
            }
            case 5 -> {
                if(death(mc)&&(stood||t-since>=75)){
                    check("far native death screen",true);mc.player.respawn();mc.setScreen(null);next(6,t);
                }
            }
            case 6 -> {
                if(mc.player.isAlive()&&clean(mc)&&(farReverse||t-since>=78)){next(7,t);finish(mc,t);}
            }
            default -> {}
        }
    }
    private static void requestHuman(int t){if(t-ping>=12){tap("become_human");ping=t;}}
    private static void sample(Minecraft mc,int t) {
        var f=BodyRemains.observed(mc.player);
        if(f==null||!BodyRemains.drawn(mc.player))return;
        if(stage==2||stage==3) {
            if(nearToken==0)nearToken=f.token();if(f.token()!=nearToken)return;
            if(!f.reverse()){
                nearMax=Math.max(nearMax,f.phase());
                if(!first&&f.phase()>.03&&f.phase()<.43){first=true;screens.add(t);}
                if(!late&&f.phase()>.54&&f.phase()<.91){late=true;screens.add(t);}
                kick|=f.drift().lengthSqr()>.05;
            }else{
                nearMin=Math.min(nearMin,f.phase());
                if(!nearReverse&&f.phase()>.25&&f.phase()<.94){nearReverse=true;screens.add(t);}
                if(!camera&&f.firstPerson()){camera=true;screens.add(t);}
                if(!tracked&&f.feet().distanceTo(spawn.add(1.55,0,.75))<.18){tracked=true;screens.add(t);}
                armor|=f.palette()==(1|4<<3|5<<6|3<<9)&&f.dyedHead()==0x8b19d2;
            }
        }else if(stage==5||stage==6) {
            if(!f.reverse()) {
                if(farToken==0){farToken=f.token();screens.add(t);}
                if(!stood&&f.phase()>=.999f){stood=true;screens.add(t);}
            } else if(farToken!=0&&f.token()!=farToken) {
                if(!farReverse){farReverse=true;screens.add(t);}
                farMax=Math.max(farMax,f.phase());
                farHome|=f.ground().distanceTo(spawn)<2;
                travel=Math.max(travel,f.ground().distanceTo(f.feet()));
            }
        }
    }
    private static void finish(Minecraft mc,int t){
        boolean complete=stage==7;stage=9;
        check("near decline and pile traversed without fresh IDs",first&&late&&nearMax>.91f&&nearToken!=0);
        check("near gather reversed until standing",nearReverse&&nearMin<.32f);
        check("near gather follows moving feet",tracked);
        check("local first-person draw in live gather",camera);
        check("pre-drop material and real dyed helmet survived collapse and gather",armor);
        check("fatal movement is captured",kick);
        check("near gathered and the actual player reached the distant test",farMoved);
        check("distant pile remained settled while dead",stood);
        check("far gather rebased at actual respawn, distinct lifetime",farReverse&&farHome&&farMax>.62f);
        check("no across-world line from distant pile",farReverse&&travel<6);
        check("second gather retired",complete&&clean(mc));
        mc.options.setCameraType(original);
        LogUtils.getLogger().info("OMNI_SHADER_REMAINS_RESULT pass={} checks={} failed={} nearMax={} nearMin={} farMax={} maxTravel={} t={}",
            failed==0,passed+failed,failed,nearMax,nearMin,farMax,travel,t);
    }
    private static void lethal(Minecraft mc,String id){
        check(id+" switched by actual input",human(mc));
        server(mc,p->{p.setDeltaMovement(.13,.21,.07);boolean hit=p.hurt(p.damageSources().genericKill(),Float.MAX_VALUE);
            check(id+" lethal server damage",hit&&p.isDeadOrDying());});
    }
    static boolean human(Minecraft mc){return "human".equals(ClientMorphs.current(mc.player).form());}
    static boolean death(Minecraft mc){return mc.screen instanceof DeathScreen&&mc.player.isDeadOrDying();}
    static boolean clean(Minecraft mc){return mc.player.isAlive()&&"native".equals(ClientMorphs.current(mc.player).form())&&BodyRemains.phase(mc.player)==null;}
    static void isolated(Minecraft mc){
        if(mc.getSingleplayerServer()==null||mc.player==null||!mc.getSingleplayerServer().getWorldData().getLevelName().startsWith("omni-native-"))
            throw new IllegalStateException("Requires a disposable native world");
    }
    static void at(ServerPlayer p,Vec3 where,float yaw,float pitch){p.connection.teleport(where.x,where.y,where.z,yaw,pitch);p.setDeltaMovement(Vec3.ZERO);}
    static void tap(String id){OmniInput.send(id,"",OmniIntents.Phase.TAP);}
    static void server(Minecraft mc,Consumer<ServerPlayer> fn){
        var s=mc.getSingleplayerServer();var id=mc.player.getUUID();s.execute(()->{var p=s.getPlayerList().getPlayer(id);if(p!=null)fn.accept(p);});
    }
    private static synchronized void check(String msg,boolean ok){
        if(ok)passed++;else failed++;LogUtils.getLogger().info("OMNI_SHADER_REMAINS_CHECK pass={} {}",ok,msg);
    }
}
