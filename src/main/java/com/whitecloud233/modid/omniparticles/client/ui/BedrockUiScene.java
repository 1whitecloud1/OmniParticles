package com.whitecloud233.modid.omniparticles.client.ui;

import com.google.gson.*;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.locale.Language;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.*;
import java.util.*;

/** Interpreter for the authored, finite voxel_morph UI format. The source JSON owns geometry,
 * UVs, colours, captions, hierarchy and animation clocks. Input and game state are outside it. */
public final class BedrockUiScene {
    private static final String NS="omniparticles";
    private final String definition;
    private final Map<String,Node> nodes=new LinkedHashMap<>();
    private final List<Node> order=new ArrayList<>();
    private final Map<String,Object> overrides=new HashMap<>();
    private double scale=1, since=seconds();
    private String pressed="";
    private Node root;
    private ResourceManager manager;
    private Language language;
    private JsonObject defs,dims;
    private static final class Shared {
        static ResourceManager rm; static JsonObject defs, dims;
        static void read(ResourceManager m) {
            if (rm==m&&defs!=null) return;
            JsonObject main=readJson(m,"ui/bedrock_morph.json",false);
            readJson(m,"ui/bedrock_entities.json",true).entrySet().forEach(e->{
                if(!"namespace".equals(e.getKey()))main.add(e.getKey(),e.getValue());});
            dims=readJson(m,"ui/bedrock_dimensions.json",false); defs=main; rm=m;
        }
    }
    private static JsonObject readJson(ResourceManager rm,String id,boolean optional) {
        var resource=rm.getResource(ResourceLocation.fromNamespaceAndPath(NS,id));
        if(resource.isEmpty()&&optional)return new JsonObject();
        try(var r=resource.orElseThrow(()->new IllegalStateException("Missing authored UI "+id)).openAsReader()){
            return JsonParser.parseReader(r).getAsJsonObject();
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
    private static final class Node {
        String path,name,type,align,label,texture,buttonPart,parentButton;
        Node parent; JsonObject spec; List<Node> kids=new ArrayList<>();
        int depth,index; boolean on; double x,y,w,h,alpha;
        float r=1,g=1,b=1; ResourceLocation loc; String locPath="";
    }
    public BedrockUiScene(String definition){this.definition=definition;}
    private void load(){
        var rm=Minecraft.getInstance().getResourceManager();
        Language current = Language.getInstance();
        if (manager == rm && root != null && language == current) return;
        language = current;
        Shared.read(rm); defs=Shared.defs; dims=Shared.dims;
        if(!defs.has(definition))throw new IllegalStateException("Unknown authored UI "+definition);
        nodes.clear(); order.clear();
        root=node("",null,defs.getAsJsonObject(definition),Map.of(),0);
        order.sort(Comparator.comparingInt((Node n)->n.depth).thenComparingInt(n->n.index)); manager=rm;
    }
    private Node node(String key,Node parent,JsonObject raw,Map<String,String> variables,int layer){
        String[] use=key.split("@",2); String name=use[0];
        var spec=new JsonObject();
        if(use.length>1){String base=tail(use[1]); if(defs.has(base))defs.getAsJsonObject(base).entrySet().forEach(e->spec.add(e.getKey(),e.getValue()));}
        raw.entrySet().forEach(e->spec.add(e.getKey(),e.getValue()));
        Map<String,String> vars=variables;
        if(spec.has("$caption")){vars=new HashMap<>(variables);vars.put("$caption",s(spec,"$caption",""));}
        Node n=new Node(); n.parent=parent;n.name=name;n.path=parent==null||parent.path.isEmpty()?name:parent.path+"/"+name;
        n.type=s(spec,"type","panel");n.spec=spec;n.depth=layer+(int)num(spec,"layer",0);
        n.align=s(spec,"text_alignment","center");String label=s(spec,"text","");
        n.label=HudText.template(language,n.path,vars.getOrDefault(label,label));
        n.texture=s(spec,"texture","");
        var col=spec.get("color");if(col!=null&&col.isJsonArray()){var a=col.getAsJsonArray();n.r=a.get(0).getAsFloat();n.g=a.get(1).getAsFloat();n.b=a.get(2).getAsFloat();}
        if(parent!=null&&parent.type.equals("button")&&(name.equals("default")||name.equals("hover")||name.equals("pressed"))){n.buttonPart=name;n.parentButton=parent.path;}
        n.index=order.size();nodes.put(n.path,n);order.add(n);if(parent!=null)parent.kids.add(n);
        if(spec.has("controls"))for(var item:spec.getAsJsonArray("controls"))for(var e:item.getAsJsonObject().entrySet())
            node(e.getKey(),n,e.getValue().getAsJsonObject(),vars,n.depth);
        return n;
    }
    private static String s(JsonObject j,String k,String d){return j.has(k)?j.get(k).getAsString():d;}
    private static double num(JsonObject j,String k,double d){return j.has(k)?j.get(k).getAsDouble():d;}
    private static double seconds(){return Util.getMillis()/1000.;}
    private static String tail(String s){return s.substring(s.lastIndexOf('.')+1);}
    private static String key(String p){return p.startsWith("/")?p.substring(1):p;}
    public void visible(String p,boolean on){overrides.put(key(p)+"#visible",on);}
    public void text(String p,String v){overrides.put(key(p)+"#text",v==null?"":v);}
    public void textScale(String p,double value){overrides.put(key(p)+"#textScale",value);}
    public void texture(String p,String v){overrides.put(key(p)+"#texture",v);}
    public void clip(String p,double ratio){overrides.put(key(p)+"#clip",Math.max(0,Math.min(1,ratio)));}
    public void color(String p,float r,float g,float b){overrides.put(key(p)+"#color",new float[]{r,g,b});}
    public void offset(String p,double x,double y){overrides.put(key(p)+"#offset",new double[]{x,y});}
    public void size(String p,double w,double h){overrides.put(key(p)+"#size",new double[]{w,h});}
    public void resetOffset(String p){overrides.remove(key(p)+"#offset");}
    public void choose(String p,String selected){load();Node n=nodes.get(key(p));if(n!=null)for(Node c:n.kids)visible(c.path,c.name.equals(selected));}
    public void replay(String p){overrides.put(key(p)+"#start",seconds());}
    public void resetClock(){since=seconds();}
    public void pressed(String p){pressed=key(p==null?"":p);}
    /** Left, top, width, height in actual Java GUI units (same units as screen click events). */
    public double[] bounds(String path){load();Node n=nodes.get(key(path));return n==null?new double[]{0,0,0,0}:new double[]{n.x*scale,n.y*scale,n.w*scale,n.h*scale};}
    public boolean shown(String p){Node n=nodes.get(key(p));return n!=null&&n.on;}
    public String hit(double x,double y){x/=scale;y/=scale;for(int i=order.size()-1;i>=0;i--){Node n=order.get(i);
        if(n.on&&n.type.equals("button")&&x>=n.x&&y>=n.y&&x<n.x+n.w&&y<n.y+n.h)return n.path;}return "";}
    private double tween(String type,double t){
        t=Math.max(0,Math.min(1,t));return switch(type){
            case "out_cubic"->1-Math.pow(1-t,3);case "out_quad"->1-(1-t)*(1-t);case "in_quad"->t*t;
            case "in_out_quad"->t<.5?2*t*t:1-Math.pow(-2*t+2,2)/2;case "in_out_sine"->-(Math.cos(Math.PI*t)-1)/2;
            case "out_back"->1+2.70158*Math.pow(t-1,3)+1.70158*Math.pow(t-1,2);default->t;};
    }
    private static double coordinate(JsonElement v,int axis,double extent){
        if(v==null||v.isJsonNull())return 0;
        if(v.isJsonArray())v=v.getAsJsonArray().get(axis);
        if(v.isJsonPrimitive()&&v.getAsJsonPrimitive().isNumber())return v.getAsDouble();
        String q=v.getAsString();if(q.endsWith("%"))return extent*Double.parseDouble(q.substring(0,q.length()-1))*.01;
        return Double.parseDouble(q);
    }
    private double value(JsonElement v,int axis,double extent,double t,double def){
        if(v==null)return def;if(!(v.isJsonPrimitive()&&v.getAsJsonPrimitive().isString()&&v.getAsString().startsWith("@")))return coordinate(v,axis,extent);
        String id=tail(v.getAsString());JsonObject a=defs.getAsJsonObject(id);if(a==null)return def;
        // At most four chained animation phases ship. Reduce bounded cycles before interpolation.
        String first=id;double original=t;
        for(int k=0;k<12;k++){
            double d=num(a,"duration",0);
            if(t>d&&d>0&&a.has("next")){t-=d;id=tail(s(a,"next",""));if(id.equals(first)){double cycle=original-t;if(cycle>0){t=original%cycle;original=t;}}
                a=defs.getAsJsonObject(id);if(a==null)return def;continue;}
            double f=tween(s(a,"easing","linear"),d>0?t/d:1);
            return coordinate(a.get("from"),axis,extent)*(1-f)+coordinate(a.get("to"),axis,extent)*f;
        }return def;
    }
    private static double anchor(String a,boolean horizontal){
        if(horizontal){if(a.contains("left"))return 0;if(a.contains("right"))return 1;}
        else{if(a.contains("top"))return 0;if(a.contains("bottom"))return 1;}return .5;
    }
    private double age(Node n,double now){return Math.max(0,now-(double)overrides.getOrDefault(n.path+"#start",since));}
    private void layout(Node n,double px,double py,double pw,double ph,boolean parentOn,double parentAlpha,double now){
        n.on=parentOn&&(boolean)overrides.getOrDefault(n.path+"#visible",!n.spec.has("visible")||n.spec.get("visible").getAsBoolean());
        if(!n.on){for(Node c:n.kids)if(c.on)hide(c);return;}
        var s=n.spec;double t=age(n,now);
        double[] sz=(double[])overrides.get(n.path+"#size"), off=(double[])overrides.get(n.path+"#offset");
        n.w=sz!=null?sz[0]:value(s.get("size"),0,pw,t,pw);n.h=sz!=null?sz[1]:value(s.get("size"),1,ph,t,ph);
        String from=s(s,"anchor_from","center"),to=s(s,"anchor_to","center");
        n.x=px+pw*anchor(from,true)-n.w*anchor(to,true)+(off!=null?off[0]:value(s.get("offset"),0,pw,t,0));
        n.y=py+ph*anchor(from,false)-n.h*anchor(to,false)+(off!=null?off[1]:value(s.get("offset"),1,ph,t,0));
        n.alpha=Math.max(0,Math.min(1,parentAlpha*value(s.get("alpha"),0,1,t,1)));
        for(Node c:n.kids)layout(c,n.x,n.y,n.w,n.h,true,n.alpha,now);
    }
    private void hide(Node n){n.on=false;for(Node c:n.kids)if(c.on)hide(c);}
    public void render(GuiGraphics g,int width,int height,double mouseX,double mouseY){
        load();
        scale=switch(definition){case "hud"->Math.min(1,Math.min(width/320.,height/200.));
            case "entity_book","entity_cargo"->Math.min(1,Math.min(width/310.,height/214.));
            default->Math.min(1,Math.min(width/380.,height/228.));};scale=Math.max(.01,scale);
        double now=seconds();layout(root,0,0,width/scale,height/scale,true,1,now);String hot=hit(mouseX,mouseY);
        g.pose().pushPose();g.pose().scale((float)scale,(float)scale,1);
        try{RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();for(Node n:order){
            if(!n.on||n.alpha<.003||n.w<=0||n.h<=0)continue;
            if(n.buttonPart!=null&&!n.buttonPart.equals(n.parentButton.equals(pressed)?"pressed":n.parentButton.equals(hot)?"hover":"default"))continue;
            if(n.type.equals("image"))image(g,n,now);else if(n.type.equals("label"))label(g,n);
        }}finally{g.setColor(1,1,1,1);g.pose().popPose();}
    }
    private void image(GuiGraphics g,Node n,double now){
        String tex=(String)overrides.getOrDefault(n.path+"#texture",n.texture);if(tex==null||tex.isEmpty()||tex.endsWith("/blank"))return;
        if(tex.equals("textures/ui/Black")){g.fill((int)Math.floor(n.x),(int)Math.floor(n.y),(int)Math.ceil(n.x+n.w),(int)Math.ceil(n.y+n.h),(int)(n.alpha*255)<<24);return;}
        String name=tex.substring(tex.lastIndexOf('/')+1).replace(".png","");
        JsonArray dim=dims.getAsJsonArray(name);if(dim==null)return;
        int tw=dim.get(0).getAsInt(),th=dim.get(1).getAsInt(),ow=tw,oh=th;int u=0,v=0;
        if(n.spec.has("uv_size")){var a=n.spec.getAsJsonArray("uv_size");ow=a.get(0).getAsInt();oh=a.get(1).getAsInt();}
        if(n.spec.has("uv")){JsonElement uv=n.spec.get("uv");if(uv.isJsonArray()){u=uv.getAsJsonArray().get(0).getAsInt();v=uv.getAsJsonArray().get(1).getAsInt();}else{
            JsonObject anim=defs.getAsJsonObject(tail(uv.getAsString()));var init=anim.getAsJsonArray("initial_uv");int frame=(int)(age(n,now)*num(anim,"fps",1))%(int)num(anim,"frame_count",1);
            u=init.get(0).getAsInt()+frame*(int)num(anim,"frame_step",ow);v=init.get(1).getAsInt()+(u/tw)*oh;u%=tw;}}
        double cut=(double)overrides.getOrDefault(n.path+"#clip",num(n.spec,"clip_ratio",0));if(cut>=1)return;
        double x=n.x,y=n.y,w=n.w,h=n.h;
        if(cut>0){String dir=s(n.spec,"clip_direction","left");if(dir.equals("down")){int crop=(int)Math.round(cut*oh);v+=crop;oh-=crop;y+=h*cut;h*=1-cut;}else{ow=(int)Math.round(ow*(1-cut));w*=1-cut;}}
        if(ow<=0||oh<=0||w<=0||h<=0)return;
        if(!tex.equals(n.locPath)){n.loc=ResourceLocation.fromNamespaceAndPath(NS,tex.endsWith(".png")?tex:tex+".png");n.locPath=tex;}
        RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();var clr=(float[])overrides.get(n.path+"#color");g.setColor(clr==null?n.r:clr[0],clr==null?n.g:clr[1],clr==null?n.b:clr[2],(float)n.alpha);
        g.pose().pushPose();g.pose().translate(x,y,0);g.pose().scale((float)(w/ow),(float)(h/oh),1);
        g.blit(n.loc,0,0,ow,oh,(float)u,(float)v,ow,oh,tw,th);g.pose().popPose();g.setColor(1,1,1,1);
    }
    private void label(GuiGraphics g,Node n){
        String text=(String)overrides.getOrDefault(n.path+"#text",n.label);if(text==null||text.isEmpty())return;
        var font=Minecraft.getInstance().font; double f=num(n.spec,"font_scale_factor",1)*(s(n.spec,"font_size","normal").equals("small")?.5:1);
        if (overrides.get(n.path+"#textScale") instanceof Double value) f=value;
        if (!definition.equals("hud")) f *= com.whitecloud233.modid.omniparticles.settings.client.LayoutPrefs.menuScale();
        if(f<=0)return; int c=(Math.max(4,(int)Math.round(n.alpha*255))<<24)|((int)(n.r*255)<<16)|((int)(n.g*255)<<8)|(int)(n.b*255);
        String[] lines=text.split("\\n",-1);boolean shadow=!n.spec.has("shadow")||n.spec.get("shadow").getAsBoolean();
        // Keep translated captions inside the authored control, without changing its hit box.
        for (String line : lines) {
            int width = font.width(line);
            if (width > 0) f = Math.min(f, n.w / width);
        }
        f = Math.min(f,n.h / (lines.length * font.lineHeight));
        double y=n.y+(n.h-lines.length*font.lineHeight*f)/2;
        for(String line:lines){double w=font.width(line)*f,x=switch(n.align){case "left"->n.x;case "right"->n.x+n.w-w;default->n.x+(n.w-w)/2;};
            g.pose().pushPose();g.pose().translate(x,y,0);g.pose().scale((float)f,(float)f,1);g.drawString(font,line,0,0,c,shadow);g.pose().popPose();y+=font.lineHeight*f;}
    }
}
