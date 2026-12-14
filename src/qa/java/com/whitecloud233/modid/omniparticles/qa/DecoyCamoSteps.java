package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.render.DisguiseRenderer;
import com.whitecloud233.modid.omniparticles.client.render.DisguiseRenderer.Sample;
import com.whitecloud233.modid.omniparticles.combat.GrainDecoy;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import java.util.*;
import java.util.function.*;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.slf4j.LoggerFactory;

/** One disposable survival world. Cast/focus/swap use the public input router, and ambush uses
 * a vanilla client attack and a real pig. All pixel counts are from the production program. */
public final class DecoyCamoSteps {
    private static final org.slf4j.Logger LOG=LoggerFactory.getLogger("OmniDecoyCamo");
    private static int tests,failed;private static CameraType previous;private static boolean shift;
    private static volatile int actualShiverLoan;private static volatile Vec3 base;private static volatile int pig=-1;private static long dry,wetBefore,pulseBefore;
    private static boolean firstRim,oldShadows,meleeDriven;private static long wetKeep,whiffSerial,breakSerial;
    private static int longLive=-1;private static volatile int brokenTarget=-1;private static volatile boolean acceptedBreak;
    private DecoyCamoSteps(){}
    public static boolean captureAt(int t){return switch(t){case 22,34,62,86,110,122,143,164,177,215,241,307,359,1013,1031,1079->true;default->false;};}
    private static void test(String id,boolean ok,Object evidence){tests++;if(!ok)failed++;LOG.info("OMNI_DECOY_CAMO_CHECK {} pass={} evidence={}",id,ok,evidence);}
    private static void tap(String id,String arg){OmniInput.send(id,arg,Phase.TAP);}
    private static void primary(){tap("primary","");}
    private static void server(Minecraft mc,Consumer<ServerPlayer> action){UUID id=mc.player.getUUID();var s=mc.getSingleplayerServer();s.execute(()->{
        var p=s.getPlayerList().getPlayer(id);if(p!=null)action.accept(p);});}
    private static void key(Minecraft mc,boolean pressed){mc.options.keyShift.setDown(pressed);mc.player.setShiftKeyDown(pressed);
        mc.getConnection().send(new ServerboundPlayerCommandPacket(mc.player,pressed?ServerboundPlayerCommandPacket.Action.PRESS_SHIFT_KEY:ServerboundPlayerCommandPacket.Action.RELEASE_SHIFT_KEY));}
    private static boolean any(int lane,Predicate<Sample> f){return DisguiseRenderer.history(lane).stream().anyMatch(f);}
    private static boolean fig(int pose){return any(0,q->q.fragments()>0&&(q.word()&3)==pose&&((q.word()>>2)&255)==255&&q.hidden()==864);}
    private static void pos(ServerPlayer p,double x,double z){var v=base;p.connection.teleport(v.x+x,v.y,v.z+z,0,0);p.setDeltaMovement(Vec3.ZERO);}
    private static void place(ServerPlayer p){var area=p.blockPosition().below();int x=area.getX(),y=area.getY(),z=area.getZ();var w=p.serverLevel();
        for(int dx=-5;dx<=5;dx++)for(int dz=-7;dz<=6;dz++){var col=area.offset(dx,0,dz);w.setBlockAndUpdate(col,Blocks.SMOOTH_STONE.defaultBlockState());
            for(int dy=1;dy<=5;dy++)w.setBlockAndUpdate(col.above(dy),Blocks.AIR.defaultBlockState());}
        for(int dx=-5;dx<=5;dx++)for(int h=0;h<6;h++)w.setBlockAndUpdate(area.offset(dx,h,3),
            (h<=1?(dx>=0?Blocks.RED_CONCRETE:Blocks.BLUE_CONCRETE):(dx>=0?Blocks.GOLD_BLOCK:Blocks.EMERALD_BLOCK)).defaultBlockState());
        // The rear third-person eye looks DOWN through the lower grains; at this distance
        // its first hit is the floor, whereas first person reaches the upright wall.
        for(int dx=-5;dx<=5;dx++)for(int dz=1;dz<=3;dz++)w.setBlockAndUpdate(area.offset(dx,0,dz),
            (dx>=0?Blocks.RED_CONCRETE:Blocks.BLUE_CONCRETE).defaultBlockState());
        base=new Vec3(x,y+1,z+.5);pos(p,0,0);p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);p.setHealth(p.getMaxHealth());w.setWeatherParameters(5000,0,false,false);
    }
    public static void step(Minecraft mc,int t){
        if(t==0){if(mc.getSingleplayerServer()==null||!mc.getSingleplayerServer().getWorldData().getLevelName().startsWith("omni-native-"))
            throw new IllegalStateException("disposable integrated world required");
            oldShadows=mc.options.entityShadows().get();mc.options.entityShadows().set(true);
            previous=mc.options.getCameraType();shift=mc.options.keyShift.isDown();tests=failed=0;pig=-1;meleeDriven=false;
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);DisguiseRenderer.testing(true);tap("restore","");tap("equip_element","clear");
            server(mc,p->{p.setGameMode(GameType.SURVIVAL);place(p);});
        }
        if(t==5)tap("select_base_form","human");if(t==12)tap("special","decoy");
        if(t==19||t==53||t==78||t==103)primary();
        if(t==24||t==55||t==80||t==105)server(mc,p->pos(p,1.25,-.75)); // real separation makes both bodies visible
        if(t==37){test("linked",DisguiseRenderer.ready(),DisguiseRenderer.ready());test("watch_odd_864",fig(3),DisguiseRenderer.sample(0));
            test("owner_zip_partial_mesh",any(1,q->q.fragments()>0&&((q.word()>>1)&255)>0&&((q.word()>>1)&255)<255),DisguiseRenderer.sample(1));
            test("proxy_zip_partial_mesh",any(0,q->q.fragments()>0&&((q.word()>>2)&255)>0&&((q.word()>>2)&255)<255),DisguiseRenderer.sample(0));
            primary();}
        if(t==44)server(mc,p->{p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_PICKAXE));pos(p,0,0);});
        if(t==67){test("work_odd_864",fig(1),DisguiseRenderer.sample(0));primary();}
        if(t==72)server(mc,p->{p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);pos(p,0,0);});
        if(t==76)key(mc,true);
        if(t==91){test("rock_odd_864",fig(0),DisguiseRenderer.sample(0));key(mc,false);primary();}
        if(t==97)server(mc,p->{p.setHealth(5);pos(p,0,0);});
        if(t==110)server(mc,p->{var decoys=p.serverLevel().getEntitiesOfClass(GrainDecoy.class,p.getBoundingBox().inflate(7),
            d->p.getUUID().equals(d.getOwnerUUID()));actualShiverLoan=decoys.isEmpty()?-1:java.util.BitSet.valueOf(decoys.get(0).figure().getLongArray("loan")).cardinality();});
        if(t==116){test("shiver_keeps_real_wound_mask",actualShiverLoan>0&&actualShiverLoan<864&&any(0,q->q.fragments()>0&&(q.word()&3)==2
            &&((q.word()>>2)&255)==255&&q.hidden()==1728-actualShiverLoan),actualShiverLoan+"/"+DisguiseRenderer.sample(0));server(mc,p->p.setHealth(p.getMaxHealth()));}
        if(t==118)tap("secondary","");
        if(t==132){test("figure_swap_spiral",any(0,q->q.fragments()>0&&((q.word()>>10)&255)>0),DisguiseRenderer.sample(0));
            test("owner_swap_pull",any(1,q->q.fragments()>0&&((q.word()>>9)&255)>0),DisguiseRenderer.sample(1));
            server(mc,p->pos(p,0,0));tap("special","camouflage");}
        if(t==137)primary();
        if(t==152)test("camo_blending",any(2,q->q.fragments()>0&&(q.word()&63)>0&&(q.word()&63)<63),DisguiseRenderer.sample(2));
        if(t==166){var s=DisguiseRenderer.sample(2);test("dry_perfect",s!=null&&s.fragments()>0&&(s.word()&63)==63, s);
            test("four_independent_observer_quadrants",s!=null&&new HashSet<>(List.of(s.bl(),s.br(),s.tl(),s.tr())).size()==4,s);
            if(s!=null){dry=s.serial();test("authored_palette_order",s.bl()==0x8e2121&&s.tl()==0xf6d03e&&s.tr()==0x2acb58&&s.br()!=s.bl(),s);}}
        if(t==172){firstRim=com.whitecloud233.modid.omniparticles.Config.FIRST_PERSON_RIM.get();mc.options.setCameraType(CameraType.FIRST_PERSON);}
        if(t==183){var s=DisguiseRenderer.sample(3);test("source_first_person_border_setting",s!=null&&s.skill()==7&&s.eyes()&&s.rim()==firstRim
                &&(firstRim?s.fragments()>0:s.fragments()==0),s);mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);}
        if(t==195){test("dry_shadow_suppressed",DisguiseRenderer.skippedShadows()>0,DisguiseRenderer.skippedShadows());wetKeep=DisguiseRenderer.retainedShadows();test("armed_glint",any(2,q->q.fragments()>0&&(q.word()&131072)!=0),DisguiseRenderer.sample(2));var s=DisguiseRenderer.sample(2);wetBefore=s==null?0:s.serial();
            server(mc,p->p.serverLevel().setWeatherParameters(0,6000,true,false));}
        if(t==221){test("wet_retains_native_shadow",DisguiseRenderer.retainedShadows()>wetKeep,DisguiseRenderer.retainedShadows()-wetKeep);test("rain_silver_at_65_percent",any(2,q->q.serial()>wetBefore&&q.fragments()>0&&(q.word()&64)!=0&&(q.word()&63)==41),DisguiseRenderer.sample(2));
            server(mc,p->p.serverLevel().setWeatherParameters(5000,0,false,false));}
        if(t==238){var s=DisguiseRenderer.sample(2);pulseBefore=s==null?0:s.serial();primary();}
        if(t==247){test("manual_break_rainbow",any(2,q->q.serial()>pulseBefore&&q.fragments()>0&&((q.word()>>9)&255)<7&&((q.word()>>7)&3)==0),DisguiseRenderer.sample(2));primary();}
        if(t==280)server(mc,p->{Pig target=EntityType.PIG.create(p.serverLevel());if(target==null)return;target.moveTo(p.getX()+1.6,p.getY(),p.getZ()+1.6,180,0);
            target.setNoAi(true);p.serverLevel().addFreshEntity(target);pig=target.getId();});
        // 12 blending ticks + 40 perfect ticks land exactly on t299 at the server.
        // The client may render that receipt a tick later; drive the real attack only after it arrives.
        if(t>=299&&t<=307&&!meleeDriven){var s=DisguiseRenderer.sample(2);var mob=mc.level.getEntity(pig);
            boolean armed=s!=null&&(s.word()&131072)!=0&&mob!=null;
            if(armed||t==307){meleeDriven=true;pulseBefore=s==null?0:s.serial();test("melee_ready",armed,"tick="+t+" "+s);
                if(armed){mc.gameMode.attack(mc.player,mob);mc.player.swing(InteractionHand.MAIN_HAND);}}}
        if(t==313){test("accepted_melee_disruption",any(2,q->q.serial()>pulseBefore&&q.fragments()>0&&((q.word()>>9)&255)<7&&((q.word()>>7)&3)>0),DisguiseRenderer.sample(2));
            server(mc,p->{var target=p.level().getEntity(pig);if(target!=null)target.discard();});}
        if(t==315){
            var s=DisguiseRenderer.sample(2);whiffSerial=s==null?0:s.serial();mc.player.setXRot(-88);
        }
        if(t==319){if(mc.isWindowActive())net.minecraft.client.KeyMapping.click(mc.options.keyAttack.getKey());
            else net.neoforged.neoforge.common.CommonHooks.onEmptyLeftClick(mc.player);}
        if(t==330){test("empty_swing_was_forwarded",DisguiseRenderer.emptySwings()>0,DisguiseRenderer.emptySwings());
            test("empty_swing_exposes_without_victim",any(2,q->q.serial()>whiffSerial&&q.fragments()>0&&((q.word()>>9)&255)<7&&((q.word()>>7)&3)>0),
                DisguiseRenderer.sample(2));}
        if(t==335){mc.player.setXRot(0);mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);}
        if(t==362){var s=DisguiseRenderer.sample(2);test("same_owner_opposite_observer",s!=null&&s.fragments()>0&&
            !(s.bl()==0x8e2121&&s.tl()==0xf6d03e&&s.tr()==0x2acb58),s);mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);tap("special","decoy");}
        if(t==425)server(mc,p->{pos(p,0,0);p.setHealth(p.getMaxHealth());p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);});
        if(t==440||t==1061)primary();
        if(t==451||t==1069)server(mc,p->pos(p,1.45,-.7));
        if(t==480){var s=DisguiseRenderer.sample(0);longLive=s==null?-1:s.actor();
            test("natural_timeout_started",s!=null&&(s.word()&3)==3&&((s.word()>>18)&31)==0&&s.fragments()>0,s);}
        if(t==1049){test("natural_final_two_seconds_flicker",any(0,q->q.actor()==longLive&&q.fragments()>0&&((q.word()>>18)&31)>0),DisguiseRenderer.sample(0));
            test("expired_real_decoy_removed",longLive>=0&&mc.level.getEntity(longLive)==null,longLive);
            server(mc,p->pos(p,0,0));}
        if(t==1072){mc.options.setCameraType(CameraType.FIRST_PERSON);mc.player.setXRot(0);breakSerial=DisguiseRenderer.sample(3)==null?0:DisguiseRenderer.sample(3).serial();
            server(mc,p->{var world=p.serverLevel();var decoys=world.getEntitiesOfClass(GrainDecoy.class,p.getBoundingBox().inflate(6),d->p.getUUID().equals(d.getOwnerUUID()));
                if(decoys.isEmpty())return;var z=EntityType.ZOMBIE.create(world);if(z==null)return;
                z.setNoAi(true);z.moveTo(base.x+1,base.y,base.z+1,0,0);world.addFreshEntity(z);
                var d=decoys.get(0);brokenTarget=d.getId();acceptedBreak=d.hurt(world.damageSources().mobAttack(z),d.getMaxHealth()+1);z.discard();});}
        if(t==1091){test("real_mob_broke_hittable_decoy",acceptedBreak&&brokenTarget>=0&&mc.level.getEntity(brokenTarget)==null,brokenTarget);
            test("owner_red_direction_edge",any(3,q->q.serial()>breakSerial&&q.eyes()&&q.skill()==5&&q.tr()>0&&q.fragments()>0),DisguiseRenderer.sample(3));}
        if(t==1114){mc.options.entityShadows().set(oldShadows);key(mc,shift);mc.options.setCameraType(previous);DisguiseRenderer.testing(false);tap("restore","");
            LOG.info("OMNI_DECOY_CAMO_DONE checks={} failures={} survival=true",tests,failed);}
    }
}
