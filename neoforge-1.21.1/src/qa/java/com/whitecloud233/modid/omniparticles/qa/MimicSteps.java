package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.mimic.MimicAppearance;
import com.whitecloud233.modid.omniparticles.mimic.client.MimicView;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.UUID;
import java.util.function.Consumer;

/** Dev source set only. Called by the isolated flat-world native driver. */
public final class MimicSteps {
    private static final Logger LOG = LoggerFactory.getLogger("OmniNativeQA");
    private static net.minecraft.client.CameraType originalCamera;
    private static BlockPos stand, door;
    private static UUID sheep;
    private static volatile boolean prepared, blocked, dimensioned, recalled, isolated, saved, aligned, chestPlaced;
    private static boolean doorClient, sheepClient, recalledClient, inventoryClient;
    private static volatile boolean firstSlice, smokerReady, rawMoved, fuelMoved, cooked, oldTokenRejected, ranged, relayOn, relayOff, relayContinuous;
    private static boolean journalIndex, journalBlocks, selectedDoor;
    private static String staleToken;
    private static UUID shooter, dummy;
    private static BlockPos lamp;

    private MimicSteps() {}

    public static void step(Minecraft mc, int tick) {
        switch (tick) {
            case 0 -> {
                originalCamera = mc.options.getCameraType();
                mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
                prepared = blocked = dimensioned = recalled = isolated = saved = aligned = chestPlaced = false;
                doorClient = sheepClient = recalledClient = inventoryClient = false;
                firstSlice = smokerReady = rawMoved = fuelMoved = cooked = oldTokenRejected = ranged = relayOn = relayOff = false;
                journalIndex = journalBlocks = selectedDoor = false;
                staleToken = "";
                relayContinuous = true;
                shooter = dummy = null;
                lamp = null;
                sheep = null;
                door = stand = null;
                tap("restore");
            }
            case 3 -> server(mc, MimicSteps::prepare);
            case 11 -> scan(Phase.PRESS);
            case 12 -> scan(Phase.RELEASE);
            case 21 -> {
                var tag = MimicView.sample(mc.player);
                doorClient = tag != null && ClientMorphs.current(mc.player).form().equals("block")
                    && MimicAppearance.block(tag, false).is(Blocks.OAK_DOOR)
                    && MimicAppearance.block(tag, true).is(Blocks.OAK_DOOR)
                    && MimicAppearance.block(tag, false).getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER
                    && MimicAppearance.block(tag, true).getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER;
                LOG.info("OMNI_P3_DOOR_CLIENT pass={} form={} tag={}",doorClient,ClientMorphs.current(mc.player),tag);
                server(mc, p -> {
                    dimensioned = MorphSessions.current(p).form().equals("block")
                        && Math.abs(p.getBbHeight() - 2F) < .001F && Math.abs(p.getBbWidth() - 1F) < .001F;
                    LOG.info("OMNI_P3_DOOR_SIZE pass={} width={} height={}",dimensioned,p.getBbWidth(),p.getBbHeight());
                });
            }
            case 24, 32 -> tap("posture");
            case 30 -> server(mc, p -> {
                aligned = prepared && p.position().distanceToSqr(Vec3.atBottomCenterOf(stand)) < .001;
                LOG.info("OMNI_P3_GRID pass={} pos={}",aligned,p.position());
            });
            case 35, 105, 131, 204 -> tap("restore");
            case 39 -> server(mc, MimicSteps::aimSheep);
            case 42, 74 -> scan(Phase.PRESS);
            case 61, 95 -> scan(Phase.RELEASE);
            case 65 -> server(mc, p -> {
                blocked = prepared && MorphSessions.current(p).nativeBody();
                LOG.info("OMNI_P3_COVER pass={} form={}",blocked,MorphSessions.current(p));
                removeDoor(p);
                aimSheep(p);
            });
            case 101 -> {
                sheepClient = sheep(mc);
                LOG.info("OMNI_P3_SHEEP_CLIENT pass={} form={} tag={}", sheepClient,ClientMorphs.current(mc.player),MimicView.sample(mc.player));
            }
            case 110 -> server(mc, MimicSteps::removeSheep);
            case 115 -> tap("mimic_catalog");
            case 126 -> {
                recalledClient = sheep(mc);
                server(mc, p -> {
                    recalled = MorphSessions.current(p).form().equals("entity")
                        && sheep != null && p.serverLevel().getEntity(sheep) == null;
                    LOG.info("OMNI_P3_RECALL pass={} form={}",recalled,MorphSessions.current(p));
                });
            }
            case 139 -> server(mc, MimicSteps::prepareChest);
            case 148 -> tap("mimic_scan");
            case 157, 187 -> tap("primary");
            case 165 -> server(mc, p -> {
                isolated = chestPlaced && p.containerMenu instanceof ChestMenu menu
                    && menu.getContainer().isEmpty() && sourceIntact(p);
                LOG.info("OMNI_P3_PRIVATE_EMPTY pass={} menu={}",isolated,p.containerMenu.getClass().getSimpleName());
            });
            case 170 -> {
                if (isolated && mc.player.containerMenu instanceof ChestMenu menu && mc.gameMode != null) {
                    for (int slot = 27; slot < menu.slots.size(); slot++) {
                        if (menu.getSlot(slot).getItem().is(Items.LIME_CONCRETE)) {
                            mc.gameMode.handleInventoryMouseClick(menu.containerId,slot,0,ClickType.QUICK_MOVE,mc.player);
                            inventoryClient = true;
                            break;
                        }
                    }
                }
            }
            case 180, 200 -> {
                if (mc.player.containerMenu instanceof ChestMenu) mc.player.closeContainer();
            }
            case 197 -> server(mc, p -> {
                saved = p.containerMenu instanceof ChestMenu menu && sourceIntact(p)
                    && menu.getContainer().countItem(Items.LIME_CONCRETE) == 1
                    && p.getInventory().countItem(Items.LIME_CONCRETE) == 0;
                LOG.info("OMNI_P3_PRIVATE_REOPEN pass={} menu={}",saved,p.containerMenu.getClass().getSimpleName());
            });
            case 215 -> server(mc, MimicSteps::cleanup);
            case 218 -> server(mc, MimicSteps::prepareSmoker);
            case 223, 418 -> tap("mimic_scan");
            case 231, 347, 401 -> tap("primary");
            case 240 -> rawMoved = push(mc,Items.CHICKEN);
            case 242 -> fuelMoved = push(mc,Items.COAL);
            case 249, 358 -> { if(mc.player.containerMenu != mc.player.inventoryMenu) mc.player.closeContainer(); }
            case 252, 361 -> mc.setScreen(new com.whitecloud233.modid.omniparticles.mimic.client.MimicJournalScreen());
            case 257 -> {
                var page=journal(mc);
                if(page!=null && page.index()==0 && page.total()==135 && page.learned()==1 && !page.rows().isEmpty())
                    staleToken=page.rows().get(0).token();
            }
            case 260 -> press(mc,"journal.omniparticles.next");
            case 266 -> {
                var page=journal(mc);
                journalIndex=page!=null && page.index()==1 && page.rows().size()==7 && !staleToken.isEmpty();
                press(mc,"journal.omniparticles.blocks");
            }
            case 272 -> {
                var page=journal(mc);
                journalBlocks=page!=null&&page.blocks()&&page.learned()==3&&page.rows().stream().anyMatch(row->
                    row.status()==com.whitecloud233.modid.omniparticles.mimic.MimicJournal.Status.LEARNED
                    && row.title().getString().toLowerCase(java.util.Locale.ROOT).contains("oak door"));
                OmniInput.send("mimic_journal_select",staleToken,Phase.TAP);
            }
            case 277 -> server(mc,p->{
                oldTokenRejected=MorphSessions.current(p).form().equals("block") && p.getMainHandItem().isEmpty();
                LOG.info("OMNI_P3_PAGING page={} blocks={} stale={}",journalIndex,journalBlocks,oldTokenRejected);
            });
            case 281 -> {if(mc.screen instanceof com.whitecloud233.modid.omniparticles.mimic.client.MimicJournalScreen) mc.screen.onClose();}
            case 354 -> server(mc,p->{
                var source=p.serverLevel().getBlockEntity(door);
                cooked=p.containerMenu instanceof net.minecraft.world.inventory.SmokerMenu
                    && p.containerMenu.getSlot(2).getItem().is(Items.COOKED_CHICKEN)
                    && p.containerMenu.getSlot(2).getItem().getCount()==1
                    && source instanceof net.minecraft.world.level.block.entity.SmokerBlockEntity smoker
                    && smoker.getItem(0).is(Items.GOLD_ORE) && smoker.getItem(1).isEmpty();
                LOG.info("OMNI_P3_SMOKER fixture={} raw={} fuel={} cooked={} menu={}",
                    smokerReady,rawMoved,fuelMoved,cooked,p.containerMenu.getClass().getSimpleName());
            });
            case 365 -> press(mc,"journal.omniparticles.blocks");
            case 369 -> buttonPrefix(mc,"Oak Door");
            case 373 -> {
                var sample=MimicView.sample(mc.player);
                selectedDoor=sample!=null&&MimicAppearance.block(sample,false).is(Blocks.OAK_DOOR)
                    && MimicAppearance.block(sample,true).is(Blocks.OAK_DOOR) && ClientMorphs.current(mc.player).form().equals("block");
                LOG.info("OMNI_P3_TOKEN_SELECT pass={}",selectedDoor);
                tap("restore");
            }
            case 375 -> server(mc,MimicSteps::prepareSkeleton);
            case 378 -> scan(Phase.PRESS);
            case 395 -> scan(Phase.RELEASE);
            case 398 -> server(mc,MimicSteps::replaceSkeleton);
            case 412 -> server(mc,p->{
                var target=dummy==null?null:p.serverLevel().getEntity(dummy);
                ranged=MorphSessions.current(p).form().equals("entity") && target instanceof net.minecraft.world.entity.LivingEntity living
                    && living.getHealth()<20 && living.getLastDamageSource()!=null
                    && living.getLastDamageSource().getDirectEntity() instanceof net.minecraft.world.entity.projectile.Arrow
                    && p.getInventory().countItem(Items.ARROW)==0;
                LOG.info("OMNI_P3_RANGED pass={} arrows={} hp={}",ranged,p.getInventory().countItem(Items.ARROW),
                    target instanceof net.minecraft.world.entity.LivingEntity living ? living.getHealth() : -1);
            });
            case 415,438 -> tap("restore");
            case 416 -> server(mc,MimicSteps::prepareRelay);
            case 420 -> tap("posture");
            case 432 -> server(mc,p->{
                relayOn=relayLit(p);
                LOG.info("OMNI_P3_RELAY_ON pass={} lamp={} cell={}",relayOn,
                   p.level().getBlockState(lamp),p.level().getBlockState(p.blockPosition()));
            });
            case 448 -> {
                mc.options.setCameraType(originalCamera);
                server(mc,MimicSteps::finalResult);
            }
            default -> {
                if(tick>=425&&tick<=437)server(mc,p->relayContinuous &= relayLit(p));
            }
        }
    }

