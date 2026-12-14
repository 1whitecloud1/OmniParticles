package com.whitecloud233.modid.omniparticles.client.render;

import com.whitecloud233.modid.omniparticles.render.bedrock.BodyFxFrame;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.logging.LogUtils;
import com.whitecloud233.modid.omniparticles.Omniparticles;
import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.elements.client.ElementPalette;
import com.whitecloud233.modid.omniparticles.form.MorphState;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import com.whitecloud233.modid.omniparticles.body.ArmorAppearance;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.opengl.GL20;

/** The authored ordinary proxy for both intrinsic body families. No CPU tint or FX simulation. */
@net.neoforged.fml.common.EventBusSubscriber(modid=Omniparticles.MODID,value=Dist.CLIENT)
public final class BodyCoatRenderer {
    private static final ResourceLocation PROGRAM=ResourceLocation.fromNamespaceAndPath(Omniparticles.MODID,"morph_body");
    private static final Map<AbstractClientPlayer,BodyCoatTimeline> TIMELINES=new WeakHashMap<>();
    private static final Set<String> WITNESSES=new LinkedHashSet<>();
    private static final Set<String> FORMS=Set.copyOf(com.whitecloud233.modid.omniparticles.forms.BaseForm.IDS);
    private static final int DEFAULT_STORM_TINT=0x97b;
    private static ShaderInstance shader;
    private static net.minecraft.world.level.Level clockLevel;
    private static double clockEpoch;
    private static final Map<AbstractClientPlayer,Float> LAST_BODY_TIME=new WeakHashMap<>();
    private static float sessionTime(AbstractClientPlayer p,double now) {
        if(clockLevel!=p.level()){clockLevel=p.level();clockEpoch=now;}
        return (float)Math.max(0,now-clockEpoch);
    }

    private BodyCoatRenderer() {}

    public static boolean linked() {return shader!=null;}

    @net.neoforged.fml.common.EventBusSubscriber(modid=Omniparticles.MODID,value=Dist.CLIENT)
    // Forge 1.20.1's generated ASM wrapper key uses the listener's simple name.
    // Other renderers have nested Registration.shaders; unique method AND class names
    // prevent the attached-organ listener being generated twice in place of this one.
    public static final class IntrinsicBodyRegistration {
        @SubscribeEvent public static void registerIntrinsicBodyDrawRoutes(FMLClientSetupEvent event) {
            event.enqueueWork(() -> FORMS.forEach(form -> MorphRenderer.registerBodyShader(form,BodyCoatRenderer::draw)));
        }

        @SubscribeEvent public static void registerIntrinsicBodyProgram(RegisterShadersEvent event) {
            shader=null;
            try {
                var compiled=new ShaderInstance(event.getResourceProvider(),PROGRAM,DefaultVertexFormat.POSITION_TEX);
                event.registerShader(compiled,value -> {
                    if(GL20.glGetProgrami(value.getId(),GL20.GL_LINK_STATUS)==GL11.GL_TRUE) shader=value;
                    LogUtils.getLogger().info("OMNI_BODY_PROGRAM linked={}",shader!=null);
                });
            } catch(java.io.IOException|RuntimeException error) {
                LogUtils.getLogger().error("OMNI_BODY_PROGRAM linked=false",error);
            }
        }
    }

    private static BodyCoatTimeline.End end(AbstractClientPlayer p,MorphState state,float size) {
        int tile=0,form;
        switch(state.form()) {
            case "native" -> form=0;
            case "human" -> form=1;
            case "swarm" -> form=3;
            case "cube" -> {form=2;tile=state.style().equals("braced")?18:0;}
            default -> {tile=BodyCoatProfiles.tile(state);if(tile<0)return null;form=2;}
        }
        return new BodyCoatTimeline.End(state.form(),form,tile,size,state.scale());
    }

    /** One request per applied server descriptor, even in first person/offscreen. A first
     * tracking snapshot is already settled, while a normal 0 -> 1 request actually travels. */
    public static void observe(AbstractClientPlayer p,MorphState before,MorphState after) {
        var next=end(p,after,Forms.effectiveScale(p,after));
        if(next==null){TIMELINES.remove(p);return;}
        double now=p.level().getGameTime()/20.;
        var timeline=TIMELINES.get(p);
        var old=before==null?null:end(p,before,Forms.effectiveScale(p,before));
        if(before==null || timeline==null || old==null) {
            timeline=new BodyCoatTimeline();
            timeline.first(old!=null?old:next,now);
            TIMELINES.put(p,timeline);
        }
        if(old!=null)timeline.request(next,now);
    }

