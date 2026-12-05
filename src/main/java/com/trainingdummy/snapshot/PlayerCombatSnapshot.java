package com.trainingdummy.snapshot;

import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

public record PlayerCombatSnapshot(String playerName, UUID playerUuid, double damage) {

    public static PlayerCombatSnapshot capture(ServerPlayer player, double damage) {
        return new PlayerCombatSnapshot(player.getGameProfile().getName(), player.getUUID(), damage);
    }
}
