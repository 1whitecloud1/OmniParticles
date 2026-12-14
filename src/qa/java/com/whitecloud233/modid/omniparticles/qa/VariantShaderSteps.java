package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.elements.Element;
import com.whitecloud233.modid.omniparticles.elements.ElementLoadout;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import com.whitecloud233.modid.omniparticles.forms.PuddleFlow;
import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxRenderer;
import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxWire;
import com.whitecloud233.modid.omniparticles.variants.PuddleVariantVisuals;
import com.whitecloud233.modid.omniparticles.variants.VariantVisuals;
import com.whitecloud233.modid.omniparticles.variants.VariantVisuals.Motif;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicIntegerArray;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Dev-only authored-shader coverage in the running integrated client. These
 * are controlled GPU draws, not simulated completions of 54 fights. */
public final class VariantShaderSteps {
    private static final Logger LOG=LoggerFactory.getLogger("OmniNativeQA");
    private static final int START=20, WINDOW=32;
    private static final float RADIUS=3;
    private static final float POWER=1;
    private static final Vec3 DELTA=new Vec3(2,.7,.8);
    private static final List<Fixture> CASES=plan();
    private static final AtomicIntegerArray SENT=new AtomicIntegerArray(CASES.size());
    private static long before;
    private static int passed, shaderLinks;
    private static boolean transforms, canceled;
    private static Pixels clean;
    private static Vec3 aim;
    private VariantShaderSteps() {}

    private record Pixels(int width,int height,int[] rgb) {}
    private record Fixture(String key,int mode,float param,Element coat,Motif motif,boolean aimed,Vec3 delta) {}
    private static List<Fixture> plan() {
        var rows=new ArrayList<Fixture>();
        for (var motif : Motif.values()) {
            Element recipe = switch (motif) {
                case GEYSER_PILLAR, WHIP_SLASH, THERMAL_FLASH -> Element.STEAM;
                case CHAIN_ARC -> Element.STORM;
                case ELASTIC_WAVE, SAND_SURGE -> Element.PULSE;
                case SPORE_BLOOM, LOTUS_LANTERN -> Element.LANTERN;
                case HYDRO_VORTEX -> Element.WATER;
                case CRYSTAL_CHIME, PRISM_TALISMAN, SHELL_VENT -> Element.AMBER;
            };
            boolean aimed = motif==Motif.CHAIN_ARC || motif==Motif.HYDRO_VORTEX || motif==Motif.WHIP_SLASH || motif==Motif.SAND_SURGE;
            rows.add(new Fixture(motif.name(),7,4,recipe,motif,aimed,aimed ? DELTA : null));
        }
        for (var recipe : Element.values()) {
            if (recipe==Element.PULSE) continue;
            rows.add(new Fixture("SAND_SURGE_"+recipe.id(),7,4,recipe,Motif.SAND_SURGE,true,new Vec3(-2,.45,1.4)));
        }
        for (var mode : new int[]{13,14,15}) {
            int n = mode==13 ? 2 : mode==14 ? 3 : 4;
            for (int j=0;j<n;j++) rows.add(new Fixture("OBJECT_"+mode+"_"+j,mode,j,null,null,false,null));
        }
        for (var recipe : Element.values()) rows.add(new Fixture("PUDDLE_"+recipe.id(),16,0,recipe,null,false,null));
        return List.copyOf(rows);
    }

