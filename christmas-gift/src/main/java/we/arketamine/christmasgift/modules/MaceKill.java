package we.arketamine.christmasgift.modules;

import meteordevelopment.meteorclient.events.game.GameLeftEvent;
import meteordevelopment.meteorclient.settings.BoolSetting;
import meteordevelopment.meteorclient.settings.DoubleSetting;
import meteordevelopment.meteorclient.settings.IntSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.friends.Friends;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import we.arketamine.christmasgift.ChristmasGiftAddon;
import we.arketamine.christmasgift.ChristmasGiftCategories;
import we.arketamine.christmasgift.modules.mace.MaceBurstRunner;
import we.arketamine.christmasgift.modules.mace.MaceFlightController;
import we.arketamine.christmasgift.modules.mace.MaceHeightPlanner;
import we.arketamine.christmasgift.modules.mace.MacePathfinder;

import java.util.List;

/**
 * Automated / packet-assisted Mace smash module ported from Arketamine for Meteor Client 26.3.
 */
public class MaceKill extends Module {
    private enum RunPhase { IDLE, CLIMB_NORMAL, DROP_NORMAL }

    private static MaceKill INSTANCE;

    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<Boolean> horizontal = sgGeneral.add(new BoolSetting.Builder()
            .name("horizontal")
            .description("Teleports horizontally to the strike column.")
            .defaultValue(true)
            .build());

    private final Setting<Boolean> vertical = sgGeneral.add(new BoolSetting.Builder()
            .name("vertical")
            .description("Teleports vertically up and down to stack mace fall distance.")
            .defaultValue(true)
            .build());

    private final Setting<Boolean> roofPhase = sgGeneral.add(new BoolSetting.Builder()
            .name("roof-phase")
            .description("Allows phasing vertically through blocks when planning strike drops.")
            .defaultValue(true)
            .build());

    private final Setting<Boolean> netherRoofCap = sgGeneral.add(new BoolSetting.Builder()
            .name("nether-roof-cap")
            .description("Keeps strike paths below Nether bedrock when started under the roof.")
            .defaultValue(false)
            .visible(roofPhase::get)
            .build());

    private final Setting<Boolean> doubleTap = sgGeneral.add(new BoolSetting.Builder()
            .name("double-tap")
            .description("Performs a two-hit mace smash sequence when packet budget allows.")
            .defaultValue(true)
            .visible(vertical::get)
            .build());

    private final Setting<Boolean> grimTimerCap = sgGeneral.add(new BoolSetting.Builder()
            .name("grim-timer-cap")
            .description("Caps burst packet count to Grim timer balance limits.")
            .defaultValue(true)
            .build());

    private final Setting<Double> maxRange = sgGeneral.add(new DoubleSetting.Builder()
            .name("max-range")
            .description("Maximum target acquisition range.")
            .defaultValue(36.0)
            .range(3.0, 500.0)
            .sliderRange(3.0, 128.0)
            .build());

    private final Setting<Integer> height = sgGeneral.add(new IntSetting.Builder()
            .name("height")
            .description("Target drop height in blocks.")
            .defaultValue(65)
            .range(10, 170)
            .sliderRange(10, 170)
            .build());

    private final Setting<Boolean> maximum = sgGeneral.add(new BoolSetting.Builder()
            .name("maximum")
            .description("Maximizes vertical drop height up to 155 blocks.")
            .defaultValue(false)
            .build());

    private final Setting<Boolean> returnBack = sgGeneral.add(new BoolSetting.Builder()
            .name("return-back")
            .description("Teleports back to your pre-burst position after striking.")
            .defaultValue(true)
            .visible(horizontal::get)
            .build());

    private final Setting<Boolean> autoAttack = sgGeneral.add(new BoolSetting.Builder()
            .name("auto-attack")
            .description("Automatically acquires targets and triggers bursts.")
            .defaultValue(true)
            .build());

