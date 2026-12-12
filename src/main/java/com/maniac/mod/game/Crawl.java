package com.maniac.mod.game;

import com.maniac.mod.net.Net;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.ArrayList;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Crawling as a real player pose. A player crawls while at least one source is active: the crawl key ("key"),
 * or a mechanic that forces it ("vent", "knock"). The server keeps the sources and tells every client who is
 * crawling; a mixin on PlayerEntity#updatePose then holds the swimming pose on both sides.
 */
public final class Crawl {
    private static final Map<UUID, Set<String>> SERVER = new ConcurrentHashMap<>();
    public static final Set<UUID> CLIENT = ConcurrentHashMap.newKeySet();

    private Crawl() {}

    public static boolean is(PlayerEntity p) {
        if (p.getWorld().isClient) return CLIENT.contains(p.getUuid());
        return crawling(p.getUuid());
    }

    public static boolean crawling(UUID id) {
        Set<String> sources = SERVER.get(id);
        return sources != null && !sources.isEmpty();
    }

    public static void set(MinecraftServer server, UUID id, String source, boolean on) {
        boolean before = crawling(id);
        Set<String> sources = SERVER.computeIfAbsent(id, k -> ConcurrentHashMap.newKeySet());
        if (on) sources.add(source);
        else sources.remove(source);
        if (sources.isEmpty()) SERVER.remove(id);
        boolean after = crawling(id);
        if (before != after) broadcast(server, id, after);
    }

    public static void echo(ServerPlayerEntity p) {
        ServerPlayNetworking.send(p, new Net.CrawlSync(p.getUuid(), crawling(p.getUuid())));
    }

    public static void drop(MinecraftServer server, UUID id) {
        if (SERVER.remove(id) != null) broadcast(server, id, false);
    }

    public static void dropAll(MinecraftServer server) {
        for (UUID id : new ArrayList<>(SERVER.keySet())) drop(server, id);
    }

    public static void sendAll(ServerPlayerEntity to) {
        for (UUID id : SERVER.keySet()) ServerPlayNetworking.send(to, new Net.CrawlSync(id, true));
    }

    static void broadcast(MinecraftServer server, UUID id, boolean on) {
        Net.CrawlSync msg = new Net.CrawlSync(id, on);
        for (ServerPlayerEntity q : server.getPlayerManager().getPlayerList()) ServerPlayNetworking.send(q, msg);
    }
}
