package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.render.BodyCoatRenderer;
import com.whitecloud233.modid.omniparticles.client.render.FirstPersonGrains;
import com.whitecloud233.modid.omniparticles.client.render.MorphRenderer;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.opengl.GL20;
import org.slf4j.LoggerFactory;

/** NativeQaDriver guards an isolated disposable Survival world. Read back the actual linked
 * shader's last uploaded uniforms; the offscreen regression independently tests their effect. */
public final class VanillaPoseSteps {
    private static final org.slf4j.Logger LOG = LoggerFactory.getLogger("OmniPoseQA");
    private static final Set<String> PASSED = new LinkedHashSet<>();
    private static final Set<String> REQUIRED = Set.of("neutral","main","off","released","crouch",
            "shield","draw","head","first","reset");
    private static CameraType camera;
    private static boolean shift, use;
    private static long lastDraw;

    private VanillaPoseSteps() {}

    private static void slot(Minecraft mc, int n) {
        mc.player.getInventory().selected = n;
        mc.player.connection.send(new ServerboundSetCarriedItemPacket(n));
    }

    private static void use(Minecraft mc, boolean down) {
        mc.options.keyUse.setDown(down);
        if (down) mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
        else if (mc.player.isUsingItem()) mc.gameMode.releaseUsingItem(mc.player);
    }

    private static void pass(Minecraft mc, int tick, String name, boolean ok) {
        if (!ok || !PASSED.add(name)) return;
        String world = mc.getSingleplayerServer().getWorldData().getLevelName();
        LOG.info("OMNI_VANILLA_POSE pass={} tick={} swing={} used={} main={} model={}", name, tick,
                mc.player.swingingArm, mc.player.getUseItem(), mc.player.getMainArm(), mc.player.getSkin().model().id());
        Screenshot.grab(mc.gameDirectory,world + "-pose-" + name + ".png",mc.getMainRenderTarget(),
                text -> LOG.info("OMNI_VANILLA_FRAME {}",text.getString()));
    }

    private static float[] uniform(int program,String name) {
        int location = GL20.glGetUniformLocation(program,name);
        if (location < 0) throw new IllegalStateException("Missing joint uniform: " + name);
        float[] out = new float[16];
        GL20.glGetUniformfv(program,location,out);
        return out;
    }

    private static void sample(Minecraft mc, int tick) throws ReflectiveOperationException {
        var p = mc.player;
        if (tick >= 149 && tick < 161) {
            pass(mc,tick,"first",tick >= 153 && p.swinging && p.getMainHandItem().isEmpty()
                    && mc.options.getCameraType().isFirstPerson() && FirstPersonGrains.drewRecently(p));
            return;
        }
        long draws = MorphRenderer.bodyShaderDraws(p);
        if (draws<=lastDraw || !BodyCoatRenderer.linked()) return;
        lastDraw=draws;
        var field = BodyCoatRenderer.class.getDeclaredField("shader");
        field.setAccessible(true);
        int program = ((ShaderInstance)field.get(null)).getId();
        float[] active = uniform(program,"BodyJoints");
        String form = ClientMorphs.current(p).form();
        if (tick>=168 && form.equals("cube")) {
            pass(mc,tick,"reset",active[0]+active[1]+active[2]==0f && uniform(program,"BodyTo")[0]==2f);
            return;
        }
        if (!form.equals("human") || uniform(program,"BodyTo")[0]!=1f || uniform(program,"BodyPath")[3]<.999f) return;
        boolean mainRight = p.getMainArm() == HumanoidArm.RIGHT;
        var main = uniform(program,mainRight ? "BodyArmPoseR":"BodyArmPoseL");
        var off = uniform(program,mainRight ? "BodyArmPoseL":"BodyArmPoseR");
        boolean arms = active[1]>.5f, empty=p.getMainHandItem().isEmpty() && p.getOffhandItem().isEmpty();
        if (tick>=32 && tick<38) pass(mc,tick,"neutral",empty && !arms);
        if (tick>38 && tick<49) pass(mc,tick,"main",empty && arms && main[6]>.45f && main[6]>off[6]+.25f);
        if (tick>51 && tick<61) pass(mc,tick,"off",empty && arms && off[6]>.45f && off[6]>main[6]+.25f);
        if (tick>=61 && tick<66) pass(mc,tick,"released",empty && !p.swinging && !arms);
        if (tick>66 && tick<77) pass(mc,tick,"crouch",p.isCrouching() && active[2]>.5f
                && Math.abs(uniform(program,"BodyTorsoPose")[6])>.2f && Math.abs(uniform(program,"BodyLegPoseL")[14])>1);
        if (tick>=91 && tick<101) pass(mc,tick,"shield",p.isBlocking() && arms && p.getUseItem().is(Items.SHIELD) && main[6]>.5f);
        if (tick>=117 && tick<128) pass(mc,tick,"draw",p.isUsingItem() && arms && p.getUseItem().is(Items.BOW)
                && main[6]>.6f && off[6]>.6f);
        if (tick>=141 && tick<149) pass(mc,tick,"head",empty && active[0]>.5f && Math.abs(uniform(program,"BodyHeadPose")[6])>.35f);
    }

