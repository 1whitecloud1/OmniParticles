package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.elements.Reaction;
import com.whitecloud233.modid.omniparticles.elements.ReactionTriggered;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxRenderer;
import java.util.ArrayList;
import java.util.List;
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
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.LoggerFactory;

@Mod.EventBusSubscriber(modid="omniparticles",value=Dist.CLIENT)
public final class ElementTernarySteps {
    private static UUID current;
    private static long beforeCoexist;
    private static final List<Reaction> RECEIPTS = new ArrayList<>();
    private ElementTernarySteps() {}
    @SubscribeEvent public static void reaction(ReactionTriggered event) {
        if (event.target().getUUID().equals(current)) RECEIPTS.add(event.reaction());
    }
    public static void step(Minecraft mc,int tick) {
        switch(tick) {
            case 0 -> server(mc,p->{
                RECEIPTS.clear();current=null;
                var level=p.serverLevel();var z=EntityType.ZOMBIE.create(level);
                if(z==null)return;
                z.setNoAi(true);z.setNoGravity(true);z.setSilent(true);
                z.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.LEATHER_HELMET));
                z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(250);
                z.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
                z.setHealth(250);
                z.moveTo(p.getX(),p.getY(),p.getZ()+3.3,0,0);
                if(level.noCollision(z,z.getBoundingBox())&&level.addFreshEntity(z))current=z.getUUID();
                p.connection.teleport(p.getX(),p.getY(),p.getZ(),0,4.5f);
            });
            case 5 -> OmniInput.send("combat","deconstruct",Phase.TAP);
            case 9 -> OmniInput.send("equip_element","storm",Phase.TAP);
            case 15 -> OmniInput.send("primary","",Phase.TAP);
            case 20 -> OmniInput.send("equip_element","water",Phase.TAP);
            case 25 -> OmniInput.send("primary","",Phase.TAP);
            case 40 -> {
                beforeCoexist=BedrockFxRenderer.drawnCount(25);
                OmniInput.send("equip_element","steam",Phase.TAP);
            }
            case 45 -> OmniInput.send("primary","",Phase.TAP);
            case 49 -> {
                long actual=BedrockFxRenderer.drawnCount(25)-beforeCoexist;
                LoggerFactory.getLogger("OmniNativeQA").info("OMNI_SHADER_P5_COEXIST rendered={} mode25Draws={}",actual>0,actual);
            }
            case 50 -> server(mc,p->{
                var z=current!=null&&p.serverLevel().getEntity(current) instanceof Zombie actor?actor:null;
                var expected=List.of(Reaction.ELECTRO_CONDUCT,Reaction.OVERLOAD_ARC,Reaction.FLASH_BOIL);
                boolean pass=RECEIPTS.equals(expected)&&z!=null&&z.hasEffect(MobEffects.BLINDNESS);
                LoggerFactory.getLogger("OmniNativeQA").info("OMNI_P5_TERNARY_RESULT pass={} receipts={} expected={}",pass,RECEIPTS,expected);
                if(z!=null)z.discard();
                current=null;
            });
            case 54 -> OmniInput.send("restore","",Phase.TAP);
            default -> {}
        }
    }
    private static void server(Minecraft mc,Consumer<ServerPlayer> action) {
        if(mc.getSingleplayerServer()==null||mc.player==null)return;
        var world=mc.getSingleplayerServer();
        UUID id=mc.player.getUUID();
        world.execute(()->{var p=world.getPlayerList().getPlayer(id);if(p!=null)action.accept(p);});
    }
}
