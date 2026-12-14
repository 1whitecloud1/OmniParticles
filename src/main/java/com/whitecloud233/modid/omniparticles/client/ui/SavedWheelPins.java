package com.whitecloud233.modid.omniparticles.client.ui;

import com.whitecloud233.modid.omniparticles.Config;
import com.whitecloud233.modid.omniparticles.network.WheelPinWire;
import com.whitecloud233.modid.omniparticles.network.WheelPinWire.Slot;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.*;

@Mod.EventBusSubscriber(modid="omniparticles",value=Dist.CLIENT)
public final class SavedWheelPins {
    private static long seq;
    private static final Slot[] values=new Slot[3];private static final long[] awaiting=new long[3];
    public static Slot get(int i){return values[i]!=null?values[i]:new Slot(Config.pin(i),"","");} // one-way fallback for pre-port worlds
    public static void set(int i,String id,String glyph,String label){var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null||i<0||i>2)return;
        String t=label.replaceAll("[\\p{Cntrl}§]","");if(t.length()>42)t=t.substring(0,42);
        Slot s=new Slot(id,glyph,t);if(!s.valid())return;values[i]=s;awaiting[i]=++seq;WheelPinWire.change(mc.level.dimension().location(),seq,i,s);}
    public static void receive(WheelPinWire.Data d){var p=Minecraft.getInstance().player;if(p==null||!d.owner().equals(p.getUUID())||!d.dim().equals(p.level().dimension().location()))return;
        seq=Math.max(seq,d.ack());for(int i=0;i<3;i++)if(d.ack()>=awaiting[i]){values[i]=(d.mask()&(1<<i))==0?null:d.slots().get(i);awaiting[i]=0;}}
    @SubscribeEvent public static void leave(ClientPlayerNetworkEvent.LoggingOut e){seq=0;MorphWheel.clearSampleLabels();Arrays.fill(values,null);Arrays.fill(awaiting,0);}
    private SavedWheelPins(){}
}