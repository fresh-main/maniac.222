package com.maniac.mod.net;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public final class Net {
    private Net() {}
    public record LobbyInfo(String location, int players, int capacity, int countdown) implements CustomPayload {
        public static final Id<LobbyInfo> ID = new Id<>(Identifier.of("maniac", "lobby_info"));
        public static final PacketCodec<RegistryByteBuf, LobbyInfo> CODEC = PacketCodec.of(
                (p, b) -> { b.writeString(p.location); b.writeVarInt(p.players); b.writeVarInt(p.capacity); b.writeVarInt(p.countdown + 1); },
                b -> new LobbyInfo(b.readString(), b.readVarInt(), b.readVarInt(), b.readVarInt() - 1));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /**
     * Full HUD state, sent every 2 ticks to players in a match.
     * chips: one ability per line, "label|key|state|ticks" (state 0 ready, 1 cooldown, 2 active).
     * flags: 1 exhausted, 2 blackout, 4 camera, 8 static, 16 stunned, 32 frozen, 64 stamina enabled, 128 in vents.
     */
    public record Hud(byte phase, byte role, float hp, float maxHp, int stamina, int maxStamina,
                      int timeLeft, int huntLeft, int alive, int escaped, int dead, int police,
                      String chips, int holdProgress, String holdLabel, byte heartbeat,
                      int camIndex, int camTime, int camCount, int carry, int capacity, int flags) implements CustomPayload {
        public static final Id<Hud> ID = new Id<>(Identifier.of("maniac", "hud"));
        public static final PacketCodec<RegistryByteBuf, Hud> CODEC = PacketCodec.of(Hud::write, Hud::read);
        public static Hud empty() {
            return new Hud((byte) 0, (byte) 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, "", 0, "", (byte) 0, 0, 0, 0, 0, 0, 0);
        }
        void write(RegistryByteBuf b) {
            b.writeByte(phase); b.writeByte(role); b.writeFloat(hp); b.writeFloat(maxHp);
            b.writeVarInt(stamina); b.writeVarInt(maxStamina); b.writeVarInt(timeLeft); b.writeVarInt(huntLeft);
            b.writeVarInt(alive); b.writeVarInt(escaped); b.writeVarInt(dead); b.writeVarInt(police);
            b.writeString(chips); b.writeVarInt(holdProgress); b.writeString(holdLabel); b.writeByte(heartbeat);
            b.writeVarInt(camIndex); b.writeVarInt(camTime); b.writeVarInt(camCount);
            b.writeVarInt(carry); b.writeVarInt(capacity); b.writeVarInt(flags);
        }
        static Hud read(RegistryByteBuf b) {
            return new Hud(b.readByte(), b.readByte(), b.readFloat(), b.readFloat(), b.readVarInt(), b.readVarInt(),
                    b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(),
                    b.readString(), b.readVarInt(), b.readString(), b.readByte(),
                    b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt());
        }
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Toast notification (replaces actionbar spam). style: 0 info, 1 good, 2 bad, 3 warn, 4 big banner */
    public record Notice(String text, byte style) implements CustomPayload {
        public static final Id<Notice> ID = new Id<>(Identifier.of("maniac", "notice"));
        public static final PacketCodec<RegistryByteBuf, Notice> CODEC = PacketCodec.of(
                (p, b) -> { b.writeString(p.text); b.writeByte(p.style); },
                b -> new Notice(b.readString(), b.readByte()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Config snapshot for the settings screen (key=value;...) */
    public record ConfigSync(String data, boolean canEdit) implements CustomPayload {
        public static final Id<ConfigSync> ID = new Id<>(Identifier.of("maniac", "config"));
        public static final PacketCodec<RegistryByteBuf, ConfigSync> CODEC = PacketCodec.of(
                (p, b) -> { b.writeString(p.data, 32767); b.writeBoolean(p.canEdit); },
                b -> new ConfigSync(b.readString(32767), b.readBoolean()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Player's coin balance; delta != 0 triggers a "+N" flash on the client. */
    public record Coins(int coins, int delta) implements CustomPayload {
        public static final Id<Coins> ID = new Id<>(Identifier.of("maniac", "coins"));
        public static final PacketCodec<RegistryByteBuf, Coins> CODEC = PacketCodec.of(
                (p, b) -> { b.writeVarInt(p.coins); b.writeVarInt(p.delta); },
                b -> new Coins(b.readVarInt(), b.readVarInt()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Shop profile for the inventory screen: six upgrade levels, then five next-round purchases. */
    public record Upgrades(int[] values) implements CustomPayload {
        public static final Id<Upgrades> ID = new Id<>(Identifier.of("maniac", "upgrades"));
        public static final PacketCodec<RegistryByteBuf, Upgrades> CODEC = PacketCodec.of(
                (p, b) -> b.writeIntArray(p.values), b -> new Upgrades(b.readIntArray(11)));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public record StatsLine(String label,int count,int coins) {}
    /** Round summary. team: "0name" died, "1name" survived, "2name" escaped; goal is empty when everything is bought. */
    public record Stats(String role, String outcome, int durationSec, java.util.List<StatsLine> lines,
                        java.util.List<String> modifiers, int total, int balance, boolean maniacWon,
                        java.util.List<String> team, String goal, int goalPrice) implements CustomPayload {
        public static final Id<Stats> ID = new Id<>(Identifier.of("maniac", "stats"));
        public static final PacketCodec<RegistryByteBuf, Stats> CODEC = PacketCodec.of(Stats::write, Stats::read);
        void write(RegistryByteBuf b) {
            b.writeString(role); b.writeString(outcome); b.writeVarInt(durationSec);
            b.writeVarInt(lines.size());
            for (StatsLine l : lines) { b.writeString(l.label); b.writeVarInt(l.count); b.writeVarInt(l.coins); }
            b.writeVarInt(modifiers.size());
            for (String m : modifiers) b.writeString(m);
            b.writeVarInt(total); b.writeVarInt(balance); b.writeBoolean(maniacWon);
            b.writeVarInt(team.size());
            for (String m : team) b.writeString(m);
            b.writeString(goal); b.writeVarInt(goalPrice);
        }
        static Stats read(RegistryByteBuf b) {
            String role = b.readString(), outcome = b.readString();
            int duration = b.readVarInt();
            var lines = new java.util.ArrayList<StatsLine>();
            for (int i = b.readVarInt(); i > 0; i--) lines.add(new StatsLine(b.readString(), b.readVarInt(), b.readVarInt()));
            var mods = new java.util.ArrayList<String>();
            for (int i = b.readVarInt(); i > 0; i--) mods.add(b.readString());
            int total = b.readVarInt(), balance = b.readVarInt();
            boolean maniacWon = b.readBoolean();
            var team = new java.util.ArrayList<String>();
            for (int i = b.readVarInt(); i > 0; i--) team.add(b.readString());
            return new Stats(role, outcome, duration, lines, mods, total, balance, maniacWon, team, b.readString(), b.readVarInt());
        }
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Client → server action. */
    public record Action(String action, String arg) implements CustomPayload {
        public static final Id<Action> ID = new Id<>(Identifier.of("maniac", "action"));
        public static final PacketCodec<RegistryByteBuf, Action> CODEC = PacketCodec.of(
                (p, b) -> { b.writeString(p.action); b.writeString(p.arg); },
                b -> new Action(b.readString(), b.readString()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Client → server: the crawl key was pressed or released. */
    public record CrawlKey(boolean down) implements CustomPayload {
        public static final Id<CrawlKey> ID = new Id<>(Identifier.of("maniac", "crawl_key"));
        public static final PacketCodec<RegistryByteBuf, CrawlKey> CODEC = PacketCodec.of(
                (p, b) -> b.writeBoolean(p.down),
                b -> new CrawlKey(b.readBoolean()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Opens the factory authorization terminal for the receiving player. */
    public record FactoryTerminal(boolean open) implements CustomPayload {
        public static final Id<FactoryTerminal> ID = new Id<>(Identifier.of("maniac", "factory_terminal"));
        public static final PacketCodec<RegistryByteBuf, FactoryTerminal> CODEC = PacketCodec.of(
                (p, b) -> b.writeBoolean(p.open), b -> new FactoryTerminal(b.readBoolean()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public record ElevatorStep(double dy, double floorY) implements CustomPayload {
        public static final Id<ElevatorStep> ID = new Id<>(Identifier.of("maniac", "elevator_step"));
        public static final PacketCodec<RegistryByteBuf, ElevatorStep> CODEC = PacketCodec.of(
                (p, b) -> { b.writeDouble(p.dy); b.writeDouble(p.floorY); }, b -> new ElevatorStep(b.readDouble(), b.readDouble()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public record CameraView(boolean active, float yaw, float pitch) implements CustomPayload {
        public static final Id<CameraView> ID = new Id<>(Identifier.of("maniac", "camera_view"));
        public static final PacketCodec<RegistryByteBuf, CameraView> CODEC = PacketCodec.of(
                (p, b) -> { b.writeBoolean(p.active); b.writeFloat(p.yaw); b.writeFloat(p.pitch); },
                b -> new CameraView(b.readBoolean(), b.readFloat(), b.readFloat()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Shows a social link's QR image on the receiving player's HUD. */
    public record SocialQr(String link) implements CustomPayload {
        public static final Id<SocialQr> ID = new Id<>(Identifier.of("maniac", "social_qr"));
        public static final PacketCodec<RegistryByteBuf, SocialQr> CODEC = PacketCodec.of(
                (p, b) -> b.writeString(p.link, 32), b -> new SocialQr(b.readString(32)));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Server → clients: whether a player is crawling (key held or forced by a mechanic). */
    public record CrawlSync(java.util.UUID player, boolean crawling) implements CustomPayload {
        public static final Id<CrawlSync> ID = new Id<>(Identifier.of("maniac", "crawl_sync"));
        public static final PacketCodec<RegistryByteBuf, CrawlSync> CODEC = PacketCodec.of(
                (p, b) -> { b.writeUuid(p.player); b.writeBoolean(p.crawling); },
                b -> new CrawlSync(b.readUuid(), b.readBoolean()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public static void register() {
        PayloadTypeRegistry.playS2C().register(LobbyInfo.ID, LobbyInfo.CODEC);
        PayloadTypeRegistry.playS2C().register(CameraView.ID, CameraView.CODEC);
        PayloadTypeRegistry.playS2C().register(SocialQr.ID, SocialQr.CODEC);
        PayloadTypeRegistry.playS2C().register(ElevatorStep.ID, ElevatorStep.CODEC);
        PayloadTypeRegistry.playS2C().register(FactoryTerminal.ID, FactoryTerminal.CODEC);
        PayloadTypeRegistry.playS2C().register(Hud.ID, Hud.CODEC);
        PayloadTypeRegistry.playS2C().register(Notice.ID, Notice.CODEC);
        PayloadTypeRegistry.playS2C().register(Coins.ID, Coins.CODEC);
        PayloadTypeRegistry.playS2C().register(Upgrades.ID, Upgrades.CODEC);
        PayloadTypeRegistry.playS2C().register(Stats.ID,Stats.CODEC);
        PayloadTypeRegistry.playS2C().register(ConfigSync.ID, ConfigSync.CODEC);
        PayloadTypeRegistry.playC2S().register(Action.ID, Action.CODEC);
        PayloadTypeRegistry.playC2S().register(CrawlKey.ID, CrawlKey.CODEC);
        PayloadTypeRegistry.playS2C().register(CrawlSync.ID, CrawlSync.CODEC);
    }
}
