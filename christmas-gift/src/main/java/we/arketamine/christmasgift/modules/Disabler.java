package we.arketamine.christmasgift.modules;

import meteordevelopment.meteorclient.events.game.GameLeftEvent;
import meteordevelopment.meteorclient.events.packets.PacketEvent;
import meteordevelopment.meteorclient.settings.BoolSetting;
import meteordevelopment.meteorclient.settings.DoubleSetting;
import meteordevelopment.meteorclient.settings.IntSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.systems.modules.Modules;
import meteordevelopment.meteorclient.systems.modules.world.Timer;
import meteordevelopment.orbit.EventHandler;
import meteordevelopment.orbit.EventPriority;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundBlockChangedAckPacket;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundLoginPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundRespawnPacket;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import we.arketamine.christmasgift.ChristmasGiftAddon;
import we.arketamine.christmasgift.ChristmasGiftCategories;
import we.arketamine.christmasgift.compat.McCompat;
import we.arketamine.christmasgift.mixin.ClientInputAccessor;
import we.arketamine.christmasgift.mixin.ClientLevelAccessor;
import we.arketamine.christmasgift.mixin.EntityRotationAccessor;
import we.arketamine.christmasgift.mixin.MultiPlayerGameModeInvoker;
import we.arketamine.christmasgift.modules.mace.MaceFlightController;
import we.arketamine.christmasgift.util.ChunkLoadAhead;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Edge-riptide flight disabler ported from Arketamine EdgeFlyModule for Meteor Client 26.3.
 */
public class Disabler extends Module {
    private enum Phase {
        WAIT,
        AIM_PAD,
        SETUP_PAD,
        CLIMB_PAD,
        AIM_WATER,
        SETUP_WATER,
        SETTLE,
        SHIELD,
        TRIGGER,
        FLY,
        LOST
    }

    private static final float TRIGGER_YAW = -1.0e30f;
    private static final int SHIELD_TICKS = 5;
    private static final int BLOCK_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final double UNLOADED_TIMER_SPEED = 0.4;
    private static Disabler INSTANCE;

    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgFlight = settings.createGroup("Flight");

    private final Setting<Double> speed = sgGeneral.add(new DoubleSetting.Builder()
            .name("speed")
            .description("Horizontal flight speed per tick.")
            .defaultValue(4.0)
            .range(0.1, 12.0)
            .sliderRange(0.1, 12.0)
            .build());

    private final Setting<Double> verticalSpeed = sgGeneral.add(new DoubleSetting.Builder()
            .name("vertical-speed")
            .description("Vertical flight speed per tick.")
            .defaultValue(2.0)
            .range(0.1, 12.0)
            .sliderRange(0.1, 12.0)
            .build());

    private final Setting<Boolean> autoMove = sgGeneral.add(new BoolSetting.Builder()
            .name("auto-move")
            .description("Automatically walks onto a nearby east/south edge.")
            .defaultValue(true)
            .build());

    private final Setting<Boolean> autoSetup = sgGeneral.add(new BoolSetting.Builder()
            .name("auto-setup")
            .description("Automatically builds a temporary setup pad and ghost water.")
            .defaultValue(true)
            .build());

    private final Setting<Boolean> hideSetup = sgGeneral.add(new BoolSetting.Builder()
            .name("hide-setup")
            .description("Renders setup pad blocks locally as barriers.")
            .defaultValue(true)
            .visible(autoSetup::get)
            .build());

    private final Setting<Boolean> antiKick = sgGeneral.add(new BoolSetting.Builder()
            .name("anti-kick")
            .description("Sends tiny downward pulses to prevent vanilla floating kicks.")
            .defaultValue(true)
            .build());

    private final Setting<Integer> antiKickDelay = sgGeneral.add(new IntSetting.Builder()
            .name("anti-kick-delay")
            .description("Ticks between downward anti-kick pulses.")
            .defaultValue(40)
            .range(1, 60)
            .sliderRange(1, 60)
            .visible(antiKick::get)
            .build());

    private final Setting<Boolean> cancelOnSetback = sgGeneral.add(new BoolSetting.Builder()
            .name("cancel-on-setback")
            .description("Disarms Disabler when the server sends a position correction.")
            .defaultValue(true)
            .build());

    private final Setting<Boolean> debug = sgGeneral.add(new BoolSetting.Builder()
            .name("debug")
            .description("Logs Disabler phase transitions.")
            .defaultValue(false)
            .build());

    private final Setting<Boolean> slowForUnloadedChunks = sgFlight.add(new BoolSetting.Builder()
            .name("slow-for-unloaded")
            .description("Temporarily slows client timer when flying toward unloaded chunks.")
            .defaultValue(true)
            .build());

    private final Setting<Double> chunkLookAhead = sgFlight.add(new DoubleSetting.Builder()
            .name("chunk-look-ahead")
            .description("Look-ahead distance for unloaded chunk detection.")
            .defaultValue(64.0)
            .range(16.0, 128.0)
            .sliderRange(16.0, 128.0)
            .visible(slowForUnloadedChunks::get)
            .build());

    private final Map<BlockPos, BlockState> sessionOriginalBlocks = new LinkedHashMap<>();
    private final Map<BlockPos, BlockState> sessionGhostBlocks = new LinkedHashMap<>();
    private final Set<BlockPos> sessionGhostWater = new HashSet<>();

    private ClientLevel boundLevel;
    private Phase phase = Phase.WAIT;
    private LocalPlayer player;
    private boolean holdingHotbar;
    private int trackedServerSlot = -1;
    private boolean timerSlowing;
    private Vec3 anchor = Vec3.ZERO;
    private int shieldSlot = -1;
    private int tridentSlot = -1;
    private int frame;
    private int phaseStartFrame;
    private int shieldFrame;
    private int floatingTicks;
    private boolean nativeMovement;
    private boolean sentMovement;
    private boolean exclusiveMovement;
    private boolean ownPacket;
    private boolean shieldUsing;
    private boolean restoreLook;
    private boolean waitSneakRelease;
    private boolean triggerPacketSent;
    private boolean releaseAfterFlightMovement;
    private boolean releaseOnNextTick;
    private ServerboundMovePlayerPacket permittedMovement;
    private String state;

    private BlockPos padPos;
    private BlockPos waterPos;
    private float padAimYaw;
    private float padAimPitch;
    private float waterAimYaw;
    private float waterAimPitch;
    private Runnable queuedStagePreBurst;
    private Runnable queuedStagePostBurst;
    private Vec3 externalMove;
    private boolean hasExternalMove;

    private boolean steerActive;
    private float steerYaw;
    private float steerPitch;
    private boolean steerHasPitch;
    private boolean steerForward;
    private boolean steerJump;
    private boolean steerShift;

    public Disabler() {
        super(ChristmasGiftCategories.MOVEMENT, "disabler", "Edge-riptide flight disabler.", "EdgeFly");
        INSTANCE = this;
    }

    public static Disabler getInstance() {
        return INSTANCE != null && INSTANCE.isActive() ? INSTANCE : null;
    }

    public static boolean isModuleEnabled() {
        return getInstance() != null;
    }

    public static boolean isActivelyFlying() {
        Disabler m = getInstance();
        return m != null && m.phase == Phase.FLY && !m.holdingHotbar;
    }

