package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.forms.MovementIntent;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import com.whitecloud233.modid.omniparticles.elements.ElementSurplus;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import com.whitecloud233.modid.omniparticles.forms.ParticleBoat;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Real Forge client/server packet tests in the driver-created isolated dev world only. */
public final class FormSteps {
    private static final Logger LOG = LoggerFactory.getLogger("OmniNativeQA");
    private static final Map<BlockPos, BlockState> POOL = new LinkedHashMap<>();
    private static CameraType view;
    private static int checks, failed;
    private static Vec3 rollFrom;
    private static BlockPos gate,crop,roof;
    private static Vec3 proofStart;
    private static float shellHealth;
    private static boolean pressureMining;
    private static double liftFrom;

    private FormSteps() {}

    public static void step(Minecraft mc, int tick) {
        switch (tick) {
            case 0 -> {
                view = mc.options.getCameraType();
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                server(mc, p -> {
                    checks = failed = 0;
                    rollFrom = null;
                    liftFrom = 0;
                    POOL.clear();
                });
            }
            case 2 -> tap("become_human");
            case 9 -> body(mc, "human", "", 1, .60f, 1.80f, 1.62f);
            case 10 -> tap("become_cube");
            case 17 -> body(mc, "cube", "", 1, .85f, .85f, .78f);
            case 18 -> server(mc, p -> rollFrom = p.position());
            case 19 -> OmniInput.send("primary", "", Phase.PRESS);
            case 34 -> OmniInput.send("primary", "", Phase.RELEASE);
            case 42 -> {
                boolean laden=ClientMorphs.current(mc.player).style().equals("laden");
                body(mc,"ball",laden?"laden":"rolling",1,laden?.90f:.78f,laden?.90f:.78f,laden?.68f:.63f);
                server(mc, p -> record(p, "charged_roll_moves",
                        rollFrom != null && p.position().subtract(rollFrom).horizontalDistanceSqr() > .25));
            }
            case 43 -> tap("become_swarm");
            case 51 -> {
                body(mc, "swarm", "", 1, .50f, .50f, .53f);
                server(mc, p -> liftFrom = p.getY());
            }
            case 52, 57 -> OmniInput.send("motion", Integer.toString(MovementIntent.JUMP), Phase.TAP);
            case 61 -> server(mc, p -> record(p, "swarm_ascent", p.getY() - liftFrom > .35));
            case 62 -> OmniInput.send("motion", "0", Phase.TAP);
            case 63 -> tap("toggle_puddle");
            case 72 -> body(mc, "puddle", "", 1, .66f, .30f, .23f);
            case 74 -> select("ribbon");
            case 83 -> body(mc, "ribbon", "", 1, .25f, .25f, .21f);
            case 84 -> select("paper");
            case 93 -> body(mc, "paper", "", 1, .28f, 1.55f, 1.32f);
            case 94 -> tap("secondary");
            case 101 -> body(mc, "paper", "edge", 1, .12f, 1.55f, 1.32f);
            case 102 -> select("sand");
            case 111 -> body(mc, "sand", "*", 1, .62f, .44f, .32f);
            case 112 -> select("shell");
            case 119 -> body(mc, "shell", "core", 1, .38f, .82f, .68f);
            case 120 -> tap("cycle_size");
            case 128 -> body(mc, "shell", "core", .35f, .38f * .35f, .82f * .35f, .68f * .35f);
            case 129 -> tap("cycle_size");
            case 137 -> body(mc, "shell", "core", 2, .76f, 1.64f, 1.36f);
            case 138 -> tap("restore");
            case 146 -> {
                body(mc, "native", "", 1, .60f, 1.80f, 1.62f);
                server(mc, FormSteps::preparePool);
            }
            case 155 -> tap("toggle_boat");
            case 165 -> {
                var player = mc.player;
                boolean client = ClientMorphs.current(player).form().equals("boat") && player.getVehicle() instanceof ParticleBoat;
                server(mc, p -> record(p, "boat_seat",
                        client && MorphSessions.current(p).form().equals("boat") && p.getVehicle() instanceof ParticleBoat));
            }
            case 167 -> tap("restore");
            case 177 -> {
                body(mc, "native", "", 1, .60f, 1.80f, 1.62f);
                server(mc, p -> {
                    record(p, "boat_restore_and_release", !p.isPassenger()
                            && p.serverLevel().getEntitiesOfClass(ParticleBoat.class, p.getBoundingBox().inflate(12)).isEmpty());
                    POOL.forEach((pos, state) -> p.serverLevel().setBlockAndUpdate(pos, state));
                    POOL.clear();
                    LOG.info("OMNI_P2_BASELINE checks={} failed={}", checks, failed);
                });
            }
            case 181 -> tap("become_human");
            case 185 -> server(mc,p->{gate=p.blockPosition().south(9).east(2);prepareGate(p,false);});
            case 192,197,202 -> walk();
            case 208 -> server(mc,p->record(p,"squeeze_held_in_front",Forms.transiting(p)
                    && "squeeze".equals(MorphSessions.current(p).style())&&p.position().distanceToSqr(proofStart)<.15*.15));
            case 211,255,291 -> motion(0);
            case 229 -> {
                var state=ClientMorphs.current(mc.player);
                boolean arrived=state.form().equals("human")&&state.style().isEmpty();
                server(mc,p->record(p,"squeeze_exit_after_24t",arrived&&!Forms.transiting(p)&&p.getZ()>gate.getZ()+.80));
            }
            case 231 -> server(mc,p->prepareGate(p,true));
            case 236,242,248 -> walk();
            case 260 -> server(mc,p->record(p,"solid_wall_refused",!Forms.transiting(p)
                    && p.position().distanceToSqr(proofStart)<.15*.15));
            case 264 -> server(mc,p->prepareGate(p,false));
            case 270,275,280 -> walk();
            case 283 -> server(mc,p->{
                record(p,"squeeze_before_backfill",Forms.transiting(p));
                put(p,gate.south(),Blocks.STONE.defaultBlockState());
                put(p,gate.south().above(),Blocks.STONE.defaultBlockState());
            });
            case 307 -> server(mc,p->{
                record(p,"squeeze_exit_changed_reforms_at_start",!Forms.transiting(p)
                        && MorphSessions.current(p).style().isEmpty() && p.position().distanceToSqr(proofStart)<.15*.15);
                cleanup(p);
            });
            case 310 -> tap("become_swarm");
            case 316 -> server(mc,FormSteps::prepareCrop);
            case 325 -> tap("secondary");
            case 335 -> server(mc,p->{
                boolean harvested=crop!=null&&p.level().getBlockState(crop).isAir()
                        && (p.getInventory().countItem(Items.WHEAT)>0
                        || !p.level().getEntitiesOfClass(ItemEntity.class,p.getBoundingBox().inflate(9),
                                stack->stack.getItem().is(Items.WHEAT)).isEmpty());
                record(p,"worker_crop_outline_harvest",harvested);
                cleanup(p);
            });
            case 337 -> tap("toggle_puddle");
            case 343 -> server(mc,FormSteps::prepareWaterTrack);
            case 352 -> tap("posture");
            case 367 -> {
                boolean painted=ClientMorphs.current(mc.player).style().equals("spread");
                server(mc,p->record(p,"puddle_connected_spread",painted&&MorphSessions.current(p).style().equals("spread")));
            }
            case 370 -> tap("primary");
            case 392 -> server(mc,p->{
                record(p,"puddle_surf_downstep",MorphSessions.current(p).form().equals("puddle")
                        && MorphSessions.current(p).style().isEmpty()&&p.getZ()>proofStart.z+2
                        && p.getY()<=proofStart.y-.9);
                cleanup(p);
                relocateForGrowth(p);
            });
            case 395 -> tap("become_human");
            case 401 -> server(mc,FormSteps::seedGrowth);
            case 412 -> body(mc,"human","",1,1.50f,4.50f,4.05f);
            case 415 -> server(mc,FormSteps::roof);
            case 427 -> {
                boolean compressed=Forms.growthCompressed(mc.player)&&near(Forms.actualGrowth(mc.player),1);
                server(mc,p->record(p,"growth_pressure_safe",compressed&&Forms.growthCompressed(p)&&near(p.getBbHeight(),1.80f)));
            }
            case 434 -> server(mc,FormSteps::cleanup);
            case 453 -> server(mc,p->record(p,"growth_dwell_not_early",MorphSessions.current(p).form().equals("human")
                    && Forms.growthCompressed(p) && near(Forms.actualGrowth(p),1)));
            case 488 -> {
                body(mc,"human","",1,1.50f,4.50f,4.05f);
                server(mc,p->record(p,"growth_reexpands_after_clearance",MorphSessions.current(p).form().equals("human")
                        && !Forms.growthCompressed(p)&&near(Forms.actualGrowth(p),2.5f)));
            }
            case 491 -> tap("cycle_size");
            case 503 -> body(mc,"human","",.35f,.21f,.63f,.567f);
            case 505 -> tap("restore");
            case 515 -> {
                body(mc,"native","",1,.60f,1.80f,1.62f);
                server(mc,p->record(p,"growth_x_clears_actual",near(Forms.actualGrowth(p),1)
                        && ElementSurplus.balance(p)==0));
            }
            case 517 -> select("paper");
            case 521 -> server(mc,FormSteps::preparePaper);
            case 530 -> tap("primary");
            case 540 -> body(mc,"paper","wall",1,.28f,1.55f,1.32f);
            case 541 -> tap("restore");
            case 546 -> server(mc,p->{cleanup(p);put(p,p.blockPosition().below(),Blocks.STONE.defaultBlockState());});
            case 547 -> select("shell");
            case 552 -> tap("primary");
            case 558 -> {
                body(mc,"shell","stone",1,.60f,1.30f,1.05f);
                server(mc,p->{
                    shellHealth=p.getHealth();
                    p.hurt(p.damageSources().generic(),8);
                    record(p,"shell_shields_confirmed_hit",Math.abs(p.getHealth()-shellHealth)<.005);
                });
            }
            case 565 -> tap("secondary");
            case 573 -> body(mc,"shell","core",1,.38f,.82f,.68f);
            case 574 -> tap("restore");
            case 580 -> {
                mc.options.setCameraType(view);
                server(mc,p->{cleanup(p);LOG.info("OMNI_P2_SUMMARY checks={} failed={}",checks,failed);});
            }
            default -> {}
        }
    }

