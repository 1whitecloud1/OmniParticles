package com.whitecloud233.modid.omniparticles.mimic;

import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import com.whitecloud233.modid.omniparticles.settings.RoomRules;
import com.whitecloud233.modid.omniparticles.combat.MorphResources;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** One server-issued, eight-row page. The client never proposes an appearance, material or item NBT. */
public final class MimicJournal {
    public static final int PAGE_SIZE=8;
    public static final List<String> ENTITIES=List.of("all","farm","water_air","village","neutral","undead","nether_end","elite","utility","extra","mod","favorite");
    public static final List<String> BLOCKS=List.of("all","process","storage","environment","redstone","facility","favorite");
    public enum Status{LEARNED,LOCKED,UNAVAILABLE}
    public record Row(String token,Component title,String detail,Status status,String formId,
                      String look,int variant,int variants,boolean favorite,String pin){}
    public record Page(boolean blocks,boolean learnedOnly,int index,int requested,int total,int learned,List<Row> rows,String query,int mass,String shell,String core){}
    private record Offer(String stable,String id,CompoundTag look,Status status,boolean partyOnly){}
    private record Candidate(String id,Component label,int category,List<CompoundTag> looks,boolean partyOnly,boolean block,String stable){}
    private record Offers(net.minecraft.server.level.ServerLevel level,Map<String,Offer> entries){}
    private static final Map<ServerPlayer,Offers> OFFERS=new WeakHashMap<>();
    private static long generation;
    private MimicJournal(){}
    static void invalidate(ServerPlayer p){OFFERS.remove(p);}
    private static int cat(int n){int i=1;for(int end:new int[]{19,32,39,49,63,74,88,102,123}){if(n<=end)return i;i++;}return 10;}
    private static int blockCat(int i){return i<=10?1:i<=16?2:i<=25?3:i<=34?4:5;}
    private static String stable(String s){return UUID.nameUUIDFromBytes(s.getBytes(StandardCharsets.UTF_8)).toString();}
    private static int integer(String s,int def){try{return Integer.parseInt(s);}catch(NumberFormatException e){return def;}}
    static void request(ServerPlayer p,String arg,OmniIntents.Phase phase){
        if(phase!=OmniIntents.Phase.TAP||p.containerMenu!=p.inventoryMenu)return;
        String[] q=arg.split("\\.",-1);
        if(q.length!=6||!(q[0].equals("e")||q[0].equals("b")))return;
        boolean block=q[0].equals("b"),recent=q[1].equals("recent");int filter=recent?0:integer(q[1],-1),wanted=integer(q[2],-1),slot=integer(q[3],-1),variant=integer(q[4],-1);
        if(filter<0||filter>=(block?BLOCKS:ENTITIES).size()||wanted<0||wanted>2048||slot<0||slot>PAGE_SIZE||variant<0||variant>4096)return;
        boolean party=RoomRules.party(p);var flags=MimicMemory.traits(p).getCompound("BookStars");
        var known=new LinkedHashMap<String,List<CompoundTag>>();var blocks=new ArrayList<CompoundTag>();
        Set<String> nativeLooks=new HashSet<>();var samples=MimicMemory.catalog(p);for(int i=0;i<samples.size();i++){
            var t=samples.getCompound(i);if(!MimicAppearance.usable(t))continue;
            if(MimicAppearance.BLOCK.equals(MimicAppearance.form(t))){blocks.add(t);continue;}
            nativeLooks.add(MimicAppearance.key(t));known.computeIfAbsent(MimicAppearance.species(t),k->new ArrayList<>()).add(t);
        }
        List<Candidate> choices=new ArrayList<>();
        if(block){
            var groups=MimicDefinitions.blockFamilies();Map<String,Integer> groupAt=new HashMap<>();var seen=new HashSet<Integer>();
            for(int i=0;i<groups.size();i++)for(String id:groups.get(i))groupAt.put(id,i+1);
            for(var t:blocks){String id=MimicBlockKinds.of(MimicAppearance.block(t,false));int g=groupAt.getOrDefault(id,0);seen.add(g);
                choices.add(new Candidate(id,MimicAppearance.label(t),g==0?0:blockCat(g),List.of(t),false,true,stable(MimicAppearance.key(t))));}
            for(int i=0;i<groups.size();i++){if(seen.contains(i+1))continue;String id=groups.get(i).get(0);
                var opt=BuiltInRegistries.BLOCK.getOptional(MimicBlockKinds.example(id));if(opt.isEmpty())continue;
                choices.add(new Candidate(id,opt.get().getName(),blockCat(i+1),List.of(),false,true,stable("unseen/"+id)));}
        }else{
            for(var d:MimicDefinitions.sourceOrder()){
                if(!d.present())continue;
                var looks=known.remove(d.id());boolean synth=looks==null||looks.isEmpty();
                if(party){var union=new LinkedHashMap<String,CompoundTag>();if(looks!=null)for(var t:looks)union.put(MimicAppearance.key(t),t);
                    for(var t:JournalLooks.party(d,p.registryAccess()))union.putIfAbsent(MimicAppearance.key(t),t);looks=new ArrayList<>(union.values());}
                choices.add(new Candidate(d.id(),d.title(),cat(d.sourceNumber()),looks==null?List.of():looks,synth,false,stable(d.id())));
            }
            known.forEach((name,looks)->choices.add(new Candidate(name,MimicAppearance.label(looks.get(0)),10,looks,false,false,stable(name))));
        }
        if(recent){var order=MimicMemory.traits(p).getList(block?"RecentBlocks":"RecentEntities",net.minecraft.nbt.Tag.TAG_STRING);var ids=new ArrayList<String>();
            for(int i=0;i<order.size();i++)ids.add(order.getString(i));
            choices.removeIf(c->c.looks.isEmpty()||!flags.getBoolean(c.stable)&&!ids.contains(c.stable));
            choices.sort(Comparator.comparingInt(c->flags.getBoolean(c.stable)?-1:ids.indexOf(c.stable)));}
        int lastFilter=(block?BLOCKS:ENTITIES).size()-1;
        if(filter!=0)choices.removeIf(c->filter==lastFilter?!flags.getBoolean(c.stable):c.category!=filter);
        int current=Math.min(wanted,Math.max(0,(choices.size()-1)/PAGE_SIZE));
        String salt=Long.toUnsignedString(++generation,36);var handles=new LinkedHashMap<String,Offer>();var out=new ArrayList<Row>();
        for(int i=current*PAGE_SIZE;i<Math.min(choices.size(),(current+1)*PAGE_SIZE);i++){
            var c=choices.get(i);int local=i%PAGE_SIZE,v=c.looks.isEmpty()?0:Math.floorMod(local==slot?variant:0,c.looks.size());
            var t=c.looks.isEmpty()?null:c.looks.get(v);var status=t==null?Status.LOCKED:Status.LEARNED;
            String handle=salt+"."+Integer.toString(local,36);handles.put(handle,new Offer(c.stable,c.id,t==null?null:t.copy(),status,!c.block&&t!=null&&!nativeLooks.contains(MimicAppearance.key(t))));
            var d=MimicDefinitions.species(c.id);String info=d==null||block?"":actionInfo(d,party);
            String look=t==null?"@look|default":block?blockLook(t):JournalLooks.label(t,v);
            out.add(new Row(handle,c.label,info,status,c.id,look,v,Math.max(1,c.looks.size()),flags.getBoolean(c.stable),t==null?"":pinId(t)));
        }
        OFFERS.put(p,new Offers(p.serverLevel(),handles));
        MimicSync.journal(p,new Page(block,recent,current,wanted,choices.size(),(int)choices.stream().filter(c->!c.looks.isEmpty()).count(),List.copyOf(out),arg,MorphResources.mass(p),com.whitecloud233.modid.omniparticles.elements.BookInfusion.draft(p,true),com.whitecloud233.modid.omniparticles.elements.BookInfusion.draft(p,false)));
    }
    static void used(ServerPlayer p,CompoundTag t){
        boolean block=MimicAppearance.BLOCK.equals(MimicAppearance.form(t));String name=block?"RecentBlocks":"RecentEntities";
        String id=stable(block?MimicAppearance.key(t):MimicAppearance.species(t));var traits=MimicMemory.traits(p);
        var old=traits.getList(name,net.minecraft.nbt.Tag.TAG_STRING);var next=new net.minecraft.nbt.ListTag();next.add(net.minecraft.nbt.StringTag.valueOf(id));
        for(int i=0;i<old.size()&&next.size()<4;i++)if(!id.equals(old.getString(i)))next.add(old.get(i).copy());
        traits.put(name,next);
    }
    /** The wire layout stays the same. Only compact action IDs and authoritative costs travel. */
    private static String actionInfo(MimicDefinitions.Species d,boolean party) {
        var result = new ArrayList<String>();
        if (d.has("phase_flight")) result.add("@phase");
        int n = 0;
        for (String action : List.of(d.primary(),d.secondary())) {
            String slot = n++ == 0 ? "@A" : "@B";
            if (action.isEmpty()) continue;
            var price = MimicEntityActions.price(action);
            result.add(slot + "|" + action + "|" + (party ? 0 : price.mass()) + "|" + (price.ticks()/20));
        }
        return String.join(";",result);
    }
    private static String blockLook(CompoundTag t) {
        var state = MimicAppearance.block(t,false);
        var props = new TreeMap<String,String>();
        state.getValues().forEach((key,val) -> props.put(key.getName(),val.toString()));
        StringBuilder text = new StringBuilder(t.contains("Upper") ? "@double" : "@block");
        for (var entry : props.entrySet()) {
            String field = "|" + entry.getKey() + "=" + entry.getValue();
            if (text.length() + field.length() > 256) break;
            text.append(field);
        }
        return text.toString();
    }
    /** Long-press quick slots store this descriptor hash, not a temporary page handle.
     * Recheck the current player's catalog or this room's party permission on every use. */
    private static String pinId(CompoundTag t){return stable("pin/"+MimicAppearance.key(t));}
    static void pinned(ServerPlayer p,String id,OmniIntents.Phase phase){
        if(phase!=OmniIntents.Phase.TAP||p.containerMenu!=p.inventoryMenu||id.length()!=36)return;
        var known=MimicMemory.catalog(p);for(int i=0;i<known.size();i++){var t=known.getCompound(i);if(pinId(t).equals(id)&&MimicAppearance.usable(t)){MimicForms.manualEnter(p,t);return;}}
        if(RoomRules.party(p))for(var species:MimicDefinitions.sourceOrder())for(var t:JournalLooks.party(species,p.registryAccess())){
            if(pinId(t).equals(id)&&MimicAppearance.usable(t)){MimicForms.manualEnter(p,t);return;}}
        MimicSampling.notify(p,"mimic.omniparticles.pin.missing");
    }
    static void select(ServerPlayer p,String arg,OmniIntents.Phase phase){
        if(phase!=OmniIntents.Phase.TAP||p.containerMenu!=p.inventoryMenu)return;
        var all=OFFERS.get(p);if(all==null||all.level!=p.serverLevel())return;
        var split=arg.split("/",2);String cmd=split.length==2?split[0]:"pick",token=split.length==2?split[1]:split[0];
        var offer=all.entries.get(token);if(offer==null)return;
        if(cmd.equals("star")){
            var profile=MimicMemory.traits(p);var stars=profile.getCompound("BookStars");
            if(stars.getBoolean(offer.stable))stars.remove(offer.stable);else if(stars.size()<1200)stars.putBoolean(offer.stable,true);
            profile.put("BookStars",stars);return;
        }
        if(!Set.of("pick","aim","shell","core").contains(cmd))return;
        var t=offer.look;if(t==null){if(!cmd.equals("pick")&&!cmd.equals("aim"))return;
            var d=MimicDefinitions.species(offer.id);if(d==null||d.requires().isEmpty()||d.material()==null
                ||!BuiltInRegistries.ITEM.getKey(p.getMainHandItem().getItem()).equals(d.material()))return;
            var known=MimicMemory.catalog(p);boolean prerequisite=false;for(int i=0;i<known.size();i++)if(MimicAppearance.species(known.getCompound(i)).equals(d.requires())){prerequisite=true;break;}
            if(!prerequisite)return;var looks=JournalLooks.party(d,p.registryAccess());if(looks.isEmpty())return;t=looks.get(0);if(!MimicMemory.learn(p,t))return;
        }else if(offer.partyOnly&&!RoomRules.party(p))return;
        if(cmd.equals("shell")||cmd.equals("core")){
            if(!MimicAppearance.BLOCK.equals(MimicAppearance.form(t)))return;
            String block=BuiltInRegistries.BLOCK.getKey(MimicAppearance.block(t,false).getBlock()).toString();
            com.whitecloud233.modid.omniparticles.elements.BookInfusion.sample(p,cmd.equals("shell"),block);return;
        }
        if(cmd.equals("aim")&&MimicAppearance.ENTITY.equals(MimicAppearance.form(t))){
            var target=MimicSampling.aimedEntity(p);
            if(target!=null){var aimed=MimicAppearance.entity(target);if(MimicAppearance.species(aimed).equals(offer.id)){
                String sampleKey=MimicAppearance.key(aimed);boolean verified=RoomRules.party(p);var known=MimicMemory.catalog(p);
                for(int i=0;!verified&&i<known.size();i++)verified=sampleKey.equals(MimicAppearance.key(known.getCompound(i)));
                if(!verified){MimicSampling.notify(p,"mimic.omniparticles.form.aim");return;}
                OFFERS.remove(p);
                MimicSampling.complete(p,aimed,target);
                return;
            }}
        }
        OFFERS.remove(p);
        boolean changed = MimicForms.manualEnter(p,t);
        if (com.whitecloud233.modid.omniparticles.growth.Growth.enabled(p)) return;
        if(changed)MimicSampling.notify(p,"mimic.omniparticles.form.changed",MimicAppearance.label(t));
        else MimicSampling.notify(p,"mimic.omniparticles.form.location");
    }
    static void write(Page p,RegistryFriendlyByteBuf b){b.writeBoolean(p.blocks);b.writeVarInt(p.index).writeVarInt(p.requested).writeVarInt(p.total).writeVarInt(p.learned);
        b.writeUtf(p.query,64).writeVarInt(p.mass).writeUtf(p.shell,128).writeUtf(p.core,128).writeVarInt(p.rows.size());for(var r:p.rows){b.writeUtf(r.token,48);ComponentSerialization.STREAM_CODEC.encode(b,r.title);
            b.writeUtf(r.detail,256).writeEnum(r.status).writeUtf(r.formId,128).writeUtf(r.look,256).writeVarInt(r.variant).writeVarInt(r.variants).writeBoolean(r.favorite);b.writeUtf(r.pin,36);}}
    static Page read(RegistryFriendlyByteBuf b){boolean block=b.readBoolean();int i=b.readVarInt(),req=b.readVarInt(),total=b.readVarInt(),known=b.readVarInt();
        String query=b.readUtf(64);int mass=b.readVarInt();String shell=b.readUtf(128),core=b.readUtf(128);int n=b.readVarInt();if(n<0||n>PAGE_SIZE)throw new IllegalArgumentException("journal length");
        var out=new ArrayList<Row>();for(int k=0;k<n;k++){out.add(new Row(b.readUtf(48),ComponentSerialization.STREAM_CODEC.decode(b),b.readUtf(256),b.readEnum(Status.class),b.readUtf(128),
            b.readUtf(256),b.readVarInt(),b.readVarInt(),b.readBoolean(),b.readUtf(36)));}return new Page(block,query.contains(".recent."),i,req,total,known,List.copyOf(out),query,mass,shell,core);}
}
