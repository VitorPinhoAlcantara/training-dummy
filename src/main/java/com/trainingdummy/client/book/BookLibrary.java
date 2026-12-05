package com.trainingdummy.client.book;

import com.trainingdummy.TrainingDummyMod;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.ItemStack;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;

public final class BookLibrary {

    private static final String FALLBACK_LANGUAGE = "en_us";

    public static Map<String, BookMarkdown.Document> load(ResourceManager manager, String language) {
        Map<String, BookMarkdown.Document> documents = new HashMap<>();
        read(manager, FALLBACK_LANGUAGE, documents);
        if (!FALLBACK_LANGUAGE.equals(language)) {
            read(manager, language, documents);
        }
        return documents;
    }

    private static void read(ResourceManager manager, String language, Map<String, BookMarkdown.Document> documents) {
        String root = "book/" + language;
        manager.listResources(root, location -> location.getNamespace().equals(TrainingDummyMod.MODID)
                && location.getPath().endsWith(".md")).forEach((location, resource) -> {
            String path = location.getPath();
            String id = path.substring(root.length() + 1, path.length() - 3);
            try (BufferedReader reader = resource.openAsReader()) {
                documents.put(id, BookMarkdown.parse(id, reader.lines().collect(Collectors.joining("\n"))));
            } catch (IOException e) {
                TrainingDummyMod.LOGGER.warn("Could not read guide book page {}", location, e);
            }
        });
    }

    public static ItemStack item(String id) {
        ResourceLocation location = ResourceLocation.tryParse(id);
        if (location == null) {
            return ItemStack.EMPTY;
        }
        return BuiltInRegistries.ITEM.getOptional(location).map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    private BookLibrary() {
    }
}
