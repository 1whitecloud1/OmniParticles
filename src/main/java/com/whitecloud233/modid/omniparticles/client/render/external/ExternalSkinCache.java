package com.whitecloud233.modid.omniparticles.client.render.external;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.*;
import java.nio.ByteBuffer;
import java.util.LinkedHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.client.resources.metadata.texture.TextureMetadataSection;
import net.minecraft.resources.ResourceLocation;

/** Only static, resource-pack-resolved skins are reproducible on the CPU. Negative results and
 * decoded pixels are bounded. Dynamic/animated/absent/oversize skins keep their native renderer. */
final class ExternalSkinCache {
    private static final int LIMIT=16, PIXEL_BUDGET=2*1024*1024, BYTES=4*1024*1024, SIDE=1024;
    record Skin(int width,int height,int[] pixels,boolean clamp) {
        Skin(int width,int height,int[] pixels){this(width,height,pixels,true);}
        int pixel(float u,float v){
            int x=texel(u,width),y=texel(v,height);
            return pixels[y*width+x]; // NativeImage's ABGR (A high, R low)
        }
        private int texel(float uv,int extent){
            double value=clamp?Math.max(0,Math.min(1,uv)):uv-Math.floor(uv);
            return Math.min(extent-1,(int)(value*extent));
        }
    }
    private static final Skin NO=new Skin(0,0,new int[0]);
    private final LinkedHashMap<ResourceLocation,Skin> cache=new LinkedHashMap<>(16,.75f,true);
    private int pixels;
    void clear(){cache.clear();pixels=0;}
    Skin get(ResourceLocation id){
        if(id==null||!id.getPath().startsWith("textures/")||!id.getPath().endsWith(".png"))return null;
        var actual=Minecraft.getInstance().getTextureManager().getTexture(id,null);
        if(actual!=null&&actual.getClass()!=SimpleTexture.class)return null; // includes dynamic/HTTP/GPU-only skins
        Skin s=cache.get(id);
        if(s==null){
            s=load(id);cache.put(id,s);pixels+=s.pixels.length;
            var it=cache.entrySet().iterator();
            while(cache.size()>LIMIT||pixels>PIXEL_BUDGET){var old=it.next();pixels-=old.getValue().pixels.length;it.remove();}
        }
        return s==NO?null:s;
    }
    private Skin load(ResourceLocation id){
        try{
            var resource=Minecraft.getInstance().getResourceManager().getResource(id).orElse(null);
            if(resource==null||resource.metadata().getSection(AnimationMetadataSection.SERIALIZER).isPresent())return NO;
            byte[] b;try(var stream=resource.open()){b=stream.readNBytes(BYTES+1);}
            if(b.length<33||b.length>BYTES)return NO;
            var header=ByteBuffer.wrap(b);
            if(header.getLong()!=0x89504E470D0A1A0AL||header.getInt()!=13||header.getInt()!=0x49484452)return NO;
            int w=header.getInt(),h=header.getInt();
            if(w<1||h<1||w>SIDE||h>SIDE)return NO;
            try(var img=NativeImage.read(NativeImage.Format.RGBA,new ByteArrayInputStream(b))){
                if(img.getWidth()!=w||img.getHeight()!=h)return NO;
                int[] pixels=new int[w*h];
                for(int y=0;y<h;y++)for(int x=0;x<w;x++)pixels[y*w+x]=img.getPixelRGBA(x,y);
                boolean clamp=resource.metadata().getSection(TextureMetadataSection.SERIALIZER)
                        .map(TextureMetadataSection::isClamp).orElse(false);
                return new Skin(w,h,pixels,clamp);
            }
        }catch(IOException|RuntimeException ex){return NO;}
    }
}
