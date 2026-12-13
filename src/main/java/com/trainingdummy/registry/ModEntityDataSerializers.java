package com.trainingdummy.registry;

import com.trainingdummy.TrainingDummyMod;
import com.trainingdummy.entity.JackConfig;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.syncher.EntityDataSerializer;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ModEntityDataSerializers {

    public static final DeferredRegister<EntityDataSerializer<?>> SERIALIZERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ENTITY_DATA_SERIALIZERS, TrainingDummyMod.MODID);

    public static final EntityDataSerializer<byte[]> SKIN_FILE =
            EntityDataSerializer.forValueType(ByteBufCodecs.byteArray(JackConfig.MAX_SKIN_BYTES));

    static {
        SERIALIZERS.register("skin_file", () -> SKIN_FILE);
    }

    private ModEntityDataSerializers() {
    }
}
