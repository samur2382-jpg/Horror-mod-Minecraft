package dev.forgotten.director;

import dev.forgotten.net.EffectPayload;
import dev.forgotten.registry.ModSounds;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CampfireBlock;
import net.minecraft.block.CandleBlock;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.LanternBlock;
import net.minecraft.block.TorchBlock;
import net.minecraft.block.WallTorchBlock;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** Everything that happens without a visible cause. */
public final class Manipulator {
    private Manipulator() {}

    /** Positional sound that only this player hears. Volume above 1 extends the audible range. */
    public static void sound(ServerPlayerEntity player, SoundEvent event, Vec3d at, float volume, float pitch) {
        player.networkHandler.sendPacket(new PlaySoundS2CPacket(Registries.SOUND_EVENT.getEntry(event),
                SoundCategory.HOSTILE, at.x, at.y, at.z, volume, pitch, player.getServerWorld().getRandom().nextLong()));
    }

    /** A point around the player, angle relative to the view direction. */
    public static Vec3d around(ServerPlayerEntity player, double distance, double angle) {
        double yaw = Math.toRadians(player.getYaw() + angle);
        return new Vec3d(player.getX() - Math.sin(yaw) * distance, player.getY() + 0.5,
                player.getZ() + Math.cos(yaw) * distance);
    }

    private static List<BlockPos> scan(ServerPlayerEntity player, int radius, Predicate<BlockState> match) {
        List<BlockPos> found = new ArrayList<>();
        BlockPos c = player.getBlockPos();
        ServerWorld world = player.getServerWorld();
        for (BlockPos p : BlockPos.iterate(c.add(-radius, -3, -radius), c.add(radius, 4, radius))) {
            if (match.test(world.getBlockState(p))) found.add(p.toImmutable());
        }
        return found;
    }

    public static boolean door(ServerPlayerEntity player) {
        ServerWorld world = player.getServerWorld();
        List<BlockPos> doors = scan(player, 10, s -> s.getBlock() instanceof DoorBlock
                && s.isIn(net.minecraft.registry.tag.BlockTags.WOODEN_DOORS));
        // Only a door the player is not looking at.
        doors.removeIf(p -> Senses.canSee(player, Vec3d.ofCenter(p), 0.6) || p.isWithinDistance(player.getBlockPos(), 2.5));
        if (doors.isEmpty()) return false;
        BlockPos pos = doors.get(world.getRandom().nextInt(doors.size()));
        BlockState state = world.getBlockState(pos);
        ((DoorBlock) state.getBlock()).setOpen(null, world, state, pos, !state.get(DoorBlock.OPEN));
        return true;
    }

    /** Snuffs one candle or campfire. Nothing is destroyed; it can simply be lit again. */
    public static boolean snuff(ServerPlayerEntity player) {
        ServerWorld world = player.getServerWorld();
        List<BlockPos> fires = scan(player, 10, s -> (s.getBlock() instanceof CandleBlock
                || s.getBlock() instanceof CampfireBlock) && s.get(Properties.LIT));
        if (fires.isEmpty()) return false;
        BlockPos pos = fires.get(world.getRandom().nextInt(fires.size()));
        world.setBlockState(pos, world.getBlockState(pos).with(Properties.LIT, false));
        sound(player, SoundEvents.BLOCK_FIRE_EXTINGUISH, Vec3d.ofCenter(pos), 0.6f, 0.8f);
        return true;
    }

    public static List<BlockPos> lights(ServerPlayerEntity player) {
        List<BlockPos> lights = scan(player, 9, s -> s.getBlock() instanceof TorchBlock
                || s.getBlock() instanceof WallTorchBlock || s.getBlock() instanceof LanternBlock);
        return lights.size() > 6 ? new ArrayList<>(lights.subList(0, 6)) : lights;
    }

    /**
     * Light flicker that only exists on this client: the server world is never changed,
     * so nothing can be lost if the server stops mid-effect.
     */
    public static void showLights(ServerPlayerEntity player, List<BlockPos> lights, boolean lit) {
        for (BlockPos pos : lights) {
            BlockState state = lit ? player.getServerWorld().getBlockState(pos) : Blocks.AIR.getDefaultState();
            player.networkHandler.sendPacket(new BlockUpdateS2CPacket(pos, state));
        }
    }

    /** Sounds that could be another player. */
    public static void mimic(ServerPlayerEntity player) {
        SoundEvent[] pool = {SoundEvents.BLOCK_WOODEN_DOOR_OPEN, SoundEvents.BLOCK_CHEST_OPEN,
                SoundEvents.BLOCK_WOOD_HIT, SoundEvents.BLOCK_STONE_BREAK, SoundEvents.BLOCK_WOOD_PLACE};
        var random = player.getServerWorld().getRandom();
        Vec3d at = around(player, 9 + random.nextInt(10), 90 + random.nextInt(180));
        sound(player, pool[random.nextInt(pool.length)], at, 0.8f, 0.95f);
    }

    public static void phantom(ServerPlayerEntity player) {
        EffectPayload.send(player, EffectPayload.PHANTOM, 1.0f, 14);
        sound(player, ModSounds.OBSERVE, around(player, 7, 70), 0.5f, 1.0f);
    }
}
