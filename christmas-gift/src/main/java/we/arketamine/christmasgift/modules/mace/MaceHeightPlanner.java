package we.arketamine.christmasgift.modules.mace;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import we.arketamine.christmasgift.compat.McCompat;

import java.util.List;

/**
 * Selects optimal strike coordinates and clear drop columns above a target.
 */
public final class MaceHeightPlanner {
    private static final double MIN_FLOOR_GAP = 0.25;
    private static final double[] DIRECT_HEIGHTS = {0.75, 0.40, 1.15};
    private static final double[] PHASE_DIRECT_HEIGHTS = {0.75, 0.40, 1.15, -2.15, -2.95, -3.75};
    private static final double[] SIDE_RADII = {1.05, 1.80};
    private static final double[] SIDE_HEIGHTS = {0.55, 0.95, 0.15};
    private static final double[] PHASE_SIDE_HEIGHTS = {0.55, 0.95, 0.15, -2.15, -3.05};
    private static final double[][] DIRS = {
            {1.0, 0.0}, {-1.0, 0.0}, {0.0, 1.0}, {0.0, -1.0},
            {0.70710678, 0.70710678}, {0.70710678, -0.70710678},
            {-0.70710678, 0.70710678}, {-0.70710678, -0.70710678}
    };

    public record StrikeTarget(Vec3 strikePos, Vec3 aimPoint, double clearDrop) {}

    private MaceHeightPlanner() {}

    static Vec3 receivedPos(Entity entity) {
        var interp = entity.getInterpolation();
        if (interp != null && interp.hasActiveInterpolation()) {
            Vec3 p = McCompat.getInterpolationPosition(interp);
            if (Double.isFinite(p.lengthSqr())) return p;
        }
        return entity.position();
    }

    public static StrikeTarget findStrikeSpot(LocalPlayer self, LivingEntity target, double desiredDrop,
                                              boolean allowPhase, boolean capNetherRoof) {
        ClientLevel level = (ClientLevel) self.level();
        AABB unit = self.getDimensions(Pose.STANDING).makeBoundingBox(Vec3.ZERO);
        double eyeH = self.getEyeHeight(Pose.STANDING);
        double maxAllowedFootY = (capNetherRoof && level.dimensionType().hasCeiling() && self.getY() < 127.5)
                ? 125.15 : Double.POSITIVE_INFINITY;

        AABB visualBox = target.getBoundingBox();
        Vec3 rec = receivedPos(target);
        Vec3 motion = target.position().subtract(target.oldPosition());
        if (target.onGround()) motion = new Vec3(motion.x, 0.0, motion.z);
        if (!Double.isFinite(motion.lengthSqr()) || motion.lengthSqr() > 144.0) motion = Vec3.ZERO;
        AABB serverBox = visualBox.move(rec.subtract(target.position())).move(motion.scale(0.35));

        Vec3 base = new Vec3(
                0.5 * (visualBox.minX + visualBox.maxX) * 0.35 + 0.5 * (serverBox.minX + serverBox.maxX) * 0.65,
                0.35 * visualBox.minY + 0.65 * serverBox.minY,
                0.5 * (visualBox.minZ + visualBox.maxZ) * 0.35 + 0.5 * (serverBox.minZ + serverBox.maxZ) * 0.65);

        double[] directOffsets = allowPhase ? PHASE_DIRECT_HEIGHTS : DIRECT_HEIGHTS;
        double[] sideOffsets = allowPhase ? PHASE_SIDE_HEIGHTS : SIDE_HEIGHTS;

        StrikeTarget best = tryColumnsFast(self, level, unit, eyeH, base.x, base.y, base.z, directOffsets,
                visualBox, serverBox, desiredDrop, allowPhase, maxAllowedFootY, null);
        if (best != null && best.clearDrop() >= Math.min(desiredDrop - 0.5, 24.0)) return best;

        for (double r : SIDE_RADII) {
            for (double[] d : DIRS) {
                best = tryColumnsFast(self, level, unit, eyeH, base.x + d[0] * r, base.y, base.z + d[1] * r, sideOffsets,
                        visualBox, serverBox, desiredDrop, allowPhase, maxAllowedFootY, best);
                if (best != null && best.clearDrop() >= Math.min(desiredDrop - 0.5, 24.0)) return best;
            }
        }
        return best;
    }

