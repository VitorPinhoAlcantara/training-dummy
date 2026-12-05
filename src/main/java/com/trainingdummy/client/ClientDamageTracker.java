package com.trainingdummy.client;

import com.trainingdummy.TrainingDummyMod;
import com.trainingdummy.config.ClientConfig;
import com.trainingdummy.entity.DamageCategory;
import com.trainingdummy.entity.DummyDisplayMetric;
import com.trainingdummy.util.DamageFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@EventBusSubscriber(modid = TrainingDummyMod.MODID, value = Dist.CLIENT)
public final class ClientDamageTracker {

    private static final double MIN_DPS_WINDOW_SECONDS = 1.0D;




    private static final double STATE_EXPIRY_SECONDS = 30.0D;

    private static final Map<Integer, PerDummyState> STATES = new ConcurrentHashMap<>();

    private static int lastActiveDummyId = -1;

    public static void recordHit(int dummyId, double amount, Map<DamageCategory, Double> breakdown,
                                 DummyDisplayMetric metric, boolean excludedFromRank) {
        long now = currentTick();
        double resetTicks = ClientConfig.HIT_RESET_SECONDS.get() * 20.0D;

        PerDummyState state = STATES.computeIfAbsent(dummyId, id -> new PerDummyState());
        if (state.lastHitTick == Long.MIN_VALUE || now - state.lastHitTick > resetTicks) {
            state.streakTotal = 0.0D;
            state.streakStartTick = now;
        }
        state.lastHitAmount = amount;
        state.lastBreakdown = breakdown;
        state.streakTotal += amount;
        state.lastHitTick = now;
        state.metric = metric;

        Component message = metric == DummyDisplayMetric.PER_HIT
                ? formatPerHitMessage(state)
                : formatMessage(currentMetricValue(state, now), metric);
        state.lastMessage = excludedFromRank
                ? message.copy().append(Component.translatable("trainingdummy.display.unranked"))
                : message;
        lastActiveDummyId = dummyId;

        if (ClientConfig.DISPLAY_LOCATION.get() == ClientConfig.DisplayLocation.CHAT) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                mc.gui.getChat().addMessage(state.lastMessage);
            }
        }
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        long now = currentTick();
        STATES.values().removeIf(state -> now - state.lastHitTick > STATE_EXPIRY_SECONDS * 20.0D);
    }

    public static Optional<Component> currentHudMessage() {
        if (ClientConfig.DISPLAY_LOCATION.get() != ClientConfig.DisplayLocation.SCREEN || lastActiveDummyId == -1) {
            return Optional.empty();
        }
        PerDummyState state = STATES.get(lastActiveDummyId);
        if (state == null) {
            return Optional.empty();
        }
        long now = currentTick();
        double displayDurationTicks = ClientConfig.DISPLAY_DURATION_SECONDS.get() * 20.0D;
        if (now - state.lastHitTick > displayDurationTicks) {
            return Optional.empty();
        }
        return Optional.ofNullable(state.lastMessage);
    }

    private static double currentMetricValue(PerDummyState state, long now) {
        return switch (state.metric) {
            case DPS -> {
                double elapsedSeconds = Math.max((now - state.streakStartTick) / 20.0D, MIN_DPS_WINDOW_SECONDS);
                yield state.streakTotal / elapsedSeconds;
            }
            case PER_HIT -> state.lastHitAmount;
            case TOTAL -> state.streakTotal;
        };
    }


    private static Component formatPerHitMessage(PerDummyState state) {
        if (state.lastBreakdown.size() == 1) {
            Map.Entry<DamageCategory, Double> only = state.lastBreakdown.entrySet().iterator().next();
            if (only.getKey() == DamageCategory.PHYSICAL) {
                return formatMessage(state.lastHitAmount, DummyDisplayMetric.PER_HIT);
            }
            return Component.translatable("trainingdummy.display.perhit.typed",
                    Component.translatable(categoryNameKey(only.getKey())).getString(),
                    DamageFormat.format(state.lastHitAmount));
        }
        StringBuilder breakdown = new StringBuilder();
        for (DamageCategory category : DamageCategory.values()) {
            Double amount = state.lastBreakdown.get(category);
            if (amount == null) {
                continue;
            }
            if (!breakdown.isEmpty()) {
                breakdown.append(" + ");
            }
            breakdown.append(Component.translatable(categoryNameKey(category)).getString())
                    .append(' ')
                    .append(DamageFormat.format(amount));
        }
        return Component.translatable("trainingdummy.display.perhit.breakdown",
                breakdown.toString(), DamageFormat.format(state.lastHitAmount));
    }

    private static String categoryNameKey(DamageCategory category) {
        return "trainingdummy.damagecategory." + category.name().toLowerCase(Locale.ROOT);
    }

    private static Component formatMessage(double value, DummyDisplayMetric metric) {
        String formatted = DamageFormat.format(value);
        String key = switch (metric) {
            case DPS -> "trainingdummy.display.dps";
            case PER_HIT -> "trainingdummy.display.perhit";
            case TOTAL -> "trainingdummy.display.total";
        };
        return Component.translatable(key, formatted);
    }

    private static long currentTick() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null ? mc.level.getGameTime() : 0L;
    }

    private static final class PerDummyState {
        double streakTotal = 0.0D;
        long streakStartTick = Long.MIN_VALUE;
        long lastHitTick = Long.MIN_VALUE;
        double lastHitAmount = 0.0D;
        Map<DamageCategory, Double> lastBreakdown = Map.of();
        DummyDisplayMetric metric = DummyDisplayMetric.TOTAL;
        Component lastMessage;
    }

    private ClientDamageTracker() {
    }
}
