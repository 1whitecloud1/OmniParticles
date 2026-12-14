package com.whitecloud233.modid.omniparticles.qa;

import com.mojang.logging.LogUtils;
import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.render.MorphRenderer;
import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

import java.net.InetAddress;
import java.time.Instant;

/** Dev-only actual remote actor test. The temporary integrated world never listens beyond loopback. */
@EventBusSubscriber(modid="omniparticles",value=Dist.CLIENT)
public final class ObserverQa {
    private static final String ROLE=System.getProperty("omniparticles.observerRole","");
    private static final String WORLD="omni-observer-"+Instant.now().toEpochMilli();
    private static final int PORT=25947;
    private static final boolean RED_SHEEP=Boolean.getBoolean("omniparticles.observeRedSheep");
    private static final boolean RELATIONS=Boolean.getBoolean("omniparticles.observeRelations");
    private static final boolean RESCUE=Boolean.getBoolean("omniparticles.observeRescue");
    private static int ticks, stage, afterGuest, stageSince;
    private static boolean requested, listening, sawGuest, done;

    private static int joins;
    private static boolean guestPresent;
    private static Player previousOwner;
    private static Player visibleActor;
    private static int visibleStage=-1, visibleTicks;
    private static java.util.UUID firstOwnerId;
    private record Witness(java.util.UUID id,int entityId) {}
    private static volatile Witness witnessOnline;
    private static Witness lastWitness;
    private static volatile String rescueOutcome="pending";

