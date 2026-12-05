package com.trainingdummy.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.trainingdummy.TrainingDummyMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.io.IOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

final class JackSkinTextures {

    record Skin(Identifier texture, boolean slim) {
    }

    private static final Map<Integer, Optional<Skin>> CACHE = new HashMap<>();

    static Optional<Skin> get(byte[] png) {
        return CACHE.computeIfAbsent(Arrays.hashCode(png), hash -> load(hash, png));
    }

    private static Optional<Skin> load(int hash, byte[] png) {
        try {
            NativeImage image = NativeImage.read(png);
            boolean slim = (image.getPixel(55, 20) >>> 24) == 0;
            Identifier id = Identifier.fromNamespaceAndPath(TrainingDummyMod.MODID,
                    "jack_skin/" + Integer.toHexString(hash));
            Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(id::toString, image));
            return Optional.of(new Skin(id, slim));
        } catch (IOException | RuntimeException e) {
            TrainingDummyMod.LOGGER.warn("Invalid Jack skin file", e);
            return Optional.empty();
        }
    }

    private JackSkinTextures() {
    }
}
