package net.tsurugi.net;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;
import net.tsurugi.client.ClientThreats;
import net.tsurugi.client.LocateSuggest;
import net.tsurugi.suit.Locator;
import net.tsurugi.suit.SlashHandler;
import net.tsurugi.suit.SuitEvents;
import net.tsurugi.suit.TsurugiStorage;
import net.tsurugi.suit.TsurugiSuit;

public final class Packets {
    private Packets() {}

    /** C2S: player clicked with the blade; angle = measured swing direction in degrees. */
    public record Slash(int angle) {
        public static void encode(Slash m, FriendlyByteBuf b) { b.writeInt(m.angle); }
        public static Slash decode(FriendlyByteBuf b) { return new Slash(b.readInt()); }
        public static void handle(Slash m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer p = ctx.get().getSender();
                if (p != null) SlashHandler.slash(p, m.angle);
            });
            ctx.get().setPacketHandled(true);
        }
    }

    /** C2S: thruster key state (re-sent every few ticks while held). */
    public record Boost(boolean on) {
        public static void encode(Boost m, FriendlyByteBuf b) { b.writeBoolean(m.on); }
        public static Boost decode(FriendlyByteBuf b) { return new Boost(b.readBoolean()); }
        public static void handle(Boost m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer p = ctx.get().getSender();
                if (p != null && TsurugiSuit.isPiloting(p)) SuitEvents.setBoost(p, m.on);
            });
            ctx.get().setPacketHandled(true);
        }
    }

    /** C2S: arm cannon trigger state (re-sent every few ticks while held). */
    public record Cannon(boolean on) {
        public static void encode(Cannon m, FriendlyByteBuf b) { b.writeBoolean(m.on); }
        public static Cannon decode(FriendlyByteBuf b) { return new Cannon(b.readBoolean()); }
        public static void handle(Cannon m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer p = ctx.get().getSender();
                if (p != null && TsurugiSuit.isPiloting(p)) SuitEvents.setCannon(p, m.on);
            });
            ctx.get().setPacketHandled(true);
        }
    }

    /** C2S: board / disengage keybind. */
    public record Toggle() {
        public static void encode(Toggle m, FriendlyByteBuf b) {}
        public static Toggle decode(FriendlyByteBuf b) { return new Toggle(); }
        public static void handle(Toggle m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer p = ctx.get().getSender();
                if (p != null && TsurugiSuit.hasBriefcase(p)) TsurugiSuit.toggle(p);
            });
            ctx.get().setPacketHandled(true);
        }
    }

    /** C2S: open the Tsurugi storage (button / key). */
    public record OpenStorage() {
        public static void encode(OpenStorage m, FriendlyByteBuf b) {}
        public static OpenStorage decode(FriendlyByteBuf b) { return new OpenStorage(); }
        public static void handle(OpenStorage m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer p = ctx.get().getSender();
                if (p != null) TsurugiStorage.open(p); // re-checks that the suit is worn
            });
            ctx.get().setPacketHandled(true);
        }
    }

    /** C2S: the chat autocomplete wants the id list for one kind (0 feature, 1 jigsaw, 2 template, 3 structure). */
    public record LocateRequest(byte kind) {
        public static void encode(LocateRequest m, FriendlyByteBuf b) { b.writeByte(m.kind); }
        public static LocateRequest decode(FriendlyByteBuf b) { return new LocateRequest(b.readByte()); }
        public static void handle(LocateRequest m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer p = ctx.get().getSender();
                if (p != null && TsurugiSuit.hasBriefcase(p) && m.kind >= 0 && m.kind < Locator.KINDS.length) {
                    Network.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p),
                            new LocateList(m.kind, Locator.list(p, m.kind)));
                }
            });
            ctx.get().setPacketHandled(true);
        }
    }

    /** S2C: the ids for one kind, sorted, for the chat autocomplete. */
    public record LocateList(byte kind, List<String> ids) {
        public static void encode(LocateList m, FriendlyByteBuf b) {
            b.writeByte(m.kind);
            b.writeVarInt(m.ids.size());
            for (String s : m.ids) b.writeUtf(s);
        }
        public static LocateList decode(FriendlyByteBuf b) {
            byte kind = b.readByte();
            int n = b.readVarInt();
            List<String> ids = new ArrayList<>(n);
            for (int i = 0; i < n; i++) ids.add(b.readUtf());
            return new LocateList(kind, ids);
        }
        public static void handle(LocateList m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> LocateSuggest.set(m.kind, m.ids)));
            ctx.get().setPacketHandled(true);
        }
    }

    /** S2C: entity ids + category (see ThreatScanner) the sensors currently flag. */
    public record Threats(int[] ids, byte[] cats) {
        public static void encode(Threats m, FriendlyByteBuf b) {
            b.writeVarInt(m.ids.length);
            for (int i = 0; i < m.ids.length; i++) {
                b.writeVarInt(m.ids[i]);
                b.writeByte(m.cats[i]);
            }
        }
        public static Threats decode(FriendlyByteBuf b) {
            int n = b.readVarInt();
            int[] ids = new int[n];
            byte[] cats = new byte[n];
            for (int i = 0; i < n; i++) {
                ids[i] = b.readVarInt();
                cats[i] = b.readByte();
            }
            return new Threats(ids, cats);
        }
        public static void handle(Threats m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> ClientThreats.set(m.ids, m.cats)));
            ctx.get().setPacketHandled(true);
        }
    }
}
