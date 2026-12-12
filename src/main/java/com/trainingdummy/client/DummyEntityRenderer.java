package com.trainingdummy.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.trainingdummy.TrainingDummyMod;
import com.trainingdummy.entity.DummyEntity;
import com.trainingdummy.entity.NpcDummyEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.PlayerSkinRenderCache;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.component.ResolvableProfile;

import java.util.Optional;

public class DummyEntityRenderer extends LivingEntityRenderer<LivingEntity, DummyRenderState, HumanoidModel<DummyRenderState>> {

    public static final Identifier DEFAULT_SKIN = Identifier.fromNamespaceAndPath(TrainingDummyMod.MODID, "textures/entity/dummy_skin.png");


    private static final String IMMORTAL_NICK = "Immortal";
    private static final Identifier IMMORTAL_SKIN =
            Identifier.fromNamespaceAndPath(TrainingDummyMod.MODID, "textures/entity/immortal_skin.png");

    private static final String HEROBRINE_NICK = "Herobrine";
    private static final Identifier HEROBRINE_SKIN =
            Identifier.fromNamespaceAndPath(TrainingDummyMod.MODID, "textures/entity/herobrine_skin.png");

    private final HumanoidModel<DummyRenderState> wideModel;
    private final HumanoidModel<DummyRenderState> slimModel;
    private final PlayerSkinRenderCache skinRenderCache;

    public DummyEntityRenderer(EntityRendererProvider.Context context) {
        super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)), 0.5F);
        this.wideModel = this.getModel();
        this.slimModel = new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_SLIM));
        this.skinRenderCache = context.getPlayerSkinRenderCache();
        this.addLayer(new HumanoidArmorLayer<>(this,
                ArmorModelSet.bake(ModelLayers.PLAYER_ARMOR, context.getModelSet(), HumanoidModel<DummyRenderState>::new),
                context.getEquipmentRenderer()));
    }

    @Override
    public DummyRenderState createRenderState() {
        return new DummyRenderState();
    }

    @Override
    public void extractRenderState(LivingEntity entity, DummyRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        HumanoidMobRenderer.extractHumanoidRenderState(entity, state, partialTicks, this.itemModelResolver);

        byte[] skinFile = entity instanceof DummyEntity dummy ? dummy.getSkinFile()
                : entity instanceof NpcDummyEntity npc ? npc.getSkinFile() : new byte[0];
        if (skinFile.length > 0) {
            Optional<JackSkinTextures.Skin> file = JackSkinTextures.get(skinFile);
            if (file.isPresent()) {
                state.skinTexture = file.get().texture();
                state.skinModel = file.get().slim() ? PlayerModelType.SLIM : PlayerModelType.WIDE;
                return;
            }
        }
        String name = entity.getCustomName() != null ? entity.getCustomName().getString() : "";
        if (IMMORTAL_NICK.equalsIgnoreCase(name)) {
            state.skinTexture = IMMORTAL_SKIN;
            state.skinModel = PlayerModelType.WIDE;
            return;
        }
        if (HEROBRINE_NICK.equalsIgnoreCase(name)) {
            state.skinTexture = HEROBRINE_SKIN;
            state.skinModel = PlayerModelType.WIDE;
            return;
        }
        if (!name.isBlank()) {
            Optional<PlayerSkin> skin = DummySkinReload.get(name).or(() -> this.skinRenderCache
                    .lookup(ResolvableProfile.createUnresolved(name)).getNow(Optional.empty())
                    .map(PlayerSkinRenderCache.RenderInfo::playerSkin));
            if (skin.isPresent() && !skin.get().body().texturePath().getPath().startsWith("textures/entity/player/")) {
                state.skinTexture = skin.get().body().texturePath();
                state.skinModel = skin.get().model();
                return;
            }
        }
        state.skinTexture = DEFAULT_SKIN;
        state.skinModel = PlayerModelType.WIDE;
    }

    @Override
    public void submit(DummyRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera) {
        this.model = state.skinModel == PlayerModelType.SLIM ? this.slimModel : this.wideModel;
        super.submit(state, poseStack, submitNodeCollector, camera);
    }

    @Override
    protected boolean shouldShowName(LivingEntity entity, double distanceToCameraSq) {
        return entity.isCustomNameVisible() && super.shouldShowName(entity, distanceToCameraSq);
    }

    @Override
    protected void scale(DummyRenderState state, PoseStack poseStack) {
        poseStack.scale(0.9375F, 0.9375F, 0.9375F);
    }

    @Override
    public Identifier getTextureLocation(DummyRenderState state) {
        return state.skinTexture;
    }
}
