package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.elements.Element;
import com.whitecloud233.modid.omniparticles.elements.ElementSurplus;
import com.whitecloud233.modid.omniparticles.elements.Reaction;
import com.whitecloud233.modid.omniparticles.elements.ReactionTriggered;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxRenderer;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static com.whitecloud233.modid.omniparticles.elements.Element.*;

/** Live Survival input goes through the same select/cast packet path as the wheel and H. */
@Mod.EventBusSubscriber(modid="omniparticles",value=Dist.CLIENT)
public final class ElementMatrixSteps {
    private static final Logger LOG=LoggerFactory.getLogger("OmniNativeQA");
    private static final int CHUNK=84;
    private record Pair(Element first,Element second,Reaction id) {}
    private static final Pair[] PAIRS={
        new Pair(STEAM,WATER,Reaction.FLASH_BOIL), new Pair(STEAM,STORM,Reaction.OVERLOAD_ARC),
        new Pair(STEAM,PULSE,Reaction.PISTON_BURST), new Pair(STEAM,LANTERN,Reaction.PYRO_SPORE),
        new Pair(STEAM,AMBER,Reaction.THERMAL_SHATTER), new Pair(WATER,STORM,Reaction.ELECTRO_CONDUCT),
        new Pair(WATER,PULSE,Reaction.HYDRO_HAMMER), new Pair(WATER,LANTERN,Reaction.VERDANT_BLOOM),
        new Pair(WATER,AMBER,Reaction.QUICKSAND_FREEZE), new Pair(STORM,PULSE,Reaction.RAILGUN_BOOST),
        new Pair(STORM,LANTERN,Reaction.CATALYZE_SURGE), new Pair(STORM,AMBER,Reaction.PIEZOELECTRIC),
        new Pair(PULSE,LANTERN,Reaction.SPORE_SCATTER), new Pair(PULSE,AMBER,Reaction.CRYSTAL_SHATTER),
        new Pair(LANTERN,AMBER,Reaction.GILDED_COCOON)
    };
    private static UUID actor;
    private static Reaction found;
    private static int receipts, passed, checked, mechanics;
    private static int shaderCases;
    private static long beforeDraws;
    private static float afterSeed, afterCast;
    private static Vec3 initialPos;
    private ElementMatrixSteps() {}

    @SubscribeEvent
    public static void receipt(ReactionTriggered event) {
        if (Boolean.getBoolean("omniparticles.nativeQa") && event.target().getUUID().equals(actor)) {
            receipts++;
            found=event.reaction();
        }
    }

    public static void step(Minecraft mc,int tick) {
        if (tick==0) server(mc,player -> {
            for (var i : new net.minecraft.world.item.Item[]{Items.POWDER_SNOW_BUCKET,Items.MAGMA_BLOCK,
                    Items.OBSIDIAN,Items.LIGHTNING_ROD,Items.SLIME_BLOCK,Items.REDSTONE_BLOCK,Items.OAK_LEAVES,
                    Items.GLOWSTONE,Items.SPONGE,Items.SEA_LANTERN,Items.HONEY_BLOCK,Items.AMETHYST_BLOCK}) {
                player.getInventory().add(new ItemStack(i));
            }
            passed=checked=mechanics=shaderCases=0;
        });
        if (tick>=PAIRS.length*CHUNK) {
            if (tick==PAIRS.length*CHUNK) {
                OmniInput.send("equip_element","clear",Phase.TAP);
                server(mc,player -> LOG.info("OMNI_P5_MATRIX_RESULT triggers={}/{} behavior={}/{} pass={}",
                        passed,PAIRS.length,mechanics,PAIRS.length,checked==PAIRS.length && passed==checked && mechanics==checked));
                LOG.info("OMNI_SHADER_P5_MATRIX rendered={}/{} linked={} screenshotsAtTick=41",shaderCases,PAIRS.length,BedrockFxRenderer.ready(24));
            }
            return;
        }
        Pair pair=PAIRS[tick/CHUNK];
        switch (tick%CHUNK) {
            case 1 -> server(mc,ElementMatrixSteps::prepare);
            case 5 -> OmniInput.send("combat","deconstruct",Phase.TAP);
            case 9 -> OmniInput.send("equip_element",pair.first.id(),Phase.TAP);
            case 14 -> server(mc,p -> { var z=get(p); if(z!=null) aim(p,z); });
            case 19 -> OmniInput.send("primary","",Phase.TAP);
            case 23 -> server(mc,p -> {var z=get(p); if(z!=null) afterSeed=z.getHealth();});
            case 26 -> OmniInput.send("equip_element",pair.second.id(),Phase.TAP);
            case 29 -> server(mc,p -> { var z=get(p); if(z!=null) aim(p,z); });
            case 33 -> {
                beforeDraws=BedrockFxRenderer.drawnCount(24);
                OmniInput.send("primary","",Phase.TAP);
            }
            case 37 -> server(mc,p -> {var z=get(p); if(z!=null) afterCast=z.getHealth();});
            case 41 -> {
                long draws=BedrockFxRenderer.drawnCount(24)-beforeDraws;
                if(draws>0)shaderCases++;
                LOG.info("OMNI_SHADER_P5_PAIR pair={} draws={} active={} atTick=41",pair.id,draws,BedrockFxRenderer.activeCount(24));
            }
            case 48 -> { if (pair.id == Reaction.CATALYZE_SURGE) server(mc,p -> {var z=get(p); if(z!=null) aim(p,z);}); }
            case 53 -> { if (pair.id == Reaction.CATALYZE_SURGE) OmniInput.send("primary","",Phase.TAP); }
            case 78 -> server(mc,p -> verify(p,pair));
            default -> { }
        }
    }

