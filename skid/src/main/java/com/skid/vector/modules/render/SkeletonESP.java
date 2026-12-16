package com.skid.vector.modules.render;

import com.skid.Skid;

import meteordevelopment.meteorclient.events.render.Render3DEvent;
import meteordevelopment.meteorclient.settings.BoolSetting;
import meteordevelopment.meteorclient.settings.ColorSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.config.Config;
import meteordevelopment.meteorclient.systems.modules.Categories;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.systems.modules.Modules;
import meteordevelopment.meteorclient.systems.modules.render.Freecam;
import meteordevelopment.meteorclient.utils.player.PlayerUtils;
import meteordevelopment.meteorclient.utils.player.Rotations;
import meteordevelopment.meteorclient.utils.render.color.Color;
import meteordevelopment.meteorclient.utils.render.color.SettingColor;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.option.Perspective;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public class SkeletonESP extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    // General

    private final Setting<SettingColor> playersColor = sgGeneral.add(new ColorSetting.Builder()
            .name("players-color")
            .description("The color of the skeleton of other players.")
            .defaultValue(new SettingColor(140, 245, 165))
            .build()
    );

    public final Setting<Boolean> distance = sgGeneral.add(new BoolSetting.Builder()
            .name("distance-colors")
            .description("Changes the color of skeletons depending on their distance to you.")
            .defaultValue(true)
            .build()
    );

    // Variables

    private Freecam freecam;

    // Constructor

    public SkeletonESP() {
        super(Skid.VISUAL, "vector-skeleton-esp", "Renders the skeleton of players.");
    }

    // Overrides

    @Override
    public void onActivate() {
        this.freecam = Modules.get().get(Freecam.class);
    }

    // Render 3D Event

    @EventHandler
    private void onRender(Render3DEvent event) {
        if (mc.world == null || freecam == null) return;

        float delta = event.tickDelta;

        for (Entity entity : mc.world.getEntities()) {
            if (!(entity instanceof AbstractClientPlayerEntity player)) continue;
            if (mc.options.getPerspective() == Perspective.FIRST_PERSON && !freecam.isActive() && mc.player == entity) continue;

            int rotationHoldTicks = Config.get().rotationHoldTicks.get();

            Color color = PlayerUtils.getPlayerColor((PlayerEntity) entity, playersColor.get());
            if (distance.get()) color = getColorFromDistance(entity);

            double x = MathHelper.lerp(delta, player.lastX, player.getX());
            double y = MathHelper.lerp(delta, player.lastY, player.getY());
            double z = MathHelper.lerp(delta, player.lastZ, player.getZ());

            float bodyYaw = MathHelper.lerpAngleDegrees(delta, player.lastYaw, player.bodyYaw);
            float headPitch = player.getPitch(delta);
            if (mc.player == entity && Rotations.rotationTimer < rotationHoldTicks) {
                bodyYaw = Rotations.serverYaw;
                headPitch = Rotations.serverPitch;
            }

            boolean sneaking = player.isSneaking();
            boolean swimming = player.isInSwimmingPose();
            boolean flying = player.isGliding();

            double yawRad = Math.toRadians(bodyYaw);
            // Forward vector (yaw 0 looks towards +Z), right vector
            double fwdX = -Math.sin(yawRad), fwdZ = Math.cos(yawRad);
            double rightX = -Math.cos(yawRad), rightZ = -Math.sin(yawRad);

            // Local-space helper: lx = right, ly = up, lz = forward
            SkeletonDrawer drawer = new SkeletonDrawer(event, x, y, z, rightX, rightZ, fwdX, fwdZ, color);
            double baseY = sneaking ? 0.6 : 0.7;
            double shoulderY = sneaking ? 1.05 : 1.35;
            double topY = sneaking ? 1.05 : 1.4;
            double baseZ = sneaking ? 0.23 : 0;
            if (swimming) baseY += 0.35;

            // Spine
            drawer.line(0, baseY, baseZ, 0, topY, 0);
            // Shoulders
            drawer.line(-0.37, shoulderY, 0, 0.37, shoulderY, 0);
            // Pelvis
            drawer.line(-0.15, baseY, baseZ, 0.15, baseY, baseZ);

            // Head (follows head pitch)
            double headLen = 0.18;
            double pitchRad = Math.toRadians(headPitch) + (swimming || flying ? Math.PI / 2 : 0);
            drawer.line(0, topY, 0, 0, topY + Math.cos(pitchRad) * headLen, -Math.sin(pitchRad) * headLen);

            // Legs
            drawer.line(0.15, baseY, baseZ, 0.15, 0.05, baseZ);
            drawer.line(-0.15, baseY, baseZ, -0.15, 0.05, baseZ);

            // Arms
            drawer.line(0.37, shoulderY, 0, 0.37, shoulderY - 0.55, 0);
            drawer.line(-0.37, shoulderY, 0, -0.37, shoulderY - 0.55, 0);
        }
    }

    private static class SkeletonDrawer {
        private final Render3DEvent event;
        private final double ox, oy, oz;
        private final double rightX, rightZ, fwdX, fwdZ;
        private final Color color;

        SkeletonDrawer(Render3DEvent event, double ox, double oy, double oz, double rightX, double rightZ, double fwdX, double fwdZ, Color color) {
            this.event = event;
            this.ox = ox;
            this.oy = oy;
            this.oz = oz;
            this.rightX = rightX;
            this.rightZ = rightZ;
            this.fwdX = fwdX;
            this.fwdZ = fwdZ;
            this.color = color;
        }

        void line(double x1, double y1, double z1, double x2, double y2, double z2) {
            event.renderer.line(
                    ox + rightX * x1 + fwdX * z1, oy + y1, oz + rightZ * x1 + fwdZ * z1,
                    ox + rightX * x2 + fwdX * z2, oy + y2, oz + rightZ * x2 + fwdZ * z2,
                    color
            );
        }
    }

    private Color getColorFromDistance(Entity entity) {
        Color color = new Color();

        double distance = mc.gameRenderer.getCamera().getCameraPos().distanceTo(new Vec3d(entity.getX(), entity.getY(), entity.getZ()));
        double percent = distance / 60;

        if (percent < 0 || percent > 1) {
            color.set(0, 255, 0, 255);
            return color;
        }

        int red;
        int green;

        if (percent < 0.5) {
            red = 255;
            green = (int) (255 * percent / 0.5);
        } else {
            green = 255;
            red = 255 - (int) (255 * (percent - 0.5) / 0.5);
        }

        color.set(red, green, 0, 255);

        return color;
    }
}
