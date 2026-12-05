package com.trainingdummy.entity;

import com.trainingdummy.item.DummyStoredData;
import com.trainingdummy.registry.ModDataComponents;
import com.trainingdummy.registry.ModItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.entity.IEntityWithComplexSpawn;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class JackDummyEntity extends PathfinderMob implements IEntityWithComplexSpawn {

    private static final DummyStoredData NO_DATA =
            new DummyStoredData(-1.0D, java.util.List.of(), java.util.List.of(), DummyDisplayMetric.TOTAL, false);

    public static final Component DISPLAY_NAME = Component.translatable("entity.trainingdummy.jack");

    private static final double LEGACY_DEFENSE = 20.0D;

    // Cosmetic-only pumpkin head; kept separate from EquipmentSlot.HEAD so a real
    // helmet the player already equipped keeps contributing its armor stats.
    private static final EntityDataAccessor<ItemStack> DATA_PUMPKIN_HAT =
            SynchedEntityData.defineId(JackDummyEntity.class, EntityDataSerializers.ITEM_STACK);

    private final ServerBossEvent bossEvent =
            new ServerBossEvent(DISPLAY_NAME, BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS);

    private Component originalName;
    private DummyStoredData originalData = NO_DATA;
    private boolean deathLootSpawned = false;

    private UUID owner;
    private double defense = LEGACY_DEFENSE;
    private double regenPerSecond = 0.0D;
    private boolean bossBarEnabled = true;
    private JackConfig.FilterMode filterMode = JackConfig.FilterMode.ALL;
    private Set<String> filterNames = Set.of();
    private String skinNick = "";
    private byte[] skinFile = new byte[0];

    public JackDummyEntity(EntityType<? extends JackDummyEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_PUMPKIN_HAT, ItemStack.EMPTY);
    }

    public ItemStack getPumpkinHat() {
        return this.entityData.get(DATA_PUMPKIN_HAT);
    }

    public void setPumpkinHat(ItemStack stack) {
        this.entityData.set(DATA_PUMPKIN_HAT, stack);
    }

    public String getSkinNick() {
        return this.skinNick;
    }

    public byte[] getSkinFile() {
        return this.skinFile;
    }

    @Override
    public void setCustomName(@Nullable Component name) {
        super.setCustomName(name);
        this.bossEvent.setName(name != null ? name : DISPLAY_NAME);
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public boolean requiresCustomPersistence() {
        return true;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (this.regenPerSecond > 0.0D && this.tickCount % 20 == 0 && this.getHealth() < this.getMaxHealth()) {
            this.heal((float) this.regenPerSecond);
        }
        this.bossEvent.setProgress(this.getHealth() / this.getMaxHealth());
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        if (this.bossBarEnabled) {
            this.bossEvent.addPlayer(player);
        }
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossEvent.removePlayer(player);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 100.0D)
                .add(Attributes.ARMOR, LEGACY_DEFENSE)
                .add(Attributes.MOVEMENT_SPEED, 0.4D)
                .add(Attributes.ATTACK_DAMAGE, 5.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0D, false));
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 1.0D));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true, this::canTarget));
    }

    private boolean canTarget(Entity target) {
        return !(target instanceof Player player)
                || this.filterMode.allows(player.getGameProfile().getName(), this.filterNames);
    }


    public void initializeFrom(Component originalName, DummyStoredData data) {
        this.originalName = originalName;
        this.originalData = data;
        this.setCustomName(DISPLAY_NAME);
        this.setCustomNameVisible(true);
    }

    public void applyConfig(JackConfig config, UUID owner) {
        this.owner = owner;
        this.setCustomName(config.name().isEmpty() ? DISPLAY_NAME : Component.literal(config.name()));
        this.applyMaxHealthFrom(config.maxHealth());
        this.setBaseAttackDamage((float) config.damage());
        this.defense = config.defense();
        this.regenPerSecond = config.regenPerSecond();
        this.bossBarEnabled = config.bossBar();
        this.filterMode = config.filterMode();
        this.filterNames = new HashSet<>(config.filterNames());
        this.skinNick = config.skinNick();
        this.skinFile = config.skinFile();
        if (config.weapon() != JackConfig.KEEP_WEAPON) {
            this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(JackConfig.WEAPONS.get(config.weapon())));
        }
    }


    public void applyMaxHealthFrom(double maxHealth) {
        AttributeInstance maxHealthAttribute = this.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealthAttribute != null) {
            maxHealthAttribute.setBaseValue(maxHealth);
        }
        this.setHealth(this.getMaxHealth());
    }

    public void setBaseAttackDamage(float attackDamage) {
        AttributeInstance attackDamageAttribute = this.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attackDamageAttribute != null) {
            attackDamageAttribute.setBaseValue(attackDamage);
        }
    }

    @Override
    public int getArmorValue() {
        return (int) this.defense;
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        AttributeInstance attackDamage = this.getAttribute(Attributes.ATTACK_DAMAGE);
        float damage = attackDamage != null ? (float) attackDamage.getBaseValue() : 0.0F;
        boolean hurt = target.hurt(this.damageSources().mobAttack(this), damage);
        if (hurt) {
            this.setLastHurtMob(target);
        }
        return hurt;
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (player.getItemInHand(hand).is(Items.SHEARS) && player.getUUID().equals(this.owner)) {
            if (this.level() instanceof ServerLevel) {
                this.setHealth(0.0F);
                this.die(this.damageSources().playerAttack(player));
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }
        return super.mobInteract(player, hand);
    }


    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    @Override
    public void die(DamageSource damageSource) {
        super.die(damageSource);
        if (this.deathLootSpawned) {
            return;
        }
        if (this.level() instanceof ServerLevel) {
            this.deathLootSpawned = true;
            this.spawnLoadedDummySpawner();
            ItemStack pumpkinHat = this.getPumpkinHat();
            this.spawnAtLocation(!pumpkinHat.isEmpty() ? pumpkinHat.copy() : new ItemStack(Items.JACK_O_LANTERN));
        }
    }

    @Override
    public void writeSpawnData(RegistryFriendlyByteBuf buffer) {
        buffer.writeUtf(this.skinNick, 16);
        buffer.writeByteArray(this.skinFile);
    }

    @Override
    public void readSpawnData(RegistryFriendlyByteBuf buffer) {
        this.skinNick = buffer.readUtf(16);
        this.skinFile = buffer.readByteArray(JackConfig.MAX_SKIN_BYTES);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        ItemStack pumpkinHat = this.getPumpkinHat();
        if (!pumpkinHat.isEmpty()) {
            tag.put("PumpkinHat", pumpkinHat.save(this.registryAccess(), new CompoundTag()));
        }
        if (this.originalName != null) {
            tag.putString("OriginalName", Component.Serializer.toJson(this.originalName, this.registryAccess()));
        }
        if (!this.originalData.isEmpty()) {
            DummyStoredData.CODEC.encodeStart(this.registryAccess().createSerializationContext(NbtOps.INSTANCE),
                    this.originalData).result().ifPresent(data -> tag.put("OriginalData", data));
        }
        if (this.owner != null) {
            tag.putUUID("Owner", this.owner);
        }
        tag.putDouble("Defense", this.defense);
        tag.putDouble("RegenPerSecond", this.regenPerSecond);
        tag.putBoolean("BossBar", this.bossBarEnabled);
        tag.putString("FilterMode", this.filterMode.name());
        tag.putString("FilterNames", String.join(",", this.filterNames));
        tag.putString("SkinNick", this.skinNick);
        if (this.skinFile.length > 0) {
            tag.putString("SkinFile", Base64.getEncoder().encodeToString(this.skinFile));
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("PumpkinHat")) {
            this.setPumpkinHat(ItemStack.parseOptional(this.registryAccess(), tag.getCompound("PumpkinHat")));
        }
        this.originalName = tag.contains("OriginalName")
                ? Component.Serializer.fromJson(tag.getString("OriginalName"), this.registryAccess()) : null;
        this.originalData = tag.contains("OriginalData")
                ? DummyStoredData.CODEC.parse(this.registryAccess().createSerializationContext(NbtOps.INSTANCE),
                        tag.get("OriginalData")).result().orElse(NO_DATA)
                : NO_DATA;
        this.owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        this.defense = tag.contains("Defense") ? tag.getDouble("Defense") : LEGACY_DEFENSE;
        this.regenPerSecond = tag.getDouble("RegenPerSecond");
        this.bossBarEnabled = !tag.contains("BossBar") || tag.getBoolean("BossBar");
        this.filterMode = JackConfig.FilterMode.byName(tag.getString("FilterMode"));
        String names = tag.getString("FilterNames");
        this.filterNames = names.isEmpty() ? Set.of() : new HashSet<>(Arrays.asList(names.split(",")));
        this.skinNick = tag.getString("SkinNick");
        this.skinFile = decodeSkin(tag.getString("SkinFile"));
    }

    private static byte[] decodeSkin(String encoded) {
        try {
            byte[] bytes = Base64.getDecoder().decode(encoded);
            return JackConfig.isValidSkinPng(bytes) ? bytes : new byte[0];
        } catch (IllegalArgumentException e) {
            return new byte[0];
        }
    }

    private void spawnLoadedDummySpawner() {
        ItemStack spawnerStack = new ItemStack(ModItems.DUMMY_SPAWNER.get());
        if (this.originalName != null && !this.originalName.equals(DummyEntity.DEFAULT_NAME)) {
            spawnerStack.set(DataComponents.CUSTOM_NAME, this.originalName);
        }
        if (!this.originalData.isEmpty()) {
            spawnerStack.set(ModDataComponents.DUMMY_DATA.get(), this.originalData);
        }
        this.spawnAtLocation(spawnerStack);
    }
}
