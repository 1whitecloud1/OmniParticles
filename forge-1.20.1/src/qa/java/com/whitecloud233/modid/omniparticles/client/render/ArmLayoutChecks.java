package com.whitecloud233.modid.omniparticles.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.logging.LogUtils;
import com.whitecloud233.modid.omniparticles.form.GrainBodyLayout;
import com.whitecloud233.modid.omniparticles.form.GrainBodyLayout.Part;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.opengl.*;

/**
 * Isolated render-thread fixture: compare the installed GLSL helpers (not a port of the
 * equations) and the first-person swatches to actual baked vanilla arm and sleeve quads.
 * No skin replacement, profile mutation, world edits, or in-game shader relinking.
 */
public final class ArmLayoutChecks {
    private static final int ROWS=1728*6;
    private static final int[] CPU_FACE={5,4,0,1,2,3};
    private ArmLayoutChecks() {}

    public static int verify() {
        RenderSystem.assertOnRenderThread();
        try {
            int checks=liveBinding();
            String shader="#version 150\nconst vec2 UV_ANIM=vec2(0.);\n"
                    +source("voxel_morph_layout")+source("voxel_morph_grain")
                    +source("voxel_morph_color")+source("java_arm_atlas")+source("java_arm_skin")+"""
                    out vec4 shape;
                    out vec4 swatches;
                    void main() {
                        Grain g;
                        g.id=float(gl_VertexID/6);
                        float face=float(gl_VertexID%6);
                        bodyCell(g.id,g.rest,g.halfSize,g.part,g.localId);
                        vec4 original=vec4(g.rest,g.halfSize.x);
                        vec2 oldUV=skinUV(g.part,face,g.rest);
                        javaArmShape(g);
                        vec2 uv=javaSkinUV(g,face);
                        shape=vec4(g.rest,g.halfSize.x);
                        swatches=vec4(uv,javaSleeveUV(uv));
                        if(g.part!=2. && g.part!=3.)
                            shape=vec4(distance(original,shape),distance(oldUV,uv),swatches.zw);
                        gl_Position=vec4(0.,0.,0.,1.);
                    }
                    """;
            var mc=Minecraft.getInstance();
            try(var feedback=new Feedback()) {
                feedback.link(shader);
                for(boolean slim:new boolean[]{false,true}) {
                    var model=mc.getEntityModels().bakeLayer(slim?ModelLayers.PLAYER_SLIM:ModelLayers.PLAYER);
                    int width=slim?3:4;
                    for(boolean leftSleeve:new boolean[]{true,false}) {
                        float[] data=feedback.run(width,leftSleeve);
                        for(int i=0;i<ROWS;i++) {
                            int id=i/6;
                            if(id>=832 && id<1216)continue;
                            int at=i*8;
                            require(data[at]==0 && data[at+1]==0 && data[at+2]<0 && data[at+3]<0,
                                    "non-arm changed",width,id,i%6);
                            checks++;
                        }
                        checks+=checkArm(data,model,width,true,leftSleeve);
                        checks+=checkArm(data,model,width,false,!leftSleeve);
                    }
                }
            }
            LogUtils.getLogger().info("OMNI_ARM_LAYOUT gpu=actual-includes baked=vanilla bothArms=true widths=4,3 sleeveMasks=left,right checks={}",checks);
            return checks;
        } catch(IOException|ReflectiveOperationException problem) {
            throw new IllegalStateException("Cannot inspect player arm layout",problem);
        }
    }

    private static int liveBinding() throws ReflectiveOperationException {
        var player=Minecraft.getInstance().player;
        if(player==null || !BodyCoatRenderer.linked())throw new IllegalStateException("No live player/body shader");
        var field=BodyCoatRenderer.class.getDeclaredField("shader");
        field.setAccessible(true);
        var shader=(ShaderInstance) field.get(null);
        int location=GL20.glGetUniformLocation(shader.getId(),"BodyArms");
        if(location<0)throw new IllegalStateException("BodyArms was not linked");
        float[] observed=new float[3];
        GL20.glGetUniformfv(shader.getId(),location,observed);
        var fit=ArmSkin.of(player);
        float[] expected={fit.slim()?3:4,fit.leftSleeve()?1:0,fit.rightSleeve()?1:0};
        LogUtils.getLogger().info("OMNI_ARM_OWNER model={} live={} expected={}",player.getModelName(),
                Arrays.toString(observed),Arrays.toString(expected));
        if(!Arrays.equals(observed,expected))throw new IllegalStateException("Actual body draw did not use owner fit");
        return 1;
    }

