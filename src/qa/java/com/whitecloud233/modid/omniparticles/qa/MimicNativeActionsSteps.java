package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.combat.MorphResources;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.mimic.MimicAppearance;
import com.whitecloud233.modid.omniparticles.mimic.client.MimicView;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.TropicalFish;
import net.minecraft.world.entity.animal.horse.Llama;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/** Isolated Java-client scenario. Uses the actual scan and secondary intents, not fake transitions. */
public final class MimicNativeActionsSteps {
    private static final Logger LOG = LoggerFactory.getLogger("OmniNativeQA");
    private static final String TAG = "omniparticles.mimic_llama";
    private static CameraType oldCamera;
    private static BlockPos stand;
    private static UUID source;
    private static Set<UUID> firstLlamas = Set.of(), secondLlamas = Set.of();
    private static int beforeMass;
    private static volatile boolean blocked, summoned, priced, cooldown, stillPresent, expired, earlyCast, released;
    private static boolean trader, recoveryPose, raft, vibrant;

    private MimicNativeActionsSteps() {}

    public static void step(Minecraft mc, int tick) {
        switch (tick) {
            case 0 -> {
                oldCamera = mc.options.getCameraType();
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                stand = null; source = null; firstLlamas = secondLlamas = Set.of();
                blocked = summoned = priced = cooldown = stillPresent = expired = earlyCast = released = false;
                trader = recoveryPose = raft = vibrant = false;
                tap("restore");
            }
            case 3 -> server(mc, MimicNativeActionsSteps::traderFixture);
            case 10, 242, 276 -> key("mimic_scan",Phase.PRESS);
            case 29, 261, 295 -> key("mimic_scan",Phase.RELEASE);
            case 33 -> trader = species(mc,"wandering_trader");
            case 34 -> server(mc, MimicNativeActionsSteps::blockSpawnCells);
            case 39, 55, 75, 224 -> tap("secondary");
            case 47 -> server(mc,p->{
                blocked = stand != null && llamas(p).isEmpty() && MorphResources.mass(p)>=beforeMass;
                removeWalls(p);
                beforeMass = MorphResources.mass(p);
            });
            case 65 -> server(mc,p->{
                firstLlamas = llamas(p);
                summoned = firstLlamas.size()==2 && MorphSessions.current(p).form().equals("entity");
                int spent=beforeMass-MorphResources.mass(p);
                priced = spent>=9 && spent<=10;
                LOG.info("OMNI_P3_NATIVE_CAST blocked={} pair={} massSpent={}", blocked,summoned,spent);
            });
            case 85 -> server(mc,p->cooldown=firstLlamas.size()==2 && living(p,firstLlamas) && llamas(p).stream().allMatch(firstLlamas::contains));
            case 146 -> {
                var sample=MimicView.sample(mc.player);
                recoveryPose=sample!=null&&species(mc,"wandering_trader")&&MimicAppearance.posture(sample).isEmpty();
                server(mc,p->stillPresent=firstLlamas.size()==2&&living(p,firstLlamas));
            }
            case 185 -> server(mc,p->expired=firstLlamas.size()==2&&gone(p,firstLlamas));
            case 228 -> server(mc,p->{secondLlamas=llamas(p);earlyCast=secondLlamas.size()==2;});
            case 230, 267, 303 -> tap("restore");
            case 235 -> server(mc,p->{
                released=earlyCast&&gone(p,secondLlamas)&&MorphSessions.current(p).nativeBody();
                boatFixture(p);
            });
            case 265 -> {
                var sample=MimicView.sample(mc.player);
                raft=sample!=null&&species(mc,"boat")&&"bamboo".equals(sample.getString("Coat"))
                    && clientProxy(mc) instanceof Boat boat&&boat.getVariant()==Boat.Type.BAMBOO;
                LOG.info("OMNI_P3_NATIVE_RAFT sample={} render={}",sample,raft);
            }
            case 270 -> server(mc, MimicNativeActionsSteps::fishFixture);
            case 300 -> {
                var sample=MimicView.sample(mc.player);
                vibrant=sample!=null && species(mc,"tropicalfish")
                    && sample.getInt("BaseColor")==DyeColor.CYAN.getId()
                    && sample.getInt("PatternColor")==DyeColor.YELLOW.getId()
                    && clientProxy(mc) instanceof TropicalFish fish && fish.getVariant()==TropicalFish.Pattern.SUNSTREAK
                    && fish.getBaseColor()==DyeColor.CYAN && fish.getPatternColor()==DyeColor.YELLOW;
                LOG.info("OMNI_P3_NATIVE_FISH sample={} render={}",sample,vibrant);
            }
            case 310 -> {
                mc.options.setCameraType(oldCamera);
                server(mc,p->{
                    removeFixture(p);
                    removeWalls(p);
                    boolean pass = trader&&blocked&&summoned&&priced&&cooldown&&recoveryPose&&stillPresent&&expired
                        &&earlyCast&&released&&raft&&vibrant&&MorphSessions.current(p).nativeBody();
                    LOG.info("OMNI_P3_NATIVE_RESULT pass={} trader={} blocked={} pair={} cost={} cooldown={} poseTime={} stillAlive={} expiry={} recast={} exitCleanup={} raft={} fish={}",
                        pass,trader,blocked,summoned,priced,cooldown,recoveryPose,stillPresent,expired,earlyCast,released,raft,vibrant);
                });
            }
            default -> {}
        }
    }

