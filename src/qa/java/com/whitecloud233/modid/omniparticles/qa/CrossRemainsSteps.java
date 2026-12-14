package com.whitecloud233.modid.omniparticles.qa;

import static com.whitecloud233.modid.omniparticles.qa.RemainsShaderSteps.*;
import com.mojang.logging.LogUtils;
import com.whitecloud233.modid.omniparticles.client.render.BodyRemains;
import com.whitecloud233.modid.omniparticles.client.render.RemainsProgram;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Separate cold-world workload: no other test waits for Nether chunks or for its own
 * previously killed player. The only GPU producer is a real damage/death/vanilla respawn. */
public final class CrossRemainsSteps {
    private static volatile Vec3 home;
    private static volatile boolean prepared,transported,fatal;
    private static int stage,since,ping,passed,failed;
    private static boolean netherDraw,gridFall,homeGather,cleared;
    private static long deathToken;
    private static CameraType original;
    private static final Set<Integer> screens=new HashSet<>();
    private CrossRemainsSteps(){}
    public static boolean captureAt(int t){return screens.contains(t);}
    private static void next(int n,int t){stage=n;since=t;}
    public static void step(Minecraft mc,int t){
        isolated(mc);
        if(t==0){
            stage=since=passed=failed=0;ping=-10000;prepared=transported=fatal=false;
            netherDraw=gridFall=homeGather=cleared=false;deathToken=0;screens.clear();
            original=mc.options.getCameraType();mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            check("authored GPU program linked",RemainsProgram.ready());return;
        }
        if(stage==9)return;
        if(t>448){finish(mc);return;}
        if(mc.level==null)return;
        if(stage>=4&&stage<=6){
            var f=BodyRemains.observed(mc.player);
            if(f!=null&&BodyRemains.drawn(mc.player)){
                if(mc.level.dimension().equals(Level.NETHER)&&!f.reverse()){
                    if(!netherDraw){screens.add(t);netherDraw=true;deathToken=f.token();}
                    if(!gridFall&&f.phase()>.35){gridFall=true;screens.add(t);}
                }else if(mc.level.dimension().equals(Level.OVERWORLD)&&f.reverse()&&deathToken!=0&&f.token()!=deathToken){
                    if(!homeGather&&home!=null&&f.ground().distanceTo(home)<2){homeGather=true;screens.add(t);}
                }
            }
        }
        switch(stage){
            case 0 ->{
                if(death(mc)){mc.player.respawn();mc.setScreen(null);return;}
                if(!mc.player.isAlive()||mc.screen!=null||!mc.level.dimension().equals(Level.OVERWORLD))return;
                server(mc,p->{if(!p.isAlive())return;p.setGameMode(GameType.SURVIVAL);p.setHealth(p.getMaxHealth());
                    home=Vec3.atBottomCenterOf(p.blockPosition());
                    p.setRespawnPosition(Level.OVERWORLD,BlockPos.containing(home),0,true,false);prepared=true;});
                next(1,t);
            }
            case 1 ->{
                if(!prepared||!mc.player.isAlive())return;
                server(mc,p->{if(!p.isAlive())return;var n=p.server.getLevel(Level.NETHER);if(n==null)return;
                    // Only this separate phase loads the cold dimension, on the real server.
                    var floor=new BlockPos(8,78,8);
                    for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++){
                        n.setBlockAndUpdate(floor.offset(x,0,z),Blocks.STONE.defaultBlockState());
                        for(int y=1;y<=3;y++)n.setBlockAndUpdate(floor.offset(x,y,z),Blocks.AIR.defaultBlockState());
                    }
                    p.teleportTo(n,8.5,79,8.5,0,10);transported=p.serverLevel()==n&&p.isAlive();
                });
                next(2,t);
            }
            case 2 ->{
                if(!transported||!mc.level.dimension().equals(Level.NETHER)||mc.screen!=null||!mc.player.isAlive())return;
                check("native server and live player in the Nether",true);next(3,t);
            }
            case 3 ->{
                if(!human(mc)){if(t-ping>=12){tap("become_human");ping=t;}return;}
                if(!mc.level.dimension().equals(Level.NETHER)||!mc.player.isAlive())return;
                check("normal morph input established in target world",true);
                server(mc,p->{p.setDeltaMovement(.13,.21,.07);
                    boolean hit=p.hurt(p.damageSources().genericKill(),Float.MAX_VALUE);
                    fatal=hit&&p.serverLevel().dimension().equals(Level.NETHER)&&p.isDeadOrDying();});
                next(4,t);
            }
            case 4 ->{
                if(!fatal||!death(mc)||!netherDraw||!gridFall)return;
                check("observed true Nether death and native death screen",true);
                mc.player.respawn();mc.setScreen(null);next(5,t);
            }
            case 5 ->{
                if(mc.level.dimension().equals(Level.OVERWORLD)&&mc.player.isAlive())next(6,t);
            }
            case 6 ->{
                if(homeGather&&clean(mc)){cleared=true;finish(mc);}
            }
            default ->{}
        }
    }
    private static void finish(Minecraft mc){
        stage=9;check("server confirmed real Nether teleport",transported);
        check("actual fatal damage on the Nether server",fatal);
        check("death shader drew before the dimension changed",netherDraw&&gridFall);
        check("new token gathered at real forced overworld spawn",homeGather);
        check("gather yielded live native body with no proxy",cleared&&clean(mc));
        if(death(mc)){mc.player.respawn();mc.setScreen(null);}
        if(home!=null&&!mc.level.dimension().equals(Level.OVERWORLD)&&mc.player.isAlive()){
            server(mc,p->p.teleportTo(p.server.overworld(),home.x,home.y,home.z,0,0));
        }
        mc.options.setCameraType(original);
        LogUtils.getLogger().info("OMNI_SHADER_REMAINS_CROSS_RESULT pass={} checks={} failed={}",failed==0,passed+failed,failed);
    }
    private static synchronized void check(String msg,boolean ok){if(ok)passed++;else failed++;
        LogUtils.getLogger().info("OMNI_SHADER_REMAINS_CROSS_CHECK pass={} {}",ok,msg);}
}