    /** Keep the outgoing grains until the normal body has actually been reconstructed. */
    public static boolean drawNativeReturn(RenderPlayerEvent.Pre event,AbstractClientPlayer p) {
        var time=TIMELINES.get(p);
        if(time==null||!p.isAlive()||shader==null)return false;
        double now=(p.level().getGameTime()+event.getPartialTick())/20.;
        var frame=time.sample(end(p,MorphState.DEFAULT,1),now);
        if(!frame.moving())return false;
        return draw(event,MorphState.DEFAULT);
    }

    public record TravelSample(int from,int to,int fromTile,int toTile,float phase,boolean stance,int force,float fall,float impact) {}
    private static final Map<AbstractClientPlayer,TravelSample> PROBES=new WeakHashMap<>();
    public static TravelSample travelSample(AbstractClientPlayer p){return PROBES.get(p);}

    // Optional native test: only the authored body (not organ layers or detached FX)
    // is queried. 1..4 select moving grains; 5..8 select still-visible donor cells.
    public record FlowSample(long serial,int loans,int mode,int fragments) {}
    private static long flowSerial;
    private static int flowProbe;
    private static FlowSample flowSample;
    public static FlowSample flowSample(){return flowSample;}
    public static void probeFlow(int mode){
        if(Boolean.getBoolean("omniparticles.nativeQa")&&mode>=0&&mode<=10)flowProbe=mode;
    }

    static BodyCoatTimeline.Frame renderTimeline(AbstractClientPlayer p,MorphState visual,int form,int tile,float pt) {
        var endpoint=new BodyCoatTimeline.End(visual.form(),form,tile,visual.scale(),ClientMorphs.current(p).scale());
        double now=(p.level().getGameTime()+pt)/20.;
        return TIMELINES.computeIfAbsent(p,ignored->new BodyCoatTimeline()).sample(endpoint,now);
    }

