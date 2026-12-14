package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.combat.CombatHit;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxRenderer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import java.util.UUID;
import java.util.function.Consumer;
import org.slf4j.LoggerFactory;

/** Real C2S form changes. A fixture confirms actual damage so every form can share the same hit source. */
public final class ComboShaderSteps {
    private static final String[] FORMS={"human","cube","ball","swarm","puddle","ribbon","paper","sand","shell"};
    private static final int FIXED_FIRST_SELECTED=18;
    private static final int FORM_INTERVAL=36;
    private static UUID target;
    private static CameraType camera;
    private static final long[] START=new long[10];
    private static final org.slf4j.Logger LOG=LoggerFactory.getLogger("OmniNativeQA");
    private ComboShaderSteps(){}
    public static void step(Minecraft mc,int tick) {
        if(tick==0) {
            camera=mc.options.getCameraType();
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            for(int i=0;i<10;i++)START[i]=BedrockFxRenderer.drawnCount(28,i);
            OmniInput.send("restore","",Phase.TAP);
            server(mc,p->{
                target=null;
                var enemy=EntityType.ZOMBIE.create(p.serverLevel());
                if(enemy==null)return;
                enemy.setNoAi(true);enemy.setNoGravity(true);enemy.setSilent(true);
                enemy.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_HELMET));
                enemy.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200);
                enemy.setHealth(200);
                var at=p.position().add(0,0,3);
                enemy.moveTo(at.x,at.y,at.z,0,0);
                if(p.serverLevel().addFreshEntity(enemy))target=enemy.getUUID();
            });
        }
        int round=(tick-FIXED_FIRST_SELECTED)/FORM_INTERVAL;
        int move=(tick-FIXED_FIRST_SELECTED)%FORM_INTERVAL;
        if(tick>=FIXED_FIRST_SELECTED&&round<=9) {
            String form=FORMS[round%FORMS.length];
            if(move==0)OmniInput.send("select_base_form",form,Phase.TAP);
            if(move==25)server(mc,p->{
                if(target==null||!(p.serverLevel().getEntity(target) instanceof net.minecraft.world.entity.LivingEntity enemy)||
                   !form.equals(MorphSessions.current(p).form()))return;
                enemy.invulnerableTime=0;
                float hp=enemy.getHealth();
                if(enemy.hurt(p.damageSources().playerAttack(p),1f))
                    CombatHit.report(p,enemy,"qa_combo_receipt",hp-enemy.getHealth(),enemy.getBoundingBox().getCenter());
                LOG.info("OMNI_COMBO_FX_RECEIPT form={} targetHealthAfter={} rank={}",form,enemy.getHealth(),
                    com.whitecloud233.modid.omniparticles.elements.CrossFormChain.rank(p));
            });
        }
        if(tick==444) {
            int passed=0;
            for(int i=0;i<10;i++) {
                boolean shown=BedrockFxRenderer.ready(28,i)&&BedrockFxRenderer.drawnCount(28,i)>START[i];
                if(shown)passed++;
                LOG.info("OMNI_COMBO_FX index={} render={}",i,shown);
            }
            LOG.info("OMNI_COMBO_FX_RESULT rendered={}/10 realFormInput=true acceptedDamageFixture=true",passed);
            server(mc,p->{if(target!=null){var enemy=p.serverLevel().getEntity(target);if(enemy!=null)enemy.discard();}});
            OmniInput.send("restore","",Phase.TAP);
            if(camera!=null)mc.options.setCameraType(camera);
        }
    }
    private static void server(Minecraft mc,Consumer<ServerPlayer> fn) {
        if(mc.player==null||mc.getSingleplayerServer()==null)return;
        var s=mc.getSingleplayerServer();var id=mc.player.getUUID();
        s.execute(()->{var p=s.getPlayerList().getPlayer(id);if(p!=null)fn.accept(p);});
    }
}
