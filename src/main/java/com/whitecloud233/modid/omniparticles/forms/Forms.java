package com.whitecloud233.modid.omniparticles.forms;

import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.form.MorphState;
import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToDoubleBiFunction;
import java.util.function.BiPredicate;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;

/** Forge and input adapters for the nine base bodies. Gameplay never depends on screen state. */
public final class Forms {
    public static final String BOAT = "boat";
    private static Function<Player, MorphState> clientState = player -> MorphState.DEFAULT;
    private static ToDoubleBiFunction<Player, MorphState> clientGrowth = (player, state) -> 1;
    private static FormCredit surplus = (player,amount,combat)->{};
    private static Predicate<ServerPlayer> externalMotion = player -> false;
    private static BiPredicate<Player, MorphState> clientCompression = (player, state) -> false;

    private Forms() {}

    public static void registerTypes(IEventBus modBus) { FormBoats.register(modBus); }
    public static EntityType<ParticleBoat> boatType() { return FormBoats.TYPE.get(); }

    /** Physical query for the current or unexpired detached virtual pool at a world point. */
    public static boolean virtualPuddleAt(net.minecraft.server.level.ServerLevel level,net.minecraft.world.phys.Vec3 point) {
        return point!=null && level.hasChunkAt(net.minecraft.core.BlockPos.containing(point)) &&
                FormMotion.virtualPuddleAt(level,point);
    }

    public static void install() {
        GrowthWire.install();
        PuddleWire.install();
        MorphSessions.registerGuard(FormTransitions::leave);
        MorphSessions.registerRule("native", FormTransitions::nativeForm);
        MorphSessions.registerRule(BOAT, FormTransitions::boat);
        for (BaseForm form : BaseForm.values()) {
            MorphSessions.registerRule(form.id(), FormTransitions::base);
            OmniIntents.registerForm(form.id(), "primary", (p, a, edge) -> FormMotion.input(p, form, true, edge));
            OmniIntents.registerForm(form.id(), "secondary", (p, a, edge) -> FormMotion.input(p, form, false, edge));
            OmniIntents.registerForm(form.id(), "posture", (p, a, edge) -> {
                if (activate(edge)) FormMotion.posture(p, form);
            });
        }
        OmniIntents.registerForm(BOAT, "primary", (p, a, edge) -> {
            if (activate(edge)) com.whitecloud233.modid.omniparticles.mimic.AutoEcology.requestDive(p);
        });
        OmniIntents.registerAction("restore", (p, arg, edge) -> {
            if (!BOAT.equals(MorphSessions.current(p).form())) return false;
            if (activate(edge)) FormBoats.requestExit(p, "native", false);
            return true;
        });
        OmniIntents.register("motion", (p, arg, edge) -> {
            if (edge == OmniIntents.Phase.TAP) {
                com.whitecloud233.modid.omniparticles.mimic.AutoEcology.input(p,arg);
                FormMotion.motion(p,"64".equals(arg)?"0":arg);
            }
        });
        OmniIntents.register("select_base_form", (p, id, edge) -> {
            if (activate(edge) && BaseForm.byId(id) != null) select(p, id);
        });
        OmniIntents.register("become_cube", (p, ignored, edge) -> {
            if (activate(edge)) select(p, BaseForm.CUBE.id());
        });
        OmniIntents.register("become_swarm", (p, ignored, edge) -> {
            if (activate(edge)) select(p, BaseForm.SWARM.id());
        });
        OmniIntents.register("toggle_puddle", (p, ignored, edge) -> {
            if (activate(edge)) select(p, BaseForm.PUDDLE.id().equals(MorphSessions.current(p).form())
                    ? BaseForm.HUMAN.id() : BaseForm.PUDDLE.id());
        });
        OmniIntents.register("toggle_boat", (p, ignored, edge) -> {
            if (activate(edge)) {
                if (BOAT.equals(MorphSessions.current(p).form())) FormBoats.requestExit(p, BaseForm.HUMAN.id(), false);
                else select(p, BOAT);
            }
        });
        OmniIntents.register("cycle_size", (p, ignored, edge) -> {
            if (activate(edge)) FormTransitions.cycle(p);
        });
        OmniIntents.register("boat_boarding", (p, ignored, edge) -> {
            if (activate(edge)) FormBoats.toggleBoarding(p);
        });
        MorphSessions.listen(change -> {
            FormMotion.changed(change);
            FormGrowth.changed(change);
            if (BOAT.equals(change.before().form()) && !BOAT.equals(change.after().form())) {
                FormBoats.release(change.player());
            }
        });
        IEventBus forge = MinecraftForge.EVENT_BUS;
        forge.addListener(Forms::sizing);
        forge.addListener(Forms::tick);
        forge.addListener(EventPriority.LOW, Forms::damage);
        forge.addListener(EventPriority.LOW, Forms::knockback);
        forge.addListener(EventPriority.LOW, Forms::fall);
        forge.addListener(EventPriority.LOW, FormMotion::projectile);
        forge.addListener(Forms::leave);
        forge.addListener(Forms::dimension);
        forge.addListener(Forms::tracking);
        forge.addListener(FormBoats::interceptDismount);
        forge.addListener(Forms::stop);
    }

    public static boolean transiting(ServerPlayer player) { return FormMotion.transiting(player); }

