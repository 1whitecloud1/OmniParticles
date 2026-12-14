package com.whitecloud233.modid.omniparticles.settings.client;

import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import com.whitecloud233.modid.omniparticles.settings.AutoPreferences;
import com.whitecloud233.modid.omniparticles.settings.RoomRules;
import com.whitecloud233.modid.omniparticles.settings.SettingsWire.Snapshot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Do not show an old world's host flag or optimistic toggle. Confirmed server results only. */
@Mod.EventBusSubscriber(modid="omniparticles",value=Dist.CLIENT)
public final class RoomView {
    private static Snapshot cache;private static ClientLevel world;
    private RoomView() {}
    public static void receive(Snapshot r){var mc=Minecraft.getInstance();
        if(mc.player==null||mc.level==null||!mc.player.getUUID().equals(r.owner())||!mc.level.dimension().location().equals(r.dimension()))return;
        cache=r;world=mc.level;}
    private static Snapshot live(){return world!=null&&world==Minecraft.getInstance().level?cache:null;}
    public static boolean ready(){return live()!=null;}
    public static boolean host(){return ready()&&cache.host();}
    public static String mode(){return ready()?cache.mode():"auto";}
    public static String modeLabel(){return net.minecraft.network.chat.Component.translatable("drawer.omniparticles.room_mode."+mode()).getString();}
    public static boolean party(){return ready()&&(mode().equals("auto")?Minecraft.getInstance().player!=null&&Minecraft.getInstance().player.isCreative():cache.party());}
    public static boolean terrain(){return ready()&&cache.terrain();}
    public static boolean friendly(){return ready()&&cache.friendly();}
    public static boolean absorb(){return ready()&&cache.absorb();}
    public static int decayOverride(){return ready()?cache.decayOverride():-1;}
    public static String decayLabel(){
        if(!ready())return "…";
        return net.minecraft.network.chat.Component.translatable(switch(decayOverride()){case 0->"drawer.omniparticles.settings.8";case 1->"drawer.omniparticles.settings.7";default->"drawer.omniparticles.follow_room";}).getString();
    }
    public static boolean auto(String key){return ready()&&AutoPreferences.enabled(cache.bits(),key);}
    public static boolean writable(){return ready()&&cache.writable();}
    public static boolean all(){return ready()&&(cache.bits()&AutoPreferences.ALL_MASK)==AutoPreferences.ALL_MASK;}
    public static boolean request(){return OmniInput.send("settings_page","",OmniIntents.Phase.TAP);}
    public static void setMode(String value){if(host()&&RoomRules.MODES.contains(value))OmniInput.send("settings_room","mode:"+value,OmniIntents.Phase.TAP);}
    public static void toggle(String key){if(!host())return;
        String v=switch(key){case "mode"->RoomRules.MODES.get((RoomRules.MODES.indexOf(mode())+1)%RoomRules.MODES.size());
            case "terrain"->terrain()?"off":"on";case "friendly_damage"->friendly()?"off":"on";
            case "swell_decay"->switch(cache.decayOverride()){case 1->"off";case 0->"auto";default->"on";};
            case "absorb_breaks_blocks"->absorb()?"off":"on";default->null;};
        if(v!=null)OmniInput.send("settings_room",key+":"+v,OmniIntents.Phase.TAP);}
    public static void toggleAuto(String key){if(!writable()||(!key.equals("all")&&AutoPreferences.index(key)<0))return;
        boolean previous=key.equals("all")?all():auto(key); OmniInput.send("settings_auto",key+":"+(previous?"off":"on"),OmniIntents.Phase.TAP);}
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e){world=null;cache=null;}
}
