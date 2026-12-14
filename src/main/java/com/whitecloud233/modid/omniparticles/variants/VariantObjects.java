package com.whitecloud233.modid.omniparticles.variants;

import com.whitecloud233.modid.omniparticles.combat.CombatRelations;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxWire;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Translates variant_fx.object_uniforms; keyed samples follow the real
 * server target and do not keep old form controllers alive after a handoff. */
final class VariantObjects {
    enum Style {
        STORM_LINK(13,0,1), LIFE_VINE(13,1,1),
        SEAL(14,0,6), AMBER_MARK(14,1,6), COCOON(14,2,1),
        DANDELION(15,0,4), LOTUS(15,1,3), VINE_FLOWER(15,2,4), SAND_RING(15,3,3);
        final int mode, code, limit;
        Style(int mode,int code,int limit) { this.mode=mode; this.code=code; this.limit=limit; }
    }

    private record Key(Style style,Object slot) {}
    private record Anchor(UUID entity,Vec3 point,boolean friend) {
        static Anchor fixed(Vec3 pos) { return new Anchor(null,pos,false); }
        static Anchor attached(LivingEntity a,Vec3 offset,boolean friend) { return new Anchor(a.getUUID(),offset,friend); }

        Vec3 resolve(ServerPlayer owner) {
            if (entity==null) return owner.level().hasChunkAt(BlockPos.containing(point)) ? point : null;
            if (!(owner.serverLevel().getEntity(entity) instanceof LivingEntity a) || !a.isAlive()) return null;
            if (friend ? !allied(owner,a) : !CombatRelations.eligible(owner,a,true)) return null;
            return a.position().add(point);
        }
    }

    private static final class Visual {
        final int slot;
        final Style style;
        final ServerLevel level;
        Anchor start, end;
        double radius;
        long until, refresh;
        boolean detached;
        Visual(ServerPlayer owner,Style style,int slot) { this.level=owner.serverLevel(); this.style=style; this.slot=slot; }
    }

    private static final int FIRST=0x4800, COUNT=24;
    private static final Map<ServerPlayer,LinkedHashMap<Key,Visual>> ACTIVE = new HashMap<>();
    private VariantObjects() {}

    static void stationary(ServerPlayer p,Style style,Object key,Vec3 at,double radius,int sourceTicks) {
        put(p,style,key,null,Anchor.fixed(at),radius,sourceTicks);
    }

    static void attached(ServerPlayer p,Style style,LivingEntity target,int sourceTicks) {
        put(p,style,target.getUUID(),null,Anchor.attached(target,new Vec3(0,1,0),false),1,sourceTicks);
    }

    static void tether(ServerPlayer p,Style style,LivingEntity from,LivingEntity to,int sourceTicks,Vec3 fromPoint,Vec3 toPoint) {
        put(p,style,style,Anchor.attached(from,fromPoint.subtract(from.position()),style==Style.LIFE_VINE || from==p),
                Anchor.attached(to,toPoint.subtract(to.position()),style==Style.LIFE_VINE),1,sourceTicks);
    }

    private static void put(ServerPlayer p,Style style,Object key,Anchor start,Anchor end,double radius,int sourceTicks) {
        if (!p.isAlive() || sourceTicks<=0 || radius<=0 || !Double.isFinite(radius)) return;
        var rows = ACTIVE.computeIfAbsent(p,x->new LinkedHashMap<>());
        var id = new Key(style,key);
        var row = rows.get(id);
        if (row==null) {
            while (rows.keySet().stream().filter(k->k.style==style).count()>=style.limit)
                erase(p,rows,rows.keySet().stream().filter(k->k.style==style).findFirst().orElseThrow());
            if (rows.size()>=COUNT) erase(p,rows,rows.keySet().iterator().next());
            int slot=FIRST;
            while (slot<FIRST+COUNT && used(rows,slot)) slot++;
            row=new Visual(p,style,slot);
            rows.put(id,row);
        }
        row.start=start; row.end=end; row.radius=radius;
        row.until=p.level().getGameTime()+VariantRule.ticks(sourceTicks);
        row.detached=false;
        if (!publish(p,row)) erase(p,rows,id);
    }

    private static boolean used(Map<Key,Visual> rows,int slot) {
        return rows.values().stream().anyMatch(row -> row.slot==slot);
    }

    static void remove(ServerPlayer p,Style style,Object slot) {
        var rows=ACTIVE.get(p);
        if (rows!=null) erase(p,rows,new Key(style,slot));
    }

    static void change(ServerPlayer p,boolean handoff) {
        var rows=ACTIVE.get(p);
        if (rows==null) return;
        long now=p.level().getGameTime();
        for (var key : List.copyOf(rows.keySet())) {
            var row=rows.get(key);
            if (handoff) {
                row.until=Math.min(row.until,now+VariantRule.ticks(180));
                row.detached=true;
            } else if (!row.detached) erase(p,rows,key);
        }
    }

    static void tick(ServerPlayer p) {
        var rows=ACTIVE.get(p);
        if (rows==null) return;
        long now = p.level().getGameTime();
        boolean clear=!p.isAlive() || p.isSpectator() || MorphSessions.current(p).nativeBody();
        for (var key : List.copyOf(rows.keySet())) {
            var row=rows.get(key);
            if (clear || now>=row.until || row.level!=p.level() || now>=row.refresh && !publish(p,row)) erase(p,rows,key);
        }
        if (rows.isEmpty()) ACTIVE.remove(p);
    }

    static void close(ServerPlayer p) {
        var rows=ACTIVE.remove(p);
        if (rows!=null) for (var key : List.copyOf(rows.keySet())) erase(p,rows,key);
    }

    static void stop() { List.copyOf(ACTIVE.keySet()).forEach(VariantObjects::close); }

    private static void erase(ServerPlayer p,Map<Key,Visual> rows,Key key) {
        var row=rows.remove(key);
        if (row!=null && row.level==p.level() && !p.isRemoved()) BedrockFxWire.stop(p,row.slot);
    }

    private static boolean publish(ServerPlayer p,Visual row) {
        Vec3 end=row.end.resolve(p);
        Vec3 start=row.start==null ? end : row.start.resolve(p);
        if (start==null || end==null || start.distanceToSqr(end)>16*16) return false;
        Vec3 origin=start.lerp(end,.5);
        row.refresh=p.level().getGameTime()+4;
        // The server continues to own the lease. A viewer leaving range can
        // re-acquire the tracked slot without a permanently frozen picture.
        float lifetime=(float)Math.min(.36,(row.until-p.level().getGameTime())/20d);
        return BedrockFxWire.track(p,row.slot,row.style.mode,row.style.code,origin,
                offset(start,origin,row.radius*16,row.style.mode==13),offset(end,origin,0,row.style.mode==13),new float[4],lifetime,true);
    }

    private static float[] offset(Vec3 p,Vec3 origin,double w,boolean rope) {
        var v=p.subtract(origin).scale(16);
        return new float[]{(float)(rope ? -v.x : v.x),(float)v.y,(float)-v.z,(float)w};
    }

    private static boolean allied(ServerPlayer owner,LivingEntity a) {
        return a==owner || a.isAlliedTo(owner) || owner.isAlliedTo(a)
                || a instanceof TamableAnimal pet && pet.isOwnedBy(owner)
                || a instanceof Player b && com.whitecloud233.modid.omniparticles.settings.PlayerRelations.friendly(owner,b);
    }
}
