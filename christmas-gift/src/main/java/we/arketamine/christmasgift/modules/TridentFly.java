package we.arketamine.christmasgift.modules;

import meteordevelopment.meteorclient.events.game.GameLeftEvent;
import meteordevelopment.meteorclient.events.packets.PacketEvent;
import meteordevelopment.meteorclient.settings.BoolSetting;
import meteordevelopment.meteorclient.settings.EnumSetting;
import meteordevelopment.meteorclient.settings.IntSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.orbit.EventHandler;
import meteordevelopment.orbit.EventPriority;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ServerboundPongPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import we.arketamine.christmasgift.ChristmasGiftCategories;
import we.arketamine.christmasgift.compat.McCompat;
import we.arketamine.christmasgift.mixin.ClientLevelAccessor;
import we.arketamine.christmasgift.util.HighwayDetector;

import java.util.ArrayDeque;

/**
 * Riptide trident + elytra flight module ported 1:1 from Arketamine.
 */
public class TridentFly extends Module {
    private static final int CHEST_MENU_SLOT = 6;
    private static final int OFFHAND_SWAP_BUTTON = 40;
    private static final int MIN_PUSH_TICKS = 3;
    private static final long MIN_PUSH_MS = 465L;
    private static final double DIP_VY = -0.06;
    private static final double DIP_COUNTS = -0.0325;
    private static final double DUE_TICKS = 40.0;
    private static final int NO_LIMIT = 720;
    private static final int MAX_HELD_PONGS = 256;
    private static final float[] PUSH_PITCHES = {0.0F, -1.0F, -2.0F, -3.0F, -5.0F, -10.0F, -15.0F, -20.0F, -30.0F};
    private static final float[] HIGHWAY_PUSH_PITCHES = {0.0F, -1.0F, 1.0F, -2.0F, 2.0F, -3.0F};
    private static final float[] OLD_TRIG = new float[65536];
    private static final ArrayDeque<ServerboundPongPacket> heldPongs = new ArrayDeque<>();
    private static Object pongHolder;
    private static long holdPongsUntilMs;
    private static boolean flushingPongs;
    private static TridentFly INSTANCE;

    static {
        for (int i = 0; i < OLD_TRIG.length; i++) {
            OLD_TRIG[i] = (float) Math.sin(i * Math.PI * 2.0 / 65536.0);
        }
    }

    private static float oldSin(float v) { return OLD_TRIG[(int) (v * 10430.378F) & 65535]; }
    private static float oldCos(float v) { return OLD_TRIG[(int) (v * 10430.378F + 16384.0F) & 65535]; }

    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgHighway = settings.createGroup("Highway");

    private final Setting<Boolean> autoTakeoff = sgGeneral.add(new BoolSetting.Builder()
            .name("auto-takeoff")
            .description("Automatically equips an elytra and takes off when toggled.")
            .defaultValue(true)
            .build());

    private final Setting<Integer> maxSpeed = sgGeneral.add(new IntSetting.Builder()
            .name("max-speed")
            .description("Maximum horizontal flight speed in blocks per second (720 = unlimited).")
            .defaultValue(80)
            .range(1, 720)
            .sliderRange(1, 720)
            .build());

    private final Setting<Boolean> hover = sgGeneral.add(new BoolSetting.Builder()
            .name("hover")
            .description("Holds position in place when no movement keys are pressed.")
            .defaultValue(true)
            .build());

    private final Setting<Boolean> highwayFly = sgHighway.add(new BoolSetting.Builder()
            .name("highway-fly")
            .description("Locks flight onto a highway axis and keeps elevation safely inside the tunnel.")
            .defaultValue(false)
            .build());

    private final Setting<HighwayDetector.Highway> highway = sgHighway.add(new EnumSetting.Builder<HighwayDetector.Highway>()
            .name("highway")
            .description("Target highway axis (AUTO detects paved obsidian/bedrock).")
            .defaultValue(HighwayDetector.Highway.AUTO)
            .visible(highwayFly::get)
            .build());

    private final Setting<Boolean> autoCenter = sgHighway.add(new BoolSetting.Builder()
            .name("auto-center")
            .description("Automatically steers back toward the center of the highway corridor.")
            .defaultValue(true)
            .visible(highwayFly::get)
            .build());

    private final Setting<Integer> tunnelHeight = sgHighway.add(new IntSetting.Builder()
            .name("tunnel-height")
            .description("Expected highway tunnel height in blocks.")
            .defaultValue(3)
            .range(2, 6)
            .sliderRange(2, 6)
            .visible(highwayFly::get)
            .build());

    private final double[] gv = new double[3];
    private final double[] gv2 = new double[3];

    private double target, lastSentY = Double.NaN, pushStrength = 3.0;
    private double tvx, tvy, tvz, pvx, pvy, pvz;
    private long lastPushMs, lastMoveSentMs, lastSureMs, groundNearSinceMs = -1L, windowStart;
    private int ticks, lastPushTick = -100, lastSetbackTick = -100, hoverDropTick = -100, recoverUntilTick = -100;
    private int airborneTicks, setbackStreak, sentDipRun, serverSlot, trackedServerSlot = -1, planCarpetY, climbing;
    private float realYaw, realPitch, lockedYaw, lockedPitch, plannedDirYaw, movementYaw, movementPitch;
    private float steeringYaw, steeringPitch, bestYaw, bestPitch;
    private float highwayYaw, activeSteerYaw;
    private double highwayOriginX, highwayOriginZ;
    private int highwayFloorY;
    private double corridorFloorTop, corridorRoofBottom, safeMinY, safeMaxY;
    private boolean highwayCorridorValid;
    private boolean pushNext, burstAfterTick, restoreAfterTick, hovering, planDirect, horizKeys, plannedUp;
    private boolean sentFloating = true, dipStarted, teleportAnswer, answerSending, sendingNested;
    private boolean steeringPhysics, steeringPacketPending;
    private volatile boolean setbackSeen;
    private Vec3 savedVelocity;
    private Hotbar items;

    public TridentFly() {
        super(ChristmasGiftCategories.MOVEMENT, "trident-fly", "Lets you fly with riptide tridents and an elytra.", "TridentFly");
        INSTANCE = this;
    }

    public static TridentFly getInstance() {
        return INSTANCE != null && INSTANCE.isActive() ? INSTANCE : null;
    }

    @Override
    public String getInfoString() {
        if (mc.player == null) return null;
        if (!mc.player.isFallFlying()) return autoTakeoff.get() ? "taking off" : "not gliding";
        String prefix = highwayFly.get() ? "hw " : "";
        return hovering ? prefix + "hover" : prefix + String.format("%.0f b/s", mc.player.getDeltaMovement().horizontalDistance() * 20.0);
    }

    private int selectedSlot() {
        return mc.player.getInventory().getSelectedSlot();
    }

    private int currentServerSlot() {
        return trackedServerSlot >= 0 ? trackedServerSlot : serverSlot;
    }

