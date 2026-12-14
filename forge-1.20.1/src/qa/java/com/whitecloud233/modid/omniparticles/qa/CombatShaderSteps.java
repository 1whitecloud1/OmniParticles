package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.elements.ElementLoadout;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxRenderer;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Isolated actual Forge client coverage of the ported mode-18 beam, not a screenshot-only mock. */
public final class CombatShaderSteps {
    private static final Logger LOG=LoggerFactory.getLogger("OmniNativeQA");
    private static final int MODE=18, RECIPE_START=86, RECIPE_SPAN=32;
    private static final List<String> RECIPES=List.of("steam","storm","pulse","lantern","water","amber");
    private static CameraType view;
    private static UUID target;
    private static Vec3 origin;
    private static long drawsBefore;
    private static int checks,failures;
    private static float startHealth;
    private CombatShaderSteps() {}

    public static void step(Minecraft mc,int tick) {
        switch(tick) {
            case 0 -> {
                checks=failures=0; target=null;
                view=mc.options.getCameraType(); mc.options.setCameraType(CameraType.FIRST_PERSON);
                tap("select_form","human"); tap("equip_element","clear");
                server(mc,CombatShaderSteps::begin);
            }
            case 5 -> tap("combat","deconstruct");
            case 9 -> hold(Phase.PRESS);
            case 15 -> {
                check("empty_sight_has_no_mode18",BedrockFxRenderer.activeCount(MODE)==0,"active="+BedrockFxRenderer.activeCount(MODE));
                hold(Phase.RELEASE);
                server(mc,CombatShaderSteps::spawn);
            }
            case 21 -> {
                drawsBefore=BedrockFxRenderer.drawnCount(MODE);
                hold(Phase.PRESS);
            }
            case 29 -> {
                check("mode18_draws_not_just_queued",BedrockFxRenderer.activeCount(MODE)==1&&BedrockFxRenderer.drawnCount(MODE)>drawsBefore,
                        "active="+BedrockFxRenderer.activeCount(MODE)+" draws="+BedrockFxRenderer.drawnCount(MODE));
                screenshot(mc,"neutral-first");
            }
            case 38 -> {
                check("age_survives_refresh",BedrockFxRenderer.lastAge(MODE)>=.55f,"age="+BedrockFxRenderer.lastAge(MODE));
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            }
            case 47 -> screenshot(mc,"neutral-third");
            case 62 -> hold(Phase.RELEASE);
            case 72 -> {
                check("release_stops_proxy",BedrockFxRenderer.activeCount(MODE)==0,"active="+BedrockFxRenderer.activeCount(MODE));
                server(mc,p->check("damage_pipeline_unchanged",health(p)<startHealth-5f,"health="+health(p)));
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                check("brittle_mode19_persists_after_h",BedrockFxRenderer.activeCount(19)==1
                        && BedrockFxRenderer.drawnCount(19)>0,"drawn="+BedrockFxRenderer.drawnCount(19));
                screenshot(mc,"brittle-first");
            }
            case 74 -> tap("secondary","");
            case 78 -> server(mc,CombatShaderSteps::materials);
            case 82 -> check("brittle_mode19_consumed_after_j",BedrockFxRenderer.activeCount(19)==0,
                    "active="+BedrockFxRenderer.activeCount(19));
            case 283 -> {
                tap("equip_element","clear");
                tap("combat","off");
                mc.options.setCameraType(view);
            }
            case 288 -> server(mc,p->{
                if(target!=null&&p.serverLevel().getEntity(target) instanceof Vindicator a)a.discard();
                LOG.info("OMNI_P4_SHADER_RESULT pass={} checks={} failures={}",checks==13&&failures==0,checks,failures);
                target=null;
            });
            default -> { }
        }
        if(tick>=RECIPE_START&&tick<RECIPE_START+RECIPES.size()*RECIPE_SPAN) {
            int diff=tick-RECIPE_START,index=diff/RECIPE_SPAN,phase=diff%RECIPE_SPAN;
            String recipe=RECIPES.get(index);
            switch(phase) {
                case 0 -> { tap("equip_element",recipe); server(mc,CombatShaderSteps::aim); }
                case 5 -> { drawsBefore=BedrockFxRenderer.drawnCount(MODE); hold(Phase.PRESS); }
                case 17 -> {
                    boolean visible=BedrockFxRenderer.activeCount(MODE)==1&&BedrockFxRenderer.drawnCount(MODE)>drawsBefore;
                    double age=BedrockFxRenderer.lastAge(MODE);
                    server(mc,p -> {
                        String equipped=ElementLoadout.equipped(p).map(e -> e.id()).orElse("");
                        check(recipe+"_primary_gpu",visible&&equipped.equals(recipe),
                                "drawn="+visible+" age="+age+" equipped="+equipped);
                    });
                    screenshot(mc,recipe+"-first");
                }
                case 24 -> hold(Phase.RELEASE);
                default -> { }
            }
        }
    }

