package com.whitecloud233.modid.omniparticles.body;

import com.whitecloud233.modid.omniparticles.form.MorphState;
import com.whitecloud233.modid.omniparticles.network.OmniNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/** Server captures one death pose, then sends gather or clear. Trails are never game entities. */
public final class DeathBodies {
    private static final int TRACK_RADIUS = 48;
    private static final int MAX_SERVER_ROWS = 64;
    private static final Set<String> BASE = Set.copyOf(com.whitecloud233.modid.omniparticles.forms.BaseForm.IDS);
    private static final Map<MinecraftServer, Map<UUID, RemainsCue>> WORLDS = new WeakHashMap<>();
    private static long token;
    private static final Map<ServerPlayer, Audience> DELIVERY = new WeakHashMap<>();
    private record Audience(ServerLevel level, Map<UUID, RemainsCue> sent) {}

    private DeathBodies() {}

    public static void capture(ServerPlayer owner, MorphState previous, DamageSource source) {
        if (!BASE.contains(previous.form())) return;
        var world=owner.serverLevel();
        var point=owner.position();
        var hit=DeathStrike.at(owner,source);
        var travel=hit.velocity().scale(4.2).add(hit.impulse().scale(1.45));
        var drift=new Vec3(Mth.clamp(travel.x,-3,3),Mth.clamp(travel.y,-3,3),Mth.clamp(travel.z,-3,3));
        var colors=RemainsPalette.capture(owner);
        var cue=new RemainsCue(owner.getUUID(),++token,world.dimension().location(),RemainsCue.Phase.COLLAPSE,
                world.getGameTime(),point,point,drift,owner.getYRot(),previous.scale(),floor(world,owner,point),colors);
        var rows=state(owner);
        if (rows.size()>=MAX_SERVER_ROWS && !rows.containsKey(owner.getUUID())) {
            var first=rows.keySet().iterator().next();
            publish(owner.server,copyClear(rows.remove(first)));
        }
        rows.put(owner.getUUID(),cue);
        publish(owner.server,cue);
    }

    public static void respawn(ServerPlayer player) {
        var rows=state(player);
        var old=rows.get(player.getUUID());
        if (old==null || old.phase()!=RemainsCue.Phase.COLLAPSE) return;
        var level=player.serverLevel();
        var dimension=level.dimension().location();
        var there=player.position();
        boolean samePlace=dimension.equals(old.dimension()) && old.origin().distanceToSqr(there)<=144;
        if (!samePlace) publish(player.server,copyClear(old));
        long start=samePlace ? Math.max(level.getGameTime(),old.start()+(long)Math.ceil(RemainsCue.NEAR_HOLD))
                : level.getGameTime();
        var cue=new RemainsCue(old.owner(),samePlace?old.token():++token,dimension,RemainsCue.Phase.GATHER,start,
                samePlace?old.origin():there,there,old.drift(),old.yaw(),old.scale(),
                samePlace?old.floor():(float)there.y,old.palette());
        rows.put(old.owner(),cue);
        publish(player.server,cue);
    }

    public static void observe(ServerPlayer watcher,ServerPlayer owner) {
        var row=state(owner).get(owner.getUUID());
        if (row!=null && visible(watcher,row) && !finished(watcher,row)) {
            sendOnce(watcher,row);
        }
    }

    /** Residue is a world-space effect; its audience need not track the owner. */
    public static void observeNearby(ServerPlayer watcher) {
        var rows=WORLDS.get(watcher.server);
        if(rows==null||rows.isEmpty())return;
        var audience=audience(watcher);
        audience.sent().keySet().retainAll(rows.keySet());
        for(var row:rows.values())if(visible(watcher,row)&&!finished(watcher,row))sendOnce(watcher,row);
    }

    private static Audience audience(ServerPlayer watcher) {
        return DELIVERY.compute(watcher,(player,old)->old!=null&&old.level()==player.serverLevel()?old:
                new Audience(player.serverLevel(),new LinkedHashMap<>()));
    }

    private static void sendOnce(ServerPlayer watcher,RemainsCue row) {
        if(audience(watcher).sent().put(row.owner(),row)!=row)OmniNetwork.sendRemains(watcher,row);
    }

    public static void clear(ServerPlayer player) {
        DELIVERY.remove(player);
        var cue=state(player).remove(player.getUUID());
        if (cue!=null) publish(player.server,copyClear(cue));
    }

    private static float floor(ServerLevel level,ServerPlayer owner,Vec3 point) {
        if (!level.hasChunkAt(BlockPos.containing(point))) return (float)point.y;
        Vec3 from=point.add(0,.12,0);
        var hit=level.clip(new ClipContext(from,point.add(0,-32,0),ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,owner));
        return hit.getType()==HitResult.Type.BLOCK ? (float)hit.getLocation().y : (float)point.y;
    }

    private static Map<UUID,RemainsCue> state(ServerPlayer player) {
        return WORLDS.computeIfAbsent(player.server,s -> new LinkedHashMap<>());
    }

    private static void publish(MinecraftServer server,RemainsCue cue) {
        for (ServerPlayer viewer : server.getPlayerList().getPlayers()) {
            if (visible(viewer,cue)) {
                if(cue.phase()==RemainsCue.Phase.CLEAR) {
                    audience(viewer).sent().remove(cue.owner());
                    OmniNetwork.sendRemains(viewer,cue);
                } else sendOnce(viewer,cue);
            }
        }
    }

    private static boolean visible(ServerPlayer watcher,RemainsCue cue) {
        return cue.dimension().equals(watcher.serverLevel().dimension().location())
                && (watcher.getUUID().equals(cue.owner()) || watcher.position().distanceToSqr(cue.origin())<=TRACK_RADIUS*TRACK_RADIUS
                || watcher.position().distanceToSqr(cue.target())<=TRACK_RADIUS*TRACK_RADIUS);
    }

    private static boolean finished(ServerPlayer watcher,RemainsCue cue) {
        return cue.phase()==RemainsCue.Phase.GATHER &&
                watcher.serverLevel().getGameTime()>=cue.start()+RemainsCue.GATHER_TICKS;
    }

    private static RemainsCue copyClear(RemainsCue row) {
        return new RemainsCue(row.owner(),row.token(),row.dimension(),RemainsCue.Phase.CLEAR,row.start(),
                row.origin(),row.target(),row.drift(),row.yaw(),row.scale(),row.floor(),row.palette());
    }
}
