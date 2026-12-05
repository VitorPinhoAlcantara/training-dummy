package com.trainingdummy.network;

import com.trainingdummy.TrainingDummyMod;
import com.trainingdummy.entity.DamageCategory;
import com.trainingdummy.entity.DummyDisplayMetric;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

public record DummyDamagePayload(int dummyEntityId, double amount, Map<DamageCategory, Double> breakdown,
                                 DummyDisplayMetric metric, boolean excludedFromRank) implements CustomPacketPayload {

    public static final Type<DummyDamagePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(TrainingDummyMod.MODID, "dummy_damage"));

    public static final StreamCodec<ByteBuf, DummyDamagePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DummyDamagePayload::dummyEntityId,
            ByteBufCodecs.DOUBLE, DummyDamagePayload::amount,
            ByteBufCodecs.<ByteBuf, DamageCategory, Double, Map<DamageCategory, Double>>map(HashMap::new,
                    DamageCategory.STREAM_CODEC, ByteBufCodecs.DOUBLE), DummyDamagePayload::breakdown,
            DummyDisplayMetric.STREAM_CODEC, DummyDamagePayload::metric,
            ByteBufCodecs.BOOL, DummyDamagePayload::excludedFromRank,
            DummyDamagePayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
