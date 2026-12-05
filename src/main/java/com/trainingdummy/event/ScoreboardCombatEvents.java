package com.trainingdummy.event;

import com.trainingdummy.TrainingDummyMod;
import com.trainingdummy.config.CommonConfig;
import com.trainingdummy.entity.ScoreboardDummyEntity;
import com.trainingdummy.integrity.AttackIntegrity;
import com.trainingdummy.rank.LeaderboardCache;
import com.trainingdummy.rank.PendingCandidateTracker;
import com.trainingdummy.snapshot.PlayerCombatSnapshot;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@EventBusSubscriber(modid = TrainingDummyMod.MODID)
public final class ScoreboardCombatEvents {

    private static final Map<PendingHit, Float> PENDING_HITS = new HashMap<>();

    private record PendingHit(ServerPlayer attacker, int dummyId) {
    }

    @SubscribeEvent
    static void onLivingDamagePost(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof ScoreboardDummyEntity)) {
            return;
        }
        if (!(event.getSource().getEntity() instanceof ServerPlayer attacker)) {
            return;
        }
        float amount = event.getInflictedDamage();
        if (amount <= 0.0F) {
            return;
        }

        if (attacker.isCreative()) {
            return;
        }
        if (CommonConfig.isWeaponBlacklisted(attacker.getMainHandItem().getItem())) {
            return;
        }
        if (AttackIntegrity.hasTamperedBase(attacker)) {
            TrainingDummyMod.LOGGER.warn("Ignoring dummy hit from {} for leaderboard purposes - a combat " +
                    "attribute's base value doesn't match vanilla defaults (possible /attribute tampering)",
                    attacker.getGameProfile().name());
            return;
        }

        PENDING_HITS.merge(new PendingHit(attacker, event.getEntity().getId()), amount,
                (total, extra) -> Math.min(total + extra, Float.MAX_VALUE));
    }

    @SubscribeEvent
    static void onServerTickPost(ServerTickEvent.Post event) {
        if (PENDING_HITS.isEmpty()) {
            return;
        }
        List<Map.Entry<PendingHit, Float>> hits = new ArrayList<>(PENDING_HITS.entrySet());
        PENDING_HITS.clear();
        for (Map.Entry<PendingHit, Float> hit : hits) {
            if (!hit.getKey().attacker().isRemoved()) {
                recordHit(hit.getKey().attacker(), hit.getValue());
            }
        }
    }

    private static void recordHit(ServerPlayer attacker, float amount) {
        String playerName = attacker.getGameProfile().name();

        if (LeaderboardCache.qualifiesLocal(playerName, amount)) {
            int localRank = LeaderboardCache.applyLocalUpdate(playerName, attacker.getUUID(), amount);
            attacker.sendSystemMessage(Component.translatable("trainingdummy.record.local", localRank));
        }

        if (LeaderboardCache.globalAvailable() && LeaderboardCache.qualifiesGlobal(playerName, amount)) {
            if (LeaderboardCache.globalLoaded()) {
                int globalRank = LeaderboardCache.applyGlobalOptimisticUpdate(playerName, attacker.getUUID(), amount);
                attacker.sendSystemMessage(Component.translatable("trainingdummy.record.achieved", globalRank));
            } else if (attacker.level().getServer() != null) {
                LeaderboardCache.refreshGlobalIfStale(attacker.level().getServer(), null);
            }

            PlayerCombatSnapshot snapshot = PlayerCombatSnapshot.capture(attacker, amount);
            long debounceTicks = CommonConfig.RECORD_DEBOUNCE_SECONDS.get() * 20L;
            PendingCandidateTracker.offerCandidate(snapshot, attacker.level().getGameTime(), debounceTicks);
        }
    }

    private ScoreboardCombatEvents() {
    }
}
