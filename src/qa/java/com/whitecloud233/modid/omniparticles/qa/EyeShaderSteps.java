package com.whitecloud233.modid.omniparticles.qa;

import com.mojang.logging.LogUtils;
import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.render.EyeRimRenderer;
import com.whitecloud233.modid.omniparticles.client.render.FirstPersonGrains;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import com.whitecloud233.modid.omniparticles.visual.SoulAdaptation;
import com.whitecloud233.modid.omniparticles.elements.ElementSurplus;
import net.minecraft.world.level.GameType;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Isolated real Forge client, with normal C2S form inputs and a real soul-sand footing. */
public final class EyeShaderSteps {
    private static int passed,failed;
    private static CameraType camera;
    private static long quietDraws,soulCues;
    private static BlockPos soul;
    private static BlockState floor;
    private static ItemStack boots;
    private static ItemStack held = ItemStack.EMPTY;
    private static int heldSlot;
    private static volatile boolean isSoul, immune;
    private EyeShaderSteps() {}

    public static void step(Minecraft mc,int tick) {
        var p=mc.player;
        switch(tick) {
            case 0 -> {
                passed=failed=0;
                soul=null;
                isSoul=immune=false;
                camera=mc.options.getCameraType();
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                EyeRimRenderer.qaRim(false); // in memory only; never changes Forge's config
                quietDraws=EyeRimRenderer.sample().draws();
                // Vanilla does not fire RenderArmEvent for an ordinary held bucket.
                // Preserve the previous scenario's item and test the actual empty-hand pass.
                server(mc, player -> {
                    heldSlot = player.getInventory().selected;
                    held = player.getInventory().removeItemNoUpdate(heldSlot);
                    player.inventoryMenu.broadcastChanges();
                    LogUtils.getLogger().info("OMNI_EYE_FIXTURE savedMain={} slot={}",held,heldSlot);
                });
                tap("restore");
            }
            case 4 -> tap("become_human");
            case 13 -> {
                check("program_linked",EyeRimRenderer.linked());
                check("rim_disabled_no_draw",EyeRimRenderer.sample().draws()==quietDraws&&ClientMorphs.current(p).form().equals("human"));
                LogUtils.getLogger().info("OMNI_EYE_ARM mainEmpty={} drawn={}",p.getMainHandItem().isEmpty(),FirstPersonGrains.drewRecently(p));
                check("ordinary_arm_still_renders",p.getMainHandItem().isEmpty() && FirstPersonGrains.drewRecently(p));
            }
            case 18 -> EyeRimRenderer.qaRim(true);
            case 30,44,62,91,132 -> EyeRimRenderer.probe(tick);
            case 33 -> {
                var frame=EyeRimRenderer.sample();
                check("authored_mesh_steady",frame.rim()&&frame.vertices()==41472&&frame.phase()>.999f);
            }
            case 40 -> tap("become_swarm");
            case 45 -> {
                var frame=EyeRimRenderer.sample();
                check("transition_sweep",frame.phase()>.01&&frame.phase()<.98&&ClientMorphs.current(p).form().equals("swarm"));
            }
            case 60 -> {
                p.setXRot(-24);
                p.setYRot(p.getYRot()+96);
            }
            case 63 -> check("real_view_turn_force_word",EyeRimRenderer.sample().cameraWord()!=0);
            case 68 -> tap("become_human");
            case 77 -> EyeRimRenderer.qaRim(false);
            case 82 -> server(mc, EyeShaderSteps::putSoul);
            case 90 -> server(mc, player -> isSoul=SoulAdaptation.active(player));
            case 94 -> {
                var frame=EyeRimRenderer.sample();
                check("real_soul_contact_owned_view_flash",isSoul&&frame.autoCode()==34&&!frame.rim());
            }
            case 99 -> {
                soulCues=EyeRimRenderer.receivedCount();
                server(mc, EyeShaderSteps::moveAway);
            }
            case 104 -> server(mc, player -> {
                var boot=new ItemStack(Items.LEATHER_BOOTS);
                boot.enchant(player.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                        .getHolderOrThrow(Enchantments.SOUL_SPEED),1);
                player.setItemSlot(EquipmentSlot.FEET,boot);
                if(soul!=null) moveTo(player,soul.above());
            });
            case 113 -> server(mc, player -> immune=!SoulAdaptation.active(player) && soul!=null && player.position()
                    .distanceToSqr(Vec3.atBottomCenterOf(soul.above()))<.32);
            case 116 -> {
                check("soul_speed_prevents_second_adaptation",immune&&EyeRimRenderer.receivedCount()==soulCues);
                server(mc,EyeShaderSteps::removeSoul);
            }
            case 118 -> {
                EyeRimRenderer.qaRim(true);
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                quietDraws=EyeRimRenderer.sample().draws();
            }
            case 126 -> check("third_person_no_draw",EyeRimRenderer.sample().draws()==quietDraws);
            case 127 -> {
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                server(mc, player -> {
                    GameType before=player.gameMode.getGameModeForPlayer();
                    player.setGameMode(GameType.CREATIVE);
                    ElementSurplus.creditAmbient(player,Math.max(0,2472-ElementSurplus.balance(player)));
                    player.setGameMode(before);
                });
            }
            case 134 -> check("grown_star_rim",EyeRimRenderer.sample().swell());
            case 135 -> tap("restore");
            case 139 -> quietDraws=EyeRimRenderer.sample().draws();
            case 141 -> check("exit_restores_native_view",ClientMorphs.current(p).nativeBody()
                    &&EyeRimRenderer.sample().draws()==quietDraws);
            case 145 -> {
                server(mc, player -> {
                    if (!held.isEmpty()) {
                        if (player.getInventory().getItem(heldSlot).isEmpty()) player.getInventory().setItem(heldSlot, held);
                        else player.getInventory().placeItemBackInInventory(held);
                        player.inventoryMenu.broadcastChanges();
                        held = ItemStack.EMPTY;
                    }
                });
                EyeRimRenderer.qaRim(null);
                mc.options.setCameraType(camera);
                LogUtils.getLogger().info("OMNI_EYE_RESULT passed={} failed={}",passed,failed);
            }
            default -> {}
        }
    }