    private static void motion(int bits) { OmniInput.send("motion", Integer.toString(bits), Phase.TAP); }
    private static void walk() { motion(MovementIntent.FORWARD); }

    private static void put(ServerPlayer p,BlockPos at,BlockState state) {
        if(!p.level().hasChunkAt(at))return;
        POOL.putIfAbsent(at.immutable(),p.level().getBlockState(at));
        p.level().setBlockAndUpdate(at,state);
    }

    private static void cleanup(ServerPlayer p) {
        POOL.forEach((at,state)->p.level().setBlockAndUpdate(at,state));
        POOL.clear();
    }

    private static void position(ServerPlayer p,Vec3 foot,float pitch) {
        p.setDeltaMovement(Vec3.ZERO);
        p.connection.teleport(foot.x,foot.y,foot.z,0,pitch);
        p.setPose(Pose.STANDING);
    }

    private static void prepareGate(ServerPlayer p,boolean solid) {
        put(p,gate,solid?Blocks.STONE.defaultBlockState():Blocks.IRON_BARS.defaultBlockState());
        put(p,gate.above(),solid?Blocks.STONE.defaultBlockState():Blocks.AIR.defaultBlockState());
        proofStart=new Vec3(gate.getX()+.5,gate.getY(),gate.getZ()+(solid?0:.4375)-.315);
        position(p,proofStart,0);
    }

