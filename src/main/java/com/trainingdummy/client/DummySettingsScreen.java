package com.trainingdummy.client;

import com.trainingdummy.entity.DummyEntity;
import com.trainingdummy.network.DummySettingsPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

public class DummySettingsScreen extends Screen {

    private static final int WIDTH = 200;
    private static final int ROW = 24;
    private static final int LABEL_COLOR = 0xFFFFFFFF;

    private final DummyEntity dummy;
    private EditBox nameBox;
    private Button visibilityButton;
    private Button removeSkinButton;

    private String name;
    private boolean nameVisible;
    private byte[] skinFile;
    private Component status = Component.empty();

    public DummySettingsScreen(DummyEntity dummy) {
        super(Component.translatable("trainingdummy.settings.title"));
        this.dummy = dummy;
        this.name = dummy.getCustomName() == null || dummy.getCustomName().equals(DummyEntity.DEFAULT_NAME)
                ? "" : dummy.getCustomName().getString();
        this.nameVisible = dummy.isCustomNameVisible();
        this.skinFile = dummy.getSkinFile();
    }

    @Override
    protected void init() {
        int left = this.width / 2 - WIDTH / 2;
        int top = this.height / 2 - 60;

        this.nameBox = new EditBox(this.font, left, top, WIDTH - 50, 20, Component.translatable("trainingdummy.settings.name"));
        this.nameBox.setMaxLength(DummySettingsPayload.MAX_NAME_LENGTH);
        this.nameBox.setValue(this.name);
        this.nameBox.setHint(DummyEntity.DEFAULT_NAME.copy().withStyle(ChatFormatting.DARK_GRAY));
        this.addRenderableWidget(this.nameBox);
        this.addRenderableWidget(Button.builder(Component.translatable("trainingdummy.gui.maxHealth.set"), b -> {
            this.name = this.nameBox.getValue().strip();
            this.send();
        }).bounds(left + WIDTH - 46, top, 46, 20).build());

        this.visibilityButton = this.addRenderableWidget(Button.builder(this.visibilityLabel(), b -> {
            this.nameVisible = !this.nameVisible;
            b.setMessage(this.visibilityLabel());
            this.send();
        }).bounds(left, top + ROW, WIDTH, 20).build());

        this.addRenderableWidget(Button.builder(Component.translatable("trainingdummy.settings.reloadSkin"), b -> this.reloadSkin())
                .bounds(left, top + ROW * 2, WIDTH, 20).build());

        this.addRenderableWidget(Button.builder(Component.translatable("trainingdummy.settings.chooseSkin"), b -> this.chooseSkin())
                .bounds(left, top + ROW * 3, WIDTH / 2 - 2, 20).build());
        this.removeSkinButton = this.addRenderableWidget(Button.builder(Component.translatable("trainingdummy.settings.removeSkin"), b -> {
            this.skinFile = new byte[0];
            this.status = Component.empty();
            this.send();
        }).bounds(left + WIDTH / 2 + 2, top + ROW * 3, WIDTH / 2 - 2, 20).build());

        this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> this.onClose())
                .bounds(left, top + ROW * 5, WIDTH, 20).build());
        this.updateButtons();
    }

    private Component visibilityLabel() {
        return Component.translatable(this.nameVisible ? "trainingdummy.settings.name.shown" : "trainingdummy.settings.name.hidden");
    }

    private void updateButtons() {
        this.removeSkinButton.active = this.skinFile.length > 0;
    }

    private void send() {
        ClientPacketDistributor.sendToServer(
                new DummySettingsPayload(this.dummy.getId(), this.name, this.nameVisible, this.skinFile));
        this.updateButtons();
    }

    private void reloadSkin() {
        String skinName = this.dummy.getSkinName();
        boolean reloading = !skinName.isBlank() && DummySkinReload.reload(skinName);
        this.status = reloading
                ? Component.translatable("trainingdummy.settings.reloadSkin.done").withStyle(ChatFormatting.GREEN)
                : Component.translatable("trainingdummy.settings.reloadSkin.none").withStyle(ChatFormatting.RED);
    }

    private void chooseSkin() {
        SkinFilePicker.open(picked -> {
            if (picked.isPresent()) {
                this.skinFile = picked.get().png();
                this.status = Component.literal(picked.get().fileName()).withStyle(ChatFormatting.GREEN);
                this.send();
            } else {
                this.status = Component.translatable("trainingdummy.jack.skin.invalid").withStyle(ChatFormatting.RED);
            }
        });
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        int top = this.height / 2 - 60;
        graphics.centeredText(this.font, this.title.getString(), this.width / 2, top - 20, LABEL_COLOR);
        graphics.centeredText(this.font, this.status, this.width / 2, top + ROW * 4 + 6, LABEL_COLOR);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
