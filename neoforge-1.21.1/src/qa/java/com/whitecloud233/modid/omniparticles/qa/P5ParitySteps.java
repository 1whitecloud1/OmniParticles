package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.elements.Element;
import com.whitecloud233.modid.omniparticles.elements.ElementLoadout;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxCue;
import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxRenderer;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Isolated Forge run. Packet input performs the skills; QA supplies ordinary
 * blocks, opponents, fall height and a hit to remove a plate, never shader cues. */
public final class P5ParitySteps {
    private static final Logger LOG=LoggerFactory.getLogger("OmniNativeQA");
    private static Vec3 base;
    private static UUID main, tail;
    private static boolean didStomp, didRecall, realWet, wetTail, covered;
    private static boolean jumpFx, recallFx, ambientFx, haloFx, wetFx, mireFx, cloudFx, wallFx;
    private static long mireDraw, cloudDraw, wallDraw;
    private P5ParitySteps(){}

    public static boolean captureAt(int tick) {
        return tick==44 || tick==95 || tick==135 || tick==166 || tick==188 || tick==216 || tick==252 || tick==282;
    }

    public static void step(Minecraft mc,int t) {
        if(t>=32 && t<=64) jumpFx|=motif(2,c->c.c()[0]==3f);
        if(t>=89 && t<=111) recallFx|=motif(9,c->c.c()[0]==2f && Math.abs(c.a()[0])>=25f);
        if(t>=118 && t<=152) ambientFx|=motif(7,c->c.c()[0]==6f && Math.abs(c.b()[2]-.25f)<.001f);
        if(t>=161 && t<=180) haloFx|=cues(26,0).stream().anyMatch(c->c.a()[0]==5f && c.b()[0]>.1f);
        if(t>=182 && t<=208) wetFx|=cues(24,5).stream().anyMatch(c->c.c()[0]==4f && 
                Math.abs(c.a()[0])+Math.abs(c.a()[2])>18f);
        switch(t) {
            case 0 -> server(mc,P5ParitySteps::prep);
            case 2 -> send("combat","deconstruct");
            case 8,70 -> send("select_base_form","shell");
            case 12 -> send("equip_element","pulse");
            case 18,82 -> send("primary","");
            case 24 -> server(mc,p -> {
                boolean plated=!List.of("","core").contains(MorphSessions.current(p).style());
                main=spawn(p,base.add(1.8,0,0));
                LOG.info("OMNI_QA_P5_SHELL_BEFORE plated={} pulse={}",plated,ElementLoadout.equipped(p).orElse(null)==Element.PULSE);
                move(p,base.add(0,5,0),0,22); p.setDeltaMovement(0,-.32,0); p.hurtMarked=true;
            });
            case 57 -> server(mc,p -> {
                var target=get(p,main);
                didStomp=target!=null && target.getHealth()<300 && !List.of("","core").contains(MorphSessions.current(p).style());
                LOG.info("OMNI_QA_P5_SHELL_LAND hp={} plate={} grounded={}",target==null?null:target.getHealth(),
                        MorphSessions.current(p).style(),p.onGround());
                cleanup(p); move(p,base,0,0);
            });
            case 65,149 -> send("select_base_form","human");
            case 75 -> send("equip_element","storm");
            case 90 -> server(mc,p -> {
                p.invulnerableTime=0; p.setHealth(p.getMaxHealth());
                p.hurt(p.damageSources().magic(),15);
                LOG.info("OMNI_QA_P5_SHELL_CHIP actualCore={}",MorphSessions.current(p).style().equals("core"));
                move(p,base.add(2.5,0,0),90,18);
            });
            case 100 -> server(mc,p -> {
                didRecall=!List.of("","core").contains(MorphSessions.current(p).style());
                move(p,base,0,0);
            });
            case 104,223 -> send("select_base_form","puddle");
            case 108,200 -> send("equip_element","amber");
            case 113 -> send("secondary",""); // spread; the toggle-puddle key exits this body
            case 151 -> send("equip_element","water");
            case 156 -> server(mc,p -> {
                var target=base.add(0,0,1.4);
                var second=base.add(2.35,0,1.65);
                realWet=Forms.virtualPuddleAt(p.serverLevel(),target);
                covered=Forms.virtualPuddleAt(p.serverLevel(),second);
                main=spawn(p,target); tail=spawn(p,second);
                move(p,base.add(0,0,-2),0,0); aim(p,get(p,main));
                LOG.info("OMNI_QA_P5_WET_FIXTURE wet={} second={} detached={}",realWet,covered,MorphSessions.current(p).form());
            });
            case 160,182,208,232,246,266,279 -> send("primary",""); // puddle primary lease is 12 ticks
            case 159,166,181,188,207,216 -> {
                if (t==207) mireDraw=BedrockFxRenderer.drawnCount(27,1);
                var hud=com.whitecloud233.modid.omniparticles.client.ui.HudStatus.client();
                LOG.info("OMNI_PARITY_INPUT t={} focus={} main={} primary={} waterHalo={} wetArc={} mireDraw={}",
                        t,hud.focus(),hud.main(),hud.buttons().phase(),cues(26,0).size(),
                        cues(24,5).size(),BedrockFxRenderer.drawnCount(27,1));
                server(mc,p -> {
                var target=get(p,main);
                var other=get(p,tail);
                LOG.info("OMNI_PARITY_TRACE t={} form={} element={} eye={} look={} main={} hp={} other={} hp2={} held={}",
                        t,MorphSessions.current(p).form(),ElementLoadout.equipped(p),p.getEyePosition(),p.getLookAngle(),
                        target==null ? null : target.position(),target==null ? null : target.getHealth(),
                        other==null ? null : other.position(),other==null ? null : other.getHealth(),p.getMainHandItem());
                });
            }
            case 169 -> send("equip_element","storm");
            case 178,204 -> server(mc,p -> aim(p,get(p,main)));
            case 194 -> server(mc,p -> {
                var other=get(p,tail);
                wetTail=other!=null && other.getHealth()<300;
                LOG.info("OMNI_QA_P5_CONDUCT_SECOND hp={} wetPath={}",other==null?null:other.getHealth(),wetTail);
            });
            case 217 -> {
                mireFx=BedrockFxRenderer.drawnCount(27,1)>mireDraw;
                server(mc,p -> { cleanup(p); move(p,base.add(8,0,0),0,8); });
            }
            case 226,260 -> send("equip_element","steam");
            case 236 -> send("equip_element","storm");
            case 244 -> cloudDraw=BedrockFxRenderer.drawnCount(27,2);
            case 254 -> cloudFx=BedrockFxRenderer.drawnCount(27,2)>cloudDraw;
            case 273 -> send("equip_element","pulse");
            case 278 -> wallDraw=BedrockFxRenderer.drawnCount(27,3);
            case 286 -> wallFx=BedrockFxRenderer.drawnCount(27,3)>wallDraw;
            case 311 -> {
                send("equip_element","clear");
                send("restore","");
                LOG.info("OMNI_QA_P5_PARITY stomp={} recall={} ambient={} halo={} fourWetDraw={} wetFirst={} wetTail={} mire={} stormCloud={} steamWall={} pass={}",
                        didStomp&&jumpFx,didRecall&&recallFx,ambientFx,haloFx,wetFx,realWet,covered&&wetTail,mireFx,cloudFx,wallFx,
                        didStomp&&jumpFx&&didRecall&&recallFx&&ambientFx&&haloFx&&wetFx&&realWet&&covered&&wetTail&&mireFx&&cloudFx&&wallFx);
            }
            default -> {}
        }
    }

