package com.trainingdummy.client;

import com.trainingdummy.entity.JackConfig;
import com.trainingdummy.network.JackConfirmPayload;
import com.trainingdummy.network.OpenJackConfigPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

public class JackConfigScreen extends Screen {

    private enum SkinMode { DEFAULT, NICK, FILE }

    private static final int LABEL_WIDTH = 62;
    private static final int FIELD_WIDTH = 96;
    private static final int ROW = 22;
    private static final int LABEL_COLOR = 0xFFFFFFFF;
    private static final String NUMBER = "[0-9]*\\.?[0-9]*";

    private final OpenJackConfigPayload defaults;
    private final List<Label> labels = new ArrayList<>();

    private EditBox nameBox;
    private EditBox healthBox;
    private EditBox defenseBox;
    private EditBox damageBox;
    private EditBox regenBox;
    private CycleButton<Integer> weaponButton;
    private CycleButton<Boolean> bossBarButton;
    private CycleButton<JackConfig.FilterMode> filterModeButton;
    private EditBox filterBox;
    private CycleButton<SkinMode> skinModeButton;
    private EditBox skinNickBox;
    private Button chooseFileButton;

    private byte[] skinFile = new byte[0];
    private Component status = Component.empty();

    private record Label(Component text, int x, int y, AbstractWidget widget) {
    }

    public JackConfigScreen(OpenJackConfigPayload defaults) {
        super(Component.translatable("trainingdummy.jack.title"));
        this.defaults = defaults;
    }

    @Override
    protected void init() {
        this.labels.clear();
        int left = this.width / 2 - (LABEL_WIDTH + FIELD_WIDTH) - 6;
        int right = this.width / 2 + 6;
        int top = this.height / 2 - 92;

        this.nameBox = this.field(left, top, "name", JackConfig.MAX_NAME_LENGTH, null, "");
        this.nameBox.setHint(Component.translatable("entity.trainingdummy.jack").withStyle(ChatFormatting.DARK_GRAY));
        this.healthBox = this.field(left, top + ROW, "health", 15, NUMBER, format(this.defaults.maxHealth()));
        this.defenseBox = this.field(left, top + ROW * 2, "defense", 2, "[0-9]*", "20");
        this.defenseBox.setTooltip(net.minecraft.client.gui.components.Tooltip.create(
                Component.translatable("trainingdummy.jack.defense.tooltip")));
        this.damageBox = this.field(left, top + ROW * 3, "damage", 15, NUMBER, format(this.defaults.damage()));
        this.regenBox = this.field(left, top + ROW * 4, "regen", 15, NUMBER, "0");

        List<Integer> weapons = IntStream.range(JackConfig.KEEP_WEAPON, JackConfig.WEAPONS.size()).boxed().toList();
        this.weaponButton = this.addRenderableWidget(CycleButton.builder(JackConfigScreen::weaponName, JackConfig.KEEP_WEAPON)
                .withValues(weapons).displayOnlyValue()
                .create(right + LABEL_WIDTH, top, FIELD_WIDTH, 20, Component.translatable("trainingdummy.jack.weapon")));
        this.label(right, top, "weapon", this.weaponButton);

        this.bossBarButton = this.addRenderableWidget(CycleButton.onOffBuilder(false).displayOnlyValue()
                .create(right + LABEL_WIDTH, top + ROW, FIELD_WIDTH, 20, Component.translatable("trainingdummy.jack.bossbar")));
        this.label(right, top + ROW, "bossbar", this.bossBarButton);

        this.filterModeButton = this.addRenderableWidget(CycleButton.builder(
                        (JackConfig.FilterMode mode) -> Component.translatable("trainingdummy.jack.filter." + mode.name().toLowerCase()),
                        JackConfig.FilterMode.ALL)
                .withValues(JackConfig.FilterMode.values()).displayOnlyValue()
                .create(right + LABEL_WIDTH, top + ROW * 2, FIELD_WIDTH, 20, Component.translatable("trainingdummy.jack.filter"),
                        (button, mode) -> this.updateVisibility()));
        this.label(right, top + ROW * 2, "filter", this.filterModeButton);
        this.filterBox = this.field(right, top + ROW * 3, "players", 32 * 17, null, "");
        this.filterBox.setHint(Component.translatable("trainingdummy.jack.players.hint").withStyle(ChatFormatting.DARK_GRAY));

        this.skinModeButton = this.addRenderableWidget(CycleButton.builder(
                        (SkinMode mode) -> Component.translatable("trainingdummy.jack.skin." + mode.name().toLowerCase()),
                        SkinMode.DEFAULT)
                .withValues(SkinMode.values()).displayOnlyValue()
                .create(right + LABEL_WIDTH, top + ROW * 4, FIELD_WIDTH, 20, Component.translatable("trainingdummy.jack.skin"),
                        (button, mode) -> this.updateVisibility()));
        this.label(right, top + ROW * 4, "skin", this.skinModeButton);

        this.skinNickBox = new EditBox(this.font, right + LABEL_WIDTH, top + ROW * 5, FIELD_WIDTH, 20,
                Component.translatable("trainingdummy.jack.skin.nick"));
        this.skinNickBox.setMaxLength(16);
        this.skinNickBox.setFilter(s -> s.matches("[A-Za-z0-9_]*"));
        this.skinNickBox.setValue(JackConfig.isValidNick(this.defaults.skinNick()) ? this.defaults.skinNick() : "");
        this.addRenderableWidget(this.skinNickBox);
        this.chooseFileButton = this.addRenderableWidget(Button.builder(
                Component.translatable("trainingdummy.jack.skin.choose"), b -> this.chooseFile())
                .bounds(right + LABEL_WIDTH, top + ROW * 5, FIELD_WIDTH, 20).build());

        int buttonsY = top + ROW * 7 + 4;
        this.addRenderableWidget(Button.builder(Component.translatable("trainingdummy.jack.confirm"), b -> this.confirm())
                .bounds(this.width / 2 - 104, buttonsY, 100, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> this.onClose())
                .bounds(this.width / 2 + 4, buttonsY, 100, 20).build());

        this.updateVisibility();
    }