    private static StrikeTarget tryColumnsFast(LocalPlayer self, ClientLevel level, AABB unit, double eyeH,
                                               double cx, double baseY, double cz, double[] offsets,
                                               AABB visualBox, AABB serverBox, double desiredDrop,
                                               boolean allowPhase, double maxAllowedFootY, StrikeTarget currentBest) {
        StrikeTarget best = currentBest;
        for (double oy : offsets) {
            Vec3 strike = new Vec3(cx, baseY + oy, cz);
            if (strike.y > maxAllowedFootY - 2.0) continue;
            Vec3 eye = new Vec3(strike.x, strike.y + eyeH, strike.z);
            if (visualBox.distanceToSqr(eye) > 2.65 * 2.65) continue;
            if (serverBox.distanceToSqr(eye) > 3.60 * 3.60) continue;
            if (!boxClear(self, level, unit.move(strike))) continue;
            if (!allowPhase && !boxClear(self, level, unit.move(strike.x, strike.y - MIN_FLOOR_GAP, strike.z))) continue;

            double cappedDrop = Math.min(desiredDrop, maxAllowedFootY - strike.y);
            if (cappedDrop < 2.0) continue;
            double clearDrop = scanVerticalAirColumn(self, level, unit, strike, cappedDrop, allowPhase);
            if (clearDrop < 2.0) continue;

            Vec3 aim = clampAim(eye, visualBox);
            if (best == null || clearDrop > best.clearDrop() + 0.25) {
                best = new StrikeTarget(strike, aim, clearDrop);
            }
            if (!allowPhase || clearDrop >= Math.min(cappedDrop - 0.5, 24.0)) {
                break;
            }
        }
        return best;
    }

    public static double findClearApexDrop(LocalPlayer self, ClientLevel level, AABB unit, Vec3 start, Vec3 strike,
                                           double desiredDrop, boolean allowPhase) {
        return scanVerticalAirColumn(self, level, unit, strike, desiredDrop, allowPhase);
    }

    private static double scanVerticalAirColumn(LocalPlayer self, ClientLevel level, AABB unit,
                                                Vec3 strike, double desiredDrop, boolean allowPhase) {
        AABB strikeBox = unit.move(strike);
        if (!chunksAndBorderReady(level, strikeBox)) return 0.0;
        int minX = Mth.floor(strikeBox.minX + 1.0e-5);
        int maxX = Mth.floor(strikeBox.maxX - 1.0e-5);
        int minZ = Mth.floor(strikeBox.minZ + 1.0e-5);
        int maxZ = Mth.floor(strikeBox.maxZ - 1.0e-5);
        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();

        if (!allowPhase) {
            int startY = Mth.floor(strikeBox.maxY);
            int limitY = Math.min(level.getMaxY() + 64, Mth.ceil(strikeBox.maxY + desiredDrop));
            int highestClearHeadY = startY;
            outer:
            for (int y = startY; y <= limitY; y++) {
                if (y > level.getMaxY()) {
                    highestClearHeadY = y;
                    continue;
                }
                for (int x = minX; x <= maxX; x++) {
                    for (int z = minZ; z <= maxZ; z++) {
                        mpos.set(x, y, z);
                        BlockState bs = level.getBlockState(mpos);
                        if (!bs.isAir() && !bs.getCollisionShape(level, mpos).isEmpty()) {
                            break outer;
                        }
                    }
                }
                highestClearHeadY = y;
            }
            double maxDrop = Math.min(desiredDrop, Math.max(0.0, highestClearHeadY - strikeBox.maxY));
            return maxDrop < 2.0 ? 0.0 : Math.floor(maxDrop);
        }

        double lastReachableFootY = strike.y;
        int startFootY = Mth.floor(strike.y) + 1;
        int limitFootY = Math.min(level.getMaxY() + 64, Mth.ceil(strike.y + desiredDrop));
        for (int fy = startFootY; fy <= limitFootY; fy++) {
            double candFootY = fy + 0.05;
            if (candFootY - lastReachableFootY > 9.75) {
                break;
            }
            if (fy > level.getMaxY()) {
                lastReachableFootY = candFootY;
                continue;
            }
            if (!isLayerAirFast(level, mpos, minX, maxX, minZ, maxZ, fy)
                    || !isLayerAirFast(level, mpos, minX, maxX, minZ, maxZ, fy + 1)) {
                if (!level.noBlockCollision(self, unit.move(strike.x, candFootY, strike.z))) {
                    continue;
                }
            }
            lastReachableFootY = candFootY;
        }
        double maxDrop = Math.min(desiredDrop, Math.max(0.0, lastReachableFootY - strike.y));
        return maxDrop < 2.0 ? 0.0 : Math.floor(maxDrop);
    }

