package com.whitecloud233.modid.omniparticles.client.render.external;

import com.mojang.blaze3d.vertex.*;
import com.whitecloud233.modid.omniparticles.combat.MobParticleScene;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL15;

/** Emits lit, depth-tested 3D microcubes on the real sampled surface. An independent batch
 * never closes/steals another renderer's VertexConsumer. No gameplay entity or world writes. */
final class GrainPass {
    private static final ResourceLocation WHITE=new ResourceLocation("omniparticles","textures/grains/white.png");
    private static final RenderType TYPE=RenderType.entityCutoutNoCull(WHITE);
    private static final int[][] FACES={{0,4,6,2},{1,3,7,5},{0,1,5,4},{2,6,7,3},{0,2,3,1},{4,5,7,6}};
    private static final int[][] NORMAL={{-1,0,0},{1,0,0},{0,-1,0},{0,1,0},{0,0,-1},{0,0,1}};
    private final MultiBufferSource.BufferSource batch=MultiBufferSource.immediate(new BufferBuilder(1<<17));
    private final Vector3f point=new Vector3f();
    private final Vector3f grainScale=new Vector3f(1);
    float lastMeanScale(){return (grainScale.x+grainScale.y+grainScale.z)/3;}
    boolean available(){
        return GameRenderer.getRendertypeEntityCutoutNoCullShader()!=null&&
            Minecraft.getInstance().getTextureManager().getTexture(WHITE)!=MissingTextureAtlasSprite.getTexture();
    }
    private static float noise(int a){int n=a*0x7feb352d;n^=n>>>16;n*=0x846ca68b;n^=n>>>16;return (n&65535)/65535f;}
    private static float smooth(double v){float t=Mth.clamp((float)v,0,1);return t*t*(3-2*t);}
    int draw(SurfaceGrains g,MobParticleScene.Row row,PoseStack.Pose view,int light,int overlay,double now,
             boolean fallen,Vec3 gatherTarget,boolean request){
        var dest=batch.getBuffer(TYPE);var m=view.pose();var n=view.normal();
        double since=now-row.hit();float hurt=since<0?0:(float)Math.max(0,1-since/7.);
        float collapse=smooth((now-row.born())/16.),gather=row.mode()==MobParticleScene.GATHER?smooth((now-row.gather())/14.):0;
        // Live draws inherit the model scale through the view matrix. Detached grains
        // need their own per-axis extents; averaging width and height changes the mesh.
        if(fallen)g.toEntity.getScale(grainScale);else grainScale.set(1);
        for(int i=0;i<g.count;i++){
            float x=g.x[i],y=g.y[i],z=g.z[i],r=g.radius[i];
            if(fallen){
                g.toEntity.transformPosition(x,y,z,point);x=point.x;y=point.y;z=point.z;
                float u=noise(i+3),v=noise(i+1543),w=noise(i+6131);
                float sx=x*.45f+(u-.5f)*row.width()*1.2f+(float)row.impulse().x*(.2f+.5f*w);
                float sz=z*.45f+(v-.5f)*row.width()*1.2f+(float)row.impulse().z*(.2f+.5f*w);
                float sy=(float)(row.floor()-row.pos().y)+r*grainScale.y+.08f*w;
                x=Mth.lerp(collapse,x,sx);z=Mth.lerp(collapse,z,sz);y=Mth.lerp(collapse,y,sy)+(.28f+.35f*u)*4*collapse*(1-collapse);
                if(gather>0){
                    float t=Mth.clamp(gather*(1+.1f*w)-.1f*w,0,1),s=1-t;
                    Vec3 via=row.via()==null?gatherTarget:row.via();
                    double vx=via.x-row.pos().x,vy=via.y-row.pos().y,vz=via.z-row.pos().z;
                    x=(float)(s*s*x+2*s*t*vx+t*t*(gatherTarget.x-row.pos().x));
                    y=(float)(s*s*y+2*s*t*(vy+.3)+t*t*(gatherTarget.y-row.pos().y));
                    z=(float)(s*s*z+2*s*t*vz+t*t*(gatherTarget.z-row.pos().z));
                    r*=1-.78f*t;
                }
            }else if(hurt>0){
                float h=hurt*row.power()*.032f;
                x+=h*(2*noise(i+3)-1);y+=h*(2*noise(i+1543)-1);z+=h*(2*noise(i+6131)-1);
            }
            cube(dest,m,n,x,y,z,r*grainScale.x,r*grainScale.y,r*grainScale.z,
                    g.color[i],light,fallen?OverlayTexture.NO_OVERLAY:overlay);
        }
        boolean read=request&&GL15.glGetQueryi(GL15.GL_SAMPLES_PASSED,GL15.GL_CURRENT_QUERY)==0;
        int q=read?GL15.glGenQueries():0;
        try{
            if(read)GL15.glBeginQuery(GL15.GL_SAMPLES_PASSED,q);
            try{batch.endBatch(TYPE);}finally{if(read)GL15.glEndQuery(GL15.GL_SAMPLES_PASSED);}
            return read?GL15.glGetQueryObjecti(q,GL15.GL_QUERY_RESULT):-1;
        }finally{if(read)GL15.glDeleteQueries(q);}
    }
    private static void cube(VertexConsumer out,Matrix4f m,Matrix3f n,float x,float y,float z,
                             float rx,float ry,float rz,int rgb,int light,int overlay){
        int red=rgb>>16,green=rgb>>8&255,blue=rgb&255;
        for(int f=0;f<6;f++){
            int[] norm=NORMAL[f];
            for(int corner:FACES[f]){
                out.vertex(m,x+((corner&1)==0?-rx:rx),y+((corner&2)==0?-ry:ry),z+((corner&4)==0?-rz:rz))
                    .color(red,green,blue,255).uv(.5f,.5f).overlayCoords(overlay).uv2(light)
                    .normal(n,norm[0],norm[1],norm[2]).endVertex();
            }
        }
    }
}
