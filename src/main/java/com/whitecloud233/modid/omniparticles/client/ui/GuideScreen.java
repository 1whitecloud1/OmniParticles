package com.whitecloud233.modid.omniparticles.client.ui;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.whitecloud233.modid.omniparticles.client.ui.guide.HandbookText;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.whitecloud233.modid.omniparticles.guide.GuideItems;
import org.lwjgl.glfw.GLFW;
import java.util.ArrayList;
import java.util.List;

/** Two facing sheets of the source customBook: home -> category -> entry -> authored page.
 * Native page rectangles, nine-slice, spine and tabs use the engine preset; stock imagery
 * is read locally when present, rather than copied into the mod. */
public final class GuideScreen extends Screen {
    private static final ResourceLocation PAPER = ResourceLocation.fromNamespaceAndPath("minecraft","textures/gui/book.png");
    private static final int W=268,H=200,ROWS=7;
    private enum Level { HOME,CATEGORY,ENTRY }
    private record Hit(int x,int y,int w,int h,Runnable action) {}
    private final List<Hit> hits=new ArrayList<>();
    private JsonObject source;
    private Level level=Level.HOME;
    private int category,entry,leaf,homeLeaf,categoryLeaf;
    private float scale; private int left,top;

    public GuideScreen(){super(Component.translatable("item.omniparticles.handbook"));}
    @Override protected void init(){
        scale=Math.max(.1f,Math.min(1f,Math.min((width-6f)/(W+64),(height-6f)/(H+20))));
        left=Math.round((width-W*scale)/2); top=Math.round((height-H*scale)/2);
        if (source == null) {
            source = HandbookText.load(minecraft.getResourceManager(), minecraft.getLanguageManager().getSelected());
        }
    }
    /** Current native-client navigation state for the separate QA fixture. */
    public String artwork(){return BookArtwork.mode();}
    public String viewId(){return level.name()+"/"+category+"/"+entry+"/"+leaf;}
    public int[] paperPoint(int x,int y){return new int[]{left+Math.round(x*scale),top+Math.round(y*scale)};}
    private JsonArray cats(){return source.getAsJsonArray("categories");}
    private JsonObject cat(){return cats().get(category).getAsJsonObject();}
    private JsonObject entry(){return cat().getAsJsonArray("entries").get(entry).getAsJsonObject();}
    private static String str(JsonObject o,String k){return o.has(k)?o.get(k).getAsString():"";}
    private int maxLeaf(){
        return switch(level){
            case HOME->Math.max(0,(cats().size()-1)/ROWS);
            case CATEGORY->Math.max(0,(cat().getAsJsonArray("entries").size()-1)/ROWS);
            case ENTRY->(entry().getAsJsonArray("pages").size()-1)/2;
        };
    }
    private void turn(int step){leaf=Math.min(maxLeaf(),Math.max(0,leaf+step));}
    private void back(){
        if(level==Level.ENTRY){level=Level.CATEGORY;leaf=categoryLeaf;}
        else if(level==Level.CATEGORY){level=Level.HOME;leaf=homeLeaf;}
        else onClose();
    }
    private void jump(int i){if(level==Level.HOME){category=i;homeLeaf=leaf;categoryLeaf=0;level=Level.CATEGORY;}
        else {entry=i;categoryLeaf=leaf;level=Level.ENTRY;}leaf=0;}
    @Override public boolean isPauseScreen(){return false;}

