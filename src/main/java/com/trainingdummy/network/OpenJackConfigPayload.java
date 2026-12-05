package com.trainingdummy.network;

import com.trainingdummy.TrainingDummyMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record OpenJackConfigPayload(int dummyEntityId, double maxHealth, double damage, String skinNick)
        implements CustomPacketPayload {

    public static final Type<OpenJackConfigPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(TrainingDummyMod.MODID, "open_jack_config"));

    public static final StreamCodec<ByteBuf, OpenJackConfigPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, OpenJackConfigPayload::dummyEntityId,
            ByteBufCodecs.DOUBLE, OpenJackConfigPayload::maxHealth,
            ByteBufCodecs.DOUBLE, OpenJackConfigPayload::damage,
            ByteBufCodecs.stringUtf8(64), OpenJackConfigPayload::skinNick,
            OpenJackConfigPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
