package dev.forgotten.entity;

import dev.forgotten.brain.Brain;
import dev.forgotten.config.ForgottenConfig;
import dev.forgotten.director.HorrorDirector;
import dev.forgotten.director.Senses;
import dev.forgotten.director.SpotFinder;
import dev.forgotten.net.EffectPayload;
import dev.forgotten.registry.ModSounds;
import net.minecraft.block.BlockState;
import net.minecraft.block.DoorBlock;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.UUID;

public class ForgottenEntity extends PathAwareEntity {
    public enum Mode { WATCH, STALK, HUNT, ATTACK, VANISH }

    private static final TrackedData<Integer> MODE =
            DataTracker.registerData(ForgottenEntity.class, TrackedDataHandlerRegistry.INTEGER);

    private UUID target;
    private int modeTicks, seenTicks, hiddenTicks, stuckTicks;
    private int patience = 30;

    // Client only: smoothed animation weights, so every pose blends into the next.
    public float walk, walkPrev, sprint, sprintPrev, strike, strikePrev, fade, fadePrev;
    public int attackTicks, huntTicks;
    public float stare, starePrev;

    public ForgottenEntity(EntityType<? extends ForgottenEntity> type, World world) {
        super(type, world);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
                .add(EntityAttributes.MAX_HEALTH, 100)
                .add(EntityAttributes.MOVEMENT_SPEED, 0.25)
                .add(EntityAttributes.FOLLOW_RANGE, 96)
                .add(EntityAttributes.STEP_HEIGHT, 1.1);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(MODE, 0);
    }

    public Mode getMode() { return Mode.values()[MathHelper.clamp(dataTracker.get(MODE), 0, Mode.values().length - 1)]; }

    private void setMode(Mode mode) {
        dataTracker.set(MODE, mode.ordinal());
        modeTicks = 0;
    }

    public void haunt(UUID player, Mode mode) {
        target = player;
        setMode(mode);
        patience = 8 + random.nextInt(35);
    }

    @Override
    public void tick() {
        super.tick();
        if (!getEntityWorld().isClient()) return;
        Mode mode = getMode();
        double speed = Math.hypot(getX() - lastX, getZ() - lastZ);
        walkPrev = walk;
        sprintPrev = sprint;
        strikePrev = strike;
        fadePrev = fade;
        starePrev = stare;
        stare += ((mode == Mode.WATCH ? 1 : 0) - stare) * 0.025f;
        // A missed swing keeps the count, so it only rears up once per hunt.
        huntTicks = mode == Mode.HUNT || mode == Mode.ATTACK ? huntTicks + 1 : 0;
        attackTicks = mode == Mode.ATTACK ? attackTicks + 1 : 0;
        walk += (MathHelper.clamp((float) speed * 12, 0, 1) - walk) * 0.2f;
        sprint += ((mode == Mode.HUNT && speed > 0.12 ? 1 : 0) - sprint) * 0.12f;
        strike += ((mode == Mode.ATTACK ? 1 : 0) - strike) * 0.45f;
        fade += ((mode == Mode.VANISH ? 1 : 0) - fade) * 0.25f;
    }

    @Override
    protected void mobTick(ServerWorld world) {
        super.mobTick(world);
        modeTicks++;
        Mode mode = getMode();
        if (mode == Mode.VANISH) {
            getNavigation().stop();
            if (modeTicks > 14) discard();
            return;
        }
        ServerPlayerEntity player = target == null ? null : world.getServer().getPlayerManager().getPlayer(target);
        if (player == null && target == null) {
            // Summoned by command: adopt whoever is closest.
            player = world.getPlayers(HorrorDirector::eligible).stream()
                    .min(java.util.Comparator.comparingDouble(this::squaredDistanceTo)).orElse(null);
            if (player != null) target = player.getUuid();
        }
        if (player == null || player.getEntityWorld() != world || !HorrorDirector.eligible(player)) {
            discard();
            return;
        }
        double distance = distanceTo(player);
        if (distance > 120) {
            discard();
            return;
        }
        boolean seen = observed(world);
        seenTicks = seen ? seenTicks + 1 : 0;
        getLookControl().lookAt(player, 40, 40);
        switch (mode) {
            case WATCH -> watch(player, distance);
            case STALK -> stalk(player, distance, seen);
            case HUNT -> hunt(world, player, distance, seen);
            case ATTACK -> {
                getNavigation().stop();
                if (modeTicks == 9 && distance < 3.2 && canSee(player)) strikeTarget(world, player);
                if (modeTicks > 20) setMode(Mode.HUNT);
            }
            default -> {}
        }
    }

    /** Anyone looking counts, not only the target: everybody sees the same creature. */
    private boolean observed(ServerWorld world) {
        Vec3d head = getEntityPos().add(0, 2.8, 0);
        for (ServerPlayerEntity p : world.getPlayers(HorrorDirector::eligible)) {
            if (Senses.canSee(p, head, 0.93)) return true;
        }
        return false;
    }

    private void watch(ServerPlayerEntity player, double distance) {
        getNavigation().stop();
        if (seenTicks == 1) {
            dev.forgotten.director.Manipulator.sound(player, ModSounds.OBSERVE, getEntityPos(), 2.0f, 1.0f);
        }
        if (seenTicks > patience) {
            Brain.onSpotted(HorrorDirector.profile(target));
            vanish();
        } else if (distance < 22 || modeTicks > 1200) {
            vanish();
        }
    }

