package com.whitecloud233.modid.omniparticles.settings.client;
import com.whitecloud233.modid.omniparticles.Config;
import com.whitecloud233.modid.omniparticles.settings.LayoutChoices;
import net.minecraft.client.Minecraft;

/** Device-only preference adapter; never edits the native game's options. */
public final class LayoutPrefs {
    private LayoutPrefs(){}
    public static String text(String key){return Config.device(key);}
    public static boolean enabled(String key){return Boolean.parseBoolean(text(key));}
    public static boolean lowAwakeningDetail(){return "low".equals(text("awake_detail"));}
    public static double number(String key){return Double.parseDouble(text(key));}
    public static double menuScale(){return switch(text("menu_font")){
        case "compact" -> .78; case "large" -> 1.2; case "extra" -> 1.45; default -> 1.;
    };}
    public static boolean touch(){String s=text("input_mode");return s.equals("touch")||s.equals("auto")&&Minecraft.getInstance().options.touchscreen().get();}
    public static void cycle(String k,int step){var r=LayoutChoices.find(k);if(r==null)return;
        int i=r.values().indexOf(text(k));Config.device(k,r.values().get(Math.floorMod(i+step,r.values().size())));}
    public static String caption(String k){var r=LayoutChoices.find(k);if(r==null)return "";
        int i=r.values().indexOf(text(k));return captionText(r.captions().get(Math.max(0,i)));}

    /** Numeric choices stay literal; other captions share keys with the in-game drawer. */
    static String captionText(String label) {
        return label.startsWith("drawer.") ? net.minecraft.network.chat.Component.translatable(label).getString() : label;
    }
}
