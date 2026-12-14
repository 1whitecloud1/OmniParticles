package com.whitecloud233.modid.omniparticles.client.render;

import com.mojang.logging.LogUtils;
import com.whitecloud233.modid.omniparticles.Omniparticles;
import com.whitecloud233.modid.omniparticles.body.RemainsCue;
import com.whitecloud233.modid.omniparticles.body.RemainsPalette;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** One reversible source death actor per owner. The ordinary player/handbook/inventory are untouched. */
@Mod.EventBusSubscriber(modid=Omniparticles.MODID,value=Dist.CLIENT)
public final class BodyRemains {
    private static final int VISUAL_LIMIT=6;
    private static final Map<UUID,Body> BODIES=new LinkedHashMap<>();
    private static final Map<UUID,Seen> SEEN=new LinkedHashMap<>();
    private static final Map<UUID,Staged> STAGED=new LinkedHashMap<>();
    private static final boolean QA=Boolean.getBoolean("omniparticles.nativeQa");
    private static net.minecraft.client.multiplayer.ClientLevel observedLevel;
    private BodyRemains() {}

    private static void observeLevel(net.minecraft.client.multiplayer.ClientLevel next) {
        if(next==observedLevel)return;
        observedLevel=next;
        // A new ClientLevel needs a fresh local baseline for the same live world cue.
        BODIES.clear();SEEN.clear();
    }

    public static void accept(RemainsCue msg) {
        if (!Float.isFinite(msg.scale()) || msg.scale()<.1f || msg.scale()>8f) return;
        var mc=Minecraft.getInstance();
        observeLevel(mc.level);
        Seen seen=SEEN.get(msg.owner());
        if(seen!=null && (seen.token>msg.token() || seen.token==msg.token()&&seen.phase.ordinal()>=msg.phase().ordinal()))
            return;
        if(msg.phase()!=RemainsCue.Phase.CLEAR &&
                (mc.level==null||!mc.level.dimension().location().equals(msg.dimension()))) {
            // Packet and client level change may occupy adjacent ticks. Keep only the newest short-lived cue.
            var waiting=STAGED.get(msg.owner());
            if(waiting==null || waiting.cue.token()<msg.token() || waiting.cue.token()==msg.token()&&
                    waiting.cue.phase().ordinal()<msg.phase().ordinal()) {
                if(STAGED.size()>=VISUAL_LIMIT && waiting==null)STAGED.remove(STAGED.keySet().iterator().next());
                STAGED.put(msg.owner(),new Staged(msg,System.nanoTime()+5_000_000_000L));
            }
            Body old=BODIES.get(msg.owner());
            if(old!=null&&old.cue.token()<=msg.token()) BODIES.remove(msg.owner());
            return;
        }
        var staged=STAGED.get(msg.owner());
        if(staged!=null&&staged.cue.token()<=msg.token())STAGED.remove(msg.owner());
        if (SEEN.size()>=96&&seen==null)SEEN.remove(SEEN.keySet().iterator().next());
        SEEN.put(msg.owner(),new Seen(msg.token(),msg.phase()));
        if(msg.phase()==RemainsCue.Phase.CLEAR) {BODIES.remove(msg.owner());return;}
        Body previous=BODIES.get(msg.owner());
        if(previous==null&&BODIES.size()>=VISUAL_LIMIT) {
            UUID local=mc.player==null?null:mc.player.getUUID();
            UUID first=BODIES.keySet().stream().filter(id->!id.equals(local)).findFirst().orElse(null);
            if(first!=null)BODIES.remove(first);
        }
        BODIES.put(msg.owner(),new Body(msg,previous));
    }

    static boolean suppress(Player actor) {
        var row=BODIES.get(actor.getUUID());
        if(row==null||!row.drawn||!RemainsProgram.ready()||!actor.level().dimension().location().equals(row.cue.dimension()))
            return false;
        return row.cue.phase()==RemainsCue.Phase.GATHER||actor.isDeadOrDying();
    }
    public static RemainsCue.Phase phase(Player actor) {
        var row=BODIES.get(actor.getUUID());return row==null?null:row.cue.phase();
    }
    public static boolean drawn(Player actor) {
        var row=BODIES.get(actor.getUUID());return row!=null&&row.drawn;
    }

    /** Only populated by native QA, and only after an actual GPU draw. No ability to start a visual. */
    public record Frame(long token,float phase,boolean reverse,Vec3 anchor,Vec3 feet,Vec3 ground,
                        Vec3 drift,int palette,int dyedHead,boolean firstPerson,long draws) {}
    public static Frame observed(Player actor) {
        var row=BODIES.get(actor.getUUID());return row==null?null:row.witness;
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        observedLevel=null;BODIES.clear();SEEN.clear();STAGED.clear();
    }

