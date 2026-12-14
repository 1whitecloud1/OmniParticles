package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.ui.MorphSettingsScreen;
import com.whitecloud233.modid.omniparticles.client.ui.MorphWheel;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.mimic.AutoEcology;
import com.whitecloud233.modid.omniparticles.mimic.MimicAppearance;
import com.whitecloud233.modid.omniparticles.mimic.client.MimicView;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import com.whitecloud233.modid.omniparticles.settings.AutoPreferences;
import com.whitecloud233.modid.omniparticles.settings.client.RoomView;
import java.util.LinkedHashMap;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.slf4j.LoggerFactory;

/** Disposable isolated world. Only terrain and sample animals are fixtures: all settings, sampling,
 * habitat entry, animal selection and automatic return go through the live player's production routes. */
public final class AutoMorphSteps {
    private static final org.slf4j.Logger LOG=LoggerFactory.getLogger("OmniAutoMorph");
    private static final LinkedHashMap<BlockPos,BlockState> before=new LinkedHashMap<>();
    private static volatile BlockPos cave,pool,lava,bench;
    private static Vec3 start;private static MobEffectInstance previousFire;
    private static volatile String snapshot="",serverForm="",habitat="";
    private static volatile int light=15;
    private static volatile boolean crouched,benchDry;private static boolean genuinelyDove;
    private static UUID animal;
    private static CameraType camera;
    private static String originalMode;
    private static boolean originalEco,originalShore,originalSneak;
    private static int checks,failed;
    private static void set(net.minecraft.server.level.ServerLevel l,BlockPos pos,BlockState state){
        before.putIfAbsent(pos,l.getBlockState(pos));l.setBlock(pos,state,2);
    }
    private static void prepare(ServerPlayer p){
        var l=p.serverLevel();start=p.position();var fire=p.getEffect(MobEffects.FIRE_RESISTANCE);previousFire=fire==null?null:new MobEffectInstance(fire);cave=p.blockPosition().offset(8,9,0);
        pool=cave.east(11);lava=pool.south(8);bench=cave.south(11);
        for(int x=-4;x<=16;x++)for(int z=-4;z<=16;z++)set(l,cave.offset(x,-1,z),Blocks.STONE.defaultBlockState());
        for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++)for(int y=0;y<=3;y++)
            if(Math.abs(x)==3||Math.abs(z)==3||y==3)set(l,cave.offset(x,y,z),Blocks.STONE.defaultBlockState());
        for(var pos:new BlockPos[]{pool,lava})for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++){
            var q=pos.offset(x,0,z);set(l,q,Math.abs(x)==2||Math.abs(z)==2?Blocks.STONE.defaultBlockState():
                     pos.equals(pool)?Blocks.WATER.defaultBlockState():Blocks.LAVA.defaultBlockState());
        }
        p.setGameMode(GameType.SURVIVAL);place(p,cave);
    }
    private static void place(ServerPlayer p,BlockPos pos){var v=Vec3.atBottomCenterOf(pos);p.connection.teleport(v.x,v.y+.01,v.z,0,0);p.setDeltaMovement(Vec3.ZERO);}
    private static void sampleAnimal(ServerPlayer p,boolean fish){
        removeAnimal(p);place(p,bench);
        Mob a=(fish?EntityType.COD:EntityType.CAT).create(p.serverLevel());if(a==null)return;
        var point=Vec3.atBottomCenterOf(bench.south(3));if(fish){set(p.serverLevel(),bench.south(3).below(),Blocks.WATER.defaultBlockState());point=point.add(0,-.29,0);}
        a.setNoAi(true);a.setSilent(true);a.setNoGravity(true);a.setPersistenceRequired();a.moveTo(point.x,point.y+.015,point.z,180,0);
        if(!p.serverLevel().addFreshEntity(a))return;animal=a.getUUID();
        Vec3 d=a.getBoundingBox().getCenter().subtract(p.getEyePosition());
        float pitch=(float)-Math.toDegrees(Math.atan2(d.y,d.horizontalDistance()));
        p.connection.teleport(p.getX(),p.getY(),p.getZ(),0,pitch);
    }
    private static void removeAnimal(ServerPlayer p){if(animal!=null){var a=p.serverLevel().getEntity(animal);if(a!=null)a.discard();animal=null;}}
    private static void status(ServerPlayer p){
        snapshot=AutoEcology.origin(p);serverForm=MorphSessions.current(p).form();
        light=p.level().getMaxLocalRawBrightness(p.blockPosition());crouched=p.isShiftKeyDown();
        benchDry=bench!=null&&p.blockPosition().equals(bench)&&p.onGround()&&!p.isPassenger()&&!p.isInWater();
        habitat="at="+p.blockPosition()+" light="+light+" sneak="+crouched+" eco="+AutoPreferences.enabled(p,"ecology")+
                " shore="+AutoPreferences.enabled(p,"shore")+" passengers="+p.isPassenger();
    }
    private static void clean(ServerPlayer p){removeAnimal(p);p.removeEffect(MobEffects.FIRE_RESISTANCE);if(previousFire!=null)p.addEffect(previousFire);if(start!=null)p.connection.teleport(start.x,start.y,start.z,0,0);
        var l=p.serverLevel();for(var pair:before.entrySet())l.setBlock(pair.getKey(),pair.getValue(),2);before.clear();}
    private static void server(Minecraft mc,Consumer<ServerPlayer> f){
        var s=mc.getSingleplayerServer();var id=mc.player.getUUID();s.execute(()->{var p=s.getPlayerList().getPlayer(id);if(p!=null)f.accept(p);});}
    private static void send(String key,String arg){OmniInput.send(key,arg,Phase.TAP);}
    private static void human(){send("select_base_form","human");}
    private static String form(Minecraft mc){return ClientMorphs.current(mc.player).form();}
    private static String species(Minecraft mc){var tag=MimicView.sample(mc.player);return tag==null?"":MimicAppearance.species(tag);}
    private static boolean click(Minecraft mc,String name){double[] b;
        if(mc.screen instanceof MorphWheel w)b=w.controlBounds(name);
        else if(mc.screen instanceof MorphSettingsScreen s)b=s.bounds(name);else return false;
        if(b==null||b[2]<=0||b[3]<=0)return false;double x=b[0]+b[2]/2,y=b[1]+b[3]/2;
        return mc.screen.mouseClicked(x,y,0)&&mc.screen.mouseReleased(x,y,0);}
    private static void check(Minecraft m,boolean pass,String name){checks++;if(!pass)failed++;LOG.info("OMNI_AUTO_CHECK {} {} server={} origin={} client={}/{} {}",pass?"PASS":"FAIL",name,serverForm,snapshot,form(m),species(m),habitat);}
    public static boolean captureAt(int t){return switch(t){case 53,122,169,197,235,284,404,416,477->true;default->false;};}
    public static void step(Minecraft m,int t){
        if(t%2==0)server(m,AutoMorphSteps::status);
        switch(t){
            case 0->{checks=failed=0;genuinelyDove=benchDry=false;animal=null;before.clear();camera=m.options.getCameraType();originalSneak=m.options.keyShift.isDown();
                m.options.setCameraType(CameraType.THIRD_PERSON_BACK);m.options.keyShift.setDown(false);if(m.screen!=null)m.setScreen(null);
                send("restore","");RoomView.request();server(m,AutoMorphSteps::prepare);}
            case 6->{originalMode=RoomView.mode();originalEco=RoomView.auto("ecology");originalShore=RoomView.auto("shore");
                RoomView.setMode("survival");send("settings_auto","ecology:off");send("settings_auto","shore:off");}
            case 11->human();
            case 15->m.options.keyShift.setDown(true);
            case 21->{check(m,"human".equals(form(m))&&!RoomView.auto("ecology"),"off does not transform");KeyMapping.click(OmniInput.wheel().getKey());}
            case 26->{if(!(m.screen instanceof MorphWheel))m.setScreen(new MorphWheel());}
            case 31->click(m,"wheel/categories/auto");
            case 39->click(m,"wheel/outer/slot1");
            case 46->check(m,m.screen instanceof MorphSettingsScreen&&click(m,"row0"),"actual wheel / auto / detailed preference click");
            case 54->{check(m,RoomView.auto("ecology"),"server settings acknowledgment on");m.setScreen(null);m.options.keyShift.setDown(true);}
            case 79->{check(m,form(m).equals("human")&&snapshot.isEmpty()&&light<=5&&crouched,"survival locked cat does not morph after full dark dwell");
                m.options.keyShift.setDown(false);server(m,p->sampleAnimal(p,false));}
            case 95->OmniInput.send("mimic_scan","",Phase.PRESS);
            case 117->OmniInput.send("mimic_scan","",Phase.RELEASE);
            case 123->{check(m,form(m).equals("entity")&&species(m).equals("cat")&&snapshot.isEmpty(),"real 0.6s scan learns cat; manual body not auto-owned");server(m,AutoMorphSteps::removeAnimal);}
            case 128->{human();server(m,p->place(p,cave));}
            case 140->m.options.keyShift.setDown(true);
            case 148->check(m,form(m).equals("human")&&light<=5&&crouched,"short dark crouch below enter threshold");
            case 168->check(m,form(m).equals("entity")&&species(m).equals("cat")&&snapshot.equals("stalk"),"learned cat automatically enters on 0.8s dark crouch");
            case 178->send("select_base_form","cube");
            case 197->{check(m,form(m).equals("cube")&&snapshot.isEmpty(),"manual nonhuman takeover is never stolen");human();}
            case 225->{check(m,species(m).equals("cat")&&snapshot.equals("stalk"),"automatic entry re-arms from 1x grain human");
                m.options.keyShift.setDown(false);}
            case 237->check(m,form(m).equals("human")&&snapshot.isEmpty(),"leave crouch restores grain human");
            case 245->server(m,p->place(p,pool));
            case 265->{check(m,form(m).equals("human")&&!m.player.isPassenger(),"shore off really prevents automatic boat");send("settings_auto","shore:on");}
            case 285->check(m,form(m).equals("boat")&&m.player.isPassenger(),"shore on creates and mounts real particle boat");
            case 290->send("primary","");
            case 299->{check(m,form(m).equals("boat")&&m.player.isPassenger(),"no learned fish: primary does not discard empty boat");send("restore","");}
            // Once native, return to a DRY bank before selecting grain human; a new human left on water legitimately boards.
            case 303->server(m,p->place(p,bench));
            case 307->human();
            case 312->server(m,p->sampleAnimal(p,true));
            case 327->check(m,benchDry&&form(m).equals("human")&&!m.player.isPassenger(),"genuine dry bank, unmounted and in grain human before fish scan");
            case 330->OmniInput.send("mimic_scan","",Phase.PRESS);
            case 352->OmniInput.send("mimic_scan","",Phase.RELEASE);
            case 358->{check(m,form(m).equals("entity")&&species(m).equals("cod"),"real scan learns cod");server(m,AutoMorphSteps::removeAnimal);}
            case 364->human();
            case 372->server(m,p->place(p,pool));
            case 389->{check(m,form(m).equals("boat")&&m.player.isPassenger(),"second waterline creates empty owned boat");
                server(m,p->{for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++)for(int y=-3;y<=-1;y++)
                   set(p.serverLevel(),pool.offset(x,y,z),y==-3||Math.abs(x)==2||Math.abs(z)==2?Blocks.STONE.defaultBlockState():Blocks.WATER.defaultBlockState());});}
            case 394->send("primary","");
            case 412->{genuinelyDove=form(m).equals("entity")&&species(m).equals("cod")&&snapshot.equals("dive")&&!m.player.isPassenger()&&m.player.isInWater();
                check(m,genuinelyDove,"boat primary enters learned cod and stays genuinely submerged");}
            case 426->server(m,p->place(p,bench));
            case 448->{check(m,genuinelyDove&&form(m).equals("human")&&snapshot.isEmpty(),"dry shore returns an actual cod to grain human after exit dwell");
                RoomView.setMode("party");server(m,p->{p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE,180,0));place(p,lava);});}
            case 477->check(m,RoomView.party()&&form(m).equals("entity")&&species(m).equals("strider")&&snapshot.equals("lava")&&!m.player.isCreative(),"party ignores unlock: actual lava triggers previously unseen strider");
            case 482->server(m,p->place(p,bench));
            case 511->{check(m,form(m).equals("human")&&snapshot.isEmpty(),"strider exits after leaving lava");send("restore","");
                send("settings_auto","ecology:"+(originalEco?"on":"off"));send("settings_auto","shore:"+(originalShore?"on":"off"));RoomView.setMode(originalMode);
                m.options.keyShift.setDown(originalSneak);m.options.setCameraType(camera);server(m,AutoMorphSteps::clean);}
            case 533->{boolean ok=checks>0&&failed==0;LOG.info("OMNI_AUTO_RESULT pass={} checks={} failed={} actualWorld={} nativeSurvival=true",ok,checks,failed,m.getSingleplayerServer().getWorldData().getLevelName());
                LOG.info("OMNI_AUTO_MORPH_DONE checks={} failures={}",checks,failed);
                if(!ok)throw new IllegalStateException("Auto ecology game/setting checks failed; see OMNI_AUTO_CHECK");}
        }
    }
}
