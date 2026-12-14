package com.whitecloud233.modid.omniparticles.client.render.external;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import org.joml.Matrix4f;

/** Self-contained replay check; no Minecraft world or graphics context needed. */
public final class NativeBodyCaptureCheck {
    public static void main(String[] args) {
        verify();
        System.out.println("OMNI_NATIVE_CAPTURE_REPLAY pass=true cases=3");
    }

    public static void verify() {
        var capture = new NativeBodyCapture(new PosedQuads());
        for (int size : new int[]{4, PosedQuads.MAX_VERTICES, PosedQuads.MAX_VERTICES + 7}) {
            var expected = new Recorder(0);
            var output = new Recorder(2000); // intentionally decorated; cannot substitute raw output.
            var decoratedExpected = new Recorder(2000);
            require(capture.begin(output, new Matrix4f()), "begin");
            for (int i = 0; i < size; i++) {
                vertex(capture, i);
                vertex(expected, i);
                vertex(decoratedExpected, i);
            }
            boolean overflow = size > PosedQuads.MAX_VERTICES;
            require(capture.streamed() == overflow, "overflow state");
            if (!overflow) require(output.calls.isEmpty(), "premature writes");
            capture.restore();
            capture.restore();
            capture.end();
            require(output.calls.equals(decoratedExpected.calls), "original consumer or ordered vertex attributes lost");
            require(!output.calls.equals(expected.calls), "decoration lost");
        }
    }

    private static void vertex(VertexConsumer out, int i) {
        out.vertex(i, 2, 3).color(4, 5, 6, 255).uv(.125f, .875f)
                .overlayCoords(7, 8).uv2(9, 10).normal(0, 1, 0).endVertex();
    }

    private static void require(boolean condition, String detail) {
        if (!condition) throw new AssertionError(detail);
    }

    private static final class Recorder implements VertexConsumer {
        final List<String> calls = new ArrayList<>();
        private final int offset;
        Recorder(int offset) {this.offset=offset;}
        public VertexConsumer vertex(double x,double y,double z){calls.add("xyz:"+ (x+offset)+":"+y+":"+z);return this;}
        public VertexConsumer color(int r,int g,int b,int a){calls.add("rgba:"+r+":"+g+":"+b+":"+a);return this;}
        public VertexConsumer uv(float u,float v){calls.add("uv:"+u+":"+v);return this;}
        public VertexConsumer overlayCoords(int u,int v){calls.add("overlay:"+u+":"+v);return this;}
        public VertexConsumer uv2(int u,int v){calls.add("light:"+u+":"+v);return this;}
        public VertexConsumer normal(float x,float y,float z){calls.add("normal:"+x+":"+y+":"+z);return this;}
        public void endVertex(){calls.add("end");}
        public void defaultColor(int r,int g,int b,int a){throw new AssertionError("unexpected defaultColor");}
        public void unsetDefaultColor(){throw new AssertionError("unexpected unsetDefaultColor");}
    }
}
