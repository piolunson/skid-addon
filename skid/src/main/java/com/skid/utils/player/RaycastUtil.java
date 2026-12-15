package com.skid.utils.player;

import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import static meteordevelopment.meteorclient.MeteorClient.mc;

public class RaycastUtil {

    public static HitResult rayCast(final double reach, final float[] angles)
    {
        final double eyeHeight = mc.player.getStandingEyeHeight();
        final Vec3d eyes = new Vec3d(mc.player.getX(), mc.player.getY() + eyeHeight, mc.player.getZ());
        return rayCast(reach, eyes, angles);
    }

    public static HitResult rayCast(final double reach, Vec3d position, final float[] angles)
    {
        // learn to give me real rotations
        if (Float.isNaN(angles[0]) || Float.isNaN(angles[1])) return null;

        final Vec3d rotationVector = RotationUtil.getRotationVector(angles[1], angles[0]);
        return mc.world.raycast(new RaycastContext(
            position,
            position.add(rotationVector.x * reach, rotationVector.y * reach, rotationVector.z * reach),
            RaycastContext.ShapeType.COLLIDER,
            RaycastContext.FluidHandling.NONE,
            mc.player));
    }

}
