package com.maniac.mod.lobby;

import com.maniac.mod.game.Game;
import com.maniac.mod.net.Net;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Vec3d;

/** Everything that happens outside of rounds: lobby position, start requirements, settings boards. */
public final class Lobby {
    public static final Vec3d POS = new Vec3d(-21.5, 8, 13.5);

    final Game g;
    public final LobbyBoards boards;

    public Lobby(Game g) {
        this.g = g;
        this.boards = new LobbyBoards(g);
    }

    public static String checkStart(int players, int maniacs) {
        if (players < 2) return "Недостаточно игроков, минимальное количество - 2";
        if (players < maniacs + 1) return "Слишком мало игроков, минимальное количество при " + maniacs + (maniacs == 1 ? " маньяке" : " маньяках") + " - " + (maniacs + 1);
        return null;
    }

    public static int capacity(int maniacs) {
        return maniacs == 1 ? 6 : maniacs == 2 ? 14 : 20;
    }

    public void syncConfig(ServerPlayerEntity p) {
        ServerPlayNetworking.send(p, new Net.ConfigSync(g.cfg.serialize() + ";running=" + g.running(), p.hasPermissionLevel(2)));
    }
}
