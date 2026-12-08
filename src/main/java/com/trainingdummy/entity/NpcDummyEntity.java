package com.trainingdummy.entity;

import com.trainingdummy.TrainingDummyMod;
import com.trainingdummy.item.DummyStoredData;
import com.trainingdummy.registry.ModDataComponents;
import com.trainingdummy.registry.ModItems;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

public class NpcDummyEntity extends PathfinderMob {

    public static final TagKey<Block> INTERACTABLE =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(TrainingDummyMod.MODID, "npc_interactable"));

    private static final DummyStoredData NO_DATA =
            new DummyStoredData(-1.0D, List.of(), List.of(), DummyDisplayMetric.TOTAL, false);

    private static final int MIN_HOME_RADIUS = 16;
    private static final int MAX_HOME_RADIUS = 48;
    private static final int FIGHT_TICKS = 200;
    private static final int FIGHT_COOLDOWN_TICKS = 1800;
    private static final String WINNER_NICK = "Topiinho";
    private static final String LOSER_NICK = "MitinhoPlayer";
    private static final int MOOD_TICKS = 80;

    private enum Personality {
        CALM(120, 3600, 200),
        LAZY(400, 7200, 600),
        BRAWLER(120, 1200, 400),
        CURIOUS(60, 3600, 80);

        final int strollInterval;
        final int fightInterval;
        final int tinkerChance;

        Personality(int strollInterval, int fightInterval, int tinkerChance) {
            this.strollInterval = strollInterval;
            this.fightInterval = fightInterval;
            this.tinkerChance = tinkerChance;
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

    public NpcDummyEntity(EntityType<? extends NpcDummyEntity> type, Level level) {
        super(type, level);
        if (this.getNavigation() instanceof GroundPathNavigation navigation) {
            navigation.setCanOpenDoors(true);
        }
        this.applyPersonality();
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
        this.restrictTo(this.blockPosition(), MIN_HOME_RADIUS + this.random.nextInt(MAX_HOME_RADIUS - MIN_HOME_RADIUS + 1));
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
        return this.getTarget() == null && this.moodTicks == 0;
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
            tag.putInt("HomeRadius", (int) this.getRestrictRadius());
        }
        tag.putString("Personality", this.personality.name());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.originalData = tag.contains("OriginalData")
                ? DummyStoredData.CODEC.parse(this.registryAccess().createSerializationContext(NbtOps.INSTANCE),
                        tag.get("OriginalData")).result().orElse(NO_DATA)
                : NO_DATA;
        if (tag.contains("HomePos")) {
            this.restrictTo(BlockPos.of(tag.getLong("HomePos")),
                    tag.contains("HomeRadius") ? tag.getInt("HomeRadius") : MIN_HOME_RADIUS);
        }
        this.personality = Personality.byName(tag.getString("Personality"));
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
            Vec3 forward = Vec3.directionFromRotation(0.0F, this.npc.getYRot());
            this.npc.getLookControl().setLookAt(this.npc.getX() + forward.x, this.npc.getY(), this.npc.getZ() + forward.z);
        }

        @Override
        public void stop() {
            this.npc.moodTicks = 0;
            this.npc.setPose(Pose.STANDING);
        }
    }

    private static final class SpectateGoal extends Goal {

        private static final int SCAN_INTERVAL_TICKS = 20;
        private static final double RADIUS = 12.0D;
        private static final double WATCH_DISTANCE_SQR = 4.0D * 4.0D;

        private final NpcDummyEntity npc;
        private NpcDummyEntity fighter;
        private int nextScanTick;

        SpectateGoal(NpcDummyEntity npc) {
            this.npc = npc;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            if (!this.npc.isIdle() || this.npc.tickCount < this.nextScanTick) {
                return false;
            }
            this.nextScanTick = this.npc.tickCount + SCAN_INTERVAL_TICKS;
            List<NpcDummyEntity> fighters = this.npc.level().getEntitiesOfClass(NpcDummyEntity.class,
                    this.npc.getBoundingBox().inflate(RADIUS),
                    other -> other != this.npc && other.getTarget() instanceof NpcDummyEntity
                            && this.npc.isWithinRestriction(other.blockPosition()));
            this.fighter = fighters.isEmpty() ? null : fighters.get(0);
            return this.fighter != null;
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
            this.npc.getLookControl().setLookAt(this.fighter);
            if (this.npc.distanceToSqr(this.fighter) > WATCH_DISTANCE_SQR) {
                if (this.npc.getNavigation().isDone()) {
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
            this.npc.getNavigation().stop();
        }
    }

    private static final class DanceGoal extends Goal {

        private static final int SCAN_INTERVAL_TICKS = 20;
        private static final int RADIUS = 8;

        private final NpcDummyEntity npc;
        private int nextScanTick;
        private boolean hearsMusic;

        DanceGoal(NpcDummyEntity npc) {
            this.npc = npc;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            if (!this.npc.isIdle()) {
                return false;
            }
            if (this.npc.tickCount >= this.nextScanTick) {
                this.nextScanTick = this.npc.tickCount + SCAN_INTERVAL_TICKS;
                Level level = this.npc.level();
                this.hearsMusic = BlockPos.findClosestMatch(this.npc.blockPosition(), RADIUS, 4,
                        pos -> level.getBlockState(pos).is(Blocks.JUKEBOX)
                                && level.getBlockEntity(pos) instanceof JukeboxBlockEntity jukebox
                                && jukebox.getSongPlayer().isPlaying()).isPresent();
            }
            return this.hearsMusic;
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
            return this.target != null;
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
            this.npc.getNavigation().moveTo(this.target.getX() + 0.5D, this.target.getY(), this.target.getZ() + 0.5D, 0.8D);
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
        }
    }
}