    private final Setting<Boolean> autoSwap = sgGeneral.add(new BoolSetting.Builder()
            .name("auto-swap")
            .description("Finds and equips the best mace in your hotbar.")
            .defaultValue(true)
            .build());

    private final Setting<Boolean> silentSwap = sgGeneral.add(new BoolSetting.Builder()
            .name("silent-swap")
            .description("Restores the previous server hotbar slot after striking.")
            .defaultValue(true)
            .visible(autoSwap::get)
            .build());

    private final Setting<Boolean> mobs = sgGeneral.add(new BoolSetting.Builder()
            .name("mobs")
            .description("Targets hostile/passive living entities in addition to players.")
            .defaultValue(false)
            .build());

    private final Setting<Boolean> requireDisabler = sgGeneral.add(new BoolSetting.Builder()
            .name("require-disabler")
            .description("Requires Disabler flight to be active before running bursts.")
            .defaultValue(true)
            .build());

    private final Setting<Boolean> debug = sgGeneral.add(new BoolSetting.Builder()
            .name("debug")
            .description("Logs MaceKill status and confirmed hits.")
            .defaultValue(false)
            .build());

    private RunPhase runPhase = RunPhase.IDLE;
    private LivingEntity lockedTarget;
    private MaceBurstRunner.SequencePlan cachedPlan;
    private Vec3 cachedPlayerPos;
    private Vec3 cachedTargetPos;
    private int cachedPlanTick = -100;
    private int nextRetryTick;
    private Runnable pendingPreMovementAction;
    private int tickCounter;
    private int lastHitTick = -100;
    private int lastHitEntityId = -1;
    private double trackedFall;
    private double prevY = Double.NaN;
    private boolean manualTriggerQueued;
    private boolean handlingAttack;
    private String state;

    public MaceKill() {
        super(ChristmasGiftCategories.COMBAT, "mace-kill", "High-fall mace smash using Disabler.", "MaceKill");
        INSTANCE = this;
    }

    public static MaceKill getInstance() {
        return INSTANCE != null && INSTANCE.isActive() ? INSTANCE : null;
    }

    public static boolean onManualAttack(Player attacker, Entity target) {
        MaceKill m = getInstance();
        if (m == null || attacker != m.mc.player || !(target instanceof LivingEntity living) || m.handlingAttack) {
            return false;
        }
        return m.handleDirectAttack(living);
    }

    public static void onPlayerPreTickStatic() {
        MaceKill m = getInstance();
        if (m != null) m.onPlayerPreTick();
    }

    public static void onWalkingUpdatePreStatic() {
        MaceKill m = getInstance();
        if (m != null) m.onWalkingUpdatePre();
    }

    public static void onPacketReceivePostStatic(Packet<?> packet) {
        MaceKill m = getInstance();
        if (m != null) m.onReceivePost(packet);
    }

    @Override
    public void onActivate() {
        resetState();
    }

    @Override
    public void onDeactivate() {
        resetState();
    }

    @Override
    public String getInfoString() {
        return state;
    }

    private int maxPacketBudget() {
        return MaceFlightController.maxBurstPacketCapacity(grimTimerCap.get());
    }

