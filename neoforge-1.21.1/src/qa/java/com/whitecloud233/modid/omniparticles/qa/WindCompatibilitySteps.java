package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.combat.MorphResources;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.mimic.MimicAppearance;
import com.whitecloud233.modid.omniparticles.mimic.MimicDefinitions;
import com.whitecloud233.modid.omniparticles.mimic.client.MimicView;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Isolated only: spawn a live visible source, then use the actual intent, projectile and crafting menu paths. */
public final class WindCompatibilitySteps {
    private static final Logger LOG=LoggerFactory.getLogger("OmniNativeQA");
    private static CameraType camera;
    private static BlockPos base, lever;
    private static UUID mob, arrow, dummy;
    private static Item charge;
    private static int initialMass;
    private static volatile boolean registry, naturalTable, loot, reflected, direct, launched, flipped, crafted, lifted, thrown;
    private static boolean breeze, gale, wind;
    private WindCompatibilitySteps() {}

    public static void step(Minecraft mc, int tick) {
        switch (tick) {
            case 0 -> {
                camera=mc.options.getCameraType();
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                registry=naturalTable=loot=reflected=direct=launched=flipped=crafted=lifted=thrown=false;
                breeze=gale=wind=false;
                tap("restore");
            }
            case 3 -> server(mc,WindCompatibilitySteps::prepare);
            case 9,140 -> OmniInput.send("mimic_scan","",Phase.PRESS);
            case 30,159 -> OmniInput.send("mimic_scan","",Phase.RELEASE);
            case 35 -> {
                breeze=visible(mc,"breeze");
                server(mc,WindCompatibilitySteps::probeDefense);
            }
            case 44 -> server(mc,WindCompatibilitySteps::target);
            case 49,96,168 -> tap("primary");
            case 58 -> server(mc,p->{
                var t=dummy==null?null:p.serverLevel().getEntity(dummy);
                direct=t instanceof LivingEntity body && Math.abs(body.getHealth()-9)<.01
                    && body.getLastDamageSource()!=null && body.getLastDamageSource().getDirectEntity()!=null
                    && BuiltInRegistries.ENTITY_TYPE.getKey(body.getLastDamageSource().getDirectEntity().getType())
                        .equals(id("breeze_wind_charge_projectile"));
                LOG.info("OMNI_WIND_SHOT direct={} reflected={} loot={} hp={}",direct,reflected,loot,
                    t instanceof LivingEntity body?body.getHealth():-1);
                if(t!=null)t.discard();
            });
            case 61 -> tap("secondary");
            case 67 -> server(mc,p->launched=p.getY()>base.getY()+1);
            case 78 -> server(mc,WindCompatibilitySteps::aim);
            case 83 -> tap("mimic_catalog");
            case 91 -> { gale=visible(mc,"breeze_wind_charge_projectile"); server(mc,WindCompatibilitySteps::aim); }
            case 106 -> server(mc,p->{
                flipped=powered(p) && p.getZ()>base.getZ()+1 && p.getZ()<lever.getZ();
                LOG.info("OMNI_WIND_GALE active={} hop={} lever={} pos={}",gale,launched,flipped,p.position());
            });
            case 109,186 -> tap("restore");
            case 114 -> server(mc,p->{
                aim(p);
                p.getInventory().setItem(0,new ItemStack(Items.FEATHER));
                p.getInventory().setItem(1,new ItemStack(Items.GUNPOWDER));
                p.getInventory().setItem(2,new ItemStack(Items.COPPER_INGOT));
                p.inventoryMenu.broadcastChanges();
            });
            case 120 -> { for(int i=0;i<3;i++){click(mc,36+i);click(mc,1+i);} }
            case 127 -> {click(mc,0);click(mc,36);}
            case 134 -> server(mc,p->{
                crafted=p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL && p.getMainHandItem().is(charge)
                    && p.getMainHandItem().getCount()==2 && p.inventoryMenu.getCraftSlots().isEmpty();
                clearLever(p);
                center(p,0);
                LOG.info("OMNI_WIND_CRAFT pass={} hand={} grid={}",crafted,p.getMainHandItem(),
                    p.inventoryMenu.getCraftSlots().isEmpty());
            });
            case 164 -> { wind=visible(mc,"wind_charge_projectile"); server(mc,WindCompatibilitySteps::aim); }
            case 172,175,178,181 -> server(mc,p->{
                if(powered(p)&&p.getY()>base.getY()+.25&&p.getZ()>base.getZ()+1)lifted=true;
            });
            case 190 -> server(mc,p->{clearLever(p);center(p,-12);});
            case 197 -> {if(mc.gameMode!=null)mc.gameMode.useItem(mc.player,InteractionHand.MAIN_HAND);}
            case 201 -> server(mc,p->{
                thrown=p.getMainHandItem().is(charge)&&p.getMainHandItem().getCount()==1
                    && !p.serverLevel().getEntities(p,p.getBoundingBox().inflate(14),e->
                    id("wind_charge_projectile").equals(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()))).isEmpty();
            });
            case 214 -> {mc.options.setCameraType(camera);server(mc,WindCompatibilitySteps::finish);}
            default -> {}
        }
    }

    private static ResourceLocation id(String key) {return ResourceLocation.fromNamespaceAndPath("omniparticles",key);}

    private static void prepare(ServerPlayer p) {
        var level=p.serverLevel();
        base=p.blockPosition(); lever=base.south(4);
        mob=arrow=dummy=null;
        charge=BuiltInRegistries.ITEM.get(id("wind_charge"));
        initialMass=MorphResources.mass(p);
        registry=charge!=Items.AIR && level.getRecipeManager().byKey(id("wind_charge")).isPresent();
        for(String key:new String[]{"breeze","wind_charge_projectile","breeze_wind_charge_projectile"}) {
            var spec=MimicDefinitions.species(key);
            registry &= spec!=null && spec.present() && id(key).equals(spec.type());
        }
        var biome=level.registryAccess().registryOrThrow(Registries.BIOME).getOrThrow(Biomes.WINDSWEPT_HILLS);
        naturalTable=biome.getMobSettings().getMobs(MobCategory.MONSTER).unwrap().stream()
            .anyMatch(s->id("breeze").equals(BuiltInRegistries.ENTITY_TYPE.getKey(s.type)));
        LOG.info("OMNI_WIND_REGISTRY ok={} spawnTable={} mass={} anchor={}",registry,naturalTable,initialMass,base);
        if (!registry) return;
        p.getInventory().selected=0;
        p.getInventory().setItem(0,ItemStack.EMPTY);
        center(p,4);
        if(BuiltInRegistries.ENTITY_TYPE.get(id("breeze")).create(level) instanceof Mob b) {
            b.setNoAi(true);
            b.setSilent(true);
            b.setPersistenceRequired();
            var at=Vec3.atBottomCenterOf(lever);
            b.moveTo(at.x,at.y,at.z,180,0);
            if(level.addFreshEntity(b))mob=b.getUUID();
        }
    }

    private static void probeDefense(ServerPlayer p) {
        var level=p.serverLevel();
        if(mob!=null&&level.getEntity(mob) instanceof Mob b) {
            b.hurt(p.damageSources().playerAttack(p),100);
            for(var drop:level.getEntitiesOfClass(ItemEntity.class,new AABB(lever).inflate(2),it->it.getItem().is(charge))) {
                loot=drop.getItem().getCount()>=2;
                drop.discard();
            }
            b.discard();
        }
        var a=new Arrow(level,p.getX(),p.getY()+1.2,p.getZ()+3.4,net.minecraft.world.item.Items.ARROW.getDefaultInstance(),null);
        a.setNoGravity(true);
        a.setDeltaMovement(0,0,-.75);
        if(level.addFreshEntity(a))arrow=a.getUUID();
    }

    private static void target(ServerPlayer p) {
        var level=p.serverLevel();
        if(arrow!=null&&level.getEntity(arrow) instanceof Arrow a) {
            reflected=a.getOwner()==p&&a.getDeltaMovement().z>0;
            a.discard();
        }
        var pig=EntityType.PIG.create(level);
        if(pig==null)return;
        pig.setNoAi(true); pig.setSilent(true);
        var at=Vec3.atBottomCenterOf(lever);
        pig.moveTo(at.x,at.y,at.z,180,0);
        if(level.addFreshEntity(pig))dummy=pig.getUUID();
        center(p,14);
    }

    private static void center(ServerPlayer p,float pitch) {
        Vec3 at=Vec3.atBottomCenterOf(base);
        p.connection.teleport(at.x,at.y,at.z,0,pitch);
        p.setDeltaMovement(Vec3.ZERO);p.hurtMarked=true;p.resetFallDistance();
    }

    private static void aim(ServerPlayer p) {
        center(p,0);
        p.serverLevel().setBlock(lever,Blocks.LEVER.defaultBlockState()
            .setValue(BlockStateProperties.ATTACH_FACE,AttachFace.FLOOR)
            .setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.NORTH),3);
    }
    private static void clearLever(ServerPlayer p) {
        if(p.serverLevel().getBlockState(lever).is(Blocks.LEVER))
            p.serverLevel().setBlock(lever,Blocks.AIR.defaultBlockState(),3);
    }
    private static boolean powered(ServerPlayer p) {
        var s=p.serverLevel().getBlockState(lever);
        return s.is(Blocks.LEVER)&&s.getValue(BlockStateProperties.POWERED);
    }

    private static void finish(ServerPlayer p) {
        boolean ok=registry&&naturalTable&&breeze&&loot&&reflected&&direct&&launched&&gale&&flipped
            &&crafted&&wind&&lifted&&thrown&&MorphSessions.current(p).nativeBody();
        LOG.info("OMNI_WIND_RESULT pass={} registry={} spawnTable={} breeze={} loot={} reflected={} direct={} hop={} gale={} lever={} crafted={} wind={} lifted={} thrown={}",
            ok,registry,naturalTable,breeze,loot,reflected,direct,launched,gale,flipped,crafted,wind,lifted,thrown);
        clearLever(p);
        if (p.getMainHandItem().is(charge)) p.getInventory().setItem(0,ItemStack.EMPTY);
        MorphResources.refund(p,initialMass-MorphResources.mass(p));
        center(p,0);
    }

    private static boolean visible(Minecraft mc,String key) {
        var tag=MimicView.sample(mc.player);
        LOG.info("OMNI_WIND_SAMPLE expected={} actual={}",key,tag);
        return tag!=null && key.equals(MimicAppearance.species(tag))
            && id(key).equals(BuiltInRegistries.ENTITY_TYPE.getKey(MimicAppearance.type(tag)));
    }

    private static void click(Minecraft mc,int slot) {
        if(mc.gameMode!=null)mc.gameMode.handleInventoryMouseClick(mc.player.inventoryMenu.containerId,
            slot,0,ClickType.PICKUP,mc.player);
    }
    private static void tap(String key){OmniInput.send(key,"",Phase.TAP);}
    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var server=mc.getSingleplayerServer();
        if(server==null||mc.player==null)return;
        var id=mc.player.getUUID();
        server.execute(()->{
            var p=server.getPlayerList().getPlayer(id);
            if(p!=null)action.accept(p);
        });
    }
}
