package com.trainingdummy.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PlayerSkinRenderCache;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.component.ResolvableProfile;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

final class DummySkinReload {

    private static final long COOLDOWN_MILLIS = 15_000L;

    private static final Map<String, CompletableFuture<Optional<PlayerSkin>>> RELOADED = new HashMap<>();
    private static final Map<String, Long> LAST_RELOAD = new HashMap<>();

    static Optional<PlayerSkin> get(String name) {
        CompletableFuture<Optional<PlayerSkin>> future = RELOADED.get(name.toLowerCase(Locale.ROOT));
        return future == null ? Optional.empty() : future.getNow(Optional.empty());
    }

    static boolean reload(String name) {
        String key = name.toLowerCase(Locale.ROOT);
        long now = System.currentTimeMillis();
        if (now - LAST_RELOAD.getOrDefault(key, 0L) < COOLDOWN_MILLIS) {
            return true;
        }
        Minecraft mc = Minecraft.getInstance();
        Optional<PlayerSkinRenderCache.RenderInfo> info = mc.playerSkinRenderCache()
                .lookup(ResolvableProfile.createUnresolved(name)).getNow(Optional.empty());
        if (info.isEmpty()) {
            return false;
        }
        UUID id = info.get().gameProfile().id();
        LAST_RELOAD.put(key, now);
        CompletableFuture<Optional<PlayerSkin>> previous = RELOADED.get(key);
        CompletableFuture<Optional<PlayerSkin>> fresh = CompletableFuture
                .supplyAsync(() -> mc.services().sessionService().fetchProfile(id, true), Util.nonCriticalIoPool())
                .thenComposeAsync(result -> result == null ? CompletableFuture.completedFuture(Optional.<PlayerSkin>empty())
                        : mc.getSkinManager().get(result.profile()), mc)
                .exceptionally(e -> Optional.empty());
        RELOADED.put(key, previous == null ? fresh
                : fresh.thenApply(skin -> skin.or(() -> previous.getNow(Optional.empty()))));
        return true;
    }

    private DummySkinReload() {
    }
}
