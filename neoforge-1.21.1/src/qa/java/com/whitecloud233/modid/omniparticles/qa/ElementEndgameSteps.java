package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.elements.ElementSurplus;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ElementEndgameSteps {
    private static final Logger LOG=LoggerFactory.getLogger("OmniNativeQA");
    // Purge is stage IV (4,272). The explicit shield case spends 150 immediately before it.
    private static final int BEFORE_SHIELD = 4272 + 150;
    private static UUID fixture;
    private static boolean burst, shield, purge;
    private static float expectedPurge;
    private static long growBaseline,shedBaseline,purgeBaseline,stormBaseline;
    private ElementEndgameSteps() {}
    public static void step(Minecraft mc,int tick) {
        if(tick>=36 && tick<=256 && tick%22==14) server(mc,p->{
            if(ElementSurplus.balance(p)<BEFORE_SHIELD) ElementSurplus.creditCombat(p,4000,true);
        });
        if(tick==0) {
            growBaseline=BedrockFxRenderer.drawnCount(23,5);
            shedBaseline=BedrockFxRenderer.drawnCount(23,6);
            purgeBaseline=BedrockFxRenderer.drawnCount(23,7);
            stormBaseline=BedrockFxRenderer.drawnCount(17);
        }
        switch(tick) {
            case 0 -> server(mc,p -> {
                burst=shield=purge=false;
                p.getInventory().add(new ItemStack(Items.POWDER_SNOW_BUCKET));
                p.getInventory().add(new ItemStack(Items.MAGMA_BLOCK));
                spawn(p,3);
            });
            case 2 -> OmniInput.send("combat","deconstruct",Phase.TAP);
            case 5 -> OmniInput.send("equip_element","steam",Phase.TAP);
            case 12 -> OmniInput.send("element_burst","",Phase.TAP);
            case 21 -> server(mc,p -> {
                var z=fixture(p);
                burst=z!=null && z.getHealth()<300 && z.hasEffect(MobEffects.BLINDNESS);
                LOG.info("OMNI_P5_CORE_BURST pass={} health={}",burst,z==null?null:z.getHealth());
                if(z!=null)z.discard();fixture=null;
            });
            case 268 -> server(mc,p->{
                float hp=p.getHealth();
                int balance=ElementSurplus.balance(p);
                p.hurt(p.damageSources().magic(),4);
                float lost=hp-p.getHealth();
                shield=balance>=4272 && Math.abs(lost-2)<.02 && balance-ElementSurplus.balance(p)==150;
                LOG.info("OMNI_P5_SEEDED_SHIELD pass={} balance={} debit={} damage={}",shield,balance,balance-ElementSurplus.balance(p),lost);
                spawn(p,8);
            });
            case 276 -> server(mc,p->{
                var z=fixture(p);
                float raw=8f+10f*ElementSurplus.balance(p)/6000f;
                LOG.info("OMNI_P5_PURGE_READY balance={} stage={}",ElementSurplus.balance(p),ElementSurplus.stage(p));
                expectedPurge=z==null ? Float.NaN : net.minecraft.world.damagesource.CombatRules.getDamageAfterAbsorb(
                        z,raw,p.damageSources().playerAttack(p),z.getArmorValue(),(float)z.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
            });
            case 281 -> OmniInput.send("swell_purge","",Phase.TAP);
            case 289 -> server(mc,p->{
                var z=fixture(p);
                float actual=z==null?0f:300f-z.getHealth();
                purge=z!=null && Math.abs(actual-expectedPurge)<.03f && ElementSurplus.balance(p)==0;
                LOG.info("OMNI_P5_SEEDED_PURGE pass={} expected={} actual={} balance={}",
                        purge,expectedPurge,actual,ElementSurplus.balance(p));
                if(z!=null)z.discard();fixture=null;
            });
            case 295 -> OmniInput.send("equip_element","clear",Phase.TAP);
            case 300 -> {
                OmniInput.send("restore","",Phase.TAP);
                LOG.info("OMNI_P5_ENDGAME_RESULT burst={} fixtureSeededShield={} fixtureSeededPurge={} pass={}",burst,shield,purge,burst&&shield&&purge);
                long grow=BedrockFxRenderer.drawnCount(23,5)-growBaseline;
                long shed=BedrockFxRenderer.drawnCount(23,6)-shedBaseline;
                long purgeDraws=BedrockFxRenderer.drawnCount(23,7)-purgeBaseline;
                long storm=BedrockFxRenderer.drawnCount(17)-stormBaseline;
                LOG.info("OMNI_SURPLUS_SHADER_RESULT grow={} shed={} purge={} storm={} pass={}",
                    grow,shed,purgeDraws,storm,grow>0&&shed>0&&purgeDraws>0&&storm>0);
            }
            default -> {}
        }
    }
    private static void spawn(ServerPlayer p,double gap) {
        var z=EntityType.ZOMBIE.create(p.serverLevel());
        if(z==null)return;
        z.setNoAi(true); z.setNoGravity(true); z.setSilent(true);
        z.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.LEATHER_HELMET));
        z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(300);
        z.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        z.setHealth(300);
        z.moveTo(p.getX(),p.getY(),p.getZ()+gap,0,0);
        if(p.serverLevel().noCollision(z,z.getBoundingBox()) && p.serverLevel().addFreshEntity(z))fixture=z.getUUID();
    }
    private static Zombie fixture(ServerPlayer p){return fixture!=null && p.serverLevel().getEntity(fixture) instanceof Zombie z?z:null;}
    private static void server(Minecraft mc,Consumer<ServerPlayer> action) {
        if(mc.getSingleplayerServer()==null||mc.player==null)return;
        var world=mc.getSingleplayerServer();
        UUID id=mc.player.getUUID();
        world.execute(()->{var p=world.getPlayerList().getPlayer(id);if(p!=null)action.accept(p);});
    }
}