    private void onPlayerPreTick() {
        pendingPreMovementAction = null;
        if (mc.player == null || mc.level == null || mc.gameMode == null || mc.getConnection() == null) {
            resetState();
            return;
        }
        tickCounter++;
        LocalPlayer player = mc.player;

        if (!Double.isNaN(prevY)) {
            double dy = player.getY() - prevY;
            if (player.onGround() || dy > 0.0) trackedFall = 0.0;
            else if (dy < 0.0) trackedFall += -dy;
        }
        prevY = player.getY();

        if (!autoAttack.get() && mc.options != null && mc.options.keyAttack.isDown()) {
            manualTriggerQueued = true;
        }

        if (!Disabler.isActivelyFlying()) {
            runPhase = RunPhase.IDLE;
            lockedTarget = null;
            if (Disabler.isModuleEnabled()) {
                String d = Disabler.currentStatus();
                setStatus("Disabler: " + (d == null ? "Arming" : d));
            } else {
                setStatus(requireDisabler.get() ? "Enable Disabler" : "Ready");
            }
            return;
        }

        int maceSlot = MaceBurstRunner.findBestMaceHotbar(player, autoSwap.get());
        if (maceSlot < 0) {
            runPhase = RunPhase.IDLE;
            lockedTarget = null;
            setStatus(autoSwap.get() ? "Need hotbar Mace" : "Hold Mace");
            return;
        }
        ItemStack maceStack = player.getInventory().getItem(maceSlot);

        if (!autoAttack.get() && !manualTriggerQueued && lockedTarget == null) {
            setStatus("Ready");
            return;
        }

        if (!isValidTarget(lockedTarget)) {
            lockedTarget = findTarget(player);
            runPhase = RunPhase.IDLE;
            if (lockedTarget == null) {
                manualTriggerQueued = false;
                setStatus("Searching");
                return;
            }
        }

        int hurtWait = (lockedTarget.getId() == lastHitEntityId)
                ? Math.max(0, 11 - (tickCounter - lastHitTick)) : 0;

        boolean allowH = horizontal.get();
        boolean allowV = vertical.get();
        double goalDrop = maximum.get() ? 155.0 : height.get();
        double maxStep = Math.min(12.0, Math.max(9.85, Disabler.configuredSpeed()));

        if (allowH && allowV) {
            stepBothTeleport(player, lockedTarget, maceStack, goalDrop, maceSlot, hurtWait);
            return;
        }

        MaceHeightPlanner.StrikeTarget spot = MaceHeightPlanner.findStrikeSpot(
                player, lockedTarget, goalDrop, roofPhase.get(), netherRoofCap.get());
        if (spot == null) {
            setStatus("No clear column");
            return;
        }

        if (!allowH && allowV) {
            stepWalkHorizThenVertTp(player, lockedTarget, spot, maceStack, goalDrop, maxStep, maceSlot, hurtWait);
        } else if (allowH) {
            stepClimbVertThenHorizTp(player, lockedTarget, spot, goalDrop, maxStep, maceSlot, hurtWait);
        } else {
            stepPureNormalFlight(player, lockedTarget, spot, goalDrop, maxStep, maceSlot, hurtWait);
        }
    }

    private void stepBothTeleport(LocalPlayer player, LivingEntity target,
                                  ItemStack maceStack, double goalDrop, int maceSlot, int hurtWait) {
        if (player.onGround() || MaceFlightController.lastSentOnGroundState()) {
            cachedPlan = null;
            Disabler.submitAutoMaceMove(0.0, 0.45, 0.0);
            setStatus("Lifting");
            return;
        }
        if (tickCounter < nextRetryTick) {
            return;
        }

        boolean grimCap = grimTimerCap.get();
        int banked = MaceFlightController.bankedExtraPackets(grimCap);
        boolean planStale = cachedPlan == null
                || cachedPlayerPos == null || cachedTargetPos == null
                || player.position().distanceToSqr(cachedPlayerPos) > 0.06
                || target.position().distanceToSqr(cachedTargetPos) > 0.12
                || tickCounter - cachedPlanTick > 15;

        if (planStale) {
            MaceHeightPlanner.StrikeTarget spot = MaceHeightPlanner.findStrikeSpot(
                    player, target, goalDrop, roofPhase.get(), netherRoofCap.get());
            if (spot == null) {
                cachedPlan = null;
                nextRetryTick = tickCounter + 8;
                setStatus("No clear column");
                return;
            }
            cachedPlan = MaceBurstRunner.buildVerticalOrFullPlan(
                    player, spot, maceStack, doubleTap.get(), returnBack.get(),
                    roofPhase.get(), netherRoofCap.get(), goalDrop, maxPacketBudget());
            cachedPlayerPos = player.position();
            cachedTargetPos = target.position();
            cachedPlanTick = tickCounter;
            if (cachedPlan == null) {
                nextRetryTick = tickCounter + 10;
                setStatus("No TP path");
                return;
            }
        }

        int neededExtra = Math.max(0, cachedPlan.totalMovePackets() - 1);
        if (banked < neededExtra || hurtWait > 0) {
            MaceFlightController.holdTickForCharge(grimCap);
            setStatus(banked < neededExtra ? ("Charge " + banked + "/" + neededExtra) : "Cooldown");
            return;
        }

        MaceHeightPlanner.StrikeTarget freshSpot = MaceHeightPlanner.findStrikeSpot(
                player, target, goalDrop, roofPhase.get(), netherRoofCap.get());
        MaceBurstRunner.SequencePlan firePlan = freshSpot == null ? null : MaceBurstRunner.buildVerticalOrFullPlan(
                player, freshSpot, maceStack, doubleTap.get(), returnBack.get(),
                roofPhase.get(), netherRoofCap.get(), goalDrop, maxPacketBudget());
        cachedPlan = null;
        if (firePlan == null) {
            nextRetryTick = tickCounter + 6;
            setStatus("No TP path");
            return;
        }
        int freshNeeded = Math.max(0, firePlan.totalMovePackets() - 1);
        if (banked < freshNeeded) {
            cachedPlan = firePlan;
            cachedPlayerPos = player.position();
            cachedTargetPos = target.position();
            cachedPlanTick = tickCounter;
            MaceFlightController.holdTickForCharge(grimCap);
            setStatus("Charge " + banked + "/" + freshNeeded);
            return;
        }
        queueBurst(player, target, firePlan, maceSlot);
    }