    public static String currentStatus() {
        Disabler m = getInstance();
        return m == null ? null : m.getInfoString();
    }

    public static double configuredSpeed() {
        Disabler m = getInstance();
        return m == null ? 4.0 : m.speed.get();
    }

    public static void submitAutoMaceMove(double dx, double dy, double dz) {
        Disabler m = getInstance();
        if (m == null || m.phase != Phase.FLY) return;
        m.externalMove = new Vec3(dx, dy, dz);
        m.hasExternalMove = true;
    }

    public static void onPlayerPreTickStatic() {
        Disabler m = getInstance();
        if (m != null) m.onPlayerPreTick();
    }

    public static void onMovementPreStatic() {
        Disabler m = getInstance();
        if (m != null) m.onMovementPre();
    }

    public static void onMovementPostStatic() {
        Disabler m = getInstance();
        if (m != null) m.onMovementPost();
    }

    public static void applyInputStatic(LocalPlayer p) {
        Disabler m = getInstance();
        if (m == null || p == null) return;
        p.input.keyPresses = m.applyInput(p.input.keyPresses);
        if (m.suppressesSprint()) {
            p.setSprinting(false);
        }
    }

    public static boolean handleTravelStatic() {
        Disabler m = getInstance();
        return m != null && m.handleTravel();
    }

    public static boolean isSteeringStatic() {
        Disabler m = getInstance();
        return m != null && m.steerActive;
    }

    public static float getSteerYawStatic() {
        Disabler m = getInstance();
        return m != null ? m.steerYaw : 0.0f;
    }

    public static float getSteerPitchStatic(float fallback) {
        Disabler m = getInstance();
        return m != null && m.steerHasPitch ? m.steerPitch : fallback;
    }

    public static void onPacketReceivePostStatic(Packet<?> packet) {
        Disabler m = getInstance();
        if (m != null) m.onPacketReceivePost(packet);
    }

    private boolean nullCheck() {
        return mc.player == null || mc.level == null;
    }

    public boolean suppressesSprint() {
        return isActive() && phase != Phase.LOST;
    }

    @Override
    public void onActivate() {
        resetRunState();
        if (!nullCheck()) {
            if (mc.level != boundLevel) {
                clearSessionGhosts();
                boundLevel = mc.level;
            }
            player = mc.player;
            trackedServerSlot = player.getInventory().getSelectedSlot();
        }
    }

    @Override
    public void onDeactivate() {
        resetRunState();
    }

    @Override
    public String getInfoString() {
        return state;
    }

    private void onPlayerPreTick() {
        queuedStagePreBurst = null;
        queuedStagePostBurst = null;
        if (nullCheck()) return;
        if (mc.level != boundLevel) {
            clearSessionGhosts();
            resetRunState();
            boundLevel = mc.level;
            player = mc.player;
        }
        if (player != mc.player) {
            resetRunState();
            player = mc.player;
        }

        nativeMovement = sentMovement = triggerPacketSent = false;
        permittedMovement = null;
        if (releaseOnNextTick) {
            releaseHold();
            releaseOnNextTick = false;
        }
        exclusiveMovement = phase == Phase.SHIELD || phase == Phase.TRIGGER;
        frame++;

        if (waitSneakRelease && mc.options != null && !mc.options.keyShift.isDown()) {
            waitSneakRelease = false;
        }
        if (phase == Phase.SHIELD && shieldUsing && !player.isUsingItem()) {
            player.startUsingItem(InteractionHand.MAIN_HAND);
        }
        if (phase == Phase.SHIELD && (frame < shieldFrame + 1 || frame > shieldFrame + SHIELD_TICKS || !holdingHotbar)) {
            lose("Preparation interrupted");
            return;
        }
        if (phase == Phase.FLY) {
            stopSteer();
            if (mc.player.isDeadOrDying() || mc.player.isPassenger()
                    || mc.player.isFallFlying() || mc.player.getAbilities().flying) {
                lose("Interrupted");
                return;
            }
            updateUnloadedChunkSlowdown();
            return;
        }
        releaseTimerSlowdown();
        if (phase == Phase.LOST || phase == Phase.TRIGGER || phase == Phase.SHIELD) {
            return;
        }

        String itemBlocker = checkRequiredGear();
        if (itemBlocker != null) {
            stopSteer();
            status(itemBlocker);
            return;
        }

        switch (phase) {
            case WAIT -> tickWait();
            case AIM_PAD -> tickAimPad();
            case SETUP_PAD -> tickSetupPad();
            case CLIMB_PAD -> tickClimbPad();
            case AIM_WATER -> tickAimWater();
            case SETUP_WATER -> tickSetupWater();
            case SETTLE -> tickSettle();
            default -> {}
        }
    }

    private void tickWait() {
        if (player.isSprinting()) player.setSprinting(false);
        if (player.onGround() && player.verticalCollision && supported() && eastOrSouthOverhangReady() && wet()) {
            enterPhase(Phase.SETTLE);
            steerHold(player.getYRot(), player.getXRot(), false, true);
            status("Stabilizing");
            return;
        }

        if (!autoMove.get() && !autoSetup.get()) {
            stopSteer();
            if (!player.onGround() || !supported()) status("Stand on ground");
            else if (!eastOrSouthOverhangReady()) status("Sneak on east/south edge");
            else if (!wet()) status("Need water or rain");
            return;
        }

        if (!player.onGround() || !supported()) {
            stopSteer();
            status("Stand on ground");
            return;
        }

        BlockPos currentFoot = BlockPos.containing(player.getX(), player.getY() - 0.05, player.getZ());
        if (autoMove.get() && isEastDropBlock(currentFoot) && (wetAtEastEdgeOf(currentFoot) || canPlaceWaterEastOf(currentFoot))) {
            padPos = currentFoot.immutable();
            waterPos = mc.level.getBlockState(padPos.east()).isAir() ? padPos.east() : null;
            enterPhase(Phase.CLIMB_PAD);
            tickClimbPad();
            return;
        }

        if (autoSetup.get()) {
            BlockPos candidatePad = findSetupPadSite();
            if (candidatePad != null) {
                padPos = candidatePad;
                waterPos = padPos.east();
                BlockPos support = padPos.below();
                BlockPos sacSupport = findAdjacentGroundSupport(support, padPos);
                if (sacSupport != null) {
                    Vec3 eye = new Vec3(player.getX(), player.getY() + (player.isShiftKeyDown() ? 1.27 : 1.62), player.getZ());
                    Vec3 hit1 = new Vec3(support.getX() + 0.5, support.getY() + 1.0, support.getZ() + 0.5);
                    Vec3 shared = sharedAim(eye, support, sacSupport, hit1);
                    float[] angles = lookAngles(eye, shared);
                    padAimYaw = angles[0];
                    padAimPitch = angles[1];
                    enterPhase(Phase.AIM_PAD);
                    steerHold(padAimYaw, padAimPitch, true, player.isShiftKeyDown());
                    status("Aiming pad");
                    return;
                }
            }
        }

        stopSteer();
        status(wet() ? "Need east/south edge or blocks" : "Need blocks + water bucket (or rain)");
    }