    public static void step(Minecraft mc, int tick) throws ReflectiveOperationException {
        var p=mc.player;
        switch(tick) {
            case 0 -> {
                camera=mc.options.getCameraType(); shift=mc.options.keyShift.isDown(); use=mc.options.keyUse.isDown();
                mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                mc.options.keyShift.setDown(false); use(mc,false);
                PASSED.clear(); lastDraw=MorphRenderer.bodyShaderDraws(p);
                OmniInput.send("restore","",Phase.TAP);
                var server=mc.getSingleplayerServer(); var id=p.getUUID();
                server.execute(()->{
                    var player=server.getPlayerList().getPlayer(id);
                    if(player==null) return;
                    var inv=player.getInventory();
                    inv.clearContent();
                    inv.selected=8;
                    inv.setItem(0,new ItemStack(Items.SHIELD));
                    inv.setItem(1,new ItemStack(Items.BOW));
                    inv.setItem(9,new ItemStack(Items.ARROW,8));
                    player.inventoryMenu.broadcastChanges();
                    player.connection.teleport(player.getX(),player.getY(),player.getZ(),0f,0f);
                });
            }
            case 5 -> slot(mc,8);
            case 9 -> OmniInput.send("select_base_form","human",Phase.TAP);
            case 38 -> p.swing(InteractionHand.MAIN_HAND);
            case 51 -> p.swing(InteractionHand.OFF_HAND);
            case 66 -> mc.options.keyShift.setDown(true);
            case 77 -> mc.options.keyShift.setDown(false);
            case 80 -> slot(mc,0);
            case 84,111 -> use(mc,true);
            case 101,128 -> use(mc,false);
            case 106 -> slot(mc,1);
            case 132 -> slot(mc,8);
            case 137 -> p.setXRot(34f);
            case 149 -> { p.setXRot(0f); mc.options.setCameraType(CameraType.FIRST_PERSON); }
            case 152 -> p.swing(InteractionHand.MAIN_HAND);
            case 161 -> {
                mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                OmniInput.send("select_base_form","cube",Phase.TAP);
            }
            case 179 -> {
                var missing=new java.util.TreeSet<>(REQUIRED);
                missing.removeAll(PASSED);
                LOG.info("OMNI_VANILLA_POSE_RESULT passed={}/{} missing={} glReadback=true",PASSED.size(),REQUIRED.size(),missing);
                use(mc,false);mc.options.keyUse.setDown(use);mc.options.keyShift.setDown(shift);
                mc.options.setCameraType(camera);OmniInput.send("restore","",Phase.TAP);
            }
        }
        if (tick>=32 && tick<179) sample(mc,tick);
    }
}
