package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.render.DisguiseRenderer;
import com.whitecloud233.modid.omniparticles.combat.GrainDecoy;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.slf4j.LoggerFactory;

/** A real decoy is east when struck. Moving across its former position cannot
 * rewrite that frozen world bearing; the 180 degree camera turn must mirror it. */
public final class DecoyBearingSteps {
    private static final org.slf4j.Logger LOG=LoggerFactory.getLogger("OmniDecoyBearing");
    private static volatile Vec3 start;private static volatile boolean hurt;private static volatile int target=-1;
    private static CameraType prior;private static int checked,failed;private static long marker;
    private static void server(Minecraft mc,Consumer<ServerPlayer> action){UUID id=mc.player.getUUID();var s=mc.getSingleplayerServer();
        s.execute(()->{var p=s.getPlayerList().getPlayer(id);if(p!=null)action.accept(p);});}
    private static void teleport(ServerPlayer p,double offset,float yaw){p.connection.teleport(start.x+offset,start.y,start.z,yaw,0);p.setDeltaMovement(Vec3.ZERO);}
    private static void check(String name,boolean ok,Object evidence){checked++;if(!ok)failed++;LOG.info("OMNI_DECOY_BEARING_CHECK {} pass={} evidence={}",name,ok,evidence);}
    private static void sampleMarker(){var v=DisguiseRenderer.sample(3);marker=v==null?0:v.serial();}
    private static boolean points(int expected){return DisguiseRenderer.history(3).stream().anyMatch(q->
        q.serial()>marker&&q.eyes()&&q.skill()==5&&q.tr()==expected&&q.fragments()>0);}
    public static boolean captureAt(int t){return t==43||t==54||t==67;}
    public static void step(Minecraft mc,int t){
        if(t==0){if(mc.getSingleplayerServer()==null||!mc.getSingleplayerServer().getWorldData().getLevelName().startsWith("omni-native-"))
                throw new IllegalStateException("isolated world required");
            checked=failed=0;target=-1;hurt=false;prior=mc.options.getCameraType();mc.options.setCameraType(CameraType.FIRST_PERSON);
            DisguiseRenderer.testing(true);OmniInput.send("restore","",Phase.TAP);
            server(mc,p->{p.setGameMode(GameType.SURVIVAL);var w=p.serverLevel();var floor=p.blockPosition().below();
                for(int x=-4;x<=4;x++)for(int z=-3;z<=3;z++){w.setBlockAndUpdate(floor.offset(x,0,z),Blocks.SMOOTH_STONE.defaultBlockState());
                    for(int y=1;y<=4;y++)w.setBlockAndUpdate(floor.offset(x,y,z),Blocks.AIR.defaultBlockState());}
                start=Vec3.atBottomCenterOf(floor.above());p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);teleport(p,0,0);});
        }
        if(t==6)OmniInput.send("select_base_form","human",Phase.TAP);
        if(t==11)OmniInput.send("special","decoy",Phase.TAP);
        if(t==18)OmniInput.send("primary","",Phase.TAP);
        if(t==26)server(mc,p->teleport(p,-2,0));
        if(t==34){sampleMarker();server(mc,p->{var w=p.serverLevel();var ds=w.getEntitiesOfClass(GrainDecoy.class,p.getBoundingBox().inflate(5),
                d->p.getUUID().equals(d.getOwnerUUID()));if(ds.isEmpty())return;
            var z=EntityType.ZOMBIE.create(w);if(z==null)return;z.setNoAi(true);
            z.moveTo(start.x+2,start.y,start.z,0,0);w.addFreshEntity(z);
            var d=ds.get(0);target=d.getId();hurt=d.hurt(w.damageSources().mobAttack(z),d.getMaxHealth()+1);z.discard();});}
        if(t==44){check("native_mob_broke_eastern_decoy",hurt&&target>=0&&mc.level.getEntity(target)==null,target);
            check("east_is_screen_left_facing_south",points(7),DisguiseRenderer.sample(3));}
        if(t==46){sampleMarker();server(mc,p->teleport(p,2,0));}
        if(t==55){check("owner_crossed_old_decoy_but_bearing_still_left",mc.player.getX()>start.x+1.5&&points(7),DisguiseRenderer.sample(3));}
        if(t==57){sampleMarker();server(mc,p->teleport(p,2,180));}
        if(t==68)check("east_now_screen_right_facing_north",points(3),DisguiseRenderer.sample(3));
        if(t==87){check("private_alert_expires",!DisguiseRenderer.active(mc.player),DisguiseRenderer.active(mc.player));
            mc.options.setCameraType(prior);DisguiseRenderer.testing(false);OmniInput.send("restore","",Phase.TAP);
            LOG.info("OMNI_DECOY_BEARING_DONE checks={} failures={} survival=true",checked,failed);}
    }
}
