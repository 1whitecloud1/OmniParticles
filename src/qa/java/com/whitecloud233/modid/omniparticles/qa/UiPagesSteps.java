package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.ui.*;
import com.whitecloud233.modid.omniparticles.guide.GuideItems;
import com.whitecloud233.modid.omniparticles.mimic.MimicJournal;
import com.whitecloud233.modid.omniparticles.mimic.client.*;
import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import com.whitecloud233.modid.omniparticles.settings.client.RoomView;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import org.lwjgl.glfw.GLFW;
import org.slf4j.LoggerFactory;

/** Uses a fresh native driver's world. Actual GUI clicks, authoritative packets and inventory changes. */
public final class UiPagesSteps {
    private static final org.slf4j.Logger log=LoggerFactory.getLogger("OmniUiPages");
    private static int checks,fails,before;
    private static String startMode;private static boolean keyFallback;
    private static void check(boolean b,String name){checks++;if(!b)fails++;log.info("OMNI_UI_PAGES_CHECK {} {}",b?"PASS":"FAIL",name);}
    public static boolean captureAt(int t){return switch(t){case 18,30,42,62,88,113,137,171,183,216,237,254->true;default->false;};}
    private static void click(Screen s,double x,double y){s.mouseClicked(x,y,0);s.mouseReleased(x,y,0);}
    private static void click(Screen s,double[] b){if(b!=null&&b.length==4&&b[2]>0&&b[3]>0)click(s,b[0]+b[2]/2,b[1]+b[3]/2);}
    private static void book(Minecraft m,int x,int y){if(m.screen instanceof GuideScreen g){int[] p=g.paperPoint(x,y);click(g,p[0],p[1]);}}
    private static void bookKey(Minecraft m,int k){if(m.screen instanceof GuideScreen g)g.keyPressed(k,0,0);}
    private static void journal(Minecraft m,String p){if(m.screen instanceof MimicJournalScreen g)click(g,g.controlBounds("book/"+p));}
    private static void cargo(Minecraft m,int n){if(m.screen instanceof JournalCargoScreen g)click(g,g.controlBounds("cargo/slot"+n));}
    private static void wheel(Minecraft m,String n){if(m.screen instanceof MorphWheel w)click(w,w.controlBounds("wheel/"+n));}
    private static void drawer(Minecraft m,String n){if(m.screen instanceof MorphDrawer d)click(d,d.controlBounds("drawer/"+n));}
    private static void enterBook(Minecraft m){if(m.screen!=null)m.setScreen(null);if(m.isWindowActive())KeyMapping.click(OmniInput.binding("mimic_catalog").getKey());
        else {keyFallback=true;m.setScreen(new MimicJournalScreen());}}
    private static int count(Minecraft m){int total=0;for(var it:m.player.getInventory().items)if(it.is(Items.COBBLESTONE))total+=it.getCount();return total;}
    private static void server(Minecraft m,java.util.function.Consumer<net.minecraft.server.level.ServerPlayer> f){
        var s=m.getSingleplayerServer();if(s==null||!s.getWorldData().getLevelName().startsWith("omni-native-"))throw new IllegalStateException("Requires isolated fresh world");
        var id=m.player.getUUID();s.execute(()->{var p=s.getPlayerList().getPlayer(id);if(p!=null)f.accept(p);});}
    public static void step(Minecraft m,int tick){
        switch(tick){
            case 0->{m.setScreen(null);server(m,p->{p.setGameMode(GameType.SURVIVAL);p.getInventory().setItem(0,new ItemStack(GuideItems.HANDBOOK.get()));p.inventoryMenu.broadcastChanges();});}
            case 7->{m.player.getInventory().selected=0;m.gameMode.useItem(m.player,InteractionHand.MAIN_HAND);}
            case 16->{check(m.screen instanceof GuideScreen g&&g.viewId().equals("HOME/0/0/0"),"hand-held book opened home");if(m.screen instanceof GuideScreen g)log.info("OMNI_UI_PAGES_BOOK_ART {}",g.artwork());}
            case 23->book(m,237,41);
            case 29->check(m.screen instanceof GuideScreen g&&g.viewId().startsWith("CATEGORY/0/"),"chapter selected by physical bounds");
            case 35->book(m,237,41);
            case 41->check(m.screen instanceof GuideScreen g&&g.viewId().equals("ENTRY/0/0/0"),"two facing authored entry pages");
            case 46,54->bookKey(m,GLFW.GLFW_KEY_PAGE_DOWN);
            case 61->check(m.screen instanceof GuideScreen g&&g.viewId().equals("ENTRY/0/0/2"),"sixth authored craft recipe page");
            case 66->bookKey(m,GLFW.GLFW_KEY_BACKSPACE);
            case 69->{check(m.screen instanceof GuideScreen g&&g.viewId().startsWith("CATEGORY/"),"return preserves directory");if(m.screen!=null)m.screen.onClose();}
            case 75->enterBook(m);
            case 87->{boolean ok=m.screen instanceof MimicJournalScreen s&&s.visiblePage()!=null&&s.visiblePage().rows().size()==8&&s.controlShown("book/row7");
                check(ok,"independent eight-tile journal");startMode=RoomView.mode();}
            case 90->journal(m,"next");
            case 96->{check(m.screen instanceof MimicJournalScreen s&&s.visiblePage()!=null&&s.visiblePage().query().startsWith("e.2."),"changes source category");
                journal(m,"prev");}
            case 101,106->{if(!RoomView.mode().equals("party"))journal(m,"mode");}
            case 109->journal(m,"row3");
            case 115->journal(m,"variant");
            case 122->{boolean ok=m.screen instanceof MimicJournalScreen s&&s.visiblePage()!=null&&s.visiblePage().rows().get(3).formId().equals("sheep")&&s.visiblePage().rows().get(3).variant()==1;
                check(ok,"actual room mode and second sheep dye");journal(m,"right");}
            case 129->{boolean ok=m.screen instanceof MimicJournalScreen s&&s.visiblePage()!=null&&s.visiblePage().index()==1&&s.visiblePage().rows().get(0).formId().equals("donkey");
                check(ok,"pagination to donkey");journal(m,"row0");}
            case 139->journal(m,"choose");
            case 147->{var tag=MimicView.sample(m.player);check(tag!=null&&"donkey".equals(tag.getString("Species")),"real authoritative transform from book");server(m,p->{
                p.getInventory().setItem(0,new ItemStack(Items.COBBLESTONE,7));p.inventoryMenu.broadcastChanges();});}
            case 154->{m.player.getInventory().selected=0;before=count(m);OmniInput.send("secondary","",OmniIntents.Phase.TAP);}
            case 165->check(m.screen instanceof JournalCargoScreen s&&s.visibleCargo().capacity()==15&&s.controlShown("cargo/slot14")&&!s.controlShown("cargo/slot15"),"donkey opens authored cargo; capacity mask");
            case 174->cargo(m,0);
            case 182->check(m.screen instanceof JournalCargoScreen s&&s.visibleCargo().slots().get(0).count()==7&&count(m)==before-7,"deposit exact held seven");
            case 187->cargo(m,0);
            case 196->{check(m.screen instanceof JournalCargoScreen s&&s.visibleCargo().slots().get(0).count()==0&&count(m)==before,"withdraw seven without loss or dupe");
                if(m.screen!=null)m.screen.onClose();OmniInput.send("restore","",OmniIntents.Phase.TAP);}
            case 201->{if(m.isWindowActive())KeyMapping.click(OmniInput.wheel().getKey());else{keyFallback=true;m.setScreen(new MorphWheel());}}
            case 206->wheel(m,"categories/entities");
            case 211->{if(m.screen instanceof MorphWheel w){String key=null;for(int i=0;i<4;i++)if(w.controlShown("wheel/outer/slot"+i))key="outer/slot"+i;if(key!=null)wheel(m,key);}}
            case 219->{boolean ok=m.screen instanceof MorphDrawer s&&s.visiblePage()!=null&&!s.visiblePage().blocks()&&s.controlShown("drawer/entities");check(ok,"wheel -> full entity journal drawer");drawer(m,"row3");}
            case 224->drawer(m,"star");
            case 230->{check(m.screen instanceof MorphDrawer s&&s.visiblePage()!=null&&s.visiblePage().rows().get(3).favorite(),"favorite saved and read from server");drawer(m,"blocks");}
            case 238->{check(m.screen instanceof MorphDrawer s&&s.visiblePage()!=null&&s.visiblePage().blocks()&&s.controlShown("drawer/blocks"),"block tab uses same authored drawer");drawer(m,"back");}
            case 241->{wheel(m,"categories/mixture");}
            case 245->{if(m.screen instanceof MorphWheel w&&w.controlShown("wheel/outer_next"))wheel(m,"outer_next");}
            case 249->{if(m.screen instanceof MorphWheel w){String key=null;for(int i=0;i<4;i++)if(w.controlShown("wheel/outer/slot"+i))key="outer/slot"+i;if(key!=null)wheel(m,key);}}
            case 255->{check(m.screen instanceof MorphDrawer s&&s.controlShown("drawer/shell_book")&&s.controlShown("drawer/free"),"wheel mixture -> recipe workbench");drawer(m,"core_book");}
            case 261->{check(m.screen instanceof MorphDrawer s&&s.visiblePage()!=null&&s.visiblePage().blocks(),"workbench samples from block journal");if(m.screen!=null)m.setScreen(null);
                if(startMode!=null&&!startMode.equals(RoomView.mode()))RoomView.toggle("mode");}
            case 264->{if(startMode!=null&&!startMode.equals(RoomView.mode()))RoomView.toggle("mode");
                log.info("OMNI_UI_PAGES_RESULT pass={} checks={} failures={} windowFocusFallback={}",fails==0,checks,fails,keyFallback);}
        }
    }
}