    private void tickAimPad() {
        if (!player.onGround() || padPos == null || new AABB(padPos).intersects(player.getBoundingBox())) {
            if (padPos != null && new AABB(padPos).intersects(player.getBoundingBox())) {
                Vec3 away = new Vec3(player.getX() - (padPos.getX() + 0.5), 0, player.getZ() - (padPos.getZ() + 0.5));
                float awayYaw = away.lengthSqr() > 1.0e-4
                        ? (float) (Math.toDegrees(Math.atan2(away.z, away.x)) - 90.0)
                        : 0.0f;
                steerMove(awayYaw, true, false, true);
                phaseStartFrame = frame;
                status("Stepping clear of pad");
                return;
            }
            enterPhase(Phase.WAIT);
            return;
        }
        BlockPos support = padPos.below();
        BlockPos sacSupport = findAdjacentGroundSupport(support, padPos);
        if (sacSupport == null) {
            enterPhase(Phase.WAIT);
            return;
        }
        boolean keepSneak = player.isShiftKeyDown();
        Vec3 eye = new Vec3(player.getX(), player.getY() + (keepSneak ? 1.27 : 1.62), player.getZ());
        Vec3 hit1 = new Vec3(support.getX() + 0.5, support.getY() + 1.0, support.getZ() + 0.5);
        Vec3 shared = sharedAim(eye, support, sacSupport, hit1);
        float[] angles = lookAngles(eye, shared);
        padAimYaw = angles[0];
        padAimPitch = angles[1];
        steerHold(padAimYaw, padAimPitch, true, keepSneak);
        if (frame - phaseStartFrame >= 2 && player.getDeltaMovement().horizontalDistanceSqr() < 1.0e-6) {
            enterPhase(Phase.SETUP_PAD);
            status("Placing edge pad");
        }
    }

    private void tickSetupPad() {
        int blockSlot = findSolidBlockSlot();
        if (blockSlot < 0 || padPos == null) {
            lose("Need >= 2 full blocks in hotbar");
            return;
        }
        BlockPos support = padPos.below();
        BlockPos sacSupport = findAdjacentGroundSupport(support, padPos);
        if (sacSupport == null) {
            lose("No adjacent ground for setup");
            return;
        }

        boolean keepSneak = player.isShiftKeyDown();
        Vec3 hit1 = new Vec3(support.getX() + 0.5, support.getY() + 1.0, support.getZ() + 0.5);
        Vec3 hit2 = new Vec3(sacSupport.getX() + 0.5, sacSupport.getY() + 1.0, sacSupport.getZ() + 0.5);
        steerHold(padAimYaw + 0.15f, padAimPitch, true, keepSneak);

        ItemStack blockStack = player.getInventory().getItem(blockSlot);
        BlockState realState = ((BlockItem) blockStack.getItem()).getBlock().defaultBlockState();
        int seq = nextSequence();
        applySessionGhostBlock(padPos, realState);

        final int useSlot = blockSlot;
        final BlockHitResult bhr1 = new BlockHitResult(hit1, Direction.UP, support.immutable(), false);
        final BlockHitResult bhr2 = new BlockHitResult(hit2, Direction.UP, sacSupport.immutable(), false);
        final int prevSlot = currentServerSlot();

        queuedStagePreBurst = () -> {
            if (prevSlot != useSlot) sendOwn(new ServerboundSetCarriedItemPacket(useSlot));
            sendOffhandSwap();
            sendOwn(new ServerboundUseItemOnPacket(InteractionHand.MAIN_HAND, bhr1, seq));
            sendOwn(new ServerboundUseItemOnPacket(InteractionHand.MAIN_HAND, bhr2, seq));
        };
        queuedStagePostBurst = () -> {
            sendOffhandSwap();
            if (prevSlot != useSlot && prevSlot >= 0) sendOwn(new ServerboundSetCarriedItemPacket(prevSlot));
            sendInventoryResync(useSlot);
        };

        enterPhase(Phase.CLIMB_PAD);
        status("Placed edge pad");
    }

    private void tickClimbPad() {
        if (padPos == null || frame - phaseStartFrame > 80) {
            lose("Could not reach edge pad");
            return;
        }
        double topY = padPos.getY() + 1.0;
        if (player.getY() < topY - 0.05) {
            Vec3 center = new Vec3(padPos.getX() + 0.5, topY, padPos.getZ() + 0.5);
            double dist = Math.hypot(center.x - player.getX(), center.z - player.getZ());
            float yaw = (float) (Math.toDegrees(Math.atan2(center.z - player.getZ(), center.x - player.getX())) - 90.0);
            boolean jump = player.onGround() && dist <= 1.25;
            steerMove(yaw, true, jump, false);
            status("Stepping onto pad");
            return;
        }

        double zStart = padPos.getZ() + 0.35;
        double zErr = zStart - player.getZ();
        if (Math.abs(zErr) > 0.12) {
            float zYaw = zErr > 0 ? 0.0f : 180.0f;
            steerMove(zYaw, true, false, true);
            status("Centering on pad");
            return;
        }

        double targetEdgeX = padPos.getX() + 1.255;
        if (player.getX() < targetEdgeX || !eastOverhangReadyForPad()) {
            steerMove(-90.0f, true, false, true);
            status("Sliding to east edge");
            return;
        }

        if (wet()) {
            enterPhase(Phase.SETTLE);
            steerHold(0.5f, player.getXRot(), false, true);
            status("Stabilizing");
            return;
        }

        int waterBucketSlot = findWaterBucketSlot();
        if (waterBucketSlot >= 0 && waterPos != null && isSolidSupport(waterPos.below())) {
            BlockHitResult sacBhr = findSacrificialHitForWater(waterPos);
            if (sacBhr == null) {
                lose("No ground for water confirm");
                return;
            }
            Vec3 eye = new Vec3(player.getX(), player.getY() + 1.27, player.getZ());
            Vec3 waterAimPoint = computeWaterAndSacSharedAim(eye, waterPos.below(), sacBhr.getBlockPos());
            float[] angles = lookAngles(eye, waterAimPoint);
            waterAimYaw = angles[0];
            waterAimPitch = angles[1];
            enterPhase(Phase.AIM_WATER);
            steerHold(waterAimYaw, waterAimPitch, true, true);
            status("Aiming water");
            return;
        }

        lose("Need water bucket or rain");
    }

    private void tickAimWater() {
        if (!player.onGround() || !eastOverhangReadyForPad()) {
            enterPhase(Phase.CLIMB_PAD);
            return;
        }
        BlockHitResult sacBhr = findSacrificialHitForWater(waterPos);
        if (sacBhr == null) {
            lose("No ground for water confirm");
            return;
        }
        Vec3 eye = new Vec3(player.getX(), player.getY() + 1.27, player.getZ());
        Vec3 waterAimPoint = computeWaterAndSacSharedAim(eye, waterPos.below(), sacBhr.getBlockPos());
        float[] angles = lookAngles(eye, waterAimPoint);
        waterAimYaw = angles[0];
        waterAimPitch = angles[1];
        steerHold(waterAimYaw, waterAimPitch, true, true);
        if (frame - phaseStartFrame >= 2 && player.getDeltaMovement().horizontalDistanceSqr() < 1.0e-6) {
            enterPhase(Phase.SETUP_WATER);
            status("Placing ghost water");
        }
    }

