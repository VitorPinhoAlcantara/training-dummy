package com.trainingdummy.entity;

import com.trainingdummy.TrainingDummyMod;
import com.trainingdummy.item.DummyStoredData;
import com.trainingdummy.registry.ModDataComponents;
import com.trainingdummy.registry.ModEntityDataSerializers;
import com.trainingdummy.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gameevent.DynamicGameEventListener;
import net.minecraft.world.level.gameevent.EntityPositionSource;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gameevent.GameEventListener;
import net.minecraft.world.level.gameevent.PositionSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.List;

public class NpcDummyEntity extends PathfinderMob {

    public static final TagKey<Block> INTERACTABLE =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(TrainingDummyMod.MODID, "npc_interactable"));

    private static final DummyStoredData NO_DATA =
            new DummyStoredData(-1.0D, List.of(), List.of(), DummyDisplayMetric.TOTAL, false);

    private static final EntityDataAccessor<byte[]> DATA_SKIN_FILE =
            SynchedEntityData.defineId(NpcDummyEntity.class, ModEntityDataSerializers.SKIN_FILE);

    private static final int MIN_HOME_RADIUS = 16;
    private static final int MAX_HOME_RADIUS = 48;
    private static final int FIGHT_TICKS = 200;
    private static final int FIGHT_COOLDOWN_TICKS = 1800;
    private static final String WINNER_NICK = "Topiinho";
    private static final String LOSER_NICK = "MitinhoPlayer";
    private static final int MOOD_TICKS = 80;
    private static final int NIGHT_RADIUS = 8;
    private static final int PUNISH_TICKS = 6000;
    private static final float AMBUSH_CHANCE = 0.05F;
    private static final int AMBUSH_MIN_DELAY_TICKS = 200;
    private static final int AMBUSH_MAX_DELAY_TICKS = 600;
    private static final double AMBUSH_RANGE = 16.0D;

    private enum Personality {
        CALM(120, 3600, 200, false),
        LAZY(400, 7200, 600, true),
        BRAWLER(120, 1200, 400, false),
        CURIOUS(60, 3600, 80, false);

        final int strollInterval;
        final int fightInterval;
        final int tinkerChance;
        final boolean sleepy;

        Personality(int strollInterval, int fightInterval, int tinkerChance, boolean sleepy) {
            this.strollInterval = strollInterval;
            this.fightInterval = fightInterval;
            this.tinkerChance = tinkerChance;
            this.sleepy = sleepy;
        }

        static Personality byName(String name) {
            for (Personality personality : values()) {
                if (personality.name().equals(name)) {
                    return personality;
                }
            }
            return CALM;
        }
    }

    private WaterAvoidingRandomStrollGoal strollGoal;
    private Personality personality = Personality.CALM;
    private DummyStoredData originalData = NO_DATA;
    private boolean deathLootSpawned = false;
    private int fightTicks = 0;
    private int fightHits = 0;
    private long fightCooldownUntil = 0L;
    private int moodTicks = 0;
    private boolean happy = false;
    private int roamRadius = MIN_HOME_RADIUS;
    private int punishTicks = 0;
    private NpcDummyEntity ambushTarget;
    private NpcDummyEntity watchedFighter;
    private boolean bedtime = false;
    private final Set<BlockPos> unreachableBeds = new HashSet<>();
    private BlockPos jukeboxPos;
    private final DynamicGameEventListener<JukeboxListener> jukeboxListener =
            new DynamicGameEventListener<>(new JukeboxListener(new EntityPositionSource(this, this.getEyeHeight())));

    public NpcDummyEntity(EntityType<? extends NpcDummyEntity> type, Level level) {
        super(type, level);
        if (this.getNavigation() instanceof GroundPathNavigation navigation) {
            navigation.setCanOpenDoors(true);
        }
        this.applyPersonality();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_SKIN_FILE, new byte[0]);
    }

    public byte[] getSkinFile() {
        return this.entityData.get(DATA_SKIN_FILE);
    }

    private void syncSkinFile() {
        byte[] png = this.originalData.skinFile();
        this.entityData.set(DATA_SKIN_FILE, JackConfig.isValidSkinPng(png) ? png : new byte[0]);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.25D)
                .add(Attributes.ATTACK_DAMAGE, 3.0D);
    }

    @Override
    protected void registerGoals() {
        this.strollGoal = new WaterAvoidingRandomStrollGoal(this, 0.8D);
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new OpenDoorGoal(this, true));
        this.goalSelector.addGoal(1, new MoodGoal(this));
        this.goalSelector.addGoal(1, new PunishGoal(this));
        this.goalSelector.addGoal(1, new AmbushGoal(this));
        this.goalSelector.addGoal(1, new SleepGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.2D, false));
        this.goalSelector.addGoal(3, new SpectateGoal(this));
        this.goalSelector.addGoal(4, new DanceGoal(this));
        this.goalSelector.addGoal(5, new MoveTowardsRestrictionGoal(this, 1.0D));
        this.goalSelector.addGoal(6, new TinkerGoal(this));
        this.goalSelector.addGoal(7, this.strollGoal);
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(9, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this, NpcDummyEntity.class));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, NpcDummyEntity.class, 0, true, false,
                target -> this.canStartFight() && ((NpcDummyEntity) target).canStartFight()
                        && !this.sharesNickWith((NpcDummyEntity) target)) {
            @Override
            public boolean canUse() {
                NpcDummyEntity npc = NpcDummyEntity.this;
                return npc.getRandom().nextInt(reducedTickDelay(npc.personality.fightInterval)) == 0 && super.canUse();
            }
        });
    }

    public void initializeFrom(DummyStoredData data) {
        this.originalData = data;
        this.syncSkinFile();
        this.roamRadius = MIN_HOME_RADIUS + this.random.nextInt(MAX_HOME_RADIUS - MIN_HOME_RADIUS + 1);
        this.restrictTo(this.blockPosition(), this.roamRadius);
        Personality[] personalities = Personality.values();
        this.personality = personalities[this.random.nextInt(personalities.length)];
        this.applyPersonality();
    }

    private void applyPersonality() {
        if (this.strollGoal != null) {
            this.strollGoal.setInterval(this.personality.strollInterval);
        }
    }

    private boolean isIdle() {
        return this.getTarget() == null && this.moodTicks == 0 && this.punishTicks == 0
                && this.ambushTarget == null && !this.isSleeping();
    }

    private boolean isBedtime() {
        if (!this.level().dimensionType().bedWorks()) {
            return false;
        }
        long time = this.level().getDayTime() % 24000L;
        return this.personality.sleepy ? time >= 11500L || time < 1000L : time >= 12500L && time < 23500L;
    }

    @Nullable
    private Player sleepingPlayerAt(BlockPos bed) {
        List<Player> players = this.level().getEntitiesOfClass(Player.class, new AABB(bed).inflate(2.0D),
                player -> player.isSleeping() && player.getSleepingPos().map(bed::equals).orElse(false));
        return players.isEmpty() ? null : players.get(0);
    }

    @Nullable
    private BlockPos findBed() {
        BlockPos home = this.hasRestriction() ? this.getRestrictCenter() : this.blockPosition();
        BlockPos free = null;
        BlockPos taken = null;
        double freeDist = Double.MAX_VALUE;
        double takenDist = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(home.offset(-NIGHT_RADIUS, -3, -NIGHT_RADIUS),
                home.offset(NIGHT_RADIUS, 3, NIGHT_RADIUS))) {
            BlockState state = this.level().getBlockState(pos);
            if (!(state.getBlock() instanceof BedBlock) || state.getValue(BedBlock.PART) != BedPart.HEAD
                    || this.unreachableBeds.contains(pos)) {
                continue;
            }
            double dist = pos.distSqr(home);
            if (!state.getValue(BedBlock.OCCUPIED)) {
                if (dist < freeDist) {
                    free = pos.immutable();
                    freeDist = dist;
                }
            } else if (dist < takenDist && this.sleepingPlayerAt(pos) != null) {
                taken = pos.immutable();
                takenDist = dist;
            }
        }
        return free != null ? free : taken;
    }

    private void tryAmbush() {
        List<NpcDummyEntity> sleepers = this.level().getEntitiesOfClass(NpcDummyEntity.class,
                this.getBoundingBox().inflate(AMBUSH_RANGE), other -> other != this && other.isSleeping());
        if (!sleepers.isEmpty()) {
            this.ambushTarget = sleepers.get(this.random.nextInt(sleepers.size()));
            this.stopSleeping();
        }
    }

    private void punish() {
        if (this.isSleeping()) {
            this.stopSleeping();
        }
        this.moodTicks = 0;
        this.punishTicks = PUNISH_TICKS;
    }

    private String nick() {
        return this.getCustomName() != null && !this.getCustomName().equals(DummyEntity.DEFAULT_NAME)
                ? this.getCustomName().getString() : "";
    }

    private boolean sharesNickWith(NpcDummyEntity other) {
        return !this.nick().isEmpty() && this.nick().equalsIgnoreCase(other.nick());
    }

    private int fightBias() {
        return WINNER_NICK.equalsIgnoreCase(this.nick()) ? 1 : LOSER_NICK.equalsIgnoreCase(this.nick()) ? -1 : 0;
    }

    private boolean canStartFight() {
        return this.isIdle() && this.level().getGameTime() >= this.fightCooldownUntil;
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        super.setTarget(target);
        if (target instanceof NpcDummyEntity other && other.getTarget() != this) {
            other.setTarget(this);
            this.callSpectators(other);
        }
    }

    private void callSpectators(NpcDummyEntity other) {
        BlockPos fightPos = this.blockPosition();
        for (NpcDummyEntity spectator : this.level().getEntitiesOfClass(NpcDummyEntity.class,
                this.getBoundingBox().inflate(SpectateGoal.RADIUS),
                npc -> npc != this && npc != other && npc.isIdle() && npc.isWithinRestriction(fightPos))) {
            spectator.watchedFighter = this;
        }
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hurt = super.doHurtTarget(target);
        if (hurt && target instanceof NpcDummyEntity && target == this.getTarget()) {
            this.fightHits++;
        }
        return hurt;
    }

    private void resetFight() {
        this.fightTicks = 0;
        this.fightHits = 0;
        this.fightCooldownUntil = this.level().getGameTime() + FIGHT_COOLDOWN_TICKS;
        this.setLastHurtByMob(null);
        this.setTarget(null);
    }

    private void endFight() {
        LivingEntity target = this.getTarget();
        int hits = this.fightHits;
        this.resetFight();
        if (target instanceof NpcDummyEntity other && other.getTarget() == this) {
            int otherHits = other.fightHits;
            other.resetFight();
            boolean won = this.fightBias() != other.fightBias() ? this.fightBias() > other.fightBias()
                    : hits != otherHits ? hits > otherHits : this.random.nextBoolean();
            this.startMood(won);
            other.startMood(!won);
        }
    }

    private void startMood(boolean happy) {
        this.happy = happy;
        this.moodTicks = MOOD_TICKS;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (this.getTarget() == null) {
            this.fightTicks = 0;
            this.fightHits = 0;
        } else if (++this.fightTicks >= FIGHT_TICKS) {
            this.endFight();
        }
        if (this.punishTicks > 0) {
            this.punishTicks--;
        }
        if (this.tickCount % 20 == 0 && this.hasRestriction()) {
            this.bedtime = this.isBedtime();
            if (!this.bedtime) {
                this.unreachableBeds.clear();
            }
            int radius = this.bedtime ? NIGHT_RADIUS : this.roamRadius;
            if ((int) this.getRestrictRadius() != radius) {
                this.restrictTo(this.getRestrictCenter(), radius);
            }
            if (!this.bedtime && this.isSleeping()) {
                this.stopSleeping();
            }
        }
        if (this.jukeboxPos != null && this.tickCount % 20 == 0
                && (!this.jukeboxPos.closerToCenterThan(this.position(), GameEvent.JUKEBOX_PLAY.value().notificationRadius())
                        || !this.level().getBlockState(this.jukeboxPos).is(Blocks.JUKEBOX))) {
            this.jukeboxPos = null;
        }
        if (this.punishTicks > 0 && this.moodTicks == 0 && this.punishTicks % 10 == 0
                && this.level() instanceof ServerLevel punishLevel) {
            punishLevel.sendParticles(ParticleTypes.ANGRY_VILLAGER,
                    this.getX(), this.getY() + this.getBbHeight() + 0.3D, this.getZ(), 3, 0.3D, 0.2D, 0.3D, 0.0D);
        }
        if (this.moodTicks > 0) {
            this.moodTicks--;
            if (this.moodTicks % 10 == 0 && this.level() instanceof ServerLevel level) {
                level.sendParticles(this.happy ? ParticleTypes.HAPPY_VILLAGER : ParticleTypes.ANGRY_VILLAGER,
                        this.getX(), this.getY() + this.getBbHeight() + 0.3D, this.getZ(), 3, 0.3D, 0.2D, 0.3D, 0.0D);
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!this.level().isClientSide && source.getDirectEntity() instanceof Player player
                && player.getMainHandItem().is(Items.STICK)) {
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ARMOR_STAND_BREAK,
                    this.getSoundSource(), 1.0F, 1.0F);
            this.spawnLoadedDummySpawner();
            this.discard();
            return true;
        }
        return super.hurt(source, amount);
    }

    @Override
    protected void actuallyHurt(DamageSource source, float amount) {
        super.actuallyHurt(source, amount);
        if (!this.dead && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            this.setHealth(this.getMaxHealth());
        }
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return DummyEntity.hurtSoundFor(this.nick());
    }

    @Override
    public void die(DamageSource damageSource) {
        super.die(damageSource);
        if (!this.deathLootSpawned && this.level() instanceof ServerLevel) {
            this.deathLootSpawned = true;
            this.spawnLoadedDummySpawner();
        }
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public boolean requiresCustomPersistence() {
        return true;
    }

    private void spawnLoadedDummySpawner() {
        ItemStack spawnerStack = new ItemStack(ModItems.DUMMY_SPAWNER.get());
        if (this.getCustomName() != null && !this.getCustomName().equals(DummyEntity.DEFAULT_NAME)) {
            spawnerStack.set(DataComponents.CUSTOM_NAME, this.getCustomName());
        }
        if (!this.originalData.isEmpty()) {
            spawnerStack.set(ModDataComponents.DUMMY_DATA.get(), this.originalData);
        }
        this.spawnAtLocation(spawnerStack);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (!this.originalData.isEmpty()) {
            DummyStoredData.CODEC.encodeStart(this.registryAccess().createSerializationContext(NbtOps.INSTANCE),
                    this.originalData).result().ifPresent(data -> tag.put("OriginalData", data));
        }
        if (this.hasRestriction()) {
            tag.putLong("HomePos", this.getRestrictCenter().asLong());
        }
        tag.putInt("HomeRadius", this.roamRadius);
        tag.putString("Personality", this.personality.name());
        tag.putInt("PunishTicks", this.punishTicks);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.originalData = tag.contains("OriginalData")
                ? DummyStoredData.CODEC.parse(this.registryAccess().createSerializationContext(NbtOps.INSTANCE),
                        tag.get("OriginalData")).result().orElse(NO_DATA)
                : NO_DATA;
        this.syncSkinFile();
        this.roamRadius = tag.contains("HomeRadius") ? tag.getInt("HomeRadius") : MIN_HOME_RADIUS;
        if (tag.contains("HomePos")) {
            this.restrictTo(BlockPos.of(tag.getLong("HomePos")), this.roamRadius);
        }
        this.personality = Personality.byName(tag.getString("Personality"));
        this.punishTicks = tag.getInt("PunishTicks");
        this.applyPersonality();
    }

    private static final class MoodGoal extends Goal {

        private final NpcDummyEntity npc;

        MoodGoal(NpcDummyEntity npc) {
            this.npc = npc;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return this.npc.moodTicks > 0 && this.npc.getTarget() == null;
        }

        @Override
        public void start() {
            this.npc.getNavigation().stop();
            if (!this.npc.happy) {
                this.npc.setPose(Pose.CROUCHING);
            }
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            if (this.npc.happy) {
                if (this.npc.moodTicks % 10 == 0 && this.npc.onGround()) {
                    this.npc.getJumpControl().jump();
                    this.npc.swing(InteractionHand.MAIN_HAND);
                }
                return;
            }
            if (this.npc.tickCount % 2 != 0) {
                return;
            }
            Vec3 forward = Vec3.directionFromRotation(0.0F, this.npc.getYRot());
            this.npc.getLookControl().setLookAt(this.npc.getX() + forward.x, this.npc.getY(), this.npc.getZ() + forward.z);
        }

        @Override
        public void stop() {
            this.npc.moodTicks = 0;
            this.npc.setPose(Pose.STANDING);
        }
    }

    private static final class SleepGoal extends Goal {

        private static final int SCAN_INTERVAL_TICKS = 100;
        private static final int EMPTY_SCAN_INTERVAL_TICKS = 600;
        private static final int GIVE_UP_TICKS = 400;
        private static final int REPATH_TICKS = 20;
        private static final double REACH_SQR = 2.0D * 2.0D;

        private final NpcDummyEntity npc;
        private BlockPos bed;
        private int nextScanTick;
        private int ticks;
        private int ambushDelay;
        private boolean failed;

        SleepGoal(NpcDummyEntity npc) {
            this.npc = npc;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        private boolean awake() {
            return this.npc.getTarget() == null && this.npc.moodTicks == 0 && this.npc.punishTicks == 0
                    && this.npc.ambushTarget == null && this.npc.bedtime;
        }

        @Override
        public boolean canUse() {
            if (!this.awake()) {
                return false;
            }
            if (this.npc.isSleeping()) {
                this.bed = this.npc.getSleepingPos().orElse(null);
                return this.bed != null;
            }
            if (this.npc.tickCount < this.nextScanTick || !this.npc.isWithinRestriction()) {
                return false;
            }
            this.bed = this.npc.findBed();
            this.nextScanTick = this.npc.tickCount + (this.bed == null ? EMPTY_SCAN_INTERVAL_TICKS : SCAN_INTERVAL_TICKS);
            return this.bed != null;
        }

        @Override
        public void start() {
            this.ticks = 0;
            this.failed = false;
            if (!this.npc.isSleeping()) {
                Path path = this.npc.getNavigation().createPath(this.bed, 1);
                if (path == null || !path.canReach()) {
                    this.failed = true;
                } else {
                    this.npc.getNavigation().moveTo(path, 0.8D);
                }
            }
        }

        @Override
        public boolean canContinueToUse() {
            return this.awake() && !this.failed && (this.npc.isSleeping() || this.ticks < GIVE_UP_TICKS);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            if (this.npc.isSleeping()) {
                if (this.ambushDelay > 0 && --this.ambushDelay == 0) {
                    this.npc.tryAmbush();
                }
                return;
            }
            this.ticks++;
            if (this.npc.distanceToSqr(Vec3.atBottomCenterOf(this.bed)) > REACH_SQR) {
                if (this.npc.getNavigation().isDone() && this.ticks % REPATH_TICKS == 0
                        && !this.npc.getNavigation().moveTo(this.bed.getX() + 0.5D, this.bed.getY(), this.bed.getZ() + 0.5D, 0.8D)) {
                    this.failed = true;
                }
                return;
            }
            BlockState state = this.npc.level().getBlockState(this.bed);
            if (!(state.getBlock() instanceof BedBlock)) {
                this.failed = true;
                return;
            }
            if (state.getValue(BedBlock.OCCUPIED)) {
                Player sleeper = this.npc.sleepingPlayerAt(this.bed);
                if (sleeper == null) {
                    this.failed = true;
                    return;
                }
                this.npc.swing(InteractionHand.MAIN_HAND);
                sleeper.stopSleepInBed(true, true);
            }
            this.npc.getNavigation().stop();
            this.npc.startSleeping(this.bed);
            this.ambushDelay = this.npc.getRandom().nextFloat() < AMBUSH_CHANCE
                    ? AMBUSH_MIN_DELAY_TICKS + this.npc.getRandom().nextInt(AMBUSH_MAX_DELAY_TICKS - AMBUSH_MIN_DELAY_TICKS + 1)
                    : 0;
        }

        @Override
        public void stop() {
            if (this.bed != null && !this.npc.isSleeping() && (this.failed || this.ticks >= GIVE_UP_TICKS)) {
                this.npc.unreachableBeds.add(this.bed);
            }
            if (this.npc.isSleeping()) {
                this.npc.stopSleeping();
            }
            this.ambushDelay = 0;
            this.bed = null;
        }
    }

    private static final class AmbushGoal extends Goal {

        private static final int GIVE_UP_TICKS = 400;
        private static final double REACH_SQR = 2.0D * 2.0D;

        private final NpcDummyEntity npc;
        private int ticks;

        AmbushGoal(NpcDummyEntity npc) {
            this.npc = npc;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return this.npc.ambushTarget != null && this.npc.getTarget() == null;
        }

        @Override
        public void start() {
            this.ticks = 0;
        }

        @Override
        public boolean canContinueToUse() {
            return this.canUse() && this.npc.ambushTarget.isAlive() && this.ticks < GIVE_UP_TICKS;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            this.ticks++;
            NpcDummyEntity victim = this.npc.ambushTarget;
            if (victim == null) {
                return;
            }
            this.npc.getLookControl().setLookAt(victim);
            if (this.npc.distanceToSqr(victim) > REACH_SQR) {
                if (this.npc.getNavigation().isDone() && this.ticks % 20 == 0) {
                    this.npc.getNavigation().moveTo(victim, 1.0D);
                }
                return;
            }
            this.npc.getNavigation().stop();
            this.npc.swing(InteractionHand.MAIN_HAND);
            this.npc.doHurtTarget(victim);
            victim.punish();
            this.npc.ambushTarget = null;
            this.npc.startMood(true);
        }

        @Override
        public void stop() {
            this.npc.ambushTarget = null;
            this.npc.getNavigation().stop();
        }
    }

    private static final class PunishGoal extends Goal {

        private final NpcDummyEntity npc;

        PunishGoal(NpcDummyEntity npc) {
            this.npc = npc;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return this.npc.punishTicks > 0 && this.npc.moodTicks == 0 && this.npc.getTarget() == null;
        }

        @Override
        public void start() {
            this.npc.getNavigation().stop();
            this.npc.setPose(Pose.CROUCHING);
        }

        @Override
        public void stop() {
            this.npc.setPose(Pose.STANDING);
        }

        @Override
        public void tick() {
            Vec3 forward = Vec3.directionFromRotation(0.0F, this.npc.getYRot());
            this.npc.getLookControl().setLookAt(this.npc.getX() + forward.x, this.npc.getY(), this.npc.getZ() + forward.z);
        }
    }

    private static final class SpectateGoal extends Goal {

        private static final double RADIUS = 12.0D;
        private static final double WATCH_DISTANCE_SQR = 4.0D * 4.0D;

        private final NpcDummyEntity npc;
        private NpcDummyEntity fighter;
        private int ticks;

        SpectateGoal(NpcDummyEntity npc) {
            this.npc = npc;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            NpcDummyEntity watched = this.npc.watchedFighter;
            if (watched == null) {
                return false;
            }
            if (!watched.isAlive() || !(watched.getTarget() instanceof NpcDummyEntity)) {
                this.npc.watchedFighter = null;
                return false;
            }
            this.fighter = watched;
            return this.npc.isIdle();
        }

        @Override
        public boolean canContinueToUse() {
            return this.npc.isIdle() && this.fighter.isAlive() && this.fighter.getTarget() instanceof NpcDummyEntity
                    && this.npc.distanceToSqr(this.fighter) < RADIUS * RADIUS * 2.0D;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            this.ticks++;
            this.npc.getLookControl().setLookAt(this.fighter);
            if (this.npc.distanceToSqr(this.fighter) > WATCH_DISTANCE_SQR) {
                if (this.npc.getNavigation().isDone() && this.ticks % 20 == 0) {
                    this.npc.getNavigation().moveTo(this.fighter, 0.9D);
                }
                return;
            }
            this.npc.getNavigation().stop();
            if (this.npc.onGround() && this.npc.getRandom().nextInt(15) == 0) {
                this.npc.getJumpControl().jump();
            }
            if (this.npc.getRandom().nextInt(20) == 0) {
                this.npc.swing(InteractionHand.MAIN_HAND);
            }
        }

        @Override
        public void stop() {
            this.fighter = null;
            this.npc.watchedFighter = null;
            this.npc.getNavigation().stop();
        }
    }

    @Override
    public void updateDynamicGameEventListener(BiConsumer<DynamicGameEventListener<?>, ServerLevel> action) {
        if (this.level() instanceof ServerLevel serverLevel) {
            action.accept(this.jukeboxListener, serverLevel);
        }
    }

    private final class JukeboxListener implements GameEventListener {

        private final PositionSource source;

        JukeboxListener(PositionSource source) {
            this.source = source;
        }

        @Override
        public PositionSource getListenerSource() {
            return this.source;
        }

        @Override
        public int getListenerRadius() {
            return GameEvent.JUKEBOX_PLAY.value().notificationRadius();
        }

        @Override
        public boolean handleGameEvent(ServerLevel level, Holder<GameEvent> event, GameEvent.Context context, Vec3 sourcePos) {
            if (event.is(GameEvent.JUKEBOX_PLAY)) {
                NpcDummyEntity.this.jukeboxPos = BlockPos.containing(sourcePos);
                return true;
            }
            if (event.is(GameEvent.JUKEBOX_STOP_PLAY)) {
                BlockPos pos = BlockPos.containing(sourcePos);
                if (pos.equals(NpcDummyEntity.this.jukeboxPos)) {
                    NpcDummyEntity.this.jukeboxPos = null;
                }
                return true;
            }
            return false;
        }
    }

    private static final class DanceGoal extends Goal {

        private final NpcDummyEntity npc;

        DanceGoal(NpcDummyEntity npc) {
            this.npc = npc;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return this.npc.jukeboxPos != null && this.npc.isIdle();
        }

        @Override
        public void start() {
            this.npc.getNavigation().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            int t = this.npc.tickCount;
            double angle = t * 0.3D;
            this.npc.getLookControl().setLookAt(this.npc.getX() + Math.cos(angle), this.npc.getEyeY(),
                    this.npc.getZ() + Math.sin(angle));
            if (t % 10 == 0) {
                this.npc.swing(t % 20 == 0 ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
            }
            if (t % 20 == 0 && this.npc.onGround()) {
                this.npc.getJumpControl().jump();
            }
        }
    }

    private static final class TinkerGoal extends Goal {

        private static final int SEARCH_RADIUS = 6;
        private static final int GIVE_UP_TICKS = 200;
        private static final int CHEST_OPEN_TICKS = 40;
        private static final double REACH_SQR = 2.5D * 2.5D;

        private final NpcDummyEntity npc;
        private BlockPos target;
        private int ticks;
        private int chestOpenTicks;
        private Path path;
        private boolean done;

        TinkerGoal(NpcDummyEntity npc) {
            this.npc = npc;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (!this.npc.isIdle() || this.npc.getRandom().nextInt(reducedTickDelay(this.npc.personality.tinkerChance)) != 0) {
                return false;
            }
            this.target = this.findTarget();
            if (this.target == null) {
                return false;
            }
            this.path = this.npc.getNavigation().createPath(this.target, 1);
            return this.path != null && this.path.canReach();
        }

        private BlockPos findTarget() {
            BlockPos origin = this.npc.blockPosition();
            List<BlockPos> found = new ArrayList<>();
            for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-SEARCH_RADIUS, -2, -SEARCH_RADIUS),
                    origin.offset(SEARCH_RADIUS, 2, SEARCH_RADIUS))) {
                if (this.npc.isWithinRestriction(pos) && this.npc.level().getBlockState(pos).is(INTERACTABLE)) {
                    found.add(pos.immutable());
                }
            }
            return found.isEmpty() ? null : found.get(this.npc.getRandom().nextInt(found.size()));
        }

        @Override
        public void start() {
            this.ticks = 0;
            this.chestOpenTicks = 0;
            this.done = false;
            this.npc.getNavigation().moveTo(this.path, 0.8D);
        }

        @Override
        public boolean canContinueToUse() {
            return !this.done && this.ticks < GIVE_UP_TICKS && this.npc.isIdle();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            this.ticks++;
            Vec3 center = Vec3.atCenterOf(this.target);
            this.npc.getLookControl().setLookAt(center);
            if (this.chestOpenTicks > 0) {
                if (--this.chestOpenTicks == 0) {
                    this.closeChest();
                    this.done = true;
                }
                return;
            }
            if (this.npc.distanceToSqr(center) <= REACH_SQR) {
                this.npc.getNavigation().stop();
                this.npc.swing(InteractionHand.MAIN_HAND);
                this.useTarget();
            } else if (this.npc.getNavigation().isDone()) {
                this.done = true;
            }
        }

        private void useTarget() {
            if (!(this.npc.level() instanceof ServerLevel level)) {
                this.done = true;
                return;
            }
            BlockState state = level.getBlockState(this.target);
            if (!state.is(INTERACTABLE)) {
                this.done = true;
                return;
            }
            Block block = state.getBlock();
            if (block instanceof ChestBlock) {
                level.blockEvent(this.target, block, 1, 1);
                level.playSound(null, this.target, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 0.5F, 1.0F);
                this.chestOpenTicks = CHEST_OPEN_TICKS;
                return;
            }
            if (block instanceof BellBlock bell) {
                bell.attemptToRing(this.npc, level, this.target, null);
            } else if (block instanceof NoteBlock) {
                state.attack(level, this.target, FakePlayerFactory.getMinecraft(level));
            } else {
                state.useWithoutItem(level, FakePlayerFactory.getMinecraft(level),
                        new BlockHitResult(Vec3.atCenterOf(this.target), Direction.UP, this.target, false));
            }
            this.done = true;
        }

        private void closeChest() {
            Level level = this.npc.level();
            BlockState state = level.getBlockState(this.target);
            if (state.getBlock() instanceof ChestBlock) {
                level.blockEvent(this.target, state.getBlock(), 1, 0);
                level.playSound(null, this.target, SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, 0.5F, 1.0F);
            }
        }

        @Override
        public void stop() {
            if (this.chestOpenTicks > 0) {
                this.closeChest();
                this.chestOpenTicks = 0;
            }
            this.target = null;
            this.path = null;
        }
    }
}
