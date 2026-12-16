package com.skid.mixin.meteor;

import com.skid.managers.Managers;
import com.skid.core.sound.SoundManager;
import com.skid.systems.config.CategoryCustomizerConfig;
import com.skid.systems.config.SkidConfig;
import meteordevelopment.meteorclient.gui.GuiTheme;
import meteordevelopment.meteorclient.gui.themes.meteor.widgets.WMeteorModule;
import meteordevelopment.meteorclient.gui.widgets.WWidget;
import meteordevelopment.meteorclient.gui.widgets.containers.WWindow;
import net.minecraft.client.gui.Click;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = WWidget.class, remap = false)
public class MixinWWidget {

    @Shadow public boolean mouseOver;
    @Shadow public double width;
    @Shadow public GuiTheme theme;
    @Unique private boolean skid_wasOver = false;

    @Inject(method = "calculateSize", at = @At("TAIL"))
    private void skid$applyCategorySize(CallbackInfo ci) {
        if (!(((Object) this) instanceof WWindow window) || window.id == null) return;
        if (CategoryCustomizerConfig.measuringAutoSize) return;

        CategoryCustomizerConfig config = CategoryCustomizerConfig.get();
        if (config == null) return;

        int size = config.getSize(window.id);
        if (size > 0) width = Math.round(theme.scale(size));
    }

    @Inject(method = "mouseMoved", at = @At("TAIL"))
    private void onMouseMoved(double mouseX, double mouseY,
                              double lastMouseX, double lastMouseY, CallbackInfo ci) {
        // Only fire on module buttons
        if (!(((Object) this) instanceof WMeteorModule)) return;

        if (mouseOver && !skid_wasOver) {
            SkidConfig cfg = SkidConfig.get();
            if (cfg != null && cfg.hoverSoundEnabled.get()) {
                float vol = cfg.hoverVolume.get() / 100f;
                Managers.SOUND.playUISound(SoundManager.GUI_HOVER, vol, 1f);
            }
        }
        skid_wasOver = mouseOver;
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"))
    private void onMouseClicked(Click click, boolean doubled,
                                CallbackInfoReturnable<Boolean> cir) {
        // Only fire on module buttons
        if (!(((Object) this) instanceof WMeteorModule)) return;
        if (!mouseOver) return;

        SkidConfig cfg = SkidConfig.get();
        if (cfg == null) return;

        if (click.button() == 0) {
            if (cfg.clickLeftSoundEnabled.get()) {
                float vol = cfg.clickLeftVolume.get() / 100f;
                Managers.SOUND.playUISound(SoundManager.GUI_CLICK_LEFT, vol, 1f);
            }
        } else if (click.button() == 1) {
            if (cfg.clickRightSoundEnabled.get()) {
                float vol = cfg.clickRightVolume.get() / 100f;
                Managers.SOUND.playUISound(SoundManager.GUI_CLICK_RIGHT, vol, 1f);
            }
        }
    }
}