    private void holdSlot(int slot) {
        if (mc.getConnection() != null && slot >= 0 && slot != currentServerSlot()) {
            mc.getConnection().send(new ServerboundSetCarriedItemPacket(slot));
            serverSlot = slot;
            trackedServerSlot = slot;
        }
    }

    @Override
    public void onActivate() {
        ticks = airborneTicks = setbackStreak = 0;
        lastPushTick = lastSetbackTick = hoverDropTick = recoverUntilTick = -100;
        lastPushMs = 0L;
        pushNext = burstAfterTick = restoreAfterTick = hovering = setbackSeen = false;
        steeringPhysics = steeringPacketPending = highwayCorridorValid = false;
        target = mc.player == null ? 0.0 : Math.round(mc.player.getY()) + 0.03;
        if (mc.player != null) {
            serverSlot = selectedSlot();
            trackedServerSlot = serverSlot;
            movementYaw = mc.player.getYRot();
            movementPitch = mc.player.getXRot();
            activeSteerYaw = movementYaw;
            if (mc.level != null) {
                initHighwayState();
                if (highwayFly.get()) target = computeHighwayTargetY();
            }
        } else {
            trackedServerSlot = -1;
        }
        resetFloatTracker();
    }

    @Override
    public void onDeactivate() {
        if (mc.player != null) {
            if (restoreAfterTick || pushNext) holdSlot(selectedSlot());
            if (hovering && savedVelocity != null) mc.player.setDeltaMovement(savedVelocity);
        }
        pushNext = burstAfterTick = restoreAfterTick = hovering = false;
        steeringPhysics = steeringPacketPending = highwayCorridorValid = false;
        releasePongs(this);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    private void onGameLeft(GameLeftEvent event) {
        hoverDropTick = -100;
        trackedServerSlot = -1;
        hovering = steeringPhysics = steeringPacketPending = pushNext = burstAfterTick = restoreAfterTick = false;
        highwayCorridorValid = false;
        releasePongs(this);
    }

    public void onPlayerPreTick() {
        if (mc.player == null || mc.level == null || mc.getConnection() == null) return;
        ticks++;
        if (!sentFloating && System.currentTimeMillis() - lastMoveSentMs >= 100L) {
            markSure(lastMoveSentMs);
            dipStarted = false;
        }

        if (setbackSeen) {
            setbackSeen = false;
            setbackStreak = ticks - lastSetbackTick <= 60 ? setbackStreak + 1 : 1;
            lastSetbackTick = ticks;
            sentFloating = true;
            dipStarted = false;
            sentDipRun = 0;
            if (hovering) savedVelocity = mc.player.getDeltaMovement();
            if (pushNext) {
                pushNext = false;
                restoreAfterTick = true;
                movementYaw = mc.player.getYRot();
                movementPitch = mc.player.getXRot();
            }
            if (setbackStreak >= 3 && recoverUntilTick < ticks) recoverUntilTick = ticks + 40;
        }

        if (!pushNext && !burstAfterTick && !restoreAfterTick) {
            serverSlot = currentServerSlot() >= 0 ? currentServerSlot() : selectedSlot();
        }
        if (ticks < recoverUntilTick) {
            pushNext = burstAfterTick = false;
            holdSlot(selectedSlot());
            releasePongs(this);
            return;
        }

        if (!mc.player.isFallFlying()) {
            if (pushNext) restoreAfterTick = true;
            pushNext = hovering = false;
            movementYaw = mc.player.getYRot();
            movementPitch = mc.player.getXRot();
            target = Math.round(mc.player.getY()) + 0.03;
            if (autoTakeoff.get()) attemptTakeoff();
            return;
        }

        double y = mc.player.getY();
        double vy = mc.player.getDeltaMovement().y;
        boolean up = mc.options.keyJump.isDown();
        boolean down = mc.options.keyShift.isDown();
        int climb = up != down ? (up ? 1 : -1) : 0;
        boolean hwMode = highwayFly.get();
        if (hwMode) {
            updateHighwayCorridor();
            target = climb != 0 ? Mth.clamp(y, safeMinY, safeMaxY) : computeHighwayTargetY();
        } else {
            highwayCorridorValid = false;
            if (climb != 0) {
                target = y;
            } else if (climbing != 0) {
                target = vy > 0.0 ? Math.ceil(y + vy * vy / 0.12 - 0.03) + 0.03
                        : (vy < -0.1 ? Math.floor(y + 1.5 * vy + 0.03) + 0.03 : Math.floor(y + 0.5) + 0.03);
            }
        }

        climbing = climb;
        realYaw = mc.player.getYRot();
        realPitch = mc.player.getXRot();
        int side = (mc.options.keyRight.isDown() ? 1 : 0) - (mc.options.keyLeft.isDown() ? 1 : 0);
        int fwd = (mc.options.keyUp.isDown() ? 1 : 0) - (mc.options.keyDown.isDown() ? 1 : 0);
        boolean steer = hover.get();
        boolean keys;
        float steerYaw;
        boolean wasHovering = hovering;
        if (hwMode) {
            boolean blocked = isHighwayBlockedAhead();
            boolean braking = mc.options.keyDown.isDown();
            keys = !braking && !blocked;
            horizKeys = keys;
            hovering = steer && !keys && climb == 0;
            steerYaw = highwayYaw + computeHighwayYawCorrection() + side * 8.0F;
        } else {
            keys = side != 0 || fwd != 0;
            horizKeys = keys;
            float offset = steer ? (float) Math.toDegrees(Math.atan2(side, fwd)) : 0.0F;
            steerYaw = realYaw + offset;
            hovering = steer && !keys && climb == 0;
        }
        if (hovering && wasHovering && !pushNext && !burstAfterTick && antiFloatDue()) {
            hovering = false;
            hoverDropTick = ticks;
        }

        if (hovering) {
            movementYaw = realYaw;
            movementPitch = realPitch;
            if (!wasHovering) savedVelocity = mc.player.getDeltaMovement();
            if (pushNext) {
                pushNext = false;
                restoreAfterTick = true;
            }
        } else {
            activeSteerYaw = steerYaw;
            smartTick(y, steerYaw);
        }
    }

    private void attemptTakeoff() {
        if (!ensureElytraEquipped()) return;
        if (mc.player.onGround()) {
            airborneTicks = 0;
            mc.player.jumpFromGround();
        } else if (!mc.player.isInWater() && !mc.player.isInLava()
                && ++airborneTicks >= 2 && mc.player.tryToStartFallFlying()) {
            mc.getConnection().send(new ServerboundPlayerCommandPacket(
                    mc.player, ServerboundPlayerCommandPacket.Action.START_FALL_FLYING));
            target = highwayFly.get() ? computeHighwayTargetY() : mc.player.getY() + 30.0;
        }
    }

    private boolean ensureElytraEquipped() {
        if (mc.player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA)) return true;
        if (mc.gameMode == null || mc.player.containerMenu != mc.player.inventoryMenu) return false;

        int foundSlot = -1;
        boolean inOffhand = mc.player.getOffhandItem().is(Items.ELYTRA);
        if (!inOffhand) {
            for (int i = 0; i < 36; i++) {
                if (mc.player.getInventory().getItem(i).is(Items.ELYTRA)) {
                    foundSlot = i;
                    break;
                }
            }
            if (foundSlot < 0) return false;
        }

        int containerId = mc.player.containerMenu.containerId;
        if (inOffhand) {
            McCompat.swapSlot(mc.gameMode, containerId, CHEST_MENU_SLOT, OFFHAND_SWAP_BUTTON, mc.player);
        } else if (foundSlot < 9) {
            McCompat.swapSlot(mc.gameMode, containerId, CHEST_MENU_SLOT, foundSlot, mc.player);
        } else {
            McCompat.pickupSlot(mc.gameMode, containerId, foundSlot, 0, mc.player);
            McCompat.pickupSlot(mc.gameMode, containerId, CHEST_MENU_SLOT, 0, mc.player);
            McCompat.pickupSlot(mc.gameMode, containerId, foundSlot, 0, mc.player);
        }
        return mc.player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    private void onPacketReceive(PacketEvent.Receive event) {
        if (event.packet instanceof ClientboundPlayerPositionPacket) {
            setbackSeen = true;
        }
    }

    /**
     * Wire-level send cancellation check matching Arketamine's {@code MixinClientConnection} order.
     */
    public static boolean onWireSendCheck(Packet<?> packet) {
        if (packet instanceof ServerboundPongPacket pong) {
            synchronized (heldPongs) {
                if (isHoldingPongs()) {
                    if (heldPongs.size() >= MAX_HELD_PONGS) {
                        releasePongsStatic(pongHolder);
                        return false;
                    }
                    heldPongs.addLast(pong);
                    return true;
                }
            }
        }
        TridentFly m = getInstance();
        Minecraft client = Minecraft.getInstance();
        if (m == null || client.player == null || !client.isSameThread()) return false;
        if (m.steeringPacketPending && packet instanceof ServerboundMovePlayerPacket) {
            return false;
        }
        if (packet instanceof ServerboundAcceptTeleportationPacket) {
            m.releasePongs(m);
            m.teleportAnswer = true;
        } else if (m.teleportAnswer && packet instanceof ServerboundMovePlayerPacket move && move.hasPosition()) {
            m.teleportAnswer = false;
            m.answerSending = true;
            return false;
        }

        if (m.hovering && !m.burstAfterTick && packet instanceof ServerboundMovePlayerPacket move) {
            if (move.hasPosition()) {
                m.sendNested(new ServerboundMovePlayerPacket.Rot(
                        move.getYRot(m.realYaw), move.getXRot(m.realPitch), move.isOnGround(), move.horizontalCollision()));
            }
            return true;
        } else if (packet instanceof ServerboundUseItemPacket || packet instanceof ServerboundUseItemOnPacket) {
            long now = System.currentTimeMillis();
            if (now - m.windowStart >= 300L) m.windowStart = now;
        }
        return false;
    }

    /**
     * Wire-level in-place replacement of steering {@link ServerboundMovePlayerPacket} packets.
     */
    public static Packet<?> replaceSteeringPacket(Packet<?> packet) {
        TridentFly m = getInstance();
        if (m == null || Minecraft.getInstance().player == null) return packet;
        if (m.steeringPacketPending && packet instanceof ServerboundMovePlayerPacket move) {
            m.steeringPacketPending = false;
            return move.hasPosition()
                    ? new ServerboundMovePlayerPacket.PosRot(move.getX(0.0), move.getY(0.0), move.getZ(0.0),
                            m.steeringYaw, m.steeringPitch, move.isOnGround(), move.horizontalCollision())
                    : new ServerboundMovePlayerPacket.Rot(m.steeringYaw, m.steeringPitch,
                            move.isOnGround(), move.horizontalCollision());
        }
        return packet;
    }

    /**
     * Wire-level post-send callback matching Arketamine's {@code MixinClientConnection}.
     */
    public static void onWirePacketSent(Packet<?> packet) {
        TridentFly m = getInstance();
        if (m == null || Minecraft.getInstance().player == null) return;
        if (packet instanceof ServerboundSetCarriedItemPacket carry) {
            m.trackedServerSlot = carry.getSlot();
            return;
        }
        if (packet instanceof ServerboundMovePlayerPacket move) {
            m.handleSentMove(move);
        }
    }

    private void handleSentMove(ServerboundMovePlayerPacket packet) {
        if (answerSending) {
            answerSending = false;
            if (packet.hasPosition()) lastSentY = packet.getY(lastSentY);
        } else {
            trackSentMove(packet);
        }
    }

    private void sendNested(Packet<?> packet) {
        if (sendingNested || mc.getConnection() == null) return;
        sendingNested = true;
        try {
            mc.getConnection().send(packet);
        } finally {
            sendingNested = false;
        }
    }

    private static void holdPongsFor(Object owner, long durationMs) {
        synchronized (heldPongs) {
            pongHolder = owner;
            holdPongsUntilMs = Math.max(holdPongsUntilMs, System.currentTimeMillis() + durationMs);
        }
    }

    private void releasePongs(Object owner) {
        releasePongsStatic(owner);
    }

    private static void releasePongsStatic(Object owner) {
        ArrayDeque<ServerboundPongPacket> toFlush = null;
        synchronized (heldPongs) {
            if (pongHolder != owner && owner != null) return;
            pongHolder = null;
            holdPongsUntilMs = 0L;
            if (flushingPongs) return;
            if (!heldPongs.isEmpty()) {
                flushingPongs = true;
                toFlush = new ArrayDeque<>(heldPongs);
                heldPongs.clear();
            }
        }
        if (toFlush == null) return;
        final ArrayDeque<ServerboundPongPacket> flushBatch = toFlush;
        Minecraft client = Minecraft.getInstance();
        Runnable flushTask = () -> {
            try {
                var con = client.getConnection();
                while (!flushBatch.isEmpty()) {
                    ServerboundPongPacket pong = flushBatch.pollFirst();
                    if (con != null && con.getConnection().isConnected()) con.send(pong);
                }
            } finally {
                synchronized (heldPongs) {
                    flushingPongs = false;
                }
            }
        };
        if (client.isSameThread()) flushTask.run();
        else client.execute(flushTask);
    }

    private static boolean isHoldingPongs() {
        synchronized (heldPongs) {
            if (pongHolder == null) return false;
            if (System.currentTimeMillis() < holdPongsUntilMs) return true;
            releasePongsStatic(pongHolder);
            return false;
        }
    }

    public void onPlayerPostTick() {
        if (mc.player == null) return;
        if (hovering && savedVelocity != null) mc.player.setDeltaMovement(savedVelocity);
        if (restoreAfterTick) {
            restoreAfterTick = false;
            holdSlot(selectedSlot());
            releasePongs(this);
        }
        if (!burstAfterTick) return;
        burstAfterTick = false;
        if (setbackSeen) return;

        tvx = pvx;
        tvy = pvy;
        tvz = pvz;
        Vec3 v = mc.player.getDeltaMovement();
        pushStrength = riptideBoost() / 20.0;
        bestPush(v.x, v.y, v.z, plannedUp, mc.player.getY(), activeSteerYaw);
        lockedYaw = plannedDirYaw + Mth.wrapDegrees(bestYaw - plannedDirYaw);
        lockedPitch = bestPitch;
        double after = glideStep(v.add(pushVector(lockedYaw, lockedPitch, pushStrength)), lockedYaw, lockedPitch).horizontalDistance();
        if (underCap(after) && planColumn(mc.player.getY()) && levelLookClear() && paperWindowOk(0L)) {
            sendBurst();
            pushNext = true;
        }
    }

    public boolean handleHoverTravel() {
        if (!hovering || mc.player == null) return false;
        mc.player.setDeltaMovement(Vec3.ZERO);
        mc.player.resetFallDistance();
        mc.player.fallDistance = 0.0F;
        return true;
    }

    public boolean beginSteeringTravel() {
        if (mc.player == null || hovering || !mc.player.isFallFlying()) return false;
        steeringYaw = movementYaw;
        steeringPitch = movementPitch;
        realYaw = mc.player.getYRot();
        realPitch = mc.player.getXRot();
        mc.player.setYRot(steeringYaw);
        mc.player.setXRot(steeringPitch);
        steeringPhysics = true;
        return true;
    }

    public void endSteeringTravel() {
        if (!steeringPhysics || mc.player == null) return;
        mc.player.setYRot(realYaw);
        mc.player.setXRot(realPitch);
        steeringPhysics = false;
        steeringPacketPending = true;
    }

    private void smartTick(double y, float steerYaw) {
        Vec3 m = mc.player.getDeltaMovement();
        pushStrength = riptideBoost() / 20.0;
        double s = m.horizontalDistance() + (horizKeys ? pushStrength : 0.0);
        double rad = Math.toRadians(steerYaw);
        tvx = -Math.sin(rad) * s;
        tvz = Math.cos(rad) * s;
        tvy = vyStar(y);
        if (pushNext) {
            pushNext = false;
            push(lockedYaw, lockedPitch);
            restoreAfterTick = true;
            movementYaw = lockedYaw;
            movementPitch = lockedPitch;
            return;
        }

        float yaw = steerYaw;
        float pitch = pitchFor(m.x, m.y, m.z, yaw, tvy);
        if (pushReady(50L)) {
            boolean up = pushPathClear(m, yaw, -15.0F);
            glide(m.x, m.y, m.z, yaw, 90.0F, gv2);
            double ldx = gv2[0], ldy = gv2[1], ldz = gv2[2];
            double nextY = y + ldy;
            double pushCost = bestPush(ldx, ldy, ldz, up, nextY, steerYaw);
            if (pushCost < Double.MAX_VALUE) {
                glide(ldx + pushX(bestYaw, bestPitch), ldy + pushY(bestPitch), ldz + pushZ(bestYaw, bestPitch), bestYaw, bestPitch, gv);
                if (!underCap(Math.hypot(gv[0], gv[2]))) pushCost = Double.MAX_VALUE;
            }
            glide(m.x, m.y, m.z, yaw, pitch, gv);
            double g1x = gv[0], g1y = gv[1], g1z = gv[2];
            float yaw2 = glideYaw(g1x, g1z);
            glide(g1x, g1y, g1z, yaw2, pitchFor(g1x, g1y, g1z, yaw2, tvy), gv);
            double waitCost = cost(gv[0], gv[1], gv[2], true);
            boolean safeDiveY = !highwayFly.get() || !highwayCorridorValid
                    || (nextY >= safeMinY && nextY <= safeMaxY);
            if (pushCost < waitCost) {
                if (safeDiveY && planColumn(nextY) && paperWindowOk(60L)) {
                    pitch = 90.0F;
                    plannedUp = up;
                    plannedDirYaw = yaw;
                    pvx = tvx;
                    pvy = climbing == 0 ? vyStar(nextY) : tvy;
                    pvz = tvz;
                    burstAfterTick = true;
                } else {
                    float seek = bandSeekPitch(m, y, yaw);
                    if (!Float.isNaN(seek)) pitch = seek;
                }
            }
        }

        if (!burstAfterTick && climbing == 0 && Math.abs(target - y) < 0.1 && inWaterBand(y) && pushReady(100L)
                && m.horizontalDistance() * 0.98 + pushStrength <= speedCap() + 1.0E-6) {
            pitch = pitchFor(m.x, m.y, m.z, yaw, (target - y + 0.0784) / 1.98);
        }
        if (!burstAfterTick && antiFloatDue() && (!highwayFly.get() || !highwayCorridorValid || y > safeMinY + 0.15)) {
            pitch = pitchFor(m.x, m.y, m.z, yaw, DIP_VY);
        }
        movementYaw = yaw + (ticks % 2 == 0 ? 0.001F : -0.001F);
        movementPitch = pitch;
    }

    private boolean planColumn(double y) {
        double over = y - Math.floor(y - 1.889);
        if (over < 1.895 || over >= 2.09 || !offhandSafe()) return false;
        Hotbar found = findItems();
        if (found == null) return false;

        int px = Mth.floor(mc.player.getX());
        int pz = Mth.floor(mc.player.getZ());
        int carpetY = Mth.floor(y - 1.889);
        if (carpetY + 1 > mc.level.getMaxY()) return false;
        if (!mc.level.getBlockState(new BlockPos(px, carpetY + 1, pz)).isAir()) return false;

        BlockPos carpetPos = new BlockPos(px, carpetY, pz);
        var carpetCell = mc.level.getBlockState(carpetPos);
        items = found;
        planCarpetY = carpetY;
        planDirect = !carpetCell.isAir();
        return planDirect
                ? carpetCell.isFaceSturdy(mc.level, carpetPos, Direction.UP)
                        && carpetCell.getBlock().defaultBlockState().isCollisionShapeFullBlock(mc.level, BlockPos.ZERO)
                : found.block >= 0;
    }

    private boolean offhandSafe() {
        ItemStack offhand = mc.player.getOffhandItem();
        return offhand.isEmpty() || offhand.is(Items.TOTEM_OF_UNDYING);
    }

    private int nextSequence() {
        try (var prediction = ((ClientLevelAccessor) mc.level).tridentfly$getBlockStatePredictionHandler().startPredicting()) {
            return prediction.currentSequence();
        }
    }

    private void sendOffhandSwap() {
        mc.getConnection().send(new ServerboundPlayerActionPacket(
                ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND, BlockPos.ZERO, Direction.DOWN, 0));
    }

    private void sendInventoryResync(int hotbarSlot) {
        if (hotbarSlot < 0 || hotbarSlot > 8 || mc.player.isSprinting()
                || mc.player.containerMenu != mc.player.inventoryMenu) return;
        mc.player.inventoryMenu.incrementStateId();
        McCompat.swapSlot(mc.gameMode, 0, 36 + hotbarSlot, hotbarSlot, mc.player);
    }

    private void sendBurst() {
        var con = mc.getConnection();
        if (con == null || items == null || !offhandSafe()) return;
        int px = Mth.floor(mc.player.getX());
        int pz = Mth.floor(mc.player.getZ());
        int oldServerSlot = currentServerSlot();
        holdPongsFor(this, 1000L);
        boolean placedPad = false;
        if (!planDirect && items.block >= 0) {
            holdSlot(items.block);
            sendOffhandSwap();
            con.send(new ServerboundUseItemOnPacket(InteractionHand.MAIN_HAND, topOf(px, planCarpetY, pz), nextSequence()));
            sendOffhandSwap();
            placedPad = true;
        }
        holdSlot(items.bucket);
        sendOffhandSwap();
        con.send(new ServerboundUseItemPacket(InteractionHand.MAIN_HAND, nextSequence(),
                placedPad ? movementYaw : lockedYaw, 90.0F));
        sendOffhandSwap();
        sendInventoryResync(items.bucket);
        if (oldServerSlot == items.trident) holdSlot(items.trident == 0 ? 1 : 0);
        holdSlot(items.trident);
    }

    private static BlockHitResult topOf(int x, int y, int z) {
        return new BlockHitResult(new Vec3(x + 0.5, y + 1.0, z + 0.5), Direction.UP, new BlockPos(x, y, z), false);
    }

    private void push(float yaw, float pitch) {
        var con = mc.getConnection();
        if (con == null || items == null) return;
        if (items.useItem >= 0) {
            holdSlot(items.useItem);
            con.send(new ServerboundUseItemPacket(InteractionHand.MAIN_HAND, nextSequence(), yaw, pitch));
            holdSlot(items.trident);
        }
        con.send(new ServerboundPlayerActionPacket(
                ServerboundPlayerActionPacket.Action.RELEASE_USE_ITEM, BlockPos.ZERO, Direction.DOWN, 0));

        float strength = EnchantmentHelper.getTridentSpinAttackStrength(mc.player.getInventory().getItem(items.trident), mc.player);
        float yawRad = yaw * ((float) Math.PI / 180.0F);
        float pitchRad = pitch * ((float) Math.PI / 180.0F);
        float cos = oldCos(pitchRad);
        float x = -oldSin(yawRad) * cos;
        float y = -oldSin(pitchRad);
        float z = oldCos(yawRad) * cos;
        float mult = strength / (float) Math.sqrt(x * x + y * y + z * z);
        mc.player.push(x * mult, mc.player.verticalCollision ? 0.0 : y * mult, z * mult);
        lastPushTick = ticks;
        lastPushMs = System.currentTimeMillis();
    }

    private double riptideBoost() {
        int slot = items != null ? items.trident : pickTrident();
        if (slot < 0) return 60.0;
        float level = EnchantmentHelper.getTridentSpinAttackStrength(mc.player.getInventory().getItem(slot), mc.player);
        return level > 0.0F ? level * 20.0F : 60.0;
    }

    private int pickTrident() {
        int best = -1;
        float bestLevel = 0.0F;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getItem(i);
            if (!stack.is(Items.TRIDENT)) continue;
            float level = EnchantmentHelper.getTridentSpinAttackStrength(stack, mc.player);
            if (level > bestLevel) {
                bestLevel = level;
                best = i;
            }
        }
        return best;
    }