    private void stepWalkHorizThenVertTp(LocalPlayer player, LivingEntity target, MaceHeightPlanner.StrikeTarget spot,
                                         ItemStack maceStack, double goalDrop, double maxStep, int maceSlot, int hurtWait) {
        Vec3 diff = spot.strikePos().subtract(player.position());
        if (diff.length() > 0.75 || player.onGround() || MaceFlightController.lastSentOnGroundState()) {
            Vec3 goal = spot.strikePos();
            if (player.onGround() && goal.y <= player.getY() + 0.3) {
                goal = new Vec3(goal.x, player.getY() + 0.45, goal.z);
            }
            Vec3 step = MaceHeightPlanner.stepFlight(player, player.position(), goal, maxStep);
            Disabler.submitAutoMaceMove(step.x, step.y, step.z);
            setStatus("Moving");
            return;
        }
        MaceBurstRunner.SequencePlan seq = MaceBurstRunner.buildVerticalOrFullPlan(
                player, spot, maceStack, doubleTap.get(), false,
                roofPhase.get(), netherRoofCap.get(), goalDrop, maxPacketBudget());
        if (seq == null) {
            setStatus("Blocked above");
            return;
        }
        boolean grimCap = grimTimerCap.get();
        int neededExtra = Math.max(0, seq.totalMovePackets() - 1);
        int banked = MaceFlightController.bankedExtraPackets(grimCap);
        if (banked < neededExtra || hurtWait > 0) {
            MaceFlightController.holdTickForCharge(grimCap);
            setStatus(banked < neededExtra ? ("Charge " + banked + "/" + neededExtra) : "Cooldown");
            return;
        }
        queueBurst(player, target, seq, maceSlot);
    }

