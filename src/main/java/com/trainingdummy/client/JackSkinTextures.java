package com.trainingdummy.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.trainingdummy.TrainingDummyMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import java.io.IOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

final class JackSkinTextures {

    record Skin(ResourceLocation texture, boolean slim) {
    }

    private static final Map<Integer, Optional<Skin>> CACHE = new HashMap<>();

    static Optional<Skin> get(byte[] png) {
        return CACHE.computeIfAbsent(Arrays.hashCode(png), hash -> load(hash, png));
    }

    private static Optional<Skin> load(int hash, byte[] png) {
        try {
            NativeImage image = NativeImage.read(png);
            boolean slim = (image.getPixelRGBA(55, 20) >>> 24) == 0;
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(TrainingDummyMod.MODID,
                    "jack_skin/" + Integer.toHexString(hash));
            Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(image));
            return Optional.of(new Skin(id, slim));
        } catch (IOException | RuntimeException e) {
            TrainingDummyMod.LOGGER.warn("Invalid Jack skin file", e);
            return Optional.empty();
        }
    }

    private JackSkinTextures() {
    }
}
