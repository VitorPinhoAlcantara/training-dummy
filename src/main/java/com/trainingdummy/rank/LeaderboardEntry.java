package com.trainingdummy.rank;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.UUID;

public record LeaderboardEntry(String playerName, UUID playerUuid, double damage) {

    public static final UUID NIL_UUID = new UUID(0L, 0L);

    public static final Codec<LeaderboardEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("player_name").forGetter(LeaderboardEntry::playerName),
            UUIDUtil.STRING_CODEC.optionalFieldOf("player_uuid", NIL_UUID).forGetter(LeaderboardEntry::playerUuid),
            Codec.DOUBLE.fieldOf("damage").forGetter(LeaderboardEntry::damage)
    ).apply(instance, LeaderboardEntry::new));

    public static final StreamCodec<ByteBuf, LeaderboardEntry> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, LeaderboardEntry::playerName,
            UUIDUtil.STREAM_CODEC, LeaderboardEntry::playerUuid,
            ByteBufCodecs.DOUBLE, LeaderboardEntry::damage,
            LeaderboardEntry::new
    );

    public boolean hasKnownUuid() {
        return !NIL_UUID.equals(this.playerUuid);
    }
}
