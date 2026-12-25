package dev.forgotten.director;

import net.minecraft.entity.Entity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.world.RaycastContext;

public final class Senses {
    private Senses() {}

    public static boolean lineOfSight(ServerWorld world, Vec3d from, Vec3d to, Entity viewer) {
        return world.raycast(new RaycastContext(from, to, RaycastContext.ShapeType.VISUAL,
                RaycastContext.FluidHandling.NONE, viewer)).getType() == HitResult.Type.MISS;
    }

    /** Is the point roughly on the player's screen and not hidden behind blocks? */
    public static boolean canSee(ServerPlayerEntity player, Vec3d point, double minDot) {
        Vec3d eye = player.getEyePos();
        Vec3d to = point.subtract(eye);
        if (to.lengthSquared() > 110 * 110) return false;
        if (player.getRotationVec(1.0f).dotProduct(to.normalize()) < minDot) return false;
        return lineOfSight(player.getServerWorld(), eye, point, player);
    }

    public static boolean indoors(ServerWorld world, BlockPos pos) {
        // Leaves do not count as a roof, so a forest is not "indoors".
        return world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ()) > pos.getY() + 2;
    }
}