    private static String source(String name) throws IOException {
        var id=new ResourceLocation("omniparticles","shaders/include/morph_body/"+name+".glsl");
        try(var input=Minecraft.getInstance().getResourceManager().open(id)) {
            return new String(input.readAllBytes(),StandardCharsets.UTF_8)+"\n";
        }
    }

    private static int checkArm(float[] data,ModelPart model,int width,boolean left,boolean sleeve) {
        Part part=left?Part.LEFT_ARM:Part.RIGHT_ARM;
        String side=left?"left_":"right_";
        Cube arm=new Cube(model.getChild(side+"arm")),layer=new Cube(model.getChild(side+"sleeve"));
        require(close(arm.max[0]-arm.min[0],width),"baked width",width,left?832:1024,-1);
        int checks=1;
        for(var cell:GrainBodyLayout.cells(part)) {
            for(int face=0;face<6;face++) {
                int at=(cell.id()*6+face)*8;
                float actualX=data[at],actualY=data[at+1],actualZ=data[at+2],half=data[at+3];
                require(close(actualX,arm.min[0]+cell.u()*width) && close(actualY,24-12*cell.v())
                        && close(actualZ,4*cell.w()-2) && close(half,.455f*width/4),"arm geometry",width,cell.id(),face);
                int uv=arm.texel(face,cell),over=layer.texel(face,cell);
                require(texel(data,at+4)==uv,"base UV",width,cell.id(),face);
                require(sleeve?texel(data,at+6)==over:data[at+6]<0 && data[at+7]<0,"sleeve UV",width,cell.id(),face);
                require(BodyMaterial.uv(part,false,CPU_FACE[face],cell.u(),cell.v(),cell.w(),width,12,4)==uv,
                        "first-person UV",width,cell.id(),face);
                require(BodyMaterial.uv(part,true,CPU_FACE[face],cell.u(),cell.v(),cell.w(),width,12,4)==over,
                        "first-person sleeve UV",width,cell.id(),face);
                checks+=5;
            }
        }
        return checks;
    }

    private static int texel(float[] values,int at) {
        return (int)Math.floor(values[at]*64)+64*(int)Math.floor(values[at+1]*64);
    }
    private static boolean close(float a,float b) {return Math.abs(a-b)<.0001f;}
    private static void require(boolean ok,String what,int width,int id,int face) {
        if(!ok)throw new IllegalStateException(what+" width="+width+" grain="+id+" face="+face);
    }

    /** Interpolate the actual four UV corners of each vanilla quad, not a hard-coded skin chart. */
    private static final class Cube implements VertexConsumer {
        final float[][] points=new float[24][5];
        final float[] min={100,100,100},max={-100,-100,-100};
        final int[] quad={-1,-1,-1,-1,-1,-1};
        int count;
        Cube(ModelPart part) {
            part.render(new PoseStack(),this,0,0);
            if(count!=24)throw new IllegalStateException("Expected one vanilla arm cube, got "+count+" vertices");
            for(int i=0;i<24;i+=4) {
                for(int d=0;d<3;d++) {
                    float a=points[i][d];
                    if(a!=points[i+1][d]||a!=points[i+2][d]||a!=points[i+3][d])continue;
                    int face=switch(d){case 0 -> a==min[0]?4:5;case 1 -> a==min[1]?1:0;default -> a==min[2]?2:3;};
                    quad[face]=i;
                }
            }
            for(int v:quad)if(v<0)throw new IllegalStateException("Missing vanilla face");
        }
        int texel(int face,GrainBodyLayout.Cell cell) {
            float u=0,v=0;
            for(int i=quad[face];i<quad[face]+4;i++) {
                var point=points[i];
                float weight=1;
                if(face<4)weight*=point[0]==min[0]?1-cell.u():cell.u();
                if(face>=2)weight*=point[1]==min[1]?1-cell.v():cell.v();
                if(face<2||face>=4)weight*=point[2]==min[2]?1-cell.w():cell.w();
                u+=weight*point[3];v+=weight*point[4];
            }
            return (int)Math.floor(u*64)+64*(int)Math.floor(v*64);
        }
        public VertexConsumer vertex(double x,double y,double z) {
            var p=points[count];p[0]=(float)x*16;p[1]=(float)y*16;p[2]=(float)z*16;
            for(int d=0;d<3;d++){min[d]=Math.min(min[d],p[d]);max[d]=Math.max(max[d],p[d]);}
            return this;
        }
        public VertexConsumer uv(float u,float v){points[count][3]=u;points[count][4]=v;return this;}
        public VertexConsumer color(int r,int g,int b,int a){return this;}
        public VertexConsumer overlayCoords(int a,int b){return this;}
        public VertexConsumer uv2(int a,int b){return this;}
        public VertexConsumer normal(float a,float b,float c){return this;}
        public void defaultColor(int a,int b,int c,int d){}
        public void unsetDefaultColor(){}
        public void endVertex(){count++;}
    }

