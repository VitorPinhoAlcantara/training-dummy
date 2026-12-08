package com.trainingdummy.jei;

import com.trainingdummy.TrainingDummyMod;
import com.trainingdummy.registry.ModItems;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IIngredientAliasRegistration;
import net.minecraft.resources.ResourceLocation;

@JeiPlugin
public final class TrainingDummyJeiPlugin implements IModPlugin {
    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(TrainingDummyMod.MODID, "jei_plugin");
    }

    @Override
    public void registerIngredientAliases(IIngredientAliasRegistration registration) {
        registration.addAlias(ModItems.DUMMY_SPAWNER.get(), "Training Dummy");
        registration.addAlias(ModItems.SCOREBOARD_DUMMY_SPAWNER.get(), "Scoreboard Dummy");
        registration.addAlias(ModItems.LURE_BAIT.get(), "Lure Bait");
        registration.addAlias(ModItems.GUIDE_BOOK.get(), "Training Dummy Guidebook");
    }
}
