package com.whitecloud233.modid.omniparticles.client.render.external;

import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Transactional, render-thread-local interceptor for ONE native base submission. Keep the
 * original vertex data until the particle draw commits; an unsuitable or over-budget model
 * gets its original vertices back (once, in order). Nothing retains the renderer's consumer. */
final class NativeBodyCapture implements VertexConsumer {
    private static final int MAX=PosedQuads.MAX_VERTICES;
    private static final int XYZ=1,UV=2,RGBA=4,OVERLAY=8,LIGHT=16,NORMAL=32;
    private final float[] xs=new float[MAX],ys=new float[MAX],zs=new float[MAX],us=new float[MAX],vs=new float[MAX],
                          nxs=new float[MAX],nys=new float[MAX],nzs=new float[MAX];
    private final int[] colors=new int[MAX],overlays=new int[MAX],lights=new int[MAX],flags=new int[MAX];
    private final Matrix4f inverse=new Matrix4f();private final Vector3f local=new Vector3f();
    private final PosedQuads quads;
    private VertexConsumer nativeOutput;
    private int count,fields,rgba,overlay,light,def;
    private float x,y,z,u,v,nx,ny,nz;
    private boolean streamed,hasDefault;
    NativeBodyCapture(PosedQuads surface){quads=surface;}
    boolean begin(VertexConsumer output,Matrix4f nativePose){
        float d=nativePose.determinant();if(!Float.isFinite(d)||Math.abs(d)<1e-8f)return false;
        inverse.set(nativePose).invert();nativeOutput=output;count=fields=0;streamed=hasDefault=false;quads.reset();return true;
    }
    boolean streamed(){return streamed;}
    void end(){nativeOutput=null;}
    public VertexConsumer vertex(double a,double b,double c){x=(float)a;y=(float)b;z=(float)c;fields|=XYZ;return this;}
    public VertexConsumer uv(float a,float b){u=a;v=b;fields|=UV;return this;}
    public VertexConsumer color(int r,int g,int b,int a){rgba=r|g<<8|b<<16|a<<24;fields|=RGBA;return this;}
    public VertexConsumer overlayCoords(int a,int b){overlay=(a&65535)|(b<<16);fields|=OVERLAY;return this;}
    public VertexConsumer uv2(int a,int b){light=(a&65535)|(b<<16);fields|=LIGHT;return this;}
    public VertexConsumer normal(float a,float b,float c){nx=a;ny=b;nz=c;fields|=NORMAL;return this;}
    public void defaultColor(int r,int g,int b,int a){def=r|g<<8|b<<16|a<<24;hasDefault=true;}
    public void unsetDefaultColor(){hasDefault=false;}
    public void endVertex(){
        if((fields&RGBA)==0&&hasDefault){rgba=def;fields|=RGBA;}
        if(count==MAX&&!streamed)restore(); // flush before accepting a single vertex beyond the bound
        if(streamed){emit(nativeOutput,fields,x,y,z,u,v,rgba,overlay,light,nx,ny,nz);fields=0;return;}
        int i=count++;flags[i]=fields;xs[i]=x;ys[i]=y;zs[i]=z;us[i]=u;vs[i]=v;colors[i]=rgba;
        overlays[i]=overlay;lights[i]=light;nxs[i]=nx;nys[i]=ny;nzs[i]=nz;
        if((fields&XYZ)!=0){inverse.transformPosition(x,y,z,local);quads.vertex(local.x,local.y,local.z);}
        if((fields&UV)!=0)quads.uv(u,v);
        if((fields&RGBA)!=0)quads.color(rgba&255,rgba>>>8&255,rgba>>>16&255,rgba>>>24);
        quads.endVertex();fields=0;
    }
    /** Call only if the consumer isn't replaced. All original view-space positions, UV/tint,
     * normal, light and hurt-overlay coordinates are preserved; no repeat call into the mod. */
    void restore(){
        if(streamed)return;
        var output=nativeOutput; // The supplied consumer can decorate the base material.
        for(int i=0;i<count;i++)emit(output,flags[i],xs[i],ys[i],zs[i],us[i],vs[i],colors[i],overlays[i],lights[i],nxs[i],nys[i],nzs[i]);
        streamed=true;
    }
    private static void emit(VertexConsumer dst,int f,float x,float y,float z,float u,float v,int rgba,
                             int overlay,int light,float nx,float ny,float nz){
        if((f&XYZ)!=0)dst.vertex(x,y,z);
        if((f&RGBA)!=0)dst.color(rgba&255,rgba>>>8&255,rgba>>>16&255,rgba>>>24);
        if((f&UV)!=0)dst.uv(u,v);
        if((f&OVERLAY)!=0)dst.overlayCoords(overlay);
        if((f&LIGHT)!=0)dst.uv2(light);
        if((f&NORMAL)!=0)dst.normal(nx,ny,nz);
        dst.endVertex();
    }
}