    private void tickSetupWater() {
        int waterSlot = findWaterBucketSlot();
        int blockSlot = findSolidBlockSlot();
        if (waterSlot < 0 || blockSlot < 0 || waterPos == null) {
            lose("Need water bucket + blocks in hotbar");
            return;
        }
        BlockHitResult sacBhr = findSacrificialHitForWater(waterPos);
        if (sacBhr == null) {
            lose("No ground for water confirm");
            return;
        }

        steerHold(waterAimYaw + 0.15f, waterAimPitch, true, true);
        int seq0 = nextSequence();
        int seq = nextSequence();
        sessionGhostWater.add(waterPos.immutable());

        final int primerSlot = tridentSlot >= 0 ? tridentSlot : shieldSlot;
        final int prevSlot = currentServerSlot();
        final float aimYaw = waterAimYaw + 0.15f;
        final float aimPitch = waterAimPitch;

        queuedStagePreBurst = () -> {
            if (primerSlot >= 0) {
                if (currentServerSlot() != primerSlot) sendOwn(new ServerboundSetCarriedItemPacket(primerSlot));
                sendOffhandSwap();
                sendOwn(new ServerboundUseItemOnPacket(InteractionHand.MAIN_HAND, sacBhr, seq0));
                sendOffhandSwap();
            }

            sendOwn(new ServerboundSetCarriedItemPacket(waterSlot));
            sendOffhandSwap();
            sendOwn(new ServerboundUseItemPacket(InteractionHand.MAIN_HAND, seq, aimYaw, aimPitch));
            sendOffhandSwap();

            if (blockSlot != waterSlot) {
                sendOwn(new ServerboundSetCarriedItemPacket(blockSlot));
            } else {
                int alt = (waterSlot + 1) % 9;
                sendOwn(new ServerboundSetCarriedItemPacket(alt));
                sendOwn(new ServerboundSetCarriedItemPacket(blockSlot));
            }
            sendOffhandSwap();
            sendOwn(new ServerboundUseItemOnPacket(InteractionHand.MAIN_HAND, sacBhr, seq));
        };
        queuedStagePostBurst = () -> {
            sendOffhandSwap();
            if (prevSlot >= 0) {
                sendOwn(new ServerboundSetCarriedItemPacket(prevSlot));
            }
            sendInventoryResync(waterSlot);
        };

        enterPhase(Phase.SETTLE);
        steerYaw = 0.5f;
        status("Stabilizing");
    }

    private void tickSettle() {
        steerHold(0.5f, player.getXRot(), false, true);
        if (!player.onGround() || !supported() || !eastOrSouthOverhangReady()) {
            if (padPos != null && autoMove.get()) {
                enterPhase(Phase.CLIMB_PAD);
                return;
            }
            lose("Moved off edge");
            return;
        }
        if (!wet()) {
            lose("Need water or rain");
            return;
        }
        boolean stationary = player.isShiftKeyDown()
                && player.getDeltaMovement().horizontalDistanceSqr() < 1.0e-7
                && frame - phaseStartFrame >= 2;
        if (!stationary) {
            status("Stabilizing");
            return;
        }
        startShieldPreparation(0.5f);
    }

    private Input applyInput(Input input) {
        if (!isActive() || player == null || mc.player != player) return input;
        if (steerActive && (phase == Phase.AIM_PAD || phase == Phase.SETUP_PAD || phase == Phase.CLIMB_PAD
                || phase == Phase.AIM_WATER || phase == Phase.SETUP_WATER || phase == Phase.SETTLE)) {
            return setDirectInput(steerForward, steerJump, steerShift);
        }
        if (phase == Phase.SHIELD) {
            boolean middle = frame > shieldFrame && frame < shieldFrame + SHIELD_TICKS;
            steerYaw = alongEdgeWalkYaw();
            steerHasPitch = false;
            steerActive = true;
            return setDirectInput(middle, false, !middle);
        }
        if (phase == Phase.TRIGGER) {
            stopSteer();
            Input holdSneak = new Input(false, false, false, false, false, true, false);
            player.input.keyPresses = holdSneak;
            ((ClientInputAccessor) player.input).tridentfly$setMoveVector(Vec2.ZERO);
            return holdSneak;
        }
        if (phase == Phase.FLY) {
            stopSteer();
            player.input.keyPresses = Input.EMPTY;
            ((ClientInputAccessor) player.input).tridentfly$setMoveVector(Vec2.ZERO);
            return Input.EMPTY;
        }
        return input;
    }

    private Input setDirectInput(boolean forward, boolean jump, boolean shift) {
        Input desired = new Input(forward, false, false, false, jump, shift, false);
        player.input.keyPresses = desired;
        ((ClientInputAccessor) player.input).tridentfly$setMoveVector(forward ? new Vec2(0.0f, 1.0f) : Vec2.ZERO);
        return desired;
    }

    private boolean handleTravel() {
        if (!isActive() || player == null || mc.player != player) return false;
        if (phase == Phase.SHIELD && frame >= shieldFrame + SHIELD_TICKS) {
            player.setDeltaMovement(Vec3.ZERO);
            return true;
        }
        if (phase == Phase.TRIGGER) {
            player.setDeltaMovement(Vec3.ZERO);
            return true;
        }
        if (phase != Phase.FLY) return false;
        Vec3 start = player.position();
        Vec3 move;
        if (hasExternalMove && externalMove != null) {
            Vec3 requested = externalMove;
            hasExternalMove = false;
            externalMove = null;
            updateUnloadedChunkSlowdownForHeading(new Vec3(requested.x, 0.0, requested.z));
            move = clampFlightMove(requested);
        } else {
            move = flightMovement();
        }
        player.setDeltaMovement(move);
        player.move(MoverType.SELF, move);
        player.setDeltaMovement(Vec3.ZERO);
        double actualDy = player.getY() - start.y;
        if (player.onGround() || actualDy > 0.0) {
            player.resetFallDistance();
        } else if (actualDy < 0.0) {
            player.fallDistance += (float) (-actualDy);
        }
        return true;
    }

    private void onMovementPre() {
        if (queuedStagePreBurst != null) {
            Runnable pre = queuedStagePreBurst;
            queuedStagePreBurst = null;
            pre.run();
        }

        nativeMovement = true;
        sentMovement = false;
        if (nullCheck() || mc.getConnection() == null || mc.gameMode == null || phase == Phase.LOST) return;

        if (phase == Phase.AIM_PAD || phase == Phase.SETUP_PAD || phase == Phase.AIM_WATER || phase == Phase.SETUP_WATER
                || phase == Phase.SETTLE || phase == Phase.SHIELD || phase == Phase.TRIGGER || phase == Phase.FLY) {
            var cache = (EntityRotationAccessor) player;
            cache.tridentfly$setPositionReminder(20);
            if (phase == Phase.FLY && restoreLook) {
                cache.tridentfly$setXRotLast(player.getXRot() - 4.0f);
            }
        }

        if (phase != Phase.SHIELD) return;

        boolean finalPrep = frame >= shieldFrame + SHIELD_TICKS;
        if (!holdingHotbar
                || !player.onGround()
                || (finalPrep && !player.isShiftKeyDown())
                || !player.getInventory().getItem(shieldSlot).is(Items.SHIELD)
                || !isRiptide(tridentSlot)
                || !wet()
                || !eastOrSouthEdge()) {
            lose("Preparation changed; toggle to rearm");
            return;
        }

        anchor = player.position();
        if (finalPrep) {
            ownPacket = true;
            try {
                select(tridentSlot);
                mc.getConnection().send(releasePacket());
                player.stopUsingItem();
                shieldUsing = false;
                mc.getConnection().send(new ServerboundMovePlayerPacket.StatusOnly(false, player.horizontalCollision));
                sentMovement = false;
                permittedMovement = null;
            } finally {
                ownPacket = false;
            }
            phase = Phase.TRIGGER;
            exclusiveMovement = true;
            status("Trigger");
        }
    }

