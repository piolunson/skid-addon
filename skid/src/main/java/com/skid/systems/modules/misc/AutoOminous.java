package com.skid.systems.modules.misc;

import com.skid.Skid;
import com.skid.managers.Managers;
import com.skid.systems.modules.SkidModule;
import com.skid.utils.player.InventoryUtil;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.utils.Utils;
import meteordevelopment.meteorclient.utils.player.FindItemResult;
import meteordevelopment.meteorclient.utils.player.InvUtils;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.Items;
import net.minecraft.village.raid.Raid;
import net.minecraft.village.raid.RaidManager;

public class AutoOminous extends SkidModule {

    public AutoOminous() {
        super(Skid.MISC, "auto-ominous", "Drinks an ominous bottle right after a Raid victory.");
    }

    private boolean drinking = false;
    private boolean lookForEffect = false;

    private int selectedSlot;

    @EventHandler
    public void onTick(TickEvent.Pre event) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null || mc.getServer() == null) return;

        RaidManager raidManager = mc.getServer().getWorld(mc.world.getRegistryKey()).getRaidManager();
        if (raidManager == null) return;

        Raid raid = raidManager.getRaidAt(mc.player.getBlockPos(), 50);
        if (raid == null) return;

        if (raid.hasWon()) {
            if (mc.player.getActiveStatusEffects().containsKey(StatusEffects.HERO_OF_THE_VILLAGE)) {
                if (!mc.player.getActiveStatusEffects().containsKey(StatusEffects.BAD_OMEN)) {
                    if (!drinking) {
                        drinkPotion();
                        lookForEffect = true;
                    }
                } else if (lookForEffect) {
                    stopDrinking();
                }
            }
        }
    }

    private void drinkPotion() {
        if (!InventoryUtil.hasItemInInventory(Items.OMINOUS_BOTTLE, true)) {
            sendError("No Ominous Bottle found in hotbar!");
            return;
        }

        FindItemResult result = InvUtils.find(Items.OMINOUS_BOTTLE);
        if (!result.found()) {
            sendError("Couldn't find Ominous Bottle.");
            return;
        }

        selectedSlot = mc.player.getInventory().getSelectedSlot();
        int itemSlot = result.slot();
        boolean wasHeld = result.isMainHand();

        if (!wasHeld) {
            InvUtils.swap(itemSlot, false);
            Managers.INVENTORY.syncToClient();
        }

        startDrinking();
    }

    private void startDrinking() {
        mc.options.useKey.setPressed(true);
        if (!mc.player.isUsingItem()) Utils.rightClick();

        drinking = true;
    }

    private void stopDrinking() {
        mc.options.useKey.setPressed(false);
        drinking = false;
        lookForEffect = false;

        InvUtils.swap(selectedSlot, false);
        Managers.INVENTORY.syncToClient();
    }

}