    private static void prepareCrop(ServerPlayer p) {
        BlockPos soil=p.blockPosition().south(3).east(2);
        crop=soil.above();
        put(p,soil,Blocks.FARMLAND.defaultBlockState());
        put(p,crop,((CropBlock)Blocks.WHEAT).getStateForAge(7));
        var at=Vec3.atBottomCenterOf(soil.north(3));
        // Use loaded ground level; the wheat is about a block higher, so aim slightly up.
        position(p,at,-13);
    }

    private static void prepareWaterTrack(ServerPlayer p) {
        BlockPos start=p.blockPosition().east(4).south(2);
        for(int z=-1;z<=7;z++){
            BlockPos q=start.south(z);
            for(int x:new int[]{-1,1}){
                put(p,q.offset(x,-1,0),Blocks.STONE.defaultBlockState());
                put(p,q.offset(x,0,0),Blocks.STONE.defaultBlockState());
            }
            if(z<0||z==7){
                put(p,q,Blocks.STONE.defaultBlockState());
                put(p,q.below(),Blocks.STONE.defaultBlockState());
            }else if(z<2){
                put(p,q,Blocks.AIR.defaultBlockState());
                put(p,q.below(),Blocks.STONE.defaultBlockState());
            }else{
                put(p,q,Blocks.AIR.defaultBlockState());
                put(p,q.below(),Blocks.AIR.defaultBlockState());
                put(p,q.below(2),Blocks.STONE.defaultBlockState());
            }
        }
        proofStart=Vec3.atBottomCenterOf(start);
        position(p,proofStart,0);
    }

