package com.whitecloud233.modid.omniparticles.settings;

import com.whitecloud233.modid.omniparticles.persistence.PlayerRecords;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import java.util.List;

/** Known v1 Bedrock wire options; 'all' deliberately excludes the five choices of preference. */
public final class AutoPreferences {
    public record Option(String id,String label,boolean initial,String group,boolean includedInAll) {}
    public static final List<Option> ROWS=List.of(
            new Option("ecology","drawer.omniparticles.auto.ecology",false,"",true),
            new Option("rescue","drawer.omniparticles.auto.rescue",true,"",true),
            new Option("terrain","drawer.omniparticles.auto.terrain",true,"",true),
            new Option("work","drawer.omniparticles.auto.work",false,"",true),
            new Option("shore","drawer.omniparticles.auto.shore",true,"ecology",true),
            new Option("escape","drawer.omniparticles.auto.escape",true,"rescue",true),
            new Option("refine","drawer.omniparticles.auto.refine",false,"work",true),
            new Option("harvest","drawer.omniparticles.auto.harvest",false,"work",true),
            new Option("board","drawer.omniparticles.auto.board",false,"work",true),
            new Option("tow","drawer.omniparticles.auto.tow",false,"work",true),
            new Option("inspect","drawer.omniparticles.auto.inspect",false,"terrain",true),
            new Option("school","drawer.omniparticles.auto.school",false,"ecology",false),
            new Option("dolphin_seat","drawer.omniparticles.auto.dolphin_seat",false,"ecology",false),
            new Option("wide_pouch","drawer.omniparticles.auto.wide_pouch",false,"work",false),
            new Option("lock_swell","drawer.omniparticles.auto.lock_swell",false,"work",false),
            new Option("compact_swell","drawer.omniparticles.auto.compact_swell",false,"rescue",false));
    private static final String KEY="omniparticles_auto_preferences";
    public static final int DEFAULTS=defaults(), ALL_MASK=allMask();
    private AutoPreferences() {}
    private static int defaults(){int n=0; for(int i=0;i<ROWS.size();i++)if(ROWS.get(i).initial())n|=1<<i;return n;}
    private static int allMask(){int n=0;for(int i=0;i<ROWS.size();i++)if(ROWS.get(i).includedInAll())n|=1<<i;return n;}
    public static int index(String key){for(int i=0;i<ROWS.size();i++)if(ROWS.get(i).id().equals(key))return i;return -1;}
    public static boolean enabled(int bits,String key){int i=index(key);return i>=0&&(bits&(1<<i))!=0;}
    private static CompoundTag data(ServerPlayer p){return PlayerRecords.read(p).getCompound(KEY);}
    public static boolean writable(ServerPlayer p){var root=PlayerRecords.read(p);
        if(root.contains(KEY)&&!root.contains(KEY,Tag.TAG_COMPOUND))return false;
        var value=root.getCompound(KEY);return !value.contains("Version")||value.contains("Version",Tag.TAG_INT)&&value.getInt("Version")==1;}
    public static int bits(ServerPlayer p){
        if(!writable(p))return 0;
        var saved=data(p);int bits=DEFAULTS;
        for(int i=0;i<ROWS.size();i++){
            String k=ROWS.get(i).id();if(!saved.contains(k,Tag.TAG_BYTE))continue;
            if(saved.getBoolean(k))bits|=1<<i; else bits&=~(1<<i);
        }
        return bits;
    }
    public static boolean enabled(ServerPlayer p,String key){int i=index(key);if(i<0||!writable(p))return false;var t=data(p);return t.contains(key,Tag.TAG_BYTE)?t.getBoolean(key):ROWS.get(i).initial();}
    static boolean write(ServerPlayer p,String key,boolean on){
        int i=index(key);if(!writable(p)||(i<0&&!key.equals("all")))return false;
        CompoundTag dst=data(p).copy();dst.putInt("Version",1);
        for(var opt:ROWS)if(opt.id().equals(key)||(key.equals("all")&&opt.includedInAll()))dst.putBoolean(opt.id(),on);
        PlayerRecords.edit(p).put(KEY,dst);return true;
    }
}
