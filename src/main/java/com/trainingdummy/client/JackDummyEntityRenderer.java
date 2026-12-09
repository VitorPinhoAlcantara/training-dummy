package com.trainingdummy.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.trainingdummy.TrainingDummyMod;
import com.trainingdummy.entity.JackDummyEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.PlayerSkinRenderCache;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.component.ResolvableProfile;

import java.util.Optional;

public class JackDummyEntityRenderer extends LivingEntityRenderer<JackDummyEntity, JackRenderState, HumanoidModel<JackRenderState>> {

    public static final Identifier DEFAULT_SKIN =
            Identifier.fromNamespaceAndPath(TrainingDummyMod.MODID, "textures/entity/immortal_skin.png");

    private final HumanoidModel<JackRenderState> wideModel;
    private final HumanoidModel<JackRenderState> slimModel;
    private final PlayerSkinRenderCache skinRenderCache;

    public JackDummyEntityRenderer(EntityRendererProvider.Context context) {
        super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)), 0.5F);
        this.wideModel = this.getModel();
        this.slimModel = new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_SLIM));
        this.skinRenderCache = context.getPlayerSkinRenderCache();
        this.addLayer(new HumanoidArmorLayer<>(this,
                ArmorModelSet.bake(ModelLayers.PLAYER_ARMOR, context.getModelSet(), HumanoidModel<JackRenderState>::new),
                context.getEquipmentRenderer()));
        this.addLayer(new JackPumpkinHatLayer(this));
    }

    @Override
    public JackRenderState createRenderState() {
        return new JackRenderState();
    }

    @Override
    public void extractRenderState(JackDummyEntity entity, JackRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        HumanoidMobRenderer.extractHumanoidRenderState(entity, state, partialTicks, this.itemModelResolver);
        this.itemModelResolver.updateForLiving(state.pumpkinHat, entity.getPumpkinHat(), ItemDisplayContext.HEAD, entity);

        state.skinTexture = DEFAULT_SKIN;
        state.skinModel = PlayerModelType.WIDE;
        if (entity.getSkinFile().length > 0) {
            JackSkinTextures.get(entity.getSkinFile()).ifPresent(skin -> {
                state.skinTexture = skin.texture();
                state.skinModel = skin.slim() ? PlayerModelType.SLIM : PlayerModelType.WIDE;
            });
        } else if (!entity.getSkinNick().isEmpty()) {
            Optional<PlayerSkinRenderCache.RenderInfo> info = this.skinRenderCache
                    .lookup(ResolvableProfile.createUnresolved(entity.getSkinNick())).getNow(Optional.empty());
            if (info.isPresent()) {
                PlayerSkin skin = info.get().playerSkin();
                state.skinTexture = skin.body().texturePath();
                state.skinModel = skin.model();
            }
        }
    }

    @Override
    public void submit(JackRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera) {
        this.model = state.skinModel == PlayerModelType.SLIM ? this.slimModel : this.wideModel;
        super.submit(state, poseStack, submitNodeCollector, camera);
    }

    @Override
    protected void scale(JackRenderState state, PoseStack poseStack) {
        poseStack.scale(0.9375F, 0.9375F, 0.9375F);
    }

    @Override
    public Identifier getTextureLocation(JackRenderState state) {
        return state.skinTexture;
    }
}