    private static void relocateForGrowth(ServerPlayer p) {
        BlockPos feet=p.blockPosition().east(5).south(4);
        // Move out of the restored trench before the real human-form packet.
        var y=p.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,feet.getX(),feet.getZ());
        feet=new BlockPos(feet.getX(),y,feet.getZ());
        position(p,Vec3.atBottomCenterOf(feet),0);
        roof=feet.above(2);
    }

    private static void seedGrowth(ServerPlayer p) {
        if (!MorphSessions.current(p).form().equals("human")) {
            record(p,"growth_fixture_seed",false);
            return;
        }
        GameType prior=p.gameMode.getGameModeForPlayer();
        p.setGameMode(GameType.CREATIVE);
        ElementSurplus.creditAmbient(p,Math.max(0,2472-ElementSurplus.balance(p)));
        p.setGameMode(prior);
        record(p,"growth_fixture_seed",ElementSurplus.stage(p)==3);
    }

    private static void roof(ServerPlayer p) {
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)put(p,roof.offset(x,0,z),Blocks.STONE.defaultBlockState());
    }

    private static void preparePaper(ServerPlayer p) {
        BlockPos at=p.blockPosition().east(4).north(4);
        BlockPos wall=at.south();
        put(p,wall,Blocks.STONE.defaultBlockState());
        put(p,wall.above(),Blocks.STONE.defaultBlockState());
        position(p,new Vec3(at.getX()+.5,at.getY(),at.getZ()+.75),0);
    }

    private static void body(Minecraft mc, String id, String style, float scale, float width, float height, float eye) {
        LocalPlayer local = mc.player;
        var client = ClientMorphs.current(local);
        boolean clientMatch = stateMatch(client.form(), client.style(), client.scale(), id, style, scale)
                && near(local.getBbWidth(), width) && near(local.getBbHeight(), height) && near(local.getEyeHeight(), eye);
        LOG.info("OMNI_P2_CLIENT form={} style={} expectedScale={} pass={} size={}x{} eye={}",
                id, style, scale, clientMatch, local.getBbWidth(), local.getBbHeight(), local.getEyeHeight());
        server(mc, p -> {
            var actual = MorphSessions.current(p);
            boolean accepted = clientMatch && stateMatch(actual.form(), actual.style(), actual.scale(), id, style, scale)
                    && near(p.getBbWidth(), width) && near(p.getBbHeight(), height) && near(p.getEyeHeight(), eye);
            record(p, id + "_" + scale, accepted);
        });
    }

    private static boolean near(float a, float b) { return Math.abs(a - b) <= .005; }

    private static boolean stateMatch(String actual, String status, float size, String id, String style, float scale) {
        return actual.equals(id) && (style.equals("*") || status.equals(style)) && near(size, scale);
    }

    private static void preparePool(ServerPlayer p) {
        BlockPos floor = p.blockPosition();
        var world = p.serverLevel();
        // A three-wide, short lane, with floor and sides; not a fixture in any user save.
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                BlockPos water = floor.offset(dx, 0, dz);
                if (!world.hasChunkAt(water)) continue;
                BlockPos base = water.below();
                POOL.put(water, world.getBlockState(water));
                POOL.put(base, world.getBlockState(base));
                world.setBlockAndUpdate(base, Blocks.STONE.defaultBlockState());
                world.setBlockAndUpdate(water, Math.abs(dx) < 2 && Math.abs(dz) < 2
                        ? Blocks.WATER.defaultBlockState() : Blocks.STONE.defaultBlockState());
            }
        }
        var start = Vec3.atBottomCenterOf(floor).add(0, .55, 0);
        p.setDeltaMovement(Vec3.ZERO);
        p.connection.teleport(start.x, start.y, start.z, 0, 0);
        p.setPose(Pose.STANDING);
    }

    private static void record(ServerPlayer p, String name, boolean pass) {
        checks++;
        if (!pass) failed++;
        LOG.info("OMNI_P2_CHECK name={} pass={} form={} size={}x{} eye={} at={}",
                name, pass, MorphSessions.current(p), p.getBbWidth(), p.getBbHeight(), p.getEyeHeight(), p.position());
    }

    private static void select(String form) { OmniInput.send("select_base_form", form, Phase.TAP); }
    private static void tap(String intent) { OmniInput.send(intent, "", Phase.TAP); }

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        if (server == null || mc.player == null) return;
        var uuid = mc.player.getUUID();
        server.execute(() -> {
            var p = server.getPlayerList().getPlayer(uuid);
            if (p != null) action.accept(p);
        });
    }
}
