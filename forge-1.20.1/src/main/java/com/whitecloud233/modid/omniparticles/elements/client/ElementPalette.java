package com.whitecloud233.modid.omniparticles.elements.client;

import com.whitecloud233.modid.omniparticles.elements.Element;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "omniparticles", value = Dist.CLIENT)
public final class ElementPalette {
    private record Look(int entity,Element element,BodyCoat body) {}
    private static final Map<UUID,Look> COATS = new HashMap<>();
    private static final BodyCoat EMPTY = new BodyCoat(false,"","");
    private static ClientLevel world;
    public record BodyCoat(boolean free,String shell,String core) {}
    private ElementPalette() {}

    /** The public palette is scoped to a single client world and a single tracking lifetime. */
    public static void update(UUID player,int entity,ResourceLocation dimension,String element,
                              boolean free,String shell,String core) {
        var current=Minecraft.getInstance().level;
        if(current==null || !current.dimension().location().equals(dimension))return;
        if(current!=world){COATS.clear();world=current;}
        var existing=current.getPlayerByUUID(player);
        if(existing!=null && existing.getId()!=entity)return;
        var coat=Element.byId(element);
        if(coat.isEmpty()) {
            remove(player,entity);
        } else {
            COATS.put(player,new Look(entity,coat.get(),new BodyCoat(free,shell,core)));
        }
    }

    private static void remove(UUID player,int entity) {
        COATS.computeIfPresent(player,(id,look)->look.entity()==entity?null:look);
    }

    private static Look visible(Player player) {
        var look=COATS.get(player.getUUID());
        return look!=null && world==player.level() && look.entity()==player.getId() ? look:null;
    }

    public static BodyCoat bodyCoat(Player player) {
        var look=visible(player);
        return look==null?EMPTY:look.body();
    }

    public static int color(Player player) {
        var look=visible(player);
        return look==null ? -1:look.element().rgb();
    }

    /** Rim effects use the underlying element even when the shell and core are mixed. */
    public static int elementCode(Player player) {
        var look = visible(player);
        return look == null ? 0 : look.element().shaderCode();
    }

    /** The body shader has a separate free-mix code, unlike the rim. */
    public static int coatCode(Player player) {
        var look = visible(player);
        if (look == null) return 0;
        return look.body().free() ? 7 : look.element().shaderCode();
    }


    @SubscribeEvent
    public static void untrack(EntityLeaveLevelEvent event) {
        if(event.getLevel()==world && event.getEntity() instanceof Player subject)
            remove(subject.getUUID(),subject.getId());
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if(event.getLevel()==world) reset();
    }
    @SubscribeEvent public static void disconnect(ClientPlayerNetworkEvent.LoggingOut event) { reset(); }
    private static void reset(){COATS.clear();world=null;}
}
