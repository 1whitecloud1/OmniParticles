package com.whitecloud233.modid.omniparticles.client.render.external;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/** Samples each non-degenerate face separately, not a volume or the entity's AABB.
 * Stable face and grid indexes keep an ear/tail texel attached to the moving ear/tail. */
final class SurfaceGrains {
    static final int MAX=896;
    final float[] x=new float[MAX],y=new float[MAX],z=new float[MAX],radius=new float[MAX];
    final int[] color=new int[MAX];
    final Matrix4f toEntity=new Matrix4f();
    int count,faces,distinct;long poseHash;
    String model="",texture="";
    static final class Sampler {
        private final float[] width=new float[PosedQuads.MAX_FACES], height=new float[PosedQuads.MAX_FACES];
        private final int[] nx=new int[PosedQuads.MAX_FACES], ny=new int[PosedQuads.MAX_FACES];
        private static float distance(PosedQuads q,int a,int b){
            float x=q.x[b]-q.x[a],y=q.y[b]-q.y[a],z=q.z[b]-q.z[a];
            return Math.round(Math.sqrt(x*x+y*y+z*z)*8192)/8192f;
        }
        boolean fill(PosedQuads q,ExternalSkinCache.Skin skin,SurfaceGrains out,boolean qa){
            out.count=0;out.faces=0;out.distinct=0;
            float area=0;
            for(int i=0;i<q.faces();i++){
                int k=i*4;float w=distance(q,k,k+1),h=distance(q,k,k+3);
                // Standard ModelPart faces are rectangles. Reject a custom warped triangle
                // strip or non-rectangular hand-written geometry rather than hiding it.
                float ax=q.x[k+1]-q.x[k],ay=q.y[k+1]-q.y[k],az=q.z[k+1]-q.z[k];
                float bx=q.x[k+3]-q.x[k],by=q.y[k+3]-q.y[k],bz=q.z[k+3]-q.z[k];
                float cx=ay*bz-az*by,cy=az*bx-ax*bz,cz=ax*by-ay*bx;
                if(cx*cx+cy*cy+cz*cz<1e-14f){width[i]=height[i]=0;continue;}
                float ex=q.x[k+2]-q.x[k+1]-bx,ey=q.y[k+2]-q.y[k+1]-by,ez=q.z[k+2]-q.z[k+1]-bz;
                if(ex*ex+ey*ey+ez*ez>.00001f+.002f*(w*w+h*h))return false;
                width[i]=w;height[i]=h;area+=w*h;out.faces++;
            }
            if(out.faces<2||!Float.isFinite(area)||area<=0)return false;
            float pitch=(float)Math.sqrt(area/(MAX*.86));
            int total;
            do{
                total=0;for(int i=0;i<q.faces();i++){
                    if(width[i]==0||height[i]==0){nx[i]=ny[i]=0;continue;}
                    nx[i]=Mth.clamp(Math.round(width[i]/pitch),1,MAX);ny[i]=Mth.clamp(Math.round(height[i]/pitch),1,MAX);
                    total+=nx[i]*ny[i];
                }
                pitch*=1.10f;
            }while(total>MAX);
            Set<Integer> colors=qa?new HashSet<>():null;
            for(int i=0;i<q.faces();i++){
                int k=i*4;
                for(int b=0;b<ny[i];b++)for(int a=0;a<nx[i];a++){
                    float s=(a+.5f)/nx[i],t=(b+.5f)/ny[i],s0=1-s,t0=1-t;
                    float aa=s0*t0,bb=s*t0,cc=s*t,dd=s0*t;
                    int tex=skin.pixel(interp(q.u,k,aa,bb,cc,dd),interp(q.v,k,aa,bb,cc,dd));
                    int alpha=channel(q,k,aa,bb,cc,dd,24)*(tex>>>24)/255;
                    if(alpha<25)continue; // match the ordinary model cutout
                    // Intermediate translucency requires material-specific ordering.
                    if(alpha<250)return false;
                    int cr=channel(q,k,aa,bb,cc,dd,0)*(tex&255)/255;
                    int cg=channel(q,k,aa,bb,cc,dd,8)*((tex>>>8)&255)/255;
                    int cb=channel(q,k,aa,bb,cc,dd,16)*((tex>>>16)&255)/255;
                    int j=out.count++;out.color[j]=cr<<16|cg<<8|cb;
                    out.x[j]=interp(q.x,k,aa,bb,cc,dd);out.y[j]=interp(q.y,k,aa,bb,cc,dd);out.z[j]=interp(q.z,k,aa,bb,cc,dd);
                    out.radius[j]=.395f*Math.min(width[i]/nx[i],height[i]/ny[i]);
                    if(qa)colors.add(out.color[j]);
                }
            }
            if(qa){out.distinct=colors.size();out.poseHash=q.signature();}
            return out.count>=6;
        }
        private static float interp(float[] a,int k,float w,float x,float y,float z){return a[k]*w+a[k+1]*x+a[k+2]*y+a[k+3]*z;}
        private static int channel(PosedQuads q,int k,float w,float x,float y,float z,int shift){
            return Math.round(((q.rgba[k]>>>shift)&255)*w+((q.rgba[k+1]>>>shift)&255)*x+((q.rgba[k+2]>>>shift)&255)*y+((q.rgba[k+3]>>>shift)&255)*z);
        }
    }
}