    private static void prepare(ServerPlayer p) {
        var level = p.serverLevel();
        stand = p.blockPosition();
        door = stand.south(3);
        if (!level.getBlockState(door).isAir() || !level.getBlockState(door.above()).isAir()
                || !level.getBlockState(door.below()).isFaceSturdy(level,door.below(), Direction.UP)) {
            LOG.warn("OMNI_P3_FIXTURE_REJECTED stand={} floor={}",stand,level.getBlockState(door.below()));
            return;
        }
        Sheep actor = EntityType.SHEEP.create(level);
        if (actor == null) return;
        actor.setColor(DyeColor.BLUE);
        actor.setNoAi(true);
        actor.setSilent(true);
        actor.setPersistenceRequired();
        var anchor = Vec3.atBottomCenterOf(stand.south(5));
        actor.moveTo(anchor.x,anchor.y,anchor.z,180F,0F);
        if (!level.addFreshEntity(actor)) return;
        sheep = actor.getUUID();
        var state = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.OPEN,false)
            .setValue(DoorBlock.FACING,Direction.NORTH);
        level.setBlock(door,state.setValue(DoorBlock.HALF,DoubleBlockHalf.LOWER),2);
        level.setBlock(door.above(),state.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER),2);
        var start = Vec3.atBottomCenterOf(stand).add(.15,0,0);
        p.connection.teleport(start.x,start.y,start.z,0,0);
        prepared = true;
        LOG.info("OMNI_P3_FIXTURE player={} door={} sheep={}",start,door,anchor);
    }

    private static void aimSheep(ServerPlayer p) {
        if (!prepared) return;
        var start = Vec3.atBottomCenterOf(stand);
        p.connection.teleport(start.x,start.y,start.z,0,10F);
    }

    private static boolean sheep(Minecraft mc) {
        var tag = MimicView.sample(mc.player);
        return tag != null && ClientMorphs.current(mc.player).form().equals("entity")
            && MimicAppearance.type(tag) == EntityType.SHEEP && tag.getInt("Wool") == DyeColor.BLUE.getId();
    }

    private static void removeDoor(ServerPlayer p) {
        if (!prepared) return;
        for (BlockPos cell : new BlockPos[]{door.above(), door}) {
            if (p.level().getBlockState(cell).is(Blocks.OAK_DOOR))
                p.level().setBlock(cell,Blocks.AIR.defaultBlockState(),2);
        }
    }

    private static void removeSheep(ServerPlayer p) {
        if (sheep != null && p.serverLevel().getEntity(sheep) instanceof Sheep actor) actor.discard();
    }

    private static void prepareChest(ServerPlayer p) {
        if (!prepared || !p.level().getBlockState(door).isAir() || p.getInventory().countItem(Items.LIME_CONCRETE) > 0) return;
        p.level().setBlock(door,Blocks.CHEST.defaultBlockState(),2);
        chestPlaced = true;
        if (p.level().getBlockEntity(door) instanceof ChestBlockEntity chest)
            chest.setItem(0,new ItemStack(Items.RED_CONCRETE, 3));
        p.getInventory().add(new ItemStack(Items.LIME_CONCRETE));
        p.inventoryMenu.broadcastChanges();
        p.connection.teleport(p.getX(),p.getY(),p.getZ(),0,20F);
    }

    private static boolean sourceIntact(ServerPlayer p) {
        return door != null && p.level().getBlockEntity(door) instanceof ChestBlockEntity chest
            && chest.getItem(0).is(Items.RED_CONCRETE) && chest.getItem(0).getCount() == 3;
    }

    private static void cleanup(ServerPlayer p) {
        removeDoor(p);
        removeSheep(p);
        if (chestPlaced && p.level().getBlockEntity(door) instanceof ChestBlockEntity chest) {
            chest.clearContent();
            p.level().setBlock(door,Blocks.AIR.defaultBlockState(),2);
        }
        p.connection.teleport(p.getX(),p.getY(),p.getZ(),0,0);
        boolean ok = prepared && blocked && doorClient && dimensioned && aligned && sheepClient
            && recalled && recalledClient && isolated && inventoryClient && saved && MorphSessions.current(p).nativeBody();
        firstSlice=ok;
        LOG.info("OMNI_P3_BASE pass={} ready={} cover={} door={} size={} grid={} sheep={} recall={} clientRecall={} empty={} quickMove={} saved={} form={}",
            ok,prepared,blocked,doorClient,dimensioned,aligned,sheepClient,recalled,recalledClient,isolated,inventoryClient,saved,MorphSessions.current(p));
    }

    private static void prepareSmoker(ServerPlayer p) {
        if(!prepared || !p.level().getBlockState(door).isAir())return;
        p.serverLevel().setBlock(door,Blocks.SMOKER.defaultBlockState(),2);
        if(p.serverLevel().getBlockEntity(door) instanceof net.minecraft.world.level.block.entity.SmokerBlockEntity smoker) {
            smoker.setItem(0,new ItemStack(Items.GOLD_ORE));
            p.getInventory().selected=0;
            p.getInventory().setItem(0,new ItemStack(Items.CHICKEN));
            p.getInventory().setItem(1,new ItemStack(Items.COAL));
            smokerReady=true;
        }
        p.connection.teleport(p.getX(),p.getY(),p.getZ(),0,18);
    }

    private static boolean push(Minecraft mc,net.minecraft.world.item.Item item) {
        var menu=mc.player.containerMenu;
        if(!(menu instanceof net.minecraft.world.inventory.SmokerMenu))return false;
        for(int slot=3;slot<menu.slots.size();slot++) {
            if(!menu.getSlot(slot).getItem().is(item))continue;
            mc.gameMode.handleInventoryMouseClick(menu.containerId,slot,0,ClickType.QUICK_MOVE,mc.player);
            return true;
        }
        return false;
    }

    private static com.whitecloud233.modid.omniparticles.mimic.MimicJournal.Page journal(Minecraft mc){
        return mc.screen instanceof com.whitecloud233.modid.omniparticles.mimic.client.MimicJournalScreen view
            ?view.visiblePage():null;
    }

    private static void press(Minecraft mc,String key){buttonPrefix(mc,net.minecraft.network.chat.Component.translatable(key).getString());}

    private static void buttonPrefix(Minecraft mc,String label) {
        if(mc.screen==null)return;
        for(var child:mc.screen.children()) {
            if(child instanceof net.minecraft.client.gui.components.Button button && button.active
                    && button.getMessage().getString().startsWith(label)) {
                button.onPress();return;
            }
        }
    }

    private static void prepareSkeleton(ServerPlayer p) {
        var level=p.serverLevel();
        if(level.getBlockEntity(door) instanceof net.minecraft.world.level.block.entity.SmokerBlockEntity smoker)smoker.clearContent();
        level.setBlock(door,Blocks.AIR.defaultBlockState(),2);
        var skeleton=EntityType.SKELETON.create(level);
        if(skeleton==null)return;
        skeleton.setNoAi(true);
        skeleton.setSilent(true);
        skeleton.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));
        var at=Vec3.atBottomCenterOf(stand.south(4));
        skeleton.moveTo(at.x,at.y,at.z,180,0);
        if(level.addFreshEntity(skeleton))shooter=skeleton.getUUID();
        var from=Vec3.atBottomCenterOf(stand);
        p.connection.teleport(from.x,from.y,from.z,0,5);
    }

    private static void replaceSkeleton(ServerPlayer p) {
        var level=p.serverLevel();
        if(shooter!=null && level.getEntity(shooter)!=null)level.getEntity(shooter).discard();
        var zombie=EntityType.ZOMBIE.create(level);
        if(zombie==null)return;
        zombie.setNoAi(true);zombie.setSilent(true);
        zombie.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));
        var at=Vec3.atBottomCenterOf(stand.south(4));
        zombie.moveTo(at.x,at.y,at.z,180,0);
        if(level.addFreshEntity(zombie))dummy=zombie.getUUID();
        p.getInventory().selected=0;
        p.getInventory().setItem(0,new ItemStack(Items.BOW));
        p.getInventory().setItem(1,new ItemStack(Items.ARROW));
        p.connection.teleport(p.getX(),p.getY(),p.getZ(),0,6);
    }

    private static void prepareRelay(ServerPlayer p) {
        if(dummy!=null&&p.serverLevel().getEntity(dummy)!=null)p.serverLevel().getEntity(dummy).discard();
        var level=p.serverLevel();
        lamp=stand.east();
        level.setBlock(lamp,Blocks.REDSTONE_LAMP.defaultBlockState(),3);
        level.setBlock(door,Blocks.REDSTONE_BLOCK.defaultBlockState(),2);
        p.getInventory().setItem(0,ItemStack.EMPTY);
        p.getInventory().setItem(1,ItemStack.EMPTY);
        var from=Vec3.atBottomCenterOf(stand);
        p.connection.teleport(from.x,from.y,from.z,0,18);
    }

    private static boolean relayLit(ServerPlayer p){
        return lamp!=null&&p.level().getBlockState(lamp).is(Blocks.REDSTONE_LAMP)
            &&p.level().getBlockState(lamp).getValue(net.minecraft.world.level.block.RedstoneLampBlock.LIT);
    }

    private static void finalResult(ServerPlayer p){
        relayOff=!relayLit(p)&&p.level().getBlockState(stand).isAir();
        p.level().setBlock(door,Blocks.AIR.defaultBlockState(),2);
        if(lamp!=null)p.level().setBlock(lamp,Blocks.AIR.defaultBlockState(),2);
        p.connection.teleport(p.getX(),p.getY(),p.getZ(),0,0);
        boolean passed=firstSlice&&smokerReady&&rawMoved&&fuelMoved&&cooked&&journalIndex&&journalBlocks&&oldTokenRejected
            &&selectedDoor&&ranged&&relayOn&&relayContinuous&&relayOff&&MorphSessions.current(p).nativeBody();
        LOG.info("OMNI_P3_RESULT pass={} base={} journal={} blocks={} stale={} select={} cooking={} ranged={} relayOn={} sustained={} relayOff={}",
            passed,firstSlice,journalIndex,journalBlocks,oldTokenRejected,selectedDoor,cooked,ranged,relayOn,relayContinuous,relayOff);
    }

    private static void tap(String key) { OmniInput.send(key,"",Phase.TAP); }
    private static void scan(Phase phase) { OmniInput.send("mimic_scan","",phase); }
    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        if (server == null || mc.player == null) return;
        var id = mc.player.getUUID();
        server.execute(() -> {
            var player = server.getPlayerList().getPlayer(id);
            if (player != null) action.accept(player);
        });
    }
}
