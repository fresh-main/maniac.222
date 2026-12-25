package com.maniac.mod.lobby;

import com.maniac.mod.game.Game;
import com.maniac.mod.net.Net;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

/** Everything that happens outside of rounds: lobby position, start requirements, settings boards. */
public final class Lobby {
    public static final Vec3d POS = new Vec3d(-21.5, 8, 13.5);

    final Game g;
    public final LobbyBoards boards;
    public final String[] maniacs = {"Рандом", "Рандом", "Рандом"};

    public Lobby(Game g) {
        this.g = g;
        this.boards = new LobbyBoards(g);
    }

    /** Players picked on the boards as maniacs (in slot order), limited to those taking part in the round. */
    public List<ServerPlayerEntity> chosenManiacs(List<ServerPlayerEntity> pool, int count) {
        List<ServerPlayerEntity> out = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            for (ServerPlayerEntity p : pool) {
                if (p.getGameProfile().getName().equals(maniacs[i]) && !out.contains(p)) out.add(p);
            }
        }
        return out;
    }

    public void forget(String name) {
        for (int i = 0; i < maniacs.length; i++) if (maniacs[i].equals(name)) maniacs[i] = "Рандом";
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
        ServerPlayNetworking.send(p, new Net.ConfigSync(g.cfg.serialize() + ";" + GameConfig.presetTable() + ";running=" + g.running(), p.hasPermissionLevel(2)));
    }
}
