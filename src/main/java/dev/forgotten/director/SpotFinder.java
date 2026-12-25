package dev.forgotten.director;

import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

public final class SpotFinder {
    private SpotFinder() {}

    /**
     * A place to stand. angle is in degrees away from where the player looks (0 = ahead, 180 = behind).
     * With cover, spots right beside a tree trunk are preferred.
     */
    public static BlockPos find(ServerPlayerEntity player, double minDist, double maxDist,
                                double minAngle, double maxAngle, boolean cover, boolean hidden) {
        return find(player, minDist, maxDist, minAngle, maxAngle, cover, hidden, 0);
    }

    /** forcedSide: -1 or 1 fixes left or right of the view direction, 0 picks either. */
    public static BlockPos find(ServerPlayerEntity player, double minDist, double maxDist,
                                double minAngle, double maxAngle, boolean cover, boolean hidden, double forcedSide) {
        ServerWorld world = player.getServerWorld();
        Random random = world.getRandom();
        BlockPos fallback = null;
        for (int attempt = 0; attempt < 48; attempt++) {
            double side = forcedSide != 0 ? forcedSide : random.nextBoolean() ? 1 : -1;
            double yaw = Math.toRadians(player.getYaw() + side * (minAngle + random.nextDouble() * (maxAngle - minAngle)));
            double dist = minDist + random.nextDouble() * (maxDist - minDist);
            int x = MathHelper.floor(player.getX() - Math.sin(yaw) * dist);
            int z = MathHelper.floor(player.getZ() + Math.cos(yaw) * dist);
            // Never force chunks to load.
            if (!world.isChunkLoaded(x >> 4, z >> 4)) continue;
            BlockPos pos = standable(world, x, MathHelper.floor(player.getY()), z);
            if (pos == null) continue;
            if (hidden && Senses.canSee(player, Vec3d.ofBottomCenter(pos).add(0, 2.8, 0), 0.4)) continue;
            if (!cover) return pos;
            if (besideTrunk(world, pos)) return pos;
            if (fallback == null) fallback = pos;
        }
        return fallback;
    }

    private static BlockPos standable(ServerWorld world, int x, int nearY, int z) {
        for (int dy = 8; dy >= -10; dy--) {
            BlockPos pos = new BlockPos(x, nearY + dy, z);
            if (!world.getBlockState(pos.down()).isSideSolidFullSquare(world, pos.down(), net.minecraft.util.math.Direction.UP)) continue;
            Box body = new Box(x + 0.15, pos.getY(), z + 0.15, x + 0.85, pos.getY() + 3.15, z + 0.85);
            if (world.isSpaceEmpty(body) && world.getFluidState(pos).isEmpty()) return pos;
        }
        return null;
    }

    private static boolean besideTrunk(ServerWorld world, BlockPos pos) {
        for (BlockPos side : new BlockPos[]{pos.north(), pos.south(), pos.east(), pos.west()}) {
            if (world.getBlockState(side.up()).isIn(BlockTags.LOGS)) return true;
        }
        return false;
    }
}