    private void onMovementPost() {
        hasExternalMove = false;
        externalMove = null;
        if (queuedStagePostBurst != null) {
            Runnable post = queuedStagePostBurst;
            queuedStagePostBurst = null;
            post.run();
        }
        nativeMovement = false;
        if (exclusiveMovement && !sentMovement) lose("Movement blocked");
        if (phase == Phase.FLY && !triggerPacketSent && releaseAfterFlightMovement && sentMovement) {
            releaseAfterFlightMovement = false;
            releaseOnNextTick = true;
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    private void guardPackets(PacketEvent.Send event) {
        if (!mc.isSameThread() || ownPacket || event.isCancelled()) return;
        Packet<?> packet = event.packet;
        if (exclusiveMovement && packet instanceof ServerboundMovePlayerPacket move && move != permittedMovement
                && (!nativeMovement || sentMovement)) {
            event.cancel();
        } else if (holdingHotbar && (packet instanceof ServerboundSetCarriedItemPacket
                || packet instanceof ServerboundContainerClickPacket
                || packet instanceof ServerboundUseItemPacket
                || packet instanceof ServerboundUseItemOnPacket
                || (packet instanceof ServerboundPlayerActionPacket action
                && action.getAction() == ServerboundPlayerActionPacket.Action.RELEASE_USE_ITEM))) {
            event.cancel();
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    private void onSend(PacketEvent.Send event) {
        if (!mc.isSameThread() || !nativeMovement || sentMovement || event.isCancelled()
                || !(event.packet instanceof ServerboundMovePlayerPacket move)) {
            return;
        }
        if (phase == Phase.TRIGGER) {
            ServerboundMovePlayerPacket trigger = new ServerboundMovePlayerPacket.PosRot(
                    anchor.x, anchor.y, anchor.z, TRIGGER_YAW, 0.0f, true, move.horizontalCollision());
            event.sendSilently(trigger);
            MaceFlightController.onSentMovePacket(trigger);
            event.cancel();
            phase = Phase.FLY;
            floatingTicks = 0;
            waitSneakRelease = mc.options != null && mc.options.keyShift.isDown();
            restoreLook = true;
            triggerPacketSent = true;
            releaseAfterFlightMovement = true;
            status("Flight");
            if (debug.get()) {
                ChristmasGiftAddon.LOG.info("[Disabler] trigger sent pos={} yaw={}", anchor, TRIGGER_YAW);
            }
            permittedMovement = trigger;
            sentMovement = true;
            return;
        }
        if (phase == Phase.FLY) {
            restoreLook = false;
        }
        permittedMovement = move;
        sentMovement = true;
    }

    @EventHandler(priority = EventPriority.LOWEST - 100)
    private void onSent(PacketEvent.Sent event) {
        if (!mc.isSameThread()) return;
        if (event.packet instanceof ServerboundSetCarriedItemPacket carry) {
            trackedServerSlot = carry.getSlot();
        }
    }

    @EventHandler
    private void onReceive(PacketEvent.Receive event) {
        Packet<?> packet = event.packet;
        if (phase == Phase.FLY && packet instanceof ClientboundSetEntityMotionPacket motion
                && mc.player != null && McCompat.getEntityMotionId(motion) == mc.player.getId()) {
            event.cancel();
            return;
        }
        if (phase != Phase.SHIELD && phase != Phase.TRIGGER && phase != Phase.FLY) return;
        if ((packet instanceof ClientboundPlayerPositionPacket
                || (phase != Phase.FLY && packet instanceof ClientboundSetEntityMotionPacket motion
                && mc.player != null && McCompat.getEntityMotionId(motion) == mc.player.getId()))
                && cancelOnSetback.get()) {
            Runnable reset = () -> lose("Server correction; toggle to rearm");
            if (mc.isSameThread()) reset.run();
            else mc.execute(reset);
        }
    }

    private void onPacketReceivePost(Packet<?> packet) {
        if (packet instanceof ClientboundLoginPacket || packet instanceof ClientboundRespawnPacket) {
            Runnable reset = () -> {
                clearSessionGhosts();
                resetRunState();
            };
            if (mc.isSameThread()) reset.run();
            else mc.execute(reset);
            return;
        }
        if (mc.level == null || mc.level != boundLevel || sessionGhostBlocks.isEmpty()) return;
        if (packet instanceof ClientboundBlockUpdatePacket update) {
            BlockState real = sessionGhostBlocks.get(update.getPos());
            if (real != null) {
                BlockState visual = padVisualState(real);
                if (!mc.level.getBlockState(update.getPos()).equals(visual)) {
                    mc.level.setBlock(update.getPos(), visual, BLOCK_FLAGS);
                }
            }
        } else if (packet instanceof ClientboundSectionBlocksUpdatePacket section) {
            section.runUpdates((pos, incoming) -> {
                BlockState real = sessionGhostBlocks.get(pos);
                if (real != null) {
                    mc.level.setBlock(pos.immutable(), padVisualState(real), BLOCK_FLAGS);
                }
            });
        } else if (packet instanceof ClientboundBlockChangedAckPacket) {
            for (var entry : sessionGhostBlocks.entrySet()) {
                BlockState visual = padVisualState(entry.getValue());
                if (!mc.level.getBlockState(entry.getKey()).equals(visual)) {
                    mc.level.setBlock(entry.getKey(), visual, BLOCK_FLAGS);
                }
            }
        }
    }

    @EventHandler
    private void onGameLeft(GameLeftEvent event) {
        trackedServerSlot = -1;
        clearSessionGhosts();
        resetRunState();
    }

    private boolean startShieldPreparation(float useYaw) {
        holdingHotbar = true;
        anchor = player.position();
        ownPacket = true;
        try {
            select(shieldSlot);
            int seq = nextSequence();
            mc.getConnection().send(new ServerboundUseItemPacket(
                    InteractionHand.MAIN_HAND, seq, useYaw, player.getXRot()));
            player.startUsingItem(InteractionHand.MAIN_HAND);
            shieldUsing = true;
        } finally {
            ownPacket = false;
        }
        phase = Phase.SHIELD;
        shieldFrame = frame;
        exclusiveMovement = true;
        status("Shield");
        return true;
    }

    private String checkRequiredGear() {
        if (player.isDeadOrDying() || player.isSpectator() || player.isPassenger()
                || player.isFallFlying() || player.getAbilities().flying || player.isInLava()) {
            return "Stand on foot";
        }
        if (player.containerMenu != player.inventoryMenu || !player.containerMenu.getCarried().isEmpty()) {
            return "Close container";
        }
        shieldSlot = tridentSlot = -1;
        for (int slot = 0; slot < 9; slot++) {
            if (shieldSlot < 0 && player.getInventory().getItem(slot).is(Items.SHIELD)) shieldSlot = slot;
            if (tridentSlot < 0 && isRiptide(slot)) tridentSlot = slot;
        }
        if (shieldSlot < 0) return "Need hotbar Shield";
        if (tridentSlot < 0) return "Need hotbar Riptide Trident";
        return null;
    }

    private BlockPos findSetupPadSite() {
        if (findSolidBlockSlot() < 0) return null;
        boolean needWater = !mc.level.isRaining();
        if (needWater && findWaterBucketSlot() < 0) return null;
        ItemStack offhand = player.getOffhandItem();
        if (!offhand.isEmpty() && offhand.getItem() instanceof BlockItem) return null;

        int bx = Mth.floor(player.getX());
        int by = Mth.floor(player.getY() + 0.02);
        int bz = Mth.floor(player.getZ());
        AABB playerBox = player.getBoundingBox();

        BlockPos best = null;
        double bestScore = Double.MAX_VALUE;
        for (int dx = -2; dx <= 1; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (dx == 0 && dz == 0) continue;
                BlockPos pad = new BlockPos(bx + dx, by, bz + dz);
                if (sessionGhostBlocks.containsKey(pad) || sessionGhostWater.contains(pad)) continue;
                if (!mc.level.getBlockState(pad).canBeReplaced()) continue;
                if (!isSolidSupport(pad.below())) continue;
                if (new AABB(pad.below()).distanceToSqr(player.getEyePosition()) > 3.8 * 3.8) continue;
                if (!mc.level.getBlockState(pad.above()).isAir() || !mc.level.getBlockState(pad.above(2)).isAir()) continue;

                BlockPos dropEast = pad.east();
                if (sessionGhostBlocks.containsKey(dropEast)
                        || sessionGhostWater.contains(dropEast.above())
                        || sessionGhostWater.contains(dropEast.above(2))) continue;
                if (!mc.level.getBlockState(dropEast).isAir()
                        || !mc.level.getBlockState(dropEast.above()).isAir()
                        || !mc.level.getBlockState(dropEast.above(2)).isAir()) continue;

                if (needWater && !wetAtEastEdgeOf(pad)) {
                    if (!isSolidSupport(dropEast.below())) continue;
                    if (findSacrificialHitForWaterAt(dropEast, pad) == null) continue;
                }
                if (findAdjacentGroundSupport(pad.below(), pad) == null) continue;

                boolean overlaps = new AABB(pad).intersects(playerBox);
                double dist = player.position().distanceToSqr(pad.getX() + 0.5, by, pad.getZ() + 0.5)
                        + (overlaps ? 8.0 : 0.0);
                if (dist < bestScore) {
                    bestScore = dist;
                    best = pad;
                }
            }
        }
        return best;
    }

    private BlockPos findAdjacentGroundSupport(BlockPos primarySupport, BlockPos excludeAbove) {
        Vec3 eye = player.getEyePosition();
        AABB pBox = player.getBoundingBox().deflate(1.0e-4);
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos adj = primarySupport.relative(dir);
            if (!isSolidSupport(adj)) continue;
            BlockPos target = adj.above();
            if (target.equals(excludeAbove) || sessionGhostBlocks.containsKey(target) || sessionGhostWater.contains(target)) continue;
            if (!mc.level.getBlockState(target).canBeReplaced()) continue;
            if (new AABB(target).intersects(pBox)) continue;
            double d = new AABB(adj).distanceToSqr(eye);
            if (d > 4.0 * 4.0) continue;
            if (d < bestDist) {
                bestDist = d;
                best = adj;
            }
        }
        return best;
    }

    private BlockHitResult findSacrificialHitForWater(BlockPos excludeWaterPos) {
        return findSacrificialHitForWaterAt(excludeWaterPos, padPos);
    }

    private BlockHitResult findSacrificialHitForWaterAt(BlockPos excludeWaterPos, BlockPos currentPad) {
        if (excludeWaterPos == null) return null;
        AABB pBox = player.getBoundingBox().deflate(1.0e-4);
        BlockPos waterGround = excludeWaterPos.below();
        Direction[] dirs = {Direction.EAST, Direction.SOUTH, Direction.NORTH};
        for (Direction dir : dirs) {
            BlockPos ground = waterGround.relative(dir);
            if (!isSolidSupport(ground)) continue;
            BlockPos target = ground.above();
            if (target.equals(excludeWaterPos) || target.equals(currentPad)
                    || sessionGhostBlocks.containsKey(target) || sessionGhostWater.contains(target)) continue;
            if (!mc.level.getBlockState(target).isAir()) continue;
            if (new AABB(target).intersects(pBox)) continue;
            Vec3 hitVec = new Vec3(ground.getX() + 0.5, ground.getY() + 1.0, ground.getZ() + 0.5);
            return new BlockHitResult(hitVec, Direction.UP, ground.immutable(), false);
        }
        return null;
    }

    private static Vec3 computeWaterAndSacSharedAim(Vec3 eye, BlockPos waterGround, BlockPos sacGround) {
        int dx = sacGround.getX() - waterGround.getX();
        int dz = sacGround.getZ() - waterGround.getZ();
        double seamX = waterGround.getX() + 0.5 + dx * 0.5;
        double seamZ = waterGround.getZ() + 0.5 + dz * 0.5;
        double seamY = waterGround.getY() + 0.78;
        if (dx > 0 && eye.x < seamX - 0.05 || dx < 0 && eye.x > seamX + 0.05
                || dz > 0 && eye.z < seamZ - 0.05 || dz < 0 && eye.z > seamZ + 0.05) {
            return new Vec3(seamX, seamY, seamZ);
        }
        return new Vec3(waterGround.getX() + 0.5 + dx * 0.48, waterGround.getY() + 1.0, waterGround.getZ() + 0.5 + dz * 0.48);
    }

    private boolean isEastDropBlock(BlockPos block) {
        if (!isSolidSupport(block)) return false;
        BlockPos east = block.east();
        return mc.level.getBlockState(east).getCollisionShape(mc.level, east).isEmpty()
                && mc.level.getBlockState(block.above()).isAir()
                && mc.level.getBlockState(block.above(2)).isAir()
                && mc.level.getBlockState(east.above()).isAir()
                && mc.level.getBlockState(east.above(2)).isAir();
    }

    private boolean canPlaceWaterEastOf(BlockPos block) {
        return findWaterBucketSlot() >= 0 && findSolidBlockSlot() >= 0 && isSolidSupport(block.east().below());
    }

    private boolean wetAtEastEdgeOf(BlockPos block) {
        double px = block.getX() + 1.27;
        double py = block.getY() + 1.0;
        double pz = block.getZ() + 0.5;
        return wetAt(new AABB(px - 0.3, py, pz - 0.3, px + 0.3, py + 1.5, pz + 0.3));
    }

    private boolean isSolidSupport(BlockPos pos) {
        if (!mc.level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) return false;
        BlockState state = mc.level.getBlockState(pos);
        if (state.isAir() || !state.getFluidState().isEmpty() || state.canBeReplaced()) return false;
        if (!sessionGhostBlocks.containsKey(pos) && state.getBlock() instanceof EntityBlock) return false;
        return state.isCollisionShapeFullBlock(mc.level, pos);
    }

    private int findSolidBlockSlot() {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.isEmpty() || stack.getCount() < 2 || !(stack.getItem() instanceof BlockItem bi)) continue;
            Block block = bi.getBlock();
            if (block == Blocks.SCAFFOLDING || block instanceof EntityBlock || block instanceof FallingBlock) continue;
            if (block.defaultBlockState().isCollisionShapeFullBlock(mc.level, BlockPos.ZERO)) return i;
        }
        return -1;
    }

