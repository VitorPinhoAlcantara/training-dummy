package com.trainingdummy.event;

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
            return false;
        }
        return weaponBaseDamage(attacker) <= MAX_WEAPON_BASE_DAMAGE;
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
        String playerName = attacker.getGameProfile().name();
        String formatted = DamageFormat.format(amount);

        if (LeaderboardCache.qualifiesLocal(playerName, amount)) {
            int localRank = LeaderboardCache.applyLocalUpdate(playerName, attacker.getUUID(), amount);
            attacker.sendSystemMessage(Component.translatable("trainingdummy.record.local", localRank, formatted));
        }

        if (LeaderboardCache.globalAvailable() && LeaderboardCache.qualifiesGlobal(playerName, amount)) {
            if (LeaderboardCache.globalLoaded()) {
                LeaderboardCache.applyGlobalOptimisticUpdate(playerName, attacker.getUUID(), amount);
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
