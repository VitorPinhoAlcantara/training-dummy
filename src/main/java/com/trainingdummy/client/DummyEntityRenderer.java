package com.trainingdummy.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.trainingdummy.TrainingDummyMod;
import com.trainingdummy.entity.DummyEntity;
import com.trainingdummy.entity.NpcDummyEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;


public class DummyEntityRenderer extends LivingEntityRenderer<LivingEntity, PlayerModel<LivingEntity>> {

    private static final ResourceLocation DEFAULT_SKIN =
            ResourceLocation.fromNamespaceAndPath(TrainingDummyMod.MODID, "textures/entity/dummy_skin.png");


    private static final String IMMORTAL_NICK = "Immortal";
    private static final ResourceLocation IMMORTAL_SKIN =
            ResourceLocation.fromNamespaceAndPath(TrainingDummyMod.MODID, "textures/entity/immortal_skin.png");


    private static final String HEROBRINE_NICK = "Herobrine";
    private static final ResourceLocation HEROBRINE_SKIN =
            ResourceLocation.fromNamespaceAndPath(TrainingDummyMod.MODID, "textures/entity/herobrine_skin.png");

    private final PlayerModel<LivingEntity> wideModel;
    private final PlayerModel<LivingEntity> slimModel;

    public DummyEntityRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
        this.wideModel = this.getModel();
        this.slimModel = new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER_SLIM), true);
        this.addLayer(new HumanoidArmorLayer<>(this,
                new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)),
                context.getModelManager()));
    }

    @Override
    public void render(LivingEntity entity, float entityYaw, float partialTicks, PoseStack poseStack,
                        MultiBufferSource buffer, int packedLight) {
        Optional<JackSkinTextures.Skin> file = fileSkin(entity);
        String name = entity.getCustomName() != null ? entity.getCustomName().getString() : "";
        this.model = file.isPresent() ? (file.get().slim() ? this.slimModel : this.wideModel)
                : IMMORTAL_NICK.equalsIgnoreCase(name) || HEROBRINE_NICK.equalsIgnoreCase(name)
                ? this.wideModel
                : DummySkinCache.getSkin(name)
                        .map(skin -> skin.model() == PlayerSkin.Model.SLIM ? this.slimModel : this.wideModel)
                        .orElse(this.wideModel);
        this.model.crouching = entity.isCrouching();
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    private static Optional<JackSkinTextures.Skin> fileSkin(LivingEntity entity) {
        byte[] skinFile = entity instanceof DummyEntity dummy ? dummy.getSkinFile()
                : entity instanceof NpcDummyEntity npc ? npc.getSkinFile() : new byte[0];
        return skinFile.length > 0 ? JackSkinTextures.get(skinFile) : Optional.empty();
    }

    @Override
    protected boolean shouldShowName(LivingEntity entity) {
        return entity.isCustomNameVisible() && super.shouldShowName(entity);
    }

    @Override
    protected void scale(LivingEntity entity, PoseStack poseStack, float partialTicks) {
        poseStack.scale(0.9375F, 0.9375F, 0.9375F);
    }

    @Override
    public ResourceLocation getTextureLocation(LivingEntity entity) {
        Optional<JackSkinTextures.Skin> file = fileSkin(entity);
        if (file.isPresent()) {
            return file.get().texture();
        }
        String name = entity.getCustomName() != null ? entity.getCustomName().getString() : "";
        if (IMMORTAL_NICK.equalsIgnoreCase(name)) {
            return IMMORTAL_SKIN;
        }
        if (HEROBRINE_NICK.equalsIgnoreCase(name)) {
            return HEROBRINE_SKIN;
        }
        return DummySkinCache.getSkin(name)
                .map(PlayerSkin::texture)
                .orElse(DEFAULT_SKIN);
    }
}
