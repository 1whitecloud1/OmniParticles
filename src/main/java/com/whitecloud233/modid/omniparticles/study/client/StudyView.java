package com.whitecloud233.modid.omniparticles.study.client;

import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import com.whitecloud233.modid.omniparticles.study.StudyPath;
import com.whitecloud233.modid.omniparticles.study.StudyWords;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientChatEvent;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Last server-confirmed, world-local state and the client's private feedback line. */
@Mod.EventBusSubscriber(modid="omniparticles",value=Dist.CLIENT)
public final class StudyView {
    private static final CompoundTag EMPTY = new CompoundTag();
    private static CompoundTag view = EMPTY;
    private static ClientLevel world;
    private static long stamp, received, messageUntil;
    private static Component message;
    private static Set<String> known = Set.of();
    private StudyView() {}

    public static void receive(UUID owner, ResourceLocation dimension, long at, CompoundTag state) {
        var mc = Minecraft.getInstance();
        if (mc.level==null || mc.player==null || !owner.equals(mc.player.getUUID()) || !mc.level.dimension().location().equals(dimension)
                || state == null || mc.level==world && at<stamp) return;
        if (mc.level!=world) message=null;
        else if (state.contains("growthInfo") && view.contains("choices") && !state.contains("choices"))
            state.putString("choices",view.getString("choices"));
        if (mc.level==world && state.contains("growthInfo") && view.contains("prices") && !state.contains("prices"))
            state.put("prices",view.getCompound("prices"));
        world=mc.level; stamp=at; received=world.getGameTime(); view=state;
        known = new HashSet<>(Arrays.asList(state.getCompound("growthInfo").getString("known").split(",")));
    }
    public static CompoundTag data() { return world!=null && world==Minecraft.getInstance().level ? view : EMPTY; }
    public static long now() { return world==null ? 0 : stamp+Math.max(0,world.getGameTime()-received); }
    public static int left(String key) { return (int)Math.max(0,data().getInt(key)-(now()-stamp)); }
    public static boolean active() { return data().getBoolean("active"); }
    public static boolean demo() { return data().getBoolean("demo"); }
    public static int rank(String path) { return StudyPath.IDS.contains(path) ? data().getInt(path) : 0; }
    public static boolean has(String path, int level) { return rank(path)>=level && (level<3 || main().equals(path)); }
    public static String main() { return data().getString("main"); }
    public static String tracked() { return data().getString("track"); }
    public static boolean welcome() { return active() && !demo() && !data().getBoolean("seen") && StudyPath.IDS.stream().allMatch(k -> rank(k)==0); }
    public static boolean unlocked(String key) { return !data().contains("growthInfo") || key.equals("human") || key.equals("cube") || known.contains(key); }
    public static boolean preview() { return !data().getString("offer").isEmpty() && data().getLong("deadline")>now(); }
    public static boolean casting() { return data().getLong("serial")>0; }
    public static boolean controls() { return casting() || preview(); }
    public static String argument(String key) {
        return casting() && ("primary".equals(key) || "secondary".equals(key)) ? Long.toString(data().getLong("serial")) : "";
    }
    public static boolean send(String command) {
        return OmniInput.send("study",command.isEmpty()?"":StudyWords.encode(command),OmniIntents.Phase.TAP);
    }
    @SubscribeEvent public static void chat(ClientChatEvent event) {
        if (!StudyWords.shortcut(event.getMessage())) return;
        event.setCanceled(true);
        send(event.getMessage().substring(3).isBlank()?"status":event.getMessage().substring(3));
    }
    public static void feedback(Component notice) {
        message = notice;
        messageUntil = now()+70;
    }
    @SubscribeEvent public static void notice(ClientChatReceivedEvent.System event) {
        if (event.getMessage().getContents() instanceof TranslatableContents tr && tr.getKey().contains("omniparticles.")
                && Minecraft.getInstance().screen != null) feedback(event.getMessage());
    }
    public static String feedback() { return message!=null && messageUntil>now() ? message.getString() : ""; }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e) {
        world=null; view=EMPTY; known=Set.of(); stamp=received=messageUntil=0; message=null;
    }
}