    private void stalk(ServerPlayerEntity player, double distance, boolean seen) {
        if (modeTicks > 2400) {
            vanish();
            return;
        }
        if (seen) {
            getNavigation().stop();
            if (seenTicks > patience) {
                Brain.onSpotted(HorrorDirector.profile(target));
                vanish();
            }
        } else if (distance < 7) {
            // Close enough to be felt, then gone.
            EffectPayload.send(player, EffectPayload.DREAD, 1.0f, 60);
            dev.forgotten.director.Manipulator.sound(player, ModSounds.BREATH, getEntityPos(), 1.0f, 1.0f);
            discard();
        } else if (modeTicks % 10 == 0) {
            // Creeps forward with pauses in between.
            if ((modeTicks / 100) % 3 == 2) getNavigation().stop();
            else getNavigation().startMovingTo(player, 0.85);
        }
    }

    private void hunt(ServerWorld world, ServerPlayerEntity player, double distance, boolean seen) {
        if (modeTicks > 1800 || distance > 56) {
            Brain.onEscaped(HorrorDirector.profile(target));
            vanish();
            return;
        }
        // Hiding works: no sight for 20 seconds and it gives up.
        hiddenTicks = canSee(player) ? 0 : hiddenTicks + 1;
        if (hiddenTicks > 400) {
            Brain.onEscaped(HorrorDirector.profile(target));
            vanish();
            return;
        }
        if (distance < 2.4 && canSee(player)) {
            setMode(Mode.ATTACK);
            return;
        }
        // Rears up first: a moment in which the player can start running.
        if (modeTicks < 18 && distance > 6) {
            getNavigation().stop();
            return;
        }
        openDoorAhead(world);
        stuckTicks = getVelocity().horizontalLengthSquared() < 0.001 ? stuckTicks + 1 : 0;
        if (stuckTicks > 60 && !seen) {
            // Reappears somewhere else, only while nobody is looking and only under open sky.
            BlockPos pos = SpotFinder.find(player, 12, 20, 20, 160, true, true);
            if (pos != null && !Senses.indoors(world, player.getBlockPos())) {
                refreshPositionAndAngles(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, getYaw(), 0);
                getNavigation().stop();
            }
            stuckTicks = 0;
        }
        if (modeTicks % 8 == 0) {
            // Cuts the player off: aims ahead of their movement and slightly to one side.
            Vec3d velocity = player.getEntityPos().subtract(player.lastX, player.lastY, player.lastZ);
            Vec3d goal = player.getEntityPos();
            if (distance > 10) {
                double flank = (modeTicks / 80) % 2 == 0 ? 4 : -4;
                Vec3d side = new Vec3d(-velocity.z, 0, velocity.x).normalize().multiply(flank);
                goal = goal.add(velocity.multiply(20)).add(side);
            }
            double speed = distance > 14 ? 1.55 : 1.3;
            if (!getNavigation().startMovingTo(goal.x, goal.y, goal.z, speed)) {
                getNavigation().startMovingTo(player, speed);
            }
        }
        if (modeTicks % 70 == 30) playSound(ModSounds.BREATH, 1.2f, 0.9f);
    }

    private void openDoorAhead(ServerWorld world) {
        if (!horizontalCollision || !ForgottenConfig.get().manipulateDoorsAndFire) return;
        for (BlockPos pos : new BlockPos[]{getBlockPos().north(), getBlockPos().south(),
                getBlockPos().east(), getBlockPos().west()}) {
            BlockState state = world.getBlockState(pos);
            if (state.getBlock() instanceof DoorBlock door && state.isIn(BlockTags.WOODEN_DOORS)
                    && !state.get(DoorBlock.OPEN)) {
                door.setOpen(this, world, state, pos, true);
            }
        }
    }

    private void strikeTarget(ServerWorld world, ServerPlayerEntity player) {
        playSound(ModSounds.ATTACK, 1.0f, 1.0f);
        float damage = ForgottenConfig.get().attackDamage;
        if (damage > 0 && player.damage(world, getDamageSources().mobAttack(this), damage)) {
            EffectPayload.send(player, EffectPayload.SHAKE, 1.0f, 25);
            Brain.onCaught(HorrorDirector.profile(target));
            // One hit, then it is gone. The player gets to run home.
            vanish();
        }
    }

    public void vanish() {
        if (getMode() == Mode.VANISH) return;
        setMode(Mode.VANISH);
        playSound(ModSounds.VANISH, 1.0f, 1.0f);
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        BlockSoundGroup group = state.getSoundGroup();
        var sound = getMode() == Mode.HUNT ? ModSounds.RUN
                : group == BlockSoundGroup.WOOD ? ModSounds.STEP_WOOD
                : group == BlockSoundGroup.STONE ? ModSounds.STEP_HARD : ModSounds.STEP_SOFT;
        playSound(sound, getMode() == Mode.HUNT ? 1.4f : 0.5f, 0.9f + random.nextFloat() * 0.2f);
    }

    /** It cannot be fought. Hitting it only makes it leave. */
    @Override
    public boolean damage(ServerWorld world, DamageSource source, float amount) {
        if (getMode() != Mode.HUNT && getMode() != Mode.ATTACK) vanish();
        return false;
    }

    @Override
    public boolean isPushable() { return false; }

    @Override
    public boolean cannotDespawn() { return true; }
}
