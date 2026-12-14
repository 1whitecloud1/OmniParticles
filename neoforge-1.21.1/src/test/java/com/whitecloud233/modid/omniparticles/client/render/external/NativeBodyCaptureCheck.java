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
            capture.seal();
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
        out.addVertex(i, 2, 3).setColor(4, 5, 6, 255).setUv(.125f, .875f)
                .setUv1(7, 8).setUv2(9, 10).setNormal(0, 1, 0);
    }

    private static void require(boolean condition, String detail) {
        if (!condition) throw new AssertionError(detail);
    }

    private static final class Recorder implements VertexConsumer {
        final List<String> calls = new ArrayList<>();
        private final int offset;
        Recorder(int offset) {this.offset=offset;}
        @Override public VertexConsumer addVertex(float x,float y,float z){calls.add("xyz:"+ (x+offset)+":"+y+":"+z);return this;}
        @Override public VertexConsumer setColor(int r,int g,int b,int a){calls.add("rgba:"+r+":"+g+":"+b+":"+a);return this;}
        @Override public VertexConsumer setUv(float u,float v){calls.add("uv:"+u+":"+v);return this;}
        @Override public VertexConsumer setUv1(int u,int v){calls.add("overlay:"+u+":"+v);return this;}
        @Override public VertexConsumer setUv2(int u,int v){calls.add("light:"+u+":"+v);return this;}
        @Override public VertexConsumer setNormal(float x,float y,float z){calls.add("normal:"+x+":"+y+":"+z);return this;}
    }
}