    private void stepClimbVertThenHorizTp(LocalPlayer player, LivingEntity target, MaceHeightPlanner.StrikeTarget spot,
                                          double goalDrop, double maxStep, int maceSlot, int hurtWait) {
        double effDrop = Math.min(goalDrop, Math.max(12.0, spot.clearDrop()));
        double apexY = spot.strikePos().y + effDrop;
        double minTriggerY = spot.strikePos().y + 0.6;
        boolean grimCap = grimTimerCap.get();

        if (runPhase != RunPhase.DROP_NORMAL) {
            runPhase = RunPhase.CLIMB_NORMAL;
            if (player.getY() < apexY - 0.6) {
                Vec3 upGoal = new Vec3(player.getX(), apexY, player.getZ());
                Vec3 step = MaceHeightPlanner.stepFlight(player, player.position(), upGoal, maxStep);
                if (step.y <= 0.05) {
                    runPhase = RunPhase.DROP_NORMAL;
                } else {
                    Disabler.submitAutoMaceMove(step.x, step.y, step.z);
                    setStatus("Climbing");
                    return;
                }
            } else {
                runPhase = RunPhase.DROP_NORMAL;
            }
        }

        double remainingAboveStrike = player.getY() - spot.strikePos().y;
        if (remainingAboveStrike <= 0.25) {
            runPhase = RunPhase.CLIMB_NORMAL;
            return;
        }

        MaceBurstRunner.SequencePlan hSeq = MaceBurstRunner.buildHorizontalOnlyPlan(
                player, spot, returnBack.get(), roofPhase.get(), trackedFall, maxPacketBudget());
        int neededExtra = hSeq == null ? 2 : Math.max(0, hSeq.totalMovePackets() - 1);
        double projectedFall = trackedFall + remainingAboveStrike;

        if (remainingAboveStrike <= Math.max(2.2, maxStep * 0.5) && hSeq != null && projectedFall >= Math.min(10.0, effDrop - 1.0)) {
            int banked = MaceFlightController.bankedExtraPackets(grimCap);
            if (banked < neededExtra || hurtWait > 0) {
                MaceFlightController.holdTickForCharge(grimCap);
                setStatus("Charge " + banked + "/" + neededExtra);
                return;
            }
            runPhase = RunPhase.IDLE;
            trackedFall = 0.0;
            queueBurst(player, target, hSeq, maceSlot);
            return;
        }

        double dropTargetY = Math.max(minTriggerY + 1.2, spot.strikePos().y + 1.8);
        double dy = Math.max(-maxStep, dropTargetY - player.getY());
        if (dy >= -0.05) {
            if (hSeq != null) {
                int banked = MaceFlightController.bankedExtraPackets(grimCap);
                if (banked < neededExtra || hurtWait > 0) {
                    MaceFlightController.holdTickForCharge(grimCap);
                    setStatus("Charge " + banked + "/" + neededExtra);
                    return;
                }
                runPhase = RunPhase.IDLE;
                trackedFall = 0.0;
                queueBurst(player, target, hSeq, maceSlot);
                return;
            }
            runPhase = RunPhase.CLIMB_NORMAL;
            return;
        }
        Disabler.submitAutoMaceMove(0.0, dy, 0.0);
        setStatus("Dropping");
    }

    private void stepPureNormalFlight(LocalPlayer player, LivingEntity target, MaceHeightPlanner.StrikeTarget spot,
                                      double goalDrop, double maxStep, int maceSlot, int hurtWait) {
        double effDrop = Math.min(goalDrop, spot.clearDrop());
        Vec3 apex = new Vec3(spot.strikePos().x, spot.strikePos().y + effDrop, spot.strikePos().z);

        if (runPhase != RunPhase.DROP_NORMAL) {
            runPhase = RunPhase.CLIMB_NORMAL;
            if (player.position().distanceTo(apex) > 1.0) {
                Vec3 step = MaceHeightPlanner.stepFlight(player, player.position(), apex, maxStep);
                Disabler.submitAutoMaceMove(step.x, step.y, step.z);
                setStatus("Climbing");
                return;
            }
            runPhase = RunPhase.DROP_NORMAL;
        }

        Vec3 toStrike = spot.strikePos().subtract(player.position());
        if (toStrike.y >= -0.05) {
            runPhase = RunPhase.CLIMB_NORMAL;
            return;
        }
        if (toStrike.length() <= maxStep && trackedFall + (-toStrike.y) >= 3.0) {
            if (hurtWait > 0) {
                MaceFlightController.holdTickForCharge(grimTimerCap.get());
                setStatus("Cooldown");
                return;
            }
            Disabler.submitAutoMaceMove(toStrike.x, toStrike.y, toStrike.z);
            final LivingEntity hitTarget = target;
            final int slot = maceSlot;
            pendingPreMovementAction = () -> {
                MaceBurstRunner.runDirectHit(player, hitTarget, slot, silentSwap.get());
                recordHit(hitTarget, trackedFall, 1);
                trackedFall = 0.0;
                runPhase = RunPhase.IDLE;
            };
            setStatus("Striking");
            return;
        }
        Vec3 step = MaceHeightPlanner.stepFlight(player, player.position(), spot.strikePos(), maxStep);
        Disabler.submitAutoMaceMove(step.x, step.y, step.z);
        setStatus("Diving");
    }