    private int findWaterBucketSlot() {
        for (int i = 0; i < 9; i++) {
            if (player.getInventory().getItem(i).is(Items.WATER_BUCKET)) return i;
        }
        return -1;
    }

    private BlockState padVisualState(BlockState real) {
        return hideSetup.get() ? Blocks.BARRIER.defaultBlockState() : real;
    }

    private void applySessionGhostBlock(BlockPos pos, BlockState real) {
        BlockPos key = pos.immutable();
        sessionOriginalBlocks.putIfAbsent(key, mc.level.getBlockState(key));
        sessionGhostBlocks.put(key, real);
        mc.level.setBlock(key, padVisualState(real), BLOCK_FLAGS);
    }

    private void clearSessionGhosts() {
        if (mc.level != null && mc.level == boundLevel) {
            for (var entry : sessionOriginalBlocks.entrySet()) {
                mc.level.setBlock(entry.getKey(), entry.getValue(), BLOCK_FLAGS);
            }
        }
        sessionOriginalBlocks.clear();
        sessionGhostBlocks.clear();
        sessionGhostWater.clear();
    }

    private void enterPhase(Phase next) {
        phase = next;
        phaseStartFrame = frame;
    }

    private void steerMove(float yaw, boolean forward, boolean jump, boolean shift) {
        steerActive = true;
        steerYaw = yaw;
        steerHasPitch = false;
        steerForward = forward;
        steerJump = jump;
        steerShift = shift;
    }