    private ObserverQa() {}

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if(ROLE.isEmpty()||done) return;
        Minecraft mc=Minecraft.getInstance();
        String directory=mc.gameDirectory.toPath().toAbsolutePath().normalize().getFileName().toString();
        if(!directory.equals("omni-observe-"+ROLE) || !(ROLE.equals("host")||ROLE.equals("guest"))) {
            done=true;
            LogUtils.getLogger().error("OMNI_OBSERVE_STOP wrong isolated profile");
            return;
        }
        if(++ticks>4400) {exit(mc,false,"timeout");return;}
        if(!requested) {
            if (mc.getOverlay()!=null) return;
            if(mc.screen instanceof AccessibilityOnboardingScreen) {mc.screen.onClose(); return;}
            if(!(mc.screen instanceof TitleScreen)) return;
            requested=true;
            mc.options.pauseOnLostFocus=false;
            if(ROLE.equals("host")) create(mc);
            else connect(mc);
            return;
        }
        if(mc.player==null||mc.level==null) {
            if(ROLE.equals("guest")&&stage==5&&ticks-stageSince>=60&&mc.screen instanceof TitleScreen) {
                stage=6;stageSince=ticks;connect(mc);
            } else if(ROLE.equals("guest")&&(stage==0&&ticks>800||stage>=5&&ticks-stageSince>350)) {
                exit(mc,false,"no loopback world");
            }
            return;
        }
        if(ROLE.equals("host")) host(mc); else guest(mc);
    }

    private static void connect(Minecraft mc) {
        ConnectScreen.startConnecting(new TitleScreen(),mc,new ServerAddress("127.0.0.1",PORT),
                new ServerData("OmniParticles loopback QA","127.0.0.1:"+PORT,ServerData.Type.OTHER),false,null);
    }

    private static void create(Minecraft mc) {
        var rules=new GameRules();
        rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false,null);
        var settings=new LevelSettings(WORLD,GameType.SURVIVAL,false,Difficulty.NORMAL,true,rules,
                WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel(WORLD,settings,new WorldOptions(305143L,false,false),
                access->access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                        .value().createWorldDimensions(), mc.screen);
    }

    private static void host(Minecraft mc) {
        var server=mc.getSingleplayerServer();
        if(server==null||!WORLD.equals(server.getWorldData().getLevelName())) return;
        var own=mc.player.getUUID();
        if(stage==0) {
            if(mc.player.tickCount<50) return;
            stage=1;
            server.execute(()->{
                var actor=server.getPlayerList().getPlayer(own);
                if(actor==null) return;
                var level=actor.serverLevel();
                var spawn=level.getSharedSpawnPos();
                int x=spawn.getX(),z=spawn.getZ();
                double y=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
                actor.connection.teleport(x+.5,y,z+.5,180f,0f);
            });
            OmniInput.send("become_human","",OmniIntents.Phase.TAP);
            return;
        }
        if(stage==1&&"human".equals(ClientMorphs.current(mc.player).form())) {
            stage=2;
            server.execute(()->{
                try {
                    server.setUsesAuthentication(false);
                    server.getConnection().startTcpServerListener(InetAddress.getByAddress(new byte[]{127,0,0,1}),PORT);
                    mc.execute(()->{listening=true;LogUtils.getLogger().info("OMNI_OBSERVE_LISTEN loopback:{}",PORT);});
                } catch(java.io.IOException failure) {
                    mc.execute(()->exit(mc,false,"loopback port unavailable"));
                }
            });
        }
        if(!listening) return;
        // Client entity visibility is not connection membership. Teleporting the witness
        // out of tracking range must not look like a disconnect to the host fixture.
        if((ticks&3)==0)server.execute(()->{
            var witness=server.getPlayerList().getPlayerByName("OmniWitness");
            witnessOnline=witness==null?null:new Witness(witness.getUUID(),witness.getId());
        });
        var online=witnessOnline;
        var remote=online==null?null:online.id();
        if(online!=null&&(!guestPresent||!online.equals(lastWitness))) {
            if(lastWitness!=null&&!online.id().equals(lastWitness.id())){
                exit(mc,false,"witness UUID changed on reconnect");
                return;
            }
            lastWitness=online;
            sawGuest=guestPresent=true;
            joins++;
            if(joins==1)afterGuest=0;
            reposition(server,own,remote,false);
            if(joins==2&&RELATIONS)ObserverRelationsQa.run(server,own,remote);
            if(joins==2&&RESCUE)server.execute(()->{
                var actor=server.getPlayerList().getPlayer(own);
                var guest=server.getPlayerList().getPlayer(remote);
                if(actor==null||guest==null){rescueOutcome="players missing";return;}
                try {ObserverRescueQa.run(actor,guest);rescueOutcome="passed";}
                catch(IllegalStateException failure){
                    rescueOutcome=failure.getMessage();
                    LogUtils.getLogger().error("OMNI_OBSERVE_RESCUE pass=false {}",rescueOutcome);
                }
            });
            LogUtils.getLogger().info("OMNI_OBSERVE_JOIN number={}",joins);
        }
        if(guestPresent && remote!=null) {
            afterGuest++;
            if(joins==1) {
                if(afterGuest==98) OmniInput.send("restore","",OmniIntents.Phase.TAP);
                if(afterGuest==180) OmniInput.send("become_human","",OmniIntents.Phase.TAP);
                if(afterGuest==270) reposition(server,own,remote,true);
                if(afterGuest==420) reposition(server,own,remote,false);
                if(afterGuest==540) visitNether(server, remote);
                if(afterGuest==690) returnFromNether(server, own, remote);
            } else if(joins==2&&RED_SHEEP)ObserverSheepQa.host(mc,remote,afterGuest);
            if(afterGuest>1270) exit(mc,false,"guest exceeded scenario");
        } else if(sawGuest&&guestPresent) {
            guestPresent=false;
            if(joins>=2) {
                String relations=RELATIONS?ObserverRelationsQa.outcome():"passed";
                String rescue=RESCUE?rescueOutcome:"passed";
                exit(mc,"passed".equals(relations)&&"passed".equals(rescue),
                        "guest disconnected twice after rejoining; relations="+relations+" rescue="+rescue);
            }
            else if(afterGuest<690)exit(mc,false,"first guest disconnected before dimension return");
        }
    }

    private static void reposition(net.minecraft.client.server.IntegratedServer server,
            java.util.UUID host,java.util.UUID guest,boolean far) {
        server.execute(()->{
            var witness=server.getPlayerList().getPlayer(guest);
            var actor=server.getPlayerList().getPlayer(host);
            if(actor!=null&&witness!=null)witness.connection.teleport(
                    actor.getX()+(far?192:0),actor.getY(),actor.getZ()-3.7,0f,0f);
        });
    }

    private static void visitNether(net.minecraft.client.server.IntegratedServer server, java.util.UUID guest) {
        server.execute(()->{
            var player=server.getPlayerList().getPlayer(guest);
            var nether=server.getLevel(net.minecraft.world.level.Level.NETHER);
            if(player==null||nether==null)return;
            for(int x=7;x<=9;x++)for(int z=7;z<=9;z++)
                nether.setBlockAndUpdate(new net.minecraft.core.BlockPos(x,130,z),
                        net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            player.teleportTo(nether,8.5,131,8.5,0,0);
        });
    }

    private static void returnFromNether(net.minecraft.client.server.IntegratedServer server,
            java.util.UUID host, java.util.UUID guest) {
        server.execute(()->{
            var actor=server.getPlayerList().getPlayer(host);
            var witness=server.getPlayerList().getPlayer(guest);
            if(actor!=null&&witness!=null)witness.teleportTo(actor.serverLevel(),
                    actor.getX(),actor.getY(),actor.getZ()-3.7,0,0);
        });
    }

    private static void guest(Minecraft mc) {
        if(!"OmniWitness".equals(mc.player.getScoreboardName())) {exit(mc,false,"guest identity mismatch");return;}
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        Player owner=mc.level.players().stream().filter(p->"OmniHost".equals(p.getScoreboardName())).findFirst().orElse(null);
        if(owner==null) {
            visibleTicks=0;
            if(stage==3&&previousOwner!=null&&previousOwner.isRemoved()&&
                    ClientMorphs.current(previousOwner).nativeBody()){
                stage=4;stageSince=ticks;
                LogUtils.getLogger().info("OMNI_OBSERVE_UNTRACK old entity detached and no active grain state");
            } else if(stage==8&&mc.level.dimension().equals(net.minecraft.world.level.Level.NETHER)
                    &&previousOwner!=null&&ClientMorphs.current(previousOwner).nativeBody()){
                stage=9;stageSince=ticks;
                LogUtils.getLogger().info("OMNI_OBSERVE_DIMENSION_AWAY nether has no stale Overworld grain state");
            } else if(stage>0&&ticks-stageSince>330)exit(mc,false,"remote actor not tracked in expected phase "+stage);
            return;
        }
        String state=ClientMorphs.current(owner).form();
        String rendered=MorphRenderer.lastDrawn(owner);
        String expected=stage==1?"native":"human";
        if(stage!=7 && !stableView(mc,owner,state.equals(expected)&&rendered.equals(expected))) {
            if(stage>0&&ticks-stageSince>330)exit(mc,false,"missing stable tracked view "+stage+" "+state+"/"+rendered);
            return;
        }
        if(stage==0&&state.equals("human")&&rendered.equals("human")) {
            stage=1; stageSince=ticks;
            firstOwnerId=owner.getUUID();
            capture(mc,"late-tracker-grains");
            LogUtils.getLogger().info("OMNI_OBSERVE_LATE_TRACK actual remote human draw");
        } else if(stage==1&&state.equals("native")&&rendered.equals("native")) {
            stage=2;stageSince=ticks;
            capture(mc,"tracked-restore");
            LogUtils.getLogger().info("OMNI_OBSERVE_RESTORE actual remote original render");
        } else if(stage==2&&state.equals("human")&&rendered.equals("human")) {
            capture(mc,"tracked-grains");
            stage=3;stageSince=ticks;previousOwner=owner;
        } else if(stage==4&&owner!=previousOwner&&owner.getUUID().equals(firstOwnerId)&&
                state.equals("human")&&rendered.equals("human")) {
            capture(mc,"retraced-grains");
            LogUtils.getLogger().info("OMNI_OBSERVE_RETRACK new remote entity actual grain draw");
            stage=8;stageSince=ticks;previousOwner=owner;
        } else if(stage==9&&mc.level.dimension().equals(net.minecraft.world.level.Level.OVERWORLD)
                &&owner!=previousOwner&&owner.getUUID().equals(firstOwnerId)&&state.equals("human")&&rendered.equals("human")) {
            capture(mc,"dimension-return-grains");
            LogUtils.getLogger().info("OMNI_OBSERVE_DIMENSION_RETURN fresh Overworld actor has actual grain render");
            stage=5;stageSince=ticks;previousOwner=owner;
            mc.level.disconnect();
            mc.disconnect(new TitleScreen());
        } else if(stage==6&&owner!=previousOwner&&owner.getUUID().equals(firstOwnerId)&&
                state.equals("human")&&rendered.equals("human")) {
            capture(mc,"rejoined-grains");
            if(RED_SHEEP){stage=7;stageSince=ticks;}
            else exit(mc,true,"late tracking, native restore, redo, untrack, retrack, dimension return and reconnect visible");
        } else if(stage==7&&ObserverSheepQa.guest(mc,owner)) {
            exit(mc,true,"late tracking, untrack, retrack, dimension return, reconnect and red wool shared interaction visible");
        } else if(stage>0&&ticks-stageSince>330) {
            exit(mc,false,"missing tracked transition " + state + "/" + rendered);
        }
    }

    private static boolean stableView(Minecraft mc, Player owner, boolean matches) {
        if(visibleStage!=stage||visibleActor!=owner) {
            visibleStage=stage;visibleActor=owner;visibleTicks=0;
        }
        var aim=owner.position().add(0,owner.getBbHeight()*.65,0).subtract(mc.player.getEyePosition());
        if(!matches||mc.screen!=null||mc.getOverlay()!=null||!mc.level.hasChunkAt(owner.blockPosition())
                ||aim.lengthSqr()<.01||mc.player.getLookAngle().dot(aim.normalize())<.85) {
            visibleTicks=0;
            return false;
        }
        return ++visibleTicks>=10;
    }

    private static void capture(Minecraft mc,String cue) {
        Screenshot.grab(mc.gameDirectory,"omni-loopback-"+cue+".png",mc.getMainRenderTarget(),
                msg->LogUtils.getLogger().info("OMNI_OBSERVE_CAPTURE {}",msg.getString()));
    }

    private static void exit(Minecraft mc,boolean pass,String reason) {
        if(done) return;
        done=true;
        LogUtils.getLogger().info("OMNI_OBSERVE_RESULT role={} pass={} {}",ROLE,pass,reason);
        mc.stop();
    }
}