    private void queueBurst(LocalPlayer player, LivingEntity target, MaceBurstRunner.SequencePlan seq, int maceSlot) {
        pendingPreMovementAction = () -> {
            handlingAttack = true;
            try {
                MaceBurstRunner.runSequence(player, target, seq, maceSlot, silentSwap.get());
                recordHit(target, seq.primaryFall(), seq.hits().size());
            } finally {
                handlingAttack = false;
            }
        };
        setStatus((seq.hits().size() >= 2 ? "2xHit " : "Hit ") + (int) Math.round(seq.primaryFall()) + "m");
    }

    private void setStatus(String next) {
        if (debug.get() && next != null && !next.equals(state)) {
            ChristmasGiftAddon.LOG.info("[MaceKill] {}", next);
        }
        state = next;
    }

    private void recordHit(LivingEntity target, double fall, int hits) {
        lastHitTick = tickCounter;
        lastHitEntityId = target.getId();
        manualTriggerQueued = false;
        if (!autoAttack.get()) {
            lockedTarget = null;
        }
        if (debug.get()) {
            ChristmasGiftAddon.LOG.info("[MaceKill] hit target={} hits={} fall={} pos={}",
                    target.getName().getString(), hits, String.format("%.1f", fall), mc.player.position());
        }
    }

    private boolean handleDirectAttack(LivingEntity target) {
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.getConnection() == null) return false;
        if (target instanceof Player p && Friends.get().isFriend(p)) {
            return false;
        }
        if (Disabler.isActivelyFlying()) {
            lockedTarget = target;
            manualTriggerQueued = true;
            if (!vertical.get()) return false;
            int maceSlot = MaceBurstRunner.findBestMaceHotbar(player, autoSwap.get());
            if (maceSlot < 0) return false;
            ItemStack maceStack = player.getInventory().getItem(maceSlot);
            double goalDrop = maximum.get() ? 155.0 : height.get();
            MaceHeightPlanner.StrikeTarget spot = MaceHeightPlanner.findStrikeSpot(
                    player, target, goalDrop, roofPhase.get(), netherRoofCap.get());
            if (spot == null) return false;
            boolean grimCap = grimTimerCap.get();
            MaceBurstRunner.SequencePlan seq = MaceBurstRunner.buildVerticalOrFullPlan(
                    player, spot, maceStack, doubleTap.get(), returnBack.get(),
                    roofPhase.get(), netherRoofCap.get(), goalDrop, maxPacketBudget());
            if (seq != null && !MaceFlightController.lastSentOnGroundState()
                    && MaceFlightController.bankedExtraPackets(grimCap) >= seq.totalMovePackets() - 1) {
                handlingAttack = true;
                try {
                    MaceBurstRunner.runSequence(player, target, seq, maceSlot, silentSwap.get());
                    recordHit(target, seq.primaryFall(), seq.hits().size());
                    return true;
                } finally {
                    handlingAttack = false;
                }
            }
            return false;
        }
        if (requireDisabler.get()) return false;
        if (!(player.getMainHandItem().getItem() instanceof MaceItem)) return false;
        if (!vertical.get()) return false;