    private static boolean isLayerAirFast(ClientLevel level, BlockPos.MutableBlockPos mpos,
                                          int minX, int maxX, int minZ, int maxZ, int y) {
        if (y > level.getMaxY()) return true;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                mpos.set(x, y, z);
                if (!level.getBlockState(mpos).isAir()) return false;
            }
        }
        return true;
    }

    public static boolean canMoveCleanly(LocalPlayer self, ClientLevel level, AABB unit, Vec3 from, Vec3 to) {
        Vec3 delta = to.subtract(from);
        AABB startBox = unit.move(from);
        AABB endBox = unit.move(to);
        AABB swept = startBox.expandTowards(delta);
        if (!chunksAndBorderReady(level, swept)) return false;
        if (!level.noBlockCollision(self, swept)) {
            if (!level.noBlockCollision(self, endBox)) return false;
            Vec3 collided = Entity.collideBoundingBox(self, delta, startBox, level, List.of());
            return collided.subtract(delta).lengthSqr() < 1.0e-5;
        }
        return true;
    }

    public static boolean boxClear(LocalPlayer self, ClientLevel level, AABB box) {
        return chunksAndBorderReady(level, box) && level.noBlockCollision(self, box);
    }

    static boolean chunksAndBorderReady(ClientLevel level, AABB box) {
        if (!level.getWorldBorder().isWithinBounds(box)) return false;
        int minCX = SectionPos.blockToSectionCoord(Mth.floor(box.minX));
        int maxCX = SectionPos.blockToSectionCoord(Mth.floor(box.maxX));
        int minCZ = SectionPos.blockToSectionCoord(Mth.floor(box.minZ));
        int maxCZ = SectionPos.blockToSectionCoord(Mth.floor(box.maxZ));
        for (int cx = minCX; cx <= maxCX; cx++) {
            for (int cz = minCZ; cz <= maxCZ; cz++) {
                if (!level.hasChunk(cx, cz)) return false;
            }
        }
        return true;
    }

    public static Vec3 clampAim(Vec3 eye, AABB box) {
        if (box.contains(eye)) return box.getCenter();
        double ix = Math.min(0.06, box.getXsize() * 0.25);
        double iy = Math.min(0.06, box.getYsize() * 0.25);
        double iz = Math.min(0.06, box.getZsize() * 0.25);
        return new Vec3(
                Mth.clamp(eye.x, box.minX + ix, box.maxX - ix),
                Mth.clamp(eye.y, box.minY + iy, box.maxY - iy),
                Mth.clamp(eye.z, box.minZ + iz, box.maxZ - iz));
    }

    public static float[] calcAngles(Vec3 from, Vec3 to, float baseYaw, float lastPitch) {
        double dx = to.x - from.x;
        double dy = to.y - from.y;
        double dz = to.z - from.z;
        float rawYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float yaw = baseYaw + Mth.wrapDegrees(rawYaw - baseYaw);
        float pitch = Mth.clamp((float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))), -90.0f, 90.0f);
        if (yaw == baseYaw && pitch == lastPitch) {
            yaw += 1.0e-3f;
        }
        return new float[]{yaw, pitch};
    }

    public static Vec3 stepFlight(LocalPlayer self, Vec3 from, Vec3 goal, double maxStep) {
        ClientLevel level = (ClientLevel) self.level();
        AABB unit = self.getDimensions(Pose.STANDING).makeBoundingBox(Vec3.ZERO).inflate(0.08);
        Vec3 diff = goal.subtract(from);
        double len = diff.length();
        if (len < 1.0e-5) return Vec3.ZERO;

        Vec3 direct = len > maxStep ? diff.scale(maxStep / len) : diff;
        if (canMoveCleanly(self, level, unit, from, from.add(direct))) return direct;

        if (diff.y > 0.2) {
            Vec3 up = new Vec3(0.0, Math.min(maxStep, diff.y + 1.5), 0.0);
            if (canMoveCleanly(self, level, unit, from, from.add(up))) return up;
        }

        Vec3 horiz = new Vec3(diff.x, 0.0, diff.z);
        if (horiz.lengthSqr() > 1.0e-4) {
            double hLen = horiz.length();
            Vec3 hStep = hLen > maxStep ? horiz.scale(maxStep / hLen) : horiz;
            if (canMoveCleanly(self, level, unit, from, from.add(hStep))) return hStep;
            Vec3 dir = horiz.normalize();
            double[] degs = {45.0, -45.0, 90.0, -90.0};
            for (double deg : degs) {
                double rad = Math.toRadians(deg);
                Vec3 rot = new Vec3(dir.x * Math.cos(rad) - dir.z * Math.sin(rad), 0.0,
                        dir.x * Math.sin(rad) + dir.z * Math.cos(rad)).scale(Math.min(maxStep, Math.max(2.0, hLen)));
                if (canMoveCleanly(self, level, unit, from, from.add(rot))) return rot;
            }
        }

        Vec3 half = direct.scale(0.5);
        return canMoveCleanly(self, level, unit, from, from.add(half)) ? half : Vec3.ZERO;
    }
}