    private static void traderFixture(ServerPlayer p) {
        stand=p.blockPosition();
        MorphResources.refund(p,100);
        var trader=EntityType.WANDERING_TRADER.create(p.serverLevel());
        if (trader==null)return;
        trader.setNoAi(true);
        trader.setSilent(true);
        trader.setInvulnerable(true);
        if (place(p,trader,0,4)) aim(p,5);
    }

    private static void blockSpawnCells(ServerPlayer p) {
        removeFixture(p);
        if(stand==null)return;
        var level=p.serverLevel();
        level.setBlock(stand.west(),Blocks.STONE.defaultBlockState(),3);
        level.setBlock(stand.east(),Blocks.STONE.defaultBlockState(),3);
        beforeMass = MorphResources.mass(p);
    }

    private static void removeWalls(ServerPlayer p) {
        if(stand==null)return;
        var level=p.serverLevel();
        for(var at:new BlockPos[]{stand.west(),stand.east()})
            if(level.getBlockState(at).is(Blocks.STONE)) level.removeBlock(at,false);
    }

    private static void boatFixture(ServerPlayer p) {
        if(stand==null)return;
        var boat=EntityType.BOAT.create(p.serverLevel());
        if(boat==null)return;
        boat.setVariant(Boat.Type.BAMBOO);
        boat.setNoGravity(true);
        if(place(p,boat,0,3.7))aim(p,21.5F);
    }

    private static void fishFixture(ServerPlayer p) {
        removeFixture(p);
        if(stand==null)return;
        var fish=EntityType.TROPICAL_FISH.create(p.serverLevel());
        if(fish==null)return;
        var style=new CompoundTag();
        style.putInt("Variant",new TropicalFish.Variant(TropicalFish.Pattern.SUNSTREAK,DyeColor.CYAN,DyeColor.YELLOW).getPackedId());
        fish.readAdditionalSaveData(style);
        fish.setNoAi(true);
        fish.setNoGravity(true);
        fish.setSilent(true);
        fish.setInvulnerable(true);
        if(place(p,fish,.85,4))aim(p,9);
    }

    private static boolean place(ServerPlayer p,Entity actor,double y,double z) {
        var at=Vec3.atBottomCenterOf(stand).add(0,y,z);
        actor.moveTo(at.x,at.y,at.z,180,0);
        if(!p.serverLevel().addFreshEntity(actor))return false;
        source=actor.getUUID();
        return true;
    }

    private static void aim(ServerPlayer p,float pitch) {
        var at=Vec3.atBottomCenterOf(stand);
        p.connection.teleport(at.x,at.y,at.z,0,pitch);
    }

    private static void removeFixture(ServerPlayer p) {
        if(source==null)return;
        Entity fixture=p.serverLevel().getEntity(source);
        if(fixture!=null)fixture.discard();
        source=null;
    }

    private static Set<UUID> llamas(ServerPlayer p) {
        return p.serverLevel().getEntitiesOfClass(Llama.class,p.getBoundingBox().inflate(10),
            llama->llama.getTags().contains(TAG)&&p.getUUID().equals(llama.getOwnerUUID()))
            .stream().map(Entity::getUUID).collect(Collectors.toSet());
    }

    private static boolean living(ServerPlayer p,Set<UUID> ids){
        return ids.stream().allMatch(id->p.serverLevel().getEntity(id) instanceof Llama llama&&llama.isAlive());
    }

    private static boolean gone(ServerPlayer p,Set<UUID> ids){
        return ids.stream().noneMatch(id->p.serverLevel().getEntity(id)!=null);
    }

    private static boolean species(Minecraft mc,String expected) {
        var tag=MimicView.sample(mc.player);
        return tag!=null&&"entity".equals(ClientMorphs.current(mc.player).form())&&expected.equals(MimicAppearance.species(tag));
    }

    /** QA-only inspection of the actual renderer's proxy; never creates/samples a substitute. */
    private static Entity clientProxy(Minecraft mc) {
        try {
            var samples=MimicView.class.getDeclaredField("SAMPLES");
            samples.setAccessible(true);
            Object row=((Map<?,?>)samples.get(null)).get(mc.player.getUUID());
            if(row==null)return null;
            var draw=row.getClass().getDeclaredField("proxy");
            draw.setAccessible(true);
            return (Entity)draw.get(row);
        } catch (ReflectiveOperationException failure) {
            LOG.error("OMNI_P3_NATIVE_PROXY unavailable",failure);
            return null;
        }
    }

    private static void tap(String name){key(name,Phase.TAP);}
    private static void key(String name,Phase phase){OmniInput.send(name,"",phase);}

    private static void server(Minecraft mc,Consumer<ServerPlayer> action) {
        var server=mc.getSingleplayerServer();
        if(server==null||mc.player==null)return;
        var id=mc.player.getUUID();
        server.execute(()->{
            var p=server.getPlayerList().getPlayer(id);
            if(p!=null)action.accept(p);
        });
    }
}