    public static List<String> baseIds() { return BaseForm.IDS; }
    public static boolean select(ServerPlayer player, String id) { return FormTransitions.select(player, id); }
    public static boolean freePuddle(ServerPlayer player) { return FormTransitions.freePuddle(player); }
    public static int plates(ServerPlayer player) { return FormMotion.plates(player); }
    public static boolean unloadPlate(ServerPlayer player) { return FormMotion.unloadPlate(player); }
    public static boolean studyGrip(ServerPlayer player) { return FormMotion.studyGrip(player); }
    public static boolean studyRoll(ServerPlayer player, net.minecraft.world.phys.Vec3 tangent) {
        return FormMotion.studyRoll(player, tangent);
    }

    /** Optional service ports, set by the composition root or the client bootstrap, not by a form. */
    public static void bindClientState(Function<Player, MorphState> lookup) { clientState = lookup; }
    public static void bindClientGrowth(ToDoubleBiFunction<Player, MorphState> actual, BiPredicate<Player, MorphState> compressed) {
        clientGrowth = actual;
        clientCompression = compressed;
    }

    static double clientGrowth(Player player, MorphState state) { return clientGrowth.applyAsDouble(player, state); }

    public static void requestGrowth(ServerPlayer player, float target, boolean compressedByChoice) {
        FormGrowth.request(player, target, compressedByChoice);
    }

    public static String growthShape(MorphState state) { return FormGrowth.shape(state); }

    public static float actualGrowth(Player player) {
        MorphState state = state(player);
        return player instanceof ServerPlayer server ? FormGrowth.actual(server, state)
                : (float)clientGrowth(player, state);
    }

    public static boolean growthCompressed(Player player) {
        return player instanceof ServerPlayer server ? FormGrowth.compressed(server)
                : clientCompression.test(player, state(player));
    }
    public static void bindBoarding(Predicate<ServerPlayer> permitted) { FormBoats.bindBoarding(permitted); }
    public static void bindMimicLock(Predicate<ServerPlayer> locked) { FormHandoffs.bindMimicLock(locked); }
    public static void scoutLanding(ServerPlayer p) {
        var current=MorphSessions.current(p);
        if(current.form().equals("cube")||current.form().equals("ball"))
            FormHandoffs.shock(p,3*FormDimensions.effectiveScale(p,current));
    }
    public static void bindExternalMotion(Predicate<ServerPlayer> claimed) { externalMotion = claimed; }
    public static boolean externalMotion(ServerPlayer player) { return externalMotion.test(player); }

    @FunctionalInterface public interface FormCredit { void grant(ServerPlayer player,int amount,boolean combat); }
    public static void bindSurplus(FormCredit service) { surplus=service; }
    static void formCredit(ServerPlayer player,int amount,boolean combat) {
        if(amount>0)surplus.grant(player,amount,combat);
    }

    public static MorphState state(Player p) {
        return p instanceof ServerPlayer server ? MorphSessions.current(server)
                : p.level().isClientSide() ? clientState.apply(p) : MorphState.DEFAULT;
    }

    public static EntityDimensions dimensions(Player player, MorphState state, Pose pose) {
        return FormDimensions.dimensions(player, state, pose);
    }

    public static float eyeHeight(Player player, MorphState state, Pose pose) {
        return FormDimensions.eyeHeight(player, state, pose);
    }

    public static float effectiveScale(Player player, MorphState state) {
        return FormDimensions.effectiveScale(player, state);
    }

    private static boolean activate(OmniIntents.Phase edge) {
        return edge == OmniIntents.Phase.PRESS || edge == OmniIntents.Phase.TAP;
    }

    static void notice(ServerPlayer player, String key) {
        player.displayClientMessage(Component.translatable("omniparticles.forms." + key), true);
    }

    private static void sizing(EntityEvent.Size event) {
        if (!(event.getEntity() instanceof Player player)) return;
        MorphState state = state(player);
        if (state == null || state.nativeBody()) return;
        EntityDimensions shape = dimensions(player, state, event.getPose());
        if (shape != null) {
            event.setNewSize(shape, false);
            event.setNewEyeHeight(eyeHeight(player, state, event.getPose()));
        }
    }

    private static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        FormMotion.tick(player);
        FormGrowth.tick(player);
    }

    private static void damage(LivingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getAmount() > 0) {
            String body=MorphSessions.current(player).form();
            float amount=event.getAmount();
            if(body.equals("paper")&&event.getSource().is(DamageTypeTags.IS_FIRE))amount*=2;
            if(body.equals("swarm")&&event.getSource().is(DamageTypeTags.IS_EXPLOSION))amount*=1.5f;
            float absorbed = FormMotion.guard(player, event.getSource(), amount);
            event.setAmount(Math.max(0,amount-absorbed));
        }
    }

    private static void knockback(LivingKnockBackEvent event) {
        if(event.getEntity() instanceof ServerPlayer player){
            var state=MorphSessions.current(player);
            if(state.form().equals("cube")&&state.style().equals("braced"))event.setCanceled(true);
        }
    }

    private static void fall(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            event.setDamageMultiplier(event.getDamageMultiplier() * FormMotion.fallFactor(player));
            FormMotion.landed(player,event.getDistance());
        }
    }

    private static void leave(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            FormMotion.reset(player);
            FormBoats.release(player);
            FormGrowth.forget(player);
        }
    }

    private static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            FormMotion.reset(player);
            FormBoats.release(player);
            FormGrowth.dimension(player);
        }
    }

    private static void tracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer watcher && event.getTarget() instanceof ServerPlayer target) {
            FormGrowth.tracking(watcher, target);
        }
    }

    private static void stop(ServerStoppingEvent event) {
        FormMotion.stop();
        FormBoats.stop();
        FormGrowth.stop();
    }
}
