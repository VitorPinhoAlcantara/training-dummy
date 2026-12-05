package com.trainingdummy;

import com.trainingdummy.client.DummyEntityRenderer;
import com.trainingdummy.client.DummyHudOverlay;
import com.trainingdummy.client.DummyScreen;
import com.trainingdummy.client.JackDummyEntityRenderer;
import com.trainingdummy.client.book.GuideBookScreen;
import com.trainingdummy.guide.GuideIntegration;
import com.trainingdummy.registry.ModEntities;
import com.trainingdummy.registry.ModItems;
import com.trainingdummy.registry.ModMenus;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

@Mod(value = TrainingDummyMod.MODID, dist = Dist.CLIENT)
@EventBusSubscriber(modid = TrainingDummyMod.MODID, value = Dist.CLIENT)
public class TrainingDummyClient {

    public TrainingDummyClient(IEventBus modEventBus, ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        modEventBus.addListener(TrainingDummyClient::clientSetup);
        NeoForge.EVENT_BUS.addListener(TrainingDummyClient::onRightClickItem);
    }

    private static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (event.getLevel().isClientSide() && event.getItemStack().is(ModItems.GUIDE_BOOK.get())) {
            Minecraft.getInstance().setScreen(new GuideBookScreen());
        }
    }

    private static void clientSetup(FMLClientSetupEvent event) {
        if (GuideIntegration.isLoaded()) {
            event.enqueueWork(GuideIntegration::register);
        }
    }

    @SubscribeEvent
    static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.DUMMY.get(), DummyEntityRenderer::new);
        event.registerEntityRenderer(ModEntities.SCOREBOARD_DUMMY.get(), DummyEntityRenderer::new);
        event.registerEntityRenderer(ModEntities.JACK.get(), JackDummyEntityRenderer::new);
    }

    @SubscribeEvent
    static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.HOTBAR, DummyHudOverlay.ID, DummyHudOverlay::render);
    }

    @SubscribeEvent
    static void onRegisterMenuScreens(net.neoforged.neoforge.client.event.RegisterMenuScreensEvent event) {
        event.register(ModMenus.DUMMY_MENU.get(), DummyScreen::new);
    }
}
