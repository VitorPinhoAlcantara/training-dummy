package com.trainingdummy.network;

import com.trainingdummy.TrainingDummyMod;
import com.trainingdummy.entity.JackConfig;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record DummySettingsPayload(int dummyEntityId, String name, boolean nameVisible, byte[] skinFile)
        implements CustomPacketPayload {

    public static final int MAX_NAME_LENGTH = 50;

    public static final Type<DummySettingsPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(TrainingDummyMod.MODID, "dummy_settings"));

    public static final StreamCodec<ByteBuf, DummySettingsPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DummySettingsPayload::dummyEntityId,
            ByteBufCodecs.stringUtf8(MAX_NAME_LENGTH), DummySettingsPayload::name,
            ByteBufCodecs.BOOL, DummySettingsPayload::nameVisible,
            ByteBufCodecs.byteArray(JackConfig.MAX_SKIN_BYTES), DummySettingsPayload::skinFile,
            DummySettingsPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
