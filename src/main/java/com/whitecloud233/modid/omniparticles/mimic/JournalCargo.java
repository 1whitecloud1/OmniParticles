package com.whitecloud233.modid.omniparticles.mimic;
import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import java.util.*;

/** A private expiring view of the owner's server inventory. Clicking empty deposits the
 * main-hand stack exactly once; clicking occupied withdraws only if the whole stack fits. */
public final class JournalCargo{
    public record Slot(Component item,int count,net.minecraft.resources.ResourceLocation icon){}
    public record View(String token,String species,String title,int capacity,List<Slot> slots,boolean open){}
    private record Lease(UUID owner,String species,String token,long expires,long revision){}
    private static final Map<ServerPlayer,Lease> OPEN=new WeakHashMap<>();private static long seq;
    private static final Map<net.minecraft.world.Container,Long> REVISIONS=new WeakHashMap<>();
    private JournalCargo(){}
    // Another visitor, the owner or automatic pickup may change this cargo while a menu is open.
    // Rotate the revision on every server-side inventory mutation, never trust a stale slot index.
    private static long revision(net.minecraft.world.SimpleContainer storage){
        return REVISIONS.computeIfAbsent(storage,k->{
            storage.addListener(changed->REVISIONS.put(changed,++seq));
            return ++seq;
        });
    }
    static void release(ServerPlayer player){
        OPEN.remove(player);
        OPEN.values().removeIf(lease->lease.owner().equals(player.getUUID()));
    }
    static int capacity(net.minecraft.nbt.CompoundTag t,MimicDefinitions.Species d){
        return d.has("cargo15")?15:d.has("cargo27")?27:d.has("cargo5")?5:d.has("display_frame")?1:d.has("display_gear")?6:
               d.has("cargo_llama")?Math.min(5,Math.max(1,t.getInt("Strength")))*3:d.has("collect")?9:0;
    }
    private static boolean allowed(ServerPlayer visitor,ServerPlayer owner){
        return visitor.isAlive()&&!visitor.isSpectator()&&owner.isAlive()&&!owner.isRemoved()&&!owner.isSpectator()
            &&visitor.containerMenu==visitor.inventoryMenu&&visitor.serverLevel()==owner.serverLevel()
            &&(visitor==owner||owner.isAlliedTo(visitor)
                &&com.whitecloud233.modid.omniparticles.settings.PlayerRelations.friendly(owner,visitor)
                &&visitor.distanceToSqr(owner)<=25&&visitor.hasLineOfSight(owner));
    }
    static boolean open(ServerPlayer visitor,ServerPlayer owner,boolean first){
        if(!allowed(visitor,owner))return false;var d=MimicHabitat.active(owner);if(d==null)return false;
        var tag=MimicMemory.active(owner);int cap=capacity(tag,d);if(cap<=0)return false;
        // Match historical storage allocation exactly, including padded llama slots.
        int size=d.has("cargo_llama")?18:cap==5?5:((cap+8)/9)*9;
        var inv=MimicStations.owned(owner,"cargo/"+d.id(),size);var rows=new ArrayList<Slot>(cap);
        for(int i=0;i<cap;i++){var st=inv.getItem(i);rows.add(new Slot(st.isEmpty()?Component.empty():st.getHoverName(),st.getCount(),
                net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(st.getItem())));}
        String token=Long.toUnsignedString(++seq,36);OPEN.put(visitor,new Lease(owner.getUUID(),d.id(),token,visitor.serverLevel().getGameTime()+600,revision(inv)));
        MimicSync.cargo(visitor,new View(token,d.id(),d.titleKey(),cap,List.copyOf(rows),first));return true;
    }
    static void command(ServerPlayer visitor,String arg,OmniIntents.Phase phase){
        if(phase!=OmniIntents.Phase.TAP)return;String[] parts=arg.split("/",-1);if(parts.length<2||parts.length>3)return;
        Lease lease=OPEN.get(visitor);if(lease==null||!lease.token.equals(parts[0]))return;
        if(parts[1].equals("close")){OPEN.remove(visitor);return;}
        var owner=visitor.server.getPlayerList().getPlayer(lease.owner);var d=owner==null?null:MimicHabitat.active(owner);
        if(parts.length!=3||d==null||!allowed(visitor,owner)||!d.id().equals(lease.species)||visitor.serverLevel().getGameTime()>lease.expires){
            OPEN.remove(visitor);MimicSampling.notify(visitor,"mimic.omniparticles.cargo.expired");return;}
        int idx;try{idx=Integer.parseInt(parts[2]);}catch(NumberFormatException e){return;}
        int cap=capacity(MimicMemory.active(owner),d);if(idx<0||idx>=cap)return;
        var inv=MimicStations.owned(owner,"cargo/"+d.id(),d.has("cargo_llama")?18:cap==5?5:((cap+8)/9)*9);
        if(lease.revision()!=revision(inv)){
            open(visitor,owner,false);
            MimicSampling.notify(visitor,"mimic.omniparticles.cargo.changed");
            return;
        }
        var stack=inv.getItem(idx);var held=visitor.getMainHandItem();
        if(parts[1].equals("deposit")&&stack.isEmpty()){
            if(held.isEmpty()){MimicSampling.notify(visitor,"mimic.omniparticles.cargo.hold");return;}
            var removed=visitor.getInventory().removeItem(visitor.getInventory().selected,held.getCount());
            if(!removed.isEmpty()){inv.setItem(idx,removed);inv.setChanged();}
        }else if(parts[1].equals("withdraw")&&!stack.isEmpty()){
            if(!MimicItems.give(visitor,stack.copy())){MimicSampling.notify(visitor,"mimic.omniparticles.cargo.space");return;}
            inv.setItem(idx,ItemStack.EMPTY);inv.setChanged();
        }
        visitor.inventoryMenu.broadcastChanges();open(visitor,owner,false);
    }
    static void write(View v,RegistryFriendlyByteBuf b){b.writeUtf(v.token,32).writeUtf(v.species,100).writeUtf(v.title,100).writeVarInt(v.capacity).writeBoolean(v.open);
        for(var s:v.slots){ComponentSerialization.STREAM_CODEC.encode(b,s.item);b.writeVarInt(s.count).writeResourceLocation(s.icon);}}
    static View read(RegistryFriendlyByteBuf b){String t=b.readUtf(32),k=b.readUtf(100),n=b.readUtf(100);int cap=b.readVarInt();if(cap<1||cap>27)throw new IllegalArgumentException("cargo length");
        boolean open=b.readBoolean();var rows=new ArrayList<Slot>(cap);for(int i=0;i<cap;i++)rows.add(new Slot(ComponentSerialization.STREAM_CODEC.decode(b),b.readVarInt(),b.readResourceLocation()));return new View(t,k,n,cap,List.copyOf(rows),open);}
}
