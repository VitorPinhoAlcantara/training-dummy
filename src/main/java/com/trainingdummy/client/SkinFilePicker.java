package com.trainingdummy.client;

import com.trainingdummy.entity.JackConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.function.Consumer;

final class SkinFilePicker {

    record Picked(byte[] png, String fileName) {
    }

    static void open(Consumer<Optional<Picked>> onPicked) {
        Thread thread = new Thread(() -> {
            String path;
            try (MemoryStack stack = MemoryStack.stackPush()) {
                PointerBuffer filters = stack.mallocPointer(1);
                filters.put(stack.UTF8("*.png"));
                filters.flip();
                path = TinyFileDialogs.tinyfd_openFileDialog(
                        Component.translatable("trainingdummy.jack.skin.choose").getString(), null, filters, "PNG", false);
            }
            if (path != null) {
                Optional<Picked> picked = read(Path.of(path));
                Minecraft.getInstance().execute(() -> onPicked.accept(picked));
            }
        }, "Training Dummy skin picker");
        thread.setDaemon(true);
        thread.start();
    }

    private static Optional<Picked> read(Path file) {
        try {
            byte[] bytes = Files.size(file) <= JackConfig.MAX_SKIN_BYTES ? Files.readAllBytes(file) : null;
            if (JackConfig.isValidSkinPng(bytes)) {
                return Optional.of(new Picked(bytes, file.getFileName().toString()));
            }
        } catch (IOException ignored) {
        }
        return Optional.empty();
    }

    private SkinFilePicker() {
    }
}
