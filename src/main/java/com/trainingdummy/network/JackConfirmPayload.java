package com.trainingdummy.network;

import com.trainingdummy.TrainingDummyMod;
import com.trainingdummy.entity.JackConfig;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record JackConfirmPayload(int dummyEntityId, JackConfig config) implements CustomPacketPayload {

    public static final Type<JackConfirmPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(TrainingDummyMod.MODID, "jack_confirm"));

    public static final StreamCodec<FriendlyByteBuf, JackConfirmPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, JackConfirmPayload::dummyEntityId,
            JackConfig.STREAM_CODEC, JackConfirmPayload::config,
            JackConfirmPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
