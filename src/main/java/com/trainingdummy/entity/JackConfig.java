package com.trainingdummy.entity;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

public record JackConfig(
        String name,
        double maxHealth,
        double defense,
        double damage,
        double regenPerSecond,
        int weapon,
        boolean bossBar,
        FilterMode filterMode,
        List<String> filterNames,
        String skinNick,
        byte[] skinFile
) {

    public static final int KEEP_WEAPON = -1;
    public static final List<Item> WEAPONS = List.of(
            Items.AIR, Items.IRON_SWORD, Items.GOLDEN_SWORD, Items.DIAMOND_SWORD, Items.NETHERITE_SWORD,
            Items.IRON_AXE, Items.DIAMOND_AXE, Items.NETHERITE_AXE, Items.TRIDENT, Items.MACE);

    public static final int MAX_NAME_LENGTH = 48;
    public static final int MAX_FILTER_NAMES = 32;
    public static final int MAX_SKIN_BYTES = 24 * 1024;
    public static final double MAX_DEFENSE = 30.0D;
    public static final double MAX_VALUE = 1.0E9D;
    private static final Pattern NICK = Pattern.compile("[A-Za-z0-9_]{3,16}");
    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};

    public static final StreamCodec<FriendlyByteBuf, JackConfig> STREAM_CODEC =
            StreamCodec.ofMember(JackConfig::write, JackConfig::read);

    public enum FilterMode {
        ALL, ONLY_LISTED, EXCEPT_LISTED;

        public boolean allows(String playerName, Set<String> names) {
            boolean listed = names.contains(playerName.toLowerCase(Locale.ROOT));
            return switch (this) {
                case ALL -> true;
                case ONLY_LISTED -> listed;
                case EXCEPT_LISTED -> !listed;
            };
        }

        public static FilterMode byName(String name) {
            for (FilterMode mode : values()) {
                if (mode.name().equals(name)) {
                    return mode;
                }
            }
            return ALL;
        }
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeUtf(this.name, MAX_NAME_LENGTH);
        buf.writeDouble(this.maxHealth);
        buf.writeDouble(this.defense);
        buf.writeDouble(this.damage);
        buf.writeDouble(this.regenPerSecond);
        buf.writeVarInt(this.weapon);
        buf.writeBoolean(this.bossBar);
        buf.writeEnum(this.filterMode);
        buf.writeVarInt(this.filterNames.size());
        for (String filterName : this.filterNames) {
            buf.writeUtf(filterName, 16);
        }
        buf.writeUtf(this.skinNick, 16);
        buf.writeByteArray(this.skinFile);
    }

    private static JackConfig read(FriendlyByteBuf buf) {
        String name = buf.readUtf(MAX_NAME_LENGTH);
        double maxHealth = buf.readDouble();
        double defense = buf.readDouble();
        double damage = buf.readDouble();
        double regen = buf.readDouble();
        int weapon = buf.readVarInt();
        boolean bossBar = buf.readBoolean();
        FilterMode filterMode = buf.readEnum(FilterMode.class);
        int count = Math.min(buf.readVarInt(), MAX_FILTER_NAMES);
        List<String> filterNames = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            filterNames.add(buf.readUtf(16));
        }
        String skinNick = buf.readUtf(16);
        byte[] skinFile = buf.readByteArray(MAX_SKIN_BYTES);
        return new JackConfig(name, maxHealth, defense, damage, regen, weapon, bossBar, filterMode, filterNames,
                skinNick, skinFile);
    }

    public JackConfig sanitized() {
        List<String> names = this.filterNames.stream()
                .filter(JackConfig::isValidNick)
                .map(n -> n.toLowerCase(Locale.ROOT))
                .distinct()
                .limit(MAX_FILTER_NAMES)
                .toList();
        return new JackConfig(
                this.name.strip(),
                clamp(this.maxHealth, 1.0D, MAX_VALUE, 100.0D),
                clamp(this.defense, 0.0D, MAX_DEFENSE, 0.0D),
                clamp(this.damage, 0.0D, MAX_VALUE, 0.0D),
                clamp(this.regenPerSecond, 0.0D, MAX_VALUE, 0.0D),
                this.weapon >= KEEP_WEAPON && this.weapon < WEAPONS.size() ? this.weapon : KEEP_WEAPON,
                this.bossBar,
                this.filterMode,
                names,
                isValidNick(this.skinNick) ? this.skinNick : "",
                isValidSkinPng(this.skinFile) ? this.skinFile : new byte[0]);
    }

    private static double clamp(double value, double min, double max, double fallback) {
        return Double.isFinite(value) ? Math.max(min, Math.min(max, value)) : fallback;
    }

    public static boolean isValidNick(String nick) {
        return nick != null && NICK.matcher(nick).matches();
    }

    public static boolean isValidSkinPng(byte[] png) {
        if (png == null || png.length < 24 || png.length > MAX_SKIN_BYTES) {
            return false;
        }
        for (int i = 0; i < PNG_SIGNATURE.length; i++) {
            if (png[i] != PNG_SIGNATURE[i]) {
                return false;
            }
        }
        boolean ihdr = png[12] == 'I' && png[13] == 'H' && png[14] == 'D' && png[15] == 'R';
        return ihdr && readInt(png, 16) == 64 && readInt(png, 20) == 64;
    }

    public static byte[] decodeSkin(String encoded) {
        try {
            byte[] bytes = Base64.getDecoder().decode(encoded);
            return isValidSkinPng(bytes) ? bytes : new byte[0];
        } catch (IllegalArgumentException e) {
            return new byte[0];
        }
    }

    private static int readInt(byte[] bytes, int offset) {
        return ((bytes[offset] & 0xFF) << 24) | ((bytes[offset + 1] & 0xFF) << 16)
                | ((bytes[offset + 2] & 0xFF) << 8) | (bytes[offset + 3] & 0xFF);
    }
}