    private static boolean draw(RenderPlayerEvent.Pre event,MorphState visual) {
        // The spread footprint has replaced the mobile body; omit its second proxy.
        if (visual.form().equals("puddle") && visual.style().equals("spread")
                && com.whitecloud233.modid.omniparticles.forms.client.PuddleDraw.liveFootprint(event.getEntity())) return true;
        if(shader==null || !(event.getEntity() instanceof AbstractClientPlayer p)) return false;
        var state=ClientMorphs.current(p);
        if(state.style().equals("squeeze") && ClientPassage.active(p))return true; // exactly one displaced world proxy
        if(state.style().equals("surf")||p.isPassenger()||p.isFallFlying()||p.isSleeping()) return false;
        float pt=event.getPartialTick(), sz=visual.scale();
        var gear=CombatAppearance.look(p);
        // Unrelated claims and wounds still require their already-masked body, never
        // repaint them while equipping. A normal human wing wearer is not a wound.
        if(gear!=null && (gear.camouflaged() ||
            (!CoreLoanBody.active(gear)||!visual.form().equals("human"))
            &&gear.hidden().cardinality()!=gear.wingCells()+gear.haloCells()+gear.clawCells()
            || gear.wingOn()&&!AttachedOrganRenderer.ready(0)
            || gear.haloOn()&&!AttachedOrganRenderer.ready(1)
            || gear.clawOn()&&!AttachedOrganRenderer.ready(2))) return false;
        int loans=AttachedOrganRenderer.bodyLoans(p,gear,pt);
        int form,tile;
        float yaw=Mth.rotLerp(pt,p.yBodyRotO,p.yBodyRot);
        var profile=BodyCoatProfiles.resolve(p,visual,pt);
        switch(visual.form()) {
            case "native" -> {form=0;tile=0;}
            case "human" -> {form=1;tile=0;}
            case "cube" -> {form=2;tile=visual.style().equals("braced")?18:0;}
            case "swarm" -> {form=3;tile=0;}
            default -> {
                if(profile==null) return false;
                form=2;tile=profile.tile();yaw=profile.yaw();
            }
        }
        var motion=BodyCoatMotion.sample(p,yaw,pt,sz);
        float speed=motion.speed(),stride=motion.stride(),fall=form==1?motion.fall():0;
        float x=motion.lateral(),z=motion.forward(),land=form==1?motion.impact():-1;
        float ax=motion.slideX(),az=motion.slideZ();
        if(profile!=null && visual.form().equals("ribbon")) {
            land=profile.impact();
            ax=profile.anchorX();az=profile.anchorZ();
        }
        double now=(p.level().getGameTime()+pt)/20.;
        float authoredTime=sessionTime(p,now);
        var frame=renderTimeline(p,visual,form,tile,pt);
        int coat=ElementPalette.coatCode(p);
        boolean compressed=Forms.growthCompressed(p);
        int stage=state.scale()!=1?0:sz>=3.19f?4:sz>=2.49f?3:sz>=1.79f?2:sz>1.001f||compressed?1:0;
        int growth=stage+(compressed&&stage>0?8:0);

        var impulse=frame.from().form()>=1&&frame.to().form()>=1&&frame.from().form()<=3&&frame.to().form()<=3 ?
                BodyEnvironmentForces.frame(p,yaw,pt,sz):null;
        boolean forced=impulse!=null&&impulse.kind()!=0;
        float authoredStride=forced?(float)((Math.round(stride*256/(2*Math.PI))%256)*(2*Math.PI)/256):stride;
        var pilot=WingPilotPose.body(p,visual,pt,yaw,motion);
        var pose = form == 1 ? VanillaBodyPose.capture(event,p,pilot[0] <= 0f) : null;
        var model=pose == null || pilot[0] > 0f ? BodyCoatGeometry.modelFromRaw(yaw) : pose.bodyMatrix();
        var view=ActorView.fromEntityPose(event.getPoseStack().last().pose()).mul(model);
        var proj=new Matrix4f(RenderSystem.getProjectionMatrix());
        int packed=event.getPackedLight();
        float anchorX=ax,anchorZ=az,impact=land;
        var fog=BodyFxFrame.fog();
        BodyFxFrame.world(() -> {
            clearTransit();
            VanillaBodyPose.bind(shader,pose);
            CoreLoanBody.bind(shader,p,gear,coat);
            setEndpoint("BodyFrom",frame.from());
            setEndpoint("BodyTo",frame.to());
            shader.safeGetUniform("BodyMotion").set(authoredTime,speed,authoredStride,fall);
            shader.safeGetUniform("BodyPath").set(x,z,impact,frame.phase());
            shader.safeGetUniform("BodyAnchors").set(anchorX,anchorZ,coat,0);
            shader.safeGetUniform("BodyStyle").set(frame.stance()?1f:0f,growth,DEFAULT_STORM_TINT*4097,(float)loans);
            shader.safeGetUniform("BodyPilot").set(pilot);
            shader.safeGetUniform("BodyArmor").set(armor(p,EquipmentSlot.HEAD),armor(p,EquipmentSlot.CHEST),
                    armor(p,EquipmentSlot.LEGS),armor(p,EquipmentSlot.FEET));
            shader.safeGetUniform("BodyLightUv").set((float)LightTexture.block(packed),(float)LightTexture.sky(packed));
            shader.safeGetUniform("BodyLight").set(-1f,1f,fog.start(),fog.end());
            shader.safeGetUniform("BodyFog").set(fog.color());
            shader.safeGetUniform("BodyForceData").set(forced?(float)impulse.kind():0f,forced?impulse.time():0f,
                    forced?impulse.power():0f,forced?impulse.reach():0f);
            shader.safeGetUniform("BodyForceDirection").set((forced?impulse.direction():Vec3.ZERO).toVector3f());
            shader.safeGetUniform("WORLD").set(model);
            shader.safeGetUniform("WORLDVIEW").set(view);
            shader.safeGetUniform("WORLDVIEWPROJ").set(new Matrix4f(proj).mul(view));
            shader.safeGetUniform("PROJ").set(proj);
            drawMesh(p,view,proj,loans);
        });
        WingPilotPose.afterDraw(p,pilot);
        if(Boolean.getBoolean("omniparticles.nativeQa"))LAST_BODY_TIME.put(p,authoredTime);
        if(Boolean.getBoolean("omniparticles.nativeQa"))
            PROBES.put(p,new TravelSample(frame.from().form(),frame.to().form(),frame.from().tile(),frame.to().tile(),frame.phase(),frame.stance(),forced?impulse.kind():0,fall,land));
        if(pose != null) HumanGrains.drawHeldItems(event,frame.moving() ? sz : frame.to().size(),p,pose);
        if(Boolean.getBoolean("omniparticles.nativeQa") &&
                WITNESSES.add(visual.form()+"/"+visual.style()+"/"+coat)) {
            LogUtils.getLogger().info("OMNI_BODY_SHADER_DRAW form={} tile={} coat={} level=0 cells={} projected=true phase={} scale={}",
                    visual.form(),tile,coat,BodyCoatGeometry.CELLS,frame.phase(),sz);
        }
        return true;
    }

