package com.whitecloud233.modid.omniparticles.settings;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.saveddata.SavedData;
import java.util.List;

/** Room-owned settings across dimensions, distinct from player preferences and vanilla game rules. */
public final class RoomRules extends SavedData {
    public static final List<String> MODES=List.of("auto","party","survival");
    private String mode="auto";
    private boolean terrain=true,friendly,absorb;
    private boolean growth, compatibility, migrated;
    private int revision;
    public int revision() { return revision; }
    private Boolean swellDecay; // null: source defaults to the inverse of the player's effective party mode.
    private static final String KEY="omniparticles_room_rules";
    private RoomRules() {}
    public static RoomRules of(ServerPlayer p){return world(p.serverLevel().getServer());}
    public static RoomRules world(net.minecraft.server.MinecraftServer server) {
        var level = server.overworld();
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(() -> {
            var rules = new RoomRules();
            // A missing rules file also occurs in worlds predating the settings screen.
            if (level.getGameTime() < 20 && server.getPlayerList().getSingleplayerData() == null
                    && !hasPlayerData(server)) {
                rules.growth = true;
                rules.mode = "survival";
            }
            rules.setDirty();
            return rules;
        }, RoomRules::load, null), KEY);
    }
    private static boolean hasPlayerData(net.minecraft.server.MinecraftServer server) {
        var dir = server.getWorldPath(net.minecraft.world.level.storage.LevelResource.PLAYER_DATA_DIR);
        if (java.nio.file.Files.notExists(dir)) return false;
        try (var entries = java.nio.file.Files.newDirectoryStream(dir, "*.dat")) {
            return entries.iterator().hasNext();
        } catch (java.io.IOException failure) {
            return true;
        }
    }
    public static boolean growth(ServerPlayer p) { return of(p).growth; }
    public static boolean migrated(ServerPlayer p) { return of(p).migrated; }
    public static boolean compatibility(ServerPlayer p) { return of(p).compatibility; }
    public static boolean migrate(ServerPlayer p) {
        if (!host(p)) return false;
        var rules = of(p);
        if (!rules.growth) rules.migrated = true;
        rules.growth = true;
        rules.mode = "survival";
        rules.revision++;
        rules.setDirty();
        return true;
    }
    static RoomRules load(CompoundTag tag, HolderLookup.Provider registries){
        var rules=new RoomRules();String mode=tag.getString("Mode");if(MODES.contains(mode))rules.mode=mode;
        rules.growth=tag.getBoolean("Growth");
        rules.compatibility=tag.getBoolean("GrowthCompatibility");
        rules.migrated=tag.getBoolean("Migrated");
        if(tag.contains("Terrain",Tag.TAG_BYTE))rules.terrain=tag.getBoolean("Terrain");
        if(tag.contains("SwellDecay",Tag.TAG_BYTE))rules.swellDecay=tag.getBoolean("SwellDecay");
        rules.friendly=tag.getBoolean("FriendlyDamage");rules.absorb=tag.getBoolean("AbsorbBreaksBlocks");return rules;
    }
    @Override public CompoundTag save(CompoundTag dst, HolderLookup.Provider registries){
        dst.putBoolean("Migrated",migrated);
        dst.putBoolean("Growth",growth);dst.putBoolean("GrowthCompatibility",compatibility);
        dst.putString("Mode",mode);dst.putBoolean("Terrain",terrain);
        dst.putBoolean("FriendlyDamage",friendly);dst.putBoolean("AbsorbBreaksBlocks",absorb);
        if(swellDecay==null)dst.remove("SwellDecay");else dst.putBoolean("SwellDecay",swellDecay);
        return dst;
    }
    public String mode(){return mode;}
    public boolean terrain(){return terrain;}
    public boolean friendly(){return friendly;}
    public boolean absorb(){return absorb;}
    int decayOverride(){return swellDecay==null?-1:swellDecay?1:0;}
    public static boolean decayEnabled(ServerPlayer p){
        Boolean override=of(p).swellDecay;
        return override==null?!party(p):override;
    }
    public static boolean party(ServerPlayer p){return p.isCreative() || of(p).mode.equals("party");}
    public static boolean host(ServerPlayer p){var s=p.serverLevel().getServer();return s.isDedicatedServer()?p.hasPermissions(2):s.isSingleplayerOwner(p.getGameProfile());}
    public static boolean terrain(ServerPlayer p){return of(p).terrain;}
    public static boolean editTerrain(ServerPlayer p){return terrain(p)&&p.serverLevel().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);}
    /** Only Bedrock's explicitly friendly area attacks may hit teammates, and vanilla PvP still wins. */
    public static boolean friendlyArea(ServerPlayer p,net.minecraft.world.entity.LivingEntity target){
        if(!(target instanceof ServerPlayer other)||p==other||!other.isAlive()||other.isCreative()||other.isSpectator()
                ||p.level()!=other.level()||!p.serverLevel().getServer().isPvpAllowed()||!p.canHarmPlayer(other)||!of(p).friendly)return false;
        return PlayerRelations.sameTeam(p,other);
    }
    static boolean write(ServerPlayer p,String key,String value){
        if(!host(p))return false;RoomRules r=of(p);
        if("mode".equals(key)){if(!MODES.contains(value))return false;r.mode=value;}
        else if("swell_decay".equals(key)&&"auto".equals(value))r.swellDecay=null;
        else {if(!value.equals("on")&&!value.equals("off"))return false;boolean on=value.equals("on");switch(key){
            case "swell_decay" -> r.swellDecay=on;
            case "terrain" -> r.terrain=on;case "friendly_damage"->r.friendly=on;case "absorb_breaks_blocks"->r.absorb=on;default->{return false;}}}
        r.revision++;r.setDirty();return true;
    }
}