    private EditBox field(int x, int y, String key, int maxLength, String pattern, String value) {
        EditBox box = new EditBox(this.font, x + LABEL_WIDTH, y, FIELD_WIDTH, 20,
                Component.translatable("trainingdummy.jack." + key));
        box.setMaxLength(maxLength);
        if (pattern != null) {
            box.setFilter(s -> s.matches(pattern));
        }
        box.setValue(value);
        this.label(x, y, key, box);
        return this.addRenderableWidget(box);
    }

    private void label(int x, int y, String key, AbstractWidget widget) {
        this.labels.add(new Label(Component.translatable("trainingdummy.jack." + key), x, y + 6, widget));
    }

    private void updateVisibility() {
        this.filterBox.visible = this.filterModeButton.getValue() != JackConfig.FilterMode.ALL;
        this.skinNickBox.visible = this.skinModeButton.getValue() == SkinMode.NICK;
        this.chooseFileButton.visible = this.skinModeButton.getValue() == SkinMode.FILE;
    }

    private static Component weaponName(Integer index) {
        if (index == JackConfig.KEEP_WEAPON) {
            return Component.translatable("trainingdummy.jack.weapon.keep");
        }
        ItemStack stack = new ItemStack(JackConfig.WEAPONS.get(index));
        return stack.isEmpty() ? Component.translatable("trainingdummy.jack.weapon.none") : stack.getHoverName();
    }

    private static String format(double value) {
        return value == Math.floor(value) && value < 1.0E15D ? String.valueOf((long) value) : String.valueOf(value);
    }

    private static double parse(EditBox box, double fallback) {
        try {
            return Double.parseDouble(box.getValue().trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private void chooseFile() {
        Thread thread = new Thread(() -> {
            String path;
            try (MemoryStack stack = MemoryStack.stackPush()) {
                PointerBuffer filters = stack.mallocPointer(1);
                filters.put(stack.UTF8("*.png"));
                filters.flip();
                path = TinyFileDialogs.tinyfd_openFileDialog(
                        Component.translatable("trainingdummy.jack.skin.choose").getString(), null, filters, "PNG", false);
            }
            Minecraft.getInstance().execute(() -> this.onFileChosen(path));
        }, "Training Dummy skin picker");
        thread.setDaemon(true);
        thread.start();
    }

    private void onFileChosen(String path) {
        if (path == null) {
            return;
        }
        Path file = Path.of(path);
        try {
            byte[] bytes = Files.size(file) <= JackConfig.MAX_SKIN_BYTES ? Files.readAllBytes(file) : null;
            if (JackConfig.isValidSkinPng(bytes)) {
                this.skinFile = bytes;
                this.status = Component.literal(file.getFileName().toString()).withStyle(ChatFormatting.GREEN);
                return;
            }
        } catch (IOException ignored) {
        }
        this.skinFile = new byte[0];
        this.status = Component.translatable("trainingdummy.jack.skin.invalid").withStyle(ChatFormatting.RED);
    }

    private void confirm() {
        SkinMode skinMode = this.skinModeButton.getValue();
        if (skinMode == SkinMode.FILE && this.skinFile.length == 0) {
            this.status = Component.translatable("trainingdummy.jack.skin.missing").withStyle(ChatFormatting.RED);
            return;
        }
        List<String> filterNames = this.filterModeButton.getValue() == JackConfig.FilterMode.ALL ? List.of()
                : Arrays.stream(this.filterBox.getValue().split("[,;\\s]+")).filter(s -> !s.isEmpty()).toList();
        JackConfig config = new JackConfig(
                this.nameBox.getValue(),
                parse(this.healthBox, this.defaults.maxHealth()),
                parse(this.defenseBox, 20.0D),
                parse(this.damageBox, this.defaults.damage()),
                parse(this.regenBox, 0.0D),
                this.weaponButton.getValue(),
                this.bossBarButton.getValue(),
                this.filterModeButton.getValue(),
                filterNames,
                skinMode == SkinMode.NICK ? this.skinNickBox.getValue() : "",
                skinMode == SkinMode.FILE ? this.skinFile : new byte[0]);
        ClientPacketDistributor.sendToServer(new JackConfirmPayload(this.defaults.dummyEntityId(), config));
        this.onClose();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        graphics.centeredText(this.font, this.title.getString(), this.width / 2, this.height / 2 - 110, LABEL_COLOR);
        for (Label label : this.labels) {
            if (label.widget().visible) {
                graphics.text(this.font, label.text(), label.x(), label.y(), LABEL_COLOR);
            }
        }
        int statusY = this.height / 2 - 92 + ROW * 6 + 6;
        graphics.text(this.font, this.status, this.width / 2 + 6, statusY, LABEL_COLOR);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
