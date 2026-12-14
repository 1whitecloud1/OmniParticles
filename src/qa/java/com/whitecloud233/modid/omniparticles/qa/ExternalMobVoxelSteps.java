package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.render.MobParticleRenderer;
import com.whitecloud233.modid.omniparticles.client.render.external.ExternalMobParticles;
import com.whitecloud233.modid.omniparticles.client.render.external.GeckoBodyAdapter;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Real registry/attack/input test for the opt-in external-mod profile. No link to its Java types. */
public final class ExternalMobVoxelSteps {
    private static final Logger LOG=LoggerFactory.getLogger("OmniExternalMobQA");
    private static final java.util.concurrent.atomic.AtomicReferenceArray<UUID> ACTORS=
            new java.util.concurrent.atomic.AtomicReferenceArray<>(3);
    private static final ExternalMobParticles.Probe[] LAST=new ExternalMobParticles.Probe[3];
    private static final int LIVE=2;
    private static CameraType previous;
    private static String[] ids;
    private static int checks,failures;
    private static volatile Vec3 origin;
    private static long motionBefore;
    private static boolean simultaneous,deathMesh,gatherMesh,firstPile;
    private static volatile long spawnAge;
    private ExternalMobVoxelSteps(){}

    public static void step(Minecraft mc,int tick) {
        if(tick==0){
            if(mc.getSingleplayerServer()==null||!mc.getSingleplayerServer().getWorldData().getLevelName().startsWith("omni-native-"))
                throw new IllegalStateException("This scenario requires a disposable integrated world");
            String selection=System.getProperty("omniparticles.externalFixture.ids","").trim();
            ids=selection.isEmpty()?new String[0]:selection.split(",");
            if(ids.length!=2||ids[0].equals(ids[1]))
                throw new IllegalStateException("Pass two real external mob IDs via the external QA Gradle profile");
            checks=failures=0;motionBefore=0;simultaneous=deathMesh=gatherMesh=firstPile=false;spawnAge=-1;
            for(int i=0;i<ACTORS.length();i++)ACTORS.set(i,null);java.util.Arrays.fill(LAST,null);
            previous=mc.options.getCameraType();mc.options.setCameraType(CameraType.FIRST_PERSON);
            tap("restore","");tap("combat","off");tap("settings_auto","ecology:off");tap("settings_auto","shore:off");
            server(mc,p->{
                p.setGameMode(GameType.SURVIVAL);p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
                origin=Vec3.atBottomCenterOf(p.blockPosition());aim(p,0,8);
                ACTORS.set(0,spawn(p,ids[0],-.72,2.32,180));
                ACTORS.set(1,spawn(p,ids[0],.76,2.44,150));
                ACTORS.set(2,spawn(p,ids[1],0,2.32,180));
                if(ACTORS.get(2)!=null)park(p,2);
                spawnAge=p.level().getGameTime();
            });
        }
        if(tick>=12&&tick<=285) for(int i=0;i<ACTORS.length();i++){
            var id=ACTORS.get(i);if(id==null)continue;
            if(!GeckoFixtureChecks.mode().isEmpty()) GeckoBodyAdapter.watch(id);
            var sample=ExternalMobParticles.probe(id);
            if(sample!=null&&sample.samples()>0&&sample.replaced()&&sample.mode()==LIVE){
                if(LAST[i]==null)capture(mc,"actor-"+i+"-full");
                LAST[i]=sample;
            }
            if(i==2&&tick>=215&&sample!=null&&sample.samples()>0&&sample.replaced()){
                if(sample.mode()==4&&!firstPile&&!GeckoFixtureChecks.mode().isEmpty()){
                    firstPile=true;
                    capture(mc,"second-pile-first-visible");
                }
                if(sample.mode()==4&&find(mc,2)==null&&!deathMesh){
                    deathMesh=true;capture(mc,"retained-body-debris-after-entity-removal");
                }
                if(sample.mode()==5&&!gatherMesh){
                    gatherMesh=true;capture(mc,"retained-body-gather");
                }
            }
            if((tick&3)==i&&MobParticleRenderer.active(id))ExternalMobParticles.requestProbe(id);
        }
        if(tick>=74&&tick<=115&&full(ACTORS.get(0))&&full(ACTORS.get(1))&&
            MobParticleRenderer.active(ACTORS.get(0))&&MobParticleRenderer.active(ACTORS.get(1))&&!simultaneous) {
            simultaneous=true;
            capture(mc,"same-model-two-live-poses");
        }
        switch(tick) {
            case 16 -> {
                if(!GeckoFixtureChecks.mode().isEmpty()){
                    var settings=GeckoFixtureChecks.shaderMode();
                    check("actual_shader_profile",settings.pass(),settings.evidence());
                    var renderers = GeckoFixtureChecks.creatureRenderers(mc, find(mc,0), find(mc,2));
                    check("actual_distinct_geckolib_entity_renderers", renderers.pass(), renderers.evidence());
                }
                check("both_registry_types_loaded",spawnAge>=0&&find(mc,0)!=null&&find(mc,1)!=null&&find(mc,2)!=null,java.util.Arrays.toString(ids));
                check("no_damage_no_conversion",!full(ACTORS.get(0))&&!full(ACTORS.get(1)),"untouched original actors");
                capture(mc,"native-before");
            }
            case 20 -> attack(mc,0);
            case 36 -> {
                check("native_player_does_not_convert",!active(0),"real vanilla player attack");
                server(mc,p->check("native_hit_paid",hp(p,0)<24,"hp="+hp(p,0)));
                tap("select_form","human");
                server(mc,p->{var m=target(p,1);if(m!=null)m.setInvulnerable(true);});
            }
            case 54 -> attack(mc,1);
            case 59 -> {
                check("unpaid_invulnerable_no_visual",!active(1)&&!full(ACTORS.get(1)),"invulnerable selected actor");
                server(mc,p->{var m=target(p,1);check("unpaid_hp_unchanged",m!=null&&m.getHealth()==24,"hp="+hp(p,1));if(m!=null)m.setInvulnerable(false);});
            }
            case 65 -> attack(mc,0);
            case 77 -> attack(mc,1);
            case 88 -> {
                var q=ExternalMobParticles.probe(ACTORS.get(0));if(q!=null)motionBefore=q.poseHash();
                server(mc,p->{var m=target(p,0);if(m!=null){m.setYHeadRot(106);m.setYRot(125);}});
            }
            case 91,93,95,97,99,101,103 -> {
                double delta=(tick-91)*.045;
                server(mc,p->{var m=target(p,0);if(m!=null){
                    m.moveTo(origin.x-.72-delta,origin.y,origin.z+2.32,125,0);
                    m.setYHeadRot(106);}});
            }
            case 107 -> {
                var one=ExternalMobParticles.probe(ACTORS.get(0));var two=ExternalMobParticles.probe(ACTORS.get(1));
                check("first_two_actual_whole_models",complete(LAST[0])&&complete(LAST[1])&&simultaneous,"first="+LAST[0]+" second="+LAST[1]);
                check("same_species_separate_poses",one!=null&&two!=null&&one.model().equals(two.model())
                        &&one.poseHash()!=two.poseHash()&&one.poseHash()!=motionBefore,
                        "before="+motionBefore+" first="+one+" second="+two);
                server(mc,p->check("same_native_actors_paid",hp(p,0)>0&&hp(p,0)<23.99f&&hp(p,1)>0&&hp(p,1)<24,
                    "original uuid="+ACTORS.get(0)+","+ACTORS.get(1)+" hp="+hp(p,0)+","+hp(p,1)));
                capture(mc,"animated-native-shape");
            }
            case 111 -> {
                if(!GeckoFixtureChecks.mode().isEmpty())server(mc,p->{
                    var mob=target(p,1);if(mob!=null)mob.setGlowingTag(true);
                });
            }
            case 120 -> {
                if(!GeckoFixtureChecks.mode().isEmpty()){
                    var mob=find(mc,1);var q=ExternalMobParticles.probe(ACTORS.get(1));
                    check("gecko_glowing_native_fallback",mob!=null&&mc.shouldEntityAppearGlowing(mob)&&active(1)&&
                            q!=null&&!q.replaced()&&q.failure()!=null&&q.failure().startsWith("unsupported-gecko-material"),
                            "same uuid="+ACTORS.get(1)+" probe="+q);
                    capture(mc,"gecko-glowing-native-fallback");
                    server(mc,p->{var actor=target(p,1);if(actor!=null)actor.setGlowingTag(false);});
                }
            }
            case 135 -> {
                if(!GeckoFixtureChecks.mode().isEmpty()){
                    var mob=find(mc,1);var q=ExternalMobParticles.probe(ACTORS.get(1));
                    check("same_gecko_actor_recovers_from_fallback",mob!=null&&!mc.shouldEntityAppearGlowing(mob)
                            &&active(1)&&complete(q)&&q.mode()==LIVE,"same uuid="+ACTORS.get(1)+" probe="+q);
                    capture(mc,"gecko-recovered-from-fallback");
                }
            }
            case 164 -> {
                check("both_same_actors_restored",find(mc,0)!=null&&find(mc,1)!=null&&!active(0)&&!active(1),
                        "expired without recreating mob");
                capture(mc,"first-native-restored");
                server(mc,p->{park(p,0);park(p,1);var m=target(p,2);if(m!=null)m.moveTo(origin.x,origin.y,origin.z+2.32,180,0);});
            }
            case 173 -> {
                if (System.getProperty("omniparticles.geckoFixture.shaders")!=null &&
                        find(mc,2)!=null && !active(2)) capture(mc,"second-native-before");
            }
            case 176 -> attack(mc,2);
            case 199 -> {
                check("second_registry_retains_own_shape_texture",complete(LAST[2])&&LAST[0]!=null
                        &&(!LAST[0].model().equals(LAST[2].model())||!LAST[0].texture().equals(LAST[2].texture())),
                        "first="+LAST[0]+" second="+LAST[2]+" lastProbe="+ExternalMobParticles.probe(ACTORS.get(2))+
                        " row="+(find(mc,2)==null?null:MobParticleRenderer.externalRow(find(mc,2))));
                server(mc,p->check("second_actual_damage",hp(p,2)>0&&hp(p,2)<24,"hp="+hp(p,2)));
                if(!GeckoFixtureChecks.mode().isEmpty()) {
                    var geo=GeckoBodyAdapter.get(ACTORS.get(2));
                    check("gecko_live_world_scale",geo.mainCommits()>0&&Float.isFinite(geo.liveScale())&&geo.liveScale()>0,geo.toString());
                    check("gecko_shadow_did_not_consume_main",
                            complete(LAST[2])&&geo.mainCommits()>0&&("on".equals(GeckoFixtureChecks.mode())?
                            geo.shadowSkipCount()>0:geo.shadowSkipCount()==0),geo.toString());
                }
                capture(mc,"second-whole");
            }
            case 210 -> server(mc,p->{var m=target(p,2);if(m!=null){m.invulnerableTime=0;m.setHealth(.45f);}});
            case 215 -> attack(mc,2);
            case 225 -> server(mc,p->check("actual_finishing_hit",hp(p,2)<=0,"hp="+hp(p,2)));
            case 251 -> tap("select_base_form","swarm");
            case 281 -> {
                if(!GeckoFixtureChecks.mode().isEmpty()) {
                    var geo=GeckoBodyAdapter.get(ACTORS.get(2));
                    check("gecko_detached_pile_keeps_live_scale",geo.fallenCommits()>0&&geo.removedCommits()>0&&
                            geo.liveScale()>0&&Math.abs(geo.liveScale()-geo.fallenScale())<.025f,geo.toString());
                }
                check("retained_shape_after_entity_removal",deathMesh,"registered actor removed; retained textured particle draw");
                check("retained_shape_during_swarm_gather",gatherMesh,"actual Swarm pickup of original victim's grains");
            }
            case 289 -> {tap("restore","");mc.options.setCameraType(previous);
                server(mc,p->{for(int i=0;i<ACTORS.length();i++){var m=target(p,i);if(m!=null)m.discard();}});}
            case 297 -> {
                LOG.info("OMNI_EXTERNAL_MOB_VOXEL_DONE checks={} failures={} types={} world={}",checks,failures,
                        java.util.Arrays.toString(ids),mc.getSingleplayerServer().getWorldData().getLevelName());
                if(failures!=0)throw new IllegalStateException("External creature particle QA failed: "+failures+"/"+checks);
            }
            default -> { }
        }
    }
    private static boolean complete(ExternalMobParticles.Probe q){
        return q!=null&&q.replaced()&&q.faces()>0&&q.grains()>20&&q.colors()>1&&q.samples()>0
                &&q.model()!=null&&!q.model().isBlank()&&q.texture()!=null&&!q.texture().startsWith("minecraft:");
    }
    private static boolean full(UUID id) {
        if(id==null)return false;var q=ExternalMobParticles.probe(id);return q!=null&&q.replaced()&&q.mode()==LIVE&&q.samples()>0;
    }
    private static boolean active(int i){return ACTORS.get(i)!=null&&MobParticleRenderer.active(ACTORS.get(i));}
    private static UUID spawn(ServerPlayer p,String type,double x,double z,float yaw) {
        var id=ResourceLocation.parse(type);
        if("minecraft".equals(id.getNamespace()))return null;
        var kind=BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
        if(kind==null||!(kind.create(p.serverLevel()) instanceof Mob m))return null;
        m.setNoAi(true);m.setNoGravity(true);m.setSilent(true);m.setPersistenceRequired();
        m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(24);
        m.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        m.setHealth(24);m.moveTo(origin.x+x,origin.y,origin.z+z,yaw,0);
        return p.serverLevel().addFreshEntity(m)?m.getUUID():null;
    }
    private static void park(ServerPlayer p,int i){var m=target(p,i);if(m!=null)m.moveTo(origin.x+4+i,origin.y,origin.z+5,0,0);}
    private static Mob target(ServerPlayer p,int i){
        return ACTORS.get(i)!=null&&p.serverLevel().getEntity(ACTORS.get(i)) instanceof Mob m?m:null;
    }
    private static float hp(ServerPlayer p,int i){var m=target(p,i);return m==null?-1:m.getHealth();}
    private static LivingEntity find(Minecraft mc,int i){
        return ACTORS.get(i)==null||mc.level==null||mc.player==null?null:mc.level.getEntitiesOfClass(LivingEntity.class,
                mc.player.getBoundingBox().inflate(16),e->ACTORS.get(i).equals(e.getUUID())).stream().findFirst().orElse(null);
    }
    private static void attack(Minecraft mc,int i){
        var e=find(mc,i);if(e==null||mc.player==null||mc.gameMode==null){check("real_attack_target_loaded",false,"index="+i);return;}
        mc.gameMode.attack(mc.player,e);mc.player.swing(InteractionHand.MAIN_HAND);
    }
    private static void aim(ServerPlayer p,float yaw,float pitch){
        p.connection.teleport(origin.x,origin.y,origin.z,yaw,pitch);p.setDeltaMovement(Vec3.ZERO);p.hurtMarked=true;
    }
    private static void server(Minecraft mc,Consumer<ServerPlayer> task){
        var level=mc.getSingleplayerServer();if(level==null||mc.player==null)return;UUID id=mc.player.getUUID();
        level.execute(()->{var p=level.getPlayerList().getPlayer(id);if(p!=null)task.accept(p);});
    }
    private static void tap(String action,String arg){OmniInput.send(action,arg,Phase.TAP);}
    private static synchronized void check(String name,boolean pass,String evidence){
        checks++;if(!pass)failures++;LOG.info("OMNI_EXTERNAL_MOB_VOXEL_CHECK {} pass={} {}",name,pass,evidence);
    }
    private static void capture(Minecraft mc,String suffix){
        var server=mc.getSingleplayerServer();if(server==null)return;
        String name=server.getWorldData().getLevelName()+"-external-mob-"+suffix+".png";
        Screenshot.grab(mc.gameDirectory,name,mc.getMainRenderTarget(),msg->LOG.info("OMNI_EXTERNAL_MOB_VOXEL_FRAME {} {}",suffix,msg.getString()));
    }
}
