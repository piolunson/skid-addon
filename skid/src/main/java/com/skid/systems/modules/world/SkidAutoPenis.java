package com.skid.systems.modules.world;

import com.skid.Skid;
import com.skid.systems.modules.SkidModule;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.IntSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.utils.player.FindItemResult;
import meteordevelopment.meteorclient.utils.world.BlockUtils;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.block.BlockState;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockPos;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class SkidAutoPenis extends SkidModule {

    private final SettingGroup sgGeneral = this.settings.getDefaultGroup();
    private int skidTicks = 0;

    private enum BuildState {
        skidPlace, skidBreak, skidGood
    }

    @Override
    public void onActivate() {
        skidState = BuildState.skidPlace; // Reset state to start placing again
        skidTicks = 0;                   // Reset tick counter
    }

    @Override
    public void onDeactivate() {
        skidState = BuildState.skidPlace; // Also reset on deactivation, in case needed
        skidTicks = 0;
    }

    private BuildState skidState = BuildState.skidPlace;

    //cba to port simpletimer
    private final Setting<Integer> delaySetting = sgGeneral.add(new IntSetting.Builder()
        .name("delay")
        .description("penis placement delay in ticks")
        .defaultValue(1)
        .range(0, 10)
        .build()
    );

    public SkidAutoPenis() {
        super(Skid.WORLD, "skid-auto-penis", "show skid's bbc");
    }

    @EventHandler
    private void onTick(TickEvent.Pre event) {
        if (mc.player == null || mc.world == null) return;

        skidTicks++;

        switch (skidState) {
            case skidPlace -> {
                int blockSlot = findBlockInHotbar();
                if (blockSlot == -1) return;

                mc.player.getInventory().setSelectedSlot(blockSlot);
                mc.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(blockSlot));

                if (skidTicks >= delaySetting.get()) {
                    boolean allPlaced = true;

                    for (BlockPos pos : getPenis()) {
                        BlockState state = mc.world.getBlockState(pos);
                        if (state.isReplaceable() || !mc.world.getFluidState(pos).isEmpty()) {
                            FindItemResult itemResult = new FindItemResult(blockSlot, 1);
                            BlockUtils.place(pos, itemResult, false, 0);
                            skidTicks = 0;
                            allPlaced = false;
                            break;
                        }
                    }

                    if (allPlaced) {
                        skidState = BuildState.skidBreak;
                        skidTicks = 0;
                    }
                }
            }

            case skidBreak -> {
                int pickSlot = findPickaxeInHotbar();
                if (pickSlot != -1) {
                    mc.player.getInventory().setSelectedSlot(pickSlot);
                    mc.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(pickSlot));
                }
                List<BlockPos> centerPosList = List.of(new BlockPos(0, 0, -2));
                BlockPos center = rotateFromNorth(centerPosList).getFirst().add(mc.player.getBlockPos());
                BlockState state = mc.world.getBlockState(center);
                if (!state.isAir()) {
                    BlockUtils.breakBlock(center, false);
                } else {
                    skidState = BuildState.skidGood;
                }
            }

            case skidGood -> {
                toggle();
                // Do nothing, structure is built and center block is broken
            }
        }
    }
    private int findPickaxeInHotbar() {
        for (int i = 36; i <= 44; i++) {
            ItemStack stack = mc.player.currentScreenHandler.getSlot(i).getStack();
            if (stack.getItem().getTranslationKey().contains("pickaxe")) {
                return toHotbar(i); // Convert inventory slot to hotbar index
            }
        }
        return -1; // No pickaxe found
    }

    private int findBlockInHotbar() {
        for (int i = 36; i <= 44; i++) {
            ItemStack stack = mc.player.currentScreenHandler.getSlot(i).getStack();
            if (stack.getItem() instanceof BlockItem)
                return this.toHotbar(i);
        }
        return -1;
    }

    private int toHotbar(int slot) {
        return slot - 36;
    }

    private List<BlockPos> getPenis() {
        List<BlockPos> northPenis = new ArrayList<>();
        BlockPos skidPenisPos = new BlockPos(0, 0, 0).north().north();

        northPenis.add(skidPenisPos);
        northPenis.add(skidPenisPos.west());
        northPenis.add(skidPenisPos.east());
        northPenis.add(skidPenisPos.up());
        northPenis.add(skidPenisPos.up().up());
        northPenis.add(skidPenisPos.up().up().up());

        return getPositionsNextToPlayer(rotateFromNorth(northPenis));
    }

    private List<BlockPos> getPositionsNextToPlayer(List<BlockPos> shapePositions) {
        return shapePositions.stream()
            .map(pos -> pos.add(mc.player.getBlockPos().getX(), mc.player.getBlockPos().getY(), mc.player.getBlockPos().getZ()))
            .collect(Collectors.toList());
    }

    private List<BlockPos> rotateFromNorth(List<BlockPos> northPos) {
        return switch (mc.player.getHorizontalFacing()) {
            default -> northPos;
            case EAST -> northPos.stream().map(pos -> pos.rotate(BlockRotation.CLOCKWISE_90)).collect(Collectors.toList());
            case SOUTH -> northPos.stream().map(pos -> pos.rotate(BlockRotation.CLOCKWISE_180)).collect(Collectors.toList());
            case WEST -> northPos.stream().map(pos -> pos.rotate(BlockRotation.COUNTERCLOCKWISE_90)).collect(Collectors.toList());
        };
    }
}