    public static void step(Minecraft mc,int tick) {
        if (tick==0) {
            passed=0; shaderLinks=0; transforms=false; canceled=false;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            run(mc,player-> {
                ElementLoadout.clear(player);
                if (!Forms.select(player,"human")) MorphSessions.transition(player,"native",1,"");
                player.connection.teleport(player.getX(),player.getY(),player.getZ(),0,10);
                aim=player.position().add(-.4,.45,7.2);
            });
            return;
        }
        if (tick==8) {
            transforms=encoderCheck() && proxyCheck();
            LOG.info("OMNI_QA_VARIANT_SHADER_ABI sourceMode7={} transforms={} noGameplayBypass=true",
                    VariantVisuals.MODE==7,transforms);
            return;
        }
        int age=tick-START;
        if (age<0) return;
        int index=age/WINDOW, within=age%WINDOW;
        if (index>=CASES.size()) {
            if (within==4) {
                canceled=BedrockFxRenderer.activeCount(13)+BedrockFxRenderer.activeCount(14)
                        +BedrockFxRenderer.activeCount(15)+BedrockFxRenderer.activeCount(16)==0;
                LOG.info("OMNI_QA_VARIANT_SHADERS sourceFamilies passes={}/{} linked={} ABI={} tracksExpired={} mode7={} objectStyles=9 puddles=6",
                        passed,CASES.size(),shaderLinks>0,transforms,canceled,17);
            }
            return;
        }
        var row=CASES.get(index);
        if (within==0) {
            if (BedrockFxRenderer.ready()) shaderLinks++;
            before=BedrockFxRenderer.drawnCount(row.mode);
            clean=probe(mc);
            run(mc,p->{
                if (aim==null) aim=p.position().add(0,.45,7.2);
                SENT.set(index,send(p,row,index) ? 1 : -1);
            });
        }
        if (within==sampleAt(row)) {
            long drawn=BedrockFxRenderer.drawnCount(row.mode)-before;
            double sample=BedrockFxRenderer.lastAge(row.mode);
            int raster=delta(clean,probe(mc));
            boolean ok=SENT.get(index)==1 && drawn>0 && sample>=0 && BedrockFxRenderer.ready() && raster>=5;
            if(ok) passed++;
            LOG.info("OMNI_QA_VARIANT_SHADER index={} {} mode={} ok={} actualDraws={} age={} rasterChangedSamples={} data={}",
                    index,row.key,row.mode,ok,drawn,sample,raster,metadata(row));
        }
        if (within==20 && row.mode>=13) run(mc,p->BedrockFxWire.stop(p,0x5200+index));
    }

    private static int sampleAt(Fixture f) {
        return f.motif==null ? 12 : Math.min(12,Math.round(f.motif.seconds()*13));
    }

    public static boolean captureAt(int tick) {
        int age=tick-START;
        if (age<0 || age/WINDOW>=CASES.size()) return false;
        return age%WINDOW==sampleAt(CASES.get(age/WINDOW));
    }

    private static boolean send(ServerPlayer p,Fixture f,int index) {
        if (f.motif!=null) return VariantVisuals.burst(p,f.coat,f.motif,aim, f.delta==null ? null : aim.add(f.delta),RADIUS,POWER,f.aimed);
        if (f.mode==16) {
            BlockPos anchor=BlockPos.containing(aim);
            var sample=PuddleVariantVisuals.encode(anchor,puddle(anchor),f.coat);
            return BedrockFxWire.track(p,0x5200+index,f.mode,sample.parameter(),Vec3.atBottomCenterOf(anchor),
                    sample.a(),sample.b(),sample.c(),1.05f,true);
        }
        float[] a=f.mode==13 ? new float[]{-17,-3,-4,16} : new float[]{0,0,0,40};
        float[] b=f.mode==13 ? new float[]{17,3,4,0} : new float[4];
        return BedrockFxWire.track(p,0x5200+index,f.mode,f.param,aim,a,b,new float[4],1.05f,true);
    }

    private static List<PuddleFlow.Cell> puddle(BlockPos anchor) {
        var cells=new ArrayList<PuddleFlow.Cell>();
        for (int i=-2;i<=2;i++) for (int j=-2;j<=2;j++) if(i*i+j*j<=5)
            cells.add(new PuddleFlow.Cell(anchor.offset(i,0,j),Math.max(Math.abs(i),Math.abs(j))*2,0));
        return cells;
    }

    private static String metadata(Fixture f) {
        var origin=Vec3.ZERO;
        if (f.motif!=null) {
            var x=VariantVisuals.encode(f.coat,f.motif,origin,f.delta,1,RADIUS,POWER,f.aimed);
            return Arrays.toString(x.a())+" "+Arrays.toString(x.b())+" "+Arrays.toString(x.c());
        }
        if (f.mode==16) {
            var x=PuddleVariantVisuals.encode(BlockPos.ZERO,puddle(BlockPos.ZERO),f.coat);
            return x.parameter()+" "+Arrays.toString(x.a())+" "+Arrays.toString(x.b())+" "+Arrays.toString(x.c());
        }
        return "style="+f.param;
    }

