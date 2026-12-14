package com.whitecloud233.modid.omniparticles.client.ui;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import java.nio.file.*;
import java.util.*;

/** Source engine artwork belongs to the engine, not the add-on. Prefer an explicitly
 * provided resource pack; on the same PC as MCStudio read its original stock art
 * without installing it, copying its files, or adding engine art to the distributable. */
final class BookArtwork {
    private static final Set<String> ALLOWED=Set.of("panel01","panel02","panel04","panel06","btn01","btn04","btn05","btn06","icon01","icon04","icon06");
    private static final Map<String,ResourceLocation> loaded=new HashMap<>();
    private static Path folder;private static boolean searched;
    private BookArtwork(){}
    private static Path find(){
        String explicit=System.getProperty("omniparticles.neteaseBookArt","");
        if(explicit.isBlank())explicit=System.getenv().getOrDefault("OMNI_BEDROCK_BOOK_ART","");
        if(!explicit.isBlank())try{var f=Path.of(explicit).normalize();if(Files.isRegularFile(f.resolve("panel01.png")))return f;}catch(RuntimeException ignored){}
        if(!System.getProperty("os.name","").toLowerCase(Locale.ROOT).contains("win"))return null;
        // Do not enumerate other drives, arbitrary folders, user profiles, or network shares.
        var drive=Minecraft.getInstance().gameDirectory.toPath().toAbsolutePath().getRoot();
        if(drive==null||!drive.toString().matches("[a-zA-Z]:[\\\\/]"))return null;
        var versions=drive.resolve("MCStudioDownload/game/MinecraftPE_Netease");
        if(!Files.isDirectory(versions))return null;
        try(var list=Files.list(versions)){return list.filter(p->p.getFileName().toString().matches("[0-9]+(?:\\.[0-9]+){3}"))
            .sorted((a,b)->Arrays.compare(version(b),version(a))).limit(12)
            .map(p->p.resolve("data/resource_packs/vanilla_netease/textures/ui/book_gui"))
            .filter(p->Files.isRegularFile(p.resolve("panel01.png"))).findFirst().orElse(null);}catch(Exception e){return null;}
    }
    private static int[] version(Path p){return Arrays.stream(p.getFileName().toString().split("\\.")).mapToInt(s->{try{return Integer.parseInt(s);}catch(NumberFormatException e){return 0;}}).toArray();}
    static String mode(){return folder!=null?"local-native-art":has("panel01")?"resource-pack":"portable-paper";}
    private static boolean has(String id){return Minecraft.getInstance().getResourceManager().getResource(pack(id)).isPresent();}
    private static ResourceLocation pack(String id){return ResourceLocation.fromNamespaceAndPath("omniparticles","textures/book_gui/"+id+".png");}
    private static ResourceLocation texture(String id){
        if(!ALLOWED.contains(id))return null;
        if(has(id))return pack(id);
        if(!searched){searched=true;folder=find();}
        if(folder==null)return null;if(loaded.containsKey(id))return loaded.get(id);
        try{var p=folder.resolve(id+".png");if(!Files.isRegularFile(p)||Files.size(p)>65536)return null;
            try(var stream=Files.newInputStream(p)){
                var img=NativeImage.read(stream);if(img.getWidth()>512||img.getHeight()>512){img.close();return null;}
                var resource=Minecraft.getInstance().getTextureManager().register("omni_native_book_"+id,new DynamicTexture(img));
                loaded.put(id,resource);return resource;}}
        catch(Exception e){loaded.put(id,null);return null;}
    }
    static boolean draw(GuiGraphics g,String id,int x,int y,int w,int h){
        var loc=texture(id);if(loc==null)return false;g.blit(loc,x,y,w,h,0f,0f,1,1,1,1);return true;}
    static boolean slices(GuiGraphics g,String id,int x,int y,int w,int h,int iw,int ih,int l,int t,int r,int b){
        var loc=texture(id);if(loc==null)return false;
        int[] us={0,l,iw-r,iw},vs={0,t,ih-b,ih},xx={x,x+l,x+w-r,x+w},yy={y,y+t,y+h-b,y+h};
        for(int row=0;row<3;row++)for(int col=0;col<3;col++){
            int dw=xx[col+1]-xx[col],dh=yy[row+1]-yy[row];
            if(dw>0&&dh>0)g.blit(loc,xx[col],yy[row],dw,dh,(float)us[col],(float)vs[row],
                us[col+1]-us[col],vs[row+1]-vs[row],iw,ih);}
        return true;
    }
}