    private static List<BedrockFxCue> cues(int mode,int param) {
        return BedrockFxRenderer.activeCues(mode,param);
    }
    private static boolean motif(int id,java.util.function.Predicate<BedrockFxCue> filter) {
        return cues(7,4).stream().anyMatch(c->c.b()[0]==id && filter.test(c));
    }
    private static void prep(ServerPlayer p) {
        jumpFx=recallFx=ambientFx=haloFx=wetFx=mireFx=cloudFx=wallFx=false;
        didStomp=didRecall=realWet=wetTail=covered=false; main=tail=null;
        base=p.position();
        for(var item:new net.minecraft.world.item.Item[]{Items.POWDER_SNOW_BUCKET,Items.MAGMA_BLOCK,Items.OBSIDIAN,
                Items.LIGHTNING_ROD,Items.SLIME_BLOCK,Items.REDSTONE_BLOCK,Items.OAK_LEAVES,Items.GLOWSTONE,
                Items.SPONGE,Items.SEA_LANTERN,Items.HONEY_BLOCK,Items.AMETHYST_BLOCK})
            p.getInventory().add(new ItemStack(item,8));
        BlockPos center=BlockPos.containing(base).below();
        for(int x=-9;x<=18;x++)for(int z=-8;z<=10;z++) {
            var at=center.offset(x,0,z);
            if(p.serverLevel().hasChunkAt(at))
                p.serverLevel().setBlock(at,Blocks.STONE.defaultBlockState(),Block.UPDATE_ALL);
        }
    }
    private static UUID spawn(ServerPlayer p,Vec3 at) {
        var mob=EntityType.HUSK.create(p.serverLevel());
        if(mob==null)return null;
        mob.setNoGravity(true);mob.setSilent(true);mob.setPersistenceRequired();
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(300);
        mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        mob.setHealth(300);
        mob.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.LEATHER_HELMET));
        mob.removeAllGoals(goal->true);
        mob.moveTo(at.x,at.y,at.z,0,0);
        return p.serverLevel().addFreshEntity(mob)?mob.getUUID():null;
    }
    private static void move(ServerPlayer p,Vec3 at,float yaw,float pitch) {
        p.connection.teleport(at.x,at.y,at.z,yaw,pitch);
        p.setDeltaMovement(Vec3.ZERO); p.hurtMarked=true; p.resetFallDistance();
    }
    private static void aim(ServerPlayer p,Husk body) {
        if(body==null)return;
        // Conduct asks about the actual ray contact cell, not the highest cell
        // intersected by a wet mob's collision box. Aim into the shallow pool.
        Vec3 dir=body.position().add(0,.38,0).subtract(p.getEyePosition());
        move(p,p.position(),(float)Math.toDegrees(Math.atan2(-dir.x,dir.z)),
                (float)-Math.toDegrees(Math.atan2(dir.y,Math.sqrt(dir.horizontalDistanceSqr()))));
    }
    private static Husk get(ServerPlayer p,UUID id) {
        return id!=null && p.serverLevel().getEntity(id) instanceof Husk actor ? actor : null;
    }
    private static void cleanup(ServerPlayer p) {
        for(UUID id:new UUID[]{main,tail}) { var z=get(p,id);if(z!=null)z.discard(); }
        main=tail=null;
    }
    private static void send(String action,String value){OmniInput.send(action,value,Phase.TAP);}
    private static void server(Minecraft mc,Consumer<ServerPlayer> action) {
        if(mc.getSingleplayerServer()==null || mc.player==null)return;
        var srv=mc.getSingleplayerServer();
        UUID id=mc.player.getUUID();
        srv.execute(()->{var p=srv.getPlayerList().getPlayer(id);if(p!=null)action.accept(p);});
    }
}
