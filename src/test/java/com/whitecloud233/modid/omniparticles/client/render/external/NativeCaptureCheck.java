package com.whitecloud233.modid.omniparticles.client.render.external;

import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Native fallback must never double an actor or replay local coordinates into a view buffer. */
public final class NativeCaptureCheck {
    private static class Sink implements VertexConsumer {
        long hash=0xcbf29ce484222325L;int n;
        void add(long x){hash=(hash^x)*0x100000001b3L;}
        void f(float x){add(Float.floatToIntBits(x));}
        public VertexConsumer vertex(double x,double y,double z){add(1);f((float)x);f((float)y);f((float)z);return this;}
        public VertexConsumer color(int r,int g,int b,int a){add(2);add(r|g<<8|b<<16|a<<24);return this;}
        public VertexConsumer uv(float x,float y){add(3);f(x);f(y);return this;}
        public VertexConsumer overlayCoords(int x,int y){add(4);add(x);add(y);return this;}
        public VertexConsumer uv2(int x,int y){add(5);add(x);add(y);return this;}
        public VertexConsumer normal(float x,float y,float z){add(6);f(x);f(y);f(z);return this;}
        public void endVertex(){add(7);n++;}
        public void defaultColor(int r,int g,int b,int a){}
        public void unsetDefaultColor(){}
    }
    static void mesh(VertexConsumer out,Matrix4f m,int count) {
        var v=new Vector3f();
        for(int i=0;i<count;i++){
            float x=(i&1)*.45f-.27f,y=(i>>1&1)*.71f+.29f,z=(i>>2)*.005f;
            m.transformPosition(x,y,z,v);
            out.vertex(v.x,v.y,v.z).color(i&255,233,7,252).uv((i&1)*.875f,(i>>1&1)*.625f)
                .overlayCoords(0x000a000f).uv2(0x007000c0)
                .normal(.43f,-.65f,.37f).endVertex();
        }
    }
    static void require(boolean b,String why){if(!b)throw new AssertionError(why);}
    public static void main(String[] args){
        var q=new PosedQuads();var capture=new NativeBodyCapture(q);
        var m=new Matrix4f().translation(2.7f,-1.25f,4.7f).rotateY(.73f).scale(1.2f,-.84f,.74f);
        int cases=0;
        for(int count:new int[]{0,1,5,8,256,PosedQuads.MAX_VERTICES-1,PosedQuads.MAX_VERTICES,PosedQuads.MAX_VERTICES+1,PosedQuads.MAX_VERTICES*2+9}){
            var expected=new Sink();mesh(expected,m,count);
            var out=new Sink();require(capture.begin(out,m),"invertible native frame");
            mesh(capture,m,count);
            require(capture.streamed()==(count>PosedQuads.MAX_VERTICES),"native streaming threshold count="+count);
            if(count<=PosedQuads.MAX_VERTICES)require(out.n==0,"no unvalidated partial base submission");
            if(count>0)require(Math.abs(q.x[0]+.27f)+Math.abs(q.y[0]-.29f)+Math.abs(q.z[0])<.00001,"inverse only on the sampler");
            capture.restore();capture.restore();capture.end();
            require(expected.n==out.n&&expected.hash==out.hash,"all original vertex attributes, order and count: "+count);
            cases++;
        }
        var out=new Sink();require(capture.begin(out,m),"commit begin");mesh(capture,m,16);capture.end();
        require(out.n==0&&q.faces()==4,"committed replacement must not double draw the base");cases++;
        require(!capture.begin(out,new Matrix4f().zero()),"singular native transform must decline");cases++;
        System.out.println("NativeCaptureCheck scenarios="+cases+" exactAttributeRollbackMaxVertices="+(PosedQuads.MAX_VERTICES*2+9));
    }
}
