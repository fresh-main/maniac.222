package com.maniac.mod.lobby;

import com.maniac.mod.net.Net;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** Chat texts of the lobby boards, taken verbatim from the datapack (assets/maniac/lobby/*.json). */
public final class LobbyMessages {
    private LobbyMessages() {}

    public static void send(ServerPlayerEntity p, String name) {
        try (InputStream in = LobbyMessages.class.getResourceAsStream("/assets/maniac/lobby/" + name + ".json")) {
            if (in == null) return;
            String json = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            p.sendMessage(Text.Serialization.fromLenientJson(json, p.server.getRegistryManager()), false);
            if ((name.equals("tg") || name.equals("mc_inside") || name.equals("youtube"))
                    && ServerPlayNetworking.canSend(p, Net.SocialQr.ID)) {
                ServerPlayNetworking.send(p, new Net.SocialQr(name));
            }
        } catch (IOException ignored) {
        }
    }
}