    private static void prepare(ServerPlayer p) {
        var old=get(p);
        if (old!=null) old.discard();
        found=null; actor=null; receipts=0; afterSeed=afterCast=Float.NaN;
        var level=p.serverLevel();
        var z=EntityType.ZOMBIE.create(level);
        if(z==null) return;
        z.setNoAi(false); z.setNoGravity(true); z.setSilent(true); z.setPersistenceRequired();
        z.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        z.removeAllGoals(goal -> true); // disable locomotion goals, not native applied velocity
        z.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.LEATHER_HELMET));
        z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(300);
        z.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        z.setHealth(300);
        z.setTarget(null);
        initialPos=p.position().add(0,0,3.5);
        z.moveTo(initialPos.x,initialPos.y,initialPos.z,0,0);
        if (level.noCollision(z,z.getBoundingBox()) && level.addFreshEntity(z)) actor=z.getUUID();
    }

    private static void aim(ServerPlayer p,Zombie z) {
        Vec3 offset=z.getBoundingBox().getCenter().subtract(p.getEyePosition());
        float pitch=(float)-Math.toDegrees(Math.atan2(offset.y,Math.sqrt(offset.horizontalDistanceSqr())));
        float yaw=(float)Math.toDegrees(Math.atan2(-offset.x,offset.z));
        p.connection.teleport(p.getX(),p.getY(),p.getZ(),yaw,pitch);
    }

    private static void verify(ServerPlayer p,Pair pair) {
        checked++;
        var z=get(p);
        boolean trigger = z!=null && afterSeed<300 && afterCast<afterSeed && found==pair.id && receipts==1;
        if(trigger) passed++;
        float finalHp=z==null?Float.NaN:z.getHealth();
        boolean effect=trigger && switch(pair.id) {
            case FLASH_BOIL -> z.hasEffect(MobEffects.BLINDNESS);
            case OVERLOAD_ARC -> z.isOnFire() || z.distanceToSqr(initialPos) > .05;
            case PISTON_BURST -> z.distanceToSqr(initialPos) > .25;
            case PYRO_SPORE,ELECTRO_CONDUCT,PIEZOELECTRIC,GILDED_COCOON -> finalHp < afterCast;
            case THERMAL_SHATTER,HYDRO_HAMMER,SPORE_SCATTER,CRYSTAL_SHATTER -> afterSeed-afterCast > 2.4f;
            case VERDANT_BLOOM -> afterSeed-finalHp>2.8f;
            case QUICKSAND_FREEZE -> z.hasEffect(MobEffects.MOVEMENT_SLOWDOWN);
            case RAILGUN_BOOST -> p.hasEffect(MobEffects.MOVEMENT_SPEED) && z.distanceToSqr(initialPos)>1;
            case CATALYZE_SURGE -> afterCast-finalHp>(300-afterSeed)*1.20f;
        };
        if(effect) mechanics++;
        LOG.info("OMNI_P5_MATRIX pair={} trigger={} behavior={} receipts={} seeded={} immediate={} final={} movedSq={} surplus={}",
                pair.id,trigger,effect,receipts,afterSeed,afterCast,finalHp,z==null?null:z.distanceToSqr(initialPos),ElementSurplus.balance(p));
        if(z!=null) z.discard();
        actor=null;
    }
    private static Zombie get(ServerPlayer p) {
        return actor!=null && p.serverLevel().getEntity(actor) instanceof Zombie z ? z : null;
    }
    private static void server(Minecraft mc,Consumer<ServerPlayer> step) {
        if(mc.getSingleplayerServer()==null || mc.player==null) return;
        var server=mc.getSingleplayerServer();
        UUID id=mc.player.getUUID();
        server.execute(() -> {
            var p=server.getPlayerList().getPlayer(id);
            if(p!=null) step.accept(p);
        });
    }
}
