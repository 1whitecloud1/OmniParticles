package com.whitecloud233.modid.omniparticles.study;

import com.whitecloud233.modid.omniparticles.growth.Growth;
import com.whitecloud233.modid.omniparticles.settings.RoomRules;
import com.whitecloud233.modid.omniparticles.study.client.StudyView;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** Owner read model. Neither storage NBT, inventory nor client-written progress crosses this channel. */
final class StudyWire {
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(new ResourceLocation("omniparticles","studies"),
            () -> "1", "1"::equals, "1"::equals);
    private static final Map<ServerPlayer,CompoundTag> SENT = new WeakHashMap<>();
    private record Snapshot(UUID owner, ResourceLocation dimension, long at, CompoundTag view) {
        void write(FriendlyByteBuf b) { b.writeUUID(owner); b.writeResourceLocation(dimension); b.writeVarLong(at); b.writeNbt(view); }
        static Snapshot read(FriendlyByteBuf b) { return new Snapshot(b.readUUID(),b.readResourceLocation(),b.readVarLong(),b.readNbt()); }
    }
    private StudyWire() {}
    static void install() {
        CHANNEL.messageBuilder(Snapshot.class,0,NetworkDirection.PLAY_TO_CLIENT).encoder(Snapshot::write).decoder(Snapshot::read)
                .consumerMainThread((msg,ctx) -> {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT,() -> () -> StudyView.receive(msg.owner,msg.dimension,msg.at,msg.view));
                    ctx.get().setPacketHandled(true);
                }).add();
        StudyScenery.install(CHANNEL);
    }
    private static final Map<ServerPlayer,Long> LAST_LIST = new WeakHashMap<>();
    static void choices(ServerPlayer p) {
        long now=p.level().getGameTime();
        if (!Growth.enabled(p) || now-LAST_LIST.getOrDefault(p,-20L)<10) return;
        LAST_LIST.put(p,now);
        var view=snapshot(p);
        String choices=String.join(",",Growth.choices(p).stream().filter(s -> s.length()<=57 && s.contains("|")).limit(256).toList());
        view.putString("choices",choices);
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> p),new Snapshot(p.getUUID(),p.level().dimension().location(),now,view));
    }
    static void prices(ServerPlayer p) {
        var view = snapshot(p);
        if (Growth.enabled(p)) {
            var prices = new CompoundTag();
            for (String id:com.whitecloud233.modid.omniparticles.forms.BaseForm.IDS) prices.putInt(id,Growth.preview(p,id));
            view.put("prices",prices);
        }
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> p),new Snapshot(p.getUUID(),p.level().dimension().location(),
                p.level().getGameTime(),view));
    }
    static void refresh(ServerPlayer p) { send(p,true); }
    static void forget(ServerPlayer p) { SENT.remove(p); LAST_LIST.remove(p); StudyScenery.forget(p); }
    static void tick(ServerPlayer p) {
        if (p.tickCount%4==0) {
            send(p,p.tickCount==4 || p.tickCount==24);
            StudyScenery.tick(p);
        }
    }
    private static void send(ServerPlayer p, boolean force) {
        if (p.connection == null || !p.isAlive() || p.isRemoved()) return;
        var view = snapshot(p);
        if (!force && view.equals(SENT.get(p))) return;
        SENT.put(p,view);
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> p),new Snapshot(p.getUUID(),p.level().dimension().location(),
                p.level().getGameTime(),view));
    }
    private static CompoundTag snapshot(ServerPlayer p) {
        var view = new CompoundTag();
        view.putBoolean("host",RoomRules.host(p));
        view.putBoolean("growth",RoomRules.growth(p));
        view.putBoolean("active",StudyProgress.active(p));
        view.putBoolean("demo",StudyProgress.demo(p));
        view.putString("mode",RoomRules.of(p).mode());
        view.putBoolean("stored",CraftStudies.stored(p));
        StudyOffers.snapshot(p,view);
        if (!view.getBoolean("active")) return view;
        var book = StudyProgress.data(p);
        for (String id : StudyPath.IDS) {
            view.putInt(id,StudyProgress.rank(p,id));
            var progress = StudyFacts.progress(p,StudyPath.find(id));
            if (progress.step()>0) {
                view.putInt(id+"Step",progress.step());
                view.putLong(id+"Until",progress.until());
            }
        }
        String path = StudyProgress.main(p);
        view.putString("main",path);
        view.putString("track",StudyCommands.tracking(p));
        view.putString("pin",book.getString("pin"));
        view.putBoolean("seen",book.getBoolean("seen"));
        view.putBoolean("show",book.getBoolean("show"));
        var traits = book.getCompound("traits");
        for (String id : java.util.List.of("glide","leap","swim")) view.putBoolean(id,traits.contains(id));
        view.put("organs",book.getList("organs",Tag.TAG_STRING).copy());
        view.putBoolean("farm",CraftStudies.farm(p));
        view.putString("filter",CraftStudies.filter(p));
        view.putInt("marks",EchoStudies.count(p));
        view.putInt("drill",StudyMarkers.remaining(p));
        view.putInt("cooldown",StudyFunding.remaining(p,"awake",StudyProgress.demo(p)));
        var sample = StudySamples.pending(p,path);
        view.putInt("sample",StudySamples.selected(p));
        if (sample!=null) view.putLong("sampleUntil",sample.until());
        if (Growth.enabled(p)) view.put("growthInfo",Growth.snapshot(p));
        PracticeTarget.snapshot(p,view);
        var devices = new ListTag();
        for (var d : StudyDevices.current(p)) {
            var item = new CompoundTag();
            item.putString("kind",d.kind);
            item.putLong("until",d.until);
            item.putBoolean("paused",d.paused);
            if (d.sorter != null) {
                item.putInt("input",d.sorter.input());
                item.putInt("match",d.sorter.matching());
                item.putInt("other",d.sorter.other());
                item.putInt("deposited",d.sorter.deposited());
            }
            devices.add(item);
        }
        view.put("devices",devices);
        return view;
    }
}
