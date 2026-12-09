package com.maniac.mod.lobby;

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
        } catch (IOException ignored) {
        }
    }
}