    private static void begin(ServerPlayer p) {
        origin=p.position();
        p.connection.teleport(origin.x,origin.y,origin.z,0,0);
        p.setDeltaMovement(Vec3.ZERO); p.hurtMarked=true;
    }
    private static void spawn(ServerPlayer p) {
        var a=EntityType.VINDICATOR.create(p.serverLevel());
        if(a==null)return;
        a.setNoAi(true); a.setNoGravity(true); a.setSilent(true);
        a.getAttribute(Attributes.MAX_HEALTH).setBaseValue(300);
        a.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        a.setHealth(300);
        a.moveTo(origin.x,origin.y,origin.z+4,180,0);
        if(p.serverLevel().addFreshEntity(a)) {
            target=a.getUUID(); startHealth=a.getHealth();
        }
    }
    private static void aim(ServerPlayer p) {
        p.connection.teleport(origin.x,origin.y,origin.z,0,0);
        if(target!=null&&p.serverLevel().getEntity(target) instanceof Vindicator a) {
            a.teleportTo(origin.x,origin.y,origin.z+4);
            a.setDeltaMovement(Vec3.ZERO);
            a.setHealth(a.getMaxHealth());
        }
    }
    private static float health(ServerPlayer p) {
        return target!=null&&p.serverLevel().getEntity(target) instanceof Vindicator a?a.getHealth():Float.NaN;
    }
    private static void materials(ServerPlayer p) {
        var input=List.of(Items.POWDER_SNOW_BUCKET,Items.MAGMA_BLOCK,Items.OBSIDIAN,Items.LIGHTNING_ROD,
                Items.SLIME_BLOCK,Items.REDSTONE_BLOCK,Items.OAK_LEAVES,Items.GLOWSTONE,Items.SPONGE,
                Items.SEA_LANTERN,Items.HONEY_BLOCK,Items.AMETHYST_BLOCK);
        for(int i=0;i<input.size();i++) p.getInventory().setItem(11+i,new ItemStack(input.get(i)));
    }
    private static void server(Minecraft mc,Consumer<ServerPlayer> fn) {
        var server=mc.getSingleplayerServer();
        if(server==null||mc.player==null)return;
        UUID id=mc.player.getUUID();
        server.execute(()->{
            var p=server.getPlayerList().getPlayer(id);
            if(p!=null)fn.accept(p);
        });
    }
    private static void screenshot(Minecraft mc,String name) {
        var server=mc.getSingleplayerServer();
        if(server==null)return;
        String label=server.getWorldData().getLevelName()+"-p4-shader-"+name+".png";
        Screenshot.grab(mc.gameDirectory,label,mc.getMainRenderTarget(),
                result->LOG.info("OMNI_P4_SHADER_CAPTURE name={} {}",name,result.getString()));
    }
    private static synchronized void check(String id,boolean pass,String detail) {
        checks++; if(!pass)failures++;
        LOG.info("OMNI_P4_SHADER_{} pass={} {}",id,pass,detail);
    }
    private static void tap(String event,String argument) { OmniInput.send(event,argument,Phase.TAP); }
    private static void hold(Phase phase) { OmniInput.send("primary","",phase); }
}