    private void steerHold(float yaw, float pitch, boolean withPitch, boolean shift) {
        steerActive = true;
        steerYaw = yaw;
        steerPitch = pitch;
        steerHasPitch = withPitch;
        steerForward = false;
        steerJump = false;
        steerShift = shift;
    }

    private void stopSteer() {
        steerActive = false;
        steerHasPitch = false;
        steerForward = steerJump = steerShift = false;
    }

    private boolean isRiptide(int slot) {
        ItemStack stack = player.getInventory().getItem(slot);
        if (!stack.is(Items.TRIDENT)) return false;
        ItemEnchantments ench = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        for (var entry : ench.entrySet()) {
            if (entry.getKey().is(Enchantments.RIPTIDE) && entry.getIntValue() > 0) return true;
        }
        return false;
    }

    private boolean supported() {
        return !mc.level.noBlockCollision(player, player.getBoundingBox().move(0, -0.05, 0));
    }

    private boolean eastOrSouthEdge() {
        AABB body = player.getBoundingBox();
        for (var shape : mc.level.getBlockCollisions(player, body.move(0, -0.05, 0))) {
            for (AABB support : shape.toAabbs()) {
                if (Math.abs(support.maxY - body.minY) > 0.06) continue;
                if ((body.maxX >= support.maxX - 0.0001 && body.minX < support.maxX - 1.0e-6)
                        || (body.maxZ >= support.maxZ - 0.0001 && body.minZ < support.maxZ - 1.0e-6)) {
                    return true;
                }
            }
        }
        return false;
    }

    private float alongEdgeWalkYaw() {
        if (padPos != null) {
            return player.getZ() <= padPos.getZ() + 0.55 ? 0.5f : 179.5f;
        }
        AABB body = player.getBoundingBox().deflate(1.0e-7);
        double step = player.maxUpStep();
        if (mc.level.noCollision(player, body.move(0.05, -step, 0.0))) {
            return (player.getZ() - Mth.floor(player.getZ())) <= 0.55 ? 0.5f : 179.5f;
        }
        return (player.getX() - Mth.floor(player.getX())) <= 0.55 ? -90.5f : 90.5f;
    }

    private boolean eastOverhangReadyForPad() {
        if (padPos == null) return eastOrSouthOverhangReady();
        AABB body = player.getBoundingBox().deflate(1.0e-7);
        return eastOrSouthEdge() && mc.level.noCollision(player, body.move(0.05, -player.maxUpStep(), 0.0));
    }

    private boolean eastOrSouthOverhangReady() {
        if (!eastOrSouthEdge()) return false;
        AABB body = player.getBoundingBox().deflate(1.0e-7);
        double step = player.maxUpStep();
        return mc.level.noCollision(player, body.move(0.05, -step, 0.0))
                || mc.level.noCollision(player, body.move(0.0, -step, 0.05));
    }

    private boolean wet() {
        return wetAt(player.getBoundingBox());
    }

    private boolean wetAt(AABB body) {
        if (mc.level.isRaining()) return true;
        AABB expanded = body.inflate(0.1);
        for (BlockPos pos : BlockPos.betweenClosed(
                BlockPos.containing(expanded.minX, expanded.minY, expanded.minZ),
                BlockPos.containing(expanded.maxX, expanded.maxY, expanded.maxZ))) {
            if (sessionGhostWater.contains(pos)) return true;
            if (!mc.level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) continue;
            var fluid = mc.level.getFluidState(pos);
            if (fluid.is(FluidTags.WATER)) return true;
        }
        return false;
    }

    private Vec3 flightMovement() {
        double forward = 0, strafe = 0, vertical = 0;
        if (!McCompat.hasOpenScreen(mc) && mc.options != null) {
            forward = (mc.options.keyUp.isDown() ? 1 : 0) - (mc.options.keyDown.isDown() ? 1 : 0);
            strafe = (mc.options.keyLeft.isDown() ? 1 : 0) - (mc.options.keyRight.isDown() ? 1 : 0);
            vertical = (mc.options.keyJump.isDown() ? 1 : 0)
                    - (!waitSneakRelease && mc.options.keyShift.isDown() ? 1 : 0);
        }
        double yaw = Math.toRadians(player.getYRot());
        double hLimit = Math.min(12.0, Math.max(0.1, speed.get()));
        double vLimit = Math.min(12.0, Math.max(0.1, verticalSpeed.get()));
        Vec3 horiz = new Vec3(strafe * Math.cos(yaw) - forward * Math.sin(yaw), 0,
                forward * Math.cos(yaw) + strafe * Math.sin(yaw));
        if (horiz.lengthSqr() > 1.0) horiz = horiz.normalize();
        Vec3 move = new Vec3(horiz.x * hLimit, vertical * vLimit, horiz.z * hLimit);
        return clampFlightMove(move);
    }

    private Vec3 clampFlightMove(Vec3 move) {
        if (move.length() > 12.0) {
            move = move.normalize().scale(12.0);
        }

        int interval = antiKickDelay.get();
        if (antiKick.get() && floatingTicks >= interval - 1 && move.y >= -0.03125) {
            double across = move.horizontalDistance();
            double maxAcross = Math.sqrt(Math.max(0, 12.0 * 12.0 - 0.04 * 0.04));
            double scale = across > maxAcross ? maxAcross / across : 1.0;
            move = new Vec3(move.x * scale, -0.04, move.z * scale);
        }
        int nextChunkX = SectionPos.blockToSectionCoord(Mth.floor(player.getX() + move.x));
        int nextChunkZ = SectionPos.blockToSectionCoord(Mth.floor(player.getZ() + move.z));
        if (!mc.level.hasChunk(nextChunkX, nextChunkZ)
                || !mc.level.getWorldBorder().isWithinBounds(player.getBoundingBox().move(move))) {
            move = new Vec3(0.0, move.y, 0.0);
        }
        floatingTicks = move.y < -0.03125 ? 0 : floatingTicks + 1;
        return move;
    }

