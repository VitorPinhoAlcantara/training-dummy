package com.trainingdummy.event;

import com.trainingdummy.TrainingDummyMod;
import com.trainingdummy.entity.DamageCategory;
import com.trainingdummy.entity.DummyEntity;
import com.trainingdummy.entity.ScoreboardDummyEntity;
import com.trainingdummy.network.DummyDamagePayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.EnumMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@EventBusSubscriber(modid = TrainingDummyMod.MODID)
public final class DummyCombatEvents {

    private static final int QUIET_TICKS_TO_CLOSE = 4;
    private static final int MAX_HIT_TICKS = 10;

    private static final Map<HitKey, PendingHit> PENDING_HITS = new LinkedHashMap<>();

    private record HitKey(UUID attacker, int dummyId) {
    }

    private static final class PendingHit {
        final ServerPlayer attacker;
        final DummyEntity dummy;
        final Map<DamageCategory, Double> breakdown = new EnumMap<>(DamageCategory.class);
        double total;
        boolean excludedFromRank;
        int age;
        int quietTicks;

        PendingHit(ServerPlayer attacker, DummyEntity dummy) {
            this.attacker = attacker;
            this.dummy = dummy;
        }
    }

    @SubscribeEvent
    static void onLivingDamagePre(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof DummyEntity)) {
            return;
        }
        float amount = event.getNewDamage();
        if (Float.isInfinite(amount) || Float.isNaN(amount)) {
            event.setNewDamage(Float.MAX_VALUE);
            if (event.getSource().getEntity() instanceof ServerPlayer attacker) {
                attacker.sendSystemMessage(Component.translatable("trainingdummy.combat.damageCapped"));
            }
        }
    }

    @SubscribeEvent
    static void onLivingDamagePost(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof DummyEntity dummy)) {
            return;
        }
        float amount = event.getNewDamage();
        if (amount <= 0.0F) {
            return;
        }
        dummy.setLastDamageTaken(amount);
        ServerPlayer attacker = event.getSource().getEntity() instanceof ServerPlayer player ? player : null;
        boolean scoreboard = dummy instanceof ScoreboardDummyEntity;
        if (attacker != null) {
            dummy.rememberAttacker(attacker);
        } else if (scoreboard) {
            return;
        }

        PendingHit hit = PENDING_HITS.computeIfAbsent(
                new HitKey(attacker == null ? null : attacker.getUUID(), dummy.getId()),
                key -> new PendingHit(attacker, dummy));
        hit.breakdown.merge(DamageCategory.classify(event.getSource()), (double) amount, Double::sum);
        hit.total += amount;
        hit.quietTicks = 0;
        if (scoreboard && !hit.excludedFromRank && !ScoreboardCombatEvents.countsForRank(attacker)) {
            hit.excludedFromRank = true;
        }
    }

    @SubscribeEvent
    static void onAttackEntity(AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getTarget() instanceof DummyEntity dummy) {
            PendingHit previous = PENDING_HITS.remove(new HitKey(player.getUUID(), dummy.getId()));
            if (previous != null) {
                finish(previous);
            }
        }
    }

    @SubscribeEvent
    static void onServerTickPost(ServerTickEvent.Post event) {
        for (Iterator<PendingHit> it = PENDING_HITS.values().iterator(); it.hasNext(); ) {
            PendingHit hit = it.next();
            hit.age++;
            hit.quietTicks++;
            if (hit.quietTicks >= QUIET_TICKS_TO_CLOSE || hit.age >= MAX_HIT_TICKS) {
                it.remove();
                finish(hit);
            }
        }
    }

    private static void finish(PendingHit hit) {
        if (hit.dummy instanceof ScoreboardDummyEntity && !hit.excludedFromRank
                && !ScoreboardCombatEvents.withinHitLimit(hit.attacker, hit.total)) {
            hit.excludedFromRank = true;
        }
        DummyDamagePayload payload = new DummyDamagePayload(hit.dummy.getId(), hit.total, hit.breakdown,
                hit.dummy.getDisplayMetric(), hit.excludedFromRank);
        if (!(hit.dummy instanceof ScoreboardDummyEntity)) {
            if (!hit.dummy.isRemoved()) {
                for (ServerPlayer recent : hit.dummy.recentAttackers()) {
                    PacketDistributor.sendToPlayer(recent, payload);
                }
            }
            return;
        }
        if (hit.attacker.isRemoved()) {
            return;
        }
        PacketDistributor.sendToPlayer(hit.attacker, payload);
        if (!hit.excludedFromRank) {
            ScoreboardCombatEvents.recordHit(hit.attacker, hit.total);
        }
    }

    private DummyCombatEvents() {
    }
}
