package com.trainingdummy.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.trainingdummy.entity.DummyDisplayMetric;
import com.trainingdummy.entity.JackConfig;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

import java.util.Base64;
import java.util.List;


public record DummyStoredData(
        double maxHealthOverride,
        List<ItemStack> equipment,
        List<DummyCurioEntry> curios,
        DummyDisplayMetric displayMetric,
        boolean displayMetricCustomized,
        boolean nameHidden,
        byte[] skinFile
) {

    private static final Codec<byte[]> SKIN_CODEC = Codec.STRING.xmap(JackConfig::decodeSkin,
            bytes -> Base64.getEncoder().encodeToString(bytes));
    private static final StreamCodec<io.netty.buffer.ByteBuf, byte[]> SKIN_STREAM_CODEC =
            ByteBufCodecs.byteArray(JackConfig.MAX_SKIN_BYTES);

    public static final Codec<DummyStoredData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.DOUBLE.fieldOf("max_health_override").forGetter(DummyStoredData::maxHealthOverride),
            ItemStack.OPTIONAL_CODEC.listOf().fieldOf("equipment").forGetter(DummyStoredData::equipment),
            DummyCurioEntry.CODEC.listOf().fieldOf("curios").forGetter(DummyStoredData::curios),
            DummyDisplayMetric.CODEC.fieldOf("display_metric").forGetter(DummyStoredData::displayMetric),
            Codec.BOOL.fieldOf("display_metric_customized").forGetter(DummyStoredData::displayMetricCustomized),
            Codec.BOOL.optionalFieldOf("name_hidden", false).forGetter(DummyStoredData::nameHidden),
            SKIN_CODEC.optionalFieldOf("skin_file", new byte[0]).forGetter(DummyStoredData::skinFile)
    ).apply(instance, DummyStoredData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, DummyStoredData> STREAM_CODEC = StreamCodec.of(
            (buf, data) -> {
                ByteBufCodecs.DOUBLE.encode(buf, data.maxHealthOverride());
                ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list()).encode(buf, data.equipment());
                DummyCurioEntry.STREAM_CODEC.apply(ByteBufCodecs.list()).encode(buf, data.curios());
                DummyDisplayMetric.STREAM_CODEC.encode(buf, data.displayMetric());
                buf.writeBoolean(data.displayMetricCustomized());
                buf.writeBoolean(data.nameHidden());
                SKIN_STREAM_CODEC.encode(buf, data.skinFile());
            },
            buf -> new DummyStoredData(
                    ByteBufCodecs.DOUBLE.decode(buf),
                    ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list()).decode(buf),
                    DummyCurioEntry.STREAM_CODEC.apply(ByteBufCodecs.list()).decode(buf),
                    DummyDisplayMetric.STREAM_CODEC.decode(buf),
                    buf.readBoolean(),
                    buf.readBoolean(),
                    SKIN_STREAM_CODEC.decode(buf))
    );

    public DummyStoredData(double maxHealthOverride, List<ItemStack> equipment, List<DummyCurioEntry> curios,
                           DummyDisplayMetric displayMetric, boolean displayMetricCustomized) {
        this(maxHealthOverride, equipment, curios, displayMetric, displayMetricCustomized, false, new byte[0]);
    }

    public boolean isEmpty() {
        return this.maxHealthOverride <= 0.0D && !this.nameHidden && this.skinFile.length == 0
                && this.equipment.stream().allMatch(ItemStack::isEmpty) && this.curios.isEmpty();
    }
}