    private void print(GuiGraphics g,String text,float x,float y,float size,int color){
        g.pose().pushPose();g.pose().translate(x,y,0);g.pose().scale(size,size,1);
        g.drawString(font,Component.literal(text),0,0,color,false);g.pose().popPose();
    }
    private void prose(GuiGraphics g,String text,int x,int y,int width,int height,float preferred){
        if(text.isEmpty()||height<1)return;
        float s=preferred;
        var lines=font.split(Component.literal(text),Math.max(1,(int)(width/s)));
        while(lines.size()*font.lineHeight*s>height && s>.53f){
            s-=.025f;lines=font.split(Component.literal(text),Math.max(1,(int)(width/s)));
        }
        // Never let longer translations spill across another row or page footer.
        if (!lines.isEmpty()) s=Math.min(s,(float)height/(lines.size()*font.lineHeight));
        g.pose().pushPose();g.pose().translate(x,y,0);g.pose().scale(s,s,1);
        int by=0;for(FormattedCharSequence line:lines){g.drawString(font,line,0,by,0xFF21201D,false);by+=font.lineHeight;}
        g.pose().popPose();
    }
    private void icon(GuiGraphics g,String path,int x,int y,int size){
        if(!path.startsWith("textures/voxel_morph_ui/"))return;
        g.blit(ResourceLocation.fromNamespaceAndPath("omniparticles",path+".png"),x,y,size,size,0f,0f,1,1,1,1);
    }
    private boolean over(int x,int y,int w,int h,int mx,int my){return mx>=x&&mx<x+w&&my>=y&&my<y+h;}
    private void action(GuiGraphics g,String label,int x,int y,int w,int h,int mx,int my,Runnable fn){
        if(over(x,y,w,h,mx,my))g.fill(x,y,x+w,y+h,0x33835E3B);
        print(g,label,x+(w-font.width(label)*.8f)/2,y+3,.8f,0xFF603F2B);hits.add(new Hit(x,y,w,h,fn));
    }
    private void listing(GuiGraphics g,int mx,int my){
        JsonObject intro=level==Level.HOME?source.getAsJsonObject("book"):cat();
        String main=level==Level.HOME?str(intro,"title1"):str(intro,"title");
        String sub=level==Level.HOME?str(intro,"title2"):"";
        boolean banner=BookArtwork.slices(g,"panel02",-8,14,136,30,32,31,10,5,12,8);
        if(!banner)g.fill(3,14,129,44,0xFFD9C59F);
        prose(g,main,10,18,110,12,1f);
        if(!sub.isEmpty())prose(g,sub,10,31,110,11,.88f);
        if(level==Level.CATEGORY)icon(g,str(intro,"icon"),57,50,18);
        if(level==Level.HOME){
            prose(g,Component.translatable("guide.omniparticles.note").getString(),20,51,104,34,.78f);
        }
        prose(g,str(intro,"content"),20,level==Level.HOME?90:76,104,level==Level.HOME?85:98,.89f);
        JsonArray rows=level==Level.HOME?cats():cat().getAsJsonArray("entries");
        String heading=level==Level.HOME?Component.translatable("guide.omniparticles.index").getString()
                :Component.translatable("guide.omniparticles.chapters").getString();
        print(g,heading,144,17,Math.min(.95f,104f/Math.max(1,font.width(heading))),0xFF673726);
        int n=leaf*ROWS;
        for(int i=0;i<ROWS&&n+i<rows.size();i++){
            int index=n+i,y=33+i*20;JsonObject r=rows.get(index).getAsJsonObject();
            if(over(142,y,106,19,mx,my))g.fill(142,y,248,y+18,0x447B5230);
            icon(g,str(r,"icon"),144,y+2,14);prose(g,str(r,"title"),162,y+5,85,13,.82f);
            hits.add(new Hit(142,y,106,19,()->jump(index)));
        }
    }
    private void drawLeaf(GuiGraphics g,int side,int index){
        JsonArray pages=entry().getAsJsonArray("pages");if(index>=pages.size())return;
        JsonObject pg=pages.get(index).getAsJsonObject();
        int x=side==0?20:143;
        String header=index==0?str(entry(),"title"):str(pg,"subtitle");
        int body=23;if(!header.isEmpty()){prose(g,header,x,17,104,25,.94f);body=45;}
        if(str(pg,"type").equals("tableRecipePage")){
            if(!BookArtwork.draw(g,"panel06",x+3,body,90,48))g.fill(x+3,body,x+93,body+48,0xFFD5C4A1);
            for(int yy=0;yy<3;yy++)for(int xx=0;xx<3;xx++){int gx=x+6+xx*12,gy=body+5+yy*12;
                if(!BookArtwork.draw(g,"panel04",gx,gy,12,12))g.fill(gx,gy,gx+11,gy+11,0xFFBAA78D);}
            item(g,new ItemStack(Items.PAPER),x+18,body+5,12);item(g,new ItemStack(Items.STICK),x+18,body+17,12);
            if(!BookArtwork.draw(g,"icon06",x+48,body+17,13,11))print(g,"→",x+48,body+18,.85f,0xFF503C2A);
            item(g,new ItemStack(GuideItems.HANDBOOK.get()),x+72,body+15,16);
            prose(g,str(pg,"info"),x+4,body+51,96,13,.84f);body+=68;
        }
        String controls=HandbookText.controls(str(entry(),"name"),index);
        if(!controls.isEmpty()){
            g.fill(x-1,body-2,x+104,body+29,0x26705230);
            prose(g,controls,x,body,104,28,.82f);
            body+=33;
            print(g,Component.translatable("guide.omniparticles.bedrock").getString(),x,body,.75f,0xFF673726);
            body+=10;
        }
        prose(g,str(pg,"content"),x,body,104,177-body,.89f);
        print(g,Integer.toString(index+1),x+48,183,.7f,0xFF79604E);
    }
    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float dt){
        g.fill(0,0,width,height,0x91111111);hits.clear();
        if(source==null){g.drawCenteredString(font,Component.translatable("guide.omniparticles.missing"),width/2,height/2,0xFFFFFFFF);return;}
        int mx=(int)Math.floor((mouseX-left)/scale),my=(int)Math.floor((mouseY-top)/scale);
        g.pose().pushPose();g.pose().translate(left,top,0);g.pose().scale(scale,scale,1);
        if(!BookArtwork.slices(g,"panel01",0,0,W,H,128,128,30,30,30,30)){
            g.blit(PAPER,0,0,W/2+3,H,0,0,192,192,256,256);
            g.pose().pushPose();g.pose().translate(W,0,0);g.pose().scale(-1,1,1);
            g.blit(PAPER,0,0,W/2+3,H,0,0,192,192,256,256);g.pose().popPose();
        }else for(int i=0;i<12;i++)BookArtwork.draw(g,"icon04",130,16+i*14,8,6);
        if(level==Level.ENTRY){drawLeaf(g,0,leaf*2);drawLeaf(g,1,leaf*2+1);}else listing(g,mx,my);
        if(leaf>0)nav(g,"btn06","◀",-10,154,20,20,-31,136,43,61,mx,my,()->turn(-1));
        if(leaf<maxLeaf())nav(g,"btn05","▶",257,154,20,20,256,136,43,61,mx,my,()->turn(1));
        if(level!=Level.HOME)nav(g,"btn01",Component.translatable("gui.back").getString(),-22,0,22,10,-32,-12,42,38,mx,my,this::back);
        BookArtwork.draw(g,"btn04",W-3,14,26,26);
        nav(g,"icon01","×",W-5,14,26,26,W-5,-1,43,56,mx,my,this::onClose);
        g.pose().popPose();
    }
    private void item(GuiGraphics g,ItemStack stack,int x,int y,int size){g.pose().pushPose();g.pose().translate(x,y,0);g.pose().scale(size/16f,size/16f,1);g.renderItem(stack,0,0);g.pose().popPose();}
    private void nav(GuiGraphics g,String id,String fallback,int x,int y,int w,int h,int bx,int by,int bw,int bh,int mx,int my,Runnable fn){
        if(BookArtwork.draw(g,id,x,y,w,h)){hits.add(new Hit(bx,by,bw,bh,fn));}
        else action(g,fallback,bx,by,bw,bh,mx,my,fn);
    }
    @Override public boolean mouseClicked(double x,double y,int b){
        if(b==1){back();return true;}if(b!=0)return false;
        int mx=(int)Math.floor((x-left)/scale),my=(int)Math.floor((y-top)/scale);
        for(var h:hits)if(over(h.x,h.y,h.w,h.h,mx,my)){h.action.run();hits.clear();return true;}
        return false;
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(source!=null&&(key==GLFW.GLFW_KEY_RIGHT||key==GLFW.GLFW_KEY_PAGE_DOWN)){turn(1);return true;}
        if(source!=null&&(key==GLFW.GLFW_KEY_LEFT||key==GLFW.GLFW_KEY_PAGE_UP)){turn(-1);return true;}
        if(key==GLFW.GLFW_KEY_BACKSPACE){back();return true;}return super.keyPressed(key,scan,mods);
    }
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double amount){if(source==null||amount==0)return false;turn(amount<0?1:-1);return true;}
}