        ClientLevel level = (ClientLevel) player.level();
        AABB unit = player.getDimensions(Pose.STANDING).makeBoundingBox(Vec3.ZERO);
        double goalDrop = maximum.get() ? 160.0 : height.get();
        double blocks = MaceHeightPlanner.findClearApexDrop(player, level, unit, player.position(), player.position(), goalDrop, roofPhase.get());
        if (blocks < 2.0) return false;

        List<Vec3> up = MacePathfinder.subdivideClean(player, level, unit, player.position(),
                player.position().add(0, blocks, 0), 20, roofPhase.get());
        List<Vec3> down = up == null ? null : MacePathfinder.subdivideClean(player, level, unit,
                player.position().add(0, blocks, 0), player.position(), 20, roofPhase.get());
        if (up == null || down == null) return false;
        handlingAttack = true;
        try {
            for (Vec3 p : up) {
                mc.getConnection().send(new ServerboundMovePlayerPacket.Pos(p.x, p.y, p.z, false, false));
            }
            for (Vec3 p : down) {
                mc.getConnection().send(new ServerboundMovePlayerPacket.Pos(p.x, p.y, p.z, false, false));
            }
        } finally {
            handlingAttack = false;
        }
        return false;
    }

    private void onWalkingUpdatePre() {
        if (pendingPreMovementAction == null) return;
        Runnable action = pendingPreMovementAction;
        pendingPreMovementAction = null;
        action.run();
    }

    private void onReceivePost(Packet<?> packet) {
        if (mc.player == null || mc.level == null) return;
        if (packet instanceof ClientboundPlayerPositionPacket) {
            runPhase = RunPhase.IDLE;
            trackedFall = 0.0;
        } else if (debug.get() && tickCounter - lastHitTick <= 10) {
            if (packet instanceof ClientboundDamageEventPacket dmg && dmg.entityId() == lastHitEntityId) {
                ChristmasGiftAddon.LOG.info("[MaceKill] damage-confirmed entity={}", lastHitEntityId);
            } else if (packet instanceof ClientboundEntityEventPacket ev
                    && ev.getEventId() == 35 && ev.getEntity(mc.level) != null
                    && ev.getEntity(mc.level).getId() == lastHitEntityId) {
                ChristmasGiftAddon.LOG.info("[MaceKill] totem-popped entity={}", lastHitEntityId);
            }
        }
    }

    @EventHandler
    private void onGameLeft(GameLeftEvent event) {
        resetState();
    }

    private LivingEntity findTarget(LocalPlayer self) {
        double rSq = maxRange.get() * maxRange.get();
        Vec3 look = self.getLookAngle();
        Vec3 eye = self.getEyePosition();
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity living) || !isValidTarget(living)) continue;
            double dSq = self.distanceToSqr(living);
            if (dSq > rSq) continue;
            double score = Math.sqrt(dSq);
            if (!autoAttack.get()) {
                Vec3 dir = living.getBoundingBox().getCenter().subtract(eye).normalize();
                score -= look.dot(dir) * 12.0;
            }
            if (score < bestScore) {
                bestScore = score;
                best = living;
            }
        }
        return best;
    }

    private boolean isValidTarget(LivingEntity entity) {
        if (entity == null || entity == mc.player || !entity.isAlive() || entity.isRemoved()) return false;
        if (entity.isSpectator() || entity.isInvulnerable()) return false;
        if (mc.player.distanceToSqr(entity) > maxRange.get() * maxRange.get()) return false;
        if (entity instanceof Player p) {
            return !Friends.get().isFriend(p);
        }
        return mobs.get();
    }

    private void resetState() {
        runPhase = RunPhase.IDLE;
        lockedTarget = null;
        cachedPlan = null;
        cachedPlayerPos = null;
        cachedTargetPos = null;
        cachedPlanTick = -100;
        nextRetryTick = 0;
        pendingPreMovementAction = null;
        manualTriggerQueued = false;
        handlingAttack = false;
        trackedFall = 0.0;
        prevY = Double.NaN;
        state = null;
    }
}
