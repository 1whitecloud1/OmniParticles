package com.whitecloud233.modid.omniparticles.qa;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.ui.MorphSettingsScreen;
import com.whitecloud233.modid.omniparticles.client.ui.MorphWheel;
import com.whitecloud233.modid.omniparticles.settings.AutoPreferences;
import com.whitecloud233.modid.omniparticles.settings.client.CartographyOverlay;
import com.whitecloud233.modid.omniparticles.settings.client.LayoutPrefs;
import com.whitecloud233.modid.omniparticles.settings.client.RoomView;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import java.util.function.Consumer;
import org.slf4j.LoggerFactory;

/** Runs exclusively in NativeQaDriver's isolated world. Press actual in-game screen buttons at their live
 * bounds. Known/unknown SDK visuals are not inferred from checks of toggle state. */
public final class UiExtrasSteps {
    private static final org.slf4j.Logger LOG=LoggerFactory.getLogger("OmniNativeQA");
    private static int before;private static boolean originalRim,changedRim,device,party,ready,entered,all,host,asked,drawn,removed,filtered,key,hostAtEntry,ownerAttempt;
    private static volatile BlockPos table;private static int mapGreen;private static boolean originalAbsorb;
    private UiExtrasSteps(){}
    private static void server(Minecraft mc,Consumer<ServerPlayer> f){var s=mc.getSingleplayerServer();var id=mc.player.getUUID();
        s.execute(()->{var p=s.getPlayerList().getPlayer(id);if(p!=null)f.accept(p);});}
    private static boolean click(Minecraft mc,String name){double[] b;
        if(mc.screen instanceof MorphWheel w)b=w.controlBounds(name);
        else if(mc.screen instanceof MorphSettingsScreen prefs)b=prefs.bounds(name);
        else return false;
        if(b[2]<=0||b[3]<=0)return false;double x=b[0]+b[2]/2,y=b[1]+b[3]/2;
        return mc.screen.mouseClicked(x,y,0)&&mc.screen.mouseReleased(x,y,0);
    }
    private static int bits(){int b=0;for(int i=0;i<AutoPreferences.ROWS.size();i++)if(RoomView.auto(AutoPreferences.ROWS.get(i).id()))b|=1<<i;return b;}
    // Texture produced from vanilla cartographic grass colour: measure it in the captured GL framebuffer,
    // not from the map backing texture or the SQL/Java state. Only this scenario's flat fixture uses this check.
    private static int green(Minecraft mc){
        var w=mc.getWindow();double sx=w.getWidth()/(double)w.getGuiScaledWidth(),sy=w.getHeight()/(double)w.getGuiScaledHeight();
        try(var frame=Screenshot.takeScreenshot(mc.getMainRenderTarget())){
            int count=0;for(int y=10;y<97;y+=2)for(int x=w.getGuiScaledWidth()-98;x<w.getGuiScaledWidth()-10;x+=2){
                int raw=frame.getPixelRGBA(Math.min(frame.getWidth()-1,(int)(x*sx)),Math.min(frame.getHeight()-1,(int)(y*sy)));
                int r=raw&255,g=raw>>>8&255,b=raw>>>16&255;
                if(g>r+20&&g>b+40&&r>40&&r<150&&b<75)count++;
            }return count;
        }
    }
    public static void step(Minecraft mc,int t){
        switch(t){
            case 0->{if(mc.screen!=null)mc.setScreen(null);OmniInput.send("restore","",Phase.TAP);RoomView.request();
                originalRim=LayoutPrefs.enabled("first_person_border");table=null;}
            case 8->{ready=RoomView.ready();hostAtEntry=RoomView.host();host=hostAtEntry;party=RoomView.party();before=bits();originalAbsorb=RoomView.absorb();
                KeyMapping.click(OmniInput.wheel().getKey());}
            case 14->{key=mc.screen instanceof MorphWheel;if(!key)mc.setScreen(new MorphWheel());}
            case 22->click(mc,"wheel/categories/auto");
            case 29->click(mc,"wheel/outer/slot1");
            case 36->entered=mc.screen instanceof MorphSettingsScreen;
            case 38->asked=click(mc,"all");
            case 48->{int result=bits(),expected=(before&AutoPreferences.ALL_MASK)==AutoPreferences.ALL_MASK?
                before&~AutoPreferences.ALL_MASK:before|AutoPreferences.ALL_MASK;all=ready&&asked&&result==expected;click(mc,"filter");}
            case 52->{filtered=mc.screen instanceof MorphSettingsScreen&&click(mc,"filter");}
            case 60->click(mc,"touch");
            case 67->click(mc,"next");
            case 73->click(mc,"row0");
            case 79->{changedRim=LayoutPrefs.enabled("first_person_border")!=originalRim;}
            case 85->{if(changedRim)click(mc,"row0");device=changedRim&&LayoutPrefs.enabled("first_person_border")==originalRim;}
            case 88->click(mc,"auto"); // let the authored tree redraw from local page 2 (no row4) before clicking
            case 93->{if(hostAtEntry)ownerAttempt=click(mc,"row5");}
            case 99->{host=hostAtEntry&&ownerAttempt&&RoomView.absorb()!=originalAbsorb;if(host)click(mc,"row5");}
            case 101->{if(mc.screen!=null)mc.setScreen(null);}
            case 120->server(mc,p->{var q=p.blockPosition().south(3);if(p.level().hasChunkAt(q)&&p.level().getBlockState(q).isAir()){
                p.serverLevel().setBlock(q,Blocks.CARTOGRAPHY_TABLE.defaultBlockState(),3);table=q;
                p.connection.teleport(p.getX(),p.getY(),p.getZ(),0,20);}});
            case 131->OmniInput.send("mimic_scan","",Phase.PRESS);
            case 133->OmniInput.send("mimic_scan","",Phase.RELEASE);
            case 151->{mapGreen=green(mc);drawn=CartographyOverlay.active()&&mapGreen>=30;}
            case 158->OmniInput.send("restore","",Phase.TAP);
            case 172->{removed=!CartographyOverlay.active();if(table!=null)server(mc,p->{if(p.level().getBlockState(table).is(Blocks.CARTOGRAPHY_TABLE))p.serverLevel().removeBlock(table,false);});}
            case 184->{boolean restored=bits()==before&&LayoutPrefs.enabled("first_person_border")==originalRim&&RoomView.absorb()==originalAbsorb;
                boolean pass=ready&&entered&&all&&filtered&&host&&device&&drawn&&removed&&restored;
                LOG.info("OMNI_UI_EXTRAS pass={} keyOpened={} ready={} party={} entered={} allExcludes5={} filter={} hostAtEntry={} ownerAttempt={} ownerToggle={} localRimRestored={} cartographyGreenPixels={} mapVisible={} restored={} allRestored={}",pass,key,ready,party,entered,all,filtered,hostAtEntry,ownerAttempt,host,device,mapGreen,drawn,removed,restored);
                if(!pass)throw new IllegalStateException("settings/map entry-point acceptance failed; inspect OMNI_UI_EXTRAS");}
        }
        if(t>=102&&t<102+AutoPreferences.ROWS.size()){int i=t-102;String k=AutoPreferences.ROWS.get(i).id();if(RoomView.auto(k)!=((before&(1<<i))!=0))RoomView.toggleAuto(k);}
    }
}