    private boolean fakeBlockItem(ItemStack stack) {
        return stack.getItem() instanceof BlockItem item && !stack.is(Items.WATER_BUCKET)
                && item.getBlock().defaultBlockState().isCollisionShapeFullBlock(mc.level, BlockPos.ZERO);
    }

    private Hotbar findItems() {
        int trident = pickTrident();
        int bucket = -1, useItem = -1, block = -1;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getItem(i);
            if (stack.is(Items.TRIDENT)) continue;
            if (stack.is(Items.WATER_BUCKET)) {
                bucket = i;
            } else if (useItem >= 0 || !stack.is(Items.SPYGLASS) && !stack.is(Items.SHIELD) && !stack.is(Items.GOAT_HORN)) {
                if (block < 0 && fakeBlockItem(stack)) block = i;
            } else {
                useItem = i;
            }
        }
        return trident < 0 || bucket < 0 ? null : new Hotbar(trident, bucket, useItem, block);
    }

    private void markSure(long ms) {
        if (ms > lastSureMs) lastSureMs = ms;
    }

    private double ticksSinceSure(long now) {
        return (now - lastSureMs) / 50.0;
    }

    private void resetFloatTracker() {
        long now = System.currentTimeMillis();
        sentFloating = true;
        dipStarted = false;
        sentDipRun = 0;
        lastSentY = Double.NaN;
        lastMoveSentMs = lastSureMs = now;
        groundNearSinceMs = -1L;
    }

    private void trackSentMove(ServerboundMovePlayerPacket packet) {
        long now = System.currentTimeMillis();
        boolean due = sentFloating && ticksSinceSure(now) >= DUE_TICKS;
        double dy = 0.0;
        if (packet.hasPosition()) {
            double y = packet.getY(lastSentY);
            if (!Double.isNaN(lastSentY)) dy = y - lastSentY;
            lastSentY = y;
        }

        double x = packet.getX(mc.player.getX());
        double y = Double.isNaN(lastSentY) ? mc.player.getY() : lastSentY;
        double z = packet.getZ(mc.player.getZ());
        if (!(dy < DIP_COUNTS) && !realBlocksAround(x, y, z)) {
            if (!sentFloating && now - lastMoveSentMs >= 100L) markSure(lastMoveSentMs);
            sentDipRun = 0;
            sentFloating = true;
            dipStarted = false;
        } else {
            sentDipRun++;
            if (sentDipRun == 1 && due) dipStarted = true;
            if (sentDipRun >= 2) {
                markSure(now);
                dipStarted = false;
            }
            sentFloating = false;
        }

        if (realGroundWithin(x, y, z, 1.5)) {
            if (groundNearSinceMs < 0L) groundNearSinceMs = now;
            else if (now - groundNearSinceMs >= 1600L) markSure(now - 1600L);
        } else {
            groundNearSinceMs = -1L;
        }
        lastMoveSentMs = now;
    }

    private boolean realBlocksAround(double x, double y, double z) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int bx = Mth.floor(x - 0.3625); bx <= Mth.floor(x + 0.3625); bx++) {
            for (int by = Mth.floor(y - 0.6125); by <= Mth.floor(y + 1.8625); by++) {
                for (int bz = Mth.floor(z - 0.3625); bz <= Mth.floor(z + 0.3625); bz++) {
                    if (!mc.level.getBlockState(pos.set(bx, by, bz)).isAir()) return true;
                }
            }
        }
        return false;
    }

    private boolean realGroundWithin(double x, double y, double z, double depth) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int bx = Mth.floor(x - 0.3); bx <= Mth.floor(x + 0.3); bx++) {
            for (int bz = Mth.floor(z - 0.3); bz <= Mth.floor(z + 0.3); bz++) {
                for (int by = Mth.floor(y); by >= Mth.floor(y - depth - 1.0); by--) {
                    pos.set(bx, by, bz);
                    var state = mc.level.getBlockState(pos);
                    if (state.isAir()) continue;
                    var shape = state.getCollisionShape(mc.level, pos);
                    if (shape.isEmpty()) continue;
                    double top = by + shape.max(Direction.Axis.Y);
                    if (top <= y + 1.0E-6 && top >= y - depth) return true;
                }
            }
        }
        return false;
    }

    private boolean antiFloatDue() {
        long now = System.currentTimeMillis();
        return sentFloating ? ticksSinceSure(now) >= DUE_TICKS
                : dipStarted && sentDipRun == 1 && now - lastMoveSentMs < 100L;
    }

    private boolean pushReady(long leadMs) {
        return ticks - lastPushTick >= MIN_PUSH_TICKS
                && System.currentTimeMillis() - lastPushMs >= MIN_PUSH_MS - leadMs
                && ticks - lastSetbackTick > (setbackStreak >= 3 ? 40 : 3)
                && ticks != hoverDropTick
                && chunksAhead();
    }

    private boolean chunksAhead() {
        if (mc.player == null || mc.level == null) return false;
        Vec3 v = mc.player.getDeltaMovement();
        double len = v.horizontalDistance();
        double ahead = Mth.clamp(len * 16.0, 24.0, 48.0);
        if (!chunkLoadedAt(mc.player.getX(), mc.player.getZ())) return false;
        if (len <= 0.001) return true;
        double ux = v.x / len, uz = v.z / len;
        return chunkLoadedAt(mc.player.getX() + ux * ahead * 0.5, mc.player.getZ() + uz * ahead * 0.5)
                && chunkLoadedAt(mc.player.getX() + ux * ahead, mc.player.getZ() + uz * ahead);
    }

    private boolean chunkLoadedAt(double x, double z) {
        return mc.level.getChunkSource().hasChunk(Mth.floor(x) >> 4, Mth.floor(z) >> 4);
    }

    private double speedCap() {
        return maxSpeed.get() >= NO_LIMIT ? Double.POSITIVE_INFINITY : maxSpeed.get() / 20.0;
    }

    private boolean underCap(double hs) {
        return hs <= speedCap() + 1.0E-6;
    }

    private boolean paperWindowOk(long aheadMs) {
        long since = System.currentTimeMillis() + aheadMs - windowStart;
        return since < 220L || since >= 420L;
    }

    private static boolean inWaterBand(double y) {
        double over = y - Math.floor(y - 1.889);
        return over >= 1.895 && over < 2.09;
    }

    private boolean levelLookClear() {
        Vec3 eye = mc.player.getEyePosition();
        Vec3 end = eye.add(Vec3.directionFromRotation(lockedPitch, lockedYaw).scale(6.0));
        var hit = mc.level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
        return hit.getType() == HitResult.Type.MISS;
    }

    private double vyStar(double y) {
        if (highwayFly.get() && highwayCorridorValid) {
            double maxUp = Math.max(0.0, (safeMaxY - y) * 0.45);
            double maxDown = Math.max(0.0, (y - safeMinY) * 0.45);
            double desired = climbing > 0 ? 0.28 : (climbing < 0 ? -0.28 : Mth.clamp((target - y) * 0.45, -0.28, 0.28));
            return Mth.clamp(desired, -maxDown, maxUp);
        }
        if (climbing > 0) return 0.6;
        if (climbing < 0) return -0.8;
        double e = target - y;
        return e >= 0.0 ? Math.min(0.6, Math.min(Math.sqrt(0.12 * e), 0.5 * e))
                : -Math.min(0.8, Math.min(Math.sqrt(0.5 * -e), 0.5 * -e));
    }

    private double cost(double vx, double vy, double vz, boolean vertical) {
        double sp = Math.hypot(tvx, tvz);
        double ex = tvx - vx, ez = tvz - vz;
        double along, across;
        if (sp > 1.0E-9) {
            double ux = tvx / sp, uz = tvz / sp;
            along = ex * ux + ez * uz;
            across = -ex * uz + ez * ux;
        } else {
            along = Math.hypot(ex, ez);
            across = 0.0;
        }
        double slow = Math.max(0.0, 1.5 - Math.hypot(vx, vz));
        double c = 4.0 * across * across + (along > 0.0 ? 1.5 * along * along : 0.0) + 50.0 * slow * slow;
        return vertical ? c + 4.0 * (tvy - vy) * (tvy - vy) : c;
    }

    private float glideYaw(double vx, double vz) {
        double hs = Math.hypot(vx, vz);
        double floor = hs * 0.96;
        float best = 0.0F;
        double bestCost = Double.MAX_VALUE;
        for (int pass = 0; pass < 2; pass++) {
            float from = pass == 0 ? 0.0F : best - 1.0F;
            float step = pass == 0 ? 1.0F : 0.05F;
            int count = pass == 0 ? 360 : 41;
            for (int i = 0; i < count; i++) {
                float yaw = from + i * step;
                double r = Math.toRadians(yaw);
                double nx = 0.99 * (0.9 * vx + 0.1 * hs * -Math.sin(r));
                double nz = 0.99 * (0.9 * vz + 0.1 * hs * Math.cos(r));
                if (Math.hypot(nx, nz) < floor - 1.0E-9) continue;
                double c = cost(nx, 0.0, nz, false);
                if (c < bestCost) {
                    bestCost = c;
                    best = yaw;
                }
            }
        }
        return best;
    }

    private float pitchFor(double vx, double vy, double vz, float yaw, double want) {
        boolean guardCorridor = highwayFly.get() && highwayCorridorValid && mc.player != null;
        double curY = guardCorridor ? mc.player.getY() : 0.0;
        int steps = guardCorridor ? 280 : 600;
        float minPitch = guardCorridor ? -35.0F : -60.0F;
        float best = 0.0F;
        double bestErr = Double.MAX_VALUE;
        for (int i = 0; i <= steps; i++) {
            float pitch = minPitch + i * 0.25F;
            glide(vx, vy, vz, yaw, pitch, gv2);
            double err = (gv2[1] - want) * (gv2[1] - want) + 1.0E-7 * Math.abs(pitch);
            if (guardCorridor) {
                double y1 = curY + gv2[1];
                if (y1 < safeMinY) {
                    err += 1000.0 + (safeMinY - y1) * 100.0;
                } else if (y1 > safeMaxY) {
                    err += 1000.0 + (y1 - safeMaxY) * 100.0;
                }
            }
            if (err < bestErr) {
                bestErr = err;
                best = pitch;
            }
        }
        return best;
    }

    private double bestPush(double vx, double vy, double vz, boolean up, double baseY, float steerYaw) {
        boolean hwGuard = highwayFly.get() && highwayCorridorValid;
        float[] pitches = hwGuard ? HIGHWAY_PUSH_PITCHES : PUSH_PITCHES;
        double bestCost = Double.MAX_VALUE;
        for (float pitch : pitches) {
            if (!hwGuard && pitch < -3.0F && !up) continue;
            for (int pass = 0; pass < 2; pass++) {
                if (pass == 1 && pitch != bestPitch) break;
                float from = pass == 0 ? (hwGuard ? steerYaw - 15.0F : 0.0F) : bestYaw - 1.0F;
                float step = pass == 0 ? 1.0F : 0.1F;
                int count = pass == 0 ? (hwGuard ? 31 : 360) : 21;
                for (int i = 0; i < count; i++) {
                    float yaw = from + i * step;
                    glide(vx + pushX(yaw, pitch), vy + pushY(pitch), vz + pushZ(yaw, pitch), yaw, pitch, gv2);
                    if (gv2[1] < -0.8) continue;
                    if (hwGuard) {
                        double y1 = baseY + gv2[1];
                        if (y1 < safeMinY || y1 > safeMaxY) continue;
                        glide(gv2[0], gv2[1], gv2[2], yaw, 0.0F, gv);
                        double y2 = y1 + gv[1];
                        if (y2 < safeMinY - 0.05 || y2 > safeMaxY + 0.05) continue;
                    }
                    double c = cost(gv2[0], gv2[1], gv2[2], true);
                    if (c < bestCost) {
                        bestCost = c;
                        bestYaw = yaw;
                        bestPitch = pitch;
                    }
                }
            }
        }
        return bestCost;
    }

    private double pushX(float yaw, float pitch) {
        return -Math.sin(Math.toRadians(yaw)) * Math.cos(Math.toRadians(pitch)) * pushStrength;
    }

    private double pushY(float pitch) {
        return -Math.sin(Math.toRadians(pitch)) * pushStrength;
    }

    private double pushZ(float yaw, float pitch) {
        return Math.cos(Math.toRadians(yaw)) * Math.cos(Math.toRadians(pitch)) * pushStrength;
    }

    private float bandSeekPitch(Vec3 m, double y, float yaw) {
        if (highwayFly.get() && highwayCorridorValid) {
            double clampedY2 = Mth.clamp(corridorFloorTop + 0.995, safeMinY, safeMaxY);
            double want = (clampedY2 - y + 0.0784) / 1.98;
            float pitch = pitchFor(m.x, m.y, m.z, yaw, want);
            glide(m.x, m.y, m.z, yaw, pitch, gv2);
            return Math.abs(gv2[1] - want) < 0.04 ? pitch : Float.NaN;
        }
        float best = Float.NaN;
        double bestOff = Double.MAX_VALUE;
        for (int k = Mth.floor(y) - 3; k <= Mth.floor(y) + 4; k++) {
            double want = (k + 0.995 - y + 0.0784) / 1.98;
            if (Math.abs(want - tvy) >= bestOff) continue;
            float pitch = pitchFor(m.x, m.y, m.z, yaw, want);
            glide(m.x, m.y, m.z, yaw, pitch, gv2);
            if (Math.abs(gv2[1] - want) < 0.04) {
                bestOff = Math.abs(want - tvy);
                best = pitch;
            }
        }
        return best;
    }

    private void initHighwayState() {
        highwayFloorY = detectFloorY();
        HighwayDetector.Highway choice = highway.get();
        if (choice == HighwayDetector.Highway.AUTO) {
            HighwayDetector.Highway detected = HighwayDetector.detect(mc, 20, highwayFloorY + 1);
            highwayYaw = detected != HighwayDetector.Highway.NONE
                    ? detected.yaw
                    : HighwayDetector.nearestAxisYaw(mc.player.getYRot());
        } else if (choice.isAxis()) {
            highwayYaw = choice.yaw;
        } else {
            highwayYaw = HighwayDetector.nearestAxisYaw(mc.player.getYRot());
        }
        highwayOriginX = mc.player.getX();
        highwayOriginZ = mc.player.getZ();
        if (highwayFly.get()) {
            updateHighwayCorridor();
        }
    }

    private int detectFloorY() {
        int feetY = Mth.floor(mc.player.getY());
        int px = Mth.floor(mc.player.getX());
        int pz = Mth.floor(mc.player.getZ());
        for (int dy = 1; dy <= 6; dy++) {
            BlockPos check = new BlockPos(px, feetY - dy, pz);
            if (!mc.level.getBlockState(check).getCollisionShape(mc.level, check).isEmpty()) {
                return check.getY();
            }
        }
        return feetY - 1;
    }

    private void updateHighwayCorridor() {
        if (mc.player == null || mc.level == null) {
            highwayCorridorValid = false;
            return;
        }
        double rad = Math.toRadians(highwayYaw);
        double dirX = -Math.sin(rad);
        double dirZ = Math.cos(rad);
        int baseX = Mth.floor(mc.player.getX());
        int baseZ = Mth.floor(mc.player.getZ());

        int floorY = Integer.MIN_VALUE;
        for (int ahead : new int[]{0, 2}) {
            int cx = Mth.floor(mc.player.getX() + dirX * ahead);
            int cz = Mth.floor(mc.player.getZ() + dirZ * ahead);
            for (int y = highwayFloorY + 2; y >= highwayFloorY - 2; y--) {
                BlockPos pos = new BlockPos(cx, y, cz);
                if (!mc.level.getBlockState(pos).getCollisionShape(mc.level, pos).isEmpty()) {
                    floorY = Math.max(floorY, y);
                    break;
                }
            }
        }
        if (floorY != Integer.MIN_VALUE && Math.abs(floorY - highwayFloorY) <= 2) {
            highwayFloorY = floorY;
        }

        corridorFloorTop = highwayFloorY + 1.0;
        int minRoofY = Integer.MAX_VALUE;
        int maxProbeRoof = highwayFloorY + tunnelHeight.get() + 1;
        for (int ahead = 0; ahead <= 3; ahead++) {
            int cx = ahead == 0 ? baseX : Mth.floor(mc.player.getX() + dirX * ahead);
            int cz = ahead == 0 ? baseZ : Mth.floor(mc.player.getZ() + dirZ * ahead);
            for (int y = highwayFloorY + 2; y <= maxProbeRoof; y++) {
                BlockPos pos = new BlockPos(cx, y, cz);
                if (!mc.level.getBlockState(pos).getCollisionShape(mc.level, pos).isEmpty()) {
                    minRoofY = Math.min(minRoofY, y);
                    break;
                }
            }
        }

        double maxCorridorRoof = corridorFloorTop + tunnelHeight.get();
        corridorRoofBottom = minRoofY == Integer.MAX_VALUE ? maxCorridorRoof : Math.min(minRoofY, maxCorridorRoof);
        safeMinY = corridorFloorTop + 0.25;
        safeMaxY = Math.max(safeMinY + 0.25, corridorRoofBottom - 0.6 - 0.20);
        highwayCorridorValid = true;
    }

    private double computeHighwayTargetY() {
        if (!highwayCorridorValid) return mc.player.getY();
        return Mth.clamp(corridorFloorTop + 0.99, safeMinY, safeMaxY);
    }

    private float computeHighwayYawCorrection() {
        if (!autoCenter.get() || mc.player == null || mc.level == null) return 0.0F;
        double rad = Math.toRadians(highwayYaw);
        double dirX = -Math.sin(rad);
        double dirZ = Math.cos(rad);
        double rightX = -dirZ;
        double rightZ = dirX;

        int probeY = Mth.floor(corridorFloorTop) + 1;
        double leftWallDist = probeWallDistance(-rightX, -rightZ, probeY);
        double rightWallDist = probeWallDistance(rightX, rightZ, probeY);

        double px = mc.player.getX();
        double pz = mc.player.getZ();
        double latErr;
        if (leftWallDist > 0.0 && rightWallDist > 0.0 && (leftWallDist + rightWallDist) <= 10.0) {
            latErr = (rightWallDist - leftWallDist) * 0.5;
            highwayOriginX = px + rightX * latErr;
            highwayOriginZ = pz + rightZ * latErr;
        } else {
            latErr = (highwayOriginX - px) * rightX + (highwayOriginZ - pz) * rightZ;
        }

        Vec3 v = mc.player.getDeltaMovement();
        double vLat = v.x * rightX + v.z * rightZ;
        if (Math.abs(latErr) < 0.06 && Math.abs(vLat) < 0.02) return 0.0F;
        return Mth.clamp((float) (latErr * 18.0 - vLat * 22.0), -18.0F, 18.0F);
    }

    private double probeWallDistance(double unitX, double unitZ, int y) {
        double px = mc.player.getX();
        double pz = mc.player.getZ();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (double d = 0.5; d <= 6.0; d += 0.25) {
            pos.set(Mth.floor(px + unitX * d), y, Mth.floor(pz + unitZ * d));
            if (!mc.level.getBlockState(pos).getCollisionShape(mc.level, pos).isEmpty()) {
                return d;
            }
        }
        return -1.0;
    }

    private boolean isHighwayBlockedAhead() {
        if (mc.player == null || mc.level == null) return false;
        double rad = Math.toRadians(highwayYaw);
        double dirX = -Math.sin(rad);
        double dirZ = Math.cos(rad);
        int baseY = Mth.floor(corridorFloorTop);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int step = 1; step <= 3; step++) {
            int cx = Mth.floor(mc.player.getX() + dirX * step);
            int cz = Mth.floor(mc.player.getZ() + dirZ * step);
            for (int dy = 0; dy <= 1; dy++) {
                pos.set(cx, baseY + dy, cz);
                if (!mc.level.getBlockState(pos).getCollisionShape(mc.level, pos).isEmpty()) {
                    return true;
                }
            }
        }
        return false;
    }

    private static void glide(double vx, double vy, double vz, float yaw, float pitch, double[] out) {
        double pr = Math.toRadians(pitch);
        double yr = Math.toRadians(yaw);
        double lx = -Math.sin(yr) * Math.cos(pr);
        double lz = Math.cos(yr) * Math.cos(pr);
        double hl = Math.sqrt(lx * lx + lz * lz);
        double hs = Math.sqrt(vx * vx + vz * vz);
        double cp = Math.cos(pr) * Math.cos(pr);
        vy += 0.08 * (-1.0 + cp * 0.75);
        if (vy < 0.0 && hl > 0.0) {
            double d = vy * -0.1 * cp;
            vx += lx * d / hl;
            vy += d;
            vz += lz * d / hl;
        }
        if (pr < 0.0 && hl > 0.0) {
            double d = hs * -Math.sin(pr) * 0.04;
            vx -= lx * d / hl;
            vy += d * 3.2;
            vz -= lz * d / hl;
        }
        if (hl > 0.0) {
            vx += (lx / hl * hs - vx) * 0.1;
            vz += (lz / hl * hs - vz) * 0.1;
        }
        out[0] = vx * 0.99;
        out[1] = vy * 0.98;
        out[2] = vz * 0.99;
    }

    private static Vec3 glideStep(Vec3 v, float yaw, float pitch) {
        double pr = Math.toRadians(pitch);
        Vec3 look = Vec3.directionFromRotation(pitch, yaw);
        double hl = Math.sqrt(look.x * look.x + look.z * look.z);
        double hs = v.horizontalDistance();
        double cp = Math.cos(pr);
        cp = cp * cp * Math.min(1.0, look.length() / 0.4);
        v = v.add(0.0, 0.08 * (-1.0 + cp * 0.75), 0.0);
        if (v.y < 0.0 && hl > 0.0) {
            double d = v.y * -0.1 * cp;
            v = v.add(look.x * d / hl, d, look.z * d / hl);
        }
        if (pr < 0.0 && hl > 0.0) {
            double d = hs * -Math.sin(pr) * 0.04;
            v = v.add(-look.x * d / hl, d * 3.2, -look.z * d / hl);
        }
        if (hl > 0.0) v = v.add((look.x / hl * hs - v.x) * 0.1, 0.0, (look.z / hl * hs - v.z) * 0.1);
        return v.multiply(0.99, 0.98, 0.99);
    }

    private boolean pushPathClear(Vec3 v, float yaw, float pitch) {
        Vec3 after = v.add(pushVector(yaw, pitch, riptideBoost() / 20.0));
        double len = after.length();
        if (len < 0.001) return true;
        Vec3 dir = after.scale(1.0 / len);
        var box = mc.player.getBoundingBox();
        double cx = (box.minX + box.maxX) / 2.0;
        double cz = (box.minZ + box.maxZ) / 2.0;
        for (double fy : new double[]{box.minY + 0.05, box.maxY - 0.05}) {
            Vec3 from = new Vec3(cx, fy, cz);
            var hit = mc.level.clip(new ClipContext(from, from.add(dir.scale(len * 20.0 + 4.0)),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
            if (hit.getType() != HitResult.Type.MISS) return false;
        }
        return true;
    }

    private static Vec3 pushVector(float yaw, float pitch, double strength) {
        double y = Math.toRadians(yaw);
        double p = Math.toRadians(pitch);
        return new Vec3(-Math.sin(y) * Math.cos(p), -Math.sin(p), Math.cos(y) * Math.cos(p)).scale(strength);
    }

    private record Hotbar(int trident, int bucket, int useItem, int block) {}
}