    private void updateUnloadedChunkSlowdown() {
        if (hasExternalMove) return;
        if (!slowForUnloadedChunks.get() || phase != Phase.FLY) {
            releaseTimerSlowdown();
            return;
        }
        double forward = 0, strafe = 0;
        if (!McCompat.hasOpenScreen(mc) && mc.options != null) {
            forward = (mc.options.keyUp.isDown() ? 1 : 0) - (mc.options.keyDown.isDown() ? 1 : 0);
            strafe = (mc.options.keyLeft.isDown() ? 1 : 0) - (mc.options.keyRight.isDown() ? 1 : 0);
        }
        double yaw = Math.toRadians(player.getYRot());
        Vec3 heading = new Vec3(strafe * Math.cos(yaw) - forward * Math.sin(yaw), 0,
                forward * Math.cos(yaw) + strafe * Math.sin(yaw));
        updateUnloadedChunkSlowdownForHeading(heading);
    }

    private void updateUnloadedChunkSlowdownForHeading(Vec3 heading) {
        if (!slowForUnloadedChunks.get() || phase != Phase.FLY) {
            releaseTimerSlowdown();
            return;
        }
        if (ChunkLoadAhead.hasUnloadedChunkAhead(mc.level, player.position(), heading, chunkLookAhead.get())) {
            requestTimerSlowdown();
        } else {
            releaseTimerSlowdown();
        }
    }

    private void requestTimerSlowdown() {
        Timer timer = Modules.get().get(Timer.class);
        if (timer != null) {
            timer.setOverride(UNLOADED_TIMER_SPEED);
            timerSlowing = true;
        }
    }

    private void releaseTimerSlowdown() {
        if (!timerSlowing) return;
        timerSlowing = false;
        Timer timer = Modules.get().get(Timer.class);
        if (timer != null) {
            timer.setOverride(Timer.OFF);
        }
    }

    private int nextSequence() {
        try (var prediction = ((ClientLevelAccessor) mc.level).tridentfly$getBlockStatePredictionHandler().startPredicting()) {
            return prediction.currentSequence();
        }
    }

    private int currentServerSlot() {
        if (trackedServerSlot >= 0) return trackedServerSlot;
        return player != null ? player.getInventory().getSelectedSlot() : -1;
    }

    private void sendOwn(Packet<?> packet) {
        ownPacket = true;
        try {
            mc.getConnection().send(packet);
        } finally {
            ownPacket = false;
        }
    }

    private void sendOffhandSwap() {
        sendOwn(new ServerboundPlayerActionPacket(
                ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND, BlockPos.ZERO, Direction.DOWN));
    }

    private void sendInventoryResync(int hotbarSlot) {
        if (hotbarSlot < 0 || hotbarSlot > 8 || player == null || mc.gameMode == null || player.isSprinting()) return;
        if (player.containerMenu != player.inventoryMenu) return;
        ownPacket = true;
        try {
            player.inventoryMenu.incrementStateId();
            McCompat.swapSlot(mc.gameMode, 0, 36 + hotbarSlot, hotbarSlot, player);
        } finally {
            ownPacket = false;
        }
    }

    private void select(int slot) {
        if (slot < 0 || slot > 8 || player == null || mc.gameMode == null) return;
        player.getInventory().setSelectedSlot(slot);
        ((MultiPlayerGameModeInvoker) mc.gameMode).christmasgift$ensureHasSentCarriedItem();
        if (currentServerSlot() != slot) {
            sendOwn(new ServerboundSetCarriedItemPacket(slot));
        }
    }

    private static Vec3 sharedAim(Vec3 eye, BlockPos a, BlockPos b, Vec3 fallback) {
        AABB boxA = new AABB(a);
        AABB boxB = new AABB(b);
        double minX = Math.max(boxA.minX, boxB.minX);
        double maxX = Math.min(boxA.maxX, boxB.maxX);
        double minY = Math.max(boxA.minY, boxB.minY);
        double maxY = Math.min(boxA.maxY, boxB.maxY);
        double minZ = Math.max(boxA.minZ, boxB.minZ);
        double maxZ = Math.min(boxA.maxZ, boxB.maxZ);
        if (minX > maxX || minY > maxY || minZ > maxZ) return fallback;
        return new Vec3(0.5 * (minX + maxX), Math.max(minY + 0.25, maxY - 0.22), 0.5 * (minZ + maxZ));
    }

    private static float[] lookAngles(Vec3 from, Vec3 to) {
        double dx = to.x - from.x;
        double dy = to.y - from.y;
        double dz = to.z - from.z;
        double horiz = Math.hypot(dx, dz);
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, horiz));
        return new float[]{yaw, Mth.clamp(pitch, -90.0f, 90.0f)};
    }

    private static ServerboundPlayerActionPacket releasePacket() {
        return new ServerboundPlayerActionPacket(
                ServerboundPlayerActionPacket.Action.RELEASE_USE_ITEM, BlockPos.ZERO, Direction.DOWN, 0);
    }

    private void releaseHold() {
        int srvSlot = currentServerSlot();
        if (shieldUsing && player != null && mc.player == player && mc.getConnection() != null
                && holdingHotbar && srvSlot >= 0 && srvSlot <= 8
                && player.getInventory().getItem(srvSlot).is(Items.SHIELD)) {
            sendOwn(releasePacket());
        }
        if (shieldUsing && player != null && mc.player == player) {
            player.stopUsingItem();
        }
        shieldUsing = false;
        holdingHotbar = false;
    }

    private void status(String text) {
        if (debug.get() && !text.equals(state)) {
            ChristmasGiftAddon.LOG.info("[Disabler] {}", text);
        }
        state = text;
    }

    private void lose(String reason) {
        releaseTimerSlowdown();
        phase = Phase.LOST;
        exclusiveMovement = nativeMovement = false;
        hasExternalMove = false;
        externalMove = null;
        queuedStagePreBurst = null;
        queuedStagePostBurst = null;
        stopSteer();
        releaseHold();
        status(reason);
    }

    private void resetRunState() {
        releaseTimerSlowdown();
        if (restoreLook && player != null && mc.player == player) {
            ((EntityRotationAccessor) player).tridentfly$setXRotLast(player.getXRot() - 4.0f);
        }
        hasExternalMove = false;
        externalMove = null;
        queuedStagePreBurst = null;
        queuedStagePostBurst = null;
        stopSteer();
        releaseHold();
        phase = Phase.WAIT;
        player = null;
        anchor = Vec3.ZERO;
        shieldSlot = tridentSlot = -1;
        frame = phaseStartFrame = shieldFrame = floatingTicks = 0;
        nativeMovement = sentMovement = exclusiveMovement = ownPacket = false;
        shieldUsing = restoreLook = waitSneakRelease = false;
        triggerPacketSent = releaseAfterFlightMovement = releaseOnNextTick = false;
        permittedMovement = null;
        padPos = waterPos = null;
        state = null;
    }
}
