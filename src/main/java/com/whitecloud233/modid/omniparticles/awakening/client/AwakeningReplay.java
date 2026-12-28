package com.whitecloud233.modid.omniparticles.awakening.client;

import com.whitecloud233.modid.omniparticles.Omniparticles;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.settings.client.LayoutPrefs;
import com.whitecloud233.modid.omniparticles.study.StudyPath;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Camera;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/** A private theatre over the current study screen, or a short, interruptible in-game opening.
 * Keeping the screen mounted preserves its selection and avoids a second init/network request.
 * First-person openings end with a render-only handoff. No player rotation or options are written. */
@Mod.EventBusSubscriber(modid = Omniparticles.MODID, value = Dist.CLIENT)
public final class AwakeningReplay {
    private static Film current;

    private AwakeningReplay() {}

    /** The last three takes include the terminal pose at exactly four seconds. */
    public static String replaySeconds(StudyPath route) {
        var score = AwakeningScore.get(route);
        double seconds = score.rite ? (score.frames(true) - 1) / (double)AwakeningScore.HZ : score.seconds(true);
        return java.math.BigDecimal.valueOf(seconds).stripTrailingZeros().toPlainString();
    }

    /** The study UI gates the full take on rank five. Playback never submits an intent. */
    public static void play(String path) {
        var route = StudyPath.find(path);
        var mc = Minecraft.getInstance();
        if (route == null || mc.level == null || mc.player == null || !mc.player.isAlive()) return;
        var cast = AwakeningPresentation.cast(mc.player);
        if (cast == null || cast.ending >= 0) start(mc, route, true);
    }

    static void begin(StudyPath route) {
        clear();
        if (!LayoutPrefs.enabled("hide_awakening_intro")) start(Minecraft.getInstance(), route, false);
    }

    private static void start(Minecraft mc, StudyPath route, boolean preview) {
        clear();
        if (AwakeningTheatre.ready(route)) current = new Film(mc.player, preview ? mc.screen : null, route, preview);
    }

    static boolean showing() { return current != null && current.virtual(); }

    static int returning() {
        var shot = shot(Minecraft.getInstance().gameRenderer.getMainCamera());
        return shot == null ? -1 : shot.index();
    }

    private static AwakeningHandoff.Shot shot(Camera camera) {
        Film film = current;
        if (film == null || film.handoff == null || film.started == 0) return null;
        var mc = Minecraft.getInstance();
        double age = film.age();
        if (age < film.duration || age >= film.end || mc.screen != null
                || !AwakeningHandoff.available(mc, film.owner, camera)) return null;
        return film.handoff.sample(age);
    }

    public static Vec3 cameraPosition(Camera camera, Entity actor, float partial) {
        var shot = shot(camera);
        if (shot == null || actor != current.owner) return null;
        return actor.getPosition(partial).add(shot.offset()).lerp(camera.getPosition(), shot.blend());
    }

    @SubscribeEvent public static void angles(ViewportEvent.ComputeCameraAngles event) {
        var shot = shot(event.getCamera());
        if (shot == null) return;
        event.setYaw(Mth.rotLerp(shot.blend(), shot.yaw(), event.getYaw()));
        event.setPitch(Mth.rotLerp(shot.blend(), shot.pitch(), event.getPitch()));
        event.setRoll(Mth.rotLerp(shot.blend(), shot.roll(), event.getRoll()));
    }

    @SubscribeEvent public static void lens(ViewportEvent.ComputeFov event) {
        if (!event.usedConfiguredFov()) return;
        var shot = shot(event.getCamera());
        if (shot != null) event.setFOV(Mth.lerp((double) shot.blend(), shot.fov(), event.getFOV()));
    }

    static void interrupt() { if (current != null && !current.preview) clear(); }
    static void clear() {
        if (current != null) {
            current.releaseStage();
            current = null;
        }
    }

