package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.render.AttachedOrganRenderer;
import com.whitecloud233.modid.omniparticles.client.render.BodyCoatRenderer;
import com.whitecloud233.modid.omniparticles.client.render.CombatAppearance;
import com.whitecloud233.modid.omniparticles.client.render.CoreLoanBody;
import com.whitecloud233.modid.omniparticles.client.ui.HudStatus;
import com.whitecloud233.modid.omniparticles.elements.client.ElementPalette;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxRenderer;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import org.slf4j.LoggerFactory;

/** Controls used by the survival HUD. No FX packet, lease, shader or cooldown is fabricated.
 * Each element holds the same real six-second cooldown. GPU prefix and survivor probes are
 * separate from the projectile. Final case casts with both a real injury and a worn halo. */
public final class GravityElementBodySteps {
    private static final org.slf4j.Logger LOG=LoggerFactory.getLogger("OmniGravityQA");
    private static final String[] COATS={"steam","storm","pulse","lantern","water","amber","water"};
    private static final int[] CODES={1,2,3,4,5,6,5};
    private static final int START=20,SPAN=128;
    private static final List<Item> GOODS=List.of(Items.POWDER_SNOW_BUCKET,Items.MAGMA_BLOCK,Items.OBSIDIAN,
            Items.LIGHTNING_ROD,Items.SLIME_BLOCK,Items.REDSTONE_BLOCK,Items.OAK_LEAVES,Items.GLOWSTONE,
            Items.SPONGE,Items.SEA_LANTERN,Items.HONEY_BLOCK,Items.AMETHYST_BLOCK);
    private static ItemStack[] saved;
    private static CameraType prior;
    private static final Set<String> passed=new HashSet<>();
    private static int checks,failures;
    private static long flowBase,drawBase,fxBase;
    private static String label;
    private GravityElementBodySteps(){}
    public static boolean captureAt(int t){return false;}
    public static void step(Minecraft mc,int t){
        if(t==0){
            checks=failures=0;passed.clear();
            prior=mc.options.getCameraType();mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            mc.player.setYRot(0);mc.player.setXRot(-3);
            tap("restore","");tap("special","clear_organs");
            server(mc,p->{p.setGameMode(GameType.SURVIVAL);p.setHealth(p.getMaxHealth());
                saved=new ItemStack[GOODS.size()];
                for(int i=0;i<GOODS.size();i++){saved[i]=p.getInventory().getItem(10+i).copy();p.getInventory().setItem(10+i,new ItemStack(GOODS.get(i)));}});
        }
        if(t==5)tap("select_base_form","human");
        if(t<START)return;
        int k=(t-START)/SPAN,dt=(t-START)%SPAN;
        if(k>=COATS.length)return;
        String id=COATS[k];int code=CODES[k];boolean overlap=k==6;
        switch(dt){
            case 0 -> {label=overlap?"water-injured-halo":id;
                tap("loadout","human/"+id+"/singularity");fxBase=BedrockFxRenderer.drawnCount(22,0);}
            case 2 -> {if(overlap)tap("special","halo");}
            case 5 -> {if(overlap)server(mc,p->{p.getFoodData().setFoodLevel(16);p.hurt(p.damageSources().generic(),4);});}
            case 8 -> {if(overlap)tap("focus_skill","singularity");}
            case 12 -> {
                ok("equipped",!mc.player.isCreative()&&"singularity".equals(HudStatus.client().focus())&&ElementPalette.coatCode(mc.player)==code,
                    "coat="+ElementPalette.coatCode(mc.player)+" focus="+HudStatus.client().focus());
                var prev=CoreLoanBody.lastDraw(mc.player);drawBase=prev==null?0:prev.serial();tap("primary","");
            }
            case 21 -> probe(9);
            case 26 -> {
                var d=CoreLoanBody.lastDraw(mc.player);var gear=CombatAppearance.look(mc.player);
                boolean active=gear!=null&&!gear.coreMask().isEmpty()&&d!=null&&d.serial()>drawBase&&d.coat()==code;
                ok("real-coat-and-core",active&&d.mode()==(overlap?2:1)&&(overlap?d.hidden()>240:d.hidden()==240)
                    &&BedrockFxRenderer.drawnCount(22,0)>fxBase&&coreWord(code),
                    "body="+d+" fxWord="+currentWord()+" "+HudStatus.client().buttons().phase());
                if(!overlap)ok("borrowed-prefix-invisible",sample(9,false),"probe="+BodyCoatRenderer.flowSample());
                else ok("wound-halo-not-repainted",active&&gear.haloOn()&&gear.haloCells()>0
                    &&gear.hidden().cardinality()>d.hidden()&&mc.player.getHealth()<mc.player.getMaxHealth(),
                    "body="+d+" hidden="+(gear==null?-1:gear.hidden().cardinality())+" hp="+mc.player.getHealth());
                probe(10);shot(mc,"pull");
            }
            case 31 -> {
                ok("surviving-body-on-gpu",sample(10,true),"probe="+BodyCoatRenderer.flowSample());
                if(k==4)tap("equip_element","storm");
            }
            case 39 -> {
                if(k==4){var d=CoreLoanBody.lastDraw(mc.player);
                    ok("switch-body-not-core",d!=null&&d.coat()==2&&d.mode()==1&&coreWord(5),"body="+d+" fxWord="+currentWord());}
                tap("secondary","");
            }
            case 44 -> {if(!overlap)probe(9);}
            case 49 -> {
                if(!overlap){var d=CoreLoanBody.lastDraw(mc.player);
                    ok("returned-in-current-coat",d!=null&&d.mode()==0&&d.coat()==(k==4?2:code)
                      &&sample(9,true)&&BedrockFxRenderer.activeCount(22,0)==0,"body="+d+" probe="+BodyCoatRenderer.flowSample());
                    shot(mc,"returned");}
                else {
                    var g=CombatAppearance.look(mc.player);
                    ok("core-clears-wound-and-halo-stay",g!=null&&g.coreMask().isEmpty()&&g.haloOn()
                        &&g.hidden().cardinality()>g.haloCells()&&mc.player.getHealth()<mc.player.getMaxHealth(),
                        "hp="+mc.player.getHealth()+" remaining="+(g==null?-1:g.hidden().cardinality()));
                    LOG.info("OMNI_GRAVITY_ELEMENT_RESULT pass={} checks={} failed={} expected=36 survival={} world={}",
                        failures==0&&checks==36,checks,failures,!mc.player.isCreative(),mc.getSingleplayerServer().getWorldData().getLevelName());
                    LOG.info("OMNI_GRAVITY_ELEMENT_DONE checks={} failures={}",checks,failures);
                    BodyCoatRenderer.probeFlow(0);tap("special","clear_organs");tap("restore","");mc.options.setCameraType(prior);
                    server(mc,p->{p.setHealth(p.getMaxHealth());p.getFoodData().setFoodLevel(20);
                        if(saved!=null)for(int i=0;i<saved.length;i++)p.getInventory().setItem(10+i,saved[i]);});
                }
            }
            default -> {}
        }
    }
    private static int currentWord(){return BedrockFxRenderer.activeCues(22,0).stream()
        .mapToInt(c->Math.round(c.b()[3])&7).findFirst().orElse(-1);}
    private static boolean coreWord(int code){return currentWord()==code;}
    private static void probe(int mode){
        var prev=BodyCoatRenderer.flowSample();flowBase=prev==null?0:prev.serial();BodyCoatRenderer.probeFlow(mode);
    }
    private static boolean sample(int mode,boolean visible){
        var s=BodyCoatRenderer.flowSample();return s!=null&&s.serial()>flowBase&&s.mode()==mode&&(visible?s.fragments()>0:s.fragments()==0);
    }
    private static void ok(String key,boolean yes,String details){
        String tag=label+"/"+key;checks++;if(!yes||!passed.add(tag)){failures++;yes=false;}
        LOG.info("OMNI_GRAVITY_ELEMENT_CHECK {} {} {}",yes?"PASS":"FAIL",tag,details);
    }
    private static void shot(Minecraft mc,String phase){
        String tag=label+"-"+phase,file=mc.getSingleplayerServer().getWorldData().getLevelName()+"-gravity-element-"+tag+".png";
        Screenshot.grab(mc.gameDirectory,file,mc.getMainRenderTarget(),msg->LOG.info("OMNI_GRAVITY_ELEMENT_FRAME {} {}",tag,msg.getString()));
    }
    private static void server(Minecraft mc,Consumer<ServerPlayer> f){var s=mc.getSingleplayerServer();
        var id=mc.player.getUUID();s.execute(()->{var p=s.getPlayerList().getPlayer(id);if(p!=null)f.accept(p);});}
    private static void tap(String intent,String v){OmniInput.send(intent,v,Phase.TAP);}
}
