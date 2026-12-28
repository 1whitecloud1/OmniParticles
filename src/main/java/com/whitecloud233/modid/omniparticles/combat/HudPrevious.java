package com.whitecloud233.modid.omniparticles.combat;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import com.whitecloud233.modid.omniparticles.persistence.PlayerRecords;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

/** The previous-skill shortcut uses only confirmed equipment and keeps its save in this player's world.
 * A held finger, a refused request or a body-only focus cannot create a saved selection. */
@Mod.EventBusSubscriber(modid="omniparticles")
public final class HudPrevious {
    private static final String LAST="omniparticles.hud_last_skill",PRIOR="omniparticles.hud_prior_skill";
    private HudPrevious(){}
    private static boolean known(String k){return OrganArsenal.known(k)||Mobility.capable(k)||CombatLoadout.HINTS.containsKey(k);}
    @SubscribeEvent public static void observe(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!(e.player instanceof ServerPlayer p)||p.tickCount%4!=0||MorphSessions.current(p).nativeBody())return;
        var data=PlayerRecords.read(p);String sel=SpecialSkills.hudFocus(p,data.getCompound("omniparticles:combat").getString("selected"));
        if(!known(sel)||sel.equals(data.getString(LAST)))return;
        var row=PlayerRecords.edit(p);String old=row.getString(LAST);if(known(old))row.putString(PRIOR,old);row.putString(LAST,sel);
    }
    @Mod.EventBusSubscriber(modid="omniparticles",bus=Mod.EventBusSubscriber.Bus.MOD)
    public static final class Setup {
        @SubscribeEvent public static void setup(FMLCommonSetupEvent e){e.enqueueWork(()->OmniIntents.register("hud_previous",(p,arg,phase)->{
            if(phase!=OmniIntents.Phase.TAP||!arg.isEmpty())return;
            var data=PlayerRecords.read(p);String which=data.getString(PRIOR);
            if(!known(which))which=data.getString(LAST);
            if(!known(which)){CombatCooldowns.notice(p,"combat.omniparticles.loadout.no_previous");return;}
            String main=data.getCompound("omniparticles:combat").getString("selected"),current=SpecialSkills.hudFocus(p,main);
            if(which.equals(current)&&MorphSessions.current(p).form().equals("human")){
                if(CombatLoadout.HINTS.containsKey(which))CombatHooks.select(p,"off",phase);
                else SpecialSkills.select(p,"body",phase);
            }else if(CombatLoadout.HINTS.containsKey(which))CombatHooks.select(p,which,phase);
            else SpecialSkills.select(p,which,phase);
        }));}
    }
}
