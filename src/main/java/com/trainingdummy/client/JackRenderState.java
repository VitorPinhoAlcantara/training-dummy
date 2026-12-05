package com.trainingdummy.client;

import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;

public class JackRenderState extends HumanoidRenderState {

    public final ItemStackRenderState pumpkinHat = new ItemStackRenderState();
    public Identifier skinTexture = JackDummyEntityRenderer.DEFAULT_SKIN;
    public PlayerModelType skinModel = PlayerModelType.WIDE;
}