    private static void check(String name,boolean ok) {
        if(ok) passed++; else failed++;
        LogUtils.getLogger().info("OMNI_EYE_CHECK name={} pass={}",name,ok);
    }

    private static void putSoul(ServerPlayer p) {
        var foot=p.blockPosition().east(4).south(2);
        var level=p.level();
        int y=level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,foot.getX(),foot.getZ());
        soul=new BlockPos(foot.getX(),y-1,foot.getZ());
        if(!level.hasChunkAt(soul)) {soul=null;return;}
        floor=level.getBlockState(soul);
        boots=p.getItemBySlot(EquipmentSlot.FEET).copy();
        p.setItemSlot(EquipmentSlot.FEET,ItemStack.EMPTY);
        level.setBlockAndUpdate(soul,Blocks.SOUL_SAND.defaultBlockState());
        moveTo(p,soul.above());
    }

    private static void moveTo(ServerPlayer p,BlockPos block) {
        p.setDeltaMovement(Vec3.ZERO);
        p.connection.teleport(block.getX()+.5,block.getY(),block.getZ()+.5,0,0);
    }

    private static void moveAway(ServerPlayer p) {if(soul!=null) moveTo(p,soul.above().north(2));}
    private static void removeSoul(ServerPlayer p) {
        if(soul==null) return;
        moveAway(p);
        p.level().setBlockAndUpdate(soul,floor);
        p.setItemSlot(EquipmentSlot.FEET,boots);
    }

    private static void tap(String key) { OmniInput.send(key,"",Phase.TAP); }

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var server=mc.getSingleplayerServer();
        if(server==null||mc.player==null)return;
        var uuid=mc.player.getUUID();
        server.execute(()->{
            var p=server.getPlayerList().getPlayer(uuid);
            if(p!=null)action.accept(p);
        });
    }
}
