package com.trainingdummy.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.trainingdummy.TrainingDummyMod;
import com.trainingdummy.entity.JackDummyEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;


public class JackDummyEntityRenderer extends HumanoidMobRenderer<JackDummyEntity, PlayerModel<JackDummyEntity>> {

    private static final ResourceLocation SKIN =
            ResourceLocation.fromNamespaceAndPath(TrainingDummyMod.MODID, "textures/entity/immortal_skin.png");

    private final PlayerModel<JackDummyEntity> wideModel;
    private final PlayerModel<JackDummyEntity> slimModel;

    public JackDummyEntityRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
        this.wideModel = this.getModel();
        this.slimModel = new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER_SLIM), true);
        this.addLayer(new HumanoidArmorLayer<>(this,
                new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)),
                context.getModelManager()));
        this.addLayer(new JackPumpkinHatLayer(this, context.getItemInHandRenderer()));
    }

    @Override
    public void render(JackDummyEntity entity, float entityYaw, float partialTicks, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        this.model = this.isSlim(entity) ? this.slimModel : this.wideModel;
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    private boolean isSlim(JackDummyEntity entity) {
        if (entity.getSkinFile().length > 0) {
            return JackSkinTextures.get(entity.getSkinFile()).map(JackSkinTextures.Skin::slim).orElse(false);
        }
        return !entity.getSkinNick().isEmpty() && DummySkinCache.getSkin(entity.getSkinNick())
                .map(skin -> skin.model() == PlayerSkin.Model.SLIM).orElse(false);
    }

    @Override
    protected void scale(JackDummyEntity entity, PoseStack poseStack, float partialTicks) {
        poseStack.scale(0.9375F, 0.9375F, 0.9375F);
    }

    @Override
    public ResourceLocation getTextureLocation(JackDummyEntity entity) {
        if (entity.getSkinFile().length > 0) {
            return JackSkinTextures.get(entity.getSkinFile()).map(JackSkinTextures.Skin::texture).orElse(SKIN);
        }
        if (!entity.getSkinNick().isEmpty()) {
            return DummySkinCache.getSkin(entity.getSkinNick()).map(PlayerSkin::texture).orElse(SKIN);
        }
        return SKIN;
    }
}