    @SubscribeEvent public static void ready(TickEvent.ClientTickEvent event) {
        if(event.phase!=TickEvent.Phase.END)return;
        var level=Minecraft.getInstance().level;
        observeLevel(level);
        if(STAGED.isEmpty())return;
        var it=STAGED.values().iterator();
        while(it.hasNext()) {
            var pending=it.next();
            if(System.nanoTime()>pending.expire){it.remove();continue;}
            if(level==null||!pending.cue.dimension().equals(level.dimension().location()))continue;
            it.remove();accept(pending.cue);
        }
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES||BODIES.isEmpty())return;
        var mc=Minecraft.getInstance();var level=mc.level;
        if(level==null)return;
        float sub=event.getPartialTick();
        double now=(double)level.getGameTime()+sub;
        var camera=event.getCamera().getPosition();
        var iterator=BODIES.values().iterator();
        while(iterator.hasNext()) {
            Body row=iterator.next();var cue=row.cue;
            boolean reformed=cue.phase()==RemainsCue.Phase.GATHER;
            if(!cue.dimension().equals(level.dimension().location())||reformed&&now>=row.gatherAt+RemainsCue.GATHER_TICKS) {
                iterator.remove();continue;
            }
            boolean reverse=reformed&&now>=row.gatherAt;
            float t=Mth.clamp((float)(reverse?1-(now-row.gatherAt)/RemainsCue.GATHER_TICKS:
                    (now-row.collapseAt)/RemainsCue.FALL_DURATION),0f,1f);
            var p=level.getPlayerByUUID(cue.owner());
            if(reformed&&p!=null&&p.isAlive()) {
                if(com.whitecloud233.modid.omniparticles.client.ClientMorphs.current(p).form().equals("native"))
                    row.sawLivingNative=true;
                else if(row.sawLivingNative){iterator.remove();continue;} // a newly chosen form owns the body now
            }
            Vec3 goal=reverse?(p==null?cue.target():p.getPosition(sub)):cue.origin();
            Vec3 ground=new Vec3(cue.origin().x,cue.floor(),cue.origin().z);
            Vec3 anchor=goal.lerp(ground,t);
            if(anchor.distanceToSqr(camera)>48*48&&goal.distanceToSqr(camera)>48*48) {row.drawn=false;continue;}
            var info=mc.getConnection()==null?null:mc.getConnection().getPlayerInfo(cue.owner());
            ResourceLocation skin=info==null?DefaultPlayerSkin.getDefaultSkin(cue.owner()):info.getSkinLocation();
            float standSize=reverse?Mth.lerp(t,1f,cue.scale()):cue.scale();
            int light=LevelRenderer.getLightColor(level,BlockPos.containing(anchor));
            boolean first=!row.drawn;
            row.drawn=RemainsProgram.draw(event.getPoseStack().last().pose(),camera,cue,skin,light,anchor,goal,ground,t,standSize);
            if(row.drawn&&QA) {
                row.witness=new Frame(cue.token(),t,reverse,anchor,goal,ground,cue.drift(),RemainsPalette.word(cue.palette()),
                        RemainsPalette.dye(cue.palette().head()),mc.options.getCameraType().isFirstPerson(),++row.draws);
                if(first)LogUtils.getLogger().info("OMNI_P1_REMAINS drew phase={} grains=1728 authored=true palette={}",
                        cue.phase(),row.witness.palette());
            }
        }
    }
    private record Staged(RemainsCue cue,long expire) {}
    private record Seen(long token,RemainsCue.Phase phase) {}
    private static final class Body {
        final RemainsCue cue;
        final double collapseAt,gatherAt;
        boolean drawn,sawLivingNative;long draws;Frame witness;
        Body(RemainsCue c,Body previous) {
            cue=c;
            boolean same=previous!=null&&previous.cue.token()==c.token();
            if(c.phase()==RemainsCue.Phase.COLLAPSE){collapseAt=c.start();gatherAt=Double.POSITIVE_INFINITY;return;}
            long wait=(long)Math.ceil(RemainsCue.NEAR_HOLD);
            collapseAt=same?previous.collapseAt:c.start()-wait;
            // If the user respawns immediately, continue the original falling grains, wait two
            // source ticks on the ground, then reverse them. A distant respawn starts its own pile.
            gatherAt=same&&c.start()==(long)collapseAt+wait?collapseAt+RemainsCue.NEAR_HOLD:c.start();
            drawn=same&&previous.drawn;
        }
    }
}