    private static void clearTransit(){
        shader.safeGetUniform("BodyTransitMode").set(0f);
        shader.safeGetUniform("BodyFlight").set(0f,0f,0f,0f);
        shader.safeGetUniform("BodyFlowProbe").set(0f);
        shader.safeGetUniform("BodyGate").set(0f,0f,0f,0f);
    }

    /** Actual authoritative transfer held in world space, not a cosmetic trail on a second body.
     * worldViewAtOrigin includes the moving proxy origin; model axes and yaw are applied here. */
    public static boolean drawTransit(AbstractClientPlayer player,Matrix4f worldViewAtOrigin,Matrix4f proj,
            float yaw,int packedLight,int form,float scale,float time,int mode,Vec3 routePixels,Vec3 gatePixels,
            float depth,float progress) {
        if(shader==null || mode<60 || mode>62 || (form!=1 && form!=3))return false;
        // Appearance._draw and FlightVisual.uniforms use one clock. Reusing caller's
        // raw levelTime%512 would rotate the first/last swarm frame in an old world.
        float sharedClock=mode==60?0:sessionTime(player,(player.level().getGameTime()+Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false))/20.);
        if(Boolean.getBoolean("omniparticles.nativeQa") && mode!=60 && WITNESSES.add("flightClock:"+mode+":"+form))
            LogUtils.getLogger().info("OMNI_BODY_FLIGHT_CLOCK mode={} form={} callerSec={} actualShaderSec={} previousBodySec={}",
                    mode,form,time,sharedClock,LAST_BODY_TIME.get(player));
        var model=BodyCoatGeometry.modelFromRaw(yaw);
        var view=new Matrix4f(worldViewAtOrigin).mul(model);
        var projection=new Matrix4f(proj);
        var fog=BodyFxFrame.fog();
        BodyFxFrame.world(() -> {
            CoreLoanBody.clear(shader);
            VanillaBodyPose.bind(shader,null);
            shader.safeGetUniform("BodyFrom").set((float)form,0f,scale,0f);
            shader.safeGetUniform("BodyTo").set((float)form,0f,scale,0f);
            shader.safeGetUniform("BodyMotion").set(sharedClock,0f,0f,0f);
            shader.safeGetUniform("BodyPath").set(0f,0f,-1f,1f);
            shader.safeGetUniform("BodyAnchors").set(0f,0f,0f,0f); // FlightVisual.uniforms strips the infusion
            var state=ClientMorphs.current(player);
            boolean compressed=Forms.growthCompressed(player);
            int stage=mode==60||state.scale()!=1?0:scale>=3.19f?4:scale>=2.49f?3:scale>=1.79f?2:scale>1.001f||compressed?1:0;
            shader.safeGetUniform("BodyStyle").set(0f,(float)(stage+(compressed&&stage>0?8:0)),DEFAULT_STORM_TINT*4097f,0f);
            if(mode==60)shader.safeGetUniform("BodyArmor").set(0f,0f,0f,0f);
            else shader.safeGetUniform("BodyArmor").set(armor(player,EquipmentSlot.HEAD),armor(player,EquipmentSlot.CHEST),
                    armor(player,EquipmentSlot.LEGS),armor(player,EquipmentSlot.FEET));
            shader.safeGetUniform("BodyForceData").set(0f,0f,0f,0f);
            shader.safeGetUniform("BodyForceDirection").set(Vec3.ZERO.toVector3f());
            shader.safeGetUniform("BodyTransitMode").set((float)mode);
            shader.safeGetUniform("BodyFlight").set((float)routePixels.x,(float)routePixels.y,(float)routePixels.z,progress);
            shader.safeGetUniform("BodyGate").set((float)gatePixels.x,(float)gatePixels.y,(float)gatePixels.z,depth);
            shader.safeGetUniform("BodyLightUv").set((float)LightTexture.block(packedLight),(float)LightTexture.sky(packedLight));
            shader.safeGetUniform("BodyLight").set(-1f,1f,fog.start(),fog.end());
            shader.safeGetUniform("BodyFog").set(fog.color());
            shader.safeGetUniform("WORLD").set(model);shader.safeGetUniform("WORLDVIEW").set(view);
            shader.safeGetUniform("WORLDVIEWPROJ").set(new Matrix4f(projection).mul(view));shader.safeGetUniform("PROJ").set(projection);
            shader.safeGetUniform("BodyPilot").set(0f,0f,0f,0f);
            shader.safeGetUniform("BodyFlowProbe").set(0f);
            drawMesh(player,view,projection,-1);
        });
        return true;
    }

    private static void setEndpoint(String name,BodyCoatTimeline.End end) {
        shader.safeGetUniform(name).set(end.form(),end.tile(),end.size(),0);
    }

    private static void drawMesh(AbstractClientPlayer player,Matrix4f view,Matrix4f proj,int loans) {
        var mc=Minecraft.getInstance();
        try (var state = WorldDrawState.capture(true, 0, 2)) {
            RenderSystem.enableBlend();
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
            RenderSystem.depthMask(true);
            RenderSystem.disableCull();
            mc.gameRenderer.lightTexture().turnOnLightLayer();
            ArmSkin.of(player).bind(shader);
            RenderSystem.setShaderTexture(0,mc.getTextureManager().getTexture(BodyMaterial.skin(player)).getId());
            var mesh=BodyCoatGeometry.mesh();
            mesh.bind();
            mesh.drawWithShader(view,proj,shader);
            if(loans>=0&&player==mc.player&&flowProbe>0&&Boolean.getBoolean("omniparticles.nativeQa")
                    &&GL15.glGetQueryi(GL15.GL_SAMPLES_PASSED,GL15.GL_CURRENT_QUERY)==0)
                observeFlow(mesh,view,proj,loans);
        }
    }

    private static void observeFlow(VertexBuffer mesh,Matrix4f view,Matrix4f proj,int loans) {
        int mode=flowProbe;
        flowProbe=0;
        try(var stack=MemoryStack.stackPush()){
            var mask=stack.malloc(4);
            GL11.glGetBooleanv(GL11.GL_COLOR_WRITEMASK,mask);
            int query=GL15.glGenQueries();
            RenderSystem.colorMask(false,false,false,false);
            RenderSystem.depthMask(false);
            shader.safeGetUniform("BodyFlowProbe").set((float)mode);
            try {
                GL15.glBeginQuery(GL15.GL_SAMPLES_PASSED,query);
                try { mesh.drawWithShader(view,proj,shader); }
                finally { GL15.glEndQuery(GL15.GL_SAMPLES_PASSED); }
                flowSample=new FlowSample(++flowSerial,loans,mode,GL15.glGetQueryObjecti(query,GL15.GL_QUERY_RESULT));
            } finally {
                GL15.glDeleteQueries(query);
                shader.safeGetUniform("BodyFlowProbe").set(0f);
                RenderSystem.colorMask(mask.get(0)!=0,mask.get(1)!=0,mask.get(2)!=0,mask.get(3)!=0);
            }
        }
    }

    private static float armor(AbstractClientPlayer p,EquipmentSlot slot) {
        if (!(p.getItemBySlot(slot).getItem() instanceof ArmorItem i)) return 0;
        return ArmorAppearance.paletteIndex(i.getMaterial());
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        CoreLoanBody.logout();
        clockLevel=null;
        TIMELINES.clear();WITNESSES.clear();PROBES.clear();LAST_BODY_TIME.clear();
        flowProbe=0;flowSample=null;
    }
}