package com.whitecloud233.modid.omniparticles.settings.client;
import com.whitecloud233.modid.omniparticles.Config;
import com.whitecloud233.modid.omniparticles.settings.LayoutChoices;
import net.minecraft.client.Minecraft;

/** Device-only preference adapter; never edits the native game's options. */
public final class LayoutPrefs {
    private LayoutPrefs(){}
    public static String text(String key){return Config.device(key);}
    public static boolean enabled(String key){return Boolean.parseBoolean(text(key));}
    public static double number(String key){return Double.parseDouble(text(key));}
    public static boolean touch(){String s=text("input_mode");return s.equals("touch")||s.equals("auto")&&Minecraft.getInstance().options.touchscreen().get();}
    public static void cycle(String k,int step){var r=LayoutChoices.find(k);if(r==null)return;
        int i=r.values().indexOf(text(k));Config.device(k,r.values().get(Math.floorMod(i+step,r.values().size())));}
    public static String caption(String k){var r=LayoutChoices.find(k);if(r==null)return "";
        int i=r.values().indexOf(text(k));String label=r.captions().get(Math.max(0,i));return label.startsWith("drawer.")?net.minecraft.network.chat.Component.translatable(label).getString():label;}
}