    private static boolean encoderCheck() {
        var src=new Vec3(9,11,13);
        var v=VariantVisuals.encode(Element.STORM,Motif.CHAIN_ARC,src,src.add(-1,2,3),2,6.1,1.4,true);
        var w=VariantVisuals.encode(Element.AMBER,Motif.CRYSTAL_CHIME,Vec3.ZERO,null,1,.01,-2,true);
        var one=new PuddleFlow.Cell(BlockPos.ZERO,0,0);
        var pool=PuddleVariantVisuals.encode(BlockPos.ZERO,List.of(one),Element.STORM);
        var top=new PuddleFlow.Cell(BlockPos.ZERO.above(),8,0);
        return Arrays.equals(v.a(),new float[]{-16,32,-48,192})
                && Arrays.equals(v.b(),new float[]{1,.65f,1,1}) && Arrays.equals(v.c(),new float[]{2,0,0,0})
                && w.a()[3]==4 && w.b()[2]==0 && w.b()[3]==0
                && pool.parameter()==2 && pool.a()[0]==7345193f && pool.a()[1]==pool.a()[0] && pool.a()[2]==0
                && PuddleVariantVisuals.encode(BlockPos.ZERO,List.of(one,top),Element.WATER)==null;
    }

    /** Validate the same Java raw-model matrix used for actual native drawing
     * with the exact original CPU packing and variantModel axis math. */
    private static boolean proxyCheck() {
        var cue = new Vec3(5,2,-8);
        var endpoints = List.of(new Vec3(2,1,2),new Vec3(-2,-1,-2),new Vec3(0,2,0),new Vec3(0,-2,0),new Vec3(.1,-.06,0));
        var plain = BedrockFxRenderer.proxyMatrix(7);
        var tether = BedrockFxRenderer.proxyMatrix(13);
        var axisX = new Vector3f(plain.m00(),plain.m01(),plain.m02()).normalize();
        var axisY = new Vector3f(plain.m10(),plain.m11(),plain.m12()).normalize();
        var axisZ = new Vector3f(plain.m20(),plain.m21(),plain.m22()).normalize();
        for (var delta : endpoints) {
            var sampled = VariantVisuals.encode(Element.STORM,Motif.CHAIN_ARC,cue,cue.add(delta),1,3,1,true);
            var a=sampled.a();
            var worldToPeak=new Vector3f(a[0],a[1],-a[2]);
            float x=worldToPeak.dot(axisX)*-1;
            float y=worldToPeak.dot(axisY)*-1;
            float z=worldToPeak.dot(axisZ);
            if (!projects(plain,new Vector3f(x,y,z),delta)) return false;
            // fx.py rope_offset: an independently signed (−X,+Y,−Z) packed point.
            if (!projects(tether,new Vector3f((float)(-16*delta.x),(float)(16*delta.y),(float)(-16*delta.z)),delta)) return false;
        }
        return true;
    }

    private static boolean projects(Matrix4f m,Vector3f v,Vec3 expected) {
        var actual = m.transform(new Vector4f(-v.x,24-v.y,v.z,1));
        return new Vec3(actual.x,actual.y,actual.z).distanceToSqr(expected)<1e-8;
    }

    private static Pixels probe(Minecraft mc) {
        try (var img=Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            int w=img.getWidth(),h=img.getHeight();
            int xStart=w/8,xEnd=w*7/8,yStart=h/8,yEnd=h*3/4;
            int n=0;
            int[] rgb=new int[((xEnd-xStart+1)/2)*((yEnd-yStart+1)/2)];
            for (int y=yStart;y<yEnd;y+=2) for (int x=xStart;x<xEnd;x+=2)
                rgb[n++]=img.getPixelRGBA(x,y);
            return new Pixels(w,h,rgb);
        }
    }

    private static int delta(Pixels a,Pixels b) {
        if (a==null || a.width!=b.width || a.height!=b.height || a.rgb.length!=b.rgb.length) return -1;
        int changed=0;
        for (int i=0;i<a.rgb.length;i++) {
            int x=a.rgb[i], y=b.rgb[i];
            if (Math.abs((x&255)-(y&255))>14
                    || Math.abs((x>>8&255)-(y>>8&255))>14
                    || Math.abs((x>>16&255)-(y>>16&255))>14) changed++;
        }
        return changed;
    }

    private static void run(Minecraft mc,java.util.function.Consumer<ServerPlayer> fn) {
        var server=mc.getSingleplayerServer();
        var id=mc.player.getUUID();
        server.execute(()-> {
            var p=server.getPlayerList().getPlayer(id);
            if (p!=null) fn.accept(p);
        });
    }
}
