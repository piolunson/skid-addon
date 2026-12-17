package com.skid.mixin.meteor;

import com.skid.Skid;
import com.skid.systems.screens.SkidCreditsScreen;
import meteordevelopment.meteorclient.MeteorClient;
import meteordevelopment.meteorclient.addons.AddonManager;
import meteordevelopment.meteorclient.addons.MeteorAddon;
import meteordevelopment.meteorclient.gui.GuiThemes;
import meteordevelopment.meteorclient.utils.player.TitleScreenCredits;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.text.MutableText;
import net.minecraft.text.StringVisitable;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Field;
import java.util.Iterator;
import java.util.List;

/**
 * Meteor adds one title screen credit line for each "meteor" entrypoint.
 * The merged addon has several entrypoints (core, Vector, Rejects, Christmas Gift), so hide the
 * duplicates and keep a single "#1 skid by piolunson" line. Clicking that line
 * opens the full credits screen.
 */
@Mixin(value = TitleScreenCredits.class, remap = false)
public class MixinTitleScreenCredits {

    @Inject(method = "init", at = @At("HEAD"))
    private static void skid$dedupeAddons(CallbackInfo ci) {
        // Run before Meteor builds the credit list from AddonManager.ADDONS.
        AddonManager.ADDONS.removeIf(addon -> {
            String clazz = addon.getClass().getName();
            return clazz.equals("com.skid.vector.VectorAddon")
                || clazz.equals("anticope.rejects.MeteorRejectsAddon")
                || clazz.equals("we.arketamine.christmasgift.ChristmasGiftAddon");
        });
    }

    @Inject(method = "init", at = @At("TAIL"))
    private static void skid$dedupeCredits(CallbackInfo ci) {
        List<?> credits = skid$credits();
        if (credits == null) return;

        boolean keptSkid = false;
        Iterator<?> it = credits.iterator();
        while (it.hasNext()) {
            Object credit = it.next();
            MeteorAddon addon = skid$addon(credit);
            if (addon == null) continue;

            if (addon instanceof Skid) {
                if (keptSkid) {
                    it.remove();
                    continue;
                }
                keptSkid = true;

                Object textObj = skid$text(credit);
                if (textObj instanceof MutableText text) {
                    List<Text> siblings = text.getSiblings();
                    if (!siblings.isEmpty()) {
                        Text name = siblings.get(0);
                        siblings.clear();
                        siblings.add(name);
                    }
                }
            } else if (addon.getClass().getName().equals("com.skid.vector.VectorAddon")
                || addon.getClass().getName().equals("anticope.rejects.MeteorRejectsAddon")
                || addon.getClass().getName().equals("we.arketamine.christmasgift.ChristmasGiftAddon")) {
                it.remove();
            }
        }
    }

    @Inject(method = "onClicked", at = @At("HEAD"), cancellable = true)
    private static void skid$onClicked(double mouseX, double mouseY, CallbackInfoReturnable<Boolean> cir) {
        List<?> credits = skid$credits();
        if (credits == null || credits.isEmpty()) return;

        TextRenderer textRenderer = MeteorClient.mc.textRenderer;
        int screenWidth = MeteorClient.mc.currentScreen != null ? MeteorClient.mc.currentScreen.width : MeteorClient.mc.getWindow().getScaledWidth();

        int y = 3;
        for (Object credit : credits) {
            Object textObj = skid$text(credit);
            if (!(textObj instanceof StringVisitable text)) break;

            int width = textRenderer.getWidth(text);
            int x = screenWidth - 3 - width;

            if (skid$addon(credit) instanceof Skid
                && mouseX >= x && mouseX <= x + width
                && mouseY >= y && mouseY <= y + textRenderer.fontHeight + 2) {
                MeteorClient.mc.setScreen(new SkidCreditsScreen(GuiThemes.get()));
                cir.setReturnValue(true);
                return;
            }

            y += textRenderer.fontHeight + 2;
        }
    }

    private static List<?> skid$credits() {
        try {
            Field f = TitleScreenCredits.class.getDeclaredField("credits");
            f.setAccessible(true);
            return (List<?>) f.get(null);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static MeteorAddon skid$addon(Object credit) {
        try {
            Field f = credit.getClass().getDeclaredField("addon");
            f.setAccessible(true);
            return (MeteorAddon) f.get(credit);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Object skid$text(Object credit) {
        try {
            Field f = credit.getClass().getDeclaredField("text");
            f.setAccessible(true);
            return f.get(credit);
        } catch (Throwable ignored) {
            return null;
        }
    }
}
