package com.whitecloud233.modid.omniparticles.client.render.external;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Arrays;

/** Records the exact indexed traversal of the current model's quads, after setupAnim.
 * Input/output coordinates are model-local; no camera, actor origin, recoil or hit boxes. */
final class PosedQuads implements VertexConsumer {
    static final int MAX_FACES=512, MAX_VERTICES=4*MAX_FACES;
    final float[] x=new float[MAX_VERTICES],y=new float[MAX_VERTICES],z=new float[MAX_VERTICES],
                  u=new float[MAX_VERTICES],v=new float[MAX_VERTICES];
    final int[] rgba=new int[MAX_VERTICES];
    private int n,flags,def=-1; private boolean invalid;
    void reset(){n=0;flags=0;def=-1;invalid=false;}
    boolean good(){return !invalid&&n>=4&&(n&3)==0;}
    int faces(){return n/4;}
    private boolean slot(){return n<MAX_VERTICES;}
    public VertexConsumer vertex(double a,double b,double c){
        if(slot()){x[n]=(float)a;y[n]=(float)b;z[n]=(float)c;
            if(!Double.isFinite(a+b+c)||Math.max(Math.abs(a),Math.max(Math.abs(b),Math.abs(c)))>128)invalid=true;
        }flags|=1;return this;
    }
    public VertexConsumer color(int r,int g,int b,int a){if(slot())rgba[n]=r|g<<8|b<<16|a<<24;flags|=4;return this;}
    public VertexConsumer uv(float a,float b){
        if(slot()){
            u[n]=a;v[n]=b;
            // Valid GeckoLib planar cubes can use UV rectangles spanning across a texture edge.
            // Interpolate the original coordinates first; the texture owns clamping or repeating.
            if(!Float.isFinite(a)||!Float.isFinite(b)||Math.abs(a)>64f||Math.abs(b)>64f)invalid=true;
        }
        flags|=2;return this;
    }
    public VertexConsumer overlayCoords(int u,int v){return this;}
    public VertexConsumer uv2(int u,int v){return this;}
    public VertexConsumer normal(float x,float y,float z){return this;}
    public void endVertex(){
        if(!slot()){invalid=true;flags=0;return;}
        if((flags&3)!=3)invalid=true;
        if((flags&4)==0)rgba[n]=def;
        n++;flags=0;
    }
    public void defaultColor(int r,int g,int b,int a){def=r|g<<8|b<<16|a<<24;}
    public void unsetDefaultColor(){def=-1;}
    long signature(){
        long h=0xcbf29ce484222325L;
        for(int i=0;i<n;i++){
            h=(h^Math.round(4096*x[i]))*0x100000001b3L;h=(h^Math.round(4096*y[i]))*0x100000001b3L;
            h=(h^Math.round(4096*z[i]))*0x100000001b3L;
        }return h;
    }
}
