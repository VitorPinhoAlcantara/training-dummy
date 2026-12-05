package com.trainingdummy.event;

import com.trainingdummy.TrainingDummyMod;
import com.trainingdummy.config.CommonConfig;
import com.trainingdummy.integrity.AttackIntegrity;
import com.trainingdummy.rank.LeaderboardCache;
import com.trainingdummy.rank.PendingCandidateTracker;
import com.trainingdummy.snapshot.PlayerCombatSnapshot;
import com.trainingdummy.util.DamageFormat;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

public final class ScoreboardCombatEvents {

    static final double MAX_WEAPON_BASE_DAMAGE = 100_000.0D;
    static final double MAX_HIT_DAMAGE = 10_000_000_000.0D;

    static boolean countsForRank(ServerPlayer attacker) {
        if (attacker.isCreative()) {
            return false;
        }
        if (CommonConfig.isWeaponBlacklisted(attacker.getMainHandItem().getItem())) {
            return false;
        }
        if (AttackIntegrity.hasTamperedBase(attacker)) {
            TrainingDummyMod.LOGGER.warn("Ignoring dummy hit from {} for leaderboard purposes - a combat " +
                    "attribute's base value doesn't match vanilla defaults (possible /attribute tampering)",
                    attacker.getGameProfile().getName());
            return false;
        }
        double weaponDamage = weaponBaseDamage(attacker);
        if (weaponDamage > MAX_WEAPON_BASE_DAMAGE) {
            TrainingDummyMod.LOGGER.warn("Ignoring dummy hit from {} for leaderboard purposes - main hand weapon " +
                    "base damage {} is above the {} limit", attacker.getGameProfile().getName(), weaponDamage, MAX_WEAPON_BASE_DAMAGE);
            return false;
        }
        return true;
    }

    static boolean withinHitLimit(ServerPlayer attacker, double amount) {
        if (amount <= MAX_HIT_DAMAGE) {
            return true;
        }
        TrainingDummyMod.LOGGER.warn("Ignoring dummy hit from {} for leaderboard purposes - {} damage is above the {} limit",
                attacker.getGameProfile().getName(), amount, MAX_HIT_DAMAGE);
        return false;
    }

    private static double weaponBaseDamage(ServerPlayer attacker) {
        double[] damage = {attacker.getAttributeBaseValue(Attributes.ATTACK_DAMAGE)};
        attacker.getMainHandItem().forEachModifier(EquipmentSlot.MAINHAND, (attribute, modifier) -> {
            if (attribute.equals(Attributes.ATTACK_DAMAGE) && modifier.operation() == AttributeModifier.Operation.ADD_VALUE) {
                damage[0] += modifier.amount();
            }
        });
        return damage[0];
    }

    static void recordHit(ServerPlayer attacker, double amount) {
        String playerName = attacker.getGameProfile().getName();
        String formatted = DamageFormat.format(amount);

        if (LeaderboardCache.qualifiesLocal(playerName, amount)) {
            int localRank = LeaderboardCache.applyLocalUpdate(playerName, attacker.getUUID(), amount);
            attacker.sendSystemMessage(Component.translatable("trainingdummy.record.local", localRank, formatted));
        }

        if (LeaderboardCache.globalAvailable() && LeaderboardCache.qualifiesGlobal(playerName, amount)) {
            if (LeaderboardCache.globalLoaded()) {
                int globalRank = LeaderboardCache.applyGlobalOptimisticUpdate(playerName, attacker.getUUID(), amount);
                attacker.sendSystemMessage(Component.translatable("trainingdummy.record.achieved", globalRank, formatted));
            } else if (attacker.getServer() != null) {
                LeaderboardCache.refreshGlobalIfStale(attacker.getServer(), null);
            }

            PlayerCombatSnapshot snapshot = PlayerCombatSnapshot.capture(attacker, amount);
            long debounceTicks = CommonConfig.RECORD_DEBOUNCE_SECONDS.get() * 20L;
            PendingCandidateTracker.offerCandidate(snapshot, attacker.level().getGameTime(), debounceTicks);
        }
    }

    private ScoreboardCombatEvents() {
    }
}