    static void tickIntro(Minecraft mc) {
        Film film = current;
        if (film == null) return;
        if (film.owner != mc.player || !film.owner.isAlive() || film.owner.hurtTime > film.hurt || film.ended()
                || film.handoff != null && !AwakeningHandoff.available(mc, film.owner, mc.gameRenderer.getMainCamera())
                || mc.screen != film.screen && (film.preview || film.started != 0)) clear();
        else {
            film.hurt = film.owner.hurtTime;
            if (!film.virtual()) film.releaseStage();
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void drawIntro(RenderGuiEvent.Post event) {
        if (current != null && current.screen == null && Minecraft.getInstance().screen == null)
            draw(event.getGuiGraphics());
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void drawReplay(ScreenEvent.Render.Pre event) {
        if (owns(event) && draw(event.getGuiGraphics())) event.setCanceled(true);
    }

    private static boolean draw(GuiGraphics gui) {
        Film film = current;
        if (film.owner != Minecraft.getInstance().player || film.ended() || !AwakeningTheatre.ready(film.route)) {
            clear();
            return false;
        }
        double age = film.age();
        if (age >= film.duration) {
            film.releaseStage();
            return false;
        }
        gui.flush();
        AwakeningTheatre.render(film.owner, film.route, film.score.filmRow(age, film.preview),
                !LayoutPrefs.enabled("hide_awakening_water"), 1f);
        // Resource upload on the first frame must not consume the opening shot.
        if (film.started == 0) film.started = System.nanoTime();
        return true;
    }

    private static boolean owns(ScreenEvent event) {
        return current != null && current.preview && event.getScreen() == current.screen;
    }

    @SubscribeEvent public static void skipReplay(ScreenEvent.KeyPressed.Pre event) {
        if (owns(event)) { clear(); event.setCanceled(true); }
    }
    @SubscribeEvent public static void clickReplay(ScreenEvent.MouseButtonPressed.Pre event) {
        if (owns(event)) { clear(); event.setCanceled(true); }
    }
    @SubscribeEvent public static void scrollReplay(ScreenEvent.MouseScrolled.Pre event) {
        if (owns(event)) event.setCanceled(true);
    }
    @SubscribeEvent public static void mouseIntro(InputEvent.MouseButton.Pre event) {
        if (event.getAction() == GLFW.GLFW_PRESS && current != null && current.screen == null) clear();
    }
    @SubscribeEvent public static void keyIntro(InputEvent.Key event) {
        if (current == null || current.screen != null || event.getAction() != GLFW.GLFW_PRESS) return;
        int key = event.getKey(), scan = event.getScanCode();
        if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_SPACE || key == GLFW.GLFW_KEY_N
                || OmniInput.wheelKey(key, scan) || action("primary", key, scan) || action("secondary", key, scan)) clear();
    }
    private static boolean action(String id, int key, int scan) {
        var binding = OmniInput.binding(id);
        return binding != null && binding.matches(key, scan);
    }

    private static final class Film {
        final LocalPlayer owner;
        final Screen screen;
        final StudyPath route;
        final boolean preview;
        final long created = System.nanoTime();
        final AwakeningScore score;
        final AwakeningHandoff handoff;
        final double duration, end;
        int hurt;
        long started;
        boolean released;

        Film(LocalPlayer owner, Screen screen, StudyPath route, boolean preview) {
            this.owner = owner;
            this.screen = screen;
            this.route = route;
            this.preview = preview;
            hurt = owner.hurtTime;
            score = AwakeningScore.get(route);
            handoff = preview ? null : AwakeningHandoff.prepare(owner, score);
            duration = score.seconds(preview);
            end = duration + (handoff == null ? 0 : score.returnSeconds());
        }

        double age() { return started == 0 ? 0 : (System.nanoTime() - started) / 1e9; }
        boolean virtual() { return !released && age() < duration; }
        boolean ended() {
            return started == 0 ? System.nanoTime() - created > 1_000_000_000L : age() >= end;
        }

        void releaseStage() {
            if (released) return;
            released = true;
            AwakeningTheatre.release();
            if (!preview) AwakeningPresentation.returned(owner);
        }
    }
}
