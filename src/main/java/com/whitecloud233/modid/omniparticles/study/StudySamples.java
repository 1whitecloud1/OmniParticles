package com.whitecloud233.modid.omniparticles.study;

import com.whitecloud233.modid.omniparticles.combat.CombatHooks;
import com.whitecloud233.modid.omniparticles.combat.CombatWorld;
import com.whitecloud233.modid.omniparticles.combat.SpecialSkills;
import com.whitecloud233.modid.omniparticles.growth.Growth;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** A primary beam lends a reference to its actual mark, not a second balance of stacks. */
public final class StudySamples {
    public record Sample(int amount, Vec3 direction, Vec3 point, boolean training, long until, UUID actor) {}
    public record Layers(int count, long until, BooleanSupplier current, IntConsumer consume) {}
    private static final class Selection {
        String path;
        int amount;
        boolean casting, incident, peeled;
        long contactAt;
        Sample sample;
        Layers layers;
    }
    private record Memory(String path, Vec3 vector, long until) {}
    private static final Map<ServerPlayer, Selection> REQUESTS = new WeakHashMap<>();
    private static final Map<ServerPlayer, Memory> MEMORY = new WeakHashMap<>();
    private StudySamples() {}

    static void clear(ServerPlayer p) { REQUESTS.remove(p); MEMORY.remove(p); }
    public static void cancel(ServerPlayer p) { REQUESTS.remove(p); }

    static boolean valid(ServerPlayer p, String path, int amount) {
        if ((amount != 1 && amount != 3) || !StudyProgress.has(p,path,amount == 1 ? 3 : 4)
                || !Growth.known(p,"deconstruct")) return false;
        return switch (path) {
            case "arms" -> Growth.known(p,"claw") && (amount == 1 || SpecialSkills.worn(p,"halo") || SpecialSkills.worn(p,"wings"));
            case "law" -> Growth.known(p,"paper") && (amount == 1 || SpecialSkills.worn(p,"halo"));
            case "craft" -> Growth.known(p,"paper") && !CraftStudies.filter(p).isEmpty();
            case "motion" -> Growth.known(p,"ball");
            case "echo" -> Growth.known(p,"decoy");
            case "bio" -> BioStudies.equipped(p) >= (amount == 1 ? 1 : 2);
            default -> false;
        };
    }

    static void select(ServerPlayer p, int amount) {
        if (amount == 0) { cancel(p); StudyMessages.tell(p,"cancelled"); return; }
        String path = StudyProgress.main(p);
        if (CombatHooks.beaming(p) || !valid(p,path,amount)) {
            StudyMessages.tell(p,"sample.requires");
            return;
        }
        var row = new Selection();
        row.path = path;
        row.amount = amount;
        REQUESTS.put(p,row);
        StudyMessages.tell(p,"sample.selected",amount,StudyMessages.text("follow." + path));
    }

    public static void begin(ServerPlayer p) {
        if (!StudyProgress.active(p)) return;
        var row = REQUESTS.get(p);
        if (row == null || row.sample != null || row.casting) {
            row = new Selection();
            REQUESTS.put(p,row);
        }
        row.casting = true;
    }

    public static void missed(ServerPlayer p) {
        var row = REQUESTS.get(p);
        if (row != null && row.casting) row.sample = null;
    }

    public static void contact(ServerPlayer p, UUID actor, Vec3 point, boolean training, boolean peel, Layers layers) {
        var row = REQUESTS.get(p);
        if (row == null || !row.casting) return;
        if (!row.incident) {
            row.incident = true;
            StudyFacts.at(p,"incident",p.position());
        }
        Vec3 direction = point.subtract(p.getEyePosition()).normalize();
        if (peel && !row.peeled) {
            row.peeled = true;
            StudyFacts.combat(p,"peel",actor.toString(),"deconstruct",direction,training);
        }
        row.sample = null;
        if (row.amount == 0 || layers == null || layers.count < row.amount) return;
        row.contactAt = p.level().getGameTime();
        row.sample = new Sample(row.amount,direction,point,training,layers.until,actor);
        row.layers = layers;
    }

    public static void release(ServerPlayer p, boolean manual) {
        var row = REQUESTS.get(p);
        if (row == null || !row.casting) return;
        row.casting = false;
        long now = p.level().getGameTime();
        Sample hit = row.sample;
        if (!manual || hit == null || now - row.contactAt > 4 || now >= hit.until || !row.layers.current.getAsBoolean()
                || !CombatWorld.clear(p,p.getEyePosition(),hit.point)) {
            cancel(p);
            if (manual && row.amount != 0) StudyMessages.tell(p,"sample.missed");
            return;
        }
        row.sample = new Sample(row.amount,hit.direction,hit.point,hit.training,Math.min(hit.until,now+80),hit.actor);
        StudyMessages.tell(p,"sample.ready",row.amount,StudyMessages.text("follow." + row.path));
    }

    public static Sample pending(ServerPlayer p, String path) {
        var row = REQUESTS.get(p);
        if (row == null || row.casting || row.sample == null || !path.equals(row.path)) return null;
        if (row.sample.until <= p.level().getGameTime() || !row.layers.current.getAsBoolean()
                || !path.equals(StudyProgress.main(p))) {
            cancel(p);
            return null;
        }
        return row.sample;
    }

    public static boolean use(ServerPlayer p, String path, Predicate<Sample> action) {
        var hit = pending(p,path);
        if (hit == null || !valid(p,path,hit.amount)) return false;
        var row = REQUESTS.remove(p);
        if (!action.test(hit)) {
            REQUESTS.put(p,row);
            return false;
        }
        row.layers.consume.accept(row.amount);
        if (!hit.training) MEMORY.put(p,new Memory(path,hit.direction,p.level().getGameTime()+600));
        StudyMessages.tell(p,"sample.applied",row.layers.count - row.amount);
        return true;
    }

    public static Vec3 direction(ServerPlayer p, String path) {
        var memory = MEMORY.get(p);
        return memory != null && memory.path.equals(path) && memory.until > p.level().getGameTime() ? memory.vector : null;
    }

    static int selected(ServerPlayer p) {
        var row = REQUESTS.get(p);
        return row == null ? 0 : row.amount;
    }
}
