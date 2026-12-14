package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.render.AttachedOrganRenderer;
import com.whitecloud233.modid.omniparticles.client.render.CombatAppearance;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import java.util.ArrayList;
import java.util.function.Consumer;
import org.slf4j.LoggerFactory;

/** Disposable single-player survival. Probe actual passed fragments per attached organ, with no detached FX credited. */
public final class AttachedOrganSteps {
    private static final String[] N={"wings","halo","claw"};
    private static final String[] BASE={"cube","ball","puddle","ribbon","swarm","paper","sand","shell"};
    private static final String[] COAT={"steam","storm","pulse","lantern","water","amber","clear","steam"};
    private static final org.slf4j.Logger LOG=LoggerFactory.getLogger("OmniNativeQA");
    private static CameraType camera;
    private static int checks,failed;
    private static final ArrayList<String> misses=new ArrayList<>();
    private AttachedOrganSteps(){}
    private static void tap(String k,String v){OmniInput.send(k,v,Phase.TAP);}
    private static void shot(Minecraft mc,String tag){String world=mc.getSingleplayerServer().getWorldData().getLevelName();
        Screenshot.grab(mc.gameDirectory,world+"-attached-"+tag+".png",mc.getMainRenderTarget(),msg->LOG.info("OMNI_ATTACHED_FRAME {} {}",tag,msg.getString()));}
    private static void check(String k,boolean ok,String detail){checks++;if(!ok){failed++;misses.add(k);}
        LOG.info("OMNI_ATTACHED_CHECK {} pass={} {}",k,ok,detail);}
    private static void probe(boolean eyes,int mask){for(int i=0;i<3;i++)if((mask&(1<<i))!=0)AttachedOrganRenderer.probe(eyes,i);}
    private static void expect(String k,boolean eyes,int mask) {for(int i=0;i<3;i++)if((mask&(1<<i))!=0){
        int n=AttachedOrganRenderer.samples(eyes,i);check(k+"_"+N[i],n>0,"passedFragments="+n+" draws="+AttachedOrganRenderer.draws(eyes,i));}}
    private static void server(Minecraft mc,Consumer<ServerPlayer> fn){var s=mc.getSingleplayerServer();var id=mc.player.getUUID();
        s.execute(()->{var p=s.getPlayerList().getPlayer(id);if(p!=null)fn.accept(p);});}
    public static void step(Minecraft mc,int t){
        if(t==0){checks=failed=0;misses.clear();camera=mc.options.getCameraType();mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            tap("restore","");server(mc,p->{p.getInventory().clearContent();p.getInventory().selected=8;
                var mats=new net.minecraft.world.item.Item[]{Items.POWDER_SNOW_BUCKET,Items.MAGMA_BLOCK,Items.OBSIDIAN,Items.LIGHTNING_ROD,
                    Items.SLIME_BLOCK,Items.REDSTONE_BLOCK,Items.OAK_LEAVES,Items.GLOWSTONE,Items.SPONGE,Items.SEA_LANTERN,Items.HONEY_BLOCK,Items.AMETHYST_BLOCK};
                for(int i=0;i<mats.length;i++)p.getInventory().setItem(i+9,new ItemStack(mats[i]));
                p.connection.teleport(p.getX(),p.getY(),p.getZ(),-32f,10f);});
            for(int i=0;i<3;i++)check("link_"+N[i],AttachedOrganRenderer.ready(i),"original attached stage");}
        if(t==5){mc.player.getInventory().selected=8;mc.player.connection.send(new net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket(8));tap("select_base_form","human");}
        if(t==29)tap("special","wings");if(t==48)probe(false,1);if(t==51){expect("human_neutral",false,1);shot(mc,"human-wings");}
        if(t==54)tap("special","halo");if(t==72)probe(false,3);if(t==75){expect("human_neutral_two",false,3);shot(mc,"human-wings-halo");}
        if(t==79)tap("special","claw");if(t==99)probe(false,7);if(t==102){expect("human_neutral_three",false,7);shot(mc,"human-all");}
        if(t==105){mc.options.setCameraType(CameraType.FIRST_PERSON);probe(true,6);}
        if(t==109){expect("owner_eye",true,6);shot(mc,"first-halo-claw");}
        if(t==112)OmniInput.send("primary","",Phase.PRESS);
        if(t==118){var r=CombatAppearance.look(mc.player);check("charged_socket",r!=null&&r.claw()==1,"phase="+(r==null?-2:r.claw()));probe(true,4);}
        if(t==121){expect("charge_first",true,4);shot(mc,"first-charge");}
        if(t==126)OmniInput.send("primary","",Phase.RELEASE);
        if(t==133)mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if(t==141)tap("special","detach:claw");
        if(t==146){int g=AttachedOrganRenderer.growth()>>12&63;check("return_in_progress",g>0&&g<63,"growth="+g);}
        if(t==153)tap("special","claw");
        if(t>=170&&t<362){
            int n=(t-170)/24,k=(t-170)%24;
            if(k==0){tap("select_base_form",BASE[n]);tap("equip_element",COAT[n]);}
            if(k==20)probe(false,7);
            if(k==23){
                var r=CombatAppearance.look(mc.player);
                var form=ClientMorphs.current(mc.player).form();
                check(BASE[n]+"_state",BASE[n].equals(form)&&r!=null&&r.wingOn()&&r.haloOn()&&r.clawOn(),"form="+form+" elements="+(r==null?-2:r.element()));
                expect(BASE[n]+"_"+COAT[n],false,7);shot(mc,BASE[n]+"-"+COAT[n]);
            }
        }
        if(t==363)tap("special","clear_organs");
        if(t==381){int m=AttachedOrganRenderer.mask();check("all_returned",m==0,"mask="+m);
            tap("equip_element","clear");tap("restore","");mc.options.setCameraType(camera);
            LOG.info("OMNI_ATTACHED_RESULT pass={} checks={} failures={} missing={} realSurvival={} detachedCredits=0",failed==0,checks,failed,misses,!mc.player.isCreative());}
    }
}
