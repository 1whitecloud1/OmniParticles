package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.client.render.CombatAppearance;
import java.util.BitSet;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** Server-to-client immutable appearance. This channel cannot cast or report hits. */
public final class CombatLook {
    private static final int MAX_MASK_BYTES = 216;
    private static final String VERSION = "4";
    private static final SimpleChannel BUS = NetworkRegistry.newSimpleChannel(
            new ResourceLocation("omniparticles","combat_look"), () -> VERSION, VERSION::equals,VERSION::equals);

    public record Payload(int wings, int wingMax, int wingPose, int halo, int haloMax, int claw, long clawSince,
                          int flags, int element, int wingCells, int haloCells, int clawCells, BitSet hidden, BitSet coreMask, OrganTelemetry pose) {
        static final Payload EMPTY = new Payload(-1,0,0,-1,0,-1,0,0,-1,0,0,0,new BitSet(),new BitSet(),OrganTelemetry.EMPTY);
        public boolean wingOn() { return wings>=0; }
        public boolean haloOn() { return halo>=0; }
        public boolean clawOn() { return claw>=0; }
        public boolean guard() { return (flags&1)!=0; }
        public boolean ringOut() { return (flags&2)!=0; }
        public boolean mobilityOn() { return (flags&4)!=0; }
        public boolean camouflaged() { return (flags&8)!=0; }
        public boolean critical() { return (flags&16)!=0; }
    }

    public record Snapshot(UUID owner,int actor,ResourceLocation level,Payload view) {}

    private CombatLook() {}
    static void install() {
        BUS.messageBuilder(Snapshot.class,0,NetworkDirection.PLAY_TO_CLIENT)
                .encoder(CombatLook::write).decoder(CombatLook::read)
                .consumerMainThread((msg, ctx) -> {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> CombatAppearance.accept(msg));
                    ctx.get().setPacketHandled(true);
                }).add();
    }
    static void broadcast(ServerPlayer actor,Payload look) {
        BUS.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> actor),message(actor,look));
    }
    static void to(ServerPlayer watcher,ServerPlayer actor,Payload look) {
        BUS.send(PacketDistributor.PLAYER.with(() -> watcher),message(actor,look));
    }
    private static Snapshot message(ServerPlayer actor,Payload look) {
        return new Snapshot(actor.getUUID(), actor.getId(), actor.serverLevel().dimension().location(),look);
    }

    private static void write(Snapshot msg,FriendlyByteBuf out) {
        var p=msg.view();
        out.writeUUID(msg.owner()); out.writeVarInt(msg.actor()); out.writeResourceLocation(msg.level());
        out.writeVarInt(p.wings()); out.writeByte(p.wingMax()); out.writeByte(p.wingPose());
        out.writeVarInt(p.halo()); out.writeByte(p.haloMax()); out.writeByte(p.claw()); out.writeVarLong(p.clawSince());
        out.writeByte(p.flags()); out.writeByte(p.element());
        out.writeVarInt(p.wingCells()); out.writeVarInt(p.haloCells()); out.writeVarInt(p.clawCells());
        out.writeByteArray(p.hidden().toByteArray());
        // 0 = no active core, 1 = exact existing hidden mask, 2 = distinct mask when worn sockets are present.
        int mode=p.coreMask().isEmpty()?0:p.coreMask().equals(p.hidden())?1:2;
        out.writeByte(mode);
        if(mode==2)out.writeByteArray(p.coreMask().toByteArray());
        p.pose().write(out);
    }

    private static Snapshot read(FriendlyByteBuf in) {
        UUID id=in.readUUID(); int actor=in.readVarInt(); ResourceLocation level=in.readResourceLocation();
        int w=in.readVarInt(), wm=in.readByte(), wp=in.readByte();
        int h=in.readVarInt(), hm=in.readByte(), claw=in.readByte(); long since=in.readVarLong();
        int flags=in.readUnsignedByte(), element=in.readByte();
        int wc=in.readVarInt(), hc=in.readVarInt(), cc=in.readVarInt();
        BitSet mask=BitSet.valueOf(in.readByteArray(MAX_MASK_BYTES));
        int mode=in.readUnsignedByte();
        if(mode>2)throw new IllegalArgumentException("Invalid core mask mode");
        BitSet core=mode==0?new BitSet():mode==1?mask:BitSet.valueOf(in.readByteArray(MAX_MASK_BYTES));
        if(mode!=0){
            var extra=(BitSet)core.clone();extra.andNot(mask);
            if(core.cardinality()<240||!extra.isEmpty())throw new IllegalArgumentException("Invalid core loan");
        }
        if (w< -1 || w>=1<<20 || wm<0 || wm>20 || wp<0 || wp>3 || h< -1 || h>=1<<9
                || hm<0 || hm>9 || claw< -1 || claw>6 || since<0 || flags>=32 || element< -1 || element>5
                || !validCount(wc) || !validCount(hc) || !validCount(cc)) {
            throw new IllegalArgumentException("Invalid OmniParticles combat appearance");
        }
        return new Snapshot(id,actor,level,new Payload(w,wm,wp,h,hm,claw,since,flags,element,wc,hc,cc,mask,core,OrganTelemetry.read(in)));
    }
    private static boolean validCount(int value) { return value>=0&&value<=1728; }
}