    private static final class Feedback implements AutoCloseable {
        private static final int TARGET=GL30.GL_TRANSFORM_FEEDBACK_BUFFER;
        final int oldProgram=GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        final int oldVao=GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        final int oldBuffer=GL11.glGetInteger(GL30.GL_TRANSFORM_FEEDBACK_BUFFER_BINDING);
        final int indexed=GL30.glGetIntegeri(GL30.GL_TRANSFORM_FEEDBACK_BUFFER_BINDING,0);
        final boolean discard=GL11.glIsEnabled(GL30.GL_RASTERIZER_DISCARD);
        final int vs=GL20.glCreateShader(GL20.GL_VERTEX_SHADER),program=GL20.glCreateProgram();
        final int vao=GL30.glGenVertexArrays(),buffer=GL15.glGenBuffers();
        boolean bound;
        void link(String source) {
            if(indexed!=0)throw new IllegalStateException("Transform feedback in use");
            GL20.glShaderSource(vs,source);GL20.glCompileShader(vs);
            if(GL20.glGetShaderi(vs,GL20.GL_COMPILE_STATUS)==0)throw new IllegalStateException(GL20.glGetShaderInfoLog(vs));
            GL20.glAttachShader(program,vs);
            GL30.glTransformFeedbackVaryings(program,new CharSequence[]{"shape","swatches"},GL30.GL_INTERLEAVED_ATTRIBS);
            GL20.glLinkProgram(program);
            if(GL20.glGetProgrami(program,GL20.GL_LINK_STATUS)==0)throw new IllegalStateException(GL20.glGetProgramInfoLog(program));
            GL20.glUseProgram(program);GL30.glBindVertexArray(vao);
            GL15.glBindBuffer(TARGET,buffer);GL15.glBufferData(TARGET,ROWS*8L*4,GL15.GL_STREAM_READ);
            GL30.glBindBufferBase(TARGET,0,buffer);bound=true;
            GL11.glEnable(GL30.GL_RASTERIZER_DISCARD);
        }
        float[] run(int width,boolean leftSleeve) {
            GL20.glUniform3f(GL20.glGetUniformLocation(program,"BodyArms"),width,leftSleeve?1:0,leftSleeve?0:1);
            GL30.glBeginTransformFeedback(GL11.GL_POINTS);
            try {GL11.glDrawArrays(GL11.GL_POINTS,0,ROWS);} finally {GL30.glEndTransformFeedback();}
            float[] data=new float[ROWS*8];
            GL15.glGetBufferSubData(TARGET,0L,data);
            return data;
        }
        public void close() {
            if(!discard)GL11.glDisable(GL30.GL_RASTERIZER_DISCARD);
            if(bound)GL30.glBindBufferBase(TARGET,0,indexed);
            GL15.glBindBuffer(TARGET,oldBuffer);GL30.glBindVertexArray(oldVao);GL20.glUseProgram(oldProgram);
            GL30.glDeleteVertexArrays(vao);GL15.glDeleteBuffers(buffer);
            GL20.glDeleteProgram(program);GL20.glDeleteShader(vs);
        }
    }
}
