package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.render.CombatAppearance;
import com.whitecloud233.modid.omniparticles.client.ui.HudStatus;
import com.whitecloud233.modid.omniparticles.elements.client.ElementPalette;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.LoggerFactory;
import java.util.function.Consumer;

/** Real client intents and server-replicated HUD/equipment only. Test fixture/environment is isolated. */
public final class DiscreteLoadoutSteps {
    private static int checks;
    private static BlockPos roof;
    private static BlockState previousBlock;
    private static GameType beforeMode;
    private DiscreteLoadoutSteps() {}
    private static void send(String key,String value){if(!OmniInput.send(key,value,Phase.TAP))throw new IllegalStateException(key);}
    private static void focus(String v){send("focus_skill",v);}
    private static void kit(String v){send("loadout",v);}
    private static void edge(String key,Phase phase){OmniInput.send(key,"",phase);}
    private static void server(Minecraft mc,Consumer<ServerPlayer> f){var s=mc.getSingleplayerServer();var id=mc.player.getUUID();s.execute(()->{var p=s.getPlayerList().getPlayer(id);if(p!=null)f.accept(p);});}
    private static boolean sockets(Minecraft mc,boolean w,boolean h,boolean c){var a=CombatAppearance.look(mc.player);return a!=null&&a.wingOn()==w&&a.haloOn()==h&&a.clawOn()==c;}
    private static void ok(boolean yes,String label){LoggerFactory.getLogger("OmniDiscreteQA").info("OMNI_DISCRETE_CHECK {} {}",yes?"PASS":"FAIL",label);if(!yes)throw new IllegalStateException(label);checks++;}
    private static boolean row(Minecraft mc,String form,String main,String focus,int coat){var s=HudStatus.client();return form.equals(ClientMorphs.current(mc.player).form())&&main.equals(s.main())&&focus.equals(s.focus())&&ElementPalette.coatCode(mc.player)==coat;}
    public static void step(Minecraft mc,int t){
        switch(t){
            case 0->{checks=0;roof=null;previousBlock=null;beforeMode=null;send("restore","");send("equip_element","clear");
                server(mc,p->{beforeMode=p.gameMode.getGameModeForPlayer();p.setGameMode(GameType.CREATIVE);});}
            case 7->send("special","wings");
            case 17->{ok(row(mc,"human","","wings",0)&&sockets(mc,true,false,false),"selecting first attachment from native legally opens human");send("combat","cannon");}
            case 25->kit("human/pulse/cannon");
            case 32->send("special","halo");
            case 39->send("special","claw");
            case 50->{ok(row(mc,"human","cannon","claw",3)&&sockets(mc,true,true,true),"all 3 sockets plus coated main coexist");ok("claw".equals(HudStatus.client().lastOrgan()),"server records last worn focus");focus("next");}
            case 59->{ok(row(mc,"human","cannon","cannon",3),"K returns to main");focus("next");}
            case 68->{ok("claw".equals(HudStatus.client().focus()),"K returns to last organ, not first slot");edge("primary",Phase.PRESS);}
            case 71->focus("next");
            case 76->edge("primary",Phase.RELEASE);
            case 84->{ok("cannon".equals(HudStatus.client().focus())&&CombatAppearance.look(mc.player).claw()==0,"focus cancelled claw hold; stale release not replayed");send("combat","deconstruct");}
            case 93->edge("primary",Phase.PRESS);
            case 100->{ok("beam".equals(HudStatus.client().buttons().phase()),"server H is channeling deconstruction");focus("halo");}
            case 104->edge("primary",Phase.RELEASE);
            case 110->{var g=CombatAppearance.look(mc.player);ok(g!=null&&Integer.bitCount(g.halo())==g.haloMax()&&row(mc,"human","deconstruct","halo",3),"stale H release does not fire newly focused halo");send("select_base_form","ball");}
            case 120->{ok(row(mc,"ball","","halo",3)&&sockets(mc,true,true,true),"body handoff suspends main and retains three worn plus input focus");kit("ball/none/cannon");}
            case 130->{ok(row(mc,"ball","","halo",3),"illegal non-human main did not clear the coat");focus("next");}
            case 139->{ok("claw".equals(HudStatus.client().focus()),"no main: body/wing/halo/claw fixed order");kit("human/storm/singularity");}
            case 150->{ok(row(mc,"human","singularity","singularity",2)&&sockets(mc,true,true,true),"atomic human, storm & singularity selection");send("special","detach:halo");}
            case 154->focus("halo");
            case 160->{ok(sockets(mc,true,false,true)&&"singularity".equals(HudStatus.client().focus()),"stale focus cannot re-equip removed halo");edge("primary",Phase.TAP);}
            case 168->{ok(java.util.Set.of("flight","pull").contains(HudStatus.client().buttons().phase()),"H launches real singularity, phase replicated");edge("secondary",Phase.TAP);}
            case 178->{var b=HudStatus.client().buttons();ok("ready".equals(b.phase())&&b.primaryTicks()>0&&b.primaryTotal()==120,"J detonates; actual H cooldown remains");send("special","detach:claw");}
            case 181->focus("next");
            case 189->{ok(row(mc,"human","singularity","",2)&&sockets(mc,true,false,false),"removing last organ makes K return to body");server(mc,p->p.setGameMode(GameType.SURVIVAL));}
            case 194->kit("human/free/cannon");
            case 202->{ok(row(mc,"human","cannon","cannon",0)&&sockets(mc,true,false,false),"survival missing free pair -> pure selected tactic, never previous coat");server(mc,p->p.setGameMode(GameType.CREATIVE));}
            case 205->kit("cube/storm/wings");
            case 213->{ok(row(mc,"cube","","wings",2),"established starting state for rejection");server(mc,p->{roof=p.blockPosition().above();previousBlock=p.serverLevel().getBlockState(roof);p.serverLevel().setBlockAndUpdate(roof,Blocks.STONE.defaultBlockState());});}
            case 217->kit("human/water/cannon");
            case 225->{boolean intact=row(mc,"cube","","wings",2)&&sockets(mc,true,false,false);server(mc,p->{if(roof!=null&&previousBlock!=null)p.serverLevel().setBlockAndUpdate(roof,previousBlock);if(beforeMode!=null)p.setGameMode(beforeMode);});ok(intact,"solid low ceiling denies human: old body/coat/attached focus intact");}
            case 228->{send("restore","");LoggerFactory.getLogger("OmniDiscreteQA").info("OMNI_DISCRETE_DONE checks={}",checks);}
        }
    }
}
